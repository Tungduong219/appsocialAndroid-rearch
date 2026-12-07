package com.appsocial.presentation.compose;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.IdGenerator;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.LightController;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.DraftPost;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.model.LightAdjustment;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.PreparedMedia;
import com.appsocial.domain.model.PrivacyState;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.CameraPort;
import com.appsocial.domain.port.DeviceCapabilitiesPort;
import com.appsocial.domain.port.DraftStore;
import com.appsocial.domain.port.GeocoderPort;
import com.appsocial.domain.port.LocationPort;
import com.appsocial.domain.port.MediaPrepPort;
import com.appsocial.domain.port.PublishQueuePort;
import com.appsocial.domain.usecase.post.CancelOrDeletePostUseCase;
import com.appsocial.domain.usecase.post.PublishPostUseCase;

/**
 * MVVM ViewModel for QT2 Compose/Camera + QT6 Privacy + QT7 Light adaptation + CV2 Outbox states.
 */
public final class ComposeViewModel extends ViewModel {

    public static final class UiState {
        public final boolean previewMode;
        public final String localPreviewPath;
        public final PreparedMedia preparedMedia;
        public final String caption;
        public final GeoLocation location;
        public final String locationLabel;
        public final boolean attachLocation;
        public final LightAdjustment lightAdjustment;
        public final PrivacyState privacyState;
        public final String capabilityNotice;
        public final SendState sendState;
        public final String draftStatus;
        public final String toastMessage;
        public final boolean promptDeleteAfterCommit;

        public UiState(
                boolean previewMode,
                String localPreviewPath,
                PreparedMedia preparedMedia,
                String caption,
                GeoLocation location,
                String locationLabel,
                boolean attachLocation,
                LightAdjustment lightAdjustment,
                PrivacyState privacyState,
                String capabilityNotice,
                SendState sendState,
                String draftStatus,
                String toastMessage,
                boolean promptDeleteAfterCommit
        ) {
            this.previewMode = previewMode;
            this.localPreviewPath = localPreviewPath;
            this.preparedMedia = preparedMedia;
            this.caption = caption;
            this.location = location;
            this.locationLabel = locationLabel;
            this.attachLocation = attachLocation;
            this.lightAdjustment = lightAdjustment;
            this.privacyState = privacyState;
            this.capabilityNotice = capabilityNotice;
            this.sendState = sendState;
            this.draftStatus = draftStatus;
            this.toastMessage = toastMessage;
            this.promptDeleteAfterCommit = promptDeleteAfterCommit;
        }
    }

    private final AuthGateway authGateway;
    private final DeviceCapabilitiesPort capabilitiesPort;
    private final CameraPort cameraPort;
    private final MediaPrepPort mediaPrepPort;
    private final LocationPort locationPort;
    private final GeocoderPort geocoderPort;
    private final DraftStore draftStore;
    private final PublishQueuePort queuePort;
    private final PublishPostUseCase publishPostUseCase;
    private final CancelOrDeletePostUseCase cancelOrDeletePostUseCase;
    private final PrivacyController privacyController;
    private final LightController lightController;
    private final IdGenerator idGenerator;

    private final MutableLiveData<UiState> uiState;
    private Subscription lightSub = Subscription.NO_OP;
    private Subscription privacySub = Subscription.NO_OP;
    private Subscription outboxSub = Subscription.NO_OP;

    private long draftVersion = 0L;
    private boolean manualPrivacyOn = false;
    private String draftId = null;

