package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Durable acknowledgement handle returned after local outbox persistence succeeds (IF02).
 */
public final class OperationHandle {

    private final String operationId;
    private final String entityId;

    public OperationHandle(String operationId, String entityId) {
        this.operationId = Objects.requireNonNull(operationId, "operationId must not be null");
        this.entityId = Objects.requireNonNull(entityId, "entityId must not be null");
    }

    public String getOperationId() {
        return operationId;
    }

    public String getEntityId() {
        return entityId;
    }
}
