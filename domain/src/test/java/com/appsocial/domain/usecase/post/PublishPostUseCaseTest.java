package com.appsocial.domain.usecase.post;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.CancelOutcome;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.model.MessageCommand;
import com.appsocial.domain.model.OperationHandle;
import com.appsocial.domain.model.OutboxRecord;
import com.appsocial.domain.model.PreparedMedia;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PublishQueuePort;
import com.appsocial.domain.port.SensorPort;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class PublishPostUseCaseTest {

    private static final class FakeAuthGateway implements AuthGateway {
        Session session = new Session("uid-1", "test@example.com", 1L);

        @Override public Session currentSession() { return session; }
        @Override public Subscription observeSession(Callback<Session> observer) { return Subscription.NO_OP; }
        @Override public void login(String email, String password, Callback<Result<Session, DomainError>> callback) {}
        @Override public void requestRegistrationOtp(String email, Callback<Result<Void, DomainError>> callback) {}
        @Override public void registerWithOtp(String email, String otpCode, String password, String displayName, Callback<Result<Session, DomainError>> callback) {}
        @Override public void requestPasswordResetOtp(String email, Callback<Result<Void, DomainError>> callback) {}
        @Override public void confirmPasswordResetWithOtp(String email, String otpCode, String newPassword, Callback<Result<Void, DomainError>> callback) {}
        @Override public void logout(Callback<Result<Void, DomainError>> callback) {}
    }

    private static final class FakeQueuePort implements PublishQueuePort {
        final List<PublishCommand> enqueuedPosts = new ArrayList<>();

        @Override
        public void enqueuePost(PublishCommand command, Callback<Result<OperationHandle, DomainError>> callback) {
            enqueuedPosts.add(command);
            callback.onComplete(Result.success(new OperationHandle(command.getOperationId(), command.getPostId())));
        }

        @Override public void enqueueMessage(MessageCommand command, Callback<Result<OperationHandle, DomainError>> callback) {}
        @Override public Subscription observe(String operationId, Callback<SendState> observer) { return Subscription.NO_OP; }
        @Override public Subscription observePendingForOwner(String ownerUid, Callback<List<OutboxRecord>> observer) { return Subscription.NO_OP; }
        @Override public void cancel(String operationId, Callback<Result<CancelOutcome, DomainError>> callback) {}
        @Override public void retry(String operationId, Callback<Result<Void, DomainError>> callback) {}
        @Override public void requestSync(String ownerUid) {}
    }

    private static final class FakeSensorPort implements SensorPort {
        Callback<SensorSample> observer;
        @Override public Subscription observePrivacySensors(Callback<SensorSample> obs) { this.observer = obs; return Subscription.NO_OP; }
        @Override public Subscription observeLightSensor(Callback<SensorSample> obs) { return Subscription.NO_OP; }
        void emit(SensorSample s) { if (observer != null) observer.onComplete(s); }
    }

    @Test
    public void enqueuesValidPostWithoutAndroidOrFirebaseRuntime_K8() {
        FakeAuthGateway auth = new FakeAuthGateway();
        FakeQueuePort queue = new FakeQueuePort();
        FakeSensorPort sensorPort = new FakeSensorPort();
        PrivacyController privacy = new PrivacyController(
                sensorPort,
                new DeviceCapabilities(true, true, true, true, true, true),
                () -> 5_000L,
                null
        );
        privacy.start();
        sensorPort.emit(SensorSample.proximity(false, 5_000L));

        int[] counter = {0};
        PublishPostUseCase useCase = new PublishPostUseCase(
                auth,
                queue,
                privacy,
                () -> "id-" + (++counter[0]),
                () -> 10_000L
        );

        PreparedMedia media = new PreparedMedia("/local/pending/p1.jpg", "abc123hash", "image/jpeg", 240_000L);
        GeoLocation location = new GeoLocation(21.0285, 105.8048, 12.0f, 9_500L, "Hà Nội");

        @SuppressWarnings("unchecked")
        final Result<OperationHandle, DomainError>[] holder = new Result[1];
        useCase.execute(media, "  Khoảnh khắc chiều  ", location, res -> holder[0] = res);

        assertTrue(holder[0].isSuccess());
        assertEquals(1, queue.enqueuedPosts.size());
        PublishCommand cmd = queue.enqueuedPosts.get(0);
        assertEquals("id-1", cmd.getOperationId());
        assertEquals("id-2", cmd.getPostId());
        assertEquals("Khoảnh khắc chiều", cmd.getCaption());
        assertNotNull(cmd.getPayloadHash());
    }

    @Test
    public void rejectsNewPostWhenDeviceIsProtected_CV3() {
        FakeAuthGateway auth = new FakeAuthGateway();
        FakeQueuePort queue = new FakeQueuePort();
        FakeSensorPort sensorPort = new FakeSensorPort();
        PrivacyController privacy = new PrivacyController(
                sensorPort,
                new DeviceCapabilities(true, true, true, true, true, true),
                () -> 5_000L,
                null
        );
        privacy.start();
        sensorPort.emit(SensorSample.proximity(true, 5_000L));

        PublishPostUseCase useCase = new PublishPostUseCase(auth, queue, privacy, () -> "id", () -> 5_000L);
        PreparedMedia media = new PreparedMedia("/local/pending/p1.jpg", "abc123hash", "image/jpeg", 100_000L);

        @SuppressWarnings("unchecked")
        final Result<OperationHandle, DomainError>[] holder = new Result[1];
        useCase.execute(media, "test", null, res -> holder[0] = res);

        assertTrue(holder[0].isFailure());
        assertEquals(DomainError.Code.FORBIDDEN, holder[0].getError().getCode());
        assertEquals(0, queue.enqueuedPosts.size());
    }

    @Test
    public void rejectsOversizedImageAbove1MiB() {
        FakeAuthGateway auth = new FakeAuthGateway();
        FakeQueuePort queue = new FakeQueuePort();
        PublishPostUseCase useCase = new PublishPostUseCase(auth, queue, null, () -> "id", () -> 5_000L);
        PreparedMedia oversized = new PreparedMedia("/local/big.jpg", "hash", "image/jpeg", 1_200_000L);

        @SuppressWarnings("unchecked")
        final Result<OperationHandle, DomainError>[] holder = new Result[1];
        useCase.execute(oversized, "hi", null, res -> holder[0] = res);

        assertTrue(holder[0].isFailure());
        assertEquals(DomainError.Code.VALIDATION, holder[0].getError().getCode());
    }
}
