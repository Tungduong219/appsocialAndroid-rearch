package com.appsocial.presentation.chat;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.appsocial.domain.model.Message;
import com.appsocial.presentation.databinding.ItemMessageReceivedBinding;
import com.appsocial.presentation.databinding.ItemMessageSentBinding;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    private final String currentUid;
    private final List<Message> items = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public MessageAdapter(String currentUid) {
        this.currentUid = currentUid;
    }

    public void submitList(List<Message> messages) {
        items.clear();
        if (messages != null) items.addAll(messages);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).getSenderUid().equals(currentUid) ? TYPE_SENT : TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_SENT) {
            return new SentVH(ItemMessageSentBinding.inflate(inflater, parent, false));
        }
        return new ReceivedVH(ItemMessageReceivedBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message msg = items.get(position);
        String time = msg.getCreatedAtMillis() > 0 ? timeFormat.format(new Date(msg.getCreatedAtMillis())) : "";
        if (holder instanceof SentVH) {
            SentVH vh = (SentVH) holder;
            vh.binding.tvMessage.setText(msg.getText());
            vh.binding.tvTimestamp.setText(msg.isConfirmedByServer() ? time : time + " (Đang gửi)");
        } else if (holder instanceof ReceivedVH) {
            ReceivedVH vh = (ReceivedVH) holder;
            vh.binding.tvMessage.setText(msg.getText());
            vh.binding.tvTimestamp.setText(time);
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class SentVH extends RecyclerView.ViewHolder {
        final ItemMessageSentBinding binding;
        SentVH(ItemMessageSentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    static final class ReceivedVH extends RecyclerView.ViewHolder {
        final ItemMessageReceivedBinding binding;
        ReceivedVH(ItemMessageReceivedBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
