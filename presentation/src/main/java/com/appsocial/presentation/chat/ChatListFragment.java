package com.appsocial.presentation.chat;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.databinding.FragmentChatListBinding;

public final class ChatListFragment extends Fragment {

    private FragmentChatListBinding binding;
    private ChatViewModel viewModel;
    private FriendChatAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(ChatViewModel.class);

        adapter = new FriendChatAdapter(host.getMediaPort(), chat -> {
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            intent.putExtra("userId", chat.getFriendUid());
            intent.putExtra("userName", chat.getFriendDisplayName());
            intent.putExtra("userAvatar", chat.getFriendAvatarObjectPath());
            startActivity(intent);
        });

        binding.rvFriendsChat.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFriendsChat.setAdapter(adapter);

        viewModel.getRecentChats().observe(getViewLifecycleOwner(), adapter::submitList);
        viewModel.startRecentChats();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
