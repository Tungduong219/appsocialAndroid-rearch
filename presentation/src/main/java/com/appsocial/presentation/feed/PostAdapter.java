package com.appsocial.presentation.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.ItemPostsBinding;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure presentation RecyclerView adapter for Posts; zero Firebase calls inside ViewHolder binding.
 */
public final class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    public interface Listener {
        void onReactionClick(Post post);
        void onCommentClick(Post post);
        void onQuickMessageSend(Post post, String text, Runnable clearInput);
        void onAuthorClick(String authorUid);
        default void onPostDetailClick(Post post) {}
    }

    private final MediaPort mediaPort;
    private final String currentUid;
    private final Listener listener;
    private final List<Post> items = new ArrayList<>();

    public PostAdapter(MediaPort mediaPort, String currentUid, Listener listener) {
        this.mediaPort = mediaPort;
        this.currentUid = currentUid;
        this.listener = listener;
    }

    public void submitList(List<Post> posts) {
        items.clear();
        if (posts != null) {
            items.addAll(posts);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPostsBinding binding = ItemPostsBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new PostViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        Post post = items.get(position);
        ItemPostsBinding b = holder.binding;

        b.tvUserName.setText(post.getAuthorDisplayName().isEmpty() ? "Bạn bè" : post.getAuthorDisplayName());
        b.tvDescription.setText(post.getCaption());
        String locText = (post.getLocation() != null && post.getLocation().getPlaceName() != null)
                ? post.getLocation().getPlaceName()
                : (post.getLocation() != null
                ? String.format(java.util.Locale.US, "%.4f, %.4f", post.getLocation().getLatitude(), post.getLocation().getLongitude())
                : "Không có vị trí");
        b.tvLocation.setText(locText);

        b.tvLikeCount.setText(String.valueOf(post.getReactionCount()));
        b.tvCommentCount.setText(String.valueOf(post.getCommentCount()));

        StorageImageBinder.load(mediaPort, b.imgAvatar, post.getAuthorAvatarObjectPath(), R.drawable.account, true);
        String postPath = post.getMedia() != null ? post.getMedia().getObjectPath() : null;
        StorageImageBinder.load(mediaPort, b.imgPost, postPath, R.drawable.bg_photo, false);

        View.OnClickListener authorClick = v -> listener.onAuthorClick(post.getAuthorUid());
        b.imgAvatar.setOnClickListener(authorClick);
        b.tvUserName.setOnClickListener(authorClick);

        b.btnLike.setOnClickListener(v -> listener.onReactionClick(post));
        b.btnComments.setOnClickListener(v -> listener.onCommentClick(post));
        b.btnMore.setOnClickListener(v -> listener.onPostDetailClick(post));
        b.imgPost.setOnClickListener(v -> listener.onPostDetailClick(post));

        boolean isOwnPost = currentUid != null && currentUid.equals(post.getAuthorUid());
        b.edtQuickMessage.setVisibility(isOwnPost ? View.GONE : View.VISIBLE);
        b.btnSendQuickMessage.setVisibility(isOwnPost ? View.GONE : View.VISIBLE);
        b.btnSendQuickMessage.setOnClickListener(v -> {
            String txt = b.edtQuickMessage.getText().toString().trim();
            if (!txt.isEmpty()) {
                listener.onQuickMessageSend(post, txt, () -> b.edtQuickMessage.setText(""));
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class PostViewHolder extends RecyclerView.ViewHolder {
        final ItemPostsBinding binding;

        PostViewHolder(ItemPostsBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