    public ComposeViewModel(
            AuthGateway authGateway,
            DeviceCapabilitiesPort capabilitiesPort,
            CameraPort cameraPort,
            MediaPrepPort mediaPrepPort,
            LocationPort locationPort,
            GeocoderPort geocoderPort,
            DraftStore draftStore,
            PublishQueuePort queuePort,
            PublishPostUseCase publishPostUseCase,
            CancelOrDeletePostUseCase cancelOrDeletePostUseCase,
            PrivacyController privacyController,
            LightController lightController,
            IdGenerator idGenerator
    ) {
        this.authGateway = authGateway;
        this.capabilitiesPort = capabilitiesPort;
        this.cameraPort = cameraPort;
        this.mediaPrepPort = mediaPrepPort;
        this.locationPort = locationPort;
        this.geocoderPort = geocoderPort;
        this.draftStore = draftStore;
        this.queuePort = queuePort;
        this.publishPostUseCase = publishPostUseCase;
        this.cancelOrDeletePostUseCase = cancelOrDeletePostUseCase;
        this.privacyController = privacyController;
        this.lightController = lightController;
        this.idGenerator = idGenerator;

        DeviceCapabilities caps = capabilitiesPort.getCapabilities();
        String notice = buildCapabilityNotice(caps);

        this.uiState = new MutableLiveData<>(new UiState(
                false, null, null, "", null, "Chưa đính kèm vị trí",
                false, null, privacyController.getCurrentState(), notice, null, null, null, false
        ));

        lightSub = lightController.observe(adj -> {
            UiState cur = current();
            update(new UiState(
                    cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                    cur.location, cur.locationLabel, cur.attachLocation, adj,
                    cur.privacyState, cur.capabilityNotice, cur.sendState, cur.draftStatus, null, false
            ));
        });

        privacySub = privacyController.observeState(ps -> {
            UiState cur = current();
            update(new UiState(
                    cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                    cur.location, cur.locationLabel, cur.attachLocation, cur.lightAdjustment,
                    ps, cur.capabilityNotice, cur.sendState, cur.draftStatus, null, false
            ));
        });

        restoreDraftIfPresent();
    }

    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public boolean hasCameraFeature() {
        return capabilitiesPort.getCapabilities().hasCamera();
    }

    public boolean hasLocationPermission() {
        return locationPort.hasLocationPermission();
    }

    public void startCameraLightSession() {
        lightController.startSession();
    }

    public void setCameraReady(boolean ready) {
        lightController.setCameraReady(ready);
    }

    public void closeCameraLightSession() {
        lightController.close();
        locationPort.cancelPending();
        geocoderPort.cancelPending();
    }

    public void toggleManualPrivacy() {
        manualPrivacyOn = !manualPrivacyOn;
        privacyController.setManualProtected(manualPrivacyOn);
    }

    public void switchCameraLens() {
        cameraPort.switchLens(res -> {
            if (res.isFailure()) {
                postToast(res.getError().getMessage());
            }
        });
    }

    public void capturePhoto() {
        cameraPort.capturePhoto(res -> {
            if (res.isFailure()) {
                postToast(res.getError().getMessage());
                return;
            }
            onImageSelected(res.getValue());
        });
    }

    public void onImageSelected(String sourceUriOrPath) {
        Session session = authGateway.currentSession();
        if (session == null) {
            postToast("Bạn cần đăng nhập.");
            return;
        }
        String tempPostId = idGenerator.nextId();
        mediaPrepPort.preparePostImage(sourceUriOrPath, session.getUid(), tempPostId, res -> {
            if (res.isFailure()) {
                postToast(res.getError().getMessage());
                return;
            }
            PreparedMedia media = res.getValue();
            UiState cur = current();
            update(new UiState(
                    true,
                    media.getLocalPath(),
                    media,
                    cur.caption,
                    cur.location,
                    cur.locationLabel,
                    cur.attachLocation,
                    cur.lightAdjustment,
                    cur.privacyState,
                    cur.capabilityNotice,
                    null,
                    "Đang lưu nháp...",
                    null,
                    false
            ));
            saveDraftInternal(cur.caption, media.getLocalPath(), cur.attachLocation, cur.location);
            fetchLocation();
        });
    }

    public void fetchLocation() {
        if (!locationPort.hasLocationPermission()) {
            setLocationState(null, "Không có quyền vị trí (nhấn Bỏ vị trí hoặc chọn bản đồ)", false);
            return;
        }
        setLocationState(current().location, "Đang lấy vị trí...", true);
        locationPort.getCurrentLocation(res -> {
            if (res.isFailure()) {
                setLocationState(null, "Không xác định được vị trí", false);
                return;
            }
            GeoLocation loc = res.getValue();
            setLocationState(loc, String.format(java.util.Locale.US, "%.4f, %.4f", loc.getLatitude(), loc.getLongitude()), true);
            geocoderPort.reverseGeocode(loc.getLatitude(), loc.getLongitude(), geoRes -> {
                if (geoRes.isSuccess()) {
                    GeoLocation named = loc.withPlaceName(geoRes.getValue());
                    setLocationState(named, geoRes.getValue(), true);
                    UiState cur = current();
                    saveDraftInternal(cur.caption, cur.localPreviewPath, true, named);
                }
            });
        });
    }

