package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Deterministic Cloud Storage reference for create-only media upload (IF04).
 */
public final class MediaRef {

    private final String ownerUid;
    private final String postId;
    private final String mediaHash;
    private final String contentType;
    private final long byteSize;

    public MediaRef(String ownerUid, String postId, String mediaHash, String contentType, long byteSize) {
        this.ownerUid = Objects.requireNonNull(ownerUid, "ownerUid must not be null");
        this.postId = Objects.requireNonNull(postId, "postId must not be null");
        this.mediaHash = Objects.requireNonNull(mediaHash, "mediaHash must not be null");
        this.contentType = contentType != null ? contentType : "image/jpeg";
        this.byteSize = byteSize;
    }

    public String getOwnerUid() { return ownerUid; }
    public String getPostId() { return postId; }
    public String getMediaHash() { return mediaHash; }
    public String getContentType() { return contentType; }
    public long getByteSize() { return byteSize; }

    public String expectedObjectPath() {
        return "users/" + ownerUid + "/posts/" + postId + "/image";
    }
}
