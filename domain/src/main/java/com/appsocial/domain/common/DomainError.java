package com.appsocial.domain.common;

import java.util.Objects;

/**
 * Standardized domain-level error returned across ports and use cases without leaking SDK exceptions.
 */
public final class DomainError {

    public enum Code {
        VALIDATION,
        UNAUTHORIZED,
        FORBIDDEN,
        NOT_SUPPORTED,
        NETWORK_UNAVAILABLE,
        TRANSIENT_SERVICE,
        LOCAL_STORAGE,
        MISSING_MEDIA,
        CONFLICT,
        CANCELLED
    }

    private final Code code;
    private final String message;
    private final String detail;

    public DomainError(Code code, String message) {
        this(code, message, null);
    }

    public DomainError(Code code, String message, String detail) {
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.message = message != null ? message : code.name();
        this.detail = detail;
    }

    public Code getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public String getDetail() {
        return detail;
    }

    public boolean isRetryable() {
        return code == Code.NETWORK_UNAVAILABLE || code == Code.TRANSIENT_SERVICE;
    }

    @Override
    public String toString() {
        return "DomainError{code=" + code + ", message='" + message + '\'' + '}';
    }
}
