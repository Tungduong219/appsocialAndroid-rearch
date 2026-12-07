package com.appsocial.domain.model;

import java.util.Objects;

/**
 * Immutable 1-1 message model scoped under conversations/{conversationId}/messages/{messageId}.
 */
public final class Message {

    private final String messageId;
    private final String conversationId;
    private final String senderUid;
    private final String operationId;
    private final String payloadHash;
    private final String text;
    private final long createdAtMillis;
    private final boolean confirmedByServer;

    public Message(
            String messageId,
            String conversationId,
            String senderUid,
            String operationId,
            String payloadHash,
            String text,
            long createdAtMillis,
            boolean confirmedByServer
    ) {
        this.messageId = Objects.requireNonNull(messageId, "messageId must not be null");
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId must not be null");
        this.senderUid = Objects.requireNonNull(senderUid, "senderUid must not be null");
        this.operationId = operationId;
        this.payloadHash = payloadHash;
        this.text = text != null ? text : "";
        this.createdAtMillis = createdAtMillis;
        this.confirmedByServer = confirmedByServer;
    }

    public String getMessageId() { return messageId; }
    public String getConversationId() { return conversationId; }
    public String getSenderUid() { return senderUid; }
    public String getOperationId() { return operationId; }
    public String getPayloadHash() { return payloadHash; }
    public String getText() { return text; }
    public long getCreatedAtMillis() { return createdAtMillis; }
    public boolean isConfirmedByServer() { return confirmedByServer; }

    /** Deterministic 1-1 conversation ID for two sorted participant UIDs. */
    public static String deterministicConversationId(String uidA, String uidB) {
        if (uidA.compareTo(uidB) <= 0) {
            return uidA + "_" + uidB;
        }
        return uidB + "_" + uidA;
    }
}
