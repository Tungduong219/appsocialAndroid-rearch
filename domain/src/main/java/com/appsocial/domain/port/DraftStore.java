package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.DraftPost;

/**
 * Sequential per-UID draft storage port separated from confirmed outbox records (AD06).
 */
public interface DraftStore {

    void saveDraftSequentially(
            DraftPost draft,
            Callback<Result<DraftPost, DomainError>> callback
    );

    void loadLatestDraft(
            String ownerUid,
            Callback<Result<DraftPost, DomainError>> callback
    );

    void clearDraft(String ownerUid, Callback<Result<Void, DomainError>> callback);
}
