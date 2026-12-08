package com.appsocial.presentation.compose;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.domain.model.OutboxStatus;
import com.appsocial.domain.model.SendState;
import com.appsocial.presentation.common.HardwareBridge;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.SensorLifecycleBridge;
import com.appsocial.presentation.databinding.FragmentPostBinding;
import java.io.File;

/**
 * QT2 / QT6 / QT7 Fragment: strictly UI + ViewModel binding, zero Firebase or SensorManager calls.
 */
public final class ComposePostFragment extends Fragment {

    private FragmentPostBinding binding;
    private ComposeViewModel viewModel;
    private HardwareBridge hardwareBridge;
    private boolean suppressTextWatcher = false;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean cam = result.getOrDefault(Manifest.permission.CAMERA, false);
                if (Boolean.TRUE.equals(cam)) {
                    bindCamera();
                } else if (isAdded()) {
                    Toast.makeText(requireContext(), "Chưa cấp quyền Camera; bạn vẫn có thể chọn ảnh từ thư viện.", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    viewModel.onImageSelected(uri.toString());
                }
            });

    private final ActivityResultLauncher<String> mediaPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    galleryLauncher.launch("image/*");
                } else if (isAdded()) {
                    Toast.makeText(requireContext(), "Cần quyền truy cập thư viện ảnh.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    double lat = result.getData().getDoubleExtra("LAT", 21.028511);
                    double lng = result.getData().getDoubleExtra("LNG", 105.804817);
                    viewModel.onManualMapPicked(lat, lng);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentPostBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        hardwareBridge = host.getHardwareBridge();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(ComposeViewModel.class);

        getViewLifecycleOwner().getLifecycle().addObserver(new SensorLifecycleBridge(
                host.getPrivacyController(),
                binding.privacyOverlay,
                binding.composeContentContainer
        ));

        setupInteractions();
        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        hardwareBridge.attachBrightnessHost(requireActivity());
        viewModel.startCameraLightSession();
        if (viewModel.hasCameraFeature()
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            bindCamera();
        } else if (viewModel.hasCameraFeature()) {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        viewModel.closeCameraLightSession();
        hardwareBridge.unbindCamera();
        hardwareBridge.detachBrightnessHost(requireActivity());
    }

    private void bindCamera() {
        if (!isAdded() || binding == null) return;
        hardwareBridge.bindCameraPreview(getViewLifecycleOwner(), binding.viewFinder, ready ->
                viewModel.setCameraReady(Boolean.TRUE.equals(ready)));
    }

    private void setupInteractions() {
        binding.btnCapture.setOnClickListener(v -> viewModel.capturePhoto());
        binding.btnSwitchCamera.setOnClickListener(v -> viewModel.switchCameraLens());
        binding.btnGallery.setOnClickListener(v -> openGallery());
        binding.btnCancel.setOnClickListener(v -> viewModel.resetPreview());
        binding.btnSkipLocation.setOnClickListener(v -> viewModel.skipLocation());
        binding.btnManualPrivacy.setOnClickListener(v -> viewModel.toggleManualPrivacy());
        binding.btnPickLocation.setOnClickListener(v ->
                mapPickerLauncher.launch(new Intent(requireContext(), MapPickerActivity.class)));

        binding.btnPost.setOnClickListener(v ->
                viewModel.publish(binding.editDescription.getText().toString()));

        binding.btnCancelOutbox.setOnClickListener(v -> viewModel.cancelActiveSend());
        binding.btnRetryOutbox.setOnClickListener(v -> viewModel.retryActiveSend());

        binding.editDescription.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!suppressTextWatcher) {
                    viewModel.onCaptionChanged(s != null ? s.toString() : "");
                }
            }
        });
    }

    private void openGallery() {
        String perm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(requireContext(), perm) == PackageManager.PERMISSION_GRANTED) {
            galleryLauncher.launch("image/*");
        } else {
            mediaPermissionLauncher.launch(perm);
        }
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null) return;

            binding.privacyOverlay.applyState(state.privacyState, binding.composeContentContainer);

            boolean preview = state.previewMode;
            binding.viewFinder.setVisibility(preview ? View.GONE : View.VISIBLE);
            binding.btnCapture.setVisibility(preview ? View.GONE : View.VISIBLE);
            binding.btnGallery.setVisibility(preview ? View.GONE : View.VISIBLE);
            binding.btnSwitchCamera.setVisibility(preview ? View.GONE : View.VISIBLE);

            binding.imgDemo.setVisibility(preview ? View.VISIBLE : View.GONE);
            binding.btnPost.setVisibility(preview ? View.VISIBLE : View.GONE);
            binding.editDescription.setVisibility(preview ? View.VISIBLE : View.GONE);
            binding.overlayHeader.setVisibility(preview ? View.VISIBLE : View.GONE);
            binding.btnCancel.setVisibility(preview ? View.VISIBLE : View.GONE);
            binding.btnPickLocation.setVisibility(preview ? View.VISIBLE : View.GONE);

            if (preview && state.localPreviewPath != null) {
                binding.imgDemo.setImageURI(Uri.fromFile(new File(state.localPreviewPath)));
            }
            if (!binding.editDescription.hasFocus()
                    && !binding.editDescription.getText().toString().equals(state.caption)) {
                suppressTextWatcher = true;
                binding.editDescription.setText(state.caption);
                suppressTextWatcher = false;
            }
            binding.txtLocation.setText(state.locationLabel);

            if (state.lightAdjustment != null && state.lightAdjustment.getNoticeMessage() != null) {
                binding.txtLightWarning.setVisibility(View.VISIBLE);
                binding.txtLightWarning.setText(state.lightAdjustment.getNoticeMessage());
            } else if (state.capabilityNotice != null) {
                binding.txtLightWarning.setVisibility(View.VISIBLE);
                binding.txtLightWarning.setText(state.capabilityNotice);
            } else {
                binding.txtLightWarning.setVisibility(View.GONE);
            }

            renderOutboxBar(state.sendState, state.draftStatus);

            if (state.toastMessage != null) {
                Toast.makeText(requireContext(), state.toastMessage, Toast.LENGTH_SHORT).show();
            }
            if (state.promptDeleteAfterCommit) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Bài đã được công bố")
                        .setMessage("Bài viết đã được đăng lên máy chủ trước khi hủy. Bạn có muốn xóa bài viết này không?")
                        .setPositiveButton("Xóa bài", (d, w) -> viewModel.confirmDeleteCommittedPost())
                        .setNegativeButton("Giữ lại", null)
                        .show();
            }
        });
    }

    private void renderOutboxBar(@Nullable SendState sendState, @Nullable String draftStatus) {
        if (sendState != null) {
            binding.outboxStatusBar.setVisibility(View.VISIBLE);
            binding.txtOutboxStatus.setText(sendState.getStatusMessage());
            boolean isActive = sendState.getStatus().isActive();
            binding.btnPost.setEnabled(!isActive);
            binding.btnCancelOutbox.setVisibility(isActive ? View.VISIBLE : View.GONE);
            boolean canRetry = sendState.getStatus() == OutboxStatus.RETRY_WAIT
                    || sendState.getStatus() == OutboxStatus.NEEDS_ACTION;
            binding.btnRetryOutbox.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        } else if (draftStatus != null) {
            binding.outboxStatusBar.setVisibility(View.VISIBLE);
            binding.txtOutboxStatus.setText(draftStatus);
            binding.btnCancelOutbox.setVisibility(View.GONE);
            binding.btnRetryOutbox.setVisibility(View.GONE);
            binding.btnPost.setEnabled(true);
        } else {
            binding.outboxStatusBar.setVisibility(View.GONE);
            binding.btnPost.setEnabled(true);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
