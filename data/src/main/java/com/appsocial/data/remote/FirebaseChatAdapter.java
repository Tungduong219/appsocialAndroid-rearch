package com.appsocial.data.remote;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Message;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.RecentChat;
import com.appsocial.domain.port.ChatRepository;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Implements IF05 ChatRepository on scoped conversations/{conversationId}/messages/{messageId} (AD01, MV3).
 */
public final class FirebaseChatAdapter implements ChatRepository {

    private final FirebaseFirestore db;

    public FirebaseChatAdapter(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public void sendMessageOnce(
            MessageCommand command,
            Callback<Result<Message, DomainError>> callback
    ) {
        String cid = command.getConversationId();
        DocumentReference convRef = db.collection("conversations").document(cid);
        DocumentReference msgRef = convRef.collection("messages").document(command.getMessageId());

        convRef.get().addOnSuccessListener(convSnap -> {
            WriteBatch batch = db.batch();
            long now = System.currentTimeMillis();
            if (!convSnap.exists()) {
                Map<String, Object> convData = new HashMap<>();
                List<String> members = Arrays.asList(command.getSenderUid(), command.getRecipientUid());
                Collections.sort(members);
                convData.put("conversationId", cid);
                convData.put("memberUids", members);
                convData.put("createdAtMillis", now);
                batch.set(convRef, convData);
            }

            Map<String, Object> msgData = new HashMap<>();
            msgData.put("messageId", command.getMessageId());
            msgData.put("conversationId", cid);
            msgData.put("senderUid", command.getSenderUid());
            msgData.put("operationId", command.getOperationId());
            msgData.put("payloadHash", command.getPayloadHash());
            msgData.put("text", command.getText());
            msgData.put("createdAtMillis", now);
            batch.set(msgRef, msgData);

            // Update recentChats summaries for both sides
            Map<String, Object> myRecent = new HashMap<>();
            myRecent.put("conversationId", cid);
            myRecent.put("friendUid", command.getRecipientUid());
            myRecent.put("lastMessage", command.getText());
            myRecent.put("hasUnread", false);
            myRecent.put("updatedAtMillis", now);
            batch.set(
                    db.collection("users").document(command.getSenderUid())
                            .collection("recentChats").document(command.getRecipientUid()),
                    myRecent,
                    SetOptions.merge()
            );

            Map<String, Object> peerRecent = new HashMap<>();
            peerRecent.put("conversationId", cid);
            peerRecent.put("friendUid", command.getSenderUid());
            peerRecent.put("lastMessage", command.getText());
            peerRecent.put("hasUnread", true);
            peerRecent.put("updatedAtMillis", now);
            batch.set(
                    db.collection("users").document(command.getRecipientUid())
                            .collection("recentChats").document(command.getSenderUid()),
                    peerRecent,
                    SetOptions.merge()
            );

            batch.commit()
                    .addOnSuccessListener(v -> callback.onComplete(Result.success(new Message(
                            command.getMessageId(),
                            cid,
                            command.getSenderUid(),
                            command.getOperationId(),
                            command.getPayloadHash(),
                            command.getText(),
                            now,
                            true
                    ))))
                    .addOnFailureListener(e -> callback.onComplete(Result.failure(
                            FirebaseErrorMapper.map(e, "Lỗi gửi tin nhắn")
                    )));
        }).addOnFailureListener(e -> callback.onComplete(Result.failure(
                FirebaseErrorMapper.map(e, "Không thể kiểm tra hội thoại")
        )));
    }

    @Override
    public Subscription observeMessages(
            String conversationId,
            int limit,
            Callback<Result<List<Message>, DomainError>> observer
    ) {
        final boolean[] closed = {false};
        final ListenerRegistration[] regHolder = {null};

        Runnable attachListener = () -> {
            if (closed[0]) return;
            regHolder[0] = db.collection("conversations").document(conversationId)
                    .collection("messages")
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(limit)
                    .addSnapshotListener((snap, err) -> {
                        if (err != null) {
                            observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải tin nhắn")));
                            return;
                        }
                        List<Message> list = new ArrayList<>();
                        if (snap != null) {
                            for (DocumentSnapshot d : snap.getDocuments()) {
                                Long ts = d.getLong("createdAtMillis");
                                boolean fromServer = !d.getMetadata().hasPendingWrites();
                                list.add(new Message(
                                        d.getId(),
                                        conversationId,
                                        d.getString("senderUid") != null ? d.getString("senderUid") : "",
                                        d.getString("operationId"),
                                        d.getString("payloadHash"),
                                        d.getString("text"),
                                        ts != null ? ts : 0L,
                                        fromServer
                                ));
                            }
                        }
                        Collections.reverse(list);
                        observer.onComplete(Result.success(list));
                    });
        };

        DocumentReference convRef = db.collection("conversations").document(conversationId);
        convRef.get().addOnSuccessListener(convSnap -> {
            if (closed[0]) return;
            if (convSnap.exists()) {
                attachListener.run();
                return;
            }
            String[] parts = conversationId.split("_", 2);
            if (parts.length == 2) {
                List<String> members = Arrays.asList(parts[0], parts[1]);
                Collections.sort(members);
                Map<String, Object> convData = new HashMap<>();
                convData.put("conversationId", conversationId);
                convData.put("memberUids", members);
                convData.put("createdAtMillis", System.currentTimeMillis());
                convRef.set(convData)
                        .addOnSuccessListener(v -> attachListener.run())
                        .addOnFailureListener(e -> {
                            // Even if creation fails (e.g. concurrent create), attempt listener attach
                            attachListener.run();
                        });
            } else {
                attachListener.run();
            }
        }).addOnFailureListener(e -> {
            if (!closed[0]) {
                observer.onComplete(Result.failure(FirebaseErrorMapper.map(e, "Không thể mở hội thoại")));
            }
        });

        return () -> {
            closed[0] = true;
            if (regHolder[0] != null) {
                regHolder[0].remove();
                regHolder[0] = null;
            }
        };
    }

    @Override
    public Subscription observeRecentChats(
            String ownerUid,
            Callback<Result<List<RecentChat>, DomainError>> observer
    ) {
        ListenerRegistration reg = db.collection("users").document(ownerUid)
                .collection("recentChats")
                .orderBy("updatedAtMillis", Query.Direction.DESCENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        observer.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi tải danh sách trò chuyện")));
                        return;
                    }
                    List<RecentChat> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot d : snap.getDocuments()) {
                            Long updated = d.getLong("updatedAtMillis");
                            Boolean unread = d.getBoolean("hasUnread");
                            list.add(new RecentChat(
                                    d.getString("conversationId"),
                                    d.getString("friendUid"),
                                    d.getString("friendDisplayName"),
                                    d.getString("friendAvatarObjectPath"),
                                    d.getString("lastMessage"),
                                    unread != null && unread,
                                    updated != null ? updated : 0L
                            ));
                        }
                    }
                    observer.onComplete(Result.success(list));
                });
        return reg::remove;
    }

    @Override
    public void markConversationRead(
            String ownerUid,
            String friendUid,
            Callback<Result<Void, DomainError>> callback
    ) {
        db.collection("users").document(ownerUid)
                .collection("recentChats").document(friendUid)
                .update("hasUnread", false)
                .addOnSuccessListener(v -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.success(null)));
    }
}
