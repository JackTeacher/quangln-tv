# Lịch sử phiên bản — QUANGLN TV (`v3.0.0` → `v4.4.0`)

Tài liệu tổng hợp toàn bộ quá trình phát triển và nâng cấp của ứng dụng **QUANGLN TV** (`com.quangln.tv` — Tác giả: **Lương Ngọc Quảng**) cho **Android Mobile / Tablet** và **Android TV / TV Box**, từ phiên bản Android đầu tiên (`v3.0.0`) đến phiên bản hiện tại (`v4.4.0`).

---

## Tóm tắt các mốc phiên bản

| Phiên bản | `versionCode` | Điểm nhấn chính |
| :--- | :---: | :--- |
| **`v4.4.0`** *(Hiện tại)* | `39` | **Bản nâng cấp lớn Chặng 1 + 2 (100% Miễn phí) & Sửa phát `Live Cam` / `Direct MP4`**: **DNS Bảo mật DoH** (`Cloudflare 1.1.1.1` / `Google 8.8.8.8` tùy chọn), **Xem tiếp (Continue Watching)** & **Tự chuyển tập 5 giây (Up Next)** trên Mobile/TV, tái cấu trúc **`VodSourceDriver` + `VodSocialFeedState`**, **Đồng bộ Đám mây E2EE miễn phí** (Cloudflare Workers + D1, `AES-256-GCM`) kèm **Quét QR đăng nhập TV** (`ECDH P-256`), giải mã HLS Mouflon v1/v2 trực tiếp cho `Live Cam` & khắc phục nhiễm cache WebView + Bunny Shield cho `Direct MP4`. |
| **`v4.3.3`** | `38` | **Nâng cấp toàn diện `Live Cam` & `Direct MP4` (nền tảng web Astro) Native**: sửa màn hình đen WebView `Live Cam`, luôn phát chất lượng cao nhất + fallback `Web Live`, bộ lọc động từ web (nhóm chính, 18 khu vực, tag, Chỉ HD, Ẩn phòng khóa, 4 kiểu sắp xếp) & đồng bộ tài khoản Web; tự nâng cấp `Direct MP4` khỏi WebView với 29 chuyên mục, 60 tag, bộ lọc máy chủ (sắp xếp, thời lượng, Model 4 nhóm + tìm kiếm), phát MP4 đa chất lượng (`1440p/1080p/720p…`) & đồng bộ 2 chiều Đăng ký Model. |
| **`v4.3.2`** | `37` | **Bộ lọc 4 nhóm `VideoAPI`, sửa phụ đề Vietsub Live TV đè nhau & mở rộng nguồn trực tiếp**: lọc Quốc gia phía máy chủ (`16` quốc gia, ghép AND `&tag=`), bật/tắt `4K` + `4` chế độ sắp xếp, chọn lọc `Diễn viên / Model`, `Kênh` & `Mạng lưới` (Mobile & D-Pad TV + chip lọc trực tiếp trên trang chi tiết); sửa triệt để phụ đề Vietsub Live TV đè nhau/lẫn lộn (`captionGeneration` + tách Tầng 1/2); tích hợp giao thức `Live Cam` HLS trực tiếp (fallback WebView tự động) & nâng cấp bộ đọc `Direct HLS` 3 tầng kèm tự thử lại và chặn báo xanh ảo nguồn rỗng. |
| **`v4.3.1`** | `36` | **Bản vá phát video, lồng tiếng & mở rộng nguồn trực tiếp**: sửa lỗi **`ERROR_CODE_PARSING_CONTAINER_MALFORMED`** giữa phim (tự cắt header ảnh ngụy trang MPEG-TS + tự nhảy đoạn lỗi `+6s/+12s/+20s`), **sửa triệt để thuyết minh bị ngắt cụt câu** (xả hết `AudioTrack`, hàng đợi nối câu `QUEUE_AFTER_CURRENT`, ổn định `cueKey` & `activeUtteranceId`), bổ sung 2 giao thức phát trực tiếp ExoPlayer (`VideoAPI` REST & `Direct HLS` đếm ngoặc JSON), **chặn báo xanh ảo** khi thêm nguồn HTML rỗng và sửa `CI Quality Gate` nạp lười `numpy`. |
| **`v4.3.0`** | `35` | **Bản nâng cấp lớn AI 2.0 & Hệ thống**: **Vietsub AI 0-API Studio** (7 gói ASR ONNX offline, Streaming Zipformer ~1s, từ điển `1,714` mục, MovieHash & 3 nguồn phụ đề), **Phân vai đa nhân vật ONNX (`CAM++ 27 MB`, 5 giọng/tập)**, **Dịch Neural Đa ngôn ngữ Offline (`5` gói OPUS-MT 100+ tiếng → Việt)**, **WSOLA + Ducking log-dB + SubSync 2.0 + Hardsub Blur Mask**, **Thông báo cập nhật thông minh đa phiên bản**, **Sửa phát VOD HTTP & Stremio**, **PIN ghép nối 6 số LAN Companion**, **SmartStreamRouter học theo host** & hạ đỉnh DEX `196`/`209` regs. |
| **`v4.2.26`** | `34` | **Vietsub cảm xúc giảm trễ (Phương án B)** (ẩn pill trạng thái khi không có phụ đề, cắt âm `2.4s`, dịch song song, biên dịch cảm xúc Groq/Gemini tùy chọn + nâng cấp 0-Key Unicode) và **Lồng tiếng AI ONNX 0-API (Phương án 4)** (`vi_espeak_lexicon.tsv` `19,123` mục, `15` gói / `19` giọng sạch, `AudioTrack` PCM, trạm LAN TTS cổng `8791`/`8800` + dự phòng Google/Android TTS). |
| **`v4.2.25.3`** *(Fix)* | `33` | **Bổ sung & kiểm tra sống logo cho `1,150 / 1,155` kênh IPTV (`99,6%`)** (từ `560/1,155`, thay 3 logo Love Nature lỗi, gỡ 1 URL chết, tự làm mới cache) và **chống lỗi `HTTP 429` Wikimedia** trong `QuanglnApp.kt` (giãn nhịp `150ms` + tự thử lại). |
| **`v4.2.25.2`** *(Fix)* | `32` | **Tối ưu giảm ~68% dung lượng gói APK** (giữ nguyên 100% tính năng Vietsub AI và hỗ trợ cả thiết bị 32-bit & 64-bit) bằng cách lọc `abiFilters` (`arm64-v8a`, `armeabi-v7a`) và bật nén thư viện `.so` (`useLegacyPackaging = true`). |
| **`v4.2.25.1`** *(Hotfix)* | `31` | **Hotfix sửa lỗi văng app khi khởi động trên `v4.2.24`** (`NullPointerException` trong `VietsubModelManager.computeSnapshot` do đọc `_state.value` trước khi khởi tạo xong `MutableStateFlow`), bỏ `mkdirs()` trên luồng `main`, bọc đọc tệp trong `runCatching` và bổ sung unit test hồi quy. |
| **`v4.2.24`** | `30` | **Hệ thống Vietsub AI 5 trụ cột không cần API key** (Silero VAD v5 + SenseVoice-Small Int8 ONNX, OCR Hardsub ML Kit offline, Dịch ngữ cảnh LRU 3.000 câu, Căn 2 dòng rạp phim & FFT Auto-Sync, Server LAN ASR cổng `8791`), **sửa lỗi phát WebView/nhúng & tự quay về WebView khi ExoPlayer lỗi HTTP**, và **mở rộng kho kênh IPTV từ `565` lên `1,155` kênh (`1,465` luồng)**. |
| **`v4.2.23`** | `29` | **Bổ sung xem trước video 2 tầng dạng lưới `2×3` (storyboard)** trên màn hình chi tiết Mobile & Android TV: Tầng 1 trích ảnh storyboard/poster từ HTML & script nhúng; Tầng 2 tự trích 6 khung hình nổi bật từ HLS/MP4 ngay trên thiết bị (cache LRU 40 video) kèm chạm/D-Pad để tua đúng mốc. |
| **`v4.2.22`** | `28` | **Bổ sung bộ lọc theo nền tảng website (`/website/{Site}/{page}`)** cho nguồn HTML Native trên cả Mobile và Android TV (có phân trang `loadMore`, tự gom thêm nền tảng mới khi duyệt và hỗ trợ `Back`/`Escape` bỏ lọc trên TV). |
| **`v4.2.21`** | `27` | **Sửa lỗi không tải được video khi bấm vào mục chưa theo dõi** từ danh sách kênh/người mẫu (bỏ chặn nhánh danh sách trước bộ lọc cá nhân, bổ sung stale-response guard, fallback đường dẫn & bảo vệ slug số). |
| **`v4.2.20`** | `26` | **Tải toàn bộ video của mục đang theo dõi** (tối đa 25 trang, gom nền), **phân trang lưới `16 video/trang`** (`‹ 1 2 3 4 5 ›` có cache trên Mobile & TV), **sửa mục chưa theo dõi bị hiện nhầm `✓ Đang theo dõi`** (`isFollowingPageUrl`, `figureCardsOnly`, `additive = false` khi đồng bộ lại) và **căn chỉnh cân đối thẻ `Tất cả`**. |
| **`v4.2.19`** | `25` | **Nâng cấp nguồn HTML Native toàn diện** (tìm kiếm `GET /search/<kw>`, multi-host embed, thumbnail canonical, đồng bộ tương tác & kiểm tra URL phiên WebView), **phân trang danh sách `/models`** (`Tải thêm trang N`), **tách kết quả tìm chung**, **avatar thật trên Mobile & TV** và **sửa điều hướng Back/focus D-Pad TV**. |
| **`v4.2.18`** | `24` | **Sửa quét trang theo dõi (`/followed`)** (đọc DOM trực tiếp từ WebView khi bấm `✓ Đồng bộ`, sửa `rel="next"` Laravel, fallback `/{page}` & `/model/<slug>`) và **bổ sung Tìm kiếm trực tiếp** trên cả Mobile & Android TV. |
| **`v4.2.17`** | `23` | **Feed Following trực tiếp (`loadMore` vô hạn)**, **tích lũy cộng dồn avatar (500 mục)** + nút **`+5 trang`**, **lưu bền vững URL following (`vodWebFollowingUrl`)** & **thu gọn thẻ đồng bộ lớn** trên Mobile & TV. |
| **`v4.2.16`** | `22` | **Lưới Poster HTML Native (Hướng 3)**, **Đã theo dõi 2 chế độ** (cục bộ qua QR LAN & đồng bộ tài khoản Web qua phiên WebView `CookieManager`), **xác minh HTTP 403 trung thực** & sửa chặn nhầm host quảng cáo. |
| **`v4.2.15`** | `21` | **Làm lại cụm `Nguồn API khác` & `Luồng phát (N)`**, **tự động chuyển luồng tức thì khi lỗi**, **sửa bottom-nav che Quét QR & Trung tâm nguồn**, **đánh dấu nguồn 18+ thủ công**, và **tích hợp nguồn WebView/SPA trên 1 lõi duy nhất**. |
| **`v4.2.14`** | `20` | **Cinematic Glass VOD + Bộ lọc Quốc gia & Combobox Năm**, **Phim Yêu thích VOD** đồng bộ, **Tìm kiếm song ngữ** + danh mục lọc mở rộng (tuân thủ bộ lọc 18+), **Stremio Mức 1+2**, **Vietsub Âm thanh AI Hybrid 3 lớp (PP4)**, **WordPress REST (`WP_REST`)** & nâng cấp WebView Sniffer/Ad-Blocker. |
| **`v4.2.13`** | `19` | **Ẩn / Hiện nội dung 18+ trong Kho Phim VOD** xác nhận bằng mật khẩu 6 số ở Cài đặt Mobile & TV; tự phát hiện & lọc 18+ khi quét nguồn, nhập Repo và sau khi dịch tiếng Việt. |
| **`v4.2.12`** | `18` | **Vietsub Live TV Hybrid 2 Tầng (Hướng 4)** cho kênh quốc tế (`Media3 onCues` + `LiveAudioTapProcessor` VAD → Gemini / Groq / Server PC LAN Whisper + Thuyết minh Live) & sửa gọn tiêu đề Trung tâm nguồn Mobile. |
| **`v4.2.11`** | `17` | **Phân nhóm nguồn VOD (6 nhóm)** + bộ nhập **Kho nguồn thuần HTTP JSON (`vod_repo.json`)** + hỗ trợ **Stremio HTTP Addon (`manifest.json`)** + **8 sửa lỗi giao diện Mobile & Android TV**. |
| **`v4.2.10`** *(Hotfix)* | `16` | Sửa lỗi văng ứng dụng ngay khi khởi động trên `v4.2.9` (`PatternSyntaxException` trên engine Regex ICU của Android) và gia cố trình xem nhật ký lỗi khi mở app. |
| **`v4.2.9`** | `15` | Bổ sung **Phụ đề Tiếng Việt (Auto-Vietsub)** & **Thuyết minh Tiếng Việt AI** (ngữ điệu cảm xúc, 2 giọng đối thoại, hạ mượt tiếng phim gốc, hỗ trợ Giọng mẫu ElevenLabs / F5-TTS); nâng cấp triệt để **Việt hóa VOD** (Google GTX + tách lô thông minh + từ điển MacCMS mở rộng). |
| **`v4.2.8`** | `14` | Gỡ bỏ nguồn `Archive.org` & thêm chọn nhanh nguồn mẫu 1 chạm; đồng bộ màu sắc/icon/bố cục Kho Phim VOD; thêm máy quét mã QR bằng camera trên Mobile và sửa thẻ QR + phóng to QR trên TV. |
| **`v4.2.7`** | `13` | Mặc định chất lượng cao nhất cho VOD + bảng chọn **Chất lượng & Tăng nét GPU**; nâng cấp toàn diện **Trung tâm quản lý & chuyển nguồn API phim (P1+P2)** trên cả Mobile và TV. |
| **`v4.2.6`** | `12` | Tự động Việt hóa Kho Phim VOD 2 tầng (thể loại, quốc gia, trạng thái, nhãn tập, tên phim & tóm tắt) cho mọi nguồn API thêm vào trên cả Mobile và TV. |
| **`v4.2.5`** | `11` | Sửa triệt để lỗi kênh truyền hình phát song song với phim VOD khi chuyển từ TV sang Phim (cả Mobile và Android TV). |
| **`v4.2.4`** | `10` | Đồng bộ nâng cấp Kho Phim VOD chuẩn 10-foot lên Android TV: Hero Spotlight, trang chi tiết toàn màn hình tách Server + lưới tập 6 cột + Phim đề xuất, chuyển tập & chọn tập nhanh trên OSD. |
| **`v4.2.3`** | `9` | Tách nút **Xoay** dọc ↔ ngang ngay trong chế độ toàn màn hình (kiểu Cốc Cốc), tự nhận diện phim dọc `9:16` khi phóng toàn màn hình. |
| **`v4.2.2`** | `8` | Phát phim VOD (ExoPlayer & WebView) ngay trên trang chi tiết kèm danh sách tập & dải Phim đề xuất bên dưới; thêm nút **Xoay** dọc/ngang trực tiếp trong trình phát. |
| **`v4.2.1`** | `7` | Phát VOD trực tiếp trong khung 16:9 ở đầu trang chi tiết, không che thanh trạng thái, xoay ngang toàn màn hình mượt mà không tải lại video. |
| **`v4.2.0`** | `6` | Tab **Phim** riêng trên Mobile (UI kiểu TV360 / FPT Play), chuẩn bị & ký APK bằng Release Keystore cố định (`quangln_release`). |
| **`v4.1.0`** | `5` | Kho Phim VOD đa nguồn API (`Archive.org`, `MacCMS`, `KKPhim/OPhim`, `NguonC`), khóa riêng 6 số, phát WebView/ExoPlayer, OTA GitHub & sửa lỗi `VerifyError`. |
| **`v4.0.0`** | `4` | GPU Video Upscaler, 565+ kênh (đủ 13 VTV, 16+, Pickleball), Đa Hồ sơ & PIN riêng, giao diện TV dọc + EPG, Trung tâm Bóng đá, Lịch + Thời tiết, Cast Mobile → TV. |
| **`v3.0.0`** *(Bản đầu tiên)* | `1` | Phiên bản Android đầu tiên (kế thừa từ nguyên mẫu `V-TV Pro Studio v3.0`), lõi Media3 ExoPlayer 1.5.1, Smart Multi-ISP & 50fps Router, 329 kênh, 5 tab Mobile & Android TV 10-foot UI. |

