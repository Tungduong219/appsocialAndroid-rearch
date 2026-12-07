package com.appsocial.domain.common;

/**
 * Pure-Java asynchronous callback contract for domain ports and use cases.
 */
@FunctionalInterface
public interface Callback<T> {
    void onComplete(T result);
}
