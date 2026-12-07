package com.appsocial.device.camera;

import android.content.Context;
import android.util.Size;
import androidx.annotation.NonNull;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.port.CameraPort;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.File;
import java.util.concurrent.ExecutionException;

/**
 * CameraX adapter bound strictly to the visible Fragment/View LifecycleOwner (fixing tab-leak bug).
 */
public final class CameraXAdapter implements CameraPort {

    private final Context appContext;
    private PreviewView boundPreviewView;
    private LifecycleOwner boundLifecycleOwner;
    private ProcessCameraProvider cameraProvider;
    private Camera activeCamera;
    private ImageCapture imageCapture;
    private int lensFacing = CameraSelector.LENS_FACING_BACK;
    private Callback<Boolean> readyListener;

    public CameraXAdapter(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public void bindToLifecycle(
            @NonNull LifecycleOwner lifecycleOwner,
            @NonNull PreviewView previewView,
            Callback<Boolean> onCameraReady
    ) {
        this.boundLifecycleOwner = lifecycleOwner;
        this.boundPreviewView = previewView;
        this.readyListener = onCameraReady;
        startCameraInternal();
    }

    public void unbind() {
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        activeCamera = null;
        imageCapture = null;
        boundLifecycleOwner = null;
        boundPreviewView = null;
    }

    @Override
    public boolean hasFlashUnit() {
        return activeCamera != null && activeCamera.getCameraInfo().hasFlashUnit();
    }

    @Override
    public void setTorchEnabled(boolean enabled) {
        if (activeCamera != null && activeCamera.getCameraInfo().hasFlashUnit()) {
            activeCamera.getCameraControl().enableTorch(enabled);
        }
    }

    @Override
    public void capturePhoto(Callback<Result<String, DomainError>> callback) {
        if (imageCapture == null) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.NOT_SUPPORTED,
                    "Camera chưa sẵn sàng."
            )));
            return;
        }
        File captureDir = new File(appContext.getCacheDir(), "camera_captures");
        if (!captureDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            captureDir.mkdirs();
        }
        File outputFile = new File(captureDir, System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(outputFile).build();
        imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(appContext),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults results) {
                        callback.onComplete(Result.success(outputFile.getAbsolutePath()));
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.LOCAL_STORAGE,
                                "Lỗi chụp ảnh: " + exception.getMessage()
                        )));
                    }
                }
        );
    }

    @Override
    public void switchLens(Callback<Result<Boolean, DomainError>> callback) {
        lensFacing = (lensFacing == CameraSelector.LENS_FACING_BACK)
                ? CameraSelector.LENS_FACING_FRONT
                : CameraSelector.LENS_FACING_BACK;
        startCameraInternal();
        callback.onComplete(Result.success(lensFacing == CameraSelector.LENS_FACING_BACK));
    }

    private void startCameraInternal() {
        if (boundLifecycleOwner == null || boundPreviewView == null) {
            return;
        }
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(appContext);
        future.addListener(() -> {
            try {
                if (boundLifecycleOwner == null || boundPreviewView == null) {
                    return;
                }
                cameraProvider = future.get();
                ResolutionSelector rs = new ResolutionSelector.Builder()
                        .setResolutionStrategy(new ResolutionStrategy(
                                new Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        ))
                        .build();

                Preview preview = new Preview.Builder().setResolutionSelector(rs).build();
                preview.setSurfaceProvider(boundPreviewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(rs)
                        .build();

                CameraSelector selector = new CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build();

                cameraProvider.unbindAll();
                activeCamera = cameraProvider.bindToLifecycle(boundLifecycleOwner, selector, preview, imageCapture);
                if (readyListener != null) {
                    readyListener.onComplete(true);
                }
            } catch (ExecutionException | InterruptedException | IllegalArgumentException e) {
                if (readyListener != null) {
                    readyListener.onComplete(false);
                }
            }
        }, ContextCompat.getMainExecutor(appContext));
    }
}
