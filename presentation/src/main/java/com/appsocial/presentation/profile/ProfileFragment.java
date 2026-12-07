package com.appsocial.presentation.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import com.appsocial.presentation.R;
import com.appsocial.presentation.auth.LoginActivity;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.FragmentProfileBinding;

public final class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel viewModel;

    private final ActivityResultLauncher<String> avatarPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    viewModel.updateAvatar(uri.toString());
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(ProfileViewModel.class);

        GridPostAdapter gridAdapter = new GridPostAdapter(host.getMediaPort(), post -> {
            Intent intent = new Intent(requireContext(), SinglePostActivity.class);
            intent.putExtra("AUTHOR_UID", post.getAuthorUid());
            intent.putExtra("POST_ID", post.getPostId());
            startActivity(intent);
        });
        binding.rvProfileGrid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        binding.rvProfileGrid.setAdapter(gridAdapter);

        binding.btnEditAvatar.setOnClickListener(v -> avatarPicker.launch("image/*"));
        binding.btnLogout.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setPositiveButton("Đồng ý", (d, w) -> viewModel.logout())
                .setNegativeButton("Hủy", null)
                .show());

        viewModel.getProfile().observe(getViewLifecycleOwner(), p -> {
            if (p == null) return;
            binding.tvProfileName.setText(p.getDisplayName());
            StorageImageBinder.load(host.getMediaPort(), binding.imgProfileAvatar, p.getAvatarObjectPath(), R.drawable.account, true);
        });

        viewModel.getFriendCount().observe(getViewLifecycleOwner(), count ->
                binding.tvFriendCount.setText(String.valueOf(count != null ? count : 0)));

        viewModel.getMyPosts().observe(getViewLifecycleOwner(), posts -> {
            gridAdapter.submitList(posts);
            binding.tvPostCount.setText(String.valueOf(posts != null ? posts.size() : 0));
        });

        viewModel.getLoggedOut().observe(getViewLifecycleOwner(), out -> {
            if (Boolean.TRUE.equals(out)) {
                Intent i = new Intent(requireContext(), LoginActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
            }
        });

        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });

        viewModel.startObservingMyProfile();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
