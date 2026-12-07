package com.appsocial.domain.common;

/**
 * Handle for lifecycle-scoped observation streams that can be deterministically closed.
 */
@FunctionalInterface
public interface Subscription {
    Subscription NO_OP = () -> {};

    void close();
}
