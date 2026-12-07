package com.appsocial.data.remote;

import com.appsocial.domain.common.DomainError;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.storage.StorageException;

/**
 * Translates Firebase SDK exceptions into pure-Java DomainError values (AD10).
 */
public final class FirebaseErrorMapper {

    private FirebaseErrorMapper() {}

    public static DomainError map(Exception e, String fallbackMessage) {
        if (e == null) {
            return new DomainError(DomainError.Code.TRANSIENT_SERVICE, fallbackMessage);
        }
        if (e instanceof FirebaseNetworkException) {
            return new DomainError(DomainError.Code.NETWORK_UNAVAILABLE, "Không có kết nối mạng.");
        }
        if (e instanceof FirebaseFunctionsException) {
            FirebaseFunctionsException ffe = (FirebaseFunctionsException) e;
            switch (ffe.getCode()) {
                case UNAUTHENTICATED:
                    return new DomainError(DomainError.Code.UNAUTHORIZED, "Phiên đăng nhập hết hạn.");
                case PERMISSION_DENIED:
                    return new DomainError(DomainError.Code.FORBIDDEN, "Không có quyền thực hiện.");
                case ALREADY_EXISTS:
                    return new DomainError(DomainError.Code.CONFLICT, ffe.getMessage());
                case INVALID_ARGUMENT:
                    return new DomainError(DomainError.Code.VALIDATION, ffe.getMessage());
                case FAILED_PRECONDITION:
                    return new DomainError(DomainError.Code.MISSING_MEDIA, ffe.getMessage());
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                case RESOURCE_EXHAUSTED:
                    return new DomainError(DomainError.Code.TRANSIENT_SERVICE, "Dịch vụ tạm thời bận, sẽ thử lại.");
                default:
                    return new DomainError(DomainError.Code.TRANSIENT_SERVICE, ffe.getMessage());
            }
        }
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException fse = (FirebaseFirestoreException) e;
            switch (fse.getCode()) {
                case PERMISSION_DENIED:
                    return new DomainError(DomainError.Code.FORBIDDEN, "Từ chối truy cập dữ liệu.");
                case UNAUTHENTICATED:
                    return new DomainError(DomainError.Code.UNAUTHORIZED, "Yêu cầu đăng nhập.");
                case ALREADY_EXISTS:
                case ABORTED:
                    return new DomainError(DomainError.Code.CONFLICT, fse.getMessage());
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return new DomainError(DomainError.Code.NETWORK_UNAVAILABLE, "Mất kết nối tới máy chủ.");
                default:
                    return new DomainError(DomainError.Code.TRANSIENT_SERVICE, fse.getMessage());
            }
        }
        if (e instanceof StorageException) {
            StorageException se = (StorageException) e;
            if (se.getErrorCode() == StorageException.ERROR_NOT_AUTHENTICATED) {
                return new DomainError(DomainError.Code.UNAUTHORIZED, "Chưa đăng nhập.");
            }
            if (se.getErrorCode() == StorageException.ERROR_NOT_AUTHORIZED) {
                return new DomainError(DomainError.Code.FORBIDDEN, "Không có quyền ghi ảnh.");
            }
            if (se.getErrorCode() == StorageException.ERROR_OBJECT_NOT_FOUND) {
                return new DomainError(DomainError.Code.MISSING_MEDIA, "Không tìm thấy tệp ảnh.");
            }
            return new DomainError(DomainError.Code.NETWORK_UNAVAILABLE, "Lỗi tải ảnh lên: " + se.getMessage());
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException || e instanceof FirebaseAuthInvalidUserException) {
            return new DomainError(DomainError.Code.VALIDATION, "Email hoặc mật khẩu không đúng.");
        }
        if (e instanceof FirebaseAuthException) {
            return new DomainError(DomainError.Code.UNAUTHORIZED, e.getMessage());
        }
        return new DomainError(DomainError.Code.TRANSIENT_SERVICE, fallbackMessage + ": " + e.getMessage());
    }
}
