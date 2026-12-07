package com.appsocial.data.remote;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.FriendRequest;
import com.appsocial.domain.model.UserSummary;
import com.appsocial.domain.port.FriendRepository;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Implements IF06 FriendRepository using scoped profileSearch queries and atomic WriteBatch friendships.
 */
public final class FirebaseFriendAdapter implements FriendRepository {

    private final FirebaseFirestore db;

    public FirebaseFriendAdapter(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public void searchUsers(
            String viewerUid,
            String keyword,
            int limit,
            Callback<Result<List<UserSummary>, DomainError>> callback
    ) {
        String normalized = keyword.trim().toLowerCase(Locale.ROOT);
        db.collection("users").document(viewerUid).collection("friends").get()
                .addOnSuccessListener(friendSnap -> {
                    Set<String> friendIds = new HashSet<>();
                    for (DocumentSnapshot d : friendSnap.getDocuments()) {
                        friendIds.add(d.getId());
                    }
                    db.collection("friendRequests")
                            .whereEqualTo("fromUid", viewerUid)
                            .whereEqualTo("status", "pending")
                            .get()
                            .addOnSuccessListener(sentSnap -> {
                                Set<String> sentIds = new HashSet<>();
                                for (DocumentSnapshot d : sentSnap.getDocuments()) {
                                    String toUid = d.getString("toUid");
                                    if (toUid != null) sentIds.add(toUid);
                                }
                                db.collection("profileSearch")
                                        .orderBy("normalizedName")
                                        .startAt(normalized)
                                        .endAt(normalized + "\uf8ff")
                                        .limit(limit)
                                        .get()
                                        .addOnSuccessListener(searchSnap -> {
                                            List<UserSummary> results = new ArrayList<>();
                                            for (DocumentSnapshot d : searchSnap.getDocuments()) {
                                                String uid = d.getId();
                                                if (uid.equals(viewerUid)) continue;
                                                UserSummary.RelationState rel = friendIds.contains(uid)
                                                        ? UserSummary.RelationState.FRIEND
                                                        : sentIds.contains(uid)
                                                        ? UserSummary.RelationState.REQUEST_SENT
                                                        : UserSummary.RelationState.NONE;
                                                results.add(new UserSummary(
                                                        uid,
                                                        d.getString("displayName"),
                                                        d.getString("avatarObjectPath"),
                                                        rel
                                                ));
                                            }
                                            callback.onComplete(Result.success(results));
                                        })
                                        .addOnFailureListener(e -> callback.onComplete(Result.failure(
                                                FirebaseErrorMapper.map(e, "Lỗi tìm kiếm người dùng")
                                        )));
                            })
                            .addOnFailureListener(e -> callback.onComplete(Result.failure(
                                    FirebaseErrorMapper.map(e, "Lỗi tải trạng thái lời mời")
                            )));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi tải danh sách bạn bè")
                )));
    }

