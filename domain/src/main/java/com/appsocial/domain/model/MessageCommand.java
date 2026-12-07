package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Immutable command for queueing and idempotently sending a 1-1 chat message (IF05).
 */
public final class MessageCommand {

    private final String operationId;
    private final String messageId;
    private final String conversationId;
    private final String senderUid;
    private final String recipientUid;
    private final String text;
    private final String payloadHash;
    private final long createdAtLocalMillis;

    public MessageCommand(
            String operationId,
            String messageId,
            String conversationId,
            String senderUid,
            String recipientUid,
            String text,
            String payloadHash,
            long createdAtLocalMillis
    ) {
        this.operationId = Objects.requireNonNull(operationId, "operationId must not be null");
        this.messageId = Objects.requireNonNull(messageId, "messageId must not be null");
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId must not be null");
        this.senderUid = Objects.requireNonNull(senderUid, "senderUid must not be null");
        this.recipientUid = Objects.requireNonNull(recipientUid, "recipientUid must not be null");
        this.text = text != null ? text.trim() : "";
        this.payloadHash = Objects.requireNonNull(payloadHash, "payloadHash must not be null");
        this.createdAtLocalMillis = createdAtLocalMillis;
    }

    public String getOperationId() { return operationId; }
    public String getMessageId() { return messageId; }
    public String getConversationId() { return conversationId; }
    public String getSenderUid() { return senderUid; }
    public String getRecipientUid() { return recipientUid; }
    public String getText() { return text; }
    public String getPayloadHash() { return payloadHash; }
    public long getCreatedAtLocalMillis() { return createdAtLocalMillis; }
}