---

## Chi tiết nâng cấp theo từng phiên bản

### `v4.4.0` (`versionCode = 39`) — DNS Bảo mật DoH, Xem tiếp & Up Next, `VodSourceDriver`, Đồng bộ Đám mây E2EE & Vá phát trực tiếp
- **DNS Bảo mật (DoH 100% miễn phí — `SecureDohDns.kt`)**:
  - Bổ sung `4` chế độ trong Cài đặt Mobile & Android TV (`Hệ thống`, `Tự động`, `Cloudflare 1.1.1.1`, `Google 8.8.8.8`), truy vấn JSON DNS qua IP bootstrap tránh đệ quy, cache RAM theo TTL (`30–600s`), tự bỏ qua IP LAN/localhost và fallback hệ thống khi lỗi mạng.
  - Áp dụng đồng bộ cho lõi phát Media3, kho phim VOD và trình tải logo kênh; hỗ trợ đồng bộ tùy chọn DoH qua LAN Companion & Cloud Sync.
- **Tiến độ "Xem tiếp" (Continue Watching) & Tự chuyển tập 5 giây (`VodWatchProgress.kt`, `VodContinueWatchingComponents.kt`)**:
  - Tự lưu mốc thời gian mỗi `5s` theo từng `UserProfile` (bỏ qua `< 15s`, tự xóa khi xem `>= 93%`, giới hạn `30` mục, bỏ qua hồ sơ Khách & phòng `Live Cam`).
  - Dải thẻ **Xem tiếp** kèm thanh tiến độ và nút xóa nhanh trên cả Mobile & Android TV; bấm mở lại tự động nhảy đúng tập & đúng giây (`playChannelAtPosition` / `resumePositionMs`).
  - Đếm ngược **`Tập tiếp theo` (`5 → 0`)** ở `<= 10s` cuối tập hoặc khi kết thúc phim bộ trên cả Mobile & TV (tự bỏ qua mirror chất lượng / `WebView (Dự phòng)`).
- **Tái cấu trúc kiến trúc `VodSourceDriver` & hạ thanh ghi DEX**:
  - Gom `5` driver Native về `VodDriverRegistry` (`VodSourceDriver.kt`) để mở rộng nguồn mới gọn nhẹ, nhất quán.
  - Gom `28` trường social/following/model-search trên `VodUiState` thành `VodSocialFeedState` (giữ nguyên toàn bộ getter tương thích UI), đẩy `VodUiState.<init>` & `.copy` khỏi nhóm đỉnh thanh ghi DEX.
- **Đồng bộ Đám mây E2EE & Quét QR đăng nhập TV (100% Miễn phí — `CloudSyncEngine.kt`, `cloud-sync-worker/`)**:
  - Triển khai backend Zero-Knowledge trên **Cloudflare Workers Free + D1 Free** (không phát sinh chi phí, lưu dữ liệu mã hóa hoàn toàn).
  - Bảo mật đầu-cuối bằng `PBKDF2-HMAC-SHA256` (100.000 vòng) tách khóa xác thực & khóa mã hóa `AES-256-GCM`; **Quét QR đăng nhập TV** dùng trao đổi khóa tạm thời `ECDH P-256` (mã 6 ký tự dùng 1 lần, hết hạn sau `5` phút, không cần gõ mật khẩu trên remote TV).
  - Merge thông minh xuyên Internet: hồ sơ, kênh yêu thích, nguồn VOD, kho repo, lịch sử **Xem tiếp**, danh sách theo dõi và cài đặt DoH.
- **Vá triệt để phát trực tiếp `Live Cam` & `Direct MP4`**:
  - **`Live Cam`**: bổ sung bộ giải mã HLS **Mouflon v1/v2** 3 tầng khóa (tích hợp sẵn, tự cập nhật cộng đồng & trích xuất động từ JS), nối giải mã thời gian thực trong `OkHttpMediaDataSource.kt`, chặn clip quảng cáo mồi `00:12`, và củng cố bộ bắt link WebView (loại bỏ phân đoạn `.mp4` mồi, bỏ tham số LL-HLS).
  - **`Direct MP4`**: ưu tiên nhận diện giao thức Native trước `protocolCache` (hết lỗi báo chấm xanh `1ms` không ra dữ liệu khi đang bật công tắc WebView), đồng bộ UA/Cookie + lưu `Set-Cookie`, xử lý phiên **Bunny Shield** bằng luồng xác minh WebView trực tiếp, bổ sung `24` tag dự phòng & hỗ trợ `/male-models/`.
- **Kiểm thử**: thêm `Stage1And2FeaturesTest.kt` và `6` bài test mới cho giải mã HLS & nhận diện Native/Bunny Shield → tổng **`84/84` unit test PASS**.

### `v4.3.3` (`versionCode = 38`) — Nâng cấp `Live Cam` & `Direct MP4` (Astro Native)
- **Nguồn `Live Cam` (sửa lỗi phát WebView, chất lượng cao nhất, bộ lọc động & đồng bộ tài khoản Web)**:
  - Khắc phục lỗi màn hình đen WebView (`isSameTargetSiteFamily` giữ nguyên chặn quảng cáo trên các trang phim khác nhưng không tự chặn CDN/tài nguyên hợp lệ của chính nguồn `Live Cam`).
  - Luôn ưu tiên **chất lượng cao nhất**: lọc bỏ luồng mờ, sắp xếp biến thể HLS giảm dần theo độ phân giải/bitrate, khóa bitrate cao nhất trên ExoPlayer cho luồng `Live Cam`, và tự động fallback sang `Web Live` khi gặp luồng quảng cáo hoặc mã hóa.
  - Bổ sung **bộ lọc danh mục động lấy trực tiếp từ trang web**: nhóm chính, `18` quốc gia/khu vực, thẻ tag, bật/tắt **`Chỉ HD`**, **`Ẩn phòng khóa`** và `4` kiểu sắp xếp (trên cả Mobile & Android TV D-Pad).
  - Bổ sung **đồng bộ Model yêu thích từ tài khoản Web** (phiên đăng nhập `CookieManager`, đọc JSON/trạng thái SSR/DOM) và tab `Đã theo dõi` ưu tiên phòng đang `LIVE` lên đầu.
- **Nguồn `Direct MP4` (nền tảng web Astro) nâng cấp sang Native**:
  - Tự động nâng cấp khỏi chế độ WebView sang giao thức phát Native tốc độ cao, tuân thủ bộ lọc nội dung 18+.
  - Tải đầy đủ **`29` chuyên mục** (kèm số lượng video) và **`60` thẻ tag phổ biến**, hỗ trợ bộ lọc phía máy chủ (`3` kiểu sắp xếp, `4` mốc thời lượng, danh bạ `Model` `4` nhóm + tìm kiếm theo tên, lọc theo tag và phân trang thật).
  - Phát **MP4 trực tiếp đa chất lượng** (`4K/1440p/1080p/720p/480p/360p`, ưu tiên độ phân giải cao nhất, giữ `WebView (Dự phòng)` cuối cùng) kèm storyboard timeline, danh sách tag và video liên quan.
  - **Đồng bộ tài khoản & tương tác 2 chiều**: đồng bộ Model đã đăng ký, video mới, Playlist/Yêu thích và hỗ trợ Đăng ký/Hủy đăng ký Model trực tiếp từ ứng dụng.
- **Tối ưu & kiểm thử**: tách các thành phần bộ lọc/tài khoản trên Android TV giúp hạ đỉnh thanh ghi DEX TV từ `227` → `213` regs (`< 235`); bổ sung `9` unit test mới (`DirectSourcesAdapterTest: 17`) → tổng **`74/74` unit test PASS**.

### `v4.3.2` (`versionCode = 37`) — Bộ lọc 4 nhóm `VideoAPI`, sửa phụ đề Vietsub Live TV đè nhau & giao thức `Live Cam`
- **Bộ lọc nâng cao 4 nhóm cho nguồn `VideoAPI` (Mobile & Android TV)**:
  - Lọc **Quốc gia phía máy chủ** (`16` quốc gia, ghép chuẩn AND `&tag=thể-loại,quốc-gia,4k` không làm lệch số trang).
  - Bật/tắt nhanh chất lượng **`4K`** kèm **`4` chế độ sắp xếp** (`Mới nhất`, `Xem nhiều nhất`, `Đánh giá cao`, `Thời lượng dài`).
  - Bộ chọn lọc **`Diễn viên / Model`**, **`Kênh (Channel)`** và **`Mạng lưới (Network)`** kèm tìm kiếm Model trực tiếp trên Mobile (`MobileVodVideoLibraryComponents.kt`) và hộp thoại tối ưu D-Pad trên Android TV (`TvVodVideoLibraryComponents.kt`), có fallback tìm theo tên nếu máy chủ trả rỗng cho `?actor=`.
  - Hiển thị dải chip **Model / Kênh / Tag** bấm lọc trực tiếp ngay trên màn hình chi tiết phim (`MobileVodDetailScreen.kt`, `TvVodDetailOverlay.kt`).
- **Sửa triệt để lỗi phụ đề Vietsub Live TV đè nhau / lẫn lộn (`LiveTvVietsubController.kt`, `LiveTvVietsubCaptionOverlay.kt`)**:
  - Thêm bộ đếm thế hệ `captionGeneration` và `lastCommittedAtMs`, tự xóa sạch bản tạm khi chốt câu hoặc khi chuyển sang Tầng 1 (CC gốc).
  - Loại bỏ kết quả Tầng 2 (AI âm thanh) cũ trong vòng `6s` sau khi có CC gốc; chặn hiển thị bản tạm chưa dịch hoặc quá sát câu vừa chốt (`< 450ms`).
  - Không xếp chồng dòng tạm `partialVi…` dưới câu tiếng Việt đã hiển thị, rút gọn giới hạn dòng (`orig`: 1 dòng, `vi`: 2 dòng) cho màn hình gọn gàng, dễ đọc.
- **Mở rộng giao thức `Live Cam` & nâng cấp bộ tách `Direct HLS` (`VodDirectSourcesAdapter.kt`, `VodRepository.kt`)**:
  - Tích hợp giao thức `Live Cam` phát HLS trực tiếp (`4` nhóm + `8` thẻ nhanh, tìm kiếm ưu tiên phòng trực tiếp, `4` host CDN dự phòng), tự động fallback sang WebView khi gặp phòng khóa (`🔒`) hoặc luồng chứa thẻ quảng cáo `EXT-X-MOUFLON-ADVERT`.
  - Nâng cấp bộ tách HTML **`Direct HLS` 3 tầng** (thẻ desktop → `data-video-vkey` mobile → liên kết `view_video.php?viewkey=`, fallback `/video/get_media`) kèm Desktop UA, tự thử lại mạng `1` lần (`300ms`) cho cả `VideoAPI` & `Direct HLS`.
  - Chặn báo chấm xanh/cam ảo trong `probeSource()` đối với mọi nguồn không phải Stremio trả về `0` phim, `0` tổng và `<= 1` danh mục.
- **Kiểm thử**: bổ sung 4 unit test mới (`DirectSourcesAdapterTest: 8`, `PlaybackAndDubbingFixTest: 5`) → tổng **`65/65` unit test PASS**.

### `v4.3.1` (`versionCode = 36`) — Sửa lỗi phát container HLS, lồng tiếng trọn câu & mở rộng nguồn phát trực tiếp
- **Sửa lỗi `ERROR_CODE_PARSING_CONTAINER_MALFORMED` giữa phim (`OkHttpMediaDataSource.kt`, `TvPlayerController.kt`)**:
  - Bổ sung `VodStreamHttpUtils.findDisguisedTsOffset(...)` quét 3 byte đồng bộ MPEG-TS (`0x47` cách đều `188` byte) để tự động tách bỏ phần header ảnh giả (PNG/JPEG/GIF/BMP) ngụy trang trước phân đoạn `.ts` (không ảnh hưởng `.m3u8` hay MP4 chuẩn).
  - Dùng `DefaultHlsExtractorFactory(FLAG_ALLOW_NON_IDR_KEYFRAMES | FLAG_DETECT_ACCESS_UNITS, true)` giúp ExoPlayer chịu lỗi phân đoạn HLS tốt hơn.
  - Thêm cơ chế tự động nhảy qua đoạn lỗi container/decode khi đang xem (`+6s → +12s → +20s`, tự reset sau `25s` phát ổn định) và mở rộng `VodHttpPlaybackRecovery` khi lỗi xảy ra ngay đầu phim.
- **Sửa triệt để thuyết minh bị ngắt cụt câu trên cả VOD & Live TV (`VodDubbingEngine.kt`, `VodSubtitleController.kt`)**:
  - Tăng bộ đệm `AudioTrack` (`MODE_STREAM`), gọi `track.stop()` để xả hết các mẫu âm thanh còn lại và chờ `playbackHeadPosition` chạy tới cuối PCM (+ đuôi `60ms`) trước khi giải phóng tài nguyên.
  - Bổ sung `decideHandover(...)` cùng hàng đợi hoàn tất câu mượt mà (`QUEUE_AFTER_CURRENT`) và khử trùng lặp cả theo `cueKey` lẫn văn bản chuẩn hóa (kể cả câu vừa đọc xong `< 2.5s`), giữ nguyên ducking giữa các câu nối tiếp và tự co WSOLA theo thời gian chờ.
  - Ổn định `cueKey` theo mốc thời gian (`cue_${startMs / 500L}_${hash}`) ở cả Lớp 1A và Lớp 3 để việc merge/đánh số lại phụ đề không bao giờ tự ngắt câu đang đọc.
  - Kiểm tra đúng `activeUtteranceId` trong `UtteranceProgressListener` của Android TTS và nâng timeout phát file/TTS lên `18s` / `16s`.
