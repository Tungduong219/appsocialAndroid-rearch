package com.appsocial.domain.model;

/**
 * Minimal searchable user projection from profileSearch/{uid} (AD01, U4).
 */
public final class UserSummary {

    public enum RelationState {
        NONE,
        FRIEND,
        REQUEST_SENT,
        REQUEST_RECEIVED,
        SELF
    }

    private final String uid;
    private final String displayName;
    private final String avatarObjectPath;
    private final RelationState relationState;

    public UserSummary(
            String uid,
            String displayName,
            String avatarObjectPath,
            RelationState relationState
    ) {
        this.uid = uid;
        this.displayName = displayName != null ? displayName : "";
        this.avatarObjectPath = avatarObjectPath;
        this.relationState = relationState != null ? relationState : RelationState.NONE;
    }

    public String getUid() { return uid; }
    public String getDisplayName() { return displayName; }
    public String getAvatarObjectPath() { return avatarObjectPath; }
    public RelationState getRelationState() { return relationState; }
}