    public void onManualMapPicked(double lat, double lng) {
        GeoLocation loc = new GeoLocation(lat, lng, 0f, System.currentTimeMillis(), null);
        setLocationState(loc, "Đang tải địa chỉ...", true);
        geocoderPort.reverseGeocode(lat, lng, geoRes -> {
            GeoLocation resolved = geoRes.isSuccess() ? loc.withPlaceName(geoRes.getValue()) : loc;
            String label = geoRes.isSuccess()
                    ? geoRes.getValue()
                    : String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng);
            setLocationState(resolved, label, true);
            UiState cur = current();
            saveDraftInternal(cur.caption, cur.localPreviewPath, true, resolved);
        });
    }

    public void skipLocation() {
        locationPort.cancelPending();
        geocoderPort.cancelPending();
        setLocationState(null, "Không đính kèm vị trí", false);
        UiState cur = current();
        saveDraftInternal(cur.caption, cur.localPreviewPath, false, null);
    }

    public void onCaptionChanged(String caption) {
        UiState cur = current();
        if (caption.equals(cur.caption)) {
            return;
        }
        update(new UiState(
                cur.previewMode, cur.localPreviewPath, cur.preparedMedia, caption,
                cur.location, cur.locationLabel, cur.attachLocation, cur.lightAdjustment,
                cur.privacyState, cur.capabilityNotice, cur.sendState, "Đang lưu nháp...", null, false
        ));
        saveDraftInternal(caption, cur.localPreviewPath, cur.attachLocation, cur.location);
    }

    public void resetPreview() {
        Session session = authGateway.currentSession();
        if (session != null) {
            draftStore.clearDraft(session.getUid(), r -> {});
        }
        UiState cur = current();
        update(new UiState(
                false, null, null, "", null, "Chưa đính kèm vị trí",
                false, cur.lightAdjustment, cur.privacyState, cur.capabilityNotice, null, null, null, false
        ));
    }

    public void publish(String caption) {
        UiState cur = current();
        GeoLocation chosenLoc = cur.attachLocation ? cur.location : null;
        publishPostUseCase.execute(cur.preparedMedia, caption, chosenLoc, result -> {
            if (result.isFailure()) {
                postToast(result.getError().getMessage());
                return;
            }
            String opId = result.getValue().getOperationId();
            Session session = authGateway.currentSession();
            if (session != null) {
                draftStore.clearDraft(session.getUid(), ignored -> {});
            }
            outboxSub.close();
            outboxSub = publishPostUseCase.observe(opId, sendState -> {
                UiState latest = current();
                if (sendState.getStatus() == OutboxStatus.CONFIRMED) {
                    update(new UiState(
                            false, null, null, "", null, "Chưa đính kèm vị trí",
                            false, latest.lightAdjustment, latest.privacyState, latest.capabilityNotice,
                            sendState, null, "Đã đăng bài thành công!", false
                    ));
                } else if (sendState.getStatus() == OutboxStatus.CANCELLED) {
                    update(new UiState(
                            false, null, null, "", null, "Chưa đính kèm vị trí",
                            false, latest.lightAdjustment, latest.privacyState, latest.capabilityNotice,
                            sendState, null, "Đã hủy bài đăng.", false
                    ));
                } else {
                    update(new UiState(
                            latest.previewMode, latest.localPreviewPath, latest.preparedMedia, latest.caption,
                            latest.location, latest.locationLabel, latest.attachLocation, latest.lightAdjustment,
                            latest.privacyState, latest.capabilityNotice, sendState, null, null, false
                    ));
                }
            });
        });
    }

    public void cancelActiveSend() {
        SendState ss = current().sendState;
        if (ss == null) return;
        cancelOrDeletePostUseCase.cancelPending(ss.getOperationId(), res -> {
            if (res.isFailure()) {
                postToast(res.getError().getMessage());
                return;
            }
            if (res.getValue() == CancelOutcome.ALREADY_COMMITTED) {
                UiState cur = current();
                update(new UiState(
                        cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                        cur.location, cur.locationLabel, cur.attachLocation, cur.lightAdjustment,
                        cur.privacyState, cur.capabilityNotice, cur.sendState, cur.draftStatus,
                        "Bài đã được công bố lên máy chủ.", true
                ));
            }
        });
    }

    public void confirmDeleteCommittedPost() {
        SendState ss = current().sendState;
        if (ss == null) return;
        cancelOrDeletePostUseCase.deletePublishedPost(ss.getEntityId(), ss.getOperationId(), res -> {
            if (res.isSuccess()) {
                resetPreview();
                postToast("Đã xóa bài viết khỏi máy chủ.");
            } else {
                postToast(res.getError().getMessage());
            }
        });
    }

    public void retryActiveSend() {
        SendState ss = current().sendState;
        if (ss == null) return;
        queuePort.retry(ss.getOperationId(), res -> {
            if (res.isFailure()) {
                postToast(res.getError().getMessage());
            }
        });
    }

    private void restoreDraftIfPresent() {
        Session session = authGateway.currentSession();
        if (session == null) return;
        draftStore.loadLatestDraft(session.getUid(), res -> {
            if (res.isSuccess() && res.getValue() != null) {
                DraftPost d = res.getValue();
                if (d.getLocalMediaPath() != null && new java.io.File(d.getLocalMediaPath()).exists()) {
                    onImageSelected(d.getLocalMediaPath());
                    onCaptionChanged(d.getCaption());
                }
            }
        });
    }

    private void saveDraftInternal(String caption, String localMediaPath, boolean attachLoc, GeoLocation loc) {
        Session session = authGateway.currentSession();
        if (session == null) return;
        if (draftId == null) {
            draftId = idGenerator.nextId();
        }
        long nextVer = ++draftVersion;
        DraftPost draft = new DraftPost(
                draftId,
                session.getUid(),
                nextVer,
                caption,
                localMediaPath,
                attachLoc,
                loc,
                System.currentTimeMillis()
        );
        draftStore.saveDraftSequentially(draft, res -> {
            UiState cur = current();
            if (res.isSuccess() && nextVer == draftVersion) {
                update(new UiState(
                        cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                        cur.location, cur.locationLabel, cur.attachLocation, cur.lightAdjustment,
                        cur.privacyState, cur.capabilityNotice, cur.sendState, "Đã lưu nháp", null, false
                ));
            }
        });
    }

    private void setLocationState(GeoLocation loc, String label, boolean attach) {
        UiState cur = current();
        update(new UiState(
                cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                loc, label, attach, cur.lightAdjustment, cur.privacyState, cur.capabilityNotice,
                cur.sendState, cur.draftStatus, null, false
        ));
    }

    private void postToast(String message) {
        UiState cur = current();
        update(new UiState(
                cur.previewMode, cur.localPreviewPath, cur.preparedMedia, cur.caption,
                cur.location, cur.locationLabel, cur.attachLocation, cur.lightAdjustment,
                cur.privacyState, cur.capabilityNotice, cur.sendState, cur.draftStatus, message, false
        ));
    }

    private static String buildCapabilityNotice(DeviceCapabilities caps) {
        StringBuilder sb = new StringBuilder();
        if (!caps.hasCamera()) sb.append("Thiết bị không có camera (chỉ chọn ảnh thư viện). ");
        if (!caps.hasProximitySensor()) sb.append("Thiếu cảm biến tiệm cận. ");
        if (!caps.hasLightSensor()) sb.append("Thiếu cảm biến ánh sáng.");
        String s = sb.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private UiState current() {
        return uiState.getValue();
    }

    private void update(UiState next) {
        uiState.postValue(next);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        lightSub.close();
        privacySub.close();
        outboxSub.close();
        closeCameraLightSession();
    }
}
