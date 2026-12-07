package com.appsocial.presentation.friends;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.UserSummary;
import com.appsocial.presentation.R;
import com.appsocial.presentation.chat.ChatActivity;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.FragmentUserDetailBinding;
import com.appsocial.presentation.profile.GridPostAdapter;
import com.appsocial.presentation.profile.SinglePostActivity;
import java.util.List;

public final class UserDetailFragment extends Fragment {

    private static final String ARG_UID = "userId";

    private FragmentUserDetailBinding binding;
    private FriendsViewModel viewModel;
    private String targetUid;

    public static UserDetailFragment newInstance(String userId) {
        UserDetailFragment f = new UserDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_UID, userId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentUserDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        targetUid = getArguments() != null ? getArguments().getString(ARG_UID) : null;
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(FriendsViewModel.class);

        binding.btnBack.setOnClickListener(v -> requireActivity().onBackPressed());

        GridPostAdapter gridAdapter = new GridPostAdapter(host.getMediaPort(), post -> {
            Intent i = new Intent(requireContext(), SinglePostActivity.class);
            i.putExtra("AUTHOR_UID", post.getAuthorUid());
            i.putExtra("POST_ID", post.getPostId());
            startActivity(i);
        });
        binding.rvMyPosts.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        binding.rvMyPosts.setAdapter(gridAdapter);

        if (targetUid != null) {
            viewModel.startObservingUserDetail(targetUid);
        }

        viewModel.getTargetProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile == null) return;
            binding.tvProfileName.setText(profile.getDisplayName());
            StorageImageBinder.load(host.getMediaPort(), binding.imgAvatarProfile, profile.getAvatarObjectPath(), R.drawable.account, true);
        });

        viewModel.getTargetFriendCount().observe(getViewLifecycleOwner(), count ->
                binding.tvCountFriends.setText(String.valueOf(count != null ? count : 0)));

        viewModel.getTargetPosts().observe(getViewLifecycleOwner(), posts -> {
            gridAdapter.submitList(posts);
            binding.tvCountPosts.setText(String.valueOf(posts != null ? posts.size() : 0));
            int totalReactions = 0;
            if (posts != null) {
                for (Post p : posts) totalReactions += p.getReactionCount();
            }
            binding.tvCountLikes.setText(String.valueOf(totalReactions));
        });

        viewModel.getFriends().observe(getViewLifecycleOwner(), this::renderRelationButtons);
        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });
    }

    private void renderRelationButtons(List<UserSummary> friends) {
        if (targetUid == null || binding == null) return;
        String currentUid = viewModel.getCurrentUid();
        if (targetUid.equals(currentUid)) {
            binding.btnSingleAction.setVisibility(View.GONE);
            binding.layoutFriendActions.setVisibility(View.GONE);
            return;
        }
        boolean isFriend = false;
        if (friends != null) {
            for (UserSummary u : friends) {
                if (targetUid.equals(u.getUid())) {
                    isFriend = true;
                    break;
                }
            }
        }
        if (isFriend) {
            binding.btnSingleAction.setVisibility(View.GONE);
            binding.layoutFriendActions.setVisibility(View.VISIBLE);
            binding.btnMessage.setOnClickListener(v -> {
                Intent i = new Intent(requireContext(), ChatActivity.class);
                i.putExtra("userId", targetUid);
                i.putExtra("userName", binding.tvProfileName.getText().toString());
                startActivity(i);
            });
            binding.btnUnfriend.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("Hủy kết bạn")
                    .setMessage("Bạn chắc chắn muốn hủy kết bạn?")
                    .setPositiveButton("Xác nhận", (d, w) -> viewModel.unfriend(targetUid))
                    .setNegativeButton("Hủy", null)
                    .show());
        } else {
            binding.layoutFriendActions.setVisibility(View.GONE);
            binding.btnSingleAction.setVisibility(View.VISIBLE);
            binding.btnSingleAction.setText("Kết bạn");
            binding.btnSingleAction.setOnClickListener(v -> viewModel.sendRequest(targetUid));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
