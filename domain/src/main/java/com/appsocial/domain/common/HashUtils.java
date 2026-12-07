package com.appsocial.domain.common;

import com.appsocial.domain.model.GeoLocation;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Pure-Java canonical payload hashing for idempotency verification between client and PublishService (AD05, AD11).
 */
public final class HashUtils {

    private HashUtils() {}

    public static String canonicalPostPayloadHash(
            String ownerUid,
            String postId,
            String caption,
            String mediaHash,
            GeoLocation location
    ) {
        String locPart = location == null
                ? "none"
                : String.format(
                        Locale.US,
                        "%.6f,%.6f,%s",
                        location.getLatitude(),
                        location.getLongitude(),
                        location.getPlaceName() != null ? location.getPlaceName().trim() : ""
                );
        String canonical = ownerUid + "|" + postId + "|" + (caption != null ? caption.trim() : "")
                + "|" + mediaHash + "|" + locPart;
        return sha256Hex(canonical.getBytes(StandardCharsets.UTF_8));
    }

    public static String canonicalMessagePayloadHash(
            String conversationId,
            String senderUid,
            String messageId,
            String text
    ) {
        String canonical = conversationId + "|" + senderUid + "|" + messageId + "|"
                + (text != null ? text.trim() : "");
        return sha256Hex(canonical.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
