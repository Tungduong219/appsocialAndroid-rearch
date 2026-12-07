package com.appsocial.presentation.common;

import android.widget.ImageView;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.R;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;

/**
 * Loads Cloud Storage objectPaths cleanly via MediaPort download URL cache + Glide.
 */
public final class StorageImageBinder {

    private StorageImageBinder() {}

    public static void load(
            MediaPort mediaPort,
            ImageView imageView,
            String objectPath,
            int placeholderRes,
            boolean circleCrop
    ) {
        imageView.setTag(R.id.tag_storage_object_path, objectPath);
        if (objectPath == null || objectPath.trim().isEmpty()) {
            imageView.setImageResource(placeholderRes);
            return;
        }
        imageView.setImageResource(placeholderRes);
        if (objectPath.startsWith("http://") || objectPath.startsWith("https://") || objectPath.startsWith("file://")) {
            bindUrl(imageView, objectPath, placeholderRes, circleCrop);
            return;
        }
        mediaPort.resolveDownloadUrl(objectPath, result -> imageView.post(() -> {
            Object currentTag = imageView.getTag(R.id.tag_storage_object_path);
            if (!objectPath.equals(currentTag)) {
                return;
            }
            if (result.isSuccess()) {
                bindUrl(imageView, result.getValue(), placeholderRes, circleCrop);
            } else {
                imageView.setImageResource(placeholderRes);
            }
        }));
    }

    private static void bindUrl(ImageView imageView, String url, int placeholderRes, boolean circleCrop) {
        RequestOptions opts = new RequestOptions().placeholder(placeholderRes).error(placeholderRes);
        if (circleCrop) {
            opts = opts.circleCrop();
        }
        Glide.with(imageView.getContext()).load(url).apply(opts).into(imageView);
    }
}
