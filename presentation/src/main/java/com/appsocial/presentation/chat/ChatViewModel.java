package com.appsocial.presentation.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.usecase.chat.ObserveChatUseCase;
import com.appsocial.domain.usecase.chat.SendMessageUseCase;
import java.util.Collections;
import java.util.List;

/**
 * MVVM ViewModel for ChatList and 1-1 Chat screens (QT5).
 */
public final class ChatViewModel extends ViewModel {

    private final AuthGateway authGateway;
    private final ObserveChatUseCase observeChatUseCase;
    private final SendMessageUseCase sendMessageUseCase;
    private final PrivacyController privacyController;

    private final MutableLiveData<List<RecentChat>> recentChats = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<Message>> messages = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<SendState> sendState = new MutableLiveData<>(null);
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> clearInputEvent = new MutableLiveData<>(false);

    private Subscription recentSub = Subscription.NO_OP;
    private Subscription msgSub = Subscription.NO_OP;
    private Subscription outboxSub = Subscription.NO_OP;
    private boolean manualPrivacy = false;

    public ChatViewModel(
            AuthGateway authGateway,
            ObserveChatUseCase observeChatUseCase,
            SendMessageUseCase sendMessageUseCase,
            PrivacyController privacyController
    ) {
        this.authGateway = authGateway;
        this.observeChatUseCase = observeChatUseCase;
        this.sendMessageUseCase = sendMessageUseCase;
        this.privacyController = privacyController;
    }

    public String getCurrentUid() {
        Session s = authGateway.currentSession();
        return s != null ? s.getUid() : null;
    }

    public void startRecentChats() {
        recentSub.close();
        recentSub = observeChatUseCase.observeRecentChats(res -> {
            if (res.isSuccess()) {
                recentChats.postValue(res.getValue());
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void startConversation(String peerUid) {
        msgSub.close();
        observeChatUseCase.markRead(peerUid, ignored -> {});
        msgSub = observeChatUseCase.observeMessages(peerUid, res -> {
            if (res.isSuccess()) {
                messages.postValue(res.getValue());
                observeChatUseCase.markRead(peerUid, ignored -> {});
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void sendMessage(String peerUid, String rawText) {
        sendMessageUseCase.execute(peerUid, rawText, res -> {
            if (res.isFailure()) {
                toastMessage.postValue(res.getError().getMessage());
                return;
            }
            clearInputEvent.postValue(true);
            String opId = res.getValue().getOperationId();
            outboxSub.close();
            outboxSub = sendMessageUseCase.observe(opId, ss -> sendState.postValue(ss));
        });
    }

    public void toggleManualPrivacy() {
        manualPrivacy = !manualPrivacy;
        privacyController.setManualProtected(manualPrivacy);
    }

    public LiveData<List<RecentChat>> getRecentChats() { return recentChats; }
    public LiveData<List<Message>> getMessages() { return messages; }
    public LiveData<SendState> getSendState() { return sendState; }
    public LiveData<String> getToastMessage() { return toastMessage; }
    public LiveData<Boolean> getClearInputEvent() { return clearInputEvent; }

    public void clearToast() { toastMessage.setValue(null); }
    public void consumeClearInput() { clearInputEvent.setValue(false); }

    @Override
    protected void onCleared() {
        super.onCleared();
        recentSub.close();
        msgSub.close();
        outboxSub.close();
    }
}
