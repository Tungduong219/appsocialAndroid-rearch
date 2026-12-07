package com.appsocial.data.sync;

import com.appsocial.data.local.LocalMediaFileManager;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.IdGenerator;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.MediaRef;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.PublishOperationResult;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.ChatRepository;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.domain.port.OutboxStore;
import com.appsocial.domain.port.PostRepository;
import com.google.gson.Gson;
import java.io.File;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Coordinates durable Outbox processing across direct foreground triggers and WorkManager recovery (CV2, AD03-AD05).
 */
public final class SyncCoordinator {

    public static final long LEASE_TTL_MILLIS = 60_000L;
    public static final long INITIAL_BACKOFF_MILLIS = 10_000L;
    public static final long MAX_BACKOFF_MILLIS = 900_000L;

    private final OutboxStore outboxStore;
    private final MediaPort mediaPort;
    private final PostRepository postRepository;
    private final ChatRepository chatRepository;
    private final AuthGateway authGateway;
    private final LocalMediaFileManager mediaFileManager;
    private final ExecutorService syncExecutor;
    private final IdGenerator idGenerator;
    private final Clock clock;
    private final Gson gson;
    private final Random random = new Random();

    public SyncCoordinator(
            OutboxStore outboxStore,
            MediaPort mediaPort,
            PostRepository postRepository,
            ChatRepository chatRepository,
            AuthGateway authGateway,
            LocalMediaFileManager mediaFileManager,
            ExecutorService syncExecutor,
            IdGenerator idGenerator,
            Clock clock,
            Gson gson
    ) {
        this.outboxStore = outboxStore;
        this.mediaPort = mediaPort;
        this.postRepository = postRepository;
        this.chatRepository = chatRepository;
        this.authGateway = authGateway;
        this.mediaFileManager = mediaFileManager;
        this.syncExecutor = syncExecutor;
        this.idGenerator = idGenerator;
        this.clock = clock;
        this.gson = gson;
    }

