package com.appsocial.domain.model;

/**
 * Private user profile stored under users/{uid} (Table 4.4).
 */
public final class UserProfile {

    private final String uid;
    private final String email;
    private final String displayName;
    private final String avatarObjectPath;
    private final boolean searchConsent;
    private final long createdAtMillis;

    public UserProfile(
            String uid,
            String email,
            String displayName,
            String avatarObjectPath,
            boolean searchConsent,
            long createdAtMillis
    ) {
        this.uid = uid;
        this.email = email != null ? email : "";
        this.displayName = displayName != null ? displayName : "";
        this.avatarObjectPath = avatarObjectPath;
        this.searchConsent = searchConsent;
        this.createdAtMillis = createdAtMillis;
    }

    public String getUid() { return uid; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public String getAvatarObjectPath() { return avatarObjectPath; }
    public boolean isSearchConsent() { return searchConsent; }
    public long getCreatedAtMillis() { return createdAtMillis; }
}
