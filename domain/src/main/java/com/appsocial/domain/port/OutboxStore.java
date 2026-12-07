package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.model.SendState;
import java.util.List;

/**
 * IF08: Durable local outbox store supporting atomic enqueue and lease-guarded updates (AD03, AD05).
 */
public interface OutboxStore {

    Result<OutboxRecord, DomainError> enqueueAtomically(OutboxRecord record);

    OutboxRecord findByOperationId(String operationId);

    List<OutboxRecord> findRunnableForOwner(String ownerUid, long nowMillis);

    List<OutboxRecord> findActiveForOwner(String ownerUid);

    boolean claimLease(
            String operationId,
            String ownerUid,
            String leaseToken,
            long nowMillis,
            long ttlMillis
    );

    boolean updateStatusWithLease(
            String operationId,
            String leaseToken,
            OutboxStatus status,
            int attempt,
            long nextAttemptAtMillis,
            String errorCode,
            String errorMessage
    );

    boolean saveMediaCheckpointWithLease(
            String operationId,
            String leaseToken,
            PostMedia uploadedMedia
    );

    boolean confirmTerminalWithLease(
            String operationId,
            String leaseToken,
            OutboxStatus terminalStatus
    );

    boolean requestCancel(String operationId, String ownerUid);

    boolean confirmTerminalFromReconcile(String operationId, OutboxStatus terminalStatus);

    boolean resetForManualRetry(String operationId, String ownerUid, long nowMillis);

    void deleteTerminalRecord(String operationId);

    Subscription observeState(String operationId, Callback<SendState> observer);

    Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer);
}
