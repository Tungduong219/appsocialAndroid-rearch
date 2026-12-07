package com.appsocial.device.location;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import androidx.core.content.ContextCompat;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.port.LocationPort;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

/**
 * Location adapter using Play Services FusedLocationProviderClient without fabricating fallback coordinates (C9).
 */
public final class FusedLocationAdapter implements LocationPort {

    private final Context appContext;
    private final FusedLocationProviderClient client;
    private CancellationTokenSource activeCts;

    public FusedLocationAdapter(Context context) {
        this.appContext = context.getApplicationContext();
        this.client = LocationServices.getFusedLocationProviderClient(this.appContext);
    }

    @Override
    public boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    @Override
    public void getCurrentLocation(Callback<Result<GeoLocation, DomainError>> callback) {
        if (!hasLocationPermission()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.FORBIDDEN,
                    "Chưa cấp quyền vị trí."
            )));
            return;
        }
        cancelPending();
        CancellationTokenSource cts = new CancellationTokenSource();
        this.activeCts = cts;

        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.getToken())
                .addOnSuccessListener(loc -> {
                    if (cts.getToken().isCancellationRequested()) {
                        return;
                    }
                    if (loc != null) {
                        callback.onComplete(Result.success(toDomain(loc)));
                    } else {
                        fallbackLastLocation(cts, callback);
                    }
                })
                .addOnFailureListener(e -> fallbackLastLocation(cts, callback));
    }

    @SuppressLint("MissingPermission")
    private void fallbackLastLocation(
            CancellationTokenSource cts,
            Callback<Result<GeoLocation, DomainError>> callback
    ) {
        if (cts.getToken().isCancellationRequested()) {
            return;
        }
        client.getLastLocation()
                .addOnSuccessListener(loc -> {
                    if (cts.getToken().isCancellationRequested()) {
                        return;
                    }
                    if (loc != null) {
                        callback.onComplete(Result.success(toDomain(loc)));
                    } else {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.NOT_SUPPORTED,
                                "Không xác định được vị trí hiện tại."
                        )));
                    }
                })
                .addOnFailureListener(e -> {
                    if (!cts.getToken().isCancellationRequested()) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.TRANSIENT_SERVICE,
                                "Lỗi dịch vụ vị trí: " + e.getMessage()
                        )));
                    }
                });
    }

    @Override
    public void cancelPending() {
        if (activeCts != null) {
            activeCts.cancel();
            activeCts = null;
        }
    }

    private static GeoLocation toDomain(Location loc) {
        return new GeoLocation(
                loc.getLatitude(),
                loc.getLongitude(),
                loc.hasAccuracy() ? loc.getAccuracy() : 0f,
                loc.getTime() > 0 ? loc.getTime() : System.currentTimeMillis(),
                null
        );
    }
}
