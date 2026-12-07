package com.appsocial.presentation.chat;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.ItemFriendChatBinding;
import java.util.ArrayList;
import java.util.List;

public final class FriendChatAdapter extends RecyclerView.Adapter<FriendChatAdapter.ViewHolder> {

    public interface OnChatClickListener {
        void onChatClick(RecentChat chat);
    }

    private final MediaPort mediaPort;
    private final OnChatClickListener listener;
    private final List<RecentChat> items = new ArrayList<>();

    public FriendChatAdapter(MediaPort mediaPort, OnChatClickListener listener) {
        this.mediaPort = mediaPort;
        this.listener = listener;
    }

    public void submitList(List<RecentChat> chats) {
        items.clear();
        if (chats != null) items.addAll(chats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFriendChatBinding b = ItemFriendChatBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(b);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RecentChat chat = items.get(position);
        ItemFriendChatBinding b = holder.binding;
        b.tvFriendName.setText(chat.getFriendDisplayName().isEmpty() ? chat.getFriendUid() : chat.getFriendDisplayName());
        b.tvLastMessage.setText(chat.getLastMessage() != null ? chat.getLastMessage() : "Bắt đầu trò chuyện...");
        if (chat.isHasUnread()) {
            b.tvLastMessage.setTypeface(null, Typeface.BOLD);
            b.tvLastMessage.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.black));
        } else {
            b.tvLastMessage.setTypeface(null, Typeface.NORMAL);
            b.tvLastMessage.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.grey));
        }
        StorageImageBinder.load(mediaPort, b.imgAvatar, chat.getFriendAvatarObjectPath(), R.drawable.account, true);
        b.getRoot().setOnClickListener(v -> listener.onChatClick(chat));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemFriendChatBinding binding;
        ViewHolder(ItemFriendChatBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
