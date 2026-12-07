package com.appsocial.presentation.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.main.MainActivity;

public final class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.logo);

        PresentationHost host = (PresentationHost) getApplication();
        AuthViewModel vm = new ViewModelProvider(this, host.getViewModelFactory()).get(AuthViewModel.class);

        handler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Class<?> next = vm.isLoggedIn() ? MainActivity.class : LoginActivity.class;
            startActivity(new Intent(this, next));
            finish();
        }, 1200);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
