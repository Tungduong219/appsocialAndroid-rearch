package com.appsocial.presentation.profile;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.appsocial.domain.model.Post;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.SensorLifecycleBridge;
import com.appsocial.presentation.databinding.ActivitySinglePostBinding;
import com.appsocial.presentation.feed.FeedViewModel;
import com.appsocial.presentation.feed.PostAdapter;
import java.util.Collections;

public final class SinglePostActivity extends AppCompatActivity {

    private ActivitySinglePostBinding binding;
    private ProfileViewModel profileViewModel;
    private FeedViewModel feedViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySinglePostBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        PresentationHost host = (PresentationHost) getApplication();
        profileViewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(ProfileViewModel.class);
        feedViewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(FeedViewModel.class);

        getLifecycle().addObserver(new SensorLifecycleBridge(
                host.getPrivacyController(),
                binding.privacyOverlay,
                binding.singlePostContentContainer
        ));

        binding.btnBackFromSinglePost.setOnClickListener(v -> finish());

        PostAdapter adapter = new PostAdapter(
                host.getMediaPort(),
                profileViewModel.getCurrentUid(),
                new PostAdapter.Listener() {
                    @Override public void onReactionClick(Post post) { feedViewModel.toggleReaction(post); }
                    @Override public void onCommentClick(Post post) {}
                    @Override public void onQuickMessageSend(Post post, String text, Runnable clearInput) {
                        feedViewModel.sendQuickMessage(post.getAuthorUid(), text, () -> runOnUiThread(clearInput));
                    }
                    @Override public void onAuthorClick(String authorUid) {}
                }
        );

        binding.rvSinglePost.setLayoutManager(new LinearLayoutManager(this));
        binding.rvSinglePost.setAdapter(adapter);

        String authorUid = getIntent().getStringExtra("AUTHOR_UID");
        if (authorUid == null) {
            authorUid = profileViewModel.getCurrentUid();
        }
        String postId = getIntent().getStringExtra("POST_ID");
        if (authorUid != null && postId != null) {
            profileViewModel.loadSinglePost(authorUid, postId);
        }

        profileViewModel.getSinglePost().observe(this, post -> {
            if (post == null) return;
            adapter.submitList(Collections.singletonList(post));
            String currentUid = profileViewModel.getCurrentUid();
            if (currentUid != null && currentUid.equals(post.getAuthorUid())) {
                binding.btnDeletePost.setVisibility(View.VISIBLE);
                binding.btnDeletePost.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Xóa bài viết")
                        .setMessage("Bạn có chắc chắn muốn xóa bài viết này không?")
                        .setPositiveButton("Xóa", (d, w) ->
                                profileViewModel.deleteSinglePost(post.getPostId(), post.getOperationId()))
                        .setNegativeButton("Hủy", null)
                        .show());
            }
        });

        profileViewModel.getPostDeleted().observe(this, deleted -> {
            if (Boolean.TRUE.equals(deleted)) {
                finish();
            }
        });

        profileViewModel.getToastMessage().observe(this, msg -> {
            if (msg != null) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                profileViewModel.clearToast();
            }
        });
    }
}
