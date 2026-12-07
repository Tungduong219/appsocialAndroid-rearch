package com.appsocial.domain.model;

/**
 * Outcome when cancelling or deleting a publish operation via PublishService (AD11).
 */
public enum CancelOutcome {
    CANCELLED,
    ALREADY_COMMITTED,
    DELETED
}
