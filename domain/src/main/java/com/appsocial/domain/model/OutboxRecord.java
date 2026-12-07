package com.appsocial.domain.model;

/**
 * Persistent outbox entry stored locally per UID for crash/offline recovery (IF08).
 */
public final class OutboxRecord {

    public enum Type {
        PUBLISH_POST,
        SEND_MESSAGE
    }

    private final String operationId;
    private final String ownerUid;
    private final String entityId;
    private final Type type;
    private final String payloadJson;
    private final String payloadHash;
    private final String localMediaPath;
    private final String uploadedObjectPath;
    private final String uploadedGeneration;
    private final String uploadedMediaHash;
    private final OutboxStatus status;
    private final int attempt;
    private final long nextAttemptAtMillis;
    private final String leaseToken;
    private final long leaseUntilMillis;
    private final boolean cancelRequested;
    private final long accountEpoch;
    private final String lastErrorCode;
    private final String lastErrorMessage;
    private final long createdAtLocalMillis;

    public OutboxRecord(
            String operationId,
            String ownerUid,
            String entityId,
            Type type,
            String payloadJson,
            String payloadHash,
            String localMediaPath,
            String uploadedObjectPath,
            String uploadedGeneration,
            String uploadedMediaHash,
            OutboxStatus status,
            int attempt,
            long nextAttemptAtMillis,
            String leaseToken,
            long leaseUntilMillis,
            boolean cancelRequested,
            long accountEpoch,
            String lastErrorCode,
            String lastErrorMessage,
            long createdAtLocalMillis
    ) {
        this.operationId = operationId;
        this.ownerUid = ownerUid;
        this.entityId = entityId;
        this.type = type;
        this.payloadJson = payloadJson;
        this.payloadHash = payloadHash;
        this.localMediaPath = localMediaPath;
        this.uploadedObjectPath = uploadedObjectPath;
        this.uploadedGeneration = uploadedGeneration;
        this.uploadedMediaHash = uploadedMediaHash;
        this.status = status;
        this.attempt = attempt;
        this.nextAttemptAtMillis = nextAttemptAtMillis;
        this.leaseToken = leaseToken;
        this.leaseUntilMillis = leaseUntilMillis;
        this.cancelRequested = cancelRequested;
        this.accountEpoch = accountEpoch;
        this.lastErrorCode = lastErrorCode;
        this.lastErrorMessage = lastErrorMessage;
        this.createdAtLocalMillis = createdAtLocalMillis;
    }

    public String getOperationId() { return operationId; }
    public String getOwnerUid() { return ownerUid; }
    public String getEntityId() { return entityId; }
    public Type getType() { return type; }
    public String getPayloadJson() { return payloadJson; }
    public String getPayloadHash() { return payloadHash; }
    public String getLocalMediaPath() { return localMediaPath; }
    public String getUploadedObjectPath() { return uploadedObjectPath; }
    public String getUploadedGeneration() { return uploadedGeneration; }
    public String getUploadedMediaHash() { return uploadedMediaHash; }
    public OutboxStatus getStatus() { return status; }
    public int getAttempt() { return attempt; }
    public long getNextAttemptAtMillis() { return nextAttemptAtMillis; }
    public String getLeaseToken() { return leaseToken; }
    public long getLeaseUntilMillis() { return leaseUntilMillis; }
    public boolean isCancelRequested() { return cancelRequested; }
    public long getAccountEpoch() { return accountEpoch; }
    public String getLastErrorCode() { return lastErrorCode; }
    public String getLastErrorMessage() { return lastErrorMessage; }
    public long getCreatedAtLocalMillis() { return createdAtLocalMillis; }
}
