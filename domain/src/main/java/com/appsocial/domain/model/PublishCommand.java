package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Immutable command representing a single post publish intent with pre-generated IDs (AD03, AD05).
 */
public final class PublishCommand {

    private final String operationId;
    private final String postId;
    private final String ownerUid;
    private final String caption;
    private final String localMediaPath;
    private final String mediaHash;
    private final String contentType;
    private final long byteSize;
    private final GeoLocation location;
    private final String payloadHash;
    private final long createdAtLocalMillis;
    private final PostMedia uploadedMedia;

    public PublishCommand(
            String operationId,
            String postId,
            String ownerUid,
            String caption,
            String localMediaPath,
            String mediaHash,
            String contentType,
            long byteSize,
            GeoLocation location,
            String payloadHash,
            long createdAtLocalMillis,
            PostMedia uploadedMedia
    ) {
        this.operationId = Objects.requireNonNull(operationId, "operationId must not be null");
        this.postId = Objects.requireNonNull(postId, "postId must not be null");
        this.ownerUid = Objects.requireNonNull(ownerUid, "ownerUid must not be null");
        this.caption = caption != null ? caption.trim() : "";
        this.localMediaPath = Objects.requireNonNull(localMediaPath, "localMediaPath must not be null");
        this.mediaHash = Objects.requireNonNull(mediaHash, "mediaHash must not be null");
        this.contentType = contentType != null ? contentType : "image/jpeg";
        this.byteSize = byteSize;
        this.location = location;
        this.payloadHash = Objects.requireNonNull(payloadHash, "payloadHash must not be null");
        this.createdAtLocalMillis = createdAtLocalMillis;
        this.uploadedMedia = uploadedMedia;
    }

    public String getOperationId() {
        return operationId;
    }

    public String getPostId() {
        return postId;
    }

    public String getOwnerUid() {
        return ownerUid;
    }

    public String getCaption() {
        return caption;
    }

    public String getLocalMediaPath() {
        return localMediaPath;
    }

    public String getMediaHash() {
        return mediaHash;
    }

    public String getContentType() {
        return contentType;
    }

    public long getByteSize() {
        return byteSize;
    }

    public GeoLocation getLocation() {
        return location;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public long getCreatedAtLocalMillis() {
        return createdAtLocalMillis;
    }

    public PostMedia getUploadedMedia() {
        return uploadedMedia;
    }

    public PublishCommand withUploadedMedia(PostMedia media) {
        return new PublishCommand(
                operationId,
                postId,
                ownerUid,
                caption,
                localMediaPath,
                mediaHash,
                contentType,
                byteSize,
                location,
                payloadHash,
                createdAtLocalMillis,
                media
        );
    }
}
