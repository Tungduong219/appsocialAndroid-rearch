package com.appsocial.presentation.auth;

import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.databinding.ActivityQuenmkBinding;

/**
 * QT1 Forgot-Password implementation backed by server-side OTP (fulfilling R11-R14 missing in original repo).
 */
public final class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityQuenmkBinding binding;
    private AuthViewModel viewModel;
    private boolean showPass1 = false;
    private boolean showPass2 = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityQuenmkBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        PresentationHost host = (PresentationHost) getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(AuthViewModel.class);

        binding.tvBack.setOnClickListener(v -> finish());

        binding.imgAn.setOnClickListener(v -> {
            showPass1 = !showPass1;
            binding.edtPass.setTransformationMethod(showPass1
                    ? HideReturnsTransformationMethod.getInstance()
                    : PasswordTransformationMethod.getInstance());
            binding.imgAn.setImageResource(showPass1 ? R.drawable.matmo : R.drawable.matnham);
        });

        binding.imgAn2.setOnClickListener(v -> {
            showPass2 = !showPass2;
            binding.edPass2.setTransformationMethod(showPass2
                    ? HideReturnsTransformationMethod.getInstance()
                    : PasswordTransformationMethod.getInstance());
            binding.imgAn2.setImageResource(showPass2 ? R.drawable.matmo : R.drawable.matnham);
        });

        binding.btnOTP.setOnClickListener(v ->
                viewModel.requestResetOtp(binding.edtEmail.getText().toString()));

        binding.btnDangKy.setOnClickListener(v ->
                viewModel.confirmPasswordReset(
                        binding.edtEmail.getText().toString(),
                        binding.edOTP.getText().toString(),
                        binding.edtPass.getText().toString(),
                        binding.edPass2.getText().toString()
                ));

        viewModel.getState().observe(this, state -> {
            binding.btnOTP.setEnabled(!state.loading);
            binding.btnDangKy.setEnabled(!state.loading);
            if (state.errorMessage != null) {
                Toast.makeText(this, state.errorMessage, Toast.LENGTH_SHORT).show();
            }
            if (state.infoMessage != null && state.otpSent) {
                Toast.makeText(this, state.infoMessage, Toast.LENGTH_LONG).show();
            }
            if (state.passwordResetDone) {
                Toast.makeText(this, "Đã đặt lại mật khẩu. Vui lòng đăng nhập.", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }
}
