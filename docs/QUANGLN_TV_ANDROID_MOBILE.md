# QUANGLN TV — Phiên bản Android Mobile & Tablet

Tài liệu mô tả kiến trúc, tính năng, thông số kỹ thuật và hướng dẫn cài đặt dành cho ứng dụng **QUANGLN TV** bản điện thoại và máy tính bảng (`mobile` flavor).

---

## 1. Thông tin chung

| Thuộc tính | Giá trị |
|---|---|
| **Tên ứng dụng** | QUANGLN TV |
| **Tác giả phát triển** | **Lương Ngọc Quảng** |
| **Application ID** | `com.quangln.tv` |
| **Product Flavor** | `mobile` |
| **Phiên bản** | `3.0.0-mobile` (`versionCode = 1`) |
| **Hệ điều hành hỗ trợ** | Android 8.0+ (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`) |
| **Ngôn ngữ & UI** | Kotlin + Jetpack Compose (BOM `2024.12.01`) + Material 3 |
| **Tệp APK đầu ra** | `android-app/app/build/outputs/apk/mobile/debug/app-mobile-debug.apk` |

---

## 2. Hệ thống kênh truyền hình tích hợp

- **Tổng số kênh mặc định**: **329 kênh** trong [channels_seed.json](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/assets/channels_seed.json) (toàn bộ tên thể loại chuẩn 100% tiếng Việt).
- **Nhóm Quốc gia (VTV HD)**: Quy tụ đầy đủ `VTV1 HD`–`VTV9 HD` và `VTV Cần Thơ HD` với bộ logo chuẩn đồng bộ, ưu tiên luồng chất lượng cao (`1080p50` / `1080p` / `720p`).
- **Nhóm Địa phương (50 kênh — phủ đủ 34/34 tỉnh/thành phố Việt Nam)**: Bao gồm 6 thành phố trực thuộc TW (Hà Nội, TP.HCM, Hải Phòng, Đà Nẵng, Cần Thơ, Huế) và 28 tỉnh (trong đó có Thanh Hóa, Điện Biên `1080p`, Tuyên Quang `720p`, Gia Lai, Bắc Ninh, Khánh Hòa, An Giang, Vĩnh Long, Đồng Nai, Lâm Đồng...).
- **Các nhóm thể loại khác**: `Giải trí`, `Thể thao`, `Tin tức`, `Phim truyện`, `Thiếu nhi`, `Khoa học`, `Âm nhạc`, `HTV`, `Gia đình`, `Đời sống`, `Quốc tế`, `Nhật Bản`, `Hàn Quốc`...

---

## 3. Công nghệ lõi & Bộ định tuyến Smart Multi-ISP

- **Trình phát Media3 ExoPlayer (`1.5.1`)**: Sử dụng thuần `androidx.media3` (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui`, `media3-common`), hỗ trợ phát đa giao thức gồm **HLS (`.m3u8`)**, **MPEG-TS (`udpxy` / DVB-T2 nội mạng qua `ProgressiveMediaSource`)** và **YouTube Live Fallback (`12.1.1`)**.
- **Smart Multi-ISP & 50fps Router** ([SmartStreamRouter.kt](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/java/com/quangln/tv/core/network/SmartStreamRouter.kt)):
  - **Nhận diện mạng & nhà mạng thời gian thực (`NetworkContextDetector`)**: Phát hiện `Wi-Fi` / `LAN` / `4G/5G` / `VPN` cùng nhà mạng (**VNPT**, **FPT**, **Viettel**, **MobiFone**).
  - **Lọc luồng nội bộ (`lanOnly`)**: Tự động chặn luồng LAN nội bộ khi thiết bị đang dùng `4G/5G` (trừ khi phát hiện có VPN/Tailscale), tránh kẹt kết nối.
  - **Tự học & Ngắt mạch (`EWMA` + `Circuit Breaker`)**: Ghi nhận độ ổn định từng nguồn theo ISP; tự động cách ly nguồn lỗi 2 lần liên tiếp trong 5 phút để không thử lại gây đứng hình.
  - **Happy Eyeballs Top-2**: Đua kết nối song song 2 nguồn tốt nhất để mở kênh nhanh nhất và tự động failover sang nguồn dự phòng.
  - **Seamless Handover**: Tự tối ưu lại luồng phát và hiển thị thông báo khi thiết bị chuyển đổi giữa `Wi-Fi ↔ 5G`.
