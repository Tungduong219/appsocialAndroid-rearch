package com.appsocial.domain.model;

/**
 * Post comment model (R33-R36, Table 4.4).
 */
public final class Comment {

    private final String commentId;
    private final String postId;
    private final String authorUid;
    private final String actorUid;
    private final String actorDisplayName;
    private final String text;
    private final long createdAtMillis;

    public Comment(
            String commentId,
            String postId,
            String authorUid,
            String actorUid,
            String actorDisplayName,
            String text,
            long createdAtMillis
    ) {
        this.commentId = commentId;
        this.postId = postId;
        this.authorUid = authorUid;
        this.actorUid = actorUid;
        this.actorDisplayName = actorDisplayName != null ? actorDisplayName : "";
        this.text = text != null ? text : "";
        this.createdAtMillis = createdAtMillis;
    }

    public String getCommentId() { return commentId; }
    public String getPostId() { return postId; }
    public String getAuthorUid() { return authorUid; }
    public String getActorUid() { return actorUid; }
    public String getActorDisplayName() { return actorDisplayName; }
    public String getText() { return text; }
    public long getCreatedAtMillis() { return createdAtMillis; }
}
