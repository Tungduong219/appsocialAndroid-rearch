package com.appsocial.data.local;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.HashUtils;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.PreparedMedia;
import com.appsocial.domain.port.MediaPrepPort;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;

/**
 * Compresses images on the bounded MediaExecutor (max 1 concurrent task, AV2) into private UID-scoped storage.
 * Uses two-pass inSampleSize decoding to keep memory well under the 150 MB RAM budget (NF3.3).
 */
public final class LocalMediaFileManager implements MediaPrepPort {

    public static final int POST_MAX_DIMENSION = 1280;
    public static final long POST_MAX_BYTES = 1_048_576L;
    public static final int AVATAR_MAX_DIMENSION = 512;
    public static final long AVATAR_MAX_BYTES = 307_200L;

    private final Context appContext;
    private final ExecutorService mediaExecutor;

    public LocalMediaFileManager(Context context, ExecutorService mediaExecutor) {
        this.appContext = context.getApplicationContext();
        this.mediaExecutor = mediaExecutor;
    }

    @Override
    public void preparePostImage(
            String sourceUriOrPath,
            String ownerUid,
            String postId,
            Callback<Result<PreparedMedia, DomainError>> callback
    ) {
        mediaExecutor.execute(() -> {
            File targetDir = new File(new File(appContext.getFilesDir(), "pending"), ownerUid);
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Không thể tạo thư mục lưu ảnh tạm."
                )));
                return;
            }
            File targetFile = new File(targetDir, postId + ".jpg");
            callback.onComplete(compressAndHash(sourceUriOrPath, targetFile, POST_MAX_DIMENSION, POST_MAX_BYTES));
        });
    }

    @Override
    public void prepareAvatarImage(
            String sourceUriOrPath,
            String ownerUid,
            Callback<Result<PreparedMedia, DomainError>> callback
    ) {
        mediaExecutor.execute(() -> {
            File targetDir = new File(appContext.getCacheDir(), "avatars");
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                callback.onComplete(Result.failure(new DomainError(
                        DomainError.Code.LOCAL_STORAGE,
                        "Không thể tạo thư mục ảnh đại diện."
                )));
                return;
            }
            File targetFile = new File(targetDir, ownerUid + "_avatar.jpg");
            callback.onComplete(compressAndHash(sourceUriOrPath, targetFile, AVATAR_MAX_DIMENSION, AVATAR_MAX_BYTES));
        });
    }

    public void deleteLocalFileQuietly(String localPath) {
        if (localPath == null || localPath.isEmpty()) {
            return;
        }
        File file = new File(localPath);
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private Result<PreparedMedia, DomainError> compressAndHash(
            String sourceUriOrPath,
            File targetFile,
            int maxDimension,
            long maxBytes
    ) {
        Bitmap decoded = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = openStream(sourceUriOrPath)) {
                BitmapFactory.decodeStream(is, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return Result.failure(new DomainError(
                        DomainError.Code.VALIDATION,
                        "Tệp ảnh không hợp lệ hoặc bị hỏng."
                ));
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension);
            try (InputStream is = openStream(sourceUriOrPath)) {
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) {
                return Result.failure(new DomainError(
                        DomainError.Code.VALIDATION,
                        "Không thể giải mã ảnh."
                ));
            }

            Bitmap scaled = scaleDownIfNeeded(decoded, maxDimension);
            if (scaled != decoded) {
                decoded.recycle();
                decoded = scaled;
            }

            byte[] jpegBytes = compressWithinLimit(decoded, maxBytes);
            if (jpegBytes == null || jpegBytes.length > maxBytes) {
                return Result.failure(new DomainError(
                        DomainError.Code.VALIDATION,
                        "Ảnh sau nén vẫn vượt quá dung lượng cho phép."
                ));
            }

            try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                fos.write(jpegBytes);
                fos.getFD().sync();
            }

            String hash = HashUtils.sha256Hex(jpegBytes);
            return Result.success(new PreparedMedia(
                    targetFile.getAbsolutePath(),
                    hash,
                    "image/jpeg",
                    jpegBytes.length
            ));
        } catch (Exception e) {
            return Result.failure(new DomainError(
                    DomainError.Code.LOCAL_STORAGE,
                    "Lỗi xử lý ảnh cục bộ: " + e.getMessage()
            ));
        } finally {
            if (decoded != null && !decoded.isRecycled()) {
                decoded.recycle();
            }
        }
    }

    private InputStream openStream(String sourceUriOrPath) throws IOException {
        if (sourceUriOrPath.startsWith("content://") || sourceUriOrPath.startsWith("file://")) {
            InputStream stream = appContext.getContentResolver().openInputStream(Uri.parse(sourceUriOrPath));
            if (stream == null) {
                throw new IOException("Cannot open URI stream");
            }
            return stream;
        }
        return new FileInputStream(new File(sourceUriOrPath));
    }

    private static int calculateInSampleSize(int width, int height, int reqMax) {
        int inSampleSize = 1;
        int max = Math.max(width, height);
        while (max / inSampleSize > reqMax * 2) {
            inSampleSize *= 2;
        }
        return inSampleSize;
    }

    private static Bitmap scaleDownIfNeeded(Bitmap bitmap, int maxDim) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        if (w <= maxDim && h <= maxDim) {
            return bitmap;
        }
        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
        return Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(w * ratio)), Math.max(1, Math.round(h * ratio)), true);
    }

    private static byte[] compressWithinLimit(Bitmap bitmap, long maxBytes) {
        int[] qualities = {80, 68, 55, 42};
        for (int q : qualities) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, baos);
            byte[] bytes = baos.toByteArray();
            if (bytes.length <= maxBytes) {
                return bytes;
            }
        }
        return null;
    }
}
