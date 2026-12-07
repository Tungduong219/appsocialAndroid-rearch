package com.appsocial.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.appsocial.data.local.entity.OutboxEntity;
import java.util.List;

@Dao
public interface OutboxDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    void insert(OutboxEntity entity);

    @Query("SELECT COUNT(*) FROM outbox_records WHERE ownerUid = :ownerUid AND status NOT IN ('CONFIRMED', 'CANCELLED')")
    int countActiveForOwner(String ownerUid);

    @Query("SELECT * FROM outbox_records WHERE operationId = :operationId LIMIT 1")
    OutboxEntity findByOperationId(String operationId);

    @Query("SELECT operationId, localMediaPath FROM outbox_records WHERE ownerUid = :ownerUid AND status NOT IN ('CONFIRMED', 'CANCELLED') ORDER BY createdAtLocalMillis ASC")
    List<OutboxRecordRow> findActiveRaw(String ownerUid);

    @Query("SELECT * FROM outbox_records WHERE ownerUid = :ownerUid AND status NOT IN ('CONFIRMED', 'CANCELLED') ORDER BY createdAtLocalMillis ASC")
    List<OutboxEntity> findActiveEntitiesForOwner(String ownerUid);

    @Query("SELECT * FROM outbox_records WHERE ownerUid = :ownerUid " +
           "AND (cancelRequested = 1 OR (status IN ('PENDING', 'RETRY_WAIT', 'UPLOADING_MEDIA', 'COMMITTING') AND nextAttemptAtMillis <= :nowMillis)) " +
           "AND status NOT IN ('CONFIRMED', 'CANCELLED', 'NEEDS_ACTION') " +
           "ORDER BY createdAtLocalMillis ASC")
    List<OutboxEntity> findRunnableEntitiesForOwner(String ownerUid, long nowMillis);

    @Query("UPDATE outbox_records SET leaseToken = :leaseToken, leaseUntilMillis = :leaseUntilMillis " +
           "WHERE operationId = :operationId AND ownerUid = :ownerUid " +
           "AND status NOT IN ('CONFIRMED', 'CANCELLED', 'NEEDS_ACTION') " +
           "AND (leaseToken IS NULL OR leaseUntilMillis < :nowMillis)")
    int claimLeaseRaw(
            String operationId,
            String ownerUid,
            String leaseToken,
            long nowMillis,
            long leaseUntilMillis
    );

    @Query("UPDATE outbox_records SET status = :status, attempt = :attempt, nextAttemptAtMillis = :nextAttemptAtMillis, " +
           "lastErrorCode = :errorCode, lastErrorMessage = :errorMessage, leaseToken = CASE WHEN :releaseLease = 1 THEN NULL ELSE leaseToken END, " +
           "leaseUntilMillis = CASE WHEN :releaseLease = 1 THEN 0 ELSE leaseUntilMillis END " +
           "WHERE operationId = :operationId AND leaseToken = :leaseToken")
    int updateStatusWithLease(
            String operationId,
            String leaseToken,
            String status,
            int attempt,
            long nextAttemptAtMillis,
            String errorCode,
            String errorMessage,
            int releaseLease
    );

    @Query("UPDATE outbox_records SET uploadedObjectPath = :objectPath, uploadedGeneration = :generation, " +
           "uploadedMediaHash = :mediaHash, status = 'COMMITTING' " +
           "WHERE operationId = :operationId AND leaseToken = :leaseToken")
    int saveMediaCheckpointWithLease(
            String operationId,
            String leaseToken,
            String objectPath,
            String generation,
            String mediaHash
    );

    @Query("UPDATE outbox_records SET status = :terminalStatus, leaseToken = NULL, leaseUntilMillis = 0 " +
           "WHERE operationId = :operationId AND leaseToken = :leaseToken")
    int confirmTerminalWithLease(String operationId, String leaseToken, String terminalStatus);

    @Query("UPDATE outbox_records SET status = :terminalStatus, leaseToken = NULL, leaseUntilMillis = 0 " +
           "WHERE operationId = :operationId")
    int confirmTerminalDirect(String operationId, String terminalStatus);

    @Query("UPDATE outbox_records SET cancelRequested = 1, status = 'CANCELLING' " +
           "WHERE operationId = :operationId AND ownerUid = :ownerUid AND status NOT IN ('CONFIRMED', 'CANCELLED')")
    int requestCancel(String operationId, String ownerUid);

    @Query("UPDATE outbox_records SET status = 'PENDING', nextAttemptAtMillis = :nowMillis, " +
           "lastErrorCode = NULL, lastErrorMessage = NULL, leaseToken = NULL, leaseUntilMillis = 0 " +
           "WHERE operationId = :operationId AND ownerUid = :ownerUid AND status IN ('RETRY_WAIT', 'NEEDS_ACTION')")
    int resetForManualRetry(String operationId, String ownerUid, long nowMillis);

    @Query("DELETE FROM outbox_records WHERE operationId = :operationId AND status IN ('CONFIRMED', 'CANCELLED')")
    void deleteTerminalRecord(String operationId);

    @Transaction
    default boolean claimLeaseAtomically(
            String operationId,
            String ownerUid,
            String leaseToken,
            long nowMillis,
            long ttlMillis
    ) {
        return claimLeaseRaw(operationId, ownerUid, leaseToken, nowMillis, nowMillis + ttlMillis) == 1;
    }

    class OutboxRecordRow {
        public String operationId;
        public String localMediaPath;
    }
}
