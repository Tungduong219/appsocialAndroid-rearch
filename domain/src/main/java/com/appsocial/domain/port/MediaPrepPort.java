package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.PreparedMedia;

/**
 * Media preparation boundary executing compression and SHA-256 hashing off the UI thread (AV2).
 */
public interface MediaPrepPort {

    void preparePostImage(
            String sourceUriOrPath,
            String ownerUid,
            String postId,
            Callback<Result<PreparedMedia, DomainError>> callback
    );

    void prepareAvatarImage(
            String sourceUriOrPath,
            String ownerUid,
            Callback<Result<PreparedMedia, DomainError>> callback
    );
}
