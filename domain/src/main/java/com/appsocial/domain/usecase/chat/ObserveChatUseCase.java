package com.appsocial.domain.usecase.chat;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.ChatRepository;
import java.util.List;

/**
 * QT5: Observes 1-1 conversation history and recent chat list through ChatRepository.
 */
public final class ObserveChatUseCase {

    public static final int DEFAULT_CHAT_PAGE_LIMIT = 20;

    private final AuthGateway authGateway;
    private final ChatRepository chatRepository;

    public ObserveChatUseCase(AuthGateway authGateway, ChatRepository chatRepository) {
        this.authGateway = authGateway;
        this.chatRepository = chatRepository;
    }

    public Subscription observeMessages(
            String peerUid,
            Callback<Result<List<Message>, DomainError>> observer
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return Subscription.NO_OP;
        }
        String conversationId = Message.deterministicConversationId(session.getUid(), peerUid);
        return chatRepository.observeMessages(conversationId, DEFAULT_CHAT_PAGE_LIMIT, observer);
    }

    public Subscription observeRecentChats(Callback<Result<List<RecentChat>, DomainError>> observer) {
        Session session = authGateway.currentSession();
        if (session == null) {
            observer.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return Subscription.NO_OP;
        }
        return chatRepository.observeRecentChats(session.getUid(), observer);
    }

    public void markRead(String peerUid, Callback<Result<Void, DomainError>> callback) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.")));
            return;
        }
        chatRepository.markConversationRead(session.getUid(), peerUid, callback);
    }
}
