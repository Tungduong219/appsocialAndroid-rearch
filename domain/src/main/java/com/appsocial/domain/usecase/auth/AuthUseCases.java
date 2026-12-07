package com.appsocial.domain.usecase.auth;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import java.util.regex.Pattern;

/**
 * QT1: Pure-Java validation and delegation for login, OTP registration, password reset, and logout.
 */
public final class AuthUseCases {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern OTP_PATTERN = Pattern.compile("^\\d{6}$");

    private final AuthGateway authGateway;

    public AuthUseCases(AuthGateway authGateway) {
        this.authGateway = authGateway;
    }

    public Session currentSession() {
        return authGateway.currentSession();
    }

    public Subscription observeSession(Callback<Session> observer) {
        return authGateway.observeSession(observer);
    }

    public void login(String email, String password, Callback<Result<Session, DomainError>> callback) {
        String trimmedEmail = trim(email);
        String trimmedPass = trim(password);
        if (!isValidEmail(trimmedEmail)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Email không hợp lệ.")));
            return;
        }
        if (trimmedPass.isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Vui lòng nhập mật khẩu.")));
            return;
        }
        authGateway.login(trimmedEmail, trimmedPass, callback);
    }

    public void requestRegistrationOtp(String email, Callback<Result<Void, DomainError>> callback) {
        String trimmedEmail = trim(email);
        if (!isValidEmail(trimmedEmail)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Email không hợp lệ.")));
            return;
        }
        authGateway.requestRegistrationOtp(trimmedEmail, callback);
    }

    public void registerWithOtp(
            String email,
            String otpCode,
            String password,
            String confirmPassword,
            String displayName,
            Callback<Result<Session, DomainError>> callback
    ) {
        String trimmedEmail = trim(email);
        String trimmedOtp = trim(otpCode);
        String trimmedPass = trim(password);
        String trimmedConfirm = trim(confirmPassword);
        String trimmedName = trim(displayName);

        if (!isValidEmail(trimmedEmail)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Email không hợp lệ.")));
            return;
        }
        if (!OTP_PATTERN.matcher(trimmedOtp).matches()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Mã OTP gồm 6 chữ số.")));
            return;
        }
        if (trimmedName.isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Vui lòng nhập tên hiển thị.")));
            return;
        }
        if (trimmedPass.length() < 6) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Mật khẩu tối thiểu 6 ký tự.")));
            return;
        }
        if (!trimmedPass.equals(trimmedConfirm)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Mật khẩu nhập lại không khớp.")));
            return;
        }
        authGateway.registerWithOtp(trimmedEmail, trimmedOtp, trimmedPass, trimmedName, callback);
    }

    public void requestPasswordResetOtp(String email, Callback<Result<Void, DomainError>> callback) {
        String trimmedEmail = trim(email);
        if (!isValidEmail(trimmedEmail)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Email không hợp lệ.")));
            return;
        }
        authGateway.requestPasswordResetOtp(trimmedEmail, callback);
    }

    public void confirmPasswordReset(
            String email,
            String otpCode,
            String newPassword,
            String confirmPassword,
            Callback<Result<Void, DomainError>> callback
    ) {
        String trimmedEmail = trim(email);
        String trimmedOtp = trim(otpCode);
        String trimmedPass = trim(newPassword);
        String trimmedConfirm = trim(confirmPassword);

        if (!isValidEmail(trimmedEmail)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Email không hợp lệ.")));
            return;
        }
        if (!OTP_PATTERN.matcher(trimmedOtp).matches()) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Mã OTP gồm 6 chữ số.")));
            return;
        }
        if (trimmedPass.length() < 6 || !trimmedPass.equals(trimmedConfirm)) {
            callback.onComplete(Result.failure(new DomainError(DomainError.Code.VALIDATION, "Mật khẩu mới tối thiểu 6 ký tự và phải khớp.")));
            return;
        }
        authGateway.confirmPasswordResetWithOtp(trimmedEmail, trimmedOtp, trimmedPass, callback);
    }

    public void logout(Callback<Result<Void, DomainError>> callback) {
        authGateway.logout(callback);
    }

    private static boolean isValidEmail(String email) {
        return !email.isEmpty() && EMAIL_PATTERN.matcher(email).matches();
    }

    private static String trim(String value) {
        return value != null ? value.trim() : "";
    }
}
