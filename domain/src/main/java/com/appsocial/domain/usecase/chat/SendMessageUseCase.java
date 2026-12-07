package com.appsocial.domain.usecase.chat;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.HashUtils;
import com.appsocial.domain.common.IdGenerator;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OperationHandle;
import com.appsocial.domain.model.PrivacyState;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PublishQueuePort;

/**
 * QT3 / QT5: Validates session, non-empty text, privacy lock, and enqueues chat messages into Outbox.
 */
public final class SendMessageUseCase {

    public static final int MAX_MESSAGE_CHARS = 1000;

    private final AuthGateway authGateway;
    private final PublishQueuePort queuePort;
    private final PrivacyController privacyController;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public SendMessageUseCase(
            AuthGateway authGateway,
            PublishQueuePort queuePort,
            PrivacyController privacyController,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.authGateway = authGateway;
        this.queuePort = queuePort;
        this.privacyController = privacyController;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    public void execute(
            String recipientUid,
            String rawText,
            Callback<Result<OperationHandle, DomainError>> callback
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Bạn cần đăng nhập để nhắn tin.")));
            return;
        }
        if (privacyController != null && privacyController.getCurrentState() == PrivacyState.PROTECTED) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.FORBIDDEN, "Thiết bị đang bị che/úp, không tiếp nhận tin nhắn mới.")));
            return;
        }
        if (recipientUid == null || recipientUid.trim().isEmpty() || recipientUid.equals(session.getUid())) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Người nhận không hợp lệ.")));
            return;
        }
        String text = rawText != null ? rawText.trim() : "";
        if (text.isEmpty() || text.length() > MAX_MESSAGE_CHARS) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Tin nhắn không được rỗng và tối đa 1000 ký tự.")));
            return;
        }

        String conversationId = Message.deterministicConversationId(session.getUid(), recipientUid);
        String operationId = idGenerator.nextId();
        String messageId = idGenerator.nextId();
        String payloadHash = HashUtils.canonicalMessagePayloadHash(
                conversationId,
                session.getUid(),
                messageId,
                text
        );

        MessageCommand command = new MessageCommand(
                operationId,
                messageId,
                conversationId,
                session.getUid(),
                recipientUid,
                text,
                payloadHash,
                clock.nowMillis()
        );
        queuePort.enqueueMessage(command, callback);
    }

    public Subscription observe(String operationId, Callback<SendState> observer) {
        return queuePort.observe(operationId, observer);
    }
}
