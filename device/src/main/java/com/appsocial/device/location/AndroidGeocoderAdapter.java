package com.appsocial.device.location;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.port.GeocoderPort;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Asynchronous Android Geocoder adapter honoring cancellation on screen leave (Section 4.2.2).
 */
public final class AndroidGeocoderAdapter implements GeocoderPort {

    private final Context appContext;
    private final ExecutorService ioExecutor;
    private AtomicBoolean currentCancelled = new AtomicBoolean(false);

    public AndroidGeocoderAdapter(Context context, ExecutorService ioExecutor) {
        this.appContext = context.getApplicationContext();
        this.ioExecutor = ioExecutor;
    }

    @Override
    public void reverseGeocode(
            double latitude,
            double longitude,
            Callback<Result<String, DomainError>> callback
    ) {
        cancelPending();
        AtomicBoolean cancelled = new AtomicBoolean(false);
        this.currentCancelled = cancelled;

        if (!Geocoder.isPresent()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.NOT_SUPPORTED,
                    "Thiết bị không hỗ trợ dịch ngược địa danh."
            )));
            return;
        }

        Geocoder geocoder = new Geocoder(appContext, Locale.getDefault());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(latitude, longitude, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(List<Address> addresses) {
                    if (cancelled.get()) {
                        return;
                    }
                    callback.onComplete(extractAddress(addresses));
                }

                @Override
                public void onError(String errorMessage) {
                    if (cancelled.get()) {
                        return;
                    }
                    callback.onComplete(Result.failure(new DomainError(
                            DomainError.Code.TRANSIENT_SERVICE,
                            errorMessage != null ? errorMessage : "Lỗi tìm địa chỉ."
                    )));
                }
            });
        } else {
            ioExecutor.execute(() -> {
                if (cancelled.get()) {
                    return;
                }
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> addresses = geocoder.getFromLocation(latitude, longitude, 1);
                    if (!cancelled.get()) {
                        callback.onComplete(extractAddress(addresses));
                    }
                } catch (IOException e) {
                    if (!cancelled.get()) {
                        callback.onComplete(Result.failure(new DomainError(
                                DomainError.Code.NETWORK_UNAVAILABLE,
                                "Không thể tải tên địa danh: " + e.getMessage()
                        )));
                    }
                }
            });
        }
    }

    @Override
    public void cancelPending() {
        currentCancelled.set(true);
    }

    private static Result<String, DomainError> extractAddress(List<Address> addresses) {
        if (addresses == null || addresses.isEmpty()) {
            return Result.failure(new DomainError(
                    DomainError.Code.NOT_SUPPORTED,
                    "Không có tên địa danh tại vị trí này."
            ));
        }
        Address address = addresses.get(0);
        String line = address.getAddressLine(0);
        if (line == null || line.trim().isEmpty()) {
            String locality = address.getLocality() != null ? address.getLocality() : "";
            String admin = address.getAdminArea() != null ? address.getAdminArea() : "";
            line = (locality + " " + admin).trim();
        }
        if (line.isEmpty()) {
            return Result.failure(new DomainError(
                    DomainError.Code.NOT_SUPPORTED,
                    "Không có tên địa danh."
            ));
        }
        return Result.success(line);
    }
}
