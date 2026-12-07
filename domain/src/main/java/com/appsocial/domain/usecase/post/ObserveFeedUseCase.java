package com.appsocial.domain.usecase.post;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PostRepository;
import java.util.List;

/**
 * Observes the scoped friend + self feed through the single data boundary (AD01).
 */
public final class ObserveFeedUseCase {

    public static final int DEFAULT_PAGE_LIMIT = 20;

    private final AuthGateway authGateway;
    private final PostRepository postRepository;

    public ObserveFeedUseCase(AuthGateway authGateway, PostRepository postRepository) {
        this.authGateway = authGateway;
        this.postRepository = postRepository;
    }

    public Subscription observe(Callback<Result<List<Post>, DomainError>> observer) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(
                    DomainError.Code.UNAUTHORIZED,
                    "Chưa đăng nhập."
            )));
            return Subscription.NO_OP;
        }
        return postRepository.observeFeed(session.getUid(), DEFAULT_PAGE_LIMIT, observer);
    }

    public Subscription observeAuthorPosts(
            String authorUid,
            Callback<Result<List<Post>, DomainError>> observer
    ) {
        if (authorUid == null || authorUid.trim().isEmpty()) {
            observer.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Thiếu mã tác giả."
            )));
            return Subscription.NO_OP;
        }
        return postRepository.observeAuthorPosts(authorUid, DEFAULT_PAGE_LIMIT, observer);
    }
}
