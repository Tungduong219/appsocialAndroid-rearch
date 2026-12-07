package com.appsocial.domain.model;

/**
 * Optional geographic coordinate and resolved place name attached to a post only with user consent.
 */
public final class GeoLocation {

    private final double latitude;
    private final double longitude;
    private final float accuracyMeters;
    private final long capturedAtMillis;
    private final String placeName;

    public GeoLocation(
            double latitude,
            double longitude,
            float accuracyMeters,
            long capturedAtMillis,
            String placeName
    ) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyMeters = accuracyMeters;
        this.capturedAtMillis = capturedAtMillis;
        this.placeName = placeName;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public float getAccuracyMeters() {
        return accuracyMeters;
    }

    public long getCapturedAtMillis() {
        return capturedAtMillis;
    }

    public String getPlaceName() {
        return placeName;
    }

    public GeoLocation withPlaceName(String resolvedPlaceName) {
        return new GeoLocation(latitude, longitude, accuracyMeters, capturedAtMillis, resolvedPlaceName);
    }
}
