# AppSocial Android v2 — Kiến trúc Tái cấu trúc (`SA.G08`)

Phiên bản tái thiết kế toàn diện từ dự án gốc [`NgADung05/appsocialAndroidver2`](https://github.com/NgADung05/appsocialAndroidver2) theo hồ sơ kiến trúc Chương 1–5 của nhóm `SA.G08`:
**Minimal Clean Architecture (`PA3`) + MVVM (`PA2`) + Device Ports/Adapters (`PA4`) + Durable Room Outbox (`PA5`) + Trusted `PublishService` (`AD01–AD11`).**

> **Dành cho thành viên nhóm `SA.G08` review & chấm chéo (`G1–G5`):**
> Xem chi tiết toàn bộ danh mục sửa đổi và bảng đối chiếu 1-1 với tài liệu báo cáo (`Chương 1–5`, `D1–D5`, `AD01–AD11`, `IF01–IF08`, `MV1–MV3`, `CV1–CV3`, `AV1–AV2`, `U1–U7`, `K1–K8`, `Bảng 4.14`) tại:
> **[THUYET_MINH_THAY_DOI_VA_DOI_CHIEU.md](./THUYET_MINH_THAY_DOI_VA_DOI_CHIEU.md)**

## 1. Cấu trúc Gradle Multi-Module (`MV1`)

| Module | Loại | Trách nhiệm | Phụ thuộc |
|---|---|---|---|
| `:domain` | `java-library` (Java 11 thuần) | Entities, `DomainError`, `IF01–IF08` Ports, `PrivacyController`, `LightController`, Use Cases (`PublishPost`, `CancelOrDeletePost`, `ObserveFeed`, `SendMessage`, `ObserveChat`, `Friend`, `Auth`, `Interaction`, `Profile`). | Không phụ thuộc Android SDK / Firebase (`ArchitectureRulesTest` kiểm tra tự động). |
| `:device` | Android Library | `AndroidSensorAdapter` (`HandlerThread` 50ms / 20Hz), `FakeSensorAdapter`, `CameraXAdapter` (`hasFlashUnit`, `enableTorch`), `WindowBrightnessAdapter` (`ContentObserver` + restore), `FusedLocationAdapter`, `AndroidGeocoderAdapter`, `AndroidDeviceCapabilities`. | `:domain` + Android SDK. |
| `:data` | Android Library | Room `OutboxDatabase` (`OutboxDao` với `claimLeaseAtomically`, `DraftDao`), `LocalMediaFileManager` (nén `≤ 1 MiB` + SHA-256), `SyncCoordinator`, `OutboxSyncWorker` (WorkManager), `StorageMediaAdapter` (create-only), `FirebasePostAdapter` (`PublishService` + per-author feed aggregator), `FirebaseAuth/Chat/Friend/ProfileAdapter`. | `:domain` + Room + WorkManager + Firebase SDK. |
| `:presentation` | Android Library | MVVM `ViewModel` + `ViewBinding` + `PrivacyOverlayView` (`#FF000000`, `clickable=true`, `focusable=true`) + `SensorLifecycleBridge` + `MainActivity` (`ViewPager2` sửa triệt để lỗi rò rỉ Camera/Sensor của `hide()/show()`). | `:domain` + Android UI/Lifecycle/Glide/OSMDroid. |
| `:app` | Android Application | `AppSocialApplication`, `CompositionRoot` (4 pool thực thi riêng theo `AV2`), `AndroidManifest.xml` (`minSdk = 26`, `camera required="false"`, `allowBackup="false"`), ArchUnit fitness tests (`ArchitectureRulesTest`). | Nối toàn bộ 4 module trên (`emulatorDebug` trỏ sang `10.0.2.2`). |
| `firebase/` | Tách ngoài APK | `functions/` (`PublishService` TypeScript: `publishPost`, `cancelPublish`, `deletePost`, `cleanupOrphanMedia`, Server OTP: `requestOtp`, `registerWithOtp`, `confirmPasswordResetWithOtp`), `firestore.rules`, `storage.rules` (`≤ 2` lượt tra Firestore), `firestore.indexes.json`, `seed.js` (dữ liệu tổng hợp H4), `tests/` (Emulator Rules tests `K2`). | Firebase Admin/Functions SDK. |

## 2. Lệnh kiểm thử & Build nhanh

### Yêu cầu môi trường
- JDK 21 (hoặc JDK 17+) & Android SDK (`compileSdk = 36`, `minSdk = 26`).
- Node.js + npm (cho `firebase/functions` và `firebase/tests`).
- Repo **không** lưu `app/google-services.json` chứa API key thật (đã được `.gitignore` loại trừ).
  - Để build/chạy thử cục bộ với Firebase Emulator Suite (không cần key thật), dùng biến thể `emulatorDebug` (đã có cấu hình dummy tại `app/src/emulatorDebug/google-services.json`).
  - Để build biến thể kết nối Firebase cloud (`debug` / `release`), tải `google-services.json` đã siết quyền từ Firebase Console đặt vào `app/google-services.json` (xem mẫu tại `app/google-services.example.json`).

### Chạy toàn bộ Unit Test + ArchUnit + Build APK
```powershell
# Trên repo mới clone (không cần app/google-services.json thật):
.\gradlew :domain:test :data:testDebugUnitTest :app:testEmulatorDebugUnitTest :app:assembleEmulatorDebug

# Khi đã đặt app/google-services.json cục bộ (không commit):
.\gradlew :domain:test :data:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:assembleEmulatorDebug
```
*(Lưu ý: Trên Windows nếu thư mục chứa ký tự tiếng Việt có dấu, `build.gradle.kts` tự động ánh xạ `buildDirectory` sang thư mục tạm ASCII để tránh lỗi `@argfile` `CP_ACP` của JVM; khi chạy wrapper bị lỗi đường dẫn Unicode có thể gọi trực tiếp `gradle.bat` ở biến môi trường/cache.)*

### Build `PublishService` & chạy kiểm thử Security Rules (`K2`) trên Emulator
```powershell
cd firebase\functions
npm install
npm run build

cd ..\tests
npm install
cd ..
powershell -ExecutionPolicy Bypass -File .\run_k2_tests.ps1
```
*(Script `run_k2_tests.ps1` dùng cổng `18080`/`19199`/`14400`/`14500` trong `firebase.test.json` và stage cấu hình sang `%TEMP%\appsocial-firebase-emu` để chạy ổn định trên đường dẫn Windows có dấu tiếng Việt.)*