    public void requestSync(String ownerUid) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            return;
        }
        syncExecutor.execute(() -> processPendingForOwner(ownerUid));
    }

    public boolean processPendingBlocking(String ownerUid) {
        return processPendingForOwner(ownerUid);
    }

    public void cancelAndReconcile(
            String operationId,
            String ownerUid,
            Callback<Result<CancelOutcome, DomainError>> callback
    ) {
        syncExecutor.execute(() -> {
            OutboxRecord record = outboxStore.findByOperationId(operationId);
            if (record == null || !ownerUid.equals(record.getOwnerUid())) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.VALIDATION,
                        "Không tìm thấy lệnh để hủy."
                )));
                return;
            }
            if (record.getStatus() == OutboxStatus.CANCELLED) {
                callback.onComplete(Result.success(CancelOutcome.CANCELLED));
                return;
            }
            if (record.getStatus() == OutboxStatus.CONFIRMED) {
                callback.onComplete(Result.success(CancelOutcome.ALREADY_COMMITTED));
                return;
            }

            outboxStore.requestCancel(operationId, ownerUid);
            if (record.getType() == OutboxRecord.Type.SEND_MESSAGE) {
                outboxStore.confirmTerminalFromReconcile(operationId, OutboxStatus.CANCELLED);
                callback.onComplete(Result.success(CancelOutcome.CANCELLED));
                return;
            }

            Result<CancelOutcome, DomainError> remoteCancel = awaitCancelOperation(ownerUid, operationId);
            if (remoteCancel.isFailure()) {
                callback.onComplete(remoteCancel);
                return;
            }
            CancelOutcome outcome = remoteCancel.getValue();
            if (outcome == CancelOutcome.ALREADY_COMMITTED) {
                outboxStore.confirmTerminalFromReconcile(operationId, OutboxStatus.CONFIRMED);
                if (mediaFileManager != null) {
                    mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
                }
            } else {
                outboxStore.confirmTerminalFromReconcile(operationId, OutboxStatus.CANCELLED);
                if (mediaFileManager != null) {
                    mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
                }
            }
            callback.onComplete(Result.success(outcome));
        });
    }

    private boolean processPendingForOwner(String ownerUid) {
        Session session = authGateway.currentSession();
        if (session == null || !ownerUid.equals(session.getUid())) {
            return true;
        }
        long epochAtStart = session.getAccountEpoch();
        List<OutboxRecord> runnable = outboxStore.findRunnableForOwner(ownerUid, clock.nowMillis());
        boolean allSucceededOrTerminal = true;

        for (OutboxRecord record : runnable) {
            if (!isSameSession(ownerUid, epochAtStart)) {
                return false;
            }
            String leaseToken = idGenerator.nextId();
            if (!outboxStore.claimLease(record.getOperationId(), ownerUid, leaseToken, clock.nowMillis(), LEASE_TTL_MILLIS)) {
                continue;
            }
            boolean itemDone = processSingleRecord(record, leaseToken, ownerUid, epochAtStart);
            if (!itemDone) {
                allSucceededOrTerminal = false;
            }
        }
        return allSucceededOrTerminal;
    }

    private boolean processSingleRecord(
            OutboxRecord record,
            String leaseToken,
            String ownerUid,
            long epochAtStart
    ) {
        if (record.isCancelRequested()) {
            return handleCancellationInWorker(record, leaseToken, ownerUid);
        }

        if (record.getType() == OutboxRecord.Type.SEND_MESSAGE) {
            return processMessageRecord(record, leaseToken, ownerUid, epochAtStart);
        }
        return processPostRecord(record, leaseToken, ownerUid, epochAtStart);
    }

    private boolean handleCancellationInWorker(OutboxRecord record, String leaseToken, String ownerUid) {
        if (record.getType() == OutboxRecord.Type.SEND_MESSAGE) {
            outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, OutboxStatus.CANCELLED);
            return true;
        }
        Result<CancelOutcome, DomainError> res = awaitCancelOperation(ownerUid, record.getOperationId());
        if (res.isFailure()) {
            scheduleRetry(record, leaseToken, res.getError());
            return false;
        }
        OutboxStatus terminal = res.getValue() == CancelOutcome.ALREADY_COMMITTED
                ? OutboxStatus.CONFIRMED
                : OutboxStatus.CANCELLED;
        outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, terminal);
        if (mediaFileManager != null) {
            mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
        }
        return true;
    }

    private boolean processPostRecord(
            OutboxRecord record,
            String leaseToken,
            String ownerUid,
            long epochAtStart
    ) {
        PublishCommand command = gson.fromJson(record.getPayloadJson(), PublishCommand.class);
        if (command == null) {
            outboxStore.updateStatusWithLease(
                    record.getOperationId(),
                    leaseToken,
                    OutboxStatus.NEEDS_ACTION,
                    record.getAttempt(),
                    0L,
                    DomainError.Code.VALIDATION.name(),
                    "Dữ liệu lệnh bị hỏng."
            );
            return true;
        }

        // Step A: Reconcile server ledger before re-uploading or re-committing (AD05, Table 4.8)
        if (record.getAttempt() > 0 || record.getStatus() == OutboxStatus.COMMITTING) {
            Result<PublishOperationResult, DomainError> ledgerRes = awaitFindOperation(ownerUid, record.getOperationId());
            if (ledgerRes.isFailure()) {
                if (ledgerRes.getError().isRetryable()) {
                    scheduleRetry(record, leaseToken, ledgerRes.getError());
                    return false;
                }
            } else {
                PublishOperationResult op = ledgerRes.getValue();
                if (op.getState() == PublishOperationResult.LedgerState.COMMITTED) {
                    outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, OutboxStatus.CONFIRMED);
                    if (mediaFileManager != null) {
                        mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
                    }
                    return true;
                }
                if (op.getState() == PublishOperationResult.LedgerState.CANCELLED
                        || op.getState() == PublishOperationResult.LedgerState.DELETED) {
                    // Never resurrect a cancelled/deleted post (AD05, AD11)
                    outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, OutboxStatus.CANCELLED);
                    if (mediaFileManager != null) {
                        mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
                    }
                    return true;
                }
            }
        }

        if (!isSameSession(ownerUid, epochAtStart)) {
            return false;
        }

        // Step B: Upload media if checkpoint missing
        PostMedia uploadedMedia = null;
        if (record.getUploadedObjectPath() != null && record.getUploadedGeneration() != null) {
            uploadedMedia = new PostMedia(
                    record.getUploadedObjectPath(),
                    record.getUploadedGeneration(),
                    record.getUploadedMediaHash(),
                    command.getContentType(),
                    command.getByteSize()
            );
        } else {
            if (record.getLocalMediaPath() == null || !new File(record.getLocalMediaPath()).exists()) {
                outboxStore.updateStatusWithLease(
                        record.getOperationId(),
                        leaseToken,
                        OutboxStatus.NEEDS_ACTION,
                        record.getAttempt(),
                        0L,
                        DomainError.Code.MISSING_MEDIA.name(),
                        "Ảnh tạm đã bị xóa trước khi tải lên."
                );
                return true;
            }
            if (!outboxStore.updateStatusWithLease(
                    record.getOperationId(),
                    leaseToken,
                    OutboxStatus.UPLOADING_MEDIA,
                    record.getAttempt(),
                    0L,
                    null,
                    null
            )) {
                return false;
            }

            MediaRef ref = new MediaRef(
                    command.getOwnerUid(),
                    command.getPostId(),
                    command.getMediaHash(),
                    command.getContentType(),
                    command.getByteSize()
            );
            Result<PostMedia, DomainError> uploadRes = awaitMediaUpload(ref, record.getLocalMediaPath());
            if (uploadRes.isFailure()) {
                handleFailure(record, leaseToken, uploadRes.getError());
                return !uploadRes.getError().isRetryable();
            }
            uploadedMedia = uploadRes.getValue();
            if (!outboxStore.saveMediaCheckpointWithLease(record.getOperationId(), leaseToken, uploadedMedia)) {
                return false;
            }
        }

        if (!isSameSession(ownerUid, epochAtStart)) {
            return false;
        }

        // Re-check local cancelRequested right before commitOnce
        OutboxRecord refreshed = outboxStore.findByOperationId(record.getOperationId());
        if (refreshed != null && refreshed.isCancelRequested()) {
            return handleCancellationInWorker(refreshed, leaseToken, ownerUid);
        }

        // Step C: Commit via PublishService
        PublishCommand readyCommand = command.withUploadedMedia(uploadedMedia);
        Result<PublishOperationResult, DomainError> commitRes = awaitCommitOnce(readyCommand);
        if (commitRes.isFailure()) {
            handleFailure(record, leaseToken, commitRes.getError());
            return !commitRes.getError().isRetryable();
        }

        PublishOperationResult result = commitRes.getValue();
        OutboxStatus terminal = (result.getState() == PublishOperationResult.LedgerState.CANCELLED
                || result.getState() == PublishOperationResult.LedgerState.DELETED)
                ? OutboxStatus.CANCELLED
                : OutboxStatus.CONFIRMED;

        outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, terminal);
        if (mediaFileManager != null) {
            mediaFileManager.deleteLocalFileQuietly(record.getLocalMediaPath());
        }
        return true;
    }

    private boolean processMessageRecord(
            OutboxRecord record,
            String leaseToken,
            String ownerUid,
            long epochAtStart
    ) {
        if (!isSameSession(ownerUid, epochAtStart)) {
            return false;
        }
        MessageCommand command = gson.fromJson(record.getPayloadJson(), MessageCommand.class);
        if (command == null) {
            outboxStore.updateStatusWithLease(
                    record.getOperationId(),
                    leaseToken,
                    OutboxStatus.NEEDS_ACTION,
                    record.getAttempt(),
                    0L,
                    DomainError.Code.VALIDATION.name(),
                    "Dữ liệu tin nhắn không hợp lệ."
            );
            return true;
        }
        outboxStore.updateStatusWithLease(
                record.getOperationId(),
                leaseToken,
                OutboxStatus.COMMITTING,
                record.getAttempt(),
                0L,
                null,
                null
        );
        Result<Message, DomainError> res = awaitSendMessage(command);
        if (res.isFailure()) {
            handleFailure(record, leaseToken, res.getError());
            return !res.getError().isRetryable();
        }
        outboxStore.confirmTerminalWithLease(record.getOperationId(), leaseToken, OutboxStatus.CONFIRMED);
        return true;
    }

    private void handleFailure(OutboxRecord record, String leaseToken, DomainError error) {
        if (error.isRetryable()) {
            scheduleRetry(record, leaseToken, error);
        } else {
            outboxStore.updateStatusWithLease(
                    record.getOperationId(),
                    leaseToken,
                    OutboxStatus.NEEDS_ACTION,
                    record.getAttempt() + 1,
                    0L,
                    error.getCode().name(),
                    error.getMessage()
            );
        }
    }

    private void scheduleRetry(OutboxRecord record, String leaseToken, DomainError error) {
        int nextAttempt = record.getAttempt() + 1;
        long delay = computeBackoffMillis(nextAttempt);
        outboxStore.updateStatusWithLease(
                record.getOperationId(),
                leaseToken,
                OutboxStatus.RETRY_WAIT,
                nextAttempt,
                clock.nowMillis() + delay,
                error.getCode().name(),
                error.getMessage()
        );
    }

    public long computeBackoffMillis(int attempt) {
        long exp = INITIAL_BACKOFF_MILLIS << Math.min(Math.max(attempt - 1, 0), 7);
        long capped = Math.min(MAX_BACKOFF_MILLIS, exp);
        long jitter = random.nextInt(2000);
        return capped + jitter;
    }

    private boolean isSameSession(String ownerUid, long expectedEpoch) {
        Session s = authGateway.currentSession();
        return s != null && ownerUid.equals(s.getUid()) && s.getAccountEpoch() == expectedEpoch;
    }

    private Result<PostMedia, DomainError> awaitMediaUpload(MediaRef ref, String localPath) {
        final Object[] holder = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        mediaPort.uploadCreateOnly(ref, localPath, r -> {
            holder[0] = r;
            latch.countDown();
        });
        return awaitLatch(latch, holder, "Hết thời gian chờ tải ảnh.");
    }

    private Result<PublishOperationResult, DomainError> awaitFindOperation(String uid, String opId) {
        final Object[] holder = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        postRepository.findOperation(uid, opId, r -> {
            holder[0] = r;
            latch.countDown();
        });
        return awaitLatch(latch, holder, "Hết thời gian đối chiếu thao tác.");
    }

    private Result<PublishOperationResult, DomainError> awaitCommitOnce(PublishCommand command) {
        final Object[] holder = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        postRepository.commitOnce(command, r -> {
            holder[0] = r;
            latch.countDown();
        });
        return awaitLatch(latch, holder, "Hết thời gian chờ xác nhận công bố.");
    }

    private Result<CancelOutcome, DomainError> awaitCancelOperation(String uid, String opId) {
        final Object[] holder = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        postRepository.cancelOperation(uid, opId, r -> {
            holder[0] = r;
            latch.countDown();
        });
        return awaitLatch(latch, holder, "Hết thời gian chờ hủy lệnh.");
    }

    private Result<Message, DomainError> awaitSendMessage(MessageCommand command) {
        final Object[] holder = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        chatRepository.sendMessageOnce(command, r -> {
            holder[0] = r;
            latch.countDown();
        });
        return awaitLatch(latch, holder, "Hết thời gian gửi tin nhắn.");
    }

    @SuppressWarnings("unchecked")
    private <T> Result<T, DomainError> awaitLatch(CountDownLatch latch, Object[] holder, String timeoutMsg) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                return Result.failure(new DomainError(DomainError.Code.NETWORK_UNAVAILABLE, timeoutMsg));
            }
            return (Result<T, DomainError>) holder[0];
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.failure(new DomainError(DomainError.Code.TRANSIENT_SERVICE, "Tác vụ bị gián đoạn."));
        }
    }
}
