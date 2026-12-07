package com.appsocial.presentation.friends;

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
import com.appsocial.domain.model.UserSummary;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.FragmentSearchBinding;
import com.appsocial.presentation.databinding.ItemSearchBinding;
import com.appsocial.presentation.main.MainActivity;
import java.util.ArrayList;
import java.util.List;

public final class SearchFragment extends Fragment {

    private FragmentSearchBinding binding;
    private FriendsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PresentationHost host = (PresentationHost) requireActivity().getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(FriendsViewModel.class);

        SearchUserAdapter adapter = new SearchUserAdapter(host.getMediaPort(), new SearchUserAdapter.Listener() {
            @Override public void onAddFriend(UserSummary user) { viewModel.sendRequest(user.getUid()); }
            @Override public void onOpenProfile(String uid) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).showUserDetail(uid);
                }
            }
        });

        binding.recyclerFriends.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerFriends.setAdapter(adapter);

        binding.btnFindFriend.setOnClickListener(v -> viewModel.search(binding.etName.getText().toString()));
        viewModel.getSearchResults().observe(getViewLifecycleOwner(), adapter::submitList);
        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    static final class SearchUserAdapter extends RecyclerView.Adapter<SearchUserAdapter.VH> {
        interface Listener {
            void onAddFriend(UserSummary user);
            void onOpenProfile(String uid);
        }

        private final MediaPort mediaPort;
        private final Listener listener;
        private final List<UserSummary> items = new ArrayList<>();

        SearchUserAdapter(MediaPort mediaPort, Listener listener) {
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
            return new VH(ItemSearchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            UserSummary u = items.get(position);
            holder.binding.tvEmail.setText(u.getDisplayName());
            StorageImageBinder.load(mediaPort, holder.binding.imgAvatar, u.getAvatarObjectPath(), R.drawable.account, true);
            if (u.getRelationState() == UserSummary.RelationState.FRIEND) {
                holder.binding.btnAdd.setText("Bạn bè");
                holder.binding.btnAdd.setEnabled(false);
            } else if (u.getRelationState() == UserSummary.RelationState.REQUEST_SENT) {
                holder.binding.btnAdd.setText("Đã gửi");
                holder.binding.btnAdd.setEnabled(false);
            } else {
                holder.binding.btnAdd.setText("Kết bạn");
                holder.binding.btnAdd.setEnabled(true);
                holder.binding.btnAdd.setOnClickListener(v -> {
                    holder.binding.btnAdd.setText("Đã gửi");
                    holder.binding.btnAdd.setEnabled(false);
                    listener.onAddFriend(u);
                });
            }
            holder.binding.getRoot().setOnClickListener(v -> listener.onOpenProfile(u.getUid()));
        }

        @Override public int getItemCount() { return items.size(); }

        static final class VH extends RecyclerView.ViewHolder {
            final ItemSearchBinding binding;
            VH(ItemSearchBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
