package com.appsocial.data.remote;

import android.net.Uri;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.MediaRef;
import com.appsocial.domain.model.PostMedia;
import com.appsocial.domain.port.MediaPort;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageException;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;
import java.io.File;

/**
 * Create-only Firebase Cloud Storage implementation of MediaPort (IF04, AD04, AD11).
 * Never overwrites or deletes post media from client; returns immutable generation for PublishService.
 */
public final class StorageMediaAdapter implements MediaPort {

    private final FirebaseStorage storage;
    private final android.util.LruCache<String, String> urlCache = new android.util.LruCache<>(200);

    public StorageMediaAdapter(FirebaseStorage storage) {
        this.storage = storage;
    }

    public void clearUrlCache() {
        urlCache.evictAll();
    }

    @Override
    public void uploadCreateOnly(
            MediaRef ref,
            String localFilePath,
            Callback<Result<PostMedia, DomainError>> callback
    ) {
        StorageReference objectRef = storage.getReference().child(ref.expectedObjectPath());
        // Check existing object first so retries after lost ACK never attempt forbidden overwrite.
        objectRef.getMetadata()
                .addOnSuccessListener(existing -> {
                    String existingHash = existing.getCustomMetadata("mediaHash");
                    if (existingHash != null && !existingHash.equals(ref.getMediaHash())) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.CONFLICT,
                                "Ảnh trên máy chủ khác với bản ghi đang gửi."
                        )));
                        return;
                    }
                    callback.onComplete(Result.success(toPostMedia(ref, existing)));
                })
                .addOnFailureListener(err -> {
                    if (err instanceof StorageException
                            && ((StorageException) err).getErrorCode() != StorageException.ERROR_OBJECT_NOT_FOUND) {
                        callback.onComplete(Result.failure(FirebaseErrorMapper.map(err, "Lỗi kiểm tra ảnh")));
                        return;
                    }
                    File localFile = new File(localFilePath);
                    if (!localFile.exists()) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.MISSING_MEDIA,
                                "Không tìm thấy tệp ảnh cục bộ."
                        )));
                        return;
                    }
                    StorageMetadata metadata = new StorageMetadata.Builder()
                            .setContentType(ref.getContentType())
                            .setCustomMetadata("mediaHash", ref.getMediaHash())
                            .build();
                    objectRef.putFile(Uri.fromFile(localFile), metadata)
                            .addOnSuccessListener(taskSnapshot -> {
                                StorageMetadata uploadedMeta = taskSnapshot.getMetadata();
                                if (uploadedMeta == null || uploadedMeta.getGeneration() == null) {
                                    callback.onComplete(Result.failure(new DomainError(
                                            DomainError.Code.TRANSIENT_SERVICE,
                                            "Không nhận được generation ảnh từ Storage."
                                    )));
                                    return;
                                }
                                callback.onComplete(Result.success(toPostMedia(ref, uploadedMeta)));
                            })
                            .addOnFailureListener(uploadErr -> callback.onComplete(Result.failure(
                                    FirebaseErrorMapper.map(uploadErr, "Lỗi tải ảnh lên Storage")
                            )));
                });
    }

    @Override
    public void findUploaded(MediaRef ref, Callback<Result<PostMedia, DomainError>> callback) {
        storage.getReference().child(ref.expectedObjectPath()).getMetadata()
                .addOnSuccessListener(meta -> callback.onComplete(Result.success(toPostMedia(ref, meta))))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Không tìm thấy ảnh trên máy chủ")
                )));
    }

    @Override
    public void uploadAvatar(
            String ownerUid,
            String localFilePath,
            Callback<Result<String, DomainError>> callback
    ) {
        File file = new File(localFilePath);
        if (!file.exists()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.MISSING_MEDIA,
                    "Tệp ảnh đại diện không tồn tại."
            )));
            return;
        }
        String path = "users/" + ownerUid + "/avatar/image";
        StorageMetadata metadata = new StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .build();
        storage.getReference().child(path).putFile(Uri.fromFile(file), metadata)
                .addOnSuccessListener(res -> {
                    urlCache.remove(path);
                    callback.onComplete(Result.success(path));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Lỗi tải avatar")
                )));
    }

    @Override
    public void resolveDownloadUrl(
            String objectPath,
            Callback<Result<String, DomainError>> callback
    ) {
        if (objectPath == null || objectPath.trim().isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Đường dẫn ảnh trống.")));
            return;
        }
        String cached = urlCache.get(objectPath);
        if (cached != null) {
            callback.onComplete(Result.success(cached));
            return;
        }
        storage.getReference().child(objectPath).getDownloadUrl()
                .addOnSuccessListener(uri -> {
                    String url = uri.toString();
                    urlCache.put(objectPath, url);
                    callback.onComplete(Result.success(url));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Không thể tải đường dẫn ảnh")
                )));
    }

    private static PostMedia toPostMedia(MediaRef ref, StorageMetadata metadata) {
        return new PostMedia(
                ref.expectedObjectPath(),
                metadata.getGeneration() != null ? metadata.getGeneration() : "",
                ref.getMediaHash(),
                metadata.getContentType() != null ? metadata.getContentType() : ref.getContentType(),
                metadata.getSizeBytes() > 0 ? metadata.getSizeBytes() : ref.getByteSize()
        );
    }
}
