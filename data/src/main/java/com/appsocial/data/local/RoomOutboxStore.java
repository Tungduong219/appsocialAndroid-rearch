package com.appsocial.data.local;

import com.appsocial.data.local.dao.OutboxDao;
import com.appsocial.data.local.entity.OutboxEntity;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.port.OutboxStore;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Room-backed durable OutboxStore enforcing U3 capacity limits and lease-guarded updates (IF08).
 */
public final class RoomOutboxStore implements OutboxStore {

    public static final int MAX_ACTIVE_RECORDS_PER_UID = 50;
    public static final long MAX_PENDING_MEDIA_BYTES_PER_UID = 50L * 1024L * 1024L;

    private final OutboxDao dao;
    private final Map<String, List<Callback<SendState>>> opObservers = new ConcurrentHashMap<>();
    private final Map<String, List<Callback<List<OutboxRecord>>>> ownerObservers = new ConcurrentHashMap<>();

    public RoomOutboxStore(OutboxDao dao) {
        this.dao = dao;
    }

    @Override
    public synchronized Result<OutboxRecord, DomainError> enqueueAtomically(OutboxRecord record) {
        try {
            int activeCount = dao.countActiveForOwner(record.getOwnerUid());
            if (activeCount >= MAX_ACTIVE_RECORDS_PER_UID) {
                return Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Hàng đợi đang chờ gửi đã đạt giới hạn 50 mục. Vui lòng hoàn tất hoặc hủy bớt."
                ));
            }
            long pendingBytes = computePendingBytes(record.getOwnerUid());
            if (record.getLocalMediaPath() != null) {
                File f = new File(record.getLocalMediaPath());
                if (!f.exists() || f.length() <= 0) {
                    return Result.failure(new DomainError(
                            DomainError.Code.MISSING_MEDIA,
                            "Không tìm thấy tệp ảnh cục bộ để lưu hàng đợi."
                    ));
                }
                if (pendingBytes + f.length() > MAX_PENDING_MEDIA_BYTES_PER_UID) {
                    return Result.failure(new DomainError(
                            DomainError.Code.LOCAL_STORAGE,
                            "Dung lượng ảnh chờ gửi vượt giới hạn 50 MiB."
                    ));
                }
            }
            OutboxEntity entity = toEntity(record);
            dao.insert(entity);
            notifyStateObservers(record);
            notifyOwnerObservers(record.getOwnerUid());
            return Result.success(record);
        } catch (Exception e) {
            return Result.failure(new DomainError(
                    DomainError.Code.LOCAL_STORAGE,
                    "Lỗi lưu hàng đợi cục bộ: " + e.getMessage()
            ));
        }
    }

    @Override
    public OutboxRecord findByOperationId(String operationId) {
        OutboxEntity entity = dao.findByOperationId(operationId);
        return entity != null ? toDomain(entity) : null;
    }

    @Override
    public List<OutboxRecord> findRunnableForOwner(String ownerUid, long nowMillis) {
        List<OutboxEntity> entities = dao.findRunnableEntitiesForOwner(ownerUid, nowMillis);
        List<OutboxRecord> records = new ArrayList<>(entities.size());
        for (OutboxEntity e : entities) {
            records.add(toDomain(e));
        }
        return records;
    }

    @Override
    public List<OutboxRecord> findActiveForOwner(String ownerUid) {
        List<OutboxEntity> entities = dao.findActiveEntitiesForOwner(ownerUid);
        List<OutboxRecord> records = new ArrayList<>(entities.size());
        for (OutboxEntity e : entities) {
            records.add(toDomain(e));
        }
        return records;
    }

    @Override
    public boolean claimLease(String operationId, String ownerUid, String leaseToken, long nowMillis, long ttlMillis) {
        return dao.claimLeaseAtomically(operationId, ownerUid, leaseToken, nowMillis, ttlMillis);
    }

    @Override
    public boolean updateStatusWithLease(
            String operationId,
            String leaseToken,
            OutboxStatus status,
            int attempt,
            long nextAttemptAtMillis,
            String errorCode,
            String errorMessage
    ) {
        boolean release = status == OutboxStatus.RETRY_WAIT
                || status == OutboxStatus.NEEDS_ACTION
                || status == OutboxStatus.CONFIRMED
                || status == OutboxStatus.CANCELLED;
        int updated = dao.updateStatusWithLease(
                operationId,
                leaseToken,
                status.name(),
                attempt,
                nextAttemptAtMillis,
                errorCode,
                errorMessage,
                release ? 1 : 0
        );
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean saveMediaCheckpointWithLease(String operationId, String leaseToken, PostMedia uploadedMedia) {
        int updated = dao.saveMediaCheckpointWithLease(
                operationId,
                leaseToken,
                uploadedMedia.getObjectPath(),
                uploadedMedia.getGeneration(),
                uploadedMedia.getMediaHash()
        );
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean confirmTerminalWithLease(String operationId, String leaseToken, OutboxStatus terminalStatus) {
        int updated = dao.confirmTerminalWithLease(operationId, leaseToken, terminalStatus.name());
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean requestCancel(String operationId, String ownerUid) {
        int updated = dao.requestCancel(operationId, ownerUid);
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean confirmTerminalFromReconcile(String operationId, OutboxStatus terminalStatus) {
        int updated = dao.confirmTerminalDirect(operationId, terminalStatus.name());
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean resetForManualRetry(String operationId, String ownerUid, long nowMillis) {
        int updated = dao.resetForManualRetry(operationId, ownerUid, nowMillis);
        if (updated == 1) {
            OutboxRecord latest = findByOperationId(operationId);
            if (latest != null) {
                notifyStateObservers(latest);
                notifyOwnerObservers(latest.getOwnerUid());
            }
            return true;
        }
        return false;
    }

    @Override
    public void deleteTerminalRecord(String operationId) {
        dao.deleteTerminalRecord(operationId);
    }

    @Override
    public Subscription observeState(String operationId, Callback<SendState> observer) {
        List<Callback<SendState>> list = opObservers.computeIfAbsent(operationId, k -> new CopyOnWriteArrayList<>());
        list.add(observer);
        OutboxRecord current = findByOperationId(operationId);
        if (current != null) {
            observer.onComplete(toSendState(current));
        }
        return () -> list.remove(observer);
    }

    @Override
    public Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer) {
        List<Callback<List<OutboxRecord>>> list = ownerObservers.computeIfAbsent(ownerUid, k -> new CopyOnWriteArrayList<>());
        list.add(observer);
        observer.onComplete(findActiveForOwner(ownerUid));
        return () -> list.remove(observer);
    }

    private long computePendingBytes(String ownerUid) {
        long total = 0L;
        for (OutboxDao.OutboxRecordRow row : dao.findActiveRaw(ownerUid)) {
            if (row.localMediaPath != null) {
                File f = new File(row.localMediaPath);
                if (f.exists()) {
                    total += f.length();
                }
            }
        }
        return total;
    }

    private void notifyStateObservers(OutboxRecord record) {
        List<Callback<SendState>> list = opObservers.get(record.getOperationId());
        if (list == null || list.isEmpty()) {
            return;
        }
        SendState state = toSendState(record);
        for (Callback<SendState> cb : list) {
            cb.onComplete(state);
        }
    }

    private void notifyOwnerObservers(String ownerUid) {
        List<Callback<List<OutboxRecord>>> list = ownerObservers.get(ownerUid);
        if (list == null || list.isEmpty()) {
            return;
        }
        List<OutboxRecord> active = findActiveForOwner(ownerUid);
        for (Callback<List<OutboxRecord>> cb : list) {
            cb.onComplete(active);
        }
    }

    public static SendState toSendState(OutboxRecord record) {
        DomainError error = null;
        if (record.getLastErrorCode() != null) {
            try {
                error = new DomainError(DomainError.Code.valueOf(record.getLastErrorCode()), record.getLastErrorMessage());
            } catch (IllegalArgumentException ignored) {
                error = new DomainError(DomainError.Code.TRANSIENT_SERVICE, record.getLastErrorMessage());
            }
        }
        String label;
        switch (record.getStatus()) {
            case PENDING: label = "Đang chờ gửi..."; break;
            case UPLOADING_MEDIA: label = "Đang tải ảnh lên..."; break;
            case COMMITTING: label = "Đang xác nhận máy chủ..."; break;
            case RETRY_WAIT: label = "Mất kết nối — sẽ tự động thử lại"; break;
            case NEEDS_ACTION: label = record.getLastErrorMessage() != null ? record.getLastErrorMessage() : "Cần kiểm tra lại"; break;
            case CANCELLING: label = "Đang hủy lệnh..."; break;
            case CONFIRMED: label = "Đã đăng thành công"; break;
            case CANCELLED: label = "Đã hủy"; break;
            default: label = "Bản nháp"; break;
        }
        return new SendState(record.getOperationId(), record.getEntityId(), record.getStatus(), label, error);
    }

    private static OutboxEntity toEntity(OutboxRecord r) {
        OutboxEntity e = new OutboxEntity();
        e.operationId = r.getOperationId();
        e.ownerUid = r.getOwnerUid();
        e.entityId = r.getEntityId();
        e.type = r.getType().name();
        e.payloadJson = r.getPayloadJson();
        e.payloadHash = r.getPayloadHash();
        e.localMediaPath = r.getLocalMediaPath();
        e.uploadedObjectPath = r.getUploadedObjectPath();
        e.uploadedGeneration = r.getUploadedGeneration();
        e.uploadedMediaHash = r.getUploadedMediaHash();
        e.status = r.getStatus().name();
        e.attempt = r.getAttempt();
        e.nextAttemptAtMillis = r.getNextAttemptAtMillis();
        e.leaseToken = r.getLeaseToken();
        e.leaseUntilMillis = r.getLeaseUntilMillis();
        e.cancelRequested = r.isCancelRequested();
        e.accountEpoch = r.getAccountEpoch();
        e.lastErrorCode = r.getLastErrorCode();
        e.lastErrorMessage = r.getLastErrorMessage();
        e.createdAtLocalMillis = r.getCreatedAtLocalMillis();
        return e;
    }

    private static OutboxRecord toDomain(OutboxEntity e) {
        return new OutboxRecord(
                e.operationId,
                e.ownerUid,
                e.entityId,
                OutboxRecord.Type.valueOf(e.type),
                e.payloadJson,
                e.payloadHash,
                e.localMediaPath,
                e.uploadedObjectPath,
                e.uploadedGeneration,
                e.uploadedMediaHash,
                OutboxStatus.valueOf(e.status),
                e.attempt,
                e.nextAttemptAtMillis,
                e.leaseToken,
                e.leaseUntilMillis,
                e.cancelRequested,
                e.accountEpoch,
                e.lastErrorCode,
                e.lastErrorMessage,
                e.createdAtLocalMillis
        );
    }
}
