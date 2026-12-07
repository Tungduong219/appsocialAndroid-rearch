package com.appsocial.presentation.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.presentation.common.PresentationHost;
import com.appsocial.presentation.databinding.ActivityDangnhapBinding;
import com.appsocial.presentation.main.MainActivity;

public final class LoginActivity extends AppCompatActivity {

    private ActivityDangnhapBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDangnhapBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        PresentationHost host = (PresentationHost) getApplication();
        viewModel = new ViewModelProvider(this, host.getViewModelFactory()).get(AuthViewModel.class);

        binding.errorEmail.setVisibility(View.GONE);
        binding.errorPass.setVisibility(View.GONE);

        binding.btnDangNhap.setOnClickListener(v -> {
            binding.errorEmail.setVisibility(View.GONE);
            binding.errorPass.setVisibility(View.GONE);
            viewModel.login(
                    binding.edtEmail.getText().toString(),
                    binding.edtPass.getText().toString()
            );
        });

        binding.btnDangKy.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        binding.txtForget.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));

        viewModel.getState().observe(this, state -> {
            binding.btnDangNhap.setEnabled(!state.loading);
            if (state.errorMessage != null) {
                binding.errorPass.setText(state.errorMessage);
                binding.errorPass.setVisibility(View.VISIBLE);
            }
            if (state.loggedInSession != null) {
                Toast.makeText(this, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }
}
