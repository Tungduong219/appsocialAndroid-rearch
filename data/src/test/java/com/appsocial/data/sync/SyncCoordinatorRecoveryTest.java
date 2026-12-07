package com.appsocial.data.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.HashUtils;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.MediaRef;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.PublishOperationResult;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.ChatRepository;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.domain.port.OutboxStore;
import com.appsocial.domain.port.PostRepository;
import com.google.gson.Gson;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * K5 / QAS5 automated recovery verification covering network drops, lost ACKs, and deleted-post non-resurrection.
 */
public class SyncCoordinatorRecoveryTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private static final class InMemoryOutboxStore implements OutboxStore {
        final Map<String, OutboxRecord> map = new HashMap<>();

        @Override
        public Result<OutboxRecord, DomainError> enqueueAtomically(OutboxRecord record) {
            map.put(record.getOperationId(), record);
            return Result.success(record);
        }

        @Override
        public OutboxRecord findByOperationId(String operationId) {
            return map.get(operationId);
        }

        @Override
        public List<OutboxRecord> findRunnableForOwner(String ownerUid, long nowMillis) {
            List<OutboxRecord> res = new ArrayList<>();
            for (OutboxRecord r : map.values()) {
                if (ownerUid.equals(r.getOwnerUid()) && !r.getStatus().isTerminal()
                        && r.getStatus() != OutboxStatus.NEEDS_ACTION && r.getNextAttemptAtMillis() <= nowMillis) {
                    res.add(r);
                }
            }
            return res;
        }

        @Override
        public List<OutboxRecord> findActiveForOwner(String ownerUid) {
            return findRunnableForOwner(ownerUid, Long.MAX_VALUE);
        }

        @Override
        public boolean claimLease(String operationId, String ownerUid, String leaseToken, long nowMillis, long ttlMillis) {
            OutboxRecord r = map.get(operationId);
            if (r == null || (r.getLeaseToken() != null && r.getLeaseUntilMillis() >= nowMillis)) {
                return false;
            }
            map.put(operationId, new OutboxRecord(
                    r.getOperationId(), r.getOwnerUid(), r.getEntityId(), r.getType(), r.getPayloadJson(),
                    r.getPayloadHash(), r.getLocalMediaPath(), r.getUploadedObjectPath(), r.getUploadedGeneration(),
                    r.getUploadedMediaHash(), r.getStatus(), r.getAttempt(), r.getNextAttemptAtMillis(),
                    leaseToken, nowMillis + ttlMillis, r.isCancelRequested(), r.getAccountEpoch(),
                    r.getLastErrorCode(), r.getLastErrorMessage(), r.getCreatedAtLocalMillis()
            ));
            return true;
        }

        @Override
        public boolean updateStatusWithLease(String opId, String leaseToken, OutboxStatus status, int attempt, long nextAttemptAtMillis, String errorCode, String errorMessage) {
            OutboxRecord r = map.get(opId);
            if (r == null || !leaseToken.equals(r.getLeaseToken())) return false;
            boolean release = status == OutboxStatus.RETRY_WAIT || status == OutboxStatus.NEEDS_ACTION || status.isTerminal();
            map.put(opId, new OutboxRecord(
                    r.getOperationId(), r.getOwnerUid(), r.getEntityId(), r.getType(), r.getPayloadJson(),
                    r.getPayloadHash(), r.getLocalMediaPath(), r.getUploadedObjectPath(), r.getUploadedGeneration(),
                    r.getUploadedMediaHash(), status, attempt, nextAttemptAtMillis,
                    release ? null : leaseToken, release ? 0L : r.getLeaseUntilMillis(), r.isCancelRequested(),
                    r.getAccountEpoch(), errorCode, errorMessage, r.getCreatedAtLocalMillis()
            ));
            return true;
        }

        @Override
        public boolean saveMediaCheckpointWithLease(String opId, String leaseToken, PostMedia media) {
            OutboxRecord r = map.get(opId);
            if (r == null || !leaseToken.equals(r.getLeaseToken())) return false;
            map.put(opId, new OutboxRecord(
                    r.getOperationId(), r.getOwnerUid(), r.getEntityId(), r.getType(), r.getPayloadJson(),
                    r.getPayloadHash(), r.getLocalMediaPath(), media.getObjectPath(), media.getGeneration(),
                    media.getMediaHash(), OutboxStatus.COMMITTING, r.getAttempt(), r.getNextAttemptAtMillis(),
                    leaseToken, r.getLeaseUntilMillis(), r.isCancelRequested(), r.getAccountEpoch(),
                    r.getLastErrorCode(), r.getLastErrorMessage(), r.getCreatedAtLocalMillis()
            ));
            return true;
        }

