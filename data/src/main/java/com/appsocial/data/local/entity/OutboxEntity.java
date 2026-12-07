package com.appsocial.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "outbox_records",
        indices = {
                @Index(value = {"ownerUid"}),
                @Index(value = {"ownerUid", "status"})
        }
)
public class OutboxEntity {

    @PrimaryKey
    @NonNull
    public String operationId;

    @NonNull
    public String ownerUid;

    @NonNull
    public String entityId;

    @NonNull
    public String type;

    @NonNull
    public String payloadJson;

    @NonNull
    public String payloadHash;

    public String localMediaPath;
    public String uploadedObjectPath;
    public String uploadedGeneration;
    public String uploadedMediaHash;

    @NonNull
    public String status;

    public int attempt;
    public long nextAttemptAtMillis;
    public String leaseToken;
    public long leaseUntilMillis;
    public boolean cancelRequested;
    public long accountEpoch;
    public String lastErrorCode;
    public String lastErrorMessage;
    public long createdAtLocalMillis;
}
