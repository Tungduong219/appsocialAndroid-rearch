package com.appsocial.data.remote;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.Comment;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.model.Post;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.PublishOperationResult;
import com.appsocial.domain.port.PostRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implements IF03 PostRepository: calls trusted PublishService for mutations and aggregates
 * per-author paginated Firestore listeners for the private friend feed (AD01, AD11, Table 4.5).
 */
public final class FirebasePostAdapter implements PostRepository {

    private final FirebaseFirestore db;
    private final FirebaseFunctions functions;

    public FirebasePostAdapter(FirebaseFirestore db, FirebaseFunctions functions) {
        this.db = db;
        this.functions = functions;
    }

    @Override
    public void commitOnce(
            PublishCommand command,
            Callback<Result<PublishOperationResult, DomainError>> callback
    ) {
        if (command.getUploadedMedia() == null) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.MISSING_MEDIA,
                    "Thiếu metadata ảnh trước khi công bố."
            )));
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("operationId", command.getOperationId());
        payload.put("postId", command.getPostId());
        payload.put("caption", command.getCaption());
        payload.put("objectPath", command.getUploadedMedia().getObjectPath());
        payload.put("generation", command.getUploadedMedia().getGeneration());
        payload.put("mediaHash", command.getUploadedMedia().getMediaHash());
        payload.put("payloadHash", command.getPayloadHash());

        if (command.getLocation() != null) {
            GeoLocation loc = command.getLocation();
            Map<String, Object> locMap = new HashMap<>();
            locMap.put("latitude", loc.getLatitude());
            locMap.put("longitude", loc.getLongitude());
            locMap.put("accuracyMeters", loc.getAccuracyMeters());
            locMap.put("capturedAtMillis", loc.getCapturedAtMillis());
            locMap.put("placeName", loc.getPlaceName());
            payload.put("location", locMap);
        }

        functions.getHttpsCallable("publishPost").call(payload)
                .addOnSuccessListener(result -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) result.getData();
                    if (data == null) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.TRANSIENT_SERVICE,
                                "Phản hồi máy chủ rỗng."
                        )));
                        return;
                    }
                    String stateStr = String.valueOf(data.get("state"));
                    PublishOperationResult.LedgerState state = parseLedgerState(stateStr);
                    long createdAt = data.get("createdAtMillis") instanceof Number
                            ? ((Number) data.get("createdAtMillis")).longValue()
                            : 0L;
                    long deletedAt = data.get("deletedAtMillis") instanceof Number
                            ? ((Number) data.get("deletedAtMillis")).longValue()
                            : 0L;
                    callback.onComplete(Result.success(new PublishOperationResult(
                            command.getOperationId(),
                            command.getPostId(),
                            command.getPayloadHash(),
                            state,
                            createdAt,
                            deletedAt
                    )));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi công bố bài viết")
                )));
    }

    @Override
    public void findOperation(
            String ownerUid,
            String operationId,
            Callback<Result<PublishOperationResult, DomainError>> callback
    ) {
        db.collection("users").document(ownerUid)
                .collection("publishOperations").document(operationId)
                .get(Source.SERVER)
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onComplete(Result.success(new PublishOperationResult(
                                operationId,
                                "",
                                "",
                                PublishOperationResult.LedgerState.NOT_FOUND,
                                0L,
                                0L
                        )));
                        return;
                    }
                    String stateStr = doc.getString("state");
                    Long created = doc.getLong("createdAtMillis");
                    Long deleted = doc.getLong("deletedAtMillis");
                    callback.onComplete(Result.success(new PublishOperationResult(
                            operationId,
                            doc.getString("entityId"),
                            doc.getString("payloadHash"),
                            parseLedgerState(stateStr),
                            created != null ? created : 0L,
                            deleted != null ? deleted : 0L
                    )));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi đối chiếu sổ thao tác")
                )));
    }

    @Override
    public void cancelOperation(
            String ownerUid,
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("operationId", operationId);
        functions.getHttpsCallable("cancelPublish").call(data)
                .addOnSuccessListener(res -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>) res.getData();
                    String out = map != null ? String.valueOf(map.get("outcome")) : "CANCELLED";
                    if ("ALREADY_COMMITTED".equals(out)) {
                        callback.onComplete(Result.success(CancelOutcome.ALREADY_COMMITTED));
                    } else if ("DELETED".equals(out)) {
                        callback.onComplete(Result.success(CancelOutcome.DELETED));
                    } else {
                        callback.onComplete(Result.success(CancelOutcome.CANCELLED));
                    }
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi hủy thao tác")
                )));
    }

    @Override
    public void deletePost(
            String ownerUid,
            String postId,
            String operationId,
            Callback<Result<CancelOutcome, DomainError>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("postId", postId);
        if (operationId != null) {
            data.put("operationId", operationId);
        }
        functions.getHttpsCallable("deletePost").call(data)
                .addOnSuccessListener(res -> callback.onComplete(Result.success(CancelOutcome.DELETED)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi xóa bài viết")
                )));
    }

    @Override
    public Subscription observeFeed(
            String viewerUid,
            int limitPerAuthor,
            Callback<Result<List<Post>, DomainError>> observer
    ) {
        final Map<String, ListenerRegistration> authorListeners = new ConcurrentHashMap<>();
        final Map<String, List<Post>> postsByAuthor = new ConcurrentHashMap<>();
        final Object lock = new Object();

        Runnable emitMerged = () -> {
            Map<String, Post> deduped = new LinkedHashMap<>();
            synchronized (lock) {
                for (List<Post> list : postsByAuthor.values()) {
                    for (Post p : list) {
                        deduped.put(p.getPostId(), p);
                    }
                }
            }
            List<Post> merged = new ArrayList<>(deduped.values());
            Collections.sort(merged, (a, b) -> Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis()));
            observer.onComplete(Result.success(merged));
        };

        ListenerRegistration friendsReg = db.collection("users").document(viewerUid)
                .collection("friends")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(error, "Lỗi tải danh sách bạn bè")));
                        return;
                    }
                    Set<String> allowedAuthors = new HashSet<>();
                    allowedAuthors.add(viewerUid);
                    if (snapshot != null) {
                        for (DocumentSnapshot d : snapshot.getDocuments()) {
                            allowedAuthors.add(d.getId());
                        }
                    }

                    synchronized (lock) {
                        // Detach listeners for removed friends
                        Set<String> existing = new HashSet<>(authorListeners.keySet());
                        for (String oldUid : existing) {
                            if (!allowedAuthors.contains(oldUid)) {
                                ListenerRegistration reg = authorListeners.remove(oldUid);
                                if (reg != null) reg.remove();
                                postsByAuthor.remove(oldUid);
                            }
                        }

                        // Attach listeners for newly added authors
                        for (String authorUid : allowedAuthors) {
                            if (!authorListeners.containsKey(authorUid)) {
                                ListenerRegistration reg = db.collection("users").document(authorUid)
                                        .collection("posts")
                                        .whereEqualTo("status", "published")
                                        .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                                        .limit(limitPerAuthor)
                                        .addSnapshotListener((postSnap, postErr) -> {
                                            if (postErr != null) {
                                                // Graceful handling if unfriend occurred before friends listener propagated
                                                if (postErr.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                                    synchronized (lock) {
                                                        ListenerRegistration removed = authorListeners.remove(authorUid);
                                                        if (removed != null) removed.remove();
                                                        postsByAuthor.remove(authorUid);
                                                    }
                                                    emitMerged.run();
                                                }
                                                return;
                                            }
                                            List<Post> authorPosts = new ArrayList<>();
                                            if (postSnap != null) {
                                                for (DocumentSnapshot pd : postSnap.getDocuments()) {
                                                    Post post = mapPost(pd);
                                                    if (post != null) {
                                                        authorPosts.add(post);
                                                    }
                                                }
                                            }
                                            synchronized (lock) {
                                                postsByAuthor.put(authorUid, authorPosts);
                                            }
                                            emitMerged.run();
                                        });
                                authorListeners.put(authorUid, reg);
                            }
                        }
                    }
                    emitMerged.run();
                });

        return () -> {
            friendsReg.remove();
            synchronized (lock) {
                for (ListenerRegistration reg : authorListeners.values()) {
                    reg.remove();
                }
                authorListeners.clear();
                postsByAuthor.clear();
            }
        };
    }

    @Override
    public Subscription observeAuthorPosts(
            String authorUid,
            int limit,
            Callback<Result<List<Post>, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("users").document(authorUid)
                .collection("posts")
                .whereEqualTo("status", "published")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(limit)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải bài viết")));
                        return;
                    }
                    List<Post> result = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            Post post = mapPost(doc);
                            if (post != null) {
                                result.add(post);
                            }
                        }
                    }
                    observer.onComplete(Result.success(result));
                });
        return reg::remove;
    }

    @Override
    public void getPost(
            String authorUid,
            String postId,
            Callback<Result<Post, DomainError>> callback
    ) {
        db.collection("users").document(authorUid)
                .collection("posts").document(postId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Bài viết không tồn tại.")));
                        return;
                    }
                    Post post = mapPost(doc);
                    if (post == null || post.getStatus() != Post.Status.PUBLISHED) {
                        callback.onComplete(Result.failure(new DomainError(DomainError.Code.FORBIDDEN, "Bài viết đã bị xóa hoặc không khả dụng.")));
                        return;
                    }
                    callback.onComplete(Result.success(post));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi tải chi tiết bài viết")
                )));
    }

    @Override
    public void toggleReaction(
            String authorUid,
            String postId,
            String actorUid,
            String reactionType,
            Callback<Result<Void, DomainError>> callback
    ) {
        com.google.firebase.firestore.DocumentReference postRef = db.collection("users").document(authorUid)
                .collection("posts").document(postId);
        com.google.firebase.firestore.DocumentReference reactionRef = postRef.collection("reactions").document(actorUid);

        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(reactionRef);
            if (snap.exists()) {
                tx.delete(reactionRef);
                tx.update(postRef, "reactionCount", FieldValue.increment(-1));
            } else {
                Map<String, Object> map = new HashMap<>();
                map.put("actorUid", actorUid);
                map.put("reactionType", reactionType);
                map.put("createdAtMillis", System.currentTimeMillis());
                tx.set(reactionRef, map);
                tx.update(postRef, "reactionCount", FieldValue.increment(1));
            }
            return null;
        }).addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
          .addOnFailureListener(e -> callback.onComplete(Result.failure(
                  FirebaseErrorMapper.map(e, "Không thể thả cảm xúc")
          )));
    }

    @Override
    public void addComment(
            String authorUid,
            String postId,
            String actorUid,
            String text,
            Callback<Result<Void, DomainError>> callback
    ) {
        com.google.firebase.firestore.DocumentReference postRef = db.collection("users").document(authorUid)
                .collection("posts").document(postId);
        com.google.firebase.firestore.DocumentReference commentRef = postRef.collection("comments").document();

        Map<String, Object> map = new HashMap<>();
        map.put("commentId", commentRef.getId());
        map.put("postId", postId);
        map.put("authorUid", authorUid);
        map.put("actorUid", actorUid);
        map.put("text", text);
        map.put("createdAtMillis", System.currentTimeMillis());

        commentRef.set(map)
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Không thể gửi bình luận")
                )));
    }

    @Override
    public Subscription observeComments(
            String authorUid,
            String postId,
            Callback<Result<List<Comment>, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("users").document(authorUid)
                .collection("posts").document(postId)
                .collection("comments")
                .orderBy("createdAtMillis", Query.Direction.ASCENDING)
                .limit(50)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải bình luận")));
                        return;
                    }
                    List<Comment> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot d : snap.getDocuments()) {
                            Long ts = d.getLong("createdAtMillis");
                            list.add(new Comment(
                                    d.getId(),
                                    postId,
                                    authorUid,
                                    d.getString("actorUid"),
                                    d.getString("actorDisplayName"),
                                    d.getString("text"),
                                    ts != null ? ts : 0L
                            ));
                        }
                    }
                    observer.onComplete(Result.success(list));
                });
        return reg::remove;
    }

    @SuppressWarnings("unchecked")
    private static Post mapPost(DocumentSnapshot doc) {
        if (!doc.exists()) {
            return null;
        }
        String statusStr = doc.getString("status");
        Post.Status status = "deleted".equals(statusStr) ? Post.Status.DELETED : Post.Status.PUBLISHED;
        String objectPath = doc.getString("objectPath");
        String generation = doc.getString("generation");
        String mediaHash = doc.getString("mediaHash");
        String contentType = doc.getString("contentType");
        Long byteSize = doc.getLong("byteSize");
        PostMedia media = objectPath != null
                ? new PostMedia(
                        objectPath,
                        generation != null ? generation : "",
                        mediaHash != null ? mediaHash : "",
                        contentType != null ? contentType : "image/jpeg",
                        byteSize != null ? byteSize : 0L
                )
                : null;

        GeoLocation loc = null;
        Object rawLoc = doc.get("location");
        if (rawLoc instanceof Map) {
            Map<String, Object> lm = (Map<String, Object>) rawLoc;
            if (lm.get("latitude") instanceof Number && lm.get("longitude") instanceof Number) {
                loc = new GeoLocation(
                        ((Number) lm.get("latitude")).doubleValue(),
                        ((Number) lm.get("longitude")).doubleValue(),
                        lm.get("accuracyMeters") instanceof Number ? ((Number) lm.get("accuracyMeters")).floatValue() : 0f,
                        lm.get("capturedAtMillis") instanceof Number ? ((Number) lm.get("capturedAtMillis")).longValue() : 0L,
                        lm.get("placeName") != null ? String.valueOf(lm.get("placeName")) : null
                );
            }
        }

        Long createdAt = doc.getLong("createdAtMillis");
        Long reactionCount = doc.getLong("reactionCount");
        Long commentCount = doc.getLong("commentCount");
        return new Post(
                doc.getId(),
                doc.getString("authorUid") != null ? doc.getString("authorUid") : "",
                doc.getString("authorDisplayName"),
                doc.getString("authorAvatarObjectPath"),
                doc.getString("operationId"),
                doc.getString("payloadHash"),
                media,
                doc.getString("caption"),
                loc,
                createdAt != null ? createdAt : 0L,
                status,
                reactionCount != null ? reactionCount.intValue() : 0,
                null,
                commentCount != null ? commentCount.intValue() : 0
        );
    }

    private static PublishOperationResult.LedgerState parseLedgerState(String stateStr) {
        if ("COMMITTED".equals(stateStr)) return PublishOperationResult.LedgerState.COMMITTED;
        if ("CANCELLED".equals(stateStr)) return PublishOperationResult.LedgerState.CANCELLED;
        if ("DELETED".equals(stateStr)) return PublishOperationResult.LedgerState.DELETED;
        return PublishOperationResult.LedgerState.NOT_FOUND;
    }
}
