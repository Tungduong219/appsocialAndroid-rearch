package com.appsocial.data.local;

import com.appsocial.data.local.dao.DraftDao;
import com.appsocial.data.local.entity.DraftEntity;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.DraftPost;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.port.DraftStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sequential Room-backed DraftStore reporting "saved" only after durable disk ACK (AD06).
 */
public final class RoomDraftStore implements DraftStore {

    private final DraftDao draftDao;
    private final ExecutorService sequentialExecutor = Executors.newSingleThreadExecutor();

    public RoomDraftStore(DraftDao draftDao) {
        this.draftDao = draftDao;
    }

    @Override
    public void saveDraftSequentially(DraftPost draft, Callback<Result<DraftPost, DomainError>> callback) {
        sequentialExecutor.execute(() -> {
            try {
                DraftEntity entity = new DraftEntity();
                entity.ownerUid = draft.getOwnerUid();
                entity.draftId = draft.getDraftId();
                entity.version = draft.getVersion();
                entity.caption = draft.getCaption();
                entity.localMediaPath = draft.getLocalMediaPath();
                entity.attachLocation = draft.isAttachLocation();
                if (draft.getLocation() != null) {
                    entity.latitude = draft.getLocation().getLatitude();
                    entity.longitude = draft.getLocation().getLongitude();
                    entity.accuracyMeters = draft.getLocation().getAccuracyMeters();
                    entity.locationCapturedAtMillis = draft.getLocation().getCapturedAtMillis();
                    entity.placeName = draft.getLocation().getPlaceName();
                }
                entity.updatedAtMillis = draft.getUpdatedAtMillis();
                draftDao.upsert(entity);
                callback.onComplete(Result.success(draft));
            } catch (Exception e) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Lỗi lưu bản nháp: " + e.getMessage()
                )));
            }
        });
    }

    @Override
    public void loadLatestDraft(String ownerUid, Callback<Result<DraftPost, DomainError>> callback) {
        sequentialExecutor.execute(() -> {
            try {
                DraftEntity entity = draftDao.findByOwnerUid(ownerUid);
                if (entity == null) {
                    callback.onComplete(Result.success(null));
                    return;
                }
                GeoLocation loc = null;
                if (entity.latitude != null && entity.longitude != null) {
                    loc = new GeoLocation(
                            entity.latitude,
                            entity.longitude,
                            entity.accuracyMeters != null ? entity.accuracyMeters : 0f,
                            entity.locationCapturedAtMillis != null ? entity.locationCapturedAtMillis : 0L,
                            entity.placeName
                    );
                }
                callback.onComplete(Result.success(new DraftPost(
                        entity.draftId,
                        entity.ownerUid,
                        entity.version,
                        entity.caption,
                        entity.localMediaPath,
                        entity.attachLocation,
                        loc,
                        entity.updatedAtMillis
                )));
            } catch (Exception e) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Lỗi đọc bản nháp: " + e.getMessage()
                )));
            }
        });
    }

    @Override
    public void clearDraft(String ownerUid, Callback<Result<Void, DomainError>> callback) {
        sequentialExecutor.execute(() -> {
            try {
                draftDao.deleteByOwnerUid(ownerUid);
                callback.onComplete(Result.success(null));
            } catch (Exception e) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Lỗi xóa bản nháp: " + e.getMessage()
                )));
            }
        });
    }
}
