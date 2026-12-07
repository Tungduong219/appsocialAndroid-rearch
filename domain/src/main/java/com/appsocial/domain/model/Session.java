package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Authenticated user session tagged with an accountEpoch to drop stale callbacks on logout/re-login.
 */
public final class Session {

    private final String uid;
    private final String email;
    private final long accountEpoch;

    public Session(String uid, String email, long accountEpoch) {
        this.uid = Objects.requireNonNull(uid, "uid must not be null");
        this.email = email != null ? email : "";
        this.accountEpoch = accountEpoch;
    }

    public String getUid() {
        return uid;
    }

    public String getEmail() {
        return email;
    }

    public long getAccountEpoch() {
        return accountEpoch;
    }
}
