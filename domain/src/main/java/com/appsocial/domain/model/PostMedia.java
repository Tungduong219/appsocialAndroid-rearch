package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Immutable Cloud Storage metadata verified by PublishService before committing a Post.
 */
public final class PostMedia {

    private final String objectPath;
    private final String generation;
    private final String mediaHash;
    private final String contentType;
    private final long byteSize;

    public PostMedia(
            String objectPath,
            String generation,
            String mediaHash,
            String contentType,
            long byteSize
    ) {
        this.objectPath = Objects.requireNonNull(objectPath, "objectPath must not be null");
        this.generation = Objects.requireNonNull(generation, "generation must not be null");
        this.mediaHash = Objects.requireNonNull(mediaHash, "mediaHash must not be null");
        this.contentType = Objects.requireNonNull(contentType, "contentType must not be null");
        this.byteSize = byteSize;
    }

    public String getObjectPath() {
        return objectPath;
    }

    public String getGeneration() {
        return generation;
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
}
