package com.appsocial.presentation.compose;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.appsocial.presentation.databinding.ActivityMapPickerBinding;
import org.osmdroid.api.IGeoPoint;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;

public final class MapPickerActivity extends AppCompatActivity {

    private ActivityMapPickerBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue("AppSocialReArch/2.0");

        binding = ActivityMapPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.map.setMultiTouchControls(true);
        double lat = getIntent().getDoubleExtra("LAT", 21.028511);
        double lng = getIntent().getDoubleExtra("LNG", 105.804817);
        binding.map.getController().setZoom(16.0);
        binding.map.getController().setCenter(new GeoPoint(lat, lng));

        binding.btnConfirmLocation.setOnClickListener(v -> {
            IGeoPoint center = binding.map.getMapCenter();
            Intent result = new Intent();
            result.putExtra("LAT", center.getLatitude());
            result.putExtra("LNG", center.getLongitude());
            setResult(RESULT_OK, result);
            finish();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) binding.map.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding != null) binding.map.onPause();
    }
}
