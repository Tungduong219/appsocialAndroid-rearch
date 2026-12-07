package com.appsocial.domain.model;

/**
 * Friend request domain model mapped to friendRequests/{requestId} (MV3).
 */
public final class FriendRequest {

    public enum Status {
        PENDING,
        ACCEPTED
    }

    private final String requestId;
    private final String fromUid;
    private final String toUid;
    private final String fromDisplayName;
    private final String fromAvatarObjectPath;
    private final Status status;
    private final long createdAtMillis;

    public FriendRequest(
            String requestId,
            String fromUid,
            String toUid,
            String fromDisplayName,
            String fromAvatarObjectPath,
            Status status,
            long createdAtMillis
    ) {
        this.requestId = requestId;
        this.fromUid = fromUid;
        this.toUid = toUid;
        this.fromDisplayName = fromDisplayName != null ? fromDisplayName : "";
        this.fromAvatarObjectPath = fromAvatarObjectPath;
        this.status = status != null ? status : Status.PENDING;
        this.createdAtMillis = createdAtMillis;
    }

    public String getRequestId() { return requestId; }
    public String getFromUid() { return fromUid; }
    public String getToUid() { return toUid; }
    public String getFromDisplayName() { return fromDisplayName; }
    public String getFromAvatarObjectPath() { return fromAvatarObjectPath; }
    public Status getStatus() { return status; }
    public long getCreatedAtMillis() { return createdAtMillis; }
}
