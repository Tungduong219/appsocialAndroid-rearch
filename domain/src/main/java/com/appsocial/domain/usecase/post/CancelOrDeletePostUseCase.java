package com.appsocial.domain.usecase.post;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PostRepository;
import com.appsocial.domain.port.PublishQueuePort;

/**
 * Coordinates pre-publish cancellation and post-publish deletion via trusted PublishService (AD11).
 */
public final class CancelOrDeletePostUseCase {

    private final AuthGateway authGateway;
    private final PublishQueuePort queuePort;
    private final PostRepository postRepository;

    public CancelOrDeletePostUseCase(
            AuthGateway authGateway,
            PublishQueuePort queuePort,
            PostRepository postRepository
    ) {
        this.authGateway = authGateway;
        this.queuePort = queuePort;
        this.postRepository = postRepository;
    }

    public void cancelPending(
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    ) {
        if (operationId == null || operationId.trim().isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Thiếu mã thao tác để hủy."
            )));
            return;
        }
        queuePort.cancel(operationId, callback);
    }

    public void deletePublishedPost(
            String postId,
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.UNAUTHORIZED,
                    "Bạn cần đăng nhập để xóa bài."
            )));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Thiếu mã bài viết."
            )));
            return;
        }
        postRepository.deletePost(session.getUid(), postId, operationId, callback);
    }
}
