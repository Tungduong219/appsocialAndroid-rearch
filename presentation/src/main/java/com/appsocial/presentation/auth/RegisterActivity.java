package com.appsocial.presentation.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.presentation.R;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.databinding.ActivityDangkiBinding;
import com.appsocial.presentation.main.MainActivity;

public final class RegisterActivity extends AppCompatActivity {

    private ActivityDangkiBinding binding;
    private AuthViewModel viewModel;
    private boolean showPass1 = false;
    private boolean showPass2 = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDangkiBinding.inflate(getLayoutInflater());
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

        binding.btnOTP.setOnClickListener(v -> {
            binding.errorEmail.setVisibility(View.GONE);
            viewModel.requestRegistrationOtp(binding.edtEmail.getText().toString());
        });

        binding.btnDangKy.setOnClickListener(v -> {
            binding.errorEmail.setVisibility(View.GONE);
            binding.errorPass.setVisibility(View.GONE);
            binding.errorPass2.setVisibility(View.GONE);
            viewModel.registerWithOtp(
                    binding.edtEmail.getText().toString(),
                    binding.edOTP.getText().toString(),
                    binding.edtPass.getText().toString(),
                    binding.edPass2.getText().toString(),
                    binding.edtTen.getText().toString()
            );
        });

        viewModel.getState().observe(this, state -> {
            binding.btnOTP.setEnabled(!state.loading);
            binding.btnDangKy.setEnabled(!state.loading);
            if (state.errorMessage != null) {
                binding.errorEmail.setText(state.errorMessage);
                binding.errorEmail.setVisibility(View.VISIBLE);
            }
            if (state.infoMessage != null && state.otpSent) {
                Toast.makeText(this, state.infoMessage, Toast.LENGTH_LONG).show();
            }
            if (state.loggedInSession != null) {
                Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }
}
