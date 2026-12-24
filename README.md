# QUANGLN TV (`v4.2.25.1`) — Ứng dụng IPTV, Bóng đá & Kho Phim VOD cho Android TV & Mobile

[![Release APK](https://img.shields.io/github/v/release/JackTeacher/quangln-tv?label=Release&color=06B6D4)](https://github.com/JackTeacher/quangln-tv/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9335)-3DDC84?logo=android&logoColor=white)](https://github.com/JackTeacher/quangln-tv/releases/latest)
[![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-1.5.1-8B5CF6)](https://developer.android.com/media/media3)
[![Kotlin](https://img.shields.io/badge/Kotlin%20%2B%20Compose-Material%203%20%26%20TV-7F52FF)](https://developer.android.com/jetpack/compose)

**QUANGLN TV** (`com.quangln.tv`, tác giả **Lương Ngọc Quảng**) là ứng dụng xem truyền hình trực tuyến IPTV, trung tâm bóng đá, và kho phim VOD dành riêng cho **Android Mobile / Tablet** (`mobile`) và **Android TV / TV Box** (`tv`).

- **Tải bản cài đặt APK mới nhất (TV & Mobile)**: [GitHub Releases](https://github.com/JackTeacher/quangln-tv/releases/latest)
- **Lịch sử nâng cấp đầy đủ (`v3.0.0` → `v4.2.25.1`)**: [CHANGELOG.md](CHANGELOG.md)
- **Kiểm tra phiên bản OTA (`version.json`)**: https://jackteacher.github.io/quangln-tv/version.json
- **Kho nguồn mẫu VOD (`vod_repo_sample.json`)**: https://jackteacher.github.io/quangln-tv/vod_repo_sample.json
- **Danh sách kênh đồng bộ (`channels.json`)**: https://jackteacher.github.io/quangln-tv/channels.json

---

## 1. Tính năng nổi bật

### Truyền hình trực tuyến IPTV (1.155 kênh)
- **Kho kênh phong phú**: `1,155` kênh (`1,465` luồng) tích hợp sẵn trong [`channels_seed.json`](android-app/app/src/main/assets/channels_seed.json) gồm đầy đủ `13` kênh **VTV**, `50` kênh **Địa phương** các tỉnh thành, **HTV**, **Thể thao** (bao gồm `2` kênh Pickleball 24/7), **Phim truyện**, **Phim bộ**, **Tin tức**, **Thiếu nhi**, **Khoa học**, **Quốc tế**, cùng nhóm **Giải trí 16+** (tự động ẩn trong hồ sơ Trẻ em).
- **Logo & nhận diện rõ nét**: Hỗ trợ tải và cache SVG/PNG (`Coil`), tự tạo huy hiệu viết tắt theo màu thương hiệu khi thiếu logo.
- **Mở rộng nguồn linh hoạt**: Hỗ trợ nhập thêm playlist `M3U / M3U8` từ URL, tự thêm kênh cá nhân (tên, nhóm, URL, `Referer`, `User-Agent`, tag ISP), đồng bộ từ CDN / GitHub Pages, quét kiểm tra kênh sống (`Channel Health`) và tự đẩy kênh lỗi xuống cuối danh sách.
- **Vietsub Live TV Hybrid 2 Tầng cho kênh nước ngoài**: Tự động ưu tiên bắt phụ đề gốc `CEA-608/WebVTT` (`0đ`) qua `Media3 onCues`, và tự chuyển sang trích xuất PCM nội bộ từ `ExoPlayer AudioProcessor` + **Adaptive VAD** gửi tới **Gemini Flash Audio**, **Groq Whisper Turbo** hoặc **Server PC/NAS LAN Whisper** (`pipeline/live_whisper_server.py`) khi kênh chỉ có tiếng; hỗ trợ song ngữ, tự bật trên kênh Quốc tế, Thuyết minh trực tiếp và đồng bộ API Key Mobile → Android TV.

### Lõi phát Media3 ExoPlayer, Smart Multi-ISP & GPU Upscaler
- **Media3 ExoPlayer 1.5.1 + Fail-Fast Auto-Failover**: Hỗ trợ `HLS`, `MPEG-TS`, `MP4 / MKV / WebM` và dự phòng `YouTube Live` (`androidyoutubeplayer`). Tự động chuyển sang nguồn dự phòng theo thời gian timeout tùy chỉnh (`2s–10s`) khi luồng lỗi hoặc đứng hình.
- **Smart Multi-ISP Router**: Nhận diện loại mạng (`Wi-Fi`, `5G/Cellular`, `VPN`, `VNPT`, `FPT`, `Viettel`), tối ưu thứ tự chọn nguồn, bật chế độ tiết kiệm dữ liệu trên 5G và tự khớp tần số quét `50Hz / 100Hz` cho luồng thể thao/thời sự 50fps.
- **GPU Video Upscaler (OpenGL ES 3.0 — `Media3 GlEffect`)**: Hỗ trợ 5 chế độ: `Tự động` (chấm điểm màn hình 4K/1080p, RAM, nhiệt độ thiết bị), `Tắt`, `Tăng nét CAS`, `FSR 1080p (EASU + RCAS)` và `FSR 4K`, kèm thanh chỉnh độ sắc nét `20%–100%` và cơ chế tự hạ mức nếu rớt khung hình.
- **Tiện ích khi xem**: Đa màn hình **Multi-View** (`1 Ô`, `2 Ô`, `1+2 Ô`, `4 Ô 2×2` trên Mobile với 4 bộ Preset), **Picture-in-Picture (PiP)**, **Chỉ nghe âm thanh (Audio-Only)**, **Ghi hình DVR cục bộ**, **Chụp ảnh màn hình PNG**, tùy chỉnh **Tỷ lệ khung hình** (`Vừa màn`, `Phóng kín`, `Zoom 16:9`, `4:3`) và **Giới hạn độ phân giải** theo từng kênh.

### Kho Phim VOD Đa Nguồn API, Giao diện TV360/FPT Play & Bảo Mật 6 Chữ Số
- **Tab `Phim` riêng trên Mobile & Trang chi tiết hiện đại**: Hỗ trợ giao diện Mobile 6 tab (`Trang chủ`, `TV`, `Phim`, `Yêu thích`, `Tiện ích`, `Cài đặt`) với Hero Banner Carousel, dải **Phim đề xuất**, lưới poster `3` cột (`5` cột trên Tablet) và trang chi tiết chia server/tập phim, tóm tắt, phim liên quan.
- **Đa nguồn phim chuẩn hóa, Phân nhóm, Nhập Repo JSON & Stremio HTTP Addon**: Hỗ trợ tự nhận diện API (**MacCMS**, **KKPhim / OPhim**, **NguonC**, **Stremio `manifest.json`** phát HTTP trực tiếp), phân **6 nhóm nguồn** (`Phim Vietsub`, `Anime & Hoạt hình`, `TV Show & Tài liệu`, `Stremio Addon`, `MacCMS / Tổng hợp`, `18+` tự ẩn trong Hồ sơ Trẻ em), bộ nhập hàng loạt **`vod_repo.json`** kèm xem trước & cập nhật Repo 1 chạm, thư viện nguồn mẫu, đo Ping, sắp xếp ưu tiên & **Auto-Failover**, tìm kiếm gộp đa nguồn, **quét mã QR Mobile ↔ Android TV** qua Wi-Fi LAN, cùng **bộ tự động Việt hóa 2 tầng**.
- **Chọn Chất lượng VOD tối đa mặc định & Tăng nét GPU**: VOD mặc định mở chất lượng cao nhất trên Wi-Fi/LAN và có bảng **Chất lượng & Tăng nét GPU** (`Cao nhất`/`Tự động`/`1080p`/`720p`/`480p` + `CAS`/`FSR`) ngay trong trình phát Mobile và OSD Android TV.
- **Kho Phim VOD trên Android TV (10-foot UI)**: Có khung **Hero Spotlight** đổi theo poster đang chọn, trang chi tiết toàn màn hình tách **Server** + **lưới tập 6 cột** + hàng **Phim đề xuất**, cùng nút **Tập trước / Tập sau / Chọn tập nhanh** ngay trên thanh OSD khi đang phát.
- **Phụ đề Tiếng Việt (`Auto-Vietsub`) & Thuyết minh AI Tiếng Việt**: Hỗ trợ bắt track phụ đề trong luồng, tìm phụ đề trực tuyến **OpenSubtitles** hoặc nạp tệp `.srt/.vtt` & URL rồi tự dịch cuốn chiếu sang tiếng Việt; tích hợp **Thuyết minh AI** có bộ điều khiển ngữ điệu theo dấu câu, chế độ **2 giọng đối thoại (`Nữ ↔ Nam`)**, **Smooth Audio Ducking** hạ mượt tiếng phim gốc, đa engine (**Google MP3**, **Android TTS**, **Giọng mẫu ElevenLabs** & **Server F5-TTS**).
- **Trình phát VOD linh hoạt (`ExoPlayer` + `WebView` + khung `16:9` / Xoay ngang & dọc)**:
  - Phát trực tiếp tập phim ngay trong khung **16:9** ở đầu trang chi tiết cho cả **ExoPlayer** lẫn **WebView** (kèm lưới tập phim & dải **Phim đề xuất** bên dưới), hỗ trợ nút **Xoay** dọc/ngang trực tiếp và toàn màn hình theo cảm biến xoay mà không tải lại video.
  - Trình phát nhúng **WebView** chặn tên miền quảng cáo chuyển hướng, hỗ trợ toàn màn hình HTML5 và tự bắt luồng `.m3u8` để chuyển sang **ExoPlayer** chỉ với 1 chạm.
- **Lớp khóa mật khẩu riêng 6 chữ số**:
  - Độc lập hoàn toàn với mã PIN Trẻ em 4 số; yêu cầu nhập đúng mật khẩu **6 chữ số** trước khi tải danh sách/API phim.
  - Tự động khóa lại khi khởi động lại ứng dụng, khi đổi hồ sơ hoặc khi bấm **Khóa Kho Phim ngay**.
  - Cho phép đổi mật khẩu 6 số, bật/tắt khóa và **Ẩn / Hiện nội dung 18+ trong Kho Phim VOD** (bắt buộc nhập mật khẩu 6 số để xác nhận; tự nhận diện & lọc nguồn, thể loại, nhập Repo và kết quả sau khi dịch tiếng Việt mang nội dung 18+) ngay trong Kho Phim hoặc mục Cài đặt.
- **Bộ điều khiển phát phim VOD chuyên biệt**:
  - **Lùi 10 giây** (`-10s`) / **Tua tới 10 giây** (`+10s`)
  - **Tạm dừng / Phát tiếp** & tự phát lại từ đầu khi hết phim
  - **Chỉnh tốc độ phát 6 mức**: `0.5x`, `0.75x`, `1.0x`, `1.25x`, `1.5x`, `2.0x` (tự trả về `1.0x` khi quay lại kênh TV trực tiếp)
  - Thanh kéo tua tiến trình kèm thời gian hiện tại / tổng thời lượng phim; trên TV có thanh điều khiển D-Pad và hỗ trợ tua nhanh trực tiếp bằng `◀ / ▶`.

### Trung tâm Bóng đá (Football Hub)
- Theo dõi lịch thi đấu, kết quả trực tiếp / sắp diễn ra và bảng xếp hạng của nhiều giải đấu qua ESPN Web API (`Ngoại Hạng Anh`, `Champions League`, `La Liga`, `Serie A`, `Bundesliga`, `Ligue 1`, `V.League / Đội tuyển`, v.v.), gợi ý mở nhanh kênh thể thao đang phát.

### Lịch phát sóng EPG, Lịch Âm & Thời tiết
- **EPG Đang phát & Sắp phát**: Hiển thị tiến độ chương trình hiện tại, thời gian còn lại và chương trình khung giờ kế tiếp ngay trên Hero Banner Trang chủ, Mini Drawer, Kho kênh và OSD.
- **Nhắc lịch & Hẹn giờ tắt**: Đặt nhắc giờ phát sóng (tự chuyển kênh khi đến giờ) và hẹn giờ tắt tự động (`Sleep Timer` `15p / 30p / 60p`).
- **Tiện ích Việt Nam**: Lịch Âm Việt Nam chính xác theo ngày, dự báo thời tiết tự định vị khu vực (`Open-Meteo` / GPS mạng), ghi chú nhanh, đo tốc độ mạng (`Speedtest`).

### Quản lý Đa Hồ sơ & Bảo vệ Trẻ em
- **Hồ sơ người dùng**: Tạo và chỉnh sửa hồ sơ theo 4 chế độ: **Tiêu chuẩn**, **Cao tuổi** (chữ lớn, giao diện tối giản, ưu tiên VTV & Địa phương), **Trẻ em** (chỉ mở kênh Thiếu nhi/Giáo dục, ẩn kênh `16+` & khóa nguồn VOD ngoài), và **Khách**.
- **An toàn trẻ em**: Tách riêng mã PIN cho từng hồ sơ, giới hạn thời lượng xem mỗi ngày (`Daily Quota`), thiết lập giờ đi ngủ (`Bedtime Curfew`), và khóa kênh riêng lẻ bằng PIN phụ huynh.

### Giao diện Android TV (10-foot), Điều khiển Điện thoại & OTA
- **Thiết kế Android TV chuyên dụng**: Thanh điều hướng dọc bên trái tự thu gọn/mở rộng, lưới kênh 2 khung, tìm kiếm giọng nói tiếng Việt (`vi-VN`), bấm số `0–9` trên remote chuyển kênh nhanh, **Bàn phím ảo** (có chế độ nhập URL cho nguồn API VOD).
- **Kết nối Điện thoại → TV qua Wi-Fi (`LAN Companion`)**: Quét **mã QR** hoặc dò TV trên mạng LAN để dùng điện thoại làm điều khiển từ xa (D-Pad, bàn phím, chuyển kênh), **Cast (phát) kênh đang xem từ điện thoại lên TV**, và đồng bộ danh sách Yêu thích / Hồ sơ / PIN.
- **Cập nhật OTA trực tiếp trong app**: Kiểm tra phiên bản mới từ GitHub Pages (`version.json`), tải file `.apk` ngay trong ứng dụng với thanh tiến trình `%` và tự mở trình cài đặt gói qua `FileProvider` (`REQUEST_INSTALL_PACKAGES`).

---

## 2. Mật khẩu mặc định & Điều khiển Remote Android TV

### Mật khẩu mặc định
| Mục bảo mật | Độ dài | Mặc định | Nơi thay đổi |
| :--- | :---: | :---: | :--- |
| **PIN Phụ huynh / Khóa Trẻ em** | 4 số | `1234` | Mobile: **Cài đặt → Bảo vệ Khóa Trẻ em (PIN)** |
| **Mật khẩu Kho Phim VOD** | 6 số | `000000` | TV/Mobile: **Cài đặt → Bảo mật Kho Phim VOD** hoặc **Khóa / MK** trong Kho Phim |

### Phím tắt Remote Android TV
- **Khi xem Truyền hình trực tiếp (Live TV)**:
  - `▲ / ▼` hoặc `CH+ / CH-`: Chuyển kênh trước / sau
  - `◀ / OK`: Mở bảng chọn kênh nhanh (**Mini Drawer**)
  - `▶`: Mở thanh công cụ nhanh (**Bottom Action Bar**)
  - `0 – 9`: Nhập số thứ tự kênh để chuyển nhanh
  - `MENU` / `M`: Mở Cài đặt nhanh
  - `INFO` / `I`: Bật/tắt bảng thông số kỹ thuật (**Stats for Nerds**)
  - `MIC` / `SEARCH`: Tìm kênh bằng giọng nói (`vi-VN`)
  - `BACK`: Quay về Trang chủ
- **Khi phát phim Kho Phim VOD**:
  - `◀ / ▶`: Lùi 10 giây / Tua tới 10 giây (khi thanh điều khiển đang ẩn) hoặc di chuyển giữa các nút `-10s`, `Tạm dừng/Tiếp tục`, `+10s`, `Tốc độ`, `Kho Phim`
  - `OK` / `Play-Pause`: Tạm dừng / Tiếp tục phát (hoặc hiện thanh điều khiển)
  - `▲ / ▼`: Hiện (hoặc `▲` để ẩn) thanh điều khiển VOD
  - `BACK`: Quay về Kho Phim VOD

---

## 3. Cấu trúc dự án

```text
QUANGLN TV/
├── android-app/                      # Mã nguồn ứng dụng Android (Kotlin + Jetpack Compose)
│   ├── app/
│   │   ├── build.gradle.kts          # Cấu hình 2 flavors: mobile & tv (compileSdk 35, minSdk 26)
│   │   ├── proguard-rules.pro        # Quy tắc R8 giữ nguyên ViewModels & models
│   │   └── src/
│   │       ├── main/                 # Lõi dùng chung: Media3, GPU Upscaler, Router, VOD, OTA, DataStore
│   │       ├── tv/                   # Giao diện Android TV (Leanback, D-Pad overlays, VOD keyboard)
│   │       └── mobile/               # Giao diện Android Mobile & Tablet (Portrait/Landscape/PiP)
├── pipeline/                         # Script Python & cấu hình đồng bộ playlist/EPG
│   ├── build_playlist.py             # Thu thập & kiểm tra luồng kênh sống
│   └── dist/                         # Dữ liệu xuất lên GitHub Pages (channels.json, version.json)
├── .github/workflows/
│   ├── deploy-pages.yml              # Tự động cập nhật GitHub Pages khi push lên main
│   ├── update-channels.yml           # Tự động cập nhật channels.json lên GitHub Pages mỗi 4 giờ
│   └── release-apk.yml               # Tự build APK Mobile/TV Release, tạo Release & cập nhật Pages OTA
├── CHANGELOG.md                      # Lịch sử nâng cấp đầy đủ từ v3.0.0 đến v4.2.6
├── README.md                         # Tài liệu tổng quan dự án & hướng dẫn OTA
├── docs/                             # Tài liệu thiết kế hệ thống & Jetpack Compose blueprint
└── index.html                        # Bản xem trước Studio Web tương tác (offline HTML/CSS/JS)
```

---

## 4. Hướng dẫn tự Build & Phát hành OTA qua GitHub

### Yêu cầu môi trường cục bộ
- **JDK 21**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`)

### Lệnh build APK cục bộ (Windows PowerShell)
```powershell
cd android-app
.\gradlew.bat assembleMobileDebug assembleTvDebug assembleMobileRelease assembleTvRelease lintMobileDebug lintTvDebug --max-workers=2 --console=plain
```
Các file APK xuất ra nằm tại `android-app/app/build/outputs/apk/{mobile|tv}/{debug|release}/`.

### Phát hành bản cập nhật mới lên GitHub OTA
1. Tăng `versionCode` và `versionName` trong `android-app/app/build.gradle.kts`.
2. *(Khuyên dùng)* Cấu hình 4 Secrets trong **Settings → Secrets and variables → Actions** để mọi bản Release dùng chung một chữ ký cố định (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
3. Bật **Settings → Pages → Source: GitHub Actions**.
4. Commit thay đổi, gắn tag theo định dạng `v*` và đẩy lên GitHub:
   ```powershell
   git tag v4.2.7
   git push origin v4.2.7
   ```
   Workflow [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) sẽ tự động build 2 file APK Release, đính kèm vào **GitHub Releases**, và cập nhật `version.json` trên **GitHub Pages** để các thiết bị TV/Mobile kiểm tra và cài đặt OTA ngay trong ứng dụng.
