package com.appsocial.domain.usecase.post;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.HashUtils;
import com.appsocial.domain.common.IdGenerator;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.GeoLocation;
import com.appsocial.domain.model.OperationHandle;
import com.appsocial.domain.model.PreparedMedia;
import com.appsocial.domain.model.PrivacyState;
import com.appsocial.domain.model.PublishCommand;
import com.appsocial.domain.model.SendState;
import com.appsocial.domain.model.Session;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.PublishQueuePort;

/**
 * QT2 / CV2 / CV3: Validates session, privacy lock, and media before durably enqueuing a post.
 */
public final class PublishPostUseCase {

    public static final int MAX_CAPTION_LENGTH = 500;
    public static final long MAX_MEDIA_BYTES = 1_048_576L;

    private final AuthGateway authGateway;
    private final PublishQueuePort queuePort;
    private final PrivacyController privacyController;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public PublishPostUseCase(
            AuthGateway authGateway,
            PublishQueuePort queuePort,
            PrivacyController privacyController,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.authGateway = authGateway;
        this.queuePort = queuePort;
        this.privacyController = privacyController;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    public void execute(
            PreparedMedia media,
            String caption,
            GeoLocation location,
            Callback<Result<OperationHandle, DomainError>> callback
    ) {
        Session session = authGateway.currentSession();
        if (session == null) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.UNAUTHORIZED,
                    "Bạn cần đăng nhập để đăng bài."
            )));
            return;
        }

        // CV3 Step 4-6: Reject new publish intents while screen is in PROTECTED privacy state.
        if (privacyController != null && privacyController.getCurrentState() == PrivacyState.PROTECTED) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.FORBIDDEN,
                    "Thiết bị đang bị che/úp, không tiếp nhận lệnh đăng mới."
            )));
            return;
        }

        if (media == null || media.getLocalPath() == null || media.getLocalPath().trim().isEmpty()) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Vui lòng chụp hoặc chọn ảnh hợp lệ."
            )));
            return;
        }

        if (media.getByteSize() <= 0 || media.getByteSize() > MAX_MEDIA_BYTES) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Kích thước ảnh vượt quá giới hạn 1 MiB."
            )));
            return;
        }

        String normalizedCaption = caption != null ? caption.trim() : "";
        if (normalizedCaption.length() > MAX_CAPTION_LENGTH) {
            callback.onComplete(Result.failure(new DomainError(
                    DomainError.Code.VALIDATION,
                    "Mô tả tối đa 500 ký tự."
            )));
            return;
        }

        String operationId = idGenerator.nextId();
        String postId = idGenerator.nextId();
        String payloadHash = HashUtils.canonicalPostPayloadHash(
                session.getUid(),
                postId,
                normalizedCaption,
                media.getMediaHash(),
                location
        );

        PublishCommand command = new PublishCommand(
                operationId,
                postId,
                session.getUid(),
                normalizedCaption,
                media.getLocalPath(),
                media.getMediaHash(),
                media.getContentType(),
                media.getByteSize(),
                location,
                payloadHash,
                clock.nowMillis(),
                null
        );

        queuePort.enqueuePost(command, callback);
    }

    public Subscription observe(String operationId, Callback<SendState> observer) {
        return queuePort.observe(operationId, observer);
    }
}
