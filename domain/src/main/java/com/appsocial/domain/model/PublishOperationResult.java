package com.appsocial.domain.model;

/**
 * Server-side ledger outcome returned by PublishService for idempotency reconciliation (AD05, AD11).
 */
public final class PublishOperationResult {

    public enum LedgerState {
        COMMITTED,
        CANCELLED,
        DELETED,
        NOT_FOUND
    }

    private final String operationId;
    private final String entityId;
    private final String payloadHash;
    private final LedgerState state;
    private final long createdAtMillis;
    private final long deletedAtMillis;

    public PublishOperationResult(
            String operationId,
            String entityId,
            String payloadHash,
            LedgerState state,
            long createdAtMillis,
            long deletedAtMillis
    ) {
        this.operationId = operationId;
        this.entityId = entityId;
        this.payloadHash = payloadHash;
        this.state = state;
        this.createdAtMillis = createdAtMillis;
        this.deletedAtMillis = deletedAtMillis;
    }

    public String getOperationId() { return operationId; }
    public String getEntityId() { return entityId; }
    public String getPayloadHash() { return payloadHash; }
    public LedgerState getState() { return state; }
    public long getCreatedAtMillis() { return createdAtMillis; }
    public long getDeletedAtMillis() { return deletedAtMillis; }
}