        @Override
        public boolean confirmTerminalWithLease(String opId, String leaseToken, OutboxStatus terminalStatus) {
            return updateStatusWithLease(opId, leaseToken, terminalStatus, 0, 0L, null, null);
        }

        @Override
        public boolean requestCancel(String opId, String ownerUid) { return true; }
        @Override
        public boolean confirmTerminalFromReconcile(String opId, OutboxStatus terminalStatus) { return true; }
        @Override
        public boolean resetForManualRetry(String opId, String ownerUid, long nowMillis) { return true; }
        @Override
        public void deleteTerminalRecord(String opId) { map.remove(opId); }
        @Override
        public Subscription observeState(String opId, Callback<SendState> observer) { return Subscription.NO_OP; }
        @Override
        public Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer) { return Subscription.NO_OP; }
    }

    private static final class FakeAuth implements AuthGateway {
        Session session = new Session("u1", "u1@test.com", 1L);
        @Override public Session currentSession() { return session; }
        @Override public Subscription observeSession(Callback<Session> obs) { return Subscription.NO_OP; }
        @Override public void login(String e, String p, Callback<Result<Session, DomainError>> cb) {}
        @Override public void requestRegistrationOtp(String e, Callback<Result<Void, DomainError>> cb) {}
        @Override public void registerWithOtp(String e, String o, String p, String d, Callback<Result<Session, DomainError>> cb) {}
        @Override public void requestPasswordResetOtp(String e, Callback<Result<Void, DomainError>> cb) {}
        @Override public void confirmPasswordResetWithOtp(String e, String o, String n, Callback<Result<Void, DomainError>> cb) {}
        @Override public void logout(Callback<Result<Void, DomainError>> cb) {}
    }

    private static final class FakeMedia implements MediaPort {
        boolean failNextUpload = false;
        int uploadCount = 0;
        @Override
        public void uploadCreateOnly(MediaRef ref, String localFilePath, Callback<Result<PostMedia, DomainError>> cb) {
            uploadCount++;
            if (failNextUpload) {
                cb.onComplete(Result.failure(new DomainError(DomainError.Code.NETWORK_UNAVAILABLE, "offline")));
                return;
            }
            cb.onComplete(Result.success(new PostMedia(ref.expectedObjectPath(), "gen-1", ref.getMediaHash(), "image/jpeg", ref.getByteSize())));
        }
        @Override public void findUploaded(MediaRef ref, Callback<Result<PostMedia, DomainError>> cb) {}
        @Override public void uploadAvatar(String uid, String path, Callback<Result<String, DomainError>> cb) {}
        @Override public void resolveDownloadUrl(String path, Callback<Result<String, DomainError>> cb) {}
    }

    private static final class FakePostRepo implements PostRepository {
        final Map<String, PublishOperationResult> ledger = new HashMap<>();
        int commitCount = 0;

        @Override
        public void commitOnce(PublishCommand cmd, Callback<Result<PublishOperationResult, DomainError>> cb) {
            commitCount++;
            PublishOperationResult existing = ledger.get(cmd.getOperationId());
            if (existing != null) {
                cb.onComplete(Result.success(existing));
                return;
            }
            PublishOperationResult committed = new PublishOperationResult(
                    cmd.getOperationId(), cmd.getPostId(), cmd.getPayloadHash(),
                    PublishOperationResult.LedgerState.COMMITTED, 5000L, 0L
            );
            ledger.put(cmd.getOperationId(), committed);
            cb.onComplete(Result.success(committed));
        }

        @Override
        public void findOperation(String ownerUid, String opId, Callback<Result<PublishOperationResult, DomainError>> cb) {
            PublishOperationResult op = ledger.get(opId);
            cb.onComplete(Result.success(op != null ? op : new PublishOperationResult(
                    opId, "", "", PublishOperationResult.LedgerState.NOT_FOUND, 0L, 0L
            )));
        }

        @Override public void cancelOperation(String u, String o, Callback<Result<CancelOutcome, DomainError>> cb) {}
        @Override public void deletePost(String u, String p, String o, Callback<Result<CancelOutcome, DomainError>> cb) {}
        @Override public Subscription observeFeed(String u, int l, Callback<Result<List<Post>, DomainError>> obs) { return Subscription.NO_OP; }
        @Override public Subscription observeAuthorPosts(String u, int l, Callback<Result<List<Post>, DomainError>> obs) { return Subscription.NO_OP; }
        @Override public void getPost(String u, String p, Callback<Result<Post, DomainError>> cb) {}
        @Override public void toggleReaction(String a, String p, String actor, String r, Callback<Result<Void, DomainError>> cb) {}
        @Override public void addComment(String a, String p, String actor, String t, Callback<Result<Void, DomainError>> cb) {}
        @Override public Subscription observeComments(String a, String p, Callback<Result<List<Comment>, DomainError>> obs) { return Subscription.NO_OP; }
    }

    private static final class NoOpChat implements ChatRepository {
        @Override public void sendMessageOnce(MessageCommand cmd, Callback<Result<Message, DomainError>> cb) {}
        @Override public Subscription observeMessages(String c, int l, Callback<Result<List<Message>, DomainError>> obs) { return Subscription.NO_OP; }
        @Override public Subscription observeRecentChats(String o, Callback<Result<List<RecentChat>, DomainError>> obs) { return Subscription.NO_OP; }
        @Override public void markConversationRead(String o, String f, Callback<Result<Void, DomainError>> cb) {}
    }

    @Test
    public void recoversAfterOfflineUploadFailureWithSameId_andDoesNotResurrectDeletedPost() throws Exception {
        File img = tempFolder.newFile("p1.jpg");
        try (FileOutputStream fos = new FileOutputStream(img)) {
            fos.write(new byte[]{1, 2, 3, 4});
        }
        long[] now = {10_000L};
        Clock clock = () -> now[0];
        Gson gson = new Gson();
        InMemoryOutboxStore store = new InMemoryOutboxStore();
        FakeMedia media = new FakeMedia();
        FakePostRepo repo = new FakePostRepo();
        FakeAuth auth = new FakeAuth();
        int[] leaseIds = {0};

        SyncCoordinator coordinator = new SyncCoordinator(
                store, media, repo, new NoOpChat(), auth, null,
                Executors.newSingleThreadExecutor(), () -> "lease-" + (++leaseIds[0]), clock, gson
        );

        String payloadHash = HashUtils.canonicalPostPayloadHash("u1", "post-1", "hi", "hash1", null);
        PublishCommand cmd = new PublishCommand(
                "op-1", "post-1", "u1", "hi", img.getAbsolutePath(),
                "hash1", "image/jpeg", 4L, null, payloadHash, 10_000L, null
        );
        OutboxRecord rec = new OutboxRecord(
                "op-1", "u1", "post-1", OutboxRecord.Type.PUBLISH_POST, gson.toJson(cmd),
                payloadHash, img.getAbsolutePath(), null, null, null, OutboxStatus.PENDING,
                0, 10_000L, null, 0L, false, 1L, null, null, 10_000L
        );
        store.enqueueAtomically(rec);

        // 1. Offline during upload -> RETRY_WAIT
        media.failNextUpload = true;
        coordinator.processPendingBlocking("u1");
        assertEquals(OutboxStatus.RETRY_WAIT, store.findByOperationId("op-1").getStatus());
        assertEquals(0, repo.commitCount);

        // 2. Network returns after backoff -> succeeds with SAME operationId & postId
        media.failNextUpload = false;
        now[0] += SyncCoordinator.MAX_BACKOFF_MILLIS + 5_000L;
        assertTrue(coordinator.processPendingBlocking("u1"));
        assertEquals(OutboxStatus.CONFIRMED, store.findByOperationId("op-1").getStatus());
        assertEquals(1, repo.commitCount);

        // 3. Simulate stale outbox (lost ACK before commit finished) after another device deleted post-1 -> MUST NOT resurrect
        repo.ledger.put("op-2", new PublishOperationResult(
                "op-2", "post-2", "hash", PublishOperationResult.LedgerState.DELETED, 9_000L, 12_000L
        ));
        OutboxRecord staleDeleted = new OutboxRecord(
                "op-2", "u1", "post-2", OutboxRecord.Type.PUBLISH_POST, gson.toJson(cmd),
                payloadHash, img.getAbsolutePath(), "users/u1/posts/post-2/image", "gen-2", "hash1",
                OutboxStatus.COMMITTING, 1, 10_000L, null, 0L, false, 1L, null, null, 10_000L
        );
        store.enqueueAtomically(staleDeleted);
        coordinator.processPendingBlocking("u1");
        assertEquals(OutboxStatus.CANCELLED, store.findByOperationId("op-2").getStatus());
        assertEquals(1, repo.commitCount); // never called commitOnce for deleted operation
    }
}
