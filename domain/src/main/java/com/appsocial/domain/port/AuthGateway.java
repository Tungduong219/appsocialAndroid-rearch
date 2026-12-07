package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Session;

/**
 * IF01: Isolated authentication & session boundary hiding Firebase Auth and OTP providers (AD09).
 */
public interface AuthGateway {

    Session currentSession();

    Subscription observeSession(Callback<Session> observer);

    void login(String email, String password, Callback<Result<Session, DomainError>> callback);

    void requestRegistrationOtp(String email, Callback<Result<Void, DomainError>> callback);

    void registerWithOtp(
            String email,
            String otpCode,
            String password,
            String displayName,
            Callback<Result<Session, DomainError>> callback
    );

    void requestPasswordResetOtp(String email, Callback<Result<Void, DomainError>> callback);

    void confirmPasswordResetWithOtp(
            String email,
            String otpCode,
            String newPassword,
            Callback<Result<Void, DomainError>> callback
    );

    void logout(Callback<Result<Void, DomainError>> callback);
}
