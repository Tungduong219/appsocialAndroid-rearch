package com.appsocial.domain.model;

/**
 * State machine of durable outbox commands (CV2, Figure 4.6).
 */
public enum OutboxStatus {
    DRAFT,
    PENDING,
    UPLOADING_MEDIA,
    COMMITTING,
    RETRY_WAIT,
    NEEDS_ACTION,
    CANCELLING,
    CONFIRMED,
    CANCELLED;

    public boolean isActive() {
        return this == PENDING
                || this == UPLOADING_MEDIA
                || this == COMMITTING
                || this == RETRY_WAIT
                || this == NEEDS_ACTION;
    }

    public boolean isTerminal() {
        return this == CONFIRMED || this == CANCELLED;
    }
}