- **Mở rộng nguồn phát trực tiếp ExoPlayer & chặn báo xanh ảo (`VodDirectSourcesAdapter.kt`, `VodRepository.kt`, `VodWpRestAdapter.kt`, `VodViewModel.kt`)**:
  - Hỗ trợ thêm 2 giao thức phát trực tiếp trên ExoPlayer (không cần WebView, tự tuân thủ bộ lọc 18+): **`VideoAPI` REST** (`/wp-json/video-library/v1` tự gắn `Referer`, giải mã `refresh.auto` lấy luồng MP4 trực tiếp) và **`Direct HLS`** (parse mảng JSON `mediaDefinitions` bằng bộ đếm ngoặc chính xác, ưu tiên HLS chất lượng cao nhất).
  - Sửa `VodWpRestAdapter.probeWpSite()` chỉ xác nhận hợp lệ khi `/wp-json/wp/v2/posts` thực sự có dữ liệu (`length > 0`) và chặn báo xanh ảo trong `probeSource()` đối với trang HTML rỗng `0` phim.
  - Gộp 2 giao thức mới vào luồng dịch từ khóa tìm kiếm tiếng Anh song ngữ trong `VodViewModel.kt`.
- **Sửa `CI Quality Gate`**: nạp lười `numpy` trong `pipeline/verify_onnx_contracts.py --urls-only` (commit `ceb35eb`) và thêm 9 unit test mới (`DirectSourcesAdapterTest: 5`, `PlaybackAndDubbingFixTest: 4`).

### `v4.3.0` (`versionCode = 35`) — AI Vietsub & Lồng tiếng 2.0, Dịch Đa Ngôn Ngữ Offline, Cập nhật Thông minh & Gia cố Kiến trúc
- **Vietsub AI 0-API Studio (Gói A + B + C & Kiểm chứng ONNX thật)**:
  - Mở rộng kho ASR offline lên **`7` gói ONNX** tái sử dụng `onnxruntime-android:1.20.0` (**+0 KB `.so` mới**): `SenseVoice-Small` (228 MB), `Streaming Zipformer EN` (69 MB, ~1s) & `ZH–EN` (189 MB), `Moonshine Tiny/Base EN` (118/274 MB), `Whisper Base/Small` (99 ngôn ngữ, 153/358 MB) kèm định tuyến **Single-Active-Heavy-ONNX-Session** chống OOM cho TV Box.
  - Từ điển điện ảnh **`1,714` mục** (`vietsub_cinema_glossary.tsv`), khóa ranh giới từ tiếng Anh (`lockAsciiPhrases`), tìm phụ đề song song 3 nguồn 0-API + **OpenSubtitles MovieHash** (`OSDb 64KB đầu + cuối`), giải nén `.zip` trực tiếp, Edge/Bing JWT 0-Key, hỗ trợ Dịch Ollama LAN (`/v1/translate`), và bảng **Chẩn đoán AI trực tiếp + Test nhanh AI**.
  - Kiểm chứng sống hợp đồng & suy luận thật qua `pipeline/verify_onnx_contracts.py` (**`48/48` URL HTTP 200**), khắc phục ngưỡng `tokens.txt` của `ZIPFORMER_STREAM_EN`.
- **Giai đoạn 2 — AI Vietsub & Lồng tiếng 2.0 + Dịch Neural Đa ngôn ngữ Offline**:
  - **Dịch Neural Đa ngôn ngữ Offline (`OnDeviceMarianTranslator.kt`)**: bổ sung **`5` gói OPUS-MT INT8** (`EN→VI` 101 MB, `Đa ngữ 100+ tiếng` 113 MB, `Trung` 114 MB, `Hàn` 113 MB, `Nhật` 94 MB) chạy Viterbi SentencePiece thuần Kotlin + KV-cache merged decoder; định tuyến thông minh đã kiểm chứng thực tế (tiếng Hàn bắt buộc `KO→EN→VI`, tiếng Nhật ưu tiên `Đa ngữ→EN→VI`).
  - **Phân vai đa nhân vật ONNX (`SpeakerDiarizationEngine.kt`)**: trích đặc trưng giọng **`CAM++` 192-dim (27 MB)** tái sử dụng Kaldi 80-Mel + `OnlineSpeakerCaster` gán cố định tối đa **5 giọng khác nhau/tập**, khóa giới tính và hysteresis.
  - **DSP phòng thu, SubSync 2.0 & Hardsub Blur Mask**: thêm **`AudioTimeStretcher.kt`** (WSOLA nén tối đa `1.34×` giữ nguyên cao độ + fade `12ms`), ducking **log-dB bất đối xứng** (attack `55ms` / release `280ms` + smart hold `520ms`), **Multi-Anchor Piecewise SubSync 2.0** (HLS + HTTP MP4 chống trôi FPS & cắt cảnh), và lớp **che mờ chữ cứng gốc (`NormalizedRect`)** + lọc watermark tĩnh.
- **Giao diện thông báo cập nhật thông minh (Mobile & Android TV)**:
  - Mở rộng `AppVersionInfo` / `AppVersionHistoryEntry` (tương thích ngược 100% với bản cũ) bổ sung `releasedAt`, `mobileSizeBytes`, `tvSizeBytes`, `title`, `category`, `highlights`.
  - Hiển thị trọn vẹn **lộ trình từ bản đang cài → bản mới nhất** (`vX → vY • +N phiên bản • ~MB`), chip tổng hợp chủ đề nâng cấp, danh sách từng phiên bản thu gọn/mở rộng mượt bằng chạm (Mobile) và D-Pad (Android TV), cùng tiến độ tải **`MB / MB (%)`**.
- **Sửa lỗi phát VOD HTTP, Stremio Addon, Bảo mật & Sức khỏe kiến trúc**:
  - Thêm `OkHttpMediaDataSource.kt` (`WebViewCookieJar` theo domain, Chrome 131 UA, `skipFully` ngắt được) riêng cho luồng `vod_`, tự động fallback WebView khi ExoPlayer lỗi HTTP; nâng cấp `VodStremioHelper.kt` & nút CTA `Cấu hình Addon`.
  - Siết bảo mật **LAN Companion** bằng **mã PIN ghép nối 6 số** (`X-Quangln-Pin` / `Bearer` / QR `?pin=`, xác thực hằng thời gian `MessageDigest.isEqual`); bổ sung token phiên cho `MobileLanAsrServer` & khóa/giới hạn dung lượng cho script Python.
  - `SmartStreamRouter.kt` tự học độ tin cậy cấp **host** (trọng số lỗi HTTP `403`/`429`/`503`, hồi phục hàm mũ 10 phút); hạ đỉnh thanh ghi DEX xuống **`196` regs (Mobile) / `209` regs (TV)**, thêm `pipeline/check_dex_registers.py` và workflow CI Quality Gate tự động (`48+` unit test).

### `v4.2.26` (`versionCode = 34`) — Vietsub cảm xúc giảm trễ (Phương án B) & Lồng tiếng ONNX 0-API 19 giọng (Phương án 4)
- **Phương án B — Ẩn pill trạng thái khi không có phụ đề, giảm độ trễ & biên dịch cảm xúc điện ảnh**:
  - **Giao diện sạch khi im lặng (`MobileLiveScreen.kt`, `TvRootScreen.kt`, `LiveTvVietsubCaptionOverlay.kt`)**: gắn `showStatusPill` vào trạng thái hiện HUD/OSD (`showVideoHud` / `showChannelOsd`) để không che hình khi không có phụ đề; cảnh báo tạm thời (`WAITING_CONFIG`/lỗi) tự ẩn sau `4_000L` ms khi HUD/OSD đang ẩn.
  - **Giảm độ trễ đường ống âm thanh (`LiveTvVietsubModels.kt`, `LiveAudioTapProcessor.kt`, `SenseVoiceOnnxEngine.kt`, `LiveAudioAsrClient.kt`, `LiveTvVietsubController.kt`)**: mặc định `chunkMaxSeconds = 2.4f` (thanh trượt `1.6f..4.5f`), rút ngắn `PRE_ROLL_FRAMES = 10`, `OVERLAP_TAIL_SAMPLES = 1_920`, `MIN_SPEECH_TO_FLUSH_MS = 640L`, `ENDPOINT_SILENCE_MS = 260L`, `MIN_EMIT_WAV_MS = 480L`, thêm `findBestEnergyValleySplit(...)` cắt tại thung lũng năng lượng; tách hàng đợi dịch song song (`translateQueue` + `tier2TranslateJob`); bỏ tăng âm vocal kép (`alreadyVocalEnhanced`) và bỏ tính cao độ YIN F0 khi tắt lồng tiếng (`computeAcousticPitch`/`needAcousticPitch`); rút ngắn thời gian giữ câu cũ khi im lặng từ `7_500L` → `5_500L` ms.
  - **Biên dịch cảm xúc điện ảnh hybrid (`SubtitleContextTranslator.kt`, `VodSubtitleController.kt`)**: thêm `SubtitleLlmCredentials`, tầng 1A `tryLlmEmotionalBatch` gọi Groq (`llama-3.3-70b-versatile` → `llama-3.1-8b-instant`) hoặc Gemini (`gemini-2.5-flash-lite` → `gemini-2.0-flash`) text-only tùy chọn với timeout nhanh (`4s`/`8s`) và cooldown `30s`; hỗ trợ batch `1` câu khi có `contextLines` cuốn chiếu (`3` câu gần nhất); nâng cấp `polishWithEmotionAndGenre(...)` & `parseNumberedBatchOutput(...)`; sửa toàn bộ regex ranh giới từ tiếng Việt từ `\b` sang Unicode `(?<!\p{L})...(?!\p{L})`.
  - **Điều khiển Mobile & Android TV (`MobileLiveVietsubModal.kt`, `TvLiveVietsubOverlay.kt`)**: bổ sung công tắc **"Biên dịch cảm xúc điện ảnh (LLM)"**, thẻ nhập khóa Groq/Gemini tùy chọn (`OnDeviceLlmKeyCard`), và nút D-Pad tương ứng trên TV.
- **Phương án 4 — Lồng tiếng AI ONNX 0-API trên thiết bị (`1 + 2 + 3 + Google/Android TTS`)**:
  - **Từ điển phát âm & chuẩn hóa tiếng Việt (`assets/vi_espeak_lexicon.tsv`, `VietnameseTextNormalizer.kt`)**: tích hợp `19,123` mục phát âm `espeak-ng: vi` (`308.5 KB` gốc, **`106.1 KB` nén** trong APK), chuẩn hóa số/thập phân/giờ/ngày/%/tiền tệ/viết tắt, tra cứu O(1) kèm fallback G2P và tách mệnh đề tự nhiên.
  - **Kho 15 gói / 19 giọng sạch & động cơ Piper ONNX (`DubbingVoiceCatalog.kt`, `DubbingVoiceManager.kt`, `VietnamesePiperTtsEngine.kt`)**: tái sử dụng `onnxruntime-android:1.20.0` (+`0 MB` `.so`); gồm gói đa nhân vật 5 giọng (`cake_5voices` 73.5 MB), 3 giọng trầm kể chuyện (`vn_tramvang`, `vn_altotram`, `vn_diemdam`), 6 giọng thuyết minh phim và 5 giọng hài hước sôi nổi (không giả danh người nổi tiếng); tải theo yêu cầu HTTP Range an toàn NPE; đạo diễn cảm xúc & Auto-Fit (`[noise_scale, length_scale, noise_w]`), phân vai thông minh nam/nữ/dẫn chuyện, soft limiter `tanh`, giới hạn phiên LRU (1 RAM thấp / 2 thường), tự giải phóng sau `75s`, cache PCM LRU 12 câu & xuất WAV.
  - **Phát PCM độ trễ thấp, prefetch & Trạm LAN TTS (`ZeroApiVietsubRuntime.kt`, `VodSubtitleModels.kt`, `VodDubbingEngine.kt`, `VodSubtitleController.kt`, `LiveTvVietsubController.kt`, `MobileLanAsrServer.kt`, `pipeline/lan_dubbing_server.py`)**: thêm `VodVoiceEngine.ON_DEVICE_ONNX` lên đầu; phát trực tiếp PCM 16-bit bằng `AudioTrack`, prefetch trước 2 câu trên VOD, dự phòng mượt Google MP3 → Android TTS; mở rộng `MobileLanAsrServer` thêm `POST /v1/audio/speech` (`audio/wav`) và cờ `"ttsReady"` trên `/health`; bổ sung script PC/NAS `pipeline/lan_dubbing_server.py` (cổng `8800`, ưu tiên VieNeu-TTS có `--ref-audio`, fallback `piper-tts`); sửa regex ranh giới từ tiếng Việt trong `VodDubbingEngine.kt` sang Unicode.
  - **Giao diện & kiểm thử (`MobileDubbingVoiceComponents.kt`, `TvDubbingVoiceComponents.kt`, `QuanglnViewModel.kt`, `ZeroApiVietsubMathTest.kt`)**: thêm mục quản lý tải/chọn giọng & nút đẩy trạm LAN TTS sang TV trên Mobile, bảng chọn D-Pad trên TV, cùng `6` unit test mới (`ZeroApiVietsubMathTest`: **`12/12` đạt**).

### `v4.2.25.3` (`versionCode = 33`) — Bổ sung 99,6% logo kênh IPTV & chống lỗi HTTP 429 Wikimedia
- **Bổ sung & kiểm tra sống HTTP 200 logo kênh (`channels_seed.json`, `pipeline/dist/channels.json`)**:
  - Đối chiếu cơ sở dữ liệu `iptv-org` và ưu tiên CDN ổn định (`i.imgur.com`, `images.pluto.tv`, `dtil.tmsimg.com`...) trước `upload.wikimedia.org`.
  - Độ phủ logo tăng từ **`560 / 1,155` (`48,5%`)** → **`1,150 / 1,155` (`99,6%`)** (thay `3` URL `Love Nature` lỗi lặp redirect 301, gắn fallback Imgur cho `FilmBox+` & `CineMaraton Plus`, gỡ `1` URL chết `elearning.ebc.edu.kh`; `5` kênh còn lại dùng huy hiệu chữ cái gọn gàng).
  - Cập nhật `updatedAt` (`2026-12-24T10:50:49Z`) để các thiết bị đã cài tự làm mới `channels_cache.json`.
- **Chống `HTTP 429` burst throttling (`QuanglnApp.kt`)**:
  - Cập nhật `User-Agent`, thêm giãn nhịp tối thiểu `150ms` giữa các request tới `*.wikimedia.org` và tự chờ `Retry-After` (`400–1500ms`) thử lại 1 lần khi gặp `429`.
