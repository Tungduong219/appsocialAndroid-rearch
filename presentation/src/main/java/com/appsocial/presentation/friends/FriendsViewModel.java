package com.appsocial.presentation.friends;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.model.UserProfile;
import com.appsocial.domain.model.UserSummary;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.usecase.friend.FriendUseCases;
import com.appsocial.domain.usecase.post.ObserveFeedUseCase;
import com.appsocial.domain.usecase.profile.ProfileUseCases;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel for Friends, User Search, and User Detail screens (QT4).
 */
public final class FriendsViewModel extends ViewModel {

    private final AuthGateway authGateway;
    private final FriendUseCases friendUseCases;
    private final ProfileUseCases profileUseCases;
    private final ObserveFeedUseCase observeFeedUseCase;

    private final MutableLiveData<List<UserSummary>> friends = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<FriendRequest>> requests = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<UserSummary>> searchResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<UserProfile> targetProfile = new MutableLiveData<>(null);
    private final MutableLiveData<Integer> targetFriendCount = new MutableLiveData<>(0);
    private final MutableLiveData<List<Post>> targetPosts = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>(null);

    private Subscription friendsSub = Subscription.NO_OP;
    private Subscription reqSub = Subscription.NO_OP;
    private Subscription profileSub = Subscription.NO_OP;
    private Subscription countSub = Subscription.NO_OP;
    private Subscription postsSub = Subscription.NO_OP;
    private boolean startedFriends = false;

    public FriendsViewModel(
            AuthGateway authGateway,
            FriendUseCases friendUseCases,
            ProfileUseCases profileUseCases,
            ObserveFeedUseCase observeFeedUseCase
    ) {
        this.authGateway = authGateway;
        this.friendUseCases = friendUseCases;
        this.profileUseCases = profileUseCases;
        this.observeFeedUseCase = observeFeedUseCase;
    }

    public String getCurrentUid() {
        Session s = authGateway.currentSession();
        return s != null ? s.getUid() : null;
    }

    public void startObservingFriends() {
        if (startedFriends) return;
        startedFriends = true;
        friendsSub = friendUseCases.observeFriends(res -> {
            if (res.isSuccess()) friends.postValue(res.getValue());
        });
        reqSub = friendUseCases.observeIncomingRequests(res -> {
            if (res.isSuccess()) requests.postValue(res.getValue());
        });
    }

    public void startObservingUserDetail(String targetUid) {
        startObservingFriends();
        profileSub.close();
        countSub.close();
        postsSub.close();

        profileSub = profileUseCases.observeProfile(targetUid, res -> {
            if (res.isSuccess()) targetProfile.postValue(res.getValue());
        });
        countSub = profileUseCases.observeFriendCount(targetUid, res -> {
            if (res.isSuccess()) targetFriendCount.postValue(res.getValue());
        });
        postsSub = observeFeedUseCase.observeAuthorPosts(targetUid, res -> {
            if (res.isSuccess()) targetPosts.postValue(res.getValue());
        });
    }

    public void search(String keyword) {
        friendUseCases.searchUsers(keyword, res -> {
            if (res.isSuccess()) {
                searchResults.postValue(res.getValue());
                if (res.getValue().isEmpty()) {
                    toastMessage.postValue("Không tìm thấy người dùng phù hợp.");
                }
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void sendRequest(String targetUid) {
        friendUseCases.sendRequest(targetUid, res ->
                toastMessage.postValue(res.isSuccess() ? "Đã gửi lời mời kết bạn" : res.getError().getMessage()));
    }

    public void acceptRequest(FriendRequest req) {
        friendUseCases.acceptRequest(req, res ->
                toastMessage.postValue(res.isSuccess() ? "Đã kết bạn" : res.getError().getMessage()));
    }

    public void rejectRequest(String requestId) {
        friendUseCases.rejectOrCancelRequest(requestId, res ->
                toastMessage.postValue(res.isSuccess() ? "Đã từ chối lời mời" : res.getError().getMessage()));
    }

    public void unfriend(String friendUid) {
        friendUseCases.unfriend(friendUid, res ->
                toastMessage.postValue(res.isSuccess() ? "Đã hủy kết bạn" : res.getError().getMessage()));
    }

    public LiveData<List<UserSummary>> getFriends() { return friends; }
    public LiveData<List<FriendRequest>> getRequests() { return requests; }
    public LiveData<List<UserSummary>> getSearchResults() { return searchResults; }
    public LiveData<UserProfile> getTargetProfile() { return targetProfile; }
    public LiveData<Integer> getTargetFriendCount() { return targetFriendCount; }
    public LiveData<List<Post>> getTargetPosts() { return targetPosts; }
    public LiveData<String> getToastMessage() { return toastMessage; }
    public void clearToast() { toastMessage.setValue(null); }

    @Override
    protected void onCleared() {
        super.onCleared();
        friendsSub.close();
        reqSub.close();
        profileSub.close();
        countSub.close();
        postsSub.close();
    }
}
