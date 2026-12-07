package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.MediaRef;
import com.appsocial.domain.model.PostMedia;

/**
 * IF04: Create-only remote media upload and lookup boundary (AD04, AD11).
 */
public interface MediaPort {

    void uploadCreateOnly(
            MediaRef ref,
            String localFilePath,
            Callback<Result<PostMedia, DomainError>> callback
    );

    void findUploaded(
            MediaRef ref,
            Callback<Result<PostMedia, DomainError>> callback
    );

    void uploadAvatar(
            String ownerUid,
            String localFilePath,
            Callback<Result<String, DomainError>> callback
    );

    void resolveDownloadUrl(
            String objectPath,
            Callback<Result<String, DomainError>> callback
    );
}
