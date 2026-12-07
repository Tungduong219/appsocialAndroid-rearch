package com.appsocial.presentation.profile;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.ItemGridPostBinding;
import java.util.ArrayList;
import java.util.List;

public final class GridPostAdapter extends RecyclerView.Adapter<GridPostAdapter.VH> {

    public interface OnPostClickListener {
        void onPostClick(Post post);
    }

    private final MediaPort mediaPort;
    private final OnPostClickListener listener;
    private final List<Post> items = new ArrayList<>();

    public GridPostAdapter(MediaPort mediaPort, OnPostClickListener listener) {
        this.mediaPort = mediaPort;
        this.listener = listener;
    }

    public void submitList(List<Post> posts) {
        items.clear();
        if (posts != null) items.addAll(posts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemGridPostBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Post p = items.get(position);
        String objectPath = p.getMedia() != null ? p.getMedia().getObjectPath() : null;
        StorageImageBinder.load(mediaPort, holder.binding.imgGridPost, objectPath, R.drawable.bg_photo, false);
        holder.binding.getRoot().setOnClickListener(v -> listener.onPostClick(p));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final ItemGridPostBinding binding;
        VH(ItemGridPostBinding b) { super(b.getRoot()); this.binding = b; }
    }
}
