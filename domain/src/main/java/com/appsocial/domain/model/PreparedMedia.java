package com.appsocial.domain.model;

/**
 * Local prepared image file ready to be copied/enqueued into Outbox without exceeding Firestore limits.
 */
public final class PreparedMedia {

    private final String localPath;
    private final String mediaHash;
    private final String contentType;
    private final long byteSize;

    public PreparedMedia(String localPath, String mediaHash, String contentType, long byteSize) {
        this.localPath = localPath;
        this.mediaHash = mediaHash;
        this.contentType = contentType;
        this.byteSize = byteSize;
    }

    public String getLocalPath() { return localPath; }
    public String getMediaHash() { return mediaHash; }
    public String getContentType() { return contentType; }
    public long getByteSize() { return byteSize; }
}
