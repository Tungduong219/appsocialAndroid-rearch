package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.UserSummary;
import java.util.List;

/**
 * IF06: Friend requests, atomic bidirectional friendships, and scoped user search boundary.
 */
public interface FriendRepository {

    void searchUsers(
            String viewerUid,
            String keyword,
            int limit,
            Callback<Result<List<UserSummary>, DomainError>> callback
    );

    void sendFriendRequest(
            String fromUid,
            String toUid,
            Callback<Result<Void, DomainError>> callback
    );

    void acceptFriendRequest(
            String requestId,
            String fromUid,
            String toUid,
            Callback<Result<Void, DomainError>> callback
    );

    void rejectOrCancelRequest(
            String requestId,
            Callback<Result<Void, DomainError>> callback
    );

    void unfriend(
            String uid,
            String friendUid,
            Callback<Result<Void, DomainError>> callback
    );

    Subscription observeIncomingRequests(
            String uid,
            Callback<Result<List<FriendRequest>, DomainError>> observer
    );

    Subscription observeFriends(
            String uid,
            Callback<Result<List<UserSummary>, DomainError>> observer
    );
}
