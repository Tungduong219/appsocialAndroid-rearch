package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.PublishOperationResult;
import java.util.List;

/**
 * IF03: Post persistence & trusted PublishService invocation port (AD01, AD11).
 */
public interface PostRepository {

    void commitOnce(
            PublishCommand command,
            Callback<Result<PublishOperationResult, DomainError>> callback
    );

    void findOperation(
            String ownerUid,
            String operationId,
            Callback<Result<PublishOperationResult, DomainError>> callback
    );

    void cancelOperation(
            String ownerUid,
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    );

    void deletePost(
            String ownerUid,
            String postId,
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    );

    Subscription observeFeed(
            String viewerUid,
            int limitPerAuthor,
            Callback<Result<List<Post>, DomainError>> observer
    );

    Subscription observeAuthorPosts(
            String authorUid,
            int limit,
            Callback<Result<List<Post>, DomainError>> observer
    );

    void getPost(
            String authorUid,
            String postId,
            Callback<Result<Post, DomainError>> callback
    );

    void toggleReaction(
            String authorUid,
            String postId,
            String actorUid,
            String reactionType,
            Callback<Result<Void, DomainError>> callback
    );

    void addComment(
            String authorUid,
            String postId,
            String actorUid,
            String text,
            Callback<Result<Void, DomainError>> callback
    );

    Subscription observeComments(
            String authorUid,
            String postId,
            Callback<Result<List<Comment>, DomainError>> observer
    );
}
