package com.appsocial.domain.usecase.profile;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.PreparedMedia;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.model.UserProfile;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.domain.port.ProfileRepository;

/**
 * Profile observation and Storage-backed avatar updates (replacing Base64 Firestore updates).
 */
public final class ProfileUseCases {

    private final AuthGateway authGateway;
    private final ProfileRepository profileRepository;
    private final MediaPort mediaPort;

    public ProfileUseCases(
            AuthGateway authGateway,
            ProfileRepository profileRepository,
            MediaPort mediaPort
    ) {
        this.authGateway = authGateway;
        this.profileRepository = profileRepository;
        this.mediaPort = mediaPort;
    }

    public Subscription observeMyProfile(Callback<Result<UserProfile, DomainError>> observer) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return Subscription.NO_OP;
        }
        return profileRepository.observeProfile(session.getUid(), observer);
    }

    public Subscription observeProfile(String uid, Callback<Result<UserProfile, DomainError>> observer) {
        return profileRepository.observeProfile(uid, observer);
    }

    public Subscription observeFriendCount(String uid, Callback<Result<Integer, DomainError>> observer) {
        return profileRepository.observeFriendCount(uid, observer);
    }

    public void updateAvatar(PreparedMedia media, Callback<Result<Void, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        if (media == null || media.getLocalPath() == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Ảnh đại diện không hợp lệ.")));
            return;
        }
        mediaPort.uploadAvatar(session.getUid(), media.getLocalPath(), uploadRes -> {
            if (uploadRes.isFailure()) {
                callback.onComplete(Result.failure(uploadRes.getError()));
                return;
            }
            profileRepository.updateAvatarObjectPath(session.getUid(), uploadRes.getValue(), callback);
        });
    }
}
