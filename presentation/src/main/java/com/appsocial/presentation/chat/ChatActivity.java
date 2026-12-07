package com.appsocial.presentation.chat;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.common.SensorLifecycleBridge;
import com.appsocial.presentation.common.StorageImageBinder;
import com.appsocial.presentation.databinding.ActivityChatBinding;

/**
 * QT5 / QT6 1-1 Chat screen with full SensorLifecycleBridge PrivacyOverlay protection
 * (fixing the empty onPrivacyTriggered() bug of the original repo).
 */
public final class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private MessageAdapter adapter;
    private String peerUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        peerUid = getIntent().getStringExtra("userId");
        String peerName = getIntent().getStringExtra("userName");
        String peerAvatar = getIntent().getStringExtra("userAvatar");

        PresentationHost host = (PresentationHost) getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(ChatViewModel.class);

        getLifecycle().addObserver(new SensorLifecycleBridge(
                host.getPrivacyController(),
                binding.privacyOverlay,
                binding.chatContentContainer
        ));

        binding.tvFriendName.setText(peerName != null && !peerName.isEmpty() ? peerName : "Trò chuyện");
        StorageImageBinder.load(host.getMediaPort(), binding.imgAvatarChat, peerAvatar, R.drawable.account, true);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnManualPrivacy.setOnClickListener(v -> viewModel.toggleManualPrivacy());

        adapter = new MessageAdapter(viewModel.getCurrentUid());
        binding.rcvChat.setLayoutManager(new LinearLayoutManager(this));
        binding.rcvChat.setAdapter(adapter);

        binding.btnSend.setOnClickListener(v -> {
            if (peerUid != null) {
                viewModel.sendMessage(peerUid, binding.edtMessage.getText().toString());
            }
        });

        viewModel.getMessages().observe(this, msgs -> {
            adapter.submitList(msgs);
            if (!msgs.isEmpty()) {
                binding.rcvChat.scrollToPosition(msgs.size() - 1);
            }
        });

        viewModel.getSendState().observe(this, ss -> {
            if (ss == null || ss.getStatus().isTerminal()) {
                binding.txtChatStatus.setVisibility(View.GONE);
            } else {
                binding.txtChatStatus.setVisibility(View.VISIBLE);
                binding.txtChatStatus.setText(ss.getStatusMessage());
            }
        });

        viewModel.getClearInputEvent().observe(this, clear -> {
            if (Boolean.TRUE.equals(clear)) {
                binding.edtMessage.setText("");
                viewModel.consumeClearInput();
            }
        });

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                viewModel.clearToast();
            }
        });

        if (peerUid != null) {
            viewModel.startConversation(peerUid);
        }
    }
}
