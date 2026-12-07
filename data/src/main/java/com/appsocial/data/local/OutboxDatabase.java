package com.appsocial.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import com.appsocial.data.local.dao.DraftDao;
import com.appsocial.data.local.dao.OutboxDao;
import com.appsocial.data.local.entity.DraftEntity;
import com.appsocial.data.local.entity.OutboxEntity;

@Database(entities = {OutboxEntity.class, DraftEntity.class}, version = 1, exportSchema = false)
public abstract class OutboxDatabase extends RoomDatabase {

    public static final String DB_NAME = "app_social_outbox.db";

    public abstract OutboxDao outboxDao();

    public abstract DraftDao draftDao();

    public static OutboxDatabase create(Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), OutboxDatabase.class, DB_NAME)
                .fallbackToDestructiveMigration()
                .build();
    }
}
