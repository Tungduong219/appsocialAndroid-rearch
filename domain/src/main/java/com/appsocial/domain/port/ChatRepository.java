package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.RecentChat;
import java.util.List;

/**
 * IF05: Conversation and 1-1 messaging repository boundary (AD01).
 */
public interface ChatRepository {

    void sendMessageOnce(
            MessageCommand command,
            Callback<Result<Message, DomainError>> callback
    );

    Subscription observeMessages(
            String conversationId,
            int limit,
            Callback<Result<List<Message>, DomainError>> observer
    );

    Subscription observeRecentChats(
            String ownerUid,
            Callback<Result<List<RecentChat>, DomainError>> observer
    );

    void markConversationRead(
            String ownerUid,
            String friendUid,
            Callback<Result<Void, DomainError>> callback
    );
}
