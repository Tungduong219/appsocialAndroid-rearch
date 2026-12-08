package com.example.appsocialver2;

import android.app.Activity;
import androidx.annotation.NonNull;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.data.local.LocalMediaFileManager;
import com.appsocial.data.local.OutboxDatabase;
import com.appsocial.data.local.RoomDraftStore;
import com.appsocial.data.local.RoomOutboxStore;
import com.appsocial.data.remote.FirebaseAuthAdapter;
import com.appsocial.data.remote.FirebaseChatAdapter;
import com.appsocial.data.remote.FirebaseFriendAdapter;
import com.appsocial.data.remote.FirebasePostAdapter;
import com.appsocial.data.remote.FirebaseProfileAdapter;
import com.appsocial.data.remote.StorageMediaAdapter;
import com.appsocial.data.sync.LocalPublishQueueAdapter;
import com.appsocial.data.sync.OutboxSyncWorker;
import com.appsocial.data.sync.SyncCoordinator;
import com.appsocial.device.camera.CameraXAdapter;
import com.appsocial.device.capabilities.AndroidDeviceCapabilities;
import com.appsocial.device.display.WindowBrightnessAdapter;
import com.appsocial.device.location.AndroidGeocoderAdapter;
import com.appsocial.device.location.FusedLocationAdapter;
import com.appsocial.device.sensor.AndroidSensorAdapter;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.IdGenerator;
import com.appsocial.domain.controller.LightController;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.domain.port.OutboxStore;
import com.appsocial.domain.usecase.auth.AuthUseCases;
import com.appsocial.domain.usecase.chat.ObserveChatUseCase;
import com.appsocial.domain.usecase.chat.SendMessageUseCase;
import com.appsocial.domain.usecase.friend.FriendUseCases;
import com.appsocial.domain.usecase.interaction.InteractionUseCases;
import com.appsocial.domain.usecase.post.CancelOrDeletePostUseCase;
import com.appsocial.domain.usecase.post.ObserveFeedUseCase;
import com.appsocial.domain.usecase.post.PublishPostUseCase;
import com.appsocial.domain.usecase.profile.ProfileUseCases;
import com.appsocial.presentation.auth.AuthViewModel;
import com.appsocial.presentation.chat.ChatViewModel;
import com.appsocial.presentation.common.HardwareBridge;
import com.appsocial.presentation.compose.ComposeViewModel;
import com.appsocial.presentation.feed.FeedViewModel;
import com.appsocial.presentation.friends.FriendsViewModel;
import com.appsocial.presentation.main.MainViewModel;
import com.appsocial.presentation.profile.ProfileViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.storage.FirebaseStorage;
import com.google.gson.Gson;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Single CompositionRoot wiring pure-Java :domain with :device, :data, and :presentation (MV1, AD10, AV2).
 */
public final class CompositionRoot implements HardwareBridge {

    // Bounded resource pools per AV2 (Table 4.12)
    private final ExecutorService mediaExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService syncExecutor = Executors.newFixedThreadPool(2);
    private final ExecutorService diskIoExecutor = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService debounceExecutor = Executors.newSingleThreadScheduledExecutor();

    private final Gson gson = new Gson();
    private final Clock clock = Clock.SYSTEM;
    private final IdGenerator idGenerator = IdGenerator.RANDOM_UUID;

    // Device adapters
    private final AndroidDeviceCapabilities deviceCapabilities;
    private final AndroidSensorAdapter sensorAdapter;
    private final CameraXAdapter cameraAdapter;
    private final WindowBrightnessAdapter brightnessAdapter;
    private final FusedLocationAdapter locationAdapter;
    private final AndroidGeocoderAdapter geocoderAdapter;

    // Domain controllers
    private final PrivacyController privacyController;
    private final LightController lightController;

