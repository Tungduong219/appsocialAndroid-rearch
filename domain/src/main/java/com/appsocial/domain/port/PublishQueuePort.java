package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OperationHandle;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.SendState;
import java.util.List;

/**
 * IF02: Durable outbox queue port decoupling UI/domain intent from network availability (AD03).
 */
public interface PublishQueuePort {

    void enqueuePost(
            PublishCommand command,
            Callback<Result<OperationHandle, DomainError>> callback
    );

    void enqueueMessage(
            MessageCommand command,
            Callback<Result<OperationHandle, DomainError>> callback
    );

    Subscription observe(String operationId, Callback<SendState> observer);

    Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer);

    void cancel(String operationId, Callback<Result<CancelOutcome, DomainError>> callback);

    void retry(String operationId, Callback<Result<Void, DomainError>> callback);

    void requestSync(String ownerUid);
}
