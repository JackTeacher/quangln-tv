# V-TV Pro Studio v3.0 — Bộ Thiết Kế Đa Cửa Sổ & Tiện Ích Android TV / Mobile

## Cách mở xem nhanh (Chạy Offline 100%)
1. Giải nén file `android_tv_pro_design_v3.zip`.
2. Nhấp đúp mở file **`index.html`** bằng trình duyệt (Chrome, Edge, Cốc Cốc, Firefox...). Không cần cài đặt server hay kết nối Internet.

## Cấu trúc thư mục
- `index.html`: Giao diện tương tác Studio v3.0 hoàn chỉnh.
- `css/styles.css`: Hệ thống thiết kế Dark Mode (Slate-950 / Slate-900 / Cyan / Indigo) + hệ thống cửa sổ nổi kéo-thả.
- `js/data.js`: Dữ liệu 18 kênh mẫu, lịch EPG, 4 bộ Preset đa cửa sổ và dữ liệu thời tiết.
- `js/player.js`: Lõi mô phỏng phát sóng trực tiếp Canvas 25fps đa ô + xuất ảnh chụp màn hình PNG thật.
- `js/app.js`: Logic điều khiển 4 chế độ thiết bị, 4 bố cục chia màn hình, 6 cửa sổ tiện ích nổi, DVR, Failover, Speedtest, PIN `1234`.
- `docs/DESIGN_SYSTEM.md` & `docs/FEATURE_MATRIX.md`: Tài liệu quy chuẩn UI/UX & ánh xạ sang Android Media3.
- `docs/compose_blueprint/`: Code khung Kotlin Jetpack Compose (`Theme.kt`, `MultiWindowState.kt`).
- `sample_data/channels.sample.json`: Mẫu schema JSON đồng bộ từ GitHub Actions.

## Các tính năng nổi bật nên thử ngay
- **Chia đa màn hình:** Bấm `1 Ô`, `2 Ô`, `1+2 Ô`, `4 Ô (2×2)` trên thanh trên cùng hoặc vào tab **Đa khung** để nạp nhanh Preset.
- **6 cửa sổ tiện ích nổi (kéo thả tự do như OS):** Bấm các biểu tượng ở nửa dưới thanh bên trái (`PiP Nổi`, `Tín hiệu`, `DVR Ghi`, `Lịch Âm`, `Ghi chú`, `Remote`).
- **Chụp ảnh PNG thật:** Bấm biểu tượng 📷 trên khung video → vào tab **Kho lưu** để xem và tải ảnh PNG về máy.
- **Test Auto-Failover:** Bấm `⚡ Test Failover` trên thanh trên cùng hoặc trên từng ô video để xem Watchdog tự chuyển nguồn dự phòng và ghi log chẩn đoán.
