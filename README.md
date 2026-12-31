# Bypass — Universal Link Resolver

**Bypass** là ứng dụng Android (Kotlin + Jetpack Compose) giúp phân tích URL rút gọn và xác định URL đích thông qua redirect HTTP, phân tích HTML, meta refresh và WebView hỗ trợ thủ công.

> Bypass không quảng cáo "bypass 100% mọi website". Các trang dùng CAPTCHA, đăng nhập, token bảo vệ hoặc kiểm soát truy cập sẽ được nhận diện và yêu cầu người dùng xử lý hợp lệ (WebView hỗ trợ thủ công). Ứng dụng không tự động vượt CAPTCHA, không đăng nhập thay người dùng, không trả URL giả.

## Tính năng

- Nhập / dán URL, nhận URL từ **Share Intent** và **ACTION_VIEW**.
- **Generic HTTP Resolver**: theo dõi redirect 301/302/303/307/308, meta refresh, chuỗi redirect, phát hiện vòng lặp, giới hạn body 2 MB.
- **HTML Analyzer** (Jsoup): meta refresh, canonical, Open Graph, trích xuất URL ứng viên kèm độ tin cậy.
- **Plugin Registry**: mỗi website một resolver độc lập; fallback về generic khi plugin lỗi.
- **Link4M adapter** (best-effort): theo dõi redirect công khai, meta refresh, trích xuất link download theo selector đặc thù; trang xác minh → `CAPTCHA_REQUIRED`.
- **WebView sandbox**: hỗ trợ thủ công khi trang cần JavaScript/xác minh; không JavaScript bridge, tắt file access, chặn mixed content.
- Hiển thị **redirect chain**, phương pháp, thời gian, độ tin cậy.
- **Lịch sử** (Room): tìm kiếm, lọc theo trạng thái, sao chép/mở lại, xóa từng mục/toàn bộ.
- **Cài đặt** (DataStore): theme, ngôn ngữ, timeout, số redirect tối đa, chế độ WebView, lưu lịch sử, tự động dán.
- **Bảo mật SSRF**: chặn localhost, IP riêng/link-local, metadata endpoint, userinfo; kiểm tra DNS trước mỗi request.

## Kiến trúc

```
app/            MainActivity, Application, navigation
core/           models, UrlNormalizer, SsrfGuard, NetworkModule, ResolutionStore
data/           Room (history), DataStore (settings), repository
resolver/       api (plugin interface + registry), engine (orchestrator),
                detector (domain matching), generic (HTTP + HTML),
                plugins/link4m, webview (sandbox)
feature/        home, analyzing, result, history, settings (MVVM + Compose)
```

- **Orchestrator**: chuẩn hóa URL → chọn plugin theo domain → timeout tổng → giới hạn concurrent (Semaphore) → fallback generic.
- **Kết quả chuẩn hóa** `ResolverResult`: `SUCCESS`, `NEEDS_USER_ACTION`, `CAPTCHA_REQUIRED`, `AUTH_REQUIRED`, `UNSUPPORTED`, `BLOCKED`, `TIMEOUT`, `NETWORK_ERROR`, `INVALID_URL`, `ERROR`. Không bao giờ trả URL gốc với trạng thái SUCCESS.
- **Độ tin cậy**: HTTP redirect đã xác minh = 100%, meta refresh = 90%, link download qua plugin = 85%, ứng viên HTML = 30–85% tùy quy tắc.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ | Kotlin |
| UI | Jetpack Compose (Material 3) |
| Kiến trúc | MVVM + Clean Architecture |
| HTTP | OkHttp (tắt automatic redirect) |
| HTML | Jsoup |
| Async | Coroutines + Flow |
| Database | Room |
| Preferences | DataStore |
| Navigation | Navigation Compose |
| Test | JUnit + MockWebServer |
| Build | Gradle Kotlin DSL + Version Catalog |
| CI/CD | GitHub Actions |

Yêu cầu: Android 10 (API 29) trở lên. JDK 17, Gradle 8.7, AGP 8.5.2.

## Build & cài APK

### Build bằng GitHub Actions (khuyên dùng)

Mỗi push lên `main` hoặc branch `arena/**` sẽ chạy workflow `.github/workflows/android-build.yml`: chạy unit test, build Debug APK, upload artifact `app-debug`.

### Build local

```bash
# Cần JDK 17 + Android SDK
./gradlew testDebugUnitTest
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Cài APK lên thiết bị Android 10+:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Thêm resolver plugin

1. Tạo class implement `ResolverPlugin` trong `resolver/plugins/<site>/`, khai báo `supportedDomains`, `priority`, `canHandle()`, `resolve()`.
2. Chỉ tạo plugin khi đã khảo sát luồng chuyển hướng **công khai** và có test bằng MockWebServer fixture. Không tạo plugin trả về URL đầu vào.
3. Đăng ký plugin trong `AppContainer` (`BypassApplication.kt`).
4. Plugin phải trả `ResolverResult` chuẩn hóa; gặp CAPTCHA/xác minh thì trả `CAPTCHA_REQUIRED`/`NEEDS_USER_ACTION`, không giả lập thành công.

## Security notes

- Chỉ chấp nhận HTTP/HTTPS; chặn userinfo, localhost, IP riêng (10/8, 172.16/12, 192.168/16, 127/8, 169.254/16, CGNAT 100.64/10), IPv6 loopback/link-local/ULA, hostname `.local`/`.internal`, metadata endpoint.
- Kiểm tra DNS trước mỗi request (best-effort chống DNS rebinding). Chống rebinding hoàn toàn cần kết nối trực tiếp tới IP đã kiểm tra — nằm ngoài phạm vi OkHttp mặc định.
- WebView: không bridge, `allowFileAccess=false`, `allowContentAccess=false`, `MIXED_CONTENT_NEVER_ALLOW`, hủy WebView sau khi dùng.
- Không gửi URL lên server bên ngoài; không lưu cookie/token/header xác thực vào lịch sử; không log dữ liệu nhạy cảm.

## Giới hạn đã biết

- Link4M và các website rút gọn có cơ chế kiểm soát truy cập (CAPTCHA, token, delay) có thể không giải được tự động — cần WebView hỗ trợ thủ công hoặc không hỗ trợ.
- Trang cần JavaScript thuần (không có redirect/meta refresh) chỉ xử lý được qua WebView thủ công.
- Chưa có cơ chế cập nhật plugin độc lập với APK (đã thiết kế hướng declarative rule + chữ ký, chưa triển khai để tránh endpoint giả).
- Unit test chạy trên JVM; UI test instrumented chưa triển khai (cần thiết bị/emulator).

## Kiểm thử

```bash
./gradlew testDebugUnitTest
```

Bao gồm: chuẩn hóa URL, SSRF guard, domain matching, HTML extraction, meta refresh, redirect 301/302/307/308, multi-hop, redirect loop, missing Location, 403/404, timeout, oversized HTML, redirect tới IP bị chặn, HTTPS downgrade (cảnh báo), plugin registry, orchestrator, Link4M adapter (fixture MockWebServer).
