package com.appsocial.presentation.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.usecase.auth.AuthUseCases;

/**
 * ViewModel backing Login, Register (OTP), and Forgot Password screens (QT1).
 */
public final class AuthViewModel extends ViewModel {

    public static final class UiState {
        public final boolean loading;
        public final String errorMessage;
        public final String infoMessage;
        public final Session loggedInSession;
        public final boolean otpSent;
        public final boolean passwordResetDone;

        public UiState(
                boolean loading,
                String errorMessage,
                String infoMessage,
                Session loggedInSession,
                boolean otpSent,
                boolean passwordResetDone
        ) {
            this.loading = loading;
            this.errorMessage = errorMessage;
            this.infoMessage = infoMessage;
            this.loggedInSession = loggedInSession;
            this.otpSent = otpSent;
            this.passwordResetDone = passwordResetDone;
        }
    }

    private final AuthUseCases authUseCases;
    private final MutableLiveData<UiState> state = new MutableLiveData<>(
            new UiState(false, null, null, null, false, false)
    );

    public AuthViewModel(AuthUseCases authUseCases) {
        this.authUseCases = authUseCases;
    }

    public LiveData<UiState> getState() {
        return state;
    }

    public boolean isLoggedIn() {
        return authUseCases.currentSession() != null;
    }

    public void login(String email, String password) {
        state.setValue(new UiState(true, null, null, null, false, false));
        authUseCases.login(email, password, result -> {
            if (result.isSuccess()) {
                state.postValue(new UiState(false, null, "Đăng nhập thành công", result.getValue(), false, false));
            } else {
                state.postValue(new UiState(false, result.getError().getMessage(), null, null, false, false));
            }
        });
    }

    public void requestRegistrationOtp(String email) {
        state.setValue(new UiState(true, null, null, null, false, false));
        authUseCases.requestRegistrationOtp(email, result -> {
            if (result.isSuccess()) {
                state.postValue(new UiState(false, null, "Đã gửi mã OTP tới email của bạn.", null, true, false));
            } else {
                state.postValue(new UiState(false, result.getError().getMessage(), null, null, false, false));
            }
        });
    }

    public void registerWithOtp(String email, String otp, String password, String confirmPassword, String displayName) {
        state.setValue(new UiState(true, null, null, null, false, false));
        authUseCases.registerWithOtp(email, otp, password, confirmPassword, displayName, result -> {
            if (result.isSuccess()) {
                state.postValue(new UiState(false, null, "Đăng ký thành công!", result.getValue(), false, false));
            } else {
                state.postValue(new UiState(false, result.getError().getMessage(), null, null, false, false));
            }
        });
    }

    public void requestResetOtp(String email) {
        state.setValue(new UiState(true, null, null, null, false, false));
        authUseCases.requestPasswordResetOtp(email, result -> {
            if (result.isSuccess()) {
                state.postValue(new UiState(false, null, "Đã gửi mã khôi phục mật khẩu tới email.", null, true, false));
            } else {
                state.postValue(new UiState(false, result.getError().getMessage(), null, null, false, false));
            }
        });
    }

    public void confirmPasswordReset(String email, String otp, String newPassword, String confirmPassword) {
        state.setValue(new UiState(true, null, null, null, false, false));
        authUseCases.confirmPasswordReset(email, otp, newPassword, confirmPassword, result -> {
            if (result.isSuccess()) {
                state.postValue(new UiState(false, null, "Đặt lại mật khẩu thành công!", null, false, true));
            } else {
                state.postValue(new UiState(false, result.getError().getMessage(), null, null, false, false));
            }
        });
    }
}