- **Kiểm thử hồi quy (`ChannelsSeedIntegrityTest.kt`)**:
  - Bổ sung assertion kiểm tra tối thiểu `1,145` kênh có URL logo hợp lệ (`http://`/`https://`) và `0` kênh trỏ tới `tv.lovenature.com`.

### `v4.2.25.2` (`versionCode = 32`) — Tối ưu giảm ~68% dung lượng APK
- **Lọc kiến trúc CPU thực tế & bật nén thư viện native (`android-app/app/build.gradle.kts`)**:
  - Thêm `defaultConfig.ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a")` để loại bỏ `x86` và `x86_64` (chỉ dùng cho giả lập PC, chiếm `95.52 MB`).
  - Thêm `packaging.jniLibs.useLegacyPackaging = true` để nén toàn bộ tệp `.so` trong APK (giữ nguyên 100% tính năng Vietsub AI và hỗ trợ cả điện thoại 64-bit lẫn TV Box 32-bit/64-bit).
- **Số đo thực tế (Debug APK)**:
  - `app-mobile-debug.apk`: `200.88 MB` → **`65.08 MB`** (`-135.80 MB`, `-67.6%`; `lib/`: `169.39 MB` → `33.85 MB`).
  - `app-tv-debug.apk`: `199.51 MB` → **`63.89 MB`** (`-135.62 MB`, `-68.0%`; `lib/`: `169.25 MB` → `33.82 MB`).
  - Bản Release (R8) trên GitHub Actions dự kiến chỉ còn khoảng **~`40–45 MB`**.

### `v4.2.25.1` (`versionCode = 31`) — Hotfix sửa lỗi văng app khi khởi động trên `v4.2.24`
- **Sửa lỗi khởi tạo `VietsubModelManager.kt`**:
  - Bỏ hoàn toàn việc đọc `_state.value` bên trong `computeSnapshot(keepDownloadMeta, previous)` (trước đó `MutableStateFlow(computeSnapshot())` gọi `computeSnapshot()` khi `_state` chưa khởi tạo xong → gây `NullPointerException` trên luồng `main`).
  - Truyền `previous = null` khi khởi tạo `_state` và truyền `current` ở `refreshState()`; bọc thao tác đọc tệp/dung lượng trong `runCatching` để lỗi hệ thống tệp không thể làm văng app lúc mở.
  - Chuyển `mkdirs()` khỏi getter `rootDir`/`senseVoiceDir` sang chỉ tạo thư mục lúc tải mô hình (`downloadSingleArtifact`).
  - Tách `internal constructor(rootDirProvider, totalRamMbProvider)` (giữ nguyên `constructor(context: Context)` công khai) để kiểm thử khởi tạo trực tiếp.
- **Bổ sung unit test hồi quy (`ZeroApiVietsubMathTest.kt`)**:
  - Thêm bài test `vietsubModelManager initializes without NPE and refreshes state safely` (`6/6` đạt).

### `v4.2.24` (`versionCode = 30`) — Vietsub AI không cần API key, sửa lỗi phát nhúng & mở rộng 1.155 kênh IPTV
- **Hệ thống Vietsub AI 5 trụ cột không cần API key (`core/vietsub/*`)**:
  - **Tiền xử lý âm thanh & tải mô hình theo yêu cầu**: thêm `AudioVocalFrontend.kt` (Mid-Side center boost, Biquad bandpass `85Hz–7.4kHz`, AGC, nhận diện cao độ YIN nam/nữ) và `VietsubModelManager.kt` (tải `Silero VAD v5` ~2.1 MB & `SenseVoice-Small Int8` ~228 MB + `tokens.txt` vào `filesDir/vietsub_models`, hỗ trợ HTTP Range resume, kiểm tra RAM thấp, hủy/xóa).
  - **Nhận diện giọng nói & VAD cục bộ (ONNX)**: thêm `SileroVadEngine.kt` (streaming 512-sample cho Live TV, tách đoạn VOD look-ahead, envelope 20ms cho Auto-Sync, fallback năng lượng) và `SenseVoiceOnnxEngine.kt` (Kaldi 80-Mel Hamming Fbank → LFR `window=7, shift=6` → CMVN → ONNX CTC greedy decode, gắn nhãn cảm xúc/sự kiện/ngôn ngữ, lọc ảo giác 4 tầng `AsrHallucinationFilter`, `StreamingTranscriptStabilizer`).
  - **Server LAN ASR & chia sẻ phần cứng**: thêm `MobileLanAsrServer.kt` (HTTP cổng `8791`, `/health`, `POST /v1/audio/transcriptions` tương thích OpenAI-Whisper) giúp Android TV Box gửi âm thanh sang điện thoại cùng Wi-Fi để xử lý.
  - **Hardsub OCR offline & Dịch ngữ cảnh**: thêm `HardsubOcrEngine.kt` (cắt vùng phụ đề đáy, lọc viền sáng/tối, `16×4` block diff, ML Kit OCR đa ngôn ngữ offline, gộp trùng Levenshtein) và `SubtitleContextTranslator.kt` (cache đĩa LRU 3.000 câu, dịch theo lô ngữ cảnh cuốn chiếu, khóa thực thể + từ điển Hán-Việt, fallback ML Kit Offline Translate).
  - **Kỹ thuật phụ đề & đồng bộ chung**: thêm `SubtitleEngineering.kt` (`FftMath`, `SubtitleCinemaFormatter` căn 2 dòng cân đối kiểu rạp phim, `KotlinSubSync` FFT cross-correlation + kiểm tra trôi FPS PAL/NTSC) và `ZeroApiVietsubRuntime.kt` (1 runtime dùng chung tránh mở trùng phiên ONNX).
  - **Tích hợp Live TV, VOD, Thuyết minh & UI Mobile/TV**: bổ sung `LiveAsrEngine.ON_DEVICE_AI`, cảm xúc/giới tính giọng đọc trong `VodDubbingEngine.kt`, `MobileZeroApiVietsubComponents.kt`, `TvZeroApiVietsubComponents.kt`, ProGuard keep rules (`proguard-rules.pro`) và unit test `ZeroApiVietsubMathTest.kt` (`5/5` đạt).
- **Sửa lỗi phát WebView/Embed & tự quay về WebView khi ExoPlayer lỗi HTTP**:
  - `TvPlayerController.kt`: khử trùng HTTP header không phân biệt hoa/thường và chuyển `User-Agent` đúng chuẩn qua `.setUserAgent(...)`.
  - `VodWebPageResolver.kt`: cập nhật `MOBILE_CHROME_UA` lên `Chrome/131.0.0.0`.
  - `VodEmbedPlayerOverlay.kt`: cho phép redirect hợp lệ trong chế độ `PLAYER`, tách cờ `allowGoogleBait`, thay `window.open` giả lập an toàn, thêm `onPageStarted`/`onReceivedHttpError` (tự thử lại 1 lần không `Referer` khi HTTP `403`)/`onReceivedError` + `EmbedPageErrorOverlay` (nút **Tải lại**), sửa `mergeSniffedHeaders` không gắn nhầm `Referer` trang cha sang CDN nhúng bên thứ 3 (gắn `Origin`, `User-Agent` & cookie `CookieManager`), bổ sung `JS_PROBE_VIDEO_SRC` bắt trực tiếp `<video src>` MP4 (bỏ qua quảng cáo).
  - `MobileVodScreen.kt`, `TvVodOverlay.kt`, `TvRootScreen.kt`: tự tạm dừng ExoPlayer và quay lại WebView ngay khi luồng chuyển từ WebView báo lỗi HTTP (`exoSwitchedFromEmbedUrl` trên Mobile; `onSwitchEmbedToExoPlayer` và state fallback lưu trong `TvRootScreen` trên TV).
- **Mở rộng kho kênh IPTV tích hợp (`565` → `1,155` kênh, `1,465` luồng)**:
  - Cập nhật đồng bộ `channels_seed.json` và `pipeline/dist/channels.json` (+`590` kênh mới: `335` Phim truyện, `255` Phim bộ, `26` kênh `16+` tự ẩn với hồ sơ Trẻ em; `+20` luồng dự phòng cho kênh trùng; lọc bỏ 2 luồng `.mpd` nhưng vẫn giữ HLS; làm sạch tiền tố `#EXTVLCOPT:http-user-agent=`, sửa lỗi UA typo, gán chuẩn `hls`/`mpegts`/`auto` và phân biệt tên kênh theo quốc gia).
  - Bổ sung unit test `ChannelsSeedIntegrityTest.kt` xác minh toàn vẹn dữ liệu kênh (`0` `.mpd`, `0` URL rỗng, `0` ID trùng).

### `v4.2.23` (`versionCode = 29`) — Xem trước video 2 tầng dạng lưới `2×3` (Storyboard & Highlight Grid)
- **Động cơ xem trước 2 tầng (`VodVideoPreviewEngine.kt`, `VodModels.kt`, adapter HTML Native)**:
  - **Tầng 1 (Ảnh storyboard / poster từ nguồn nhúng)**: thêm `previewStoryboardUrl` vào `VodItem`; trích URL ảnh storyboard/poster có sẵn từ HTML và tự giải mã script đóng gói (`p,a,c,k,e,d`) thuần Kotlin để lấy ảnh xem trước tức thì khi nguồn hỗ trợ.
  - **Tầng 2 (Tự tạo lưới `2×3` trên thiết bị)**: với luồng HLS không mã hóa (tự chọn biến thể băng thông thấp nhất, tải 6 phân đoạn ngắn theo 2 lô × 3, giới hạn 2 MB/đoạn) hoặc MP4/fallback qua `MediaMetadataRetriever` HTTP range, lấy 6 mốc thời gian (`10%, 26%, 42%, 58%, 74%, 90%`), tự thử lại khi khung tối (`luma < 18`), thu nhỏ tối đa `320×180` JPEG chất lượng 78, giải phóng bộ nhớ an toàn và cache đĩa tại `cacheDir/vod_preview_grids` (tự dọn LRU giữ tối đa 40 video).
- **Điều phối state & tua đúng mốc (`TvPlayerController.kt`, `VodViewModel.kt`)**:
  - Thêm `seekToPositionMs(positionMs)` trong `TvPlayerController.kt`.
  - Thêm `detailPreview`, `detailPreviewLoading`, `loadDetailPreview(...)` kèm hủy job và reset khi chuyển nguồn/mở hoặc đóng trang chi tiết trong `VodViewModel.kt`.
- **Giao diện Mobile & Android TV**:
  - Mobile (`MobileVodDetailScreen.kt`, `MobileVodScreen.kt`): hiển thị lưới `2×3` tương tác có nhãn thời gian (chạm để phát và tua thẳng đến mốc qua `pendingSeekMs`), hoặc ảnh storyboard toàn khung (`ContentScale.Fit`) kèm nút Phát ở giữa và huy hiệu đang tạo xem trước.
  - Android TV (`TvVodDetailOverlay.kt`, `TvVodOverlay.kt`): thêm `TvVodDetailPreviewSection` hiển thị ảnh storyboard Tầng 1 rộng `200.dp` và lưới `2×3` focusable bằng D-Pad (`TvSurface` kèm nhãn thời gian rõ nét).

### `v4.2.22` (`versionCode = 28`) — Bổ sung bộ lọc theo nền tảng website cho nguồn HTML Native (Mobile & Android TV)
- **Hằng số & Route `/website/{Site}/{page}` (`VodModels.kt`, adapter HTML Native)**:
  - Thêm `VOD_LCR_WEBSITE_PREFIX` và danh sách nền tảng mặc định trong `VodModels.kt`.
  - Bổ sung nhánh lọc theo nền tảng trong `fetchList()` dùng `buildPagedUrl("$origin/website/{site}", safePage)` hỗ trợ đầy đủ phân trang `loadMore` và tự gán nhãn `siteName`/`area` nếu thẻ thiếu.
- **Quản lý state & điều phối lọc (`VodViewModel.kt`)**:
  - Thêm `activeWebsiteFilter`, `availableWebsites` (tự gom thêm nền tảng phát hiện mới từ `siteName`), `selectWebsiteFilter()` (chạm lại chip đang chọn để quay về `Tất cả`) và `clearWebsiteFilter()`.
  - Tích hợp vào `refresh()`, `loadMore()`, stale-response guard, mở khóa nhánh `/models` khi lọc theo nền tảng, và tự xóa lọc nền tảng khi chuyển danh mục/tag/mục/tìm kiếm.
- **Giao diện Mobile & Android TV**:
  - Mobile (`MobileVodScreen.kt`, component HTML Native Mobile): thêm dải chip cuộn ngang lọc theo nền tảng website và cập nhật tiêu đề lưới (`Nền tảng: <Tên>`).
  - Android TV (`TvVodOverlay.kt`, component HTML Native TV): thêm hàng nút D-Pad lọc theo nền tảng website và hỗ trợ phím `Back`/`Escape` để bỏ lọc.

### `v4.2.21` (`versionCode = 27`) — Sửa lỗi không tải được video khi bấm vào mục chưa theo dõi
- **Sửa chặn sớm trong `VodViewModel.refresh()`**:
  - Bổ sung điều kiện chỉ vào nhánh tải danh sách `/models` khi `activeModelFilter == null && activeTagFilter.isNullOrBlank()`, khắc phục lỗi bấm vào mục chưa theo dõi từ tab **Danh sách Model** bị trả về rỗng (*"Không tìm thấy phim phù hợp"*).
  - Thêm so sánh `activeModelFilter?.key`, `activeTagFilter` (và `keyword` ở `loadMore()`) trong stale-response guard để tránh đè dữ liệu khi chuyển nhanh giữa các mục.
- **Fallback đường dẫn & bảo vệ slug số trong adapter HTML Native**:
  - Nếu đường dẫn `/model/<rest>` lỗi (không phải HTTP 403) hoặc trả rỗng ở trang 1, tự thử lại bằng `GET /search/<slug>` (vẫn giữ nguyên luồng xác minh phiên khi gặp HTTP 403) và gán sẵn `modelId`/`modelSlug` cho các mục trả về.
  - Cập nhật `stripPagingFromPath()` bảo vệ đường dẫn `/model/{id}` và `/model/{id}/{slug}` (≤ 3 phân đoạn không có `/page/`) để slug kết thúc bằng số không bị cắt nhầm thành số trang.

### `v4.2.20` (`versionCode = 26`) — Lấy toàn bộ video mục theo dõi, phân trang `16/trang`, sửa `Đang theo dõi` giả & cân đối thẻ `Tất cả`
- **Bấm vào 1 mục đang theo dõi → lấy toàn bộ video**:
  - Thêm `ModelVideosPage` & `fetchModelVideosPage(...)` trong adapter HTML Native và wrapper tương ứng trong `VodRepository.kt`.
  - Cập nhật `loadFollowingFeed()` trong `VodViewModel.kt`: hiển thị ngay trang 1 và tự gom nền tối đa `25` trang cũ (chống trùng `id`, lặp `htmlHash`, hủy job khi đổi mục/nguồn).
