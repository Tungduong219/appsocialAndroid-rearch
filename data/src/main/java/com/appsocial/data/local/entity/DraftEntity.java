package com.appsocial.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "draft_records")
public class DraftEntity {

    @PrimaryKey
    @NonNull
    public String ownerUid;

    @NonNull
    public String draftId;

    public long version;
    public String caption;
    public String localMediaPath;
    public boolean attachLocation;
    public Double latitude;
    public Double longitude;
    public Float accuracyMeters;
    public Long locationCapturedAtMillis;
    public String placeName;
    public long updatedAtMillis;
}
