package com.appsocial.presentation.profile;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.model.UserProfile;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.MediaPrepPort;
import com.appsocial.domain.port.PostRepository;
import com.appsocial.domain.usecase.auth.AuthUseCases;
import com.appsocial.domain.usecase.post.CancelOrDeletePostUseCase;
import com.appsocial.domain.usecase.post.ObserveFeedUseCase;
import com.appsocial.domain.usecase.profile.ProfileUseCases;
import java.util.Collections;
import java.util.List;

/**
 * MVVM ViewModel for Profile and SinglePost screens (including Storage avatar upload & PublishService delete).
 */
public final class ProfileViewModel extends ViewModel {

    private final AuthGateway authGateway;
    private final AuthUseCases authUseCases;
    private final ProfileUseCases profileUseCases;
    private final ObserveFeedUseCase observeFeedUseCase;
    private final PostRepository postRepository;
    private final CancelOrDeletePostUseCase cancelOrDeletePostUseCase;
    private final MediaPrepPort mediaPrepPort;

    private final MutableLiveData<UserProfile> profile = new MutableLiveData<>(null);
    private final MutableLiveData<Integer> friendCount = new MutableLiveData<>(0);
    private final MutableLiveData<List<Post>> myPosts = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Post> singlePost = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> loggedOut = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> postDeleted = new MutableLiveData<>(false);
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>(null);

    private Subscription profileSub = Subscription.NO_OP;
    private Subscription countSub = Subscription.NO_OP;
    private Subscription postsSub = Subscription.NO_OP;
    private boolean startedMyProfile = false;

    public ProfileViewModel(
            AuthGateway authGateway,
            AuthUseCases authUseCases,
            ProfileUseCases profileUseCases,
            ObserveFeedUseCase observeFeedUseCase,
            PostRepository postRepository,
            CancelOrDeletePostUseCase cancelOrDeletePostUseCase,
            MediaPrepPort mediaPrepPort
    ) {
        this.authGateway = authGateway;
        this.authUseCases = authUseCases;
        this.profileUseCases = profileUseCases;
        this.observeFeedUseCase = observeFeedUseCase;
        this.postRepository = postRepository;
        this.cancelOrDeletePostUseCase = cancelOrDeletePostUseCase;
        this.mediaPrepPort = mediaPrepPort;
    }

    public String getCurrentUid() {
        Session s = authGateway.currentSession();
        return s != null ? s.getUid() : null;
    }

    public void startObservingMyProfile() {
        if (startedMyProfile) return;
        String uid = getCurrentUid();
        if (uid == null) return;
        startedMyProfile = true;

        profileSub = profileUseCases.observeMyProfile(res -> {
            if (res.isSuccess()) profile.postValue(res.getValue());
        });
        countSub = profileUseCases.observeFriendCount(uid, res -> {
            if (res.isSuccess()) friendCount.postValue(res.getValue());
        });
        postsSub = observeFeedUseCase.observeAuthorPosts(uid, res -> {
            if (res.isSuccess()) myPosts.postValue(res.getValue());
        });
    }

    public void updateAvatar(String sourceUri) {
        String uid = getCurrentUid();
        if (uid == null) return;
        toastMessage.setValue("Đang nén và tải ảnh đại diện...");
        mediaPrepPort.prepareAvatarImage(sourceUri, uid, prepRes -> {
            if (prepRes.isFailure()) {
                toastMessage.postValue(prepRes.getError().getMessage());
                return;
            }
            profileUseCases.updateAvatar(prepRes.getValue(), res -> {
                if (res.isSuccess()) {
                    toastMessage.postValue("Cập nhật ảnh đại diện thành công!");
                } else {
                    toastMessage.postValue(res.getError().getMessage());
                }
            });
        });
    }

    public void loadSinglePost(String authorUid, String postId) {
        postRepository.getPost(authorUid, postId, res -> {
            if (res.isSuccess()) {
                singlePost.postValue(res.getValue());
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void deleteSinglePost(String postId, String operationId) {
        cancelOrDeletePostUseCase.deletePublishedPost(postId, operationId, res -> {
            if (res.isSuccess()) {
                toastMessage.postValue("Đã xóa bài viết");
                postDeleted.postValue(true);
            } else {
                toastMessage.postValue(res.getError().getMessage());
            }
        });
    }

    public void logout() {
        authUseCases.logout(res -> loggedOut.postValue(true));
    }

    public LiveData<UserProfile> getProfile() { return profile; }
    public LiveData<Integer> getFriendCount() { return friendCount; }
    public LiveData<List<Post>> getMyPosts() { return myPosts; }
    public LiveData<Post> getSinglePost() { return singlePost; }
    public LiveData<Boolean> getLoggedOut() { return loggedOut; }
    public LiveData<Boolean> getPostDeleted() { return postDeleted; }
    public LiveData<String> getToastMessage() { return toastMessage; }
    public void clearToast() { toastMessage.setValue(null); }

    @Override
    protected void onCleared() {
        super.onCleared();
        profileSub.close();
        countSub.close();
        postsSub.close();
    }
}
