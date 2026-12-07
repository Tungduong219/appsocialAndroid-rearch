package com.appsocial.domain.model;

import com.appsocial.domain.common.DomainError;
import java.util.Objects;

/**
 * Observable progress emitted to ViewModel for a queued operation (IF02).
 */
public final class SendState {

    private final String operationId;
    private final String entityId;
    private final OutboxStatus status;
    private final String statusMessage;
    private final DomainError error;

    public SendState(
            String operationId,
            String entityId,
            OutboxStatus status,
            String statusMessage,
            DomainError error
    ) {
        this.operationId = Objects.requireNonNull(operationId, "operationId must not be null");
        this.entityId = Objects.requireNonNull(entityId, "entityId must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.statusMessage = statusMessage != null ? statusMessage : "";
        this.error = error;
    }

    public String getOperationId() {
        return operationId;
    }

    public String getEntityId() {
        return entityId;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public DomainError getError() {
        return error;
    }
}
