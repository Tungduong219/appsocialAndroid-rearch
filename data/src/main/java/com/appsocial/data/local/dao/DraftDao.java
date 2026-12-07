package com.appsocial.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.appsocial.data.local.entity.DraftEntity;

@Dao
public interface DraftDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DraftEntity entity);

    @Query("SELECT * FROM draft_records WHERE ownerUid = :ownerUid LIMIT 1")
    DraftEntity findByOwnerUid(String ownerUid);

    @Query("DELETE FROM draft_records WHERE ownerUid = :ownerUid")
    void deleteByOwnerUid(String ownerUid);
}
