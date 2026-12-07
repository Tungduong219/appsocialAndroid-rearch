package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.UserProfile;

/**
 * User profile observation and avatar/search-consent updates boundary.
 */
public interface ProfileRepository {

    Subscription observeProfile(
            String uid,
            Callback<Result<UserProfile, DomainError>> observer
    );

    Subscription observeFriendCount(
            String uid,
            Callback<Result<Integer, DomainError>> observer
    );

    void updateAvatarObjectPath(
            String uid,
            String avatarObjectPath,
            Callback<Result<Void, DomainError>> callback
    );

    void updateSearchConsent(
            String uid,
            boolean searchConsent,
            Callback<Result<Void, DomainError>> callback
    );
}
