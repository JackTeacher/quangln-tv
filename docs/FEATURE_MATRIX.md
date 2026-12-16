# Ma trận Tính năng & Ánh xạ kỹ thuật Android (Media3 + Jetpack Compose)

| Nhóm tính năng | Tính năng trong Prototype v3.0 | Thư viện / API triển khai trên Android |
| :--- | :--- | :--- |
| **Đa cửa sổ Video** | Chia 1 / 2 / 1+2 / 4 ô, chọn ô phát âm thanh (`volume = 1f / 0f`), Preset bố cục | Danh sách `List<ExoPlayer>` (1–4 instance, chỉ bật audio cho `activeSlot`), `LazyVerticalGrid` / `Row`+`Column` |
| **Cửa sổ nổi PiP** | Kéo thả cửa sổ nổi xem song song khi lướt EPG/Cài đặt | Android Native `enterPictureInPictureMode(PictureInPictureParams)` + Overlay in-app draggable `Box` |
| **Tự động dự phòng** | Auto-Failover + Watchdog Fail-Fast (2–10s) + đổi nguồn thủ công | `DefaultHttpDataSource` (timeout 4s) + Coroutine Watchdog + `Player.Listener.onPlayerError` |
| **DVR & Chụp ảnh** | Ghi hình luồng phát cục bộ, chụp khung hình PNG thật | Ghi luồng `.ts` qua OkHttp/FFmpegKit; chụp khung hình bằng `PixelCopy.request(surfaceView, ...)` |
| **EPG & Catch-up** | Lưới Timeline, Xem lại (Catch-up), Đặt nhắc lịch | Parse XMLTV bằng `XmlPullParser` + Room DB + `WorkManager` / `AlarmManager` cho thông báo nhắc |
| **Tiện ích nổi** | Giám sát Bitrate/Ping, Speedtest, Lịch Âm & Thời tiết, Ghi chú, Remote D-Pad | `Player.Listener` + `AnalyticsListener` (Media3) + `KeyEvent` D-Pad cho Android TV |
| **Bảo mật & Cá nhân** | Khóa trẻ em PIN, Nghe nền Audio-Only, Hẹn giờ tắt, Nhập M3U8 kèm Custom Headers | `DataStore`, `MediaSessionService` (phát nền), `TrackSelectionParameters.setTrackTypeDisabled(TRACK_TYPE_VIDEO, true)` |
