# Thuyết minh Sửa đổi Mã nguồn & Đối chiếu Tài liệu Kiến trúc (`SA.G08`)

Tài liệu này tổng hợp **toàn bộ những gì đã được thiết kế và lập trình lại** trong repository tái cấu trúc (`AppSocialReArch`), đặt cạnh **hiện trạng dự án gốc** ([`NgADung05/appsocialAndroidver2`](https://github.com/NgADung05/appsocialAndroidver2), commit gốc `9087f30`) và **ánh xạ trực tiếp 1–1 tới từng mục, bảng, mã định danh trong Báo cáo Kiến trúc Phần mềm của nhóm `SA.G08`** (Chương 1–5 và Phụ lục A, B, Z) để các thành viên trong nhóm rà soát, kiểm thử chéo và đánh giá.

---

## Mục lục nhanh
1. [Chuyển đổi cấu trúc tổng thể (As-Is → To-Be) & Phân vùng Review `G1–G5`](#1-chuyển-đổi-cấu-trúc-tổng-thể-as-is--to-be--phân-vùng-review-g1g5)
2. [Bảng đối chiếu chi tiết: Đã sửa gì ↔ Nằm ở đâu trong tài liệu ↔ File thực thi](#2-bảng-đối-chiếu-chi-tiết-đã-sửa-gì--nằm-ở-đâu-trong-tài-liệu--file-thực-thi)
3. [Giải trình chi tiết các nhóm thay đổi kỹ thuật trọng tâm](#3-giải-trình-chi-tiết-các-nhóm-thay-đổi-kỹ-thuật-trọng-tâm)
4. [Xử lý 7 điểm mở (`U1–U7`, Bảng 4.17) và các giả định làm rõ (`C1–C9`, Bảng 2.3)](#4-xử-lý-7-điểm-mở-u1u7-bảng-417-và-các-giả-định-làm-rõ-c1c9-bảng-23)
5. [Trạng thái kiểm chứng `K1–K8` (Trung thực theo Chương 5 & Quy tắc `AUR.02`/`AUR.04`)](#5-trạng-thái-kiểm-chứng-k1k8-trung-thực-theo-chương-5--quy-tắc-aur02aur04)
6. [Checklist rà soát & đánh giá dành riêng cho 5 thành viên (`Bảng 1.9` & `Bảng 4.14`)](#6-checklist-rà-soát--đánh-giá-dành-riêng-cho-5-thành-viên-bảng-19--bảng-414)

---

## 1. Chuyển đổi cấu trúc tổng thể (As-Is → To-Be) & Phân vùng Review `G1–G5`

### 1.1 So sánh cấu trúc mã nguồn

| Khía cạnh | Dự án gốc (`appsocialAndroidver2`) | Dự án sau tái cấu trúc (`AppSocialReArch`) | Đối chiếu tài liệu `SA.G08` |
|---|---|---|---|
| **Tổ chức Gradle / Module** | 1 module `:app` phẳng (31 file Java nằm chung package `com.example.appsocialver2`). | **5 Gradle modules** (`:domain`, `:device`, `:data`, `:presentation`, `:app`) + thư mục **`firebase/`** tách ngoài APK. | Mục `3.2.3`, `Bảng 3.10`, `4.1.2` (`MV1`, `Hình 4.1`, `Bảng 4.2`). |
| **Tách biệt nghiệp vụ thuần (`domain`)** | Không có; logic nghiệp vụ nằm rải rác trong `Activity`, `Fragment`, `Adapter`. | `:domain` là **`java-library` Java 11 thuần**, 0 import Android SDK / Firebase SDK; được cưỡng chế tự động bằng ArchUnit (`ArchitectureRulesTest`). | `MT5`, `D5`, `AD10`, `NF+1`, `NF+2`, `Bảng 4.2`, `K8`. |
| **Tầng trình bày & Vòng đời UI** | Dùng `FragmentTransaction.hide()/show()` khiến tab ẩn vẫn giữ Camera/Sensor chạy ngầm; UI gọi thẳng `FirebaseFirestore`/`FirebaseStorage`. | MVVM + `ViewBinding` trong `:presentation`; `MainActivity` chuyển sang `ViewPager2` (`userInputEnabled = false`); UI chỉ gọi `ViewModel` & nhận `UiState`/`LiveData`. | `PA2`, `D1`, `NF+3`, `AD01`, `AD07`, `AV2` (`Bảng 4.12`). |
| **Luồng cảm biến riêng tư (`QT6`)** | Chạy chung main thread; `ChatActivity.onPrivacyTriggered()` bị bỏ trống; `hide()` không chặn cảm ứng xuyên qua View. | `AndroidSensorAdapter` chạy trên `HandlerThread("SensorExecutorThread")` (20 Hz); `PrivacyController` hợp nhất proximity + gia tốc; `PrivacyOverlayView` phủ đen + nuốt 100% touch (`onTouchEvent`/`onInterceptTouchEvent`). | `QT6`, `NF2.5`, `NF2.6`, `NF3.1`, `NF4.2`, `C3`, `D2`, `AD02`, `CV1`, `CV3` (`Hình 4.7`). |
| **Độ bền gửi dữ liệu (`QT2`, `QT5`)** | Tải ảnh xong mới ghi Firestore; mất mạng hoặc kill app giữa chừng làm mất bài/ảnh hoặc treo trạng thái. | `OutboxDatabase` (Room) lưu nháp (`DraftDao`) & hàng đợi (`OutboxDao`) bền trên máy trước khi gửi; `SyncCoordinator` + `claimLeaseAtomically` + `OutboxSyncWorker` (WorkManager) phục hồi không trùng ID. | `MT3`, `D3`, `AD03–AD06`, `PA5`, `CV2` (`Hình 4.5–4.6`, `Bảng 4.8`), `K5`. |
| **Phân quyền & Tin cậy máy chủ (`publish-service`)** | Không có Cloud Functions; client tự ghi `posts`, tạo OTP bằng `Toast`, đọc toàn bộ `users` để tìm bạn/chat. | Cloud Functions `publishPost`, `cancelPublish`, `deletePost`, `cleanupOrphanMedia`, và 3 hàm OTP (`requestOtp`, `registerWithOtp`, `confirmPasswordResetWithOtp`); Firestore & Storage Rules mặc định từ chối. | `MT1`, `D1`, `C1`, `C2`, `AD01`, `AD09`, `AD11`, `MV3` (`Bảng 4.4–4.6`), `AV1` (`Hình 4.8`), `K2`. |

### 1.2 Bản đồ gói code theo phân công nhóm (`Bảng 4.14`)

| Gói tài liệu | Thành viên phụ trách (`Bảng 4.14`) | Thư mục / Tệp tương ứng cần xem trong repo |
|---|---|---|
| **G1** (`4.1.1–4.1.2`) | **Nguyễn Anh Dũng** | `settings.gradle.kts`, `domain/`, `device/`, `data/`, `presentation/`, `app/`, `app/src/test/.../ArchitectureRulesTest.java` |
| **G2** (`4.1.3–4.1.5`) | **Đỗ Tùng Dương** | `domain/src/main/java/com/appsocial/domain/port/` (`IF01–IF08`), `domain/model/`, `data/remote/`, `firebase/firestore.rules`, `firebase/storage.rules`, `firebase/firestore.indexes.json` |
| **G3** (`4.2.1–4.2.2`, `4.2.4–4.2.5`) | **Nguyễn Thanh Bình** | `domain/controller/PrivacyController.java`, `LightController.java`; `device/sensor/`, `camera/`, `display/`, `location/`; `presentation/` (`MainActivity`, `ComposePostFragment`, `ChatActivity`, `HomeFragment`, `FriendsFragment`) |
| **G4** (`4.2.3`, `4.2.6`) | **Nguyễn Anh Tuấn** | `data/local/`, `data/sync/` (`SyncCoordinator`, `OutboxDao`, `RoomOutboxStore`, `OutboxSyncWorker`, `SyncCoordinatorRecoveryTest.java`), `firebase/functions/src/`, `firebase/seed.js` |
| **G5** (`4.3.1–4.3.6`) | **Trần Mạnh Tuấn** | `app/src/main/java/com/example/appsocialver2/CompositionRoot.java`, `AppSocialApplication.java`, `AndroidManifest.xml`, `app/src/main/res/xml/`, `firebase/tests/`, `firebase/run_k2_tests.ps1`, `build.gradle.kts` |

---

## 2. Bảng đối chiếu chi tiết: Đã sửa gì ↔ Nằm ở đâu trong tài liệu ↔ File thực thi

| # | Vấn đề ở dự án gốc (As-Is) | Thay đổi đã thực hiện (To-Be) | Vị trí tương ứng trong Tài liệu (`SA.G08`) | Tệp mã nguồn thực thi |
|---|---|---|---|---|
| **1** | Toàn bộ mã dồn 1 package, UI nhập thẳng `FirebaseAuth`, `FirebaseFirestore`, `FirebaseStorage`, `SensorManager`. | Tách 5 Gradle modules + gói `firebase/`; `ArchitectureRulesTest` kiểm tra tự động 4 luật phụ thuộc giữa `:domain`, `:presentation`, `:data`, `:device`. | Ch.1 (`MT1`, `MT5`); Ch.2 (`D1`, `D5`, `NF+1`, `NF+2`); Ch.3 (`3.2.3`, `AD01`, `AD10`, `Bảng 3.10`, `K8`); Ch.4 (`MV1`, `Hình 4.1`, `Bảng 4.2`). | `settings.gradle.kts`, `app/src/test/.../ArchitectureRulesTest.java`, `app/.../CompositionRoot.java` |
| **2** | Các màn hình tự parse lỗi hoặc nuốt exception (`printStackTrace` / `catch` rỗng). | Hợp đồng `IF01–IF08` trả `Result<T, DomainError>` (10 mã lỗi chuẩn hóa), `Callback`, `Subscription.close()`; `FirebaseErrorMapper` dịch lỗi SDK sang `DomainError`. | Ch.4 mục `4.1.3` (`MV2`, `Hình 4.2`, `Bảng 4.3` các dòng `IF01–IF08`), `AD10`. | `domain/common/DomainError.java`, `domain/port/*.java`, `data/remote/FirebaseErrorMapper.java` |
| **3** | OTP đăng ký/quên mật khẩu sinh ngẫu nhiên tại client và hiện qua `Toast`. | Xóa OTP client; chuyển sang Cloud Functions Callable `requestOtp`, `registerWithOtp`, `confirmPasswordResetWithOtp` với hash SHA-256 lưu tại `otpChallenges`, hạn 5 phút, tối đa 5 lần sai. | Ch.1 (`QT1`, `R01–R14`); Ch.2 (`Bảng 2.1`, `C2` Bảng `2.3`); Ch.3 (`AD09`, `RK7`); Ch.4 (`IF01`, `U1` Bảng `4.17`). | `firebase/functions/src/index.ts`, `data/remote/FirebaseAuthAdapter.java`, `presentation/auth/` |
| **4** | Client tự upload ảnh bất kỳ rồi ghi thẳng Firestore `posts` không qua xác minh, không chống ghi đè/xóa nhầm khi retry. | Bổ sung `PublishService` (`publishPost`, `cancelPublish`, `deletePost`, `cleanupOrphanMedia`) + sổ `publishOperations` trên server; client chỉ được `create-only` ảnh lên Storage và gọi Callable. | Ch.1 (`QT2`, `R15–R26`); Ch.2 (`C1`); Ch.3 (`AD04`, `AD05`, `AD11`, `Bảng 3.11–3.12`); Ch.4 (`MV3`, `Bảng 4.4`, `Bảng 4.6`, `AV1`, `U2`, `K2`). | `firebase/functions/src/index.ts`, `ledger.ts`, `validators.ts`, `data/remote/FirebasePostAdapter.java`, `StorageMediaAdapter.java` |
| **5** | Thiếu Security Rules chặt; bảng tin/tìm bạn đọc toàn bộ `users`, chat không kiểm thành viên, hủy kết bạn không thu hồi quyền đọc. | Viết `firestore.rules` (default-deny, `profileSearch` không lộ email, `friends` bắt buộc batch `getAfter()`/`existsAfter()`, `conversations` khóa 2 thành viên & kiểm bạn bè cho tin mới, `posts`/`publishOperations` khóa client write) + `storage.rules` (`resource == null`, `<= 2` Firestore lookups). | Ch.1 (`NF2.3`, `NF4.6`, `QT3–QT5`); Ch.3 (`AD01`, `3.3.2`, `RK3`); Ch.4 (`4.1.4–4.1.5`, `Bảng 4.4–4.6`, `U4`, `K2`). | `firebase/firestore.rules`, `firebase/storage.rules`, `firebase/firestore.indexes.json`, `data/remote/FirebaseFriendAdapter.java`, `FirebaseChatAdapter.java`, `firebase/tests/` |
| **6** | Đăng bài / gửi tin mất mạng hoặc tắt app giữa chừng làm mất dữ liệu hoặc tạo trùng bài. | Lưu bền trước vào `OutboxDatabase` (`DraftDao`, `OutboxDao`), `SyncCoordinator` chạy dưới `claimLeaseAtomically` (TTL 60s), `OutboxSyncWorker` phục hồi nền, đối chiếu sổ `PublishOperation` để không hồi sinh bài đã xóa. | Ch.1 (`MT3`, `NF5.3–NF5.4`); Ch.2 (`QA4/QAS5`, `D3`); Ch.3 (`PA5`, `AD03`, `AD05`, `3.3.3`, `RK4`); Ch.4 (`4.2.2–4.2.3`, `CV2`, `Hình 4.5–4.6`, `Bảng 4.8`, `U3`, `K5`). | `data/local/OutboxDatabase.java`, `OutboxDao.java`, `RoomOutboxStore.java`, `RoomDraftStore.java`, `data/sync/SyncCoordinator.java`, `OutboxSyncWorker.java` |
| **7** | `MainActivity` dùng `hide()/show()` làm CameraX và Sensor chạy ngầm ở các tab không hiển thị; màn hình `ChatActivity` bỏ trống xử lý riêng tư. | `MainActivity` dùng `ViewPager2` (`userInputEnabled = false`) để chỉ tab đang xem vào `RESUMED`; gắn `SensorLifecycleBridge` cho cả `MainActivity` và `ChatActivity` với `PrivacyOverlayView` chặn chạm tuyệt đối. | Ch.1 (`QT6`, `R42–R44`, `NF2.5`, `NF4.2`); Ch.2 (`NF+3`, `C6`, `QA2/QAS1`, `D2`); Ch.3 (`AD02`, `AD07`, `3.3.4`); Ch.4 (`CV1`, `CV3`, `Hình 4.7`, `Bảng 4.12`). | `presentation/main/MainActivity.java`, `presentation/chat/ChatActivity.java`, `presentation/common/SensorLifecycleBridge.java`, `PrivacyOverlayView.java` |
| **8** | Cảm biến chạy chung luồng UI/mạng; không hỗ trợ máy thiếu cảm biến; chưa hợp nhất tiệm cận + gia tốc; `EditText` nhảy con trỏ khi gõ. | `AndroidSensorAdapter` lấy mẫu 20 Hz trên `HandlerThread("SensorExecutorThread")`, không log/lưu mẫu (`NF2.6`); `PrivacyController` hợp nhất proximity + gia tốc lọc thông thấp (`z < -7.5f`, 0ms che, 120ms mở); `AndroidDeviceCapabilities` + `required="false"` + nút che thủ công; sửa check `hasFocus()` trên `ComposePostFragment`. | Ch.1 (`NF1.3–NF1.4`, `NF2.6`, `NF3.1`); Ch.2 (`C3`, `D2`, `D4`, `QAS1`, `QAS6`); Ch.3 (`AD02`, `AD07`, `RK2`); Ch.4 (`4.2.4`, `Bảng 4.17` `U6`, `K1`, `K6`). | `device/sensor/AndroidSensorAdapter.java`, `device/capabilities/AndroidDeviceCapabilities.java`, `domain/controller/PrivacyController.java`, `presentation/compose/ComposePostFragment.java`, `app/src/main/AndroidManifest.xml` |
| **9** | Xử lý ánh sáng khi mở camera không đồng bộ ngưỡng và thiếu khôi phục chắc chắn trên mọi nhánh thoát. | `LightController` chuẩn hóa ngưỡng `<50 lux` (flash nếu `hasFlashUnit()` + sáng `85%`), `<100 lux` (sáng `85%`), `>=100 lux` (mặc định hệ thống), tạm dừng khi người dùng tự chỉnh (`ContentObserver`), khôi phục trong `close()`. | Ch.1 (`QT7`, `R45–R47`, `NF4.3–NF4.5`); Ch.2 (`C5`, `QA6/QAS7`); Ch.3 (`AD08`, `3.3.4`); Ch.4 (`4.2.5`, `K7`). | `domain/controller/LightController.java`, `device/camera/CameraXAdapter.java`, `device/display/WindowBrightnessAdapter.java`, `domain/test/.../LightControllerTest.java` |
| **10** | Đọc/giải mã ảnh lớn dễ tràn RAM 150 MB; không tách thread pool; rủi ro lộ outbox/cache khi đổi tài khoản (`RK5`). | `LocalMediaFileManager` decode 2 pha `inSampleSize` (`<=1280px`, `<=1 MiB`) + SHA-256 trên `mediaExecutor` đơn luồng; `CompositionRoot` tách 4 pool; `FirebaseAuthAdapter.accountEpoch` + hook xóa `urlCache` + tắt `allowBackup` và loại DB/pending khỏi backup XML. | Ch.1 (`NF3.3`); Ch.2 (`Bảng 2.9`, `C4`); Ch.3 (`AD06`, `RK5–RK6`, `3.3.5`); Ch.4 (`4.3.1–4.3.4`, `AV2`, `Bảng 4.11–4.12`, `Bảng 4.15`). | `data/local/LocalMediaFileManager.java`, `app/.../CompositionRoot.java`, `data/remote/FirebaseAuthAdapter.java`, `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` |
| **11** | Không tạo vị trí giả khi từ chối GPS; cấu hình môi trường test H4 & emulator còn thiếu. | `FusedLocationAdapter` & `AndroidGeocoderAdapter` chỉ chạy khi có quyền/đồng ý, hủy khi rời màn hình; thêm `emulatorDebug`, `firebase/seed.js` (H4), `run_k2_tests.ps1`, `build.gradle.kts` map build dir ASCII. | Ch.1 (`R21–R22`, `NF2.4`); Ch.2 (`C9`); Ch.3 (`AD09`, `3.3.7`); Ch.4 (`4.2.2`, `4.2.6` `Bảng 4.9`, `4.3.3` `Bảng 4.13`, `U5`); Ch.5. | `device/location/`, `app/build.gradle.kts`, `build.gradle.kts`, `firebase/seed.js`, `firebase/run_k2_tests.ps1`, `firebase/firebase.test.json` |

---

## 3. Giải trình chi tiết các nhóm thay đổi kỹ thuật trọng tâm

### 3.1 Ranh giới module và Luật kiến trúc tự động (`MV1`, `AD01`, `AD10`, `K8`)
- Dự án gốc có 31 file Java trong cùng namespace, nên chỉ cần thêm tính năng hoặc kiểm thử đơn vị đã kéo theo cả Android SDK và Firebase.
- Bản tái cấu trúc thiết lập phụ thuộc một chiều ở mức Gradle (`app` → `presentation`/`device`/`data` → `domain`) và kiểm chứng tự động bằng **4 luật ArchUnit** trong [`ArchitectureRulesTest.java`](app/src/test/java/com/example/appsocialver2/ArchitectureRulesTest.java):
  1. `domainMustNotDependOnAndroidOrFirebaseOrOuterLayers`: cấm `com.appsocial.domain..` import `android..`, `androidx..`, `com.google.firebase..`, `com.google.android.gms..`, `com.appsocial.data..`, `com.appsocial.device..`, `com.appsocial.presentation..`.
  2. `presentationMustNotDependOnFirebaseOrDataOrDeviceImplementations`: cấm UI chạm trực tiếp Firebase SDK, tầng `data`, tầng `device`, hay `android.hardware.SensorManager`/`Sensor`.
  3. `dataMustNotDependOnPresentationOrDevice` & `deviceMustNotDependOnFirebaseOrPresentationOrData`: cô lập hai nhánh hạ tầng dữ liệu và phần cứng.

### 3.2 `PublishService` tin cậy & Security Rules (`AD01`, `AD04`, `AD11`, `MV3`, `K2`)
- **Firestore Rules** ([`firebase/firestore.rules`](firebase/firestore.rules)):
  - Mặc định từ chối toàn cục (`allow read, write: if false`).
  - `users/{uid}` chỉ chủ tài khoản đọc/sửa; việc tìm kiếm tách sang projection tối thiểu `profileSearch/{uid}` không chứa trường `email`.
  - `friendRequests/{requestId}` và `users/{uid}/friends/{friendUid}` cưỡng chế cập nhật quan hệ 2 chiều nguyên tử bằng `getAfter()`/`existsAfter()` khớp `WriteBatch` trong [`FirebaseFriendAdapter.java`](data/src/main/java/com/appsocial/data/remote/FirebaseFriendAdapter.java).
  - `users/{authorUid}/posts/{postId}` và `users/{uid}/publishOperations/{operationId}` đặt `allow write: if false` đối với client; quyền đọc yêu cầu `resource.data.status == 'published'` và là chủ bài hoặc có bản ghi `friends` hợp lệ.
  - `conversations/{conversationId}` khóa cố định `memberUids.size() == 2` không cho cập nhật/thêm thành viên; lịch sử tin nhắn chỉ dành cho 2 thành viên ban đầu, còn tạo tin nhắn mới kiểm tra hàm `isConversationMemberAndFriend(conversationId)` (mục `3.3.2` & `Bảng 4.6`).
- **Storage Rules** ([`firebase/storage.rules`](firebase/storage.rules)):
  - Ảnh bài đăng chỉ cho phép tạo mới một lần (`resource == null`), `<= 1 MiB` (`1048576`), loại `image/(jpeg|png|webp)`, cấm `update, delete`. Quyền đọc sử dụng tối đa 2 lượt tra Firestore (`firestore.get` bài đăng `published` + `firestore.exists` quan hệ `friends`, đúng ràng buộc `[4-05]`).
- **Cloud Functions** ([`firebase/functions/src/index.ts`](firebase/functions/src/index.ts)):
  - `publishPost`: kiểm tra `request.auth.uid`, đường dẫn `users/${uid}/posts/${postId}/image`, `payloadHash` chuẩn hóa, kiểm tra generation thực tế + magic MIME bytes (`JPEG`/`PNG`/`WEBP`) + SHA-256 trên Storage trước khi ghi đồng thời `posts` và `publishOperations` (`COMMITTED`) trong 1 Firestore Transaction.
  - `cancelPublish` và `deletePost`: cập nhật sổ `publishOperations` thành `CANCELLED` hoặc `DELETED` trong Transaction rồi mới xóa ảnh theo `ifGenerationMatch` (`[4-11]`).

### 3.3 Hàng đợi Outbox bền vững & Phục hồi sự cố (`AD03`, `AD05–AD06`, `CV2`, `K5`)
- Giao diện chỉ gọi [`PublishPostUseCase`](domain/src/main/java/com/appsocial/domain/usecase/post/PublishPostUseCase.java) / `SendMessageUseCase`. Lệnh hợp lệ được gán `operationId`, `entityId`, `payloadHash` duy nhất và chèn vào Room [`OutboxDao`](data/src/main/java/com/appsocial/data/local/dao/OutboxDao.java) thông qua `RoomOutboxStore.enqueueAtomically(...)` trước khi trả `OperationHandle` (`Accepted`).
- [`SyncCoordinator`](data/src/main/java/com/appsocial/data/sync/SyncCoordinator.java) nhận bản ghi bằng `OutboxDao.claimLeaseAtomically(...)` (thời hạn lease `LEASE_TTL_MILLIS = 60_000L` ms), tuần tự chạy bước upload create-only (`StorageMediaAdapter.uploadCreateOnly`) → lưu checkpoint `(objectPath, generation, mediaHash)` → gọi `commitOnce` (`publishPost`).
- Nếu mất mạng hoặc tiến trình bị dừng, [`OutboxSyncWorker`](data/src/main/java/com/appsocial/data/sync/OutboxSyncWorker.java) (WorkManager với điều kiện `NetworkType.CONNECTED`) khôi phục qua cùng `SyncCoordinator`, kiểm tra lại `findOperation` trên sổ máy chủ để chống công bố lại bài đã hủy hoặc đã xóa từ thiết bị khác.
- Khi người dùng đăng xuất (`4.3.4`, `RK5`), `FirebaseAuthAdapter.logout(...)` tăng `accountEpoch`, kích hoạt hook xóa `LruCache` trong `StorageMediaAdapter` và ngắt xử lý các bản ghi không khớp `ownerUid`/`accountEpoch`.

### 3.4 Luồng cảm biến độc lập, Bảo vệ riêng tư & Thích ứng thiết bị (`D2`, `D4`, `AD02`, `AD07–AD08`, `CV3`)
- [`MainActivity`](presentation/src/main/java/com/appsocial/presentation/main/MainActivity.java) thay `hide()/show()` bằng `ViewPager2` (`userInputEnabled = false`) để khi chuyển khỏi tab Đăng bài, `ComposePostFragment.onPause()` được gọi chuẩn xác nhằm giải phóng `CameraXAdapter.unbind()` và đóng `LightController.close()`.
- [`AndroidSensorAdapter`](device/src/main/java/com/appsocial/device/sensor/AndroidSensorAdapter.java) tạo `HandlerThread("SensorExecutorThread")` riêng, đăng ký tiệm cận + gia tốc ở `50_000 µs` (20 Hz). [`PrivacyController`](domain/src/main/java/com/appsocial/domain/controller/PrivacyController.java) đặt màn hình nhạy cảm ở trạng thái `PROTECTED` lúc mới khởi động (mục `4.2.4`) cho tới khi nhận mẫu an toàn đầu tiên, phản ứng bảo vệ `0 ms` khi bị che (`proximity < min(maxRange, 5.0f)`) hoặc úp mặt (gia tốc lọc thông thấp `z < -7.5f`), và khử rung `120 ms` khi trở lại bình thường.
- [`PrivacyOverlayView`](presentation/src/main/java/com/appsocial/presentation/common/PrivacyOverlayView.java) gắn qua [`SensorLifecycleBridge`](presentation/src/main/java/com/appsocial/presentation/common/SensorLifecycleBridge.java) cho cả `MainActivity` và `ChatActivity`, chặn 100% sự kiện chạm và ẩn nội dung bên dưới khỏi trợ năng (`IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS`).

---

## 4. Xử lý 7 điểm mở (`U1–U7`, Bảng 4.17) và các giả định làm rõ (`C1–C9`, Bảng 2.3)

| Mã | Nội dung trong tài liệu | Cách xử lý thực tế trong `AppSocialReArch` |
|---|---|---|
| **U1** (`C2`, `AD09`) | Chốt OTP số cho `QT1` | Triển khai 3 Cloud Functions `requestOtp`, `registerWithOtp`, `confirmPasswordResetWithOtp` (`nodemailer` + `otpChallenges` SHA-256). Khi triển khai production cần cấu hình biến môi trường `SMTP_HOST`/`SMTP_USER`/`SMTP_PASS`. |
| **U2** (`C1`, `AD11`) | Cấu hình Functions, kho ảnh & dọn ảnh mồ côi | Hiện thực đầy đủ `publishPost`, `cancelPublish`, `deletePost` và `cleanupOrphanMedia` (`every 24 hours`, dọn ảnh `> 24h` không gắn bài `published`). Cần chạy `firebase deploy` lên project thật khi chuyển từ Emulator sang thử nghiệm cloud. |
| **U3** | Giới hạn ảnh, outbox & dữ liệu nhạy cảm cục bộ | Chốt `POST_MAX_BYTES = 1_048_576` (1 MiB), `POST_MAX_DIMENSION = 1280px`, tối đa `50` bản ghi active và `50 MiB` ảnh pending/UID (`RoomOutboxStore`), tắt `allowBackup="false"`, loại `app_social_outbox.db` & `pending/` khỏi `backup_rules.xml` & `data_extraction_rules.xml`. |
| **U4** | Chính sách tìm bạn theo email | Tạm tách chỉ số tìm kiếm tối thiểu `profileSearch/{uid}` chỉ công khai `uid`, `displayName`, `normalizedName`, `avatarObjectPath`; `firestore.rules` cấm lưu/lộ trường `email` trong `profileSearch`. |
| **U5** (`C4`, `H4`) | Cấu hình `H4`, biến thể test & điều kiện đo | Tạo buildType `emulatorDebug` trỏ sang `10.0.2.2`, script `firebase/seed.js` sinh 20 user ảo `h4_user_01..20` đúng thông số `Bảng 4.9`, sẵn sàng cho nhóm đo trên 2 thiết bị thật. |
| **U6** (`C3`, `C5`) | Tham số cảm biến & thiếu phần cứng | Đặt thông số khởi điểm trong `PrivacyController` (`FACE_DOWN_Z_THRESHOLD = -7.5f`, `ACCEL_LOW_PASS_ALPHA = 0.25f`, `DEFAULT_UNPROTECT_DEBOUNCE_MILLIS = 120L`), giảm mức hỗ trợ bằng `AndroidDeviceCapabilities` + nút che thủ công. Cần hiệu chỉnh thực tế trên máy thật. |
| **U7** | Bằng chứng đóng góp 5 thành viên | Bố trí bảng phân công review `G1–G5` tại Mục 6; các thành viên kiểm thử, đo thông số trên máy thật và commit biên bản đo vào repo theo đúng tên mình. |

---

## 5. Trạng thái kiểm chứng `K1–K8` (Trung thực theo Chương 5 & Quy tắc `AUR.02`/`AUR.04`)

Nguyên tắc Chương 5 quy định rõ: **không đánh đồng kiểm thử logic/giả lập với phép đo thiết bị thật**. Bảng dưới đây phân tách rạch ròi những gì đã được chạy kiểm chứng tự động và những gì nhóm cần đo bổ sung trên thiết bị thật / môi trường mạng thực:

| Mã (`Bảng 3.14`) | Trạng thái hiện tại | Bằng chứng đã thực thi trong repo | Việc nhóm cần làm thêm để chốt Chương 5 |
|---|---|---|---|
| **K2** (`QAS2`) | **Đạt trên Emulator** | 7 test case tự động trong `firebase/tests/firestore.rules.test.ts` (5 test) & `storage.rules.test.ts` (2 test) chạy qua `run_k2_tests.ps1` trên Firestore/Storage Emulator thật + compile TypeScript `PublishService` (`npm run build`). | Chạy thêm integration test gọi trực tiếp Callable `publishPost`/`cancelPublish`/`deletePost` trên Functions Emulator hoặc sau khi deploy lên project Firebase. |
| **K8** (`QAS8`) | **Đạt** | `ArchitectureRulesTest` (4 luật ArchUnit trong `:app`) + `PublishPostUseCaseTest` (3 unit test thuần Java dùng `FakeAuthGateway`/`FakeQueuePort`/`FakeSensorPort` trong `:domain`). | Lưu git diff kịch bản thay thử adapter cảm biến/dữ liệu nếu giảng viên yêu cầu minh họa trực tiếp khi bảo vệ. |
| **K5** (`QAS5`) | **Đạt phần logic Coordinator** | `SyncCoordinatorRecoveryTest` kiểm tra kịch bản rớt mạng khi upload (`RETRY_WAIT`), khôi phục giữ nguyên `operationId`/`postId` tới `CONFIRMED`, và chặn hồi sinh bài `DELETED` khi outbox cũ nhận được trạng thái sổ máy chủ. | Bổ sung ca thử tích hợp bật/tắt Wi-Fi và force-stop tiến trình trực tiếp trên máy Android thật (`OutboxSyncWorker`). |
| **K7** (`QAS7`) | **Đạt phần logic & ngưỡng biên** | `LightControllerTest` (2 unit test) kiểm tra đủ các ngưỡng biên `49`, `50`, `99`, `100`, `299`, `300 lux`, trường hợp thiếu flash (`hasFlash = false`), tạm dừng khi người dùng tự chỉnh sáng và khôi phục độ sáng ban đầu ở `close()`. | Kiểm thử trực tiếp với camera thật và đèn flash trên điện thoại để ghi nhận thao tác `WindowBrightnessAdapter`/`CameraXAdapter`. |
| **K6** (`QAS6`) | **Đạt phần logic Controller & Build** | `PrivacyControllerTest` (case thiếu cảm biến trả thông báo giảm hỗ trợ + hoạt động nút che thủ công) + `AndroidManifest.xml` đặt `camera required="false"` + build thành công `:app:assembleDebug` & `:app:assembleEmulatorDebug`. | Cài APK thử trên 2 dòng máy/emulator khác nhau (ví dụ API 26 và Android mới hơn; máy từ chối quyền Camera/Location) để ghi biên bản. |
| **K1** (`QAS1`) | **Đạt logic; Chưa đo phần cứng** | `PrivacyControllerTest` xác nhận che/úp tức thì và debounce `120 ms` trong bộ nhớ. | **Chưa thực hiện đo 10 lần trên máy thật** để chứng minh tổng độ trễ che + khóa chạm `<= 0,5 giây` và chu kỳ cảm biến khi đang tải ảnh (`RK2`). |
| **K3** (`QAS3`) | **Chưa thực hiện** | Đã tối ưu nền (`LocalMediaFileManager` giải mã `inSampleSize`, 4 pool trong `CompositionRoot`). | Cài APK đo 10 lần thời gian Đăng nhập / Đăng bài / Gửi tin (`<= 2 giây` theo `C4`) và chụp Android Studio Profiler đo tổng **PSS** (`<= 150 MB`). |
| **K4** (`QAS4`) | **Chưa thực hiện** | Đã chuẩn bị `firebase/seed.js` (dữ liệu `H4`) và biến thể `emulatorDebug`. | Chạy đo trên 2 thiết bị online cùng trục thời gian (video/trace) ghi 3 mốc: nhấn nút, ACK, hiển thị máy nhận (`<= 3 giây`) ở đơn tải và đợt tải `H4`. |

---

## 6. Checklist rà soát & đánh giá dành riêng cho 5 thành viên (`Bảng 1.9` & `Bảng 4.14`)

Khi kéo code về từ GitHub, mỗi thành viên kiểm tra trực tiếp phần phụ trách của mình dưới đây:

1. **Nguyễn Anh Dũng (`G1` — Cấu trúc module & phụ thuộc):**
   - [ ] Kiểm tra cấu trúc 5 module trong `settings.gradle.kts` khớp `Hình 4.1` (`MV1`) và `Bảng 4.2`.
   - [ ] Chạy `ArchitectureRulesTest` xác nhận `:domain` hoàn toàn sạch bóng Android/Firebase SDK.
   - [ ] Rà lại mục `3.3` & `5.1` xem có sự sai khác tên gói/lớp nào cần đồng bộ ngược vào file Word báo cáo không (theo yêu cầu mục `4.3.5`).

2. **Đỗ Tùng Dương (`G2` — Hợp đồng Port, Mô hình dữ liệu & Quyền `MV2`/`MV3`):**
   - [ ] Đối chiếu `domain/port/*.java` với `Bảng 4.3` (`IF01–IF08`).
   - [ ] Kiểm tra cấu trúc collection/subcollection trong `FirebasePostAdapter`, `FirebaseFriendAdapter`, `FirebaseChatAdapter` khớp `Bảng 4.4` & `Bảng 4.5`.
   - [ ] Rà `firestore.rules` và `storage.rules` theo ma trận quyền `Bảng 4.6`; chạy `firebase/run_k2_tests.ps1`.

3. **Nguyễn Thanh Bình (`G3` — Thành phần lúc chạy, Luồng cảm biến, Camera & UI `CV1`/`CV3`):**
   - [ ] Review `MainActivity` (`ViewPager2`), `ComposePostFragment` (`hasFocus()`), `ChatActivity` (`SensorLifecycleBridge` + `PrivacyOverlayView`).
   - [ ] Review `PrivacyController`, `LightController`, `AndroidSensorAdapter`, `CameraXAdapter`, `WindowBrightnessAdapter` đối chiếu `Hình 4.4`, `4.5`, `4.7`.
   - [ ] Tổ chức đo thực nghiệm `K1` (`<= 0,5s`), `K6`, `K7` trên máy Android thật và lập bảng đo Chương 5 (`Bảng 1.9` mục `5.3`).

4. **Nguyễn Anh Tuấn (`G4` — Outbox, Phục hồi lỗi & Tải `H4` / `CV2`):**
   - [ ] Review máy trạng thái `OutboxStatus`, `OutboxDao.claimLeaseAtomically`, `SyncCoordinator` và `OutboxSyncWorker` đối chiếu `Hình 4.6` & `Bảng 4.8`.
   - [ ] Review `PublishService` (`publishPost`, `cancelPublish`, `deletePost`) về chống công bố lại và xử lý `ALREADY_COMMITTED` / `DELETED`.
   - [ ] Kiểm thử thêm kịch bản `K5` trên thiết bị thật (ngắt Wi-Fi giữa chừng, force-kill app) và dùng `firebase/seed.js` đo `K3`, `K4` dưới tải `H4` (`Bảng 4.9–4.10`).

5. **Trần Mạnh Tuấn (`G5` — Triển khai `AV1`, Tài nguyên `AV2`, Cấu hình build & Truy vết):**
   - [ ] Review `CompositionRoot` (4 pool thực thi riêng đối chiếu `Bảng 4.12`), `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml`.
   - [ ] Kiểm tra tách biệt `debug` vs `emulatorDebug`, quy trình build JDK 21 / API 26–36 và hồ sơ cấu hình `Bảng 4.13`.
   - [ ] Cập nhật `Phụ lục A`, `Phụ lục B` và `Phụ lục Z` trong báo cáo cuối cùng sau khi nhóm chốt số liệu đo thực tế từ thiết bị.
