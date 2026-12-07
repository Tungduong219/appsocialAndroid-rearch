package com.appsocial.domain.usecase.friend;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.model.UserSummary;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.FriendRepository;
import java.util.List;

/**
 * QT4: Friend search, requests, atomic accept, reject, and unfriend use cases.
 */
public final class FriendUseCases {

    public static final int DEFAULT_SEARCH_LIMIT = 20;

    private final AuthGateway authGateway;
    private final FriendRepository friendRepository;

    public FriendUseCases(AuthGateway authGateway, FriendRepository friendRepository) {
        this.authGateway = authGateway;
        this.friendRepository = friendRepository;
    }

    public void searchUsers(String keyword, Callback<Result<List<UserSummary>, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        String trimmed = keyword != null ? keyword.trim() : "";
        if (trimmed.isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Vui lòng nhập từ khóa tìm kiếm.")));
            return;
        }
        friendRepository.searchUsers(session.getUid(), trimmed, DEFAULT_SEARCH_LIMIT, callback);
    }

    public void sendRequest(String targetUid, Callback<Result<Void, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        if (targetUid == null || targetUid.equals(session.getUid())) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Không thể kết bạn với chính mình.")));
            return;
        }
        friendRepository.sendFriendRequest(session.getUid(), targetUid, callback);
    }

    public void acceptRequest(FriendRequest request, Callback<Result<Void, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        if (request == null || !session.getUid().equals(request.getToUid())) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.FORBIDDEN, "Chỉ người nhận mới được chấp nhận lời mời.")));
            return;
        }
        friendRepository.acceptFriendRequest(request.getRequestId(), request.getFromUid(), request.getToUid(), callback);
    }

    public void rejectOrCancelRequest(String requestId, Callback<Result<Void, DomainError>> callback) {
        if (requestId == null || requestId.trim().isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Thiếu mã lời mời.")));
            return;
        }
        friendRepository.rejectOrCancelRequest(requestId, callback);
    }

    public void unfriend(String friendUid, Callback<Result<Void, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        friendRepository.unfriend(session.getUid(), friendUid, callback);
    }

    public Subscription observeIncomingRequests(Callback<Result<List<FriendRequest>, DomainError>> observer) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return Subscription.NO_OP;
        }
        return friendRepository.observeIncomingRequests(session.getUid(), observer);
    }

    public Subscription observeFriends(Callback<Result<List<UserSummary>, DomainError>> observer) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return Subscription.NO_OP;
        }
        return friendRepository.observeFriends(session.getUid(), observer);
    }
}
