package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Domain representation of a published moment post (MV3).
 */
public final class Post {

    public enum Status {
        PUBLISHED,
        DELETED
    }

    private final String postId;
    private final String authorUid;
    private final String authorDisplayName;
    private final String authorAvatarObjectPath;
    private final String operationId;
    private final String payloadHash;
    private final PostMedia media;
    private final String caption;
    private final GeoLocation location;
    private final long createdAtMillis;
    private final Status status;
    private final int reactionCount;
    private final String viewerReaction;
    private final int commentCount;

    public Post(
            String postId,
            String authorUid,
            String authorDisplayName,
            String authorAvatarObjectPath,
            String operationId,
            String payloadHash,
            PostMedia media,
            String caption,
            GeoLocation location,
            long createdAtMillis,
            Status status,
            int reactionCount,
            String viewerReaction,
            int commentCount
    ) {
        this.postId = Objects.requireNonNull(postId, "postId must not be null");
        this.authorUid = Objects.requireNonNull(authorUid, "authorUid must not be null");
        this.authorDisplayName = authorDisplayName != null ? authorDisplayName : "";
        this.authorAvatarObjectPath = authorAvatarObjectPath;
        this.operationId = operationId;
        this.payloadHash = payloadHash;
        this.media = media;
        this.caption = caption != null ? caption : "";
        this.location = location;
        this.createdAtMillis = createdAtMillis;
        this.status = status != null ? status : Status.PUBLISHED;
        this.reactionCount = reactionCount;
        this.viewerReaction = viewerReaction;
        this.commentCount = commentCount;
    }

    public String getPostId() {
        return postId;
    }

    public String getAuthorUid() {
        return authorUid;
    }

    public String getAuthorDisplayName() {
        return authorDisplayName;
    }

    public String getAuthorAvatarObjectPath() {
        return authorAvatarObjectPath;
    }

    public String getOperationId() {
        return operationId;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public PostMedia getMedia() {
        return media;
    }

    public String getCaption() {
        return caption;
    }

    public GeoLocation getLocation() {
        return location;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public Status getStatus() {
        return status;
    }

    public int getReactionCount() {
        return reactionCount;
    }

    public String getViewerReaction() {
        return viewerReaction;
    }

    public int getCommentCount() {
        return commentCount;
    }
}
