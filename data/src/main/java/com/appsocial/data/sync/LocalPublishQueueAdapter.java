package com.appsocial.data.sync;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OperationHandle;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.OutboxStore;
import com.appsocial.domain.port.PublishQueuePort;
import com.google.gson.Gson;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Implements IF02 PublishQueuePort: persists intent to Room before returning Accepted and triggers sync.
 */
public final class LocalPublishQueueAdapter implements PublishQueuePort {

    public interface BackgroundSyncScheduler {
        void scheduleWhenConnected(String ownerUid);
    }

    private final OutboxStore outboxStore;
    private final SyncCoordinator syncCoordinator;
    private final AuthGateway authGateway;
    private final BackgroundSyncScheduler backgroundScheduler;
    private final ExecutorService diskIoExecutor;
    private final Clock clock;
    private final Gson gson;

    public LocalPublishQueueAdapter(
            OutboxStore outboxStore,
            SyncCoordinator syncCoordinator,
            AuthGateway authGateway,
            BackgroundSyncScheduler backgroundScheduler,
            ExecutorService diskIoExecutor,
            Clock clock,
            Gson gson
    ) {
        this.outboxStore = outboxStore;
        this.syncCoordinator = syncCoordinator;
        this.authGateway = authGateway;
        this.backgroundScheduler = backgroundScheduler;
        this.diskIoExecutor = diskIoExecutor;
        this.clock = clock;
        this.gson = gson;
    }

    @Override
    public void enqueuePost(PublishCommand command, Callback<Result<OperationHandle, DomainError>> callback) {
        diskIoExecutor.execute(() -> {
            Session session = authGateway.currentSession();
            long epoch = session != null ? session.getAccountEpoch() : 0L;
            OutboxRecord record = new OutboxRecord(
                    command.getOperationId(),
                    command.getOwnerUid(),
                    command.getPostId(),
                    OutboxRecord.Type.PUBLISH_POST,
                    gson.toJson(command),
                    command.getPayloadHash(),
                    command.getLocalMediaPath(),
                    null,
                    null,
                    null,
                    OutboxStatus.PENDING,
                    0,
                    clock.nowMillis(),
                    null,
                    0L,
                    false,
                    epoch,
                    null,
                    null,
                    command.getCreatedAtLocalMillis()
            );

            Result<OutboxRecord, DomainError> persisted = outboxStore.enqueueAtomically(record);
            if (persisted.isFailure()) {
                callback.onComplete(Result.failure(persisted.getError()));
                return;
            }
            callback.onComplete(Result.success(new OperationHandle(command.getOperationId(), command.getPostId())));
            triggerSync(command.getOwnerUid());
        });
    }

    @Override
    public void enqueueMessage(MessageCommand command, Callback<Result<OperationHandle, DomainError>> callback) {
        diskIoExecutor.execute(() -> {
            Session session = authGateway.currentSession();
            long epoch = session != null ? session.getAccountEpoch() : 0L;
            OutboxRecord record = new OutboxRecord(
                    command.getOperationId(),
                    command.getSenderUid(),
                    command.getMessageId(),
                    OutboxRecord.Type.SEND_MESSAGE,
                    gson.toJson(command),
                    command.getPayloadHash(),
                    null,
                    null,
                    null,
                    null,
                    OutboxStatus.PENDING,
                    0,
                    clock.nowMillis(),
                    null,
                    0L,
                    false,
                    epoch,
                    null,
                    null,
                    command.getCreatedAtLocalMillis()
            );
            Result<OutboxRecord, DomainError> persisted = outboxStore.enqueueAtomically(record);
            if (persisted.isFailure()) {
                callback.onComplete(Result.failure(persisted.getError()));
                return;
            }
            callback.onComplete(Result.success(new OperationHandle(command.getOperationId(), command.getMessageId())));
            triggerSync(command.getSenderUid());
        });
    }

    @Override
    public Subscription observe(String operationId, Callback<SendState> observer) {
        return outboxStore.observeState(operationId, observer);
    }

    @Override
    public Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer) {
        return outboxStore.observePendingForOwner(ownerUid, observer);
    }

    @Override
    public void cancel(String operationId, Callback<Result<CancelOutcome, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        syncCoordinator.cancelAndReconcile(operationId, session.getUid(), callback);
    }

    @Override
    public void retry(String operationId, Callback<Result<Void, DomainError>> callback) {
        diskIoExecutor.execute(() -> {
            Session session = authGateway.currentSession();
            if (session == null) {
                callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
                return;
            }
            boolean reset = outboxStore.resetForManualRetry(operationId, session.getUid(), clock.nowMillis());
            if (!reset) {
                callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Không thể thử lại lệnh này.")));
                return;
            }
            callback.onComplete(Result.success(null));
            triggerSync(session.getUid());
        });
    }

    @Override
    public void requestSync(String ownerUid) {
        triggerSync(ownerUid);
    }

    private void triggerSync(String ownerUid) {
        syncCoordinator.requestSync(ownerUid);
        if (backgroundScheduler != null) {
            backgroundScheduler.scheduleWhenConnected(ownerUid);
        }
    }
}
