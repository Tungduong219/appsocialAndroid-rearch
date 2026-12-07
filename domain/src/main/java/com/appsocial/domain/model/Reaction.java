package com.appsocial.domain.model;

/**
 * Post emoji/heart reaction keyed deterministically by actorUid (QT3, C6, Table 4.4).
 */
public final class Reaction {

    public static final String TYPE_HEART = "HEART";

    private final String actorUid;
    private final String reactionType;
    private final long createdAtMillis;

    public Reaction(String actorUid, String reactionType, long createdAtMillis) {
        this.actorUid = actorUid;
        this.reactionType = reactionType != null ? reactionType : TYPE_HEART;
        this.createdAtMillis = createdAtMillis;
    }

    public String getActorUid() { return actorUid; }
    public String getReactionType() { return reactionType; }
    public long getCreatedAtMillis() { return createdAtMillis; }
}
