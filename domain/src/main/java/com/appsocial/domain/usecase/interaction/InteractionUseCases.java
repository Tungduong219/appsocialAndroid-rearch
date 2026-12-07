package com.appsocial.domain.usecase.interaction;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PostRepository;
import java.util.List;

/**
 * QT3: Emoji reactions and comments routed through the unified PostRepository boundary (C6).
 */
public final class InteractionUseCases {

    private final AuthGateway authGateway;
    private final PostRepository postRepository;

    public InteractionUseCases(AuthGateway authGateway, PostRepository postRepository) {
        this.authGateway = authGateway;
        this.postRepository = postRepository;
    }

    public void toggleReaction(
            String authorUid,
            String postId,
            String reactionType,
            Callback<Result<Void, DomainError>> callback
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        postRepository.toggleReaction(authorUid, postId, session.getUid(), reactionType, callback);
    }

    public void addComment(
            String authorUid,
            String postId,
            String rawText,
            Callback<Result<Void, DomainError>> callback
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        String text = rawText != null ? rawText.trim() : "";
        if (text.isEmpty() || text.length() > 500) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Bình luận không được rỗng và tối đa 500 ký tự.")));
            return;
        }
        postRepository.addComment(authorUid, postId, session.getUid(), text, callback);
    }

    public Subscription observeComments(
            String authorUid,
            String postId,
            Callback<Result<List<Comment>, DomainError>> observer
    ) {
        return postRepository.observeComments(authorUid, postId, observer);
    }
}
