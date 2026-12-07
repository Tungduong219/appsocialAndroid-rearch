package com.appsocial.data.remote;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.UserProfile;
import com.appsocial.domain.port.ProfileRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;

/**
 * ProfileRepository reading private users/{uid} for self and minimal profileSearch/{uid} for peers.
 */
public final class FirebaseProfileAdapter implements ProfileRepository {

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public FirebaseProfileAdapter(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Override
    public Subscription observeProfile(
            String uid,
            Callback<Result<UserProfile, DomainError>> observer
    ) {
        String currentUid = auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : null;
        boolean isSelf = uid.equals(currentUid);
        String collection = isSelf ? "users" : "profileSearch";

        ListenerRegistration reg = db.collection(collection).document(uid)
                .addSnapshotListener((doc, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải hồ sơ")));
                        return;
                    }
                    if (doc == null || !doc.exists()) {
                        observer.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Không tìm thấy người dùng.")));
                        return;
                    }
                    Boolean consent = doc.getBoolean("searchConsent");
                    Long createdAt = doc.getLong("createdAtMillis");
                    observer.onComplete(Result.success(new UserProfile(
                            uid,
                            isSelf ? doc.getString("email") : "",
                            doc.getString("displayName"),
                            doc.getString("avatarObjectPath"),
                            consent == null || consent,
                            createdAt != null ? createdAt : 0L
                    )));
                });
        return reg::remove;
    }

    @Override
    public Subscription observeFriendCount(
            String uid,
            Callback<Result<Integer, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("users").document(uid)
                .collection("friends")
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi đếm bạn bè")));
                        return;
                    }
                    observer.onComplete(Result.success(snap != null ? snap.size() : 0));
                });
        return reg::remove;
    }

    @Override
    public void updateAvatarObjectPath(
            String uid,
            String avatarObjectPath,
            Callback<Result<Void, DomainError>> callback
    ) {
        WriteBatch batch = db.batch();
        batch.update(db.collection("users").document(uid), "avatarObjectPath", avatarObjectPath);
        batch.update(db.collection("profileSearch").document(uid), "avatarObjectPath", avatarObjectPath);
        batch.commit()
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi cập nhật ảnh đại diện")
                )));
    }

    @Override
    public void updateSearchConsent(
            String uid,
            boolean searchConsent,
            Callback<Result<Void, DomainError>> callback
    ) {
        db.collection("users").document(uid)
                .update("searchConsent", searchConsent)
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi cập nhật quyền tìm kiếm")
                )));
    }
}
