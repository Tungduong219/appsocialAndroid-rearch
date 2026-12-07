package com.appsocial.presentation.main;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.PublishQueuePort;
import com.appsocial.domain.usecase.auth.AuthUseCases;
import com.appsocial.domain.usecase.chat.ObserveChatUseCase;
import com.appsocial.domain.usecase.friend.FriendUseCases;
import java.util.HashSet;
import java.util.Set;

/**
 * Coordinates top-level badges, friend-request notification events, and Outbox resume on start.
 */
public final class MainViewModel extends ViewModel {

    private final AuthUseCases authUseCases;
    private final FriendUseCases friendUseCases;
    private final ObserveChatUseCase observeChatUseCase;
    private final PublishQueuePort publishQueuePort;

    private final MutableLiveData<Integer> pendingFriendCount = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> unreadChatCount = new MutableLiveData<>(0);
    private final MutableLiveData<FriendRequest> newRequestAlert = new MutableLiveData<>(null);

    private final long sessionStartMillis = System.currentTimeMillis();
    private final Set<String> notifiedRequestIds = new HashSet<>();

    private Subscription requestsSub = Subscription.NO_OP;
    private Subscription chatsSub = Subscription.NO_OP;
    private boolean started = false;

    public MainViewModel(
            AuthUseCases authUseCases,
            FriendUseCases friendUseCases,
            ObserveChatUseCase observeChatUseCase,
            PublishQueuePort publishQueuePort
    ) {
        this.authUseCases = authUseCases;
        this.friendUseCases = friendUseCases;
        this.observeChatUseCase = observeChatUseCase;
        this.publishQueuePort = publishQueuePort;
    }

    public void startObserving() {
        if (started) {
            return;
        }
        Session session = authUseCases.currentSession();
        if (session == null) {
            return;
        }
        started = true;
        publishQueuePort.requestSync(session.getUid());

        requestsSub = friendUseCases.observeIncomingRequests(result -> {
            if (result.isFailure()) {
                return;
            }
            pendingFriendCount.postValue(result.getValue().size());
            for (FriendRequest req : result.getValue()) {
                if (req.getCreatedAtMillis() > sessionStartMillis && notifiedRequestIds.add(req.getRequestId())) {
                    newRequestAlert.postValue(req);
                }
            }
        });

        chatsSub = observeChatUseCase.observeRecentChats(result -> {
            if (result.isFailure()) {
                return;
            }
            int unread = 0;
            for (RecentChat chat : result.getValue()) {
                if (chat.isHasUnread()) {
                    unread++;
                }
            }
            unreadChatCount.postValue(unread);
        });
    }

    public LiveData<Integer> getPendingFriendCount() {
        return pendingFriendCount;
    }

    public LiveData<Integer> getUnreadChatCount() {
        return unreadChatCount;
    }

    public LiveData<FriendRequest> getNewRequestAlert() {
        return newRequestAlert;
    }

    public void clearRequestAlert() {
        newRequestAlert.setValue(null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        requestsSub.close();
        chatsSub.close();
    }
}
