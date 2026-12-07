package com.appsocial.presentation.feed;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.Reaction;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.usecase.chat.SendMessageUseCase;
import com.appsocial.domain.usecase.interaction.InteractionUseCases;
import com.appsocial.domain.usecase.post.ObserveFeedUseCase;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel for HomeFeed: zero direct Firebase imports; mediates feed, reactions, comments, and quick chat.
 */
public final class FeedViewModel extends ViewModel {

    private final AuthGateway authGateway;
    private final ObserveFeedUseCase observeFeedUseCase;
    private final InteractionUseCases interactionUseCases;
    private final SendMessageUseCase sendMessageUseCase;

    private final MutableLiveData<List<Post>> posts = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>(null);
    private Subscription feedSubscription = Subscription.NO_OP;
    private boolean started = false;

    public FeedViewModel(
            AuthGateway authGateway,
            ObserveFeedUseCase observeFeedUseCase,
            InteractionUseCases interactionUseCases,
            SendMessageUseCase sendMessageUseCase
    ) {
        this.authGateway = authGateway;
        this.observeFeedUseCase = observeFeedUseCase;
        this.interactionUseCases = interactionUseCases;
        this.sendMessageUseCase = sendMessageUseCase;
    }

    public void startObserving() {
        if (started) return;
        started = true;
        feedSubscription = observeFeedUseCase.observe(result -> {
            if (result.isSuccess()) {
                posts.postValue(result.getValue());
            } else {
                toastMessage.postValue(result.getError().getMessage());
            }
        });
    }

    public String getCurrentUid() {
        Session s = authGateway.currentSession();
        return s != null ? s.getUid() : null;
    }

    public LiveData<List<Post>> getPosts() {
        return posts;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void clearToast() {
        toastMessage.setValue(null);
    }

    public void toggleReaction(Post post) {
        interactionUseCases.toggleReaction(post.getAuthorUid(), post.getPostId(), Reaction.TYPE_HEART, res -> {
            if (res.isFailure()) {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void sendQuickMessage(String recipientUid, String rawText, Runnable onAccepted) {
        sendMessageUseCase.execute(recipientUid, rawText, res -> {
            if (res.isSuccess()) {
                toastMessage.postValue("Đã đưa tin nhắn vào hàng đợi gửi.");
                if (onAccepted != null) onAccepted.run();
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void addComment(String authorUid, String postId, String text) {
        interactionUseCases.addComment(authorUid, postId, text, res -> {
            if (res.isFailure()) {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public Subscription observeComments(
            String authorUid,
            String postId,
            com.appsocial.domain.common.Callback<com.appsocial.domain.common.Result<List<Comment>, com.appsocial.domain.common.DomainError>> cb
    ) {
        return interactionUseCases.observeComments(authorUid, postId, cb);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        feedSubscription.close();
    }
}