- **Phân trang lưới theo trang (`16 video / trang`) thay cho nút `Tải thêm trang 2`**:
  - Thêm `FOLLOWING_GRID_PAGE_SIZE = 16`, cache trang web `followingWebPageCache`, `followingFeedTotalPages`/`followingFeedTotalItems`/`followingSelectedModelName` và `selectFollowingFeedPage(...)`.
  - Mobile: thêm `MobileVodFollowingPaginationBar` (`‹ 1 2 3 4 5 ›` + `Trang X / Y • N video/trang`).
  - Android TV: thêm hàng nút D-Pad `‹ Trước`, `[1] [2] [3]...`, `Sau ›`.
- **Sửa mục chưa theo dõi trong `Khám phá thêm` bị hiện nhầm `✓ Đang theo dõi`**:
  - Thêm `isFollowingPageUrl()` + `getHtmlWithUrl()` kiểm tra URL thật sau redirect (`resp.request.url`), `sliceFigureCardBlock()` cắt gọn block trước `<footer>`/`tm-paging`/`<section>`/`<aside>`, `figureCardsOnly = true` khi trích mục từ trang theo dõi và gỡ đường dẫn trùng khỏi danh sách dò.
  - Chuyển **`Đồng bộ lại`** và **`✓ Đồng bộ`** sang `additive = false` (quét tối đa 5 trang `/followed`) để dọn sạch danh sách `Web` bị lẫn cũ (giữ nguyên mục **Trên máy**).
- **Căn chỉnh cân đối thẻ `Tất cả` (Mobile)**:
  - Đồng bộ kích thước `Tất cả` bằng đúng thẻ kế bên (`82.dp × 94.dp`, vòng số `38.dp`, 3 dòng: vòng số → `Tất cả` → `Feed`) và đưa `webStatusNote` xuống dưới hàng nút để không bị cắt chữ.

### `v4.2.19` (`versionCode = 25`) — Nâng cấp nguồn HTML Native, phân trang danh sách, player nhúng đa host, avatar & điều hướng TV
- **Đồng bộ nâng cấp lõi nguồn HTML Native (`VodRepository.kt`, `VodViewModel.kt`, adapter HTML Native)**:
  - Chuyển tìm kiếm sang route `GET /search/<kw>` kèm xếp hạng khớp; sửa payload `POST /interactions` (`type=follow`, `action`, `modelid` + `X-CSRF-TOKEN`) và hỗ trợ đường dẫn khi `slug` trống.
  - Sửa `buildCanonicalThumbUrl`, nâng cấp `fetchDetail()` (hỗ trợ player nhúng đa host, trích xuất title/topic, fallback `json.optString("html")` cho `/related`).
  - Bổ sung `htmlHash` chống lặp trang, `buildPagedUrl`/`alternatePagedUrls`, `hasEnabledPagingNext`, `HREF_BEFORE_REL_NEXT_REGEX` trong `crawlModelsAcrossPages()`, kiểm tra `capturedPageUrl` độc lập khi đồng bộ DOM WebView, siết điều kiện `looksLoggedIn` và escape regex ICU `\\-`.
  - Tách riêng `generalSearchMatchedModels` khỏi `modelSearchResults`, thêm stale-response guards (`followingFeedRequestSeq`, `modelSearchJob`, `discoverModelsJob`) và reset sạch `keyword` khi chuyển danh mục/tag/mục.
