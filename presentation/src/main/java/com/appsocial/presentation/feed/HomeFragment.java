package com.appsocial.presentation.feed;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.Post;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.databinding.FragmentHomeBinding;
import com.appsocial.presentation.main.MainActivity;

/**
 * QT2/QT3 News Feed screen decoupled from Firebase SDK (AD01).
 */
public final class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private FeedViewModel viewModel;
    private PostAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(FeedViewModel.class);

        adapter = new PostAdapter(
                host.getMediaPort(),
                viewModel.getCurrentUid(),
                new PostAdapter.Listener() {
                    @Override
                    public void onReactionClick(Post post) {
                        viewModel.toggleReaction(post);
                    }

                    @Override
                    public void onCommentClick(Post post) {
                        showCommentsDialog(post);
                    }

                    @Override
                    public void onQuickMessageSend(Post post, String text, Runnable clearInput) {
                        viewModel.sendQuickMessage(post.getAuthorUid(), text, () -> {
                            if (isAdded()) requireActivity().runOnUiThread(clearInput);
                        });
                    }

                    @Override
                    public void onAuthorClick(String authorUid) {
                        if (getActivity() instanceof MainActivity) {
                            ((MainActivity) getActivity()).showUserDetail(authorUid);
                        }
                    }

                    @Override
                    public void onPostDetailClick(Post post) {
                        android.content.Intent i = new android.content.Intent(
                                requireContext(),
                                com.appsocial.presentation.profile.SinglePostActivity.class
                        );
                        i.putExtra("AUTHOR_UID", post.getAuthorUid());
                        i.putExtra("POST_ID", post.getPostId());
                        startActivity(i);
                    }
                }
        );

        binding.rvPosts.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPosts.setAdapter(adapter);

        viewModel.getPosts().observe(getViewLifecycleOwner(), list -> adapter.submitList(list));
        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });
        viewModel.startObserving();
    }

    private void showCommentsDialog(Post post) {
        final StringBuilder history = new StringBuilder();
        final EditText input = new EditText(requireContext());
        input.setHint("Viết bình luận...");

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Bình luận")
                .setMessage("Đang tải...")
                .setView(input)
                .setPositiveButton("Gửi", (d, w) ->
                        viewModel.addComment(post.getAuthorUid(), post.getPostId(), input.getText().toString()))
                .setNegativeButton("Đóng", null)
                .create();

        Subscription sub = viewModel.observeComments(post.getAuthorUid(), post.getPostId(), res -> {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (res.isFailure()) {
                    dialog.setMessage(res.getError().getMessage());
                    return;
                }
                history.setLength(0);
                if (res.getValue().isEmpty()) {
                    history.append("Chưa có bình luận nào.");
                } else {
                    for (Comment c : res.getValue()) {
                        String who = c.getActorDisplayName().isEmpty() ? c.getActorUid() : c.getActorDisplayName();
                        history.append(who).append(": ").append(c.getText()).append("\n");
                    }
                }
                dialog.setMessage(history.toString().trim());
            });
        });

        dialog.setOnDismissListener(d -> sub.close());
        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
