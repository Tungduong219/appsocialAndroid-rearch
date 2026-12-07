package com.appsocial.presentation.friends;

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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.UserSummary;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.appsocial.presentation.chat.ChatActivity;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.FragmentFriendsBinding;
import com.appsocial.presentation.databinding.ItemBanbeBinding;
import com.appsocial.presentation.databinding.ItemRequestBinding;
import com.appsocial.presentation.main.MainActivity;
import java.util.ArrayList;
import java.util.List;

public final class FriendsFragment extends Fragment {

    private FragmentFriendsBinding binding;
    private FriendsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentFriendsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(FriendsViewModel.class);

        RequestAdapter requestAdapter = new RequestAdapter(host.getMediaPort(), new RequestAdapter.Listener() {
            @Override public void onAccept(FriendRequest req) { viewModel.acceptRequest(req); }
            @Override public void onReject(FriendRequest req) { viewModel.rejectRequest(req.getRequestId()); }
            @Override public void onOpenProfile(String uid) { openDetail(uid); }
        });

        FriendAdapter friendAdapter = new FriendAdapter(host.getMediaPort(), new FriendAdapter.Listener() {
            @Override public void onChat(UserSummary friend) {
                Intent i = new Intent(requireContext(), ChatActivity.class);
                i.putExtra("userId", friend.getUid());
                i.putExtra("userName", friend.getDisplayName());
                i.putExtra("userAvatar", friend.getAvatarObjectPath());
                startActivity(i);
            }
            @Override public void onOpenProfile(String uid) { openDetail(uid); }
        });

        binding.rcvRequest.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rcvRequest.setAdapter(requestAdapter);
        binding.listFriends.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.listFriends.setAdapter(friendAdapter);

        binding.btnSearch.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openSearch();
            }
        });

        viewModel.getRequests().observe(getViewLifecycleOwner(), requestAdapter::submitList);
        viewModel.getFriends().observe(getViewLifecycleOwner(), friendAdapter::submitList);
        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });
        viewModel.startObservingFriends();
    }

    private void openDetail(String uid) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).showUserDetail(uid);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    static final class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.VH> {
        interface Listener {
            void onAccept(FriendRequest req);
            void onReject(FriendRequest req);
            void onOpenProfile(String uid);
        }

        private final MediaPort mediaPort;
        private final Listener listener;
        private final List<FriendRequest> items = new ArrayList<>();

        RequestAdapter(MediaPort mediaPort, Listener listener) {
            this.mediaPort = mediaPort;
            this.listener = listener;
        }

        void submitList(List<FriendRequest> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemRequestBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            FriendRequest req = items.get(position);
            holder.binding.tvRequestName.setText(req.getFromDisplayName().isEmpty() ? req.getFromUid() : req.getFromDisplayName());
            StorageImageBinder.load(mediaPort, holder.binding.imgAvatar, req.getFromAvatarObjectPath(), R.drawable.account, true);
            holder.binding.btnDongY.setOnClickListener(v -> listener.onAccept(req));
            holder.binding.btnTuChoi.setOnClickListener(v -> listener.onReject(req));
            holder.binding.imgAvatar.setOnClickListener(v -> listener.onOpenProfile(req.getFromUid()));
        }

        @Override public int getItemCount() { return items.size(); }

        static final class VH extends RecyclerView.ViewHolder {
            final ItemRequestBinding binding;
            VH(ItemRequestBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }

    static final class FriendAdapter extends RecyclerView.Adapter<FriendAdapter.VH> {
        interface Listener {
            void onChat(UserSummary friend);
            void onOpenProfile(String uid);
        }

        private final MediaPort mediaPort;
        private final Listener listener;
        private final List<UserSummary> items = new ArrayList<>();

        FriendAdapter(MediaPort mediaPort, Listener listener) {
            this.mediaPort = mediaPort;
            this.listener = listener;
        }

        void submitList(List<UserSummary> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemBanbeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            UserSummary friend = items.get(position);
            holder.binding.tvName.setText(friend.getDisplayName());
            StorageImageBinder.load(mediaPort, holder.binding.imgAvatar, friend.getAvatarObjectPath(), R.drawable.account, true);
            holder.binding.btnNhanTin.setOnClickListener(v -> listener.onChat(friend));
            holder.binding.getRoot().setOnClickListener(v -> listener.onOpenProfile(friend.getUid()));
        }

        @Override public int getItemCount() { return items.size(); }

        static final class VH extends RecyclerView.ViewHolder {
            final ItemBanbeBinding binding;
            VH(ItemBanbeBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