- **Hoàn thiện phân trang `/models` & tìm kiếm HTML Native**:
  - Thêm `DiscoverModelsPage`, `fetchDiscoverModelsPage(...)`, `loadMoreDiscoverModels()` và nút **`Tải thêm trang N`** trên cả Mobile (kèm trạng thái trống/*Thử lại*) lẫn Android TV.
  - Thêm nhánh tìm kiếm nhanh riêng cho `isHtmlNativeSource` trong `executeSingleSourceSearch()` (bỏ dịch EN/ZH thừa, giữ phân trang thật cho `loadMore()`, bắt đúng HTTP 403) và bỏ gọi dịch tự động trong `loadMore()`.
- **Giao diện Mobile & Android TV (`MobileVodScreen.kt`, `TvVodOverlay.kt`, component HTML Native Mobile/TV)**:
  - Hiển thị avatar thật kèm fallback chữ cái đầu ở danh sách theo dõi, khám phá, kết quả tìm kiếm, thanh thông tin trang chi tiết Mobile/TV và banner lọc trên TV.
  - Đưa hộp `generalSearchMatchedModels` ra ngoài nhánh `when` (không che lưới video tìm kiếm), tách 2 hàng chip lọc/nút thao tác cuộn ngang gọn trên Mobile, đồng bộ nút `🔍 Tìm kiếm` trên TV và thêm `clearLabel`.
  - Hoàn thiện xử lý phím `Back`/`Escape`, restore focus, `onClearModelProfile` và `onClearTagFilter` trên Android TV.

### `v4.2.18` (`versionCode = 24`) — Sửa quét trang theo dõi (`/followed`, WebView DOM Sync + phân trang Laravel) & Tìm kiếm theo tên
- **Sửa lỗi quét trang theo dõi (`/followed`)**:
  - `VodEmbedPlayerOverlay.kt`: bổ sung `onVerifyDoneWithHtml` để đọc trực tiếp DOM HTML đang mở (`document.documentElement.outerHTML`) và flush `CookieManager` ngay khi bấm **`✓ Đồng bộ`**.
  - Adapter HTML Native: ưu tiên parse `capturedHtml` từ WebView; đưa `/followed` lên đầu danh sách tự dò, bỏ dừng sớm khi URL đầu trả rỗng; sửa `REL_NEXT_REGEX` hỗ trợ cả thứ tự `href` trước `rel="next"` chuẩn Laravel; thêm fallback phân trang dạng path `/{page}` khi `?page=` lặp HTML; thêm `MODEL_SLUG_ONLY_REGEX` bắt link không có ID số.
  - `MobileVodScreen.kt` & `TvVodOverlay.kt`: mặc định mở `$origin/followed` thay vì `/login` khi mở WebView đồng bộ.
- **Bổ sung tính năng Tìm kiếm theo tên (Mobile & Android TV)**:
  - `VodRepository.kt`, `VodViewModel.kt`, adapter HTML Native: thêm `searchModels` (`GET /models?search=` + `POST /search` CSRF), `searchModelsByName(...)`, `clearModelSearch()` và tự trích dải kết quả khớp từ khóa khi tìm bằng nút `🔍` chung.
  - Mobile (`MobileVodScreen.kt`): thêm thanh tìm kiếm & hộp kết quả ở tab Đã theo dõi, mục Danh sách và kết quả tìm kiếm chung.
  - Android TV (`TvVodOverlay.kt`): thêm nút D-Pad **`🔍 Tìm kiếm`** ở rail trái (mở `TvVirtualKeyboardModal`) và dải kết quả kèm nút **Xem** & **+ Theo dõi**.

### `v4.2.17` (`versionCode = 23`) — Feed Following trực tiếp (`loadMore` vô hạn), Tích lũy cộng dồn & Thu gọn giao diện đã đồng bộ
- **Feed Gốc Trực Tiếp có phân trang lười (`VodRepository.kt`, `VodViewModel.kt`, adapter HTML Native)**:
  - Chuyển tab **Đã theo dõi → Tất cả / Web** sang gọi thẳng trang following gốc (1 request/trang), thêm `FollowingFeedPage`, `fetchWebFollowingFeedPage(...)` (khớp mọi số trang `>= 2`, kể cả hàng nghìn trang) và nút **`Tải thêm trang N`** trên Mobile & Android TV.
  - Thêm `scanFollowingModelsBatch(...)` (**`+5 trang`**) quét nhẹ theo từng đợt để gom thêm avatar cũ mà không treo máy; nâng `fetchFollowingFeed` lên `15` mục theo lô `5` request song song.
  - Mở rộng `MODEL_LINK_REGEX` (nhận cả slug có dấu `.` / URL-encoded) và chấp nhận mọi URL con hợp lệ đang mở trong WebView khi bấm **`✓ Đồng bộ`**.
- **Lưu bền vững URL Following & Tích lũy cộng dồn (`ChannelModels.kt`, `QuanglnViewModel.kt`)**:
  - Thêm `UserProfile.vodWebFollowingUrl` (tự lưu theo hồ sơ & đồng bộ QR LAN Mobile ↔ TV).
  - Chuyển `mergeWebFollowedModels(...)` sang chế độ **cộng dồn (`additive = true`)**, nâng giới hạn lên **`500` mục**, không xóa/hạ cờ mục cũ khi quét lại trang 1.
  - Sửa `toggleVodFollowedModel(...)` cho phép bỏ theo dõi trực tiếp cả mục có nguồn `Web` lẫn `Máy`.
- **Thu gọn giao diện sau khi đồng bộ (Mobile & Android TV)**:
  - Khi đã đồng bộ xong (`webLoggedIn || webCount > 0 || hasSavedWebUrl`), **ẩn hoàn toàn khối thẻ đồng bộ lớn**, thay bằng cụm nút gọn **`↻`** / **`+5`** / **`Web`** ngay cùng hàng bộ lọc trên Mobile và nút **`+5 trang cũ`** trên rail TV.
  - Hiển thị ảnh `avatarUrl` thật (dự phòng chữ cái viết tắt), bỏ giới hạn cứng `30`/`24` video trên feed và tránh reset trang khi tích lũy thêm mục mới.

### `v4.2.16` (`versionCode = 22`) — Lưới Poster HTML Native (Hướng 3) & Đã theo dõi 2 chế độ (Mobile & Android TV)
- **Bộ parse HTML Native (`CustomVodProtocol` HTML Native)**:
  - Hỗ trợ `parseList()` (`<figure class="tm-video-item">`), danh mục phân loại, phân trang `/category/{Cat}/{page}`, lọc `/tag/{slug}/{page}`, trang chi tiết theo mục, tìm kiếm `POST /search` (CSRF), player nhúng chuyển luồng HLS lên ExoPlayer kèm AJAX `/video/{id}/related`.
  - Tự động nhận diện nguồn HTML tương thích sang chế độ `HTML Native`, chặn tìm kiếm/auto-failover chéo và tự gắn nhãn `18+` (mở rộng bộ từ khóa lọc URL trong `VodAdultContentFilter`).
- **Tính năng Đã theo dõi (Following) kết hợp cả 2 cách**:
  - **Theo dõi cục bộ trong app** (`UserProfile.vodFollowedModels` + `VodFollowedModel`): hoạt động ngay không cần đăng nhập, tự động đồng bộ Mobile ↔ Android TV qua QR LAN.
  - **Đồng bộ tài khoản Web**: tự đăng nhập trực tiếp trong `WebView` hiển thị (`CookieManager.flush()`, không hỏi/lưu mật khẩu), tự dò link trang following (hoặc dùng đúng URL người dùng mở khi bấm **`✓ Đồng bộ`**), gộp khử trùng giữ cờ `Web`/`Máy` và đồng bộ ngược best-effort qua `POST /interactions` khi đã đăng nhập.
- **Xác minh phiên HTTP 403 trung thực & sửa Ad-Blocker `VodEmbedPlayerOverlay.kt`**:
  - Khi `OkHttp` nhận `HTTP 403`/`503` hoặc challenge, hiển thị thẻ mời mở `WebView` hiển thị để người dùng tự xác nhận (không bypass ngầm).
  - Sửa `isBlockedAdHost` / `isBlockedAdRequest` chỉ kiểm tra **host** (tránh chặn nhầm đường dẫn hợp lệ chứa từ khóa quảng cáo); thêm `verifyActionLabel` / `onVerifyDone` trên `BrowseSpaTopBar`.
- **Giao diện Mobile & Android TV (10-foot D-Pad)**:
  - Mobile: chip `Đã theo dõi (N)`, lưới 2 cột (3 cột tablet), ẩn bottom nav khi mở modal WebView, trang hồ sơ & chip `#tag` bấm được.
  - Android TV: nút `★ Đã theo dõi (N)` trên sidebar, lưới 4 cột ngang 16:9, panel 2 cột Đã theo dõi & hỗ trợ phím Back thoát modal WebView.

### `v4.2.15` (`versionCode = 21`) — Đổi nguồn/luồng phát thông minh, Tự chuyển luồng khi lỗi, Đánh dấu 18+ thủ công & Tích hợp `WEB_SPA` 1 lõi
- **Thiết kế lại cụm `Nguồn API khác` & `Luồng phát (N)` trên Mobile & Android TV**:
  - Phân biệt rõ hai hàng **Nguồn API khác** (kèm badge số nguồn, ping xanh/vàng/đỏ, làm sạch remark không cắt cụt ngoặc) và **Luồng phát (N)** (tách riêng tag `[Addon]` khỏi tên luồng, hiển thị `#idx`, badge `HLS`/`MP4`/`WEB`, trạng thái `▶ Đang phát`, gạch ngang `✕ Lỗi` cho luồng chết và tự cuộn đến luồng đang phát).
  - Rút gọn nhãn trên Mobile tránh cắt cụt: `Tập (171)` khi `>= 100` tập và `Toàn màn hình` khi đang phát.
- **Tự động chuyển luồng phát tức thì khi luồng hiện tại chết**:
  - Bổ sung `lastFailedStreamUrl` & `streamErrorCount` trong `SlotPlaybackState` (`TvPlayerController.kt`) để báo chính xác luồng đơn VOD lỗi (lỗi phát, lỗi khởi tạo, watchdog timeout).
  - Cả **Mobile** (`MobileVodScreen.kt`) và **Android TV** (`TvRootScreen.kt`, `TvVodOverlay.kt`) tự động ghi nhớ luồng hỏng (`failedStreamUrls` / `failedVodStreamUrls`) và chuyển ngay sang luồng chưa thử tiếp theo, kèm thông báo trực tiếp; vẫn cho chạm tay để thử lại luồng lỗi.
- **Sửa lỗi thanh điều hướng dưới che `Quét QR` & `Trung tâm nguồn phim`**:
  - Cập nhật `onOverlayVisibilityChanged` trong `MobileVodScreen.kt` bao phủ toàn bộ modal (`showSourceDialog`, `showQuickSourceSheet`, `showFilterDialog`, `showSecurityDialog`), reset ở `DisposableEffect.onDispose`, tăng `contentPadding` đáy lên `32.dp`.
- **Cơ chế đánh dấu nguồn 18+ thủ công song song tự nhận diện**:
  - Thêm `VodApiSource.manualAdultOverride: Boolean? = null` (tương thích ngược JSON cũ), ưu tiên override thủ công trước `isAutoDetectedAdultSource()`, bổ sung `setVodSourceAdultMark`, hiển thị badge `18+` đỏ / `18+?` vàng.
  - Tách riêng `isKidsProfile` khỏi `hideAdultContent` (profile người lớn dù đang tắt 18+ vẫn gắn dấu `18+` được cho nguồn mới thêm). Bổ sung chip `18+` cuộn ngang + công tắc khi Thêm/Sửa nguồn trên Mobile và nút D-Pad `Đánh dấu 18+` trên TV.
- **Tích hợp nguồn WebView / SPA trên 1 lõi WebView duy nhất (không tạo hệ thống WebView thứ 2)**:
  - Thêm `CustomVodProtocol.WEB_SPA` và helper thuần Kotlin `VodWebPageResolver.kt` hỗ trợ giải mã player nhúng đa dạng, luồng HLS đuôi lạ (`.vl`) và bảo vệ tránh bắt nhầm trang cha.
  - Ép `MimeTypes.APPLICATION_M3U8` trong `TvPlayerController.kt` cho luồng HLS đuôi lạ (`.vl`).
  - Nâng cấp `VodEmbedPlayerOverlay.kt` với 2 chế độ tách biệt (`PLAYER` / `BROWSE_SPA`), third-party cookie, lifecycle `ON_PAUSE`/`ON_RESUME`, 28+ ad-hosts, chặn `/redirect?...apk`, `JS_SPA_CLEANER`, `JS_PLAYER_BOOSTER` (tự dừng timer khi video chạy), Sniffer bắt thêm `.vl`.
  - Mở rộng `fetchVodRepoPreview()` đọc cả `vod_repo.json` chuẩn lẫn schema `B_lay_duoc_stream_truc_tiep` / `A_phai_dung_webview` (tự gắn `adult18` & `manualAdultOverride = true`); cách ly hoàn toàn `WEB_SPA` khỏi tìm kiếm đa nguồn, tìm nguồn thay thế và auto-failover.
- **Hotfix bổ sung (`v4.2.15`)**:
  - **Sửa kẹt popup quảng cáo & cổng xác nhận độ tuổi trên nguồn WebView**: chặn script/banner quảng cáo tự host, xoá DOM popup, gỡ `inert` + đặt cookie xác nhận độ tuổi và mở rộng regex nút xác nhận an toàn (chỉ bấm trong dialog/gate, không bấm nhầm thẻ phim).
  - **Gom 3 header `WEB_SPA` Mobile thành 1 hàng gọn (~48dp)** phía trên WebView (`BrowseSpaTopBar` tích hợp pill đổi nguồn, nút `Exo`, `↻`, `🔒`, `⚙`), không còn che logo/menu trang web.
  - **Chống tràn/đè WebView trang chi tiết & sạch badge**: thêm `.clipToBounds()`, nâng cấp `JS_ISOLATE_PLAYER` chờ player JS dựng trễ, khử trùng `[WebView] [WebView]`, đổi nhãn gọn `"Server 1 (Web)"` và tự co cột `effectiveEpCols` cho phim 1–2 tập (hết cắt chữ `"Trình p…"`).
  - **Sửa báo giả chặn quảng cáo trên NguonC**: gỡ selector mồi `.ad`/`.ads`/`.adsbox`, tách `GOOGLE_BAIT_DOMAINS` + `isAntiAdblockEmbedPage()` chạy `JS_SOFT_AUTOPLAY` nhẹ nhàng (vẫn chặn popup/QC nặng & redirect lạ), và trả `"application/javascript"` (`/*ok*/`) khi chặn `.js` ở các site khác.
  - **Sửa lỗi `<!DOCTYPE` khi dán URL trang HTML/WebView**: thêm `probeHttpRaw()` nhận diện đúng trang HTML (`200`/`403`/`503`) là `WEB_SPA`, chặn parse JSON sớm trong MacCMS, lưu `protocolHint` khi thêm/sửa nguồn trên Mobile & TV, thêm công tắc **Chế độ duyệt Web (WebView)** trong form Thêm/Sửa nguồn Mobile, và bổ sung nhận diện iframe nhúng trong `VodWebPageResolver.kt`.

---

### `v4.2.14` (`versionCode = 20`) — Cinematic Glass VOD, Lọc Quốc gia/Năm, Yêu thích, Stremio L1+L2, Vietsub Âm thanh AI & `WP_REST`
- **Giao diện Kho Phim VOD Cinematic Glass (Phương án A) + Bộ lọc Quốc gia & Năm**:
  - Thiết kế lại Kho Phim VOD trên cả **Mobile** (`MobileVodCinematicComponents.kt`) và **Android TV** (`TvVodCinematicComponents.kt`): Hero nền toàn cảnh kính mờ kèm nút **Xem ngay / Yêu thích**, poster gọn sạch không lặp tên nguồn đơn, cột trái TV chia nhóm **KHÁM PHÁ / THỂ LOẠI**.
  - Bổ sung **Bộ lọc Quốc gia** (API gốc cho KKPhim/OPhim/NguonC, lọc client dự phòng cho MacCMS/Stremio/WP-REST) và **Combobox chọn Năm** trên TV (đã phối lại màu nền tối & chữ tương phản rõ ở mọi trạng thái focus D-Pad) cùng **Hộp thoại lọc nâng cao** trên Mobile.
- **Phim Yêu thích VOD theo hồ sơ (`VodFavorites.kt`)**:
  - Lưu & đồng bộ danh sách phim yêu thích theo từng hồ sơ giữa Mobile và Android TV, đánh dấu nguồn đã xóa nếu người dùng gỡ API gốc.
- **Tìm kiếm song ngữ & Danh mục lọc mở rộng tự động**:
  - Giữ `originalTitle`, lập chỉ mục đã dịch theo phiên & dịch ngược từ khóa tìm kiếm theo giao thức nguồn (`zh-CN` cho MacCMS, `en` cho Stremio/WP-REST/dự phòng KKPhim/NguonC).
  - Mở rộng từ điển nhận diện và tự bổ sung danh mục lọc mở rộng khi quét ra và đang **bật hiển thị 18+** (ẩn hoàn toàn khi tắt 18+ hoặc ở Hồ sơ Trẻ em).
- **Nâng cấp Stremio Mức 1 + Mức 2**:
  - Chuyển sang tải tập **Lazy On-Demand**, bỏ giới hạn 12 tập & sửa bẫy Season 0 (xếp `Season >= 1` lên trước `Đặc biệt`).
  - **Gộp chéo nhiều Stremio Stream Addon**, fallback danh mục Cinemeta cho Stream-only Addon, hỗ trợ `streamType = "auto"` (`DefaultMediaSourceFactory`), bỏ nhồi `Referer` giả, cảnh báo `configurationRequired` và báo đúng chẩn đoán lỗi HTTP 429/403/timeout/torrent-only.
  - Bổ sung **Bộ chọn Mùa** (`Mùa 1`, `Mùa 2`, ..., `Đặc biệt`), thanh chuyển nhanh nguồn phát tập đang xem, và tự tải phụ đề `/subtitles/` + OpenSubtitles v3 vào `VodSubtitleController`.
- **Vietsub Âm thanh AI Hybrid 3 lớp cho VOD (`PP4` — `VodAudioLookAheadEngine.kt`)**:
  - Lớp 1: Phụ đề có sẵn + **Cache `.srt` AI cục bộ** (tự lưu tối đa 40 phim gần nhất).
  - Lớp 2: **Quét trước HLS `.m3u8` 40s** (chỉ giải mã luồng audio bằng `MediaExtractor` + `MediaCodec` sang 16kHz Mono WAV → Whisper `verbose_json` / Gemini Audio → dịch ngữ cảnh, khớp miệng 0ms).
  - Lớp 3: Fallback **Audio-Tap trực tiếp ExoPlayer** (`LiveAudioTapProcessor`) cho MP4/HLS mã hóa/Stremio proxy. Cập nhật `pipeline/live_whisper_server.py` trả về mảng `segments` có mốc thời gian.
- **Tích hợp nguồn WordPress REST (`WP_REST` — `VodWpRestAdapter.kt`) & Nâng cấp WebView Sniffer**:
  - Hỗ trợ cả 4 loại nguồn WP-REST: `m3u8` trực tiếp, `m3u8`/Embed Blogger (`video.g`), Embed player phụ, và WP-REST giới hạn + JS Player động (fallback `per_page=10` bỏ `_embed`, poster 5 lớp, giải mã `atob` một lớp).
  - Nâng cấp `VodEmbedPlayerOverlay`: chặn popup/mạng quảng cáo, cô lập khung `<video>`/`<iframe>` cho trang JS Player, bắt cả `.m3u8`, `.mp4`/`.mkv`/`.webm`, `googlevideo.com/videoplayback` kèm đúng header khi chuyển về ExoPlayer.

---

### `v4.2.13` (`versionCode = 19`) — Kiểm soát Ẩn / Hiện nội dung 18+ trong Kho Phim VOD
- **Cài đặt Ẩn / Hiện nội dung 18+ có xác nhận mật khẩu 6 số**:
  - Thêm công tắc kiểm soát `Hiện nội dung 18+ trong Kho Phim VOD` (mặc định **ẨN**) trong **Cài đặt → Bảo mật Kho Phim VOD** & **hộp thoại Bảo mật VOD** trên cả Mobile và Android TV, đồng bộ trạng thái qua Wi-Fi LAN.
  - Bắt buộc nhập đúng mật khẩu Kho Phim 6 chữ số ở **cả hai chiều Bật (Hiện) và Tắt (Ẩn)**. Khi chuyển sang Ẩn mà nguồn đang xem thuộc nhóm 18+, ứng dụng tự động chuyển sang nguồn sạch khả dụng đầu tiên.
- **Tự nhận diện & lọc 18+ toàn diện trong Kho Phim VOD (`VodAdultContentFilter`)**:
  - Khi **quét URL nguồn API** hoặc **xem trước file Repo JSON**: tự phát hiện miền/từ khóa hoặc tỷ lệ phim/thể loại 18+ để cảnh báo và tự gắn nhóm `adult18` (ẩn khỏi danh sách nguồn khi 18+ đang tắt).
  - Tự động lọc bỏ thể loại, danh sách phim, kết quả tìm kiếm đa nguồn, dự phòng Auto-Failover và **lọc lại lần nữa sau khi dịch tiếng Việt** (bắt các tiêu đề/thể loại ngoại ngữ sau khi Google Translate GTX dịch ra nghĩa 18+, đồng thời không nhận nhầm các từ bình thường).

---

### `v4.2.12` (`versionCode = 18`) — Vietsub Live TV Hybrid 2 Tầng cho kênh nước ngoài
- **Tầng 1 — Bắt phụ đề nhúng sống (`0đ`, độ trễ `< 0.5s`)**:
  - Tự nhận diện track phụ đề nhúng trong luồng HLS/TS (`CEA-608/708`, `WebVTT`, `TTML`) qua `Media3 onCues`, lọc lặp câu khi phụ đề chạy cuốn (`Prefix Diff & Debounce`) và dịch cuốn chiếu sang tiếng Việt bằng `VodVietnameseTranslator` kèm bộ nhớ đệm 128 câu.
- **Tầng 2 — Trích xuất âm thanh nội bộ ExoPlayer + VAD + AI nghe dịch mọi kênh**:
  - Cắm `LiveAudioTapProcessor` (`Media3 BaseAudioProcessor`) trực tiếp vào `DefaultAudioSink` của khe phát chính (không cần micro, giữ nguyên âm thanh gốc), tự động lấy mẫu PCM `16kHz Mono` và lọc khoảng lặng bằng **Adaptive Energy VAD** kèm vòng đệm `280ms` đầu câu.
  - Hỗ trợ 3 Engine linh hoạt: **Gemini Flash Audio** (nghe đa ngôn ngữ & dịch thẳng tiếng Việt), **Groq Whisper v3 Turbo** + tự dịch Việt, và **Server PC / NAS LAN Whisper** miễn phí không giới hạn trong Wi-Fi nhà (kèm script [live_whisper_server.py](pipeline/live_whisper_server.py)).
- **Tùy chọn & đồng bộ Mobile ↔ Android TV**:
  - Có nút bật **Vietsub Live** ngay trên thanh HUD toàn màn hình / Công cụ Mobile và **Bottom Action Bar** Android TV; hỗ trợ **Tự bật khi xem kênh Quốc tế**, **Hiển thị song ngữ (Gốc + Việt)**, **Thuyết minh trực tiếp (AI Voice)** tái sử dụng `VodDubbingEngine` + hạ mượt tiếng kênh, và **Gửi API Key / cấu hình từ Mobile sang TV** qua Wi-Fi LAN.
  - Sửa gọn tiêu đề `Trung tâm nguồn phim` trên Mobile để không bị rớt 3 dòng.

---

### `v4.2.11` (`versionCode = 17`) — Phân nhóm nguồn VOD, Nhập Repo JSON, Stremio HTTP Addon & 8 Sửa lỗi UI
- **Phân nhóm nguồn Kho Phim VOD (Mobile & Android TV)**:
  - Chia 6 nhóm rõ ràng: `Phim Vietsub`, `Anime & Hoạt hình`, `TV Show & Tài liệu`, `Stremio Addon`, `MacCMS / Tổng hợp` và `Nội dung 18+` (tự động ẩn hoàn toàn khi dùng hồ sơ Trẻ em).
  - Bộ lọc chip theo nhóm ngay trên Bottom Sheet chọn nhanh Mobile, Trung tâm nguồn API Mobile (kèm huy hiệu kép Nhóm + Giao thức và bộ chọn nhóm khi thêm/sửa nguồn) và thanh D-Pad lọc nhóm + nút **`Nhóm: ...`** đổi nhóm trực tiếp trên Android TV.
- **Bộ nhập Kho nguồn thuần HTTP JSON (`vod_repo.json`) & đồng bộ LAN**:
  - Tab **Nhập Repo** chuyên biệt cho phép dán link `vod_repo.json` (tích hợp sẵn nút thử **`Repo mẫu`** tại `vod_repo_sample.json`), xem trước danh sách nguồn, tick chọn từng mục và lưu đăng ký để bấm **`Cập nhật`** 1 chạm trên cả Mobile và TV; từ chối rõ ràng file repo CloudStream `.cs3` (bytecode DEX không tương thích chuẩn thuần HTTP).
  - Quét QR trên Mobile tự nhận link `vod_repo.json` để mở thẳng xem trước; đồng bộ Wi-Fi LAN giữ nguyên phân nhóm và danh sách Repo đã lưu sang Android TV.
- **Hỗ trợ chuẩn Stremio HTTP Addon (`manifest.json`)**:
  - Tự nhận diện `manifest.json` / `catalogs`, tải danh mục, tìm kiếm catalog, chi tiết meta/videos và chỉ lọc phát luồng HTTP/HTTPS trực tiếp (`.m3u8` / `.mp4`), không tải torrent/P2P.
- **8 sửa lỗi giao diện trên Mobile & Android TV**:
  - **TV VOD Hero Spotlight**: Bỏ chiều cao cố định khiến nút **`▶ Xem / Chi tiết`** bị mất chữ; sửa nhãn poster bị cắt thành `Nguồn C (N`; thêm padding đáy lưới poster.
  - **Mobile Profile Picker & Cài đặt**: Sửa cắt chữ `QUANGLN T` ở thanh tiêu đề và xếp nút **`Kiểm tra cập nhật`** full-width phía trên dòng bản quyền để không bị co thành `Ki`.
  - **Mobile VOD Hero & Chi tiết**: Cân lại tiêu đề `QUANGLN PHIM`, thêm fade scrim mép phải dải thể loại và giữ gọn `TV Show`; đổi hàng badge sang `FlowRow` tự xuống dòng, rút gọn nút toàn màn hình và chia đều 3 tab `Tập phim / Thông tin / Liên quan`.
  - **WebView Player & Trang chủ TV**: Thu gọn nút nổi trên góc WebView thành biểu tượng tinh gọn khi ẩn điều khiển; đưa chất lượng kênh (`1080p`) vào dòng thông tin phụ trên `TvHomeOverlay` để không bị bóp thành số `1` khi mở thanh bên trái, kèm `TvRightFadeScrim` cho dải thể loại & hàng kênh ngang.

---

### `v4.2.10` (`versionCode = 16`) — Hotfix lỗi khởi động v4.2.9
- **Sửa lỗi Regex trên Android ART/ICU (`VodSubtitleRepository`, `VodDubbingEngine`, `VodVietnameseTranslator`)**: Escape đầy đủ dấu `}` và `\]` trong lớp phủ định (`ASS_TAG_REGEX`, `BRACKETS_REGEX`, `STAGE_BRACKETS_REGEX`, `SERVER_PREFIX_REGEX`), khắc phục triệt để lỗi `PatternSyntaxException` khi khởi tạo `VodSubtitleController` trong `QuanglnViewModel`.
- **Gia cố màn hình xem nhật ký lỗi (`MainActivity` Mobile & TV)**: Hiển thị hộp thoại nhật ký lỗi trước khi chạm tới `viewModel` để tránh lặp lại crash nếu quá trình khởi tạo gặp sự cố.

---

### `v4.2.9` (`versionCode = 15`) — Phụ đề Tiếng Việt, Thuyết minh AI cảm xúc & Nâng cấp Việt hóa VOD
- **Hệ thống Phụ đề Tiếng Việt (`Auto-Vietsub` cho Mobile & Android TV)**:
  - Đọc phụ đề trực tiếp từ track trong luồng HLS/MP4 (`Media3 CueGroup`), tìm kiếm trực tuyến từ **OpenSubtitles**, hoặc nạp tệp `.srt` / `.vtt` cục bộ & URL rời.
  - Tự động dịch cuốn chiếu (`Sliding-Window` 24 câu) sang tiếng Việt theo thời gian phát (`250ms` sync), lọc quảng cáo rác và chỉnh được cỡ chữ (`14sp–24sp`) cùng độ lệch nhịp (`±0.5s`).
- **Thuyết minh Tiếng Việt AI (`VodDubbingEngine` — Mobile & Android TV)**:
  - Bộ phân tích ngữ điệu (**Prosody Engine**): tự tăng nhịp & cao độ cho câu cảm thán/khẩn cấp (`!`), nâng giọng ở câu hỏi (`?`), hạ tông chậm lại ở câu ngập ngừng (`...`), kết hợp **Auto Pace Control** tự khớp tốc độ theo độ dài câu thoại và chế độ **2 giọng đối thoại (`Nữ ↔ Nam`)**.
  - **Smooth Audio Ducking**: hạ mượt âm lượng phim gốc (`15% / 25% / 42%`) khi đọc và giữ nhịp `360ms` giữa các câu sát nhau để không giật tiếng.
  - Đa Engine giọng đọc: **Google MP3 (Mượt)** miễn phí kèm đọc trước câu kế tiếp, **Android TTS (Offline)**, và cổng gắn **Giọng mẫu cá nhân** qua **ElevenLabs (`API Key + Voice ID`)** hoặc **Server TTS tùy chỉnh (`F5-TTS` LAN/Cloud)** (đồng bộ từ Mobile sang TV qua Wi-Fi LAN).
- **Sửa lỗi Việt hóa VOD & giao diện Mobile**:
  - Nâng cấp `VodVietnameseTranslator` dùng **Google Translate GTX** làm engine chính (MyMemory fallback khi `HTTP 429`), tách đôi lô khi lệch dòng, cache lỗi tạm `60s`, sửa hàm kiểm tra trang tiếng Việt và mở rộng từ điển danh mục/quốc gia MacCMS (`国产`, `日本`, `欧美`, `传媒`, `精品`, `无码/有码`, `伦理`...).
  - Gọi dịch bổ sung cho tìm kiếm gộp đa nguồn, khi bấm Làm mới và khi Auto-Failover; thu gọn nút góc phải `MobileVodCompactTopBar` để tiêu đề `Kho Phim VOD` không bị cắt chữ.

---

### `v4.2.8` (`versionCode = 14`) — Gỡ Archive.org, đồng bộ giao diện VOD & quét QR Mobile ↔ TV
- **Gỡ bỏ hoàn toàn nguồn `Archive.org` & Onboarding nguồn mẫu 1 chạm**:
  - Xóa toàn bộ `BUILTIN_ARCHIVE_SOURCE`, `ARCHIVE_VOD_CATEGORIES`, logic đọc/chi tiết Archive.org; tự động dọn cấu hình `archive_default` / `archive.org` cũ khi nâng cấp ứng dụng hoặc đồng bộ LAN.
  - Bổ sung màn hình **Chọn nhanh nguồn mẫu 1 chạm** (`KKPhim`, `Nguồn C`, `OPhim`) trên cả Mobile và Android TV khi chưa có nguồn API phim, và ẩn gọn Kho Phim VOD khi đang ở Hồ sơ Trẻ em.
- **Đồng bộ màu sắc, biểu tượng & bố cục Kho Phim VOD (Mobile & TV)**:
  - Loại bỏ các mã màu tím cứng, đồng nhất toàn bộ nút hành động, huy hiệu, chip danh mục và khung chi tiết theo bảng màu chủ đề ứng dụng (`AccentTheme` + `onAccent`).
  - Sửa bố cục thanh tiêu đề trên Hero VOD Mobile tránh đè chữ, chuẩn hóa kích thước nút tròn kính mờ.
- **Quét mã QR bằng Camera trên Mobile & Sửa thẻ QR trên Android TV**:
  - Bổ sung trình quét QR trực tiếp bằng camera (CameraX + ZXing kèm bật/tắt đèn flash) ngay trong Trung tâm nguồn API Mobile: quét QR trên TV để đẩy nhanh nguồn API qua Wi-Fi LAN (`normalizeTvBaseUrl` xử lý sạch URL `#vod`) hoặc quét trực tiếp URL API phim.
  - Đưa thẻ QR Wi-Fi LAN lên vị trí luôn hiển thị, hỗ trợ focus D-Pad và thêm nút **`📱 Quét QR`** phóng to mã QR trên thanh tiêu đề Android TV.