- **Tối ưu hiển thị & mạng di động** ([TvPlayerController.kt](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/java/com/quangln/tv/core/player/TvPlayerController.kt)):
  - **Auto Frame Rate `50Hz/100Hz`**: Tự khớp tần số quét màn hình (khi thiết bị hỗ trợ) cho các kênh VTV `50fps`.
  - **Tiết kiệm data 5G**: Giới hạn băng thông/độ phân giải về ~`720p` (`3.5 Mbps`) khi xem qua mạng di động.

---

## 4. Tính năng & Giao diện trên Mobile / Tablet

- **Hiệu ứng khởi động**: Màn hình mở app phóng to logo thương hiệu `QUANGLN TV` ([BrandSplashOverlay.kt](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/java/com/quangln/tv/ui/shared/BrandSplashOverlay.kt)).
- **Thanh điều hướng 5 tab**:
  1. **Trang chủ (`MobileHomeScreen`)**: Thanh tìm kiếm nhanh, thẻ Hero spotlight (chất lượng thực, độ trễ, nút **Xem ngay**, **Đổi kênh**, **Yêu thích**), lưới Xem nhanh, danh mục Thể loại tiếng Việt, Lịch sử vừa xem, Đồng hồ & Lịch Âm Việt Nam.
  2. **TV (`MobileLiveScreen`)**: Phát theo nhu cầu (chỉ phát khi mở tab TV hoặc chọn kênh), hỗ trợ xem dọc + xoay ngang toàn màn hình (Cinema HUD), **Picture-in-Picture (PiP)**, khóa cảm ứng chống chạm nhầm, chuyển đổi nhanh giữa Danh sách chia thẻ và Lưới logo (`3` cột trên điện thoại, `5` cột trên Tablet `>= 600dp`), bảng **Chọn nguồn** kèm đo độ trễ trực tiếp (`Đo nguồn`).
  3. **Yêu thích (`MobileFavoritesScreen`)**: Quản lý các kênh đã đánh dấu yêu thích theo từng hồ sơ người dùng.
  4. **Tiện ích (`MobileUtilitiesScreen`)**: Thời tiết tự động cập nhật theo vị trí khu vực hiện tại (`ACCESS_COARSE_LOCATION` với fallback IP/mạng), Lịch Âm & ghi chú cá nhân, thông số tốc độ mạng.
  5. **Cài đặt (`MobileSettingsScreen`)**:
     - Quản lý hồ sơ gia đình & **Khóa Trẻ em (PIN 4 số)**.
     - Chọn giao diện **Tối / Sáng / Theo hệ thống** và 4 màu điểm nhấn (**Cyan**, **Indigo**, **Emerald**, **Amber**), đồng bộ toàn bộ nền logo sáng `#E2E8F0` khi bật Giao diện Sáng.
     - Thẻ **Smart Multi-ISP & 50fps Router** (xem mạng hiện tại, nút `Định vị mạng`, 3 công tắc Định tuyến thông minh / Auto Frame Rate 50Hz / Tiết kiệm data 5G).
     - Nhập kênh lẻ hoặc playlist `.m3u` kèm **gắn nhãn nhà mạng** (`Mọi mạng`, `VNPT`, `FPT`, `Viettel`, `LAN nhà`) và đồng bộ CDN thủ công.
     - Nhật ký chẩn đoán Media3 & Failover.
     - Thẻ **Về ứng dụng**: Hiển thị phiên bản `3.0.0-mobile` và thông tin **Tác giả: Lương Ngọc Quảng**.

---

## 5. Quyền hệ thống (`AndroidManifest.xml`)

- `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`: Phát luồng video, theo dõi chuyển đổi `Wi-Fi / 4G-5G`, giữ màn hình khi xem.
- `ACCESS_COARSE_LOCATION`: Định vị khu vực thô để cập nhật thời tiết tự động (không bắt buộc phần cứng GPS).

---

## 6. Biên dịch & Cài đặt APK

```powershell
# Kiểm tra Lint và build APK Mobile
Set-Location "d:\APP MOBILE\QUANGLN TV\android-app"
.\gradlew.bat lintMobileDebug assembleMobileDebug --console=plain

# Cài đặt trực tiếp lên điện thoại / máy tính bảng qua ADB
adb install -r "d:\APP MOBILE\QUANGLN TV\android-app\app\build\outputs\apk\mobile\debug\app-mobile-debug.apk"
```