    @Override
    public void sendFriendRequest(
            String fromUid,
            String toUid,
            Callback<Result<Void, DomainError>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("fromUid", fromUid);
        data.put("toUid", toUid);
        data.put("status", "pending");
        data.put("createdAtMillis", System.currentTimeMillis());

        db.collection("friendRequests").add(data)
                .addOnSuccessListener(ref -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi gửi lời mời kết bạn")
                )));
    }

    @Override
    public void acceptFriendRequest(
            String requestId,
            String fromUid,
            String toUid,
            Callback<Result<Void, DomainError>> callback
    ) {
        long now = System.currentTimeMillis();
        WriteBatch batch = db.batch();

        DocumentReference reqRef = db.collection("friendRequests").document(requestId);
        Map<String, Object> reqUpdate = new HashMap<>();
        reqUpdate.put("status", "accepted");
        reqUpdate.put("acceptedAtMillis", now);
        batch.update(reqRef, reqUpdate);

        Map<String, Object> forward = new HashMap<>();
        forward.put("friendUid", fromUid);
        forward.put("requestId", requestId);
        forward.put("sinceMillis", now);
        batch.set(db.collection("users").document(toUid).collection("friends").document(fromUid), forward);

        Map<String, Object> reverse = new HashMap<>();
        reverse.put("friendUid", toUid);
        reverse.put("requestId", requestId);
        reverse.put("sinceMillis", now);
        batch.set(db.collection("users").document(fromUid).collection("friends").document(toUid), reverse);

        batch.commit()
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi chấp nhận lời mời kết bạn")
                )));
    }

    @Override
    public void rejectOrCancelRequest(
            String requestId,
            Callback<Result<Void, DomainError>> callback
    ) {
        db.collection("friendRequests").document(requestId).delete()
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi xóa lời mời kết bạn")
                )));
    }

    @Override
    public void unfriend(
            String uid,
            String friendUid,
            Callback<Result<Void, DomainError>> callback
    ) {
        WriteBatch batch = db.batch();
        batch.delete(db.collection("users").document(uid).collection("friends").document(friendUid));
        batch.delete(db.collection("users").document(friendUid).collection("friends").document(uid));
        batch.commit()
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi hủy kết bạn")
                )));
    }

    @Override
    public Subscription observeIncomingRequests(
            String uid,
            Callback<Result<List<FriendRequest>, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("friendRequests")
                .whereEqualTo("toUid", uid)
                .whereEqualTo("status", "pending")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải lời mời kết bạn")));
                        return;
                    }
                    if (snap == null || snap.isEmpty()) {
                        observer.onComplete(Result.success(new ArrayList<>()));
                        return;
                    }
                    List<FriendRequest> requests = new ArrayList<>();
                    List<DocumentSnapshot> docs = snap.getDocuments();
                    int[] remaining = {docs.size()};
                    for (DocumentSnapshot d : docs) {
                        String fromUid = d.getString("fromUid");
                        Long createdAt = d.getLong("createdAtMillis");
                        if (fromUid == null) {
                            remaining[0]--;
                            if (remaining[0] == 0) observer.onComplete(Result.success(requests));
                            continue;
                        }
                        db.collection("profileSearch").document(fromUid).get()
                                .addOnSuccessListener(profileDoc -> {
                                    requests.add(new FriendRequest(
                                            d.getId(),
                                            fromUid,
                                            uid,
                                            profileDoc.getString("displayName"),
                                            profileDoc.getString("avatarObjectPath"),
                                            FriendRequest.Status.PENDING,
                                            createdAt != null ? createdAt : 0L
                                    ));
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        observer.onComplete(Result.success(requests));
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        observer.onComplete(Result.success(requests));
                                    }
                                });
                    }
                });
        return reg::remove;
    }

    @Override
    public Subscription observeFriends(
            String uid,
            Callback<Result<List<UserSummary>, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("users").document(uid)
                .collection("friends")
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải danh sách bạn bè")));
                        return;
                    }
                    if (snap == null || snap.isEmpty()) {
                        observer.onComplete(Result.success(new ArrayList<>()));
                        return;
                    }
                    List<UserSummary> friends = new ArrayList<>();
                    List<DocumentSnapshot> docs = snap.getDocuments();
                    int[] remaining = {docs.size()};
                    for (DocumentSnapshot d : docs) {
                        String friendUid = d.getId();
                        db.collection("profileSearch").document(friendUid).get()
                                .addOnSuccessListener(profileDoc -> {
                                    friends.add(new UserSummary(
                                            friendUid,
                                            profileDoc.getString("displayName"),
                                            profileDoc.getString("avatarObjectPath"),
                                            UserSummary.RelationState.FRIEND
                                    ));
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        observer.onComplete(Result.success(friends));
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        observer.onComplete(Result.success(friends));
                                    }
                                });
                    }
                });
        return reg::remove;
    }
}