---

### `v4.2.7` (`versionCode = 13`) — Chọn chất lượng VOD, Tăng nét GPU & Quản lý nguồn API phim (P1+P2)
- **Chất lượng VOD tối đa mặc định & Hộp thoại Chất lượng + Tăng nét GPU (Mobile & TV)**:
  - Thêm mức `Cao nhất` (`VideoQualityCap.HIGHEST`) làm mặc định cho VOD trên Wi-Fi/LAN (`setForceHighestSupportedBitrate(true)`), nhận diện độ phân giải các track thực tế trong luồng (`onTracksChanged`).
  - Nút **Chất lượng** ngay trên trình phát VOD Mobile & OSD Android TV cho phép chuyển độ phân giải (`Cao nhất`, `Tự động`, `1080p`, `720p`, `480p`) và bật nhanh **Tăng nét GPU (Upscaler)** (`Tự động`, `Tắt`, `CAS`, `FSR 1080p`, `FSR 4K`), tự nhớ vị trí đang xem khi đổi shader.
- **Trung tâm quản lý & chuyển nguồn API phim P1 + P2 (Mobile & TV)**:
  - **Mobile**: Thay hàng chip cắt chữ bằng Pill gọn + Bottom Sheet chọn nhanh có avatar, badge chuẩn API, chấm trạng thái + đo **Ping (ms)** song song; màn hình **Trung tâm nguồn API** hỗ trợ sắp xếp thứ tự ưu tiên, bật/tắt, sửa/xóa, thêm nguồn 3 cách (**Dán URL tự nhận diện & thử sống**, **Thư viện mẫu 1 chạm** KKPhim / Nguồn C / OPhim, **Gửi sang TV qua Wi-Fi LAN**).
  - **Android TV (10-foot D-Pad)**: Giao diện 2 cột điều khiển remote (trái: danh sách + ping; phải: chi tiết, `Dùng / Ping / ▲ Lên / ▼ Xuống / Bật-Tắt / Xóa`), thêm nhanh nguồn mẫu 1 chạm & thẻ **QR Wi-Fi LAN** quét bằng điện thoại để bắn link sang TV.
  - **Tự chuyển nguồn dự phòng (Auto-Failover) & Tìm kiếm gộp đa nguồn**: Tự động fallback sang nguồn kế tiếp khi nguồn chính lỗi; tìm kiếm gộp song song nhiều API kèm huy hiệu `✦ X nguồn` và hàng nút **Đổi nguồn phát** ngay trong trang chi tiết phim.

---

### `v4.2.6` (`versionCode = 12`) — Tự động Việt hóa Kho Phim VOD cho mọi nguồn API
- **Việt hóa tức thì `0ms` (Tầng 1 — Từ điển & Regex offline)**: Tự chuyển `80+` thể loại (`电影` → `Phim lẻ`, `连续剧` → `Phim bộ`, `综艺` → `TV Show`, `动漫` → `Hoạt hình`, `日韩综艺` → `TV Show Nhật - Hàn`...), `25+` quốc gia (`韩国` → `Hàn Quốc`, `中国大陆` → `Trung Quốc`...), trạng thái & nhãn tập (`更新至06集` → `Cập nhật Tập 06`, `第01集` → `Tập 01`), vẫn giữ nguyên liên kết phát & tách Server.
- **Dịch tự động thông minh theo lô (Tầng 2 — MyMemory + Cache)**: Tự nhận diện chữ Hán (`zh-CN`), Nhật (`ja`), Hàn (`ko`), Thái (`th`), Kirin (`ru`) hoặc tiếng Anh trên các nguồn nước ngoài để dịch tiêu đề phim, thể loại lạ và tóm tắt nội dung sang tiếng Việt có bộ nhớ đệm; tự bỏ qua dịch Latin đối với các nguồn đã có sẵn tiếng Việt như KKPhim / Nguồn C.

---

### `v4.2.5` (`versionCode = 11`) — Sửa triệt để lỗi TV phát song song khi chuyển sang Phim
- **Chặn luồng ngầm `raceJob` & Failover khi tạm dừng (`TvPlayerController`)**: Khi gọi `setPaused(true)`, hủy ngay tiến trình dò luồng (`raceJob`, `ytResolveJob`), hủy watchdog và tạm dừng ExoPlayer; đồng thời ngăn `raceJob` hoặc `advanceToNextStream` tự chuẩn bị lại luồng đang tạm dừng.
- **Dừng toàn bộ kênh truyền hình khi chuyển sang Phim (Mobile & TV)**:
  - Trên **Mobile**: tạm dừng tất cả controller (kể cả Multi-View và phát WebView Embed) ngay khi vào Tab `Phim`.
  - Trên **Android TV**: tạm dừng ngay kênh truyền hình đang phát/đang dò khi mở Kho Phim VOD, và tự phát lại nếu đóng Kho Phim quay về màn hình TV.

---

### `v4.2.4` (`versionCode = 10`) — Kho Phim VOD 10-foot hoàn chỉnh cho Android TV
- **Hero Spotlight tự động trên Kho Phim TV**: Khi di chuyển D-Pad qua từng poster phim, khung Hero phía trên tự cập nhật tên phim, nguồn API, thông tin chất lượng, mô tả và nút `▶ Xem / Chi tiết`.
- **Trang chi tiết toàn màn hình 10-foot**: Thay hộp thoại modal nhỏ cũ bằng trang chi tiết toàn màn hình có poster lớn, mô tả, **tách nhóm Server phát** (`Vietsub #1`, `Thuyết Minh`...), **lưới tập 6 cột** dễ bấm D-Pad và hàng **Phim đề xuất liên quan** ở bên dưới.
- **Đổi tập & Chọn tập nhanh ngay khi đang phát trên TV**: Bổ sung nút **`⏮ Tập trước`**, **`⏭ Tập sau`** và **`Chọn tập`** (mở bảng lưới 6 cột ngay trên video) trên thanh điều khiển OSD khi phát VOD.

---

### `v4.2.3` (`versionCode = 9`) — Xoay toàn màn hình Ngang ↔ Dọc kiểu Cốc Cốc
- **Xoay dọc ↔ ngang ngay trong toàn màn hình**: Nút **Xoay** (`ScreenRotation`) giữ nguyên trạng thái toàn màn hình và đảo chiều Ngang ↔ Dọc trực tiếp (cả VOD ExoPlayer, VOD WebView và Live TV), còn nút `←` / `Back` thu nhỏ về trang chi tiết.
- **Tự nhận diện video dọc (`9:16`)**: Khi bấm nút **Toàn màn hình** cho phim có `videoHeight > videoWidth`, trình phát tự mở thẳng chế độ **Toàn màn hình dọc** đầy màn hình không bị kẹt 2 viền đen khi nằm ngang.
- **Tối ưu HUD toàn màn hình dọc**: Thanh công cụ đáy tự co gọn, chừa khoảng đệm thanh điều hướng (`navigationBarsPadding`) và hỗ trợ cuộn ngang trên màn hình hẹp.

---

### `v4.2.2` (`versionCode = 8`) — Trình phát VOD trên trang chi tiết, Phim đề xuất & Nút Xoay
- **Phát cả ExoPlayer & WebView ngay trên trang chi tiết**: Khi chọn phim luồng trực tiếp HLS/MP4 (như KKPhim, Archive.org, MacCMS), phim phát ngay trong khung `16:9` ở đầu trang chi tiết (`MobileVodExoPlayerBox`) thay vì chuyển sang Tab `TV`; giữ trọn danh sách **Tập phim** và bổ sung dải **Phim đề xuất** ngay bên dưới để chọn tập hoặc đổi phim nhanh.
- **Nút Xoay dọc / ngang (`ScreenRotation`) đồng bộ**: Thêm nút **Xoay** trên thanh công cụ đáy của trình phát ExoPlayer (`Khóa | Xoay | Tỷ lệ | Tốc độ | Chất lượng`), trình phát WebView VOD và Live TV, hỗ trợ xoay dứt khoát dọc ↔ ngang kể cả khi máy bật hoặc tắt tự động xoay.
- **Hỗ trợ PiP & Tách luồng Tab Phim/TV**: Cho phép thu nhỏ PiP ngay khi xem VOD ExoPlayer ở Tab `Phim`; tự dừng phát VOD khi rời Tab `Phim` và tự phát lại truyền hình khi quay về Tab `TV`.

