package com.appsocial.domain.model;

/**
 * Local draft persisted sequentially per UID before the user confirms publishing (AD06).
 */
public final class DraftPost {

    private final String draftId;
    private final String ownerUid;
    private final long version;
    private final String caption;
    private final String localMediaPath;
    private final boolean attachLocation;
    private final GeoLocation location;
    private final long updatedAtMillis;

    public DraftPost(
            String draftId,
            String ownerUid,
            long version,
            String caption,
            String localMediaPath,
            boolean attachLocation,
            GeoLocation location,
            long updatedAtMillis
    ) {
        this.draftId = draftId;
        this.ownerUid = ownerUid;
        this.version = version;
        this.caption = caption != null ? caption : "";
        this.localMediaPath = localMediaPath;
        this.attachLocation = attachLocation;
        this.location = location;
        this.updatedAtMillis = updatedAtMillis;
    }

    public String getDraftId() {
        return draftId;
    }

    public String getOwnerUid() {
        return ownerUid;
    }

    public long getVersion() {
        return version;
    }

    public String getCaption() {
        return caption;
    }

    public String getLocalMediaPath() {
        return localMediaPath;
    }

    public boolean isAttachLocation() {
        return attachLocation;
    }

    public GeoLocation getLocation() {
        return location;
    }

    public long getUpdatedAtMillis() {
        return updatedAtMillis;
    }
}
