# QUANGLN TV — Phiên bản Android TV & Google TV

Tài liệu mô tả kiến trúc, điều khiển Remote D-Pad, tính năng màn hình lớn (10-foot UI) và hướng dẫn cài đặt dành cho ứng dụng **QUANGLN TV** bản TV (`tv` flavor).

---

## 1. Thông tin chung

| Thuộc tính | Giá trị |
|---|---|
| **Tên ứng dụng** | QUANGLN TV |
| **Tác giả phát triển** | **Lương Ngọc Quảng** |
| **Application ID** | `com.quangln.tv` |
| **Product Flavor** | `tv` |
| **Phiên bản** | `3.0.0-tv` (`versionCode = 1`) |
| **Hệ điều hành hỗ trợ** | Android TV / Google TV 8.0+ (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`) |
| **Ngôn ngữ & UI** | Kotlin + Jetpack Compose (BOM `2024.12.01`) + **Compose for TV (`androidx.tv:tv-material:1.0.0`)** + Material 3 |
| **Tệp APK đầu ra** | `android-app/app/build/outputs/apk/tv/debug/app-tv-debug.apk` |

---

## 2. Kho kênh & Tối ưu hiển thị TV

- **Tổng số kênh mặc định**: **329 kênh** từ [channels_seed.json](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/assets/channels_seed.json) (phân loại 100% tiếng Việt).
- **Nhóm Quốc gia (VTV HD)**: `VTV1 HD`–`VTV9 HD` và `VTV Cần Thơ HD` hiển thị logo sắc nét trên ô nền tương thích cả Giao diện Tối và Giao diện Sáng (`#E2E8F0`).
- **Nhóm Địa phương (50 kênh — đủ 34/34 tỉnh/thành phố)**: Bao gồm đủ 6 thành phố trực thuộc TW và 28 tỉnh (Thanh Hóa `720p`, Điện Biên `1080p`, Tuyên Quang `720p`, Hà Nội `1–2`, TP.HCM `HTV9`, Đà Nẵng, Cần Thơ, Hải Phòng, Huế, Bắc Ninh, Gia Lai, Khánh Hòa...).
- **Nhóm nội dung phong phú**: `Giải trí`, `Thể thao`, `Tin tức`, `Phim truyện`, `Thiếu nhi`, `Khoa học`, `Âm nhạc`, `HTV`, `Gia đình`, `Đời sống`, `Quốc tế`, `Nhật Bản`, `Hàn Quốc`.

---

## 3. Công nghệ phát sóng Media3 & Smart Multi-ISP Router

- **Trình phát Media3 ExoPlayer (`1.5.1`)**: Thuần `androidx.media3`, giải mã phần cứng GPU (Hardware Decode) cho nội dung Full HD / `50fps` và hỗ trợ **HLS (`.m3u8`)**, **MPEG-TS (`udpxy` / DVB-T2 qua `ProgressiveMediaSource`)** và **YouTube Live Fallback (`12.1.1`)**.
- **Smart Multi-ISP & 50fps Router** ([SmartStreamRouter.kt](file:///d:/APP%20MOBILE/QUANGLN%20TV/android-app/app/src/main/java/com/quangln/tv/core/network/SmartStreamRouter.kt)):
  - Nhận diện kết nối `LAN / Wi-Fi / 4G-5G / VPN` cùng nhà mạng **VNPT / FPT / Viettel / MobiFone**.
  - Ưu tiên nguồn nội mạng hoặc luồng `50fps` / `1080p` khi TV cắm dây **Ethernet (LAN)** hoặc **Wi-Fi** tốc độ cao.
  - Học độ ổn định luồng theo thời gian thực (**EWMA**), ngắt mạch **Circuit Breaker** 5 phút đối với nguồn lỗi 2 lần liên tiếp và đua kết nối song song **Happy Eyeballs Top-2**.
- **Tự khớp tần số quét HDMI (`50Hz/100Hz`)**: Giảm hiện tượng giật khung hình (judder) trên màn hình TV khi phát các luồng truyền hình Việt Nam hệ `25fps/50fps`.

---

## 4. Trải nghiệm 10-foot UI & Điều khiển Remote D-Pad

Toàn bộ giao diện TV được thiết kế theo chuẩn 10-foot, có viền focus rõ ràng và thao tác hoàn toàn bằng **D-Pad** (không phụ thuộc cảm ứng):

- **Phím tắt điều khiển nhanh trên Remote**:
  - **D-Pad Lên / Xuống**: Chuyển kênh kế tiếp / trước đó hoặc di chuyển giữa các hàng danh mục.
  - **D-Pad Trái / Phải**: Điều hướng ngang trên dải kênh, thẻ Hero hoặc thanh công cụ đáy.
  - **OK / Center**: Chọn kênh, mở/tắt bảng điều khiển hoặc kích hoạt tùy chọn cài đặt.
  - **Phím số `0–9`**: Nhập nhanh số thứ tự kênh để nhảy kênh trực tiếp.
  - **Back**: Quay lại màn hình trước / đóng lớp phủ HUD.
- **Các lớp giao diện chính**:
  - **`TvHomeOverlay`**: Trang chủ TV với thẻ Hero spotlight, dải **Xem nhanh**, thanh điều hướng D-Pad mở **Kênh trực tiếp**, **Kho kênh**, **Cài đặt**, **Đổi hồ sơ**.
  - **`TvRootScreen` (Cinema HUD OSD)**: Khi xem toàn màn hình, HUD hiển thị số thứ tự + tên kênh, chất lượng thực tế (`realQualityBadge` như `1080p • 50fps`), loại mạng & nhà mạng (`LAN • FPT`, `Wi-Fi • VNPT`...), độ trễ `ms`, đồng hồ thời gian thực, **Lịch Âm Việt Nam** và **Thời tiết khu vực hiện tại**.
  - **`TvChannelGuideOverlay`**: Trình duyệt kênh theo nhóm thể loại tiếng Việt (dạng danh sách hoặc lưới logo lớn dễ nhìn từ xa) kèm khóa Trẻ em (nhập mã PIN 4 số bằng D-Pad).
  - **`TvBottomActionBar`**: Thanh thao tác nhanh ngay trên màn hình phát để chuyển luồng/nguồn phát dự phòng (`Nguồn #1`, `Nguồn #2`...) hoặc đặt hẹn giờ tắt (Sleep Timer).
  - **`TvProfilePickerOverlay`**: Chọn hồ sơ gia đình khi mở app (tùy chọn bật/tắt).
  - **`TvSettingsOverlay`**: Menu cài đặt điều khiển D-Pad gồm:
    - Thời tiết khu vực hiện tại (nhấn `OK` cập nhật lại).
    - Giao diện **Tối / Sáng / Theo hệ thống**, màu nhấn, Hẹn giờ tắt.
    - **Mạng hiện tại** (nhấn `OK` định vị lại), **Smart Multi-ISP Router**, **Tự khớp tần số quét 50Hz/100Hz**, **Tiết kiệm data 5G**, **Giải mã phần cứng (Hardware GPU)**.
    - Đồng bộ CDN thủ công, hiển thị mã PIN Khóa Trẻ em, Speedtest mạng.
    - **Về ứng dụng**: `QUANGLN TV (v3.0.0-tv)` — **Tác giả: Lương Ngọc Quảng** (`© 2026`).
    - Nhật ký chẩn đoán Media3 gần nhất.

---

## 5. Biên dịch & Cài đặt APK lên Android TV

```powershell
# Kiểm tra Lint và build APK Android TV
Set-Location "d:\APP MOBILE\QUANGLN TV\android-app"
.\gradlew.bat lintTvDebug assembleTvDebug --console=plain

# Kết nối ADB tới Android TV / TV Box qua mạng LAN (nếu bật ADB Debugging)
adb connect <DIA_CHI_IP_TV>:5555

# Cài đặt trực tiếp lên Android TV
adb install -r "d:\APP MOBILE\QUANGLN TV\android-app\app\build\outputs\apk\tv\debug\app-tv-debug.apk"
```