---

### `v4.2.1` (`versionCode = 7`) — Trình phát VOD 16:9 & Xoay ngang toàn màn hình
- **Phát inline khung 16:9 trên Mobile**: Khi chọn tập phim trên trang chi tiết VOD (`MobileVodDetailScreen`), video/embed WebView phát trực tiếp ở khung `16:9` ngay đầu trang thay vì bung toàn màn hình ngay lập tức, vẫn giữ khoảng đệm an toàn dưới thanh trạng thái hệ thống.
- **Xoay ngang toàn màn hình mượt mà**:
  - Hỗ trợ nút xoay ngang/dọc 1 chạm (`Xoay ngang` / `Dọc`) trên thanh điều khiển phát.
  - Tự động xoay ngang khi bấm nút toàn màn hình HTML5 (`⤢`) bên trong trình phát nhúng.
  - Khi người dùng xoay ngang điện thoại vật lý, giao diện tự chuyển sang toàn màn hình và tái sử dụng cùng một phiên `WebView` mà không tải lại video từ đầu.
- **Chuyển tập liền mạch**: Chọn tập khác ngay trong trang chi tiết khi đang phát mà không gián đoạn bố cục.

---

### `v4.2.0` (`versionCode = 6`) — Tab `Phim` riêng trên Mobile & Keystore Release cố định
- **Tab `Phim` độc lập trên thanh điều hướng Mobile**: Điều hướng Mobile mở rộng lên 6 tab (`Trang chủ`, `TV`, `Phim`, `Yêu thích`, `Tiện ích`, `Cài đặt`), truy cập Kho Phim VOD ngay từ màn hình chính.
- **Thiết kế lại giao diện Kho Phim Mobile (kiểu TV360 / FPT Play)**:
  - Banner **Hero Carousel** vuốt ngang toàn chiều rộng màn hình kèm thanh công cụ nổi trong suốt (khắc phục lỗi chữ tiêu đề bị cắt ngắn).
  - Khung tìm kiếm đóng/mở gọn gàng, nút chuyển nguồn API 1 chạm, dải **Phim đề xuất** vuốt ngang và lưới poster đều 3 cột trên điện thoại (5 cột trên Tablet).
  - Trang chi tiết phim đầy đủ với ảnh nền `16:9` ở đầu trang, huy hiệu thông tin, các tab **Tập phim / Thông tin / Liên quan**, danh sách tập phân theo server dạng lưới 4/6 cột, nội dung tóm tắt và phim liên quan.
- **Keystore Release cố định (`quangln_release`)**: Thiết lập chữ ký phát hành cố định qua GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD`) để mọi bản Release `mobile` và `tv` về sau đều có thể cập nhật đè trực tiếp (OTA).

---

### `v4.1.0` (`versionCode = 5`) — Kho Phim VOD Đa API, Bảo mật 6 số, OTA & Sửa lỗi `VerifyError`
- **Mở rộng Kho Phim VOD Đa Nguồn API**:
  - Hỗ trợ tự động nhận diện và chuyển đổi nhanh giữa nhiều chuẩn nguồn: **Archive.org** (công cộng), **MacCMS**, **KKPhim / OPhim REST** (`phimapi.com`, tự động lấy `link_m3u8` và dự phòng `link_embed`), và **NguonC REST** (`phim.nguonc.com/api` với 12 danh mục tiếng Việt).
  - Trình phát nhúng **WebView** (`VodEmbedPlayerOverlay`) dùng chung cho cả Mobile và TV: tự chặn tên miền quảng cáo chuyển hướng, hỗ trợ toàn màn hình HTML5, tự dò bắt luồng `.m3u8` để chuyển sang **ExoPlayer** chỉ với 1 chạm (`Phát ExoPlayer`) và hỗ trợ đầy đủ D-Pad trên Android TV.
- **Lớp khóa mật khẩu riêng 6 chữ số**:
  - Độc lập hoàn toàn với PIN Trẻ em 4 số (mặc định `000000`), yêu cầu mở khóa trước khi tải danh sách/API phim.
  - Tự động khóa lại khi mở lại app, khi đổi hồ sơ hoặc khi bấm **Khóa Kho Phim ngay**; hỗ trợ đổi mật khẩu và bật/tắt khóa ngay trong Kho Phim hoặc Cài đặt.
- **Bộ điều khiển phát phim VOD chuyên biệt**: Lùi `10 giây` (`-10s`), tua tới `10 giây` (`+10s`), Tạm dừng/Phát tiếp, 6 mức tốc độ (`0.5x`, `0.75x`, `1.0x`, `1.25x`, `1.5x`, `2.0x` — tự trả về `1.0x` khi quay lại TV), thanh kéo tua tiến trình kèm điều khiển D-Pad trên TV.
- **Hệ thống Cập nhật OTA & GitHub Pages**:
  - Thêm kiểm tra phiên bản từ `version.json` trên GitHub Pages (`https://jackteacher.github.io/quangln-tv/version.json`, kèm dự phòng trực tiếp từ `raw.githubusercontent.com`), tự thông báo khi mở app nếu có bản mới, tải file `.apk` kèm tiến trình `%` và mở trình cài đặt qua `FileProvider` (`REQUEST_INSTALL_PACKAGES`).
  - Tự động hóa build APK & deploy `channels.json` / `version.json` qua `.github/workflows/release-apk.yml` và `.github/workflows/deploy-pages.yml`.
- **Sửa lỗi & Ổn định hệ thống**:
  - Khắc phục triệt để lỗi crash `java.lang.VerifyError` (vượt ngưỡng 255 thanh ghi Dalvik trong bản Debug không rút gọn) ở `TvRootScreen` và `MobileLiveScreen`.
  - Sửa lỗi kẹt điều hướng D-Pad tại 2 ô nhập `Tên nguồn` / `URL API` trong hộp thoại Quản lý API trên Android TV.

---

### `v4.0.0` (`versionCode = 4`) — GPU Upscaler, TV Dọc + EPG, Đa Hồ sơ, Bóng đá & Cast
- **GPU Video Upscaler (OpenGL ES 3.0 — `Media3 GlEffect`)**:
  - 5 chế độ xử lý hình ảnh thời gian thực: `Tự động` (chấm điểm màn hình 4K/1080p, RAM, nhiệt độ thiết bị), `Tắt`, `Tăng nét CAS`, `FSR 1080p (EASU + RCAS)` và `FSR 4K`.
  - Tùy chỉnh độ sắc nét `20%–100%` và cơ chế tự động phát hiện rớt khung hình để hạ mức, giữ video mượt mà trên cả TV 4K lẫn máy cấu hình vừa.
- **Kho kênh mở rộng lên `565+` kênh & Đồng bộ Logo**:
  - Bổ sung đầy đủ **13 kênh VTV**, **50 kênh địa phương**, nhóm **Giải trí `16+`** (`31` kênh có gắn nhãn và tự động ẩn ở hồ sơ Trẻ em), cùng **2 kênh Pickleball 24/7**.
  - Kiểm tra và bổ sung toàn bộ logo còn thiếu (SVG/PNG cache qua Coil), chỉnh khớp logo hiển thị trên banner Android TV.
  - Quét kiểm tra kênh sống (`Channel Health`) và tùy chọn tự đẩy kênh lỗi xuống cuối danh sách.
- **Giao diện Android TV (10-foot) thiết kế mới & Lịch phát sóng EPG**:
  - Thanh điều hướng dọc bên trái tự thu gọn/mở rộng, đưa danh sách **Thể loại truyền hình** ra thẳng Trang chủ TV, sửa lỗi giao diện bị che và lỗi nhấn mũi tên lên không cuộn được lên đầu trang.
  - Hiển thị **EPG Đang phát & Sắp phát** (tên sự kiện/chương trình hiện tại, tiến độ %, thời gian còn lại và khung giờ kế tiếp) trên Hero Banner Trang chủ, Mini Drawer, Kho kênh và thanh OSD khi xem.
  - Tối ưu vòng lặp nhận lệnh phím Remote D-Pad (`▲/▼/◀/▶/OK/BACK`) chống mất phản hồi khi thao tác liên tục; bổ sung **Bàn phím ảo trên TV** (có chế độ nhập URL nhanh).
- **Quản lý Đa Hồ sơ & Bảo vệ Trẻ em nâng cao**:
  - Hỗ trợ 4 chế độ hồ sơ gia đình: **Tiêu chuẩn**, **Cao tuổi** (chữ phóng to, ẩn thông số kỹ thuật rối mắt, ưu tiên VTV & Địa phương), **Trẻ em** (chỉ mở kênh phù hợp, ẩn kênh `16+`), và **Khách**.
  - Tách riêng **mã PIN cho từng hồ sơ**, đặt giới hạn thời lượng xem mỗi ngày (`Daily Quota`), giờ đi ngủ (`Bedtime Curfew`) và khóa kênh riêng lẻ.
- **Trung tâm Bóng đá (Football Hub)**:
  - Theo dõi lịch thi đấu, tỷ số trực tiếp / sắp diễn ra và bảng xếp hạng qua ESPN Web API (Ngoại Hạng Anh, Champions League, La Liga, Serie A, Bundesliga, Ligue 1, V.League / Đội tuyển...), gợi ý chuyển nhanh tới kênh thể thao đang phát.
- **Cụm Lịch Âm & Thời tiết kết hợp**: Thiết kế lại gọn gàng, trực quan hơn trên cả Mobile và TV.
- **Cast Mobile → TV & Kết nối LAN Companion**: Quét **mã QR** hoặc dò thiết bị TV cùng Wi-Fi để **phát (Cast) kênh đang xem từ điện thoại lên TV**, dùng điện thoại làm remote điều khiển D-Pad/bàn phím và đồng bộ Yêu thích / Hồ sơ / PIN.

---

### `v3.0.0` (`versionCode = 1`) — Phiên bản Android đầu tiên (Nền tảng `V-TV Pro Studio v3.0`)
- **Chuyển thể từ nguyên mẫu Web `V-TV Pro Studio v3.0`** (`index.html`, `DESIGN_SYSTEM.md`, `FEATURE_MATRIX.md`) sang ứng dụng Android thuần bằng **Kotlin + Jetpack Compose (Material 3 & Compose for TV)** với 2 biến thể `mobile` và `tv`.
- **Lõi phát Media3 ExoPlayer (`1.5.1`)**: Hỗ trợ HLS (`.m3u8`), MPEG-TS (`udpxy`/DVB-T2 nội mạng), MP4/MKV/WebM và dự phòng YouTube Live; cơ chế Fail-Fast Auto-Failover (`2s–10s`).
- **Smart Multi-ISP & 50fps Router**: Tự nhận diện loại mạng (`Wi-Fi`, `LAN`, `4G/5G`, `VPN`) và nhà mạng (`VNPT`, `FPT`, `Viettel`, `MobiFone`), lọc luồng nội bộ `lanOnly`, tự học độ ổn định **EWMA**, ngắt mạch **Circuit Breaker** 5 phút, đua kết nối **Happy Eyeballs Top-2**, tự khớp tần số quét `50Hz/100Hz` và tiết kiệm data 5G (`~720p`).
- **Kho kênh khởi điểm `329` kênh**: Bao gồm `VTV1 HD`–`VTV9 HD`, `VTV Cần Thơ HD`, `50` kênh địa phương phủ `34/34` tỉnh/thành phố và các nhóm thể loại thuần tiếng Việt.
- **Bộ tính năng cốt lõi ban đầu**:
  - **Mobile (5 tab)**: `Trang chủ`, `TV` (Multi-View `1 / 2 / 1+2 / 4` ô, Picture-in-Picture, khóa cảm ứng, Audio-Only, ghi hình DVR cục bộ, chụp PNG, tỷ lệ khung hình), `Yêu thích`, `Tiện ích` (Thời tiết tự định vị, Lịch Âm Việt Nam, Ghi chú nhanh, Speedtest/Bitrate), `Cài đặt` (Khóa trẻ em PIN 4 số mặc định `1234`, Giao diện Tối/Sáng/Hệ thống + 4 màu nhấn, nhập kênh/M3U8 kèm Custom `Referer`/`User-Agent`/tag ISP).
  - **Android TV (10-foot UI)**: Điều khiển bằng Remote D-Pad, bấm phím số `0–9` nhảy kênh, thanh công cụ nhanh dưới màn hình, chọn luồng dự phòng, hẹn giờ tắt (Sleep Timer) và xem nhật ký chẩn đoán Media3.

---

## Hướng dẫn nâng cấp từ phiên bản cũ lên `v4.2.6`

### 1. Nâng cấp từ `v3.0.0` (hoặc bản Debug cũ trước `v4.2.0`) lên `v4.2.6`
- **Tự động chuyển đổi cấu hình**: `AppPreferences` trong bản mới tự động chuyển các đường dẫn cấu hình cũ (`quangln.github.io` → `jackteacher.github.io`) và giữ tương thích dữ liệu cấu hình.
- **Lưu ý cài đặt một lần duy nhất**: Các thiết bị đang cài `v3.0.0` **không thể cập nhật OTA tự động** lên `v4.2.6` vì:
  1. Bản `v3.0.0` chưa tích hợp trình tải & cài đặt APK OTA trong ứng dụng (`FileProvider` + `REQUEST_INSTALL_PACKAGES` được thêm từ `v4.1.0`).
  2. Bản `v3.0.0` được ký bằng khóa debug cũ, còn từ `v4.2.0` / `v4.2.6` ứng dụng dùng khóa phát hành cố định (`quangln_release`), nên Android sẽ chặn cài đè khác chữ ký.
- **Thao tác nâng cấp chuẩn**:
  1. Gỡ cài đặt bản `v3.0.0` (hoặc bản debug cũ) trên điện thoại / Android TV.
  2. Tải và cài đặt bản Release mới nhất (`app-mobile-release.apk` cho điện thoại/máy tính bảng hoặc `app-tv-release.apk` cho Android TV / TV Box) tại [GitHub Releases](https://github.com/JackTeacher/quangln-tv/releases/latest).

### 2. Nâng cấp từ `v4.2.0`–`v4.2.6` trở về sau
- Toàn bộ các bản phát hành từ `v4.2.0` trở đi đều dùng chung chữ ký `quangln_release` và trỏ về `https://jackteacher.github.io/quangln-tv/version.json`.
- Khi mở ứng dụng hoặc vào **Cài đặt → Kiểm tra cập nhật (OTA)**, người dùng có thể bấm **Tải & Cài đặt ngay** để cập nhật đè trực tiếp mà không mất dữ liệu hồ sơ, kênh yêu thích hay cài đặt cá nhân.
