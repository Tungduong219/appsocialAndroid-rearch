package com.appsocial.domain.common;

import java.util.Objects;
import java.util.function.Function;

/**
 * Explicit outcome container separating success values from typed domain errors.
 */
public final class Result<T, E> {

    private final T value;
    private final E error;
    private final boolean success;

    private Result(T value, E error, boolean success) {
        this.value = value;
        this.error = error;
        this.success = success;
    }

    public static <T, E> Result<T, E> success(T value) {
        return new Result<>(value, null, true);
    }

    public static <T, E> Result<T, E> failure(E error) {
        return new Result<>(null, Objects.requireNonNull(error, "error must not be null"), false);
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean isFailure() {
        return !success;
    }

    public T getValue() {
        if (!success) {
            throw new IllegalStateException("Result is failure: " + error);
        }
        return value;
    }

    public E getError() {
        if (success) {
            throw new IllegalStateException("Result is success");
        }
        return error;
    }

    public <R> Result<R, E> map(Function<T, R> mapper) {
        if (success) {
            return Result.success(mapper.apply(value));
        }
        return Result.failure(error);
    }
}