    // Data & Firebase adapters
    private final OutboxDatabase outboxDatabase;
    private final OutboxStore outboxStore;
    private final RoomDraftStore draftStore;
    private final LocalMediaFileManager mediaFileManager;
    private final FirebaseAuthAdapter authAdapter;
    private final StorageMediaAdapter storageMediaAdapter;
    private final FirebasePostAdapter postAdapter;
    private final FirebaseChatAdapter chatAdapter;
    private final FirebaseFriendAdapter friendAdapter;
    private final FirebaseProfileAdapter profileAdapter;
    private final SyncCoordinator syncCoordinator;
    private final LocalPublishQueueAdapter queueAdapter;

    // Use Cases
    private final AuthUseCases authUseCases;
    private final PublishPostUseCase publishPostUseCase;
    private final CancelOrDeletePostUseCase cancelOrDeletePostUseCase;
    private final ObserveFeedUseCase observeFeedUseCase;
    private final SendMessageUseCase sendMessageUseCase;
    private final ObserveChatUseCase observeChatUseCase;
    private final FriendUseCases friendUseCases;
    private final InteractionUseCases interactionUseCases;
    private final ProfileUseCases profileUseCases;

    private final ViewModelProvider.Factory viewModelFactory;

    public CompositionRoot(android.content.Context context) {
        android.content.Context appContext = context.getApplicationContext();

        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        FirebaseStorage storage = FirebaseStorage.getInstance();
        FirebaseFunctions functions = FirebaseFunctions.getInstance();

        if (BuildConfig.USE_FIREBASE_EMULATOR) {
            String host = BuildConfig.EMULATOR_HOST;
            firebaseAuth.useEmulator(host, 9099);
            firestore.useEmulator(host, BuildConfig.FIRESTORE_EMULATOR_PORT);
            storage.useEmulator(host, 9199);
            functions.useEmulator(host, 5001);
        }

        // Disable blind SDK disk queue persistence where Room Outbox owns durable offline writes
        firestore.setFirestoreSettings(new FirebaseFirestoreSettings.Builder().build());

        this.deviceCapabilities = new AndroidDeviceCapabilities(appContext);
        this.sensorAdapter = new AndroidSensorAdapter(appContext);
        this.cameraAdapter = new CameraXAdapter(appContext);
        this.brightnessAdapter = new WindowBrightnessAdapter();
        this.locationAdapter = new FusedLocationAdapter(appContext);
        this.geocoderAdapter = new AndroidGeocoderAdapter(appContext, diskIoExecutor);

        PrivacyController.DelayScheduler delayScheduler = (delayMillis, task) -> {
            ScheduledFuture<?> f = debounceExecutor.schedule(task, delayMillis, TimeUnit.MILLISECONDS);
            return () -> f.cancel(false);
        };
        this.privacyController = new PrivacyController(
                sensorAdapter,
                deviceCapabilities.getCapabilities(),
                clock,
                delayScheduler
        );
        this.lightController = new LightController(
                sensorAdapter,
                cameraAdapter,
                brightnessAdapter,
                deviceCapabilities.getCapabilities()
        );

        this.outboxDatabase = OutboxDatabase.create(appContext);
        this.outboxStore = new RoomOutboxStore(outboxDatabase.outboxDao());
        this.draftStore = new RoomDraftStore(outboxDatabase.draftDao());
        this.mediaFileManager = new LocalMediaFileManager(appContext, mediaExecutor);

        this.authAdapter = new FirebaseAuthAdapter(firebaseAuth, functions);
        this.storageMediaAdapter = new StorageMediaAdapter(storage);
        this.postAdapter = new FirebasePostAdapter(firestore, functions);
        this.chatAdapter = new FirebaseChatAdapter(firestore);
        this.friendAdapter = new FirebaseFriendAdapter(firestore);
        this.profileAdapter = new FirebaseProfileAdapter(firestore, firebaseAuth);

        this.authAdapter.registerLogoutCleanupHook(storageMediaAdapter::clearUrlCache);

        this.syncCoordinator = new SyncCoordinator(
                outboxStore,
                storageMediaAdapter,
                postAdapter,
                chatAdapter,
                authAdapter,
                mediaFileManager,
                syncExecutor,
                idGenerator,
                clock,
                gson
        );
        this.queueAdapter = new LocalPublishQueueAdapter(
                outboxStore,
                syncCoordinator,
                authAdapter,
                uid -> OutboxSyncWorker.enqueueForOwner(appContext, uid),
                diskIoExecutor,
                clock,
                gson
        );

        this.authUseCases = new AuthUseCases(authAdapter);
        this.publishPostUseCase = new PublishPostUseCase(authAdapter, queueAdapter, privacyController, idGenerator, clock);
        this.cancelOrDeletePostUseCase = new CancelOrDeletePostUseCase(authAdapter, queueAdapter, postAdapter);
        this.observeFeedUseCase = new ObserveFeedUseCase(authAdapter, postAdapter);
        this.sendMessageUseCase = new SendMessageUseCase(authAdapter, queueAdapter, privacyController, idGenerator, clock);
        this.observeChatUseCase = new ObserveChatUseCase(authAdapter, chatAdapter);
        this.friendUseCases = new FriendUseCases(authAdapter, friendAdapter);
        this.interactionUseCases = new InteractionUseCases(authAdapter, postAdapter);
        this.profileUseCases = new ProfileUseCases(authAdapter, profileAdapter, storageMediaAdapter);

        this.viewModelFactory = new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                if (modelClass.isAssignableFrom(AuthViewModel.class)) {
                    return (T) new AuthViewModel(authUseCases);
                }
                if (modelClass.isAssignableFrom(MainViewModel.class)) {
                    return (T) new MainViewModel(authUseCases, friendUseCases, observeChatUseCase, queueAdapter);
                }
                if (modelClass.isAssignableFrom(FeedViewModel.class)) {
                    return (T) new FeedViewModel(authAdapter, observeFeedUseCase, interactionUseCases, sendMessageUseCase);
                }
                if (modelClass.isAssignableFrom(ComposeViewModel.class)) {
                    return (T) new ComposeViewModel(
                            authAdapter,
                            deviceCapabilities,
                            cameraAdapter,
                            mediaFileManager,
                            locationAdapter,
                            geocoderAdapter,
                            draftStore,
                            queueAdapter,
                            publishPostUseCase,
                            cancelOrDeletePostUseCase,
                            privacyController,
                            lightController,
                            idGenerator
                    );
                }
                if (modelClass.isAssignableFrom(ChatViewModel.class)) {
                    return (T) new ChatViewModel(authAdapter, observeChatUseCase, sendMessageUseCase, privacyController);
                }
                if (modelClass.isAssignableFrom(FriendsViewModel.class)) {
                    return (T) new FriendsViewModel(authAdapter, friendUseCases, profileUseCases, observeFeedUseCase);
                }
                if (modelClass.isAssignableFrom(ProfileViewModel.class)) {
                    return (T) new ProfileViewModel(
                            authAdapter,
                            authUseCases,
                            profileUseCases,
                            observeFeedUseCase,
                            postAdapter,
                            cancelOrDeletePostUseCase,
                            mediaFileManager
                    );
                }
                throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
            }
        };
    }

    public ViewModelProvider.Factory getViewModelFactory() { return viewModelFactory; }
    public PrivacyController getPrivacyController() { return privacyController; }
    public MediaPort getMediaPort() { return storageMediaAdapter; }
    public SyncCoordinator getSyncCoordinator() { return syncCoordinator; }
    public AuthGateway getAuthGateway() { return authAdapter; }

    @Override
    public void bindCameraPreview(@NonNull LifecycleOwner lifecycleOwner, @NonNull PreviewView previewView, @NonNull Callback<Boolean> onCameraReady) {
        cameraAdapter.bindToLifecycle(lifecycleOwner, previewView, onCameraReady);
    }

    @Override
    public void unbindCamera() {
        cameraAdapter.unbind();
    }

    @Override
    public void attachBrightnessHost(@NonNull Activity activity) {
        brightnessAdapter.attachActivity(activity);
    }

    @Override
    public void detachBrightnessHost(@NonNull Activity activity) {
        brightnessAdapter.detachActivity(activity);
    }
}
