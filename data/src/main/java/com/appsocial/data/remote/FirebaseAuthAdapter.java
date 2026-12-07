package com.appsocial.data.remote;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Firebase Auth + Cloud Functions OTP implementation of AuthGateway (IF01, AD09).
 * Bumps accountEpoch on logout to invalidate stale in-flight callbacks and drop read caches (4.3.4).
 */
public final class FirebaseAuthAdapter implements AuthGateway {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFunctions functions;
    private final AtomicLong accountEpoch = new AtomicLong(1L);
    private final List<Runnable> logoutHooks = new CopyOnWriteArrayList<>();
    private final List<Callback<Session>> sessionObservers = new CopyOnWriteArrayList<>();

    public FirebaseAuthAdapter(FirebaseAuth firebaseAuth, FirebaseFunctions functions) {
        this.firebaseAuth = firebaseAuth;
        this.functions = functions;
        this.firebaseAuth.addAuthStateListener(auth -> {
            Session current = currentSession();
            for (Callback<Session> obs : sessionObservers) {
                obs.onComplete(current);
            }
        });
    }

    public void registerLogoutCleanupHook(Runnable hook) {
        if (hook != null) {
            logoutHooks.add(hook);
        }
    }

    @Override
    public Session currentSession() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            return null;
        }
        return new Session(user.getUid(), user.getEmail(), accountEpoch.get());
    }

    @Override
    public Subscription observeSession(Callback<Session> observer) {
        sessionObservers.add(observer);
        observer.onComplete(currentSession());
        return () -> sessionObservers.remove(observer);
    }

    @Override
    public void login(String email, String password, Callback<Result<Session, DomainError>> callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(res -> {
                    FirebaseUser user = res.getUser();
                    if (user == null) {
                        callback.onComplete(Result.failure(new DomainError(DomainError.Code.UNAUTHORIZED, "Đăng nhập thất bại.")));
                        return;
                    }
                    long epoch = accountEpoch.incrementAndGet();
                    callback.onComplete(Result.success(new Session(user.getUid(), user.getEmail(), epoch)));
                })
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Đăng nhập thất bại")
                )));
    }

    @Override
    public void requestRegistrationOtp(String email, Callback<Result<Void, DomainError>> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("email", email);
        data.put("purpose", "register");
        functions.getHttpsCallable("requestOtp").call(data)
                .addOnSuccessListener(r -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Không gửi được mã OTP")
                )));
    }

    @Override
    public void registerWithOtp(
            String email,
            String otpCode,
            String password,
            String displayName,
            Callback<Result<Session, DomainError>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("email", email);
        data.put("otpCode", otpCode);
        data.put("password", password);
        data.put("displayName", displayName);

        functions.getHttpsCallable("registerWithOtp").call(data)
                .addOnSuccessListener(r -> login(email, password, callback))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Đăng ký thất bại")
                )));
    }

    @Override
    public void requestPasswordResetOtp(String email, Callback<Result<Void, DomainError>> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("email", email);
        data.put("purpose", "reset");
        functions.getHttpsCallable("requestOtp").call(data)
                .addOnSuccessListener(r -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Không gửi được mã đặt lại mật khẩu")
                )));
    }

    @Override
    public void confirmPasswordResetWithOtp(
            String email,
            String otpCode,
            String newPassword,
            Callback<Result<Void, DomainError>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("email", email);
        data.put("otpCode", otpCode);
        data.put("newPassword", newPassword);
        functions.getHttpsCallable("confirmPasswordResetWithOtp").call(data)
                .addOnSuccessListener(r -> callback.onComplete(Result.success(null)))
                .addOnFailureListener(e -> callback.onComplete(Result.failure(
                        FirebaseErrorMapper.map(e, "Đặt lại mật khẩu thất bại")
                )));
    }

    @Override
    public void logout(Callback<Result<Void, DomainError>> callback) {
        accountEpoch.incrementAndGet();
        for (Runnable hook : logoutHooks) {
            hook.run();
        }
        firebaseAuth.signOut();
        callback.onComplete(Result.success(null));
    }
}
