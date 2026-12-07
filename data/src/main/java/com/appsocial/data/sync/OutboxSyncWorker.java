package com.appsocial.data.sync;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;

/**
 * WorkManager recovery path resuming pending Outbox operations when connectivity returns (AD07).
 * Never used to guarantee the 3-second real-time NFR target (AD07, Section 4.3.2).
 */
public final class OutboxSyncWorker extends Worker {

    public static final String KEY_OWNER_UID = "owner_uid";
    private static final String UNIQUE_WORK_PREFIX = "outbox_sync_";

    public interface DependencyBridge {
        SyncCoordinator getSyncCoordinator();
        AuthGateway getAuthGateway();
    }

    public OutboxSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context app = getApplicationContext();
        if (!(app instanceof DependencyBridge)) {
            return Result.failure();
        }
        DependencyBridge bridge = (DependencyBridge) app;
        Session session = bridge.getAuthGateway().currentSession();
        String requestedUid = getInputData().getString(KEY_OWNER_UID);
        if (session == null || requestedUid == null || !requestedUid.equals(session.getUid())) {
            // Never process another UID's outbox records (RK5, Section 4.3.4)
            return Result.success();
        }
        boolean completed = bridge.getSyncCoordinator().processPendingBlocking(requestedUid);
        return completed ? Result.success() : Result.retry();
    }

    public static void enqueueForOwner(Context context, String ownerUid) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        Data input = new Data.Builder()
                .putString(KEY_OWNER_UID, ownerUid)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(OutboxSyncWorker.class)
                .setConstraints(constraints)
                .setInputData(input)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(UNIQUE_WORK_PREFIX + ownerUid, ExistingWorkPolicy.REPLACE, request);
    }
}
