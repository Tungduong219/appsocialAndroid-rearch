package com.appsocial.domain.model;

/**
 * Summary item displayed in the chat list screen.
 */
public final class RecentChat {

    private final String conversationId;
    private final String friendUid;
    private final String friendDisplayName;
    private final String friendAvatarObjectPath;
    private final String lastMessage;
    private final boolean hasUnread;
    private final long updatedAtMillis;

    public RecentChat(
            String conversationId,
            String friendUid,
            String friendDisplayName,
            String friendAvatarObjectPath,
            String lastMessage,
            boolean hasUnread,
            long updatedAtMillis
    ) {
        this.conversationId = conversationId;
        this.friendUid = friendUid;
        this.friendDisplayName = friendDisplayName != null ? friendDisplayName : "";
        this.friendAvatarObjectPath = friendAvatarObjectPath;
        this.lastMessage = lastMessage;
        this.hasUnread = hasUnread;
        this.updatedAtMillis = updatedAtMillis;
    }

    public String getConversationId() { return conversationId; }
    public String getFriendUid() { return friendUid; }
    public String getFriendDisplayName() { return friendDisplayName; }
    public String getFriendAvatarObjectPath() { return friendAvatarObjectPath; }
    public String getLastMessage() { return lastMessage; }
    public boolean isHasUnread() { return hasUnread; }
    public long getUpdatedAtMillis() { return updatedAtMillis; }
}
