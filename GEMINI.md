# QUANGLN TV — Ngữ cảnh dự án (Project Memory)

> Tệp này được Antigravity **tự động nạp** vào mọi cuộc trò chuyện trong workspace `D:\APP MOBILE\QUANGLN TV\`.
> Cập nhật mục **Trạng thái hiện tại** mỗi khi phát hành phiên bản mới hoặc thay đổi kiến trúc quan trọng.

---

## 1. Thông tin dự án & Repository
- **Ứng dụng**: **QUANGLN TV** (`com.quangln.tv`) — Tác giả: **Lương Ngọc Quảng**.
- **Nền tảng**: 2 flavor **Android Mobile / Tablet** (`src/mobile`) và **Android TV / TV Box** (`src/tv`) dùng chung lõi (`src/main`).
- **Workspace**: `D:\APP MOBILE\QUANGLN TV\` (Gradle root: `D:\APP MOBILE\QUANGLN TV\android-app\`).
- **GitHub**: `https://github.com/JackTeacher/quangln-tv` (OTA qua GitHub Pages + GitHub Actions build Release APKs).
- **Phiên bản đã phát hành trên GitHub**: **`v4.2.20`** (`versionCode = 26`).
- **Thay đổi trong `v4.2.20` (mới nhất)**:
  1. **Tải hết video khi bấm 1 model đang theo dõi**: thêm `ModelVideosPage`, `fetchModelVideosPage(...)`, `fetchLiveCamRipsModelVideosPage(...)`; `loadFollowingFeed()` hiện trang 1 ngay rồi gom nền tối đa 25 trang (chống trùng `id`/lặp `htmlHash`).
  2. **Phân trang lưới theo trang (`16 video/trang`)**: thêm `FOLLOWING_GRID_PAGE_SIZE = 16`, `followingWebPageCache`, `selectFollowingFeedPage(...)`, thanh phân trang `MobileVodFollowingPaginationBar` (`‹ 1 2 3 4 5 ›`) và nút D-Pad TV tương ứng.
  3. **Sửa lỗi `✓ Đang theo dõi` giả trong `/models`**: thêm `isFollowingPageUrl()`, `getHtmlWithUrl()` kiểm tra URL sau redirect, `sliceFigureCardBlock()`, `figureCardsOnly = true` khi quét/đồng bộ trang theo dõi, gỡ `/models/following` khỏi danh sách dò và chuyển `Đồng bộ lại` / `✓ Đồng bộ` sang `additive = false` (giữ nguyên model Trên máy).
  4. **Cân đối thẻ `Tất cả` Mobile**: kích thước `82.dp × 94.dp`, vòng số `38.dp`, 3 dòng căn giữa và đưa `webStatusNote` xuống dưới hàng nút.
- **Thay đổi trong `v4.2.19` (trước đó)**:
  1. **Đồng bộ nâng cấp LiveCamRips (`VodLiveCamRipsAdapter.kt`, `VodRepository.kt`, `VodViewModel.kt`)**: chuyển tìm kiếm sang `GET /search/<kw>`, sửa payload `POST /interactions` (`type=follow`, `action`, `modelid`), sửa `buildCanonicalThumbUrl` (`idNumber / 10000L`), multi-host embed + trích xuất title/topic, `htmlHash` chống lặp trang, `HREF_BEFORE_REL_NEXT_REGEX` trong `crawlModelsAcrossPages`, kiểm tra `capturedPageUrl` khi sync DOM WebView, tách `generalSearchMatchedModels` khỏi `modelSearchResults` & thêm stale-response guards.
  2. **Hoàn thiện phân trang `/models` & nhánh tìm kiếm HTML Native**: thêm `DiscoverModelsPage`, `fetchDiscoverModelsPage`, `loadMoreDiscoverModels`, nút `Tải thêm trang N` trên Mobile (kèm empty/retry) & Android TV; thêm nhánh `isHtmlNativeSource` riêng trong `executeSingleSourceSearch()` (bắt đúng HTTP 403, giữ phân trang thật) và bỏ dịch tự động ở `loadMore()`.
  3. **Avatar model & điều hướng D-Pad TV**: hiển thị `MobileVodModelAvatar`/`TvVodModelAvatar` trên danh sách, trang chi tiết Mobile/TV và banner model TV; đưa hộp model khớp ra ngoài `when` trên Mobile; đồng bộ xử lý `Back`/`Escape`, restore focus (`showModelSearchKeyboard`), `onClearModelProfile` và `onClearTagFilter` trên TV.
- **Thay đổi trong `v4.2.18` (trước đó)**:
  1. **Sửa quét `https://livecamrips.to/followed`**: thêm `onVerifyDoneWithHtml` đọc trực tiếp DOM HTML (`document.documentElement.outerHTML`) trong `VodEmbedPlayerOverlay.kt`, ưu tiên `capturedHtml` trong `syncWebFollowedModels`, đưa `/followed` lên đầu & bỏ dừng sớm, mở `$origin/followed` mặc định, sửa `REL_NEXT_REGEX` (hỗ trợ cả `href` trước `rel="next"`), thêm fallback path `/{page}` và `MODEL_SLUG_ONLY_REGEX`.
  2. **Tìm theo Model (Mobile & Android TV)**: thêm `searchModels` (`GET /models?search=` + `POST /search` CSRF), `searchModelsByName`/`clearModelSearch`, tự trích dải Model khớp khi tìm chung; thêm `MobileVodModelSearchBar`/`MobileVodModelSearchResultsBox` trên Mobile và nút D-Pad `🔍 Tìm model` + `TvVodModelSearchResultsStrip` trên TV.
- **Thay đổi trong `v4.2.17` (trước đó)**:
  1. **Feed Following trực tiếp (`loadMore` vô hạn) & quét theo lô `+5 trang`**: thêm `FollowingFeedPage`, `fetchWebFollowingFeedPage(...)` (1 request/trang, regex phân trang không giới hạn số trang), `scanFollowingModelsBatch(...)`, `loadMoreFollowingFeed`, `scanMoreFollowingModels`, mở rộng `MODEL_LINK_REGEX` (slug có `.`/URL-encoded) và nâng `fetchFollowingFeed` lên 15 model theo lô 5.
  2. **Tích lũy cộng dồn & lưu bền vững URL**: thêm `UserProfile.vodWebFollowingUrl` (tự đồng bộ QR LAN), chuyển `mergeWebFollowedModels` sang `additive = true` (giới hạn `500` model), cho phép `toggleVodFollowedModel` bỏ theo dõi cả model Web/Máy, nhận mọi URL con hợp lệ khi bấm `✓ Đồng bộ`.
  3. **Thu gọn UI sau khi đồng bộ**: ẩn hoàn toàn khung thẻ đồng bộ lớn khi `webLoggedIn || webCount > 0 || hasSavedWebUrl`, thay bằng cụm nút gọn `↻` / `+5` / `Web` trên Mobile và `+5 trang cũ` trên TV, hiển thị `avatarUrl` thật kèm fallback chữ cái đầu và bỏ giới hạn cứng `30`/`24` video.
- **Thay đổi trong `v4.2.16` (trước đó)**:
  1. **Lưới Poster Native cho `livecamrips.to` (Hướng 3)**: thêm `CustomVodProtocol.LIVECAMRIPS_HTML` và `VodLiveCamRipsAdapter.kt` (`parseList`, `/category/{Cat}/{page}`, `/tag/{slug}/{page}`, `/model/{id}/{slug}`, `POST /search` CSRF, `/video/{id}` + `uqload.vc` + AJAX `/video/{id}/related`, `/models`), tự động nâng cấp nguồn `livecamrips.*` sang `HTML Native`, mở rộng `VodAdultContentFilter.ADULT_URL_TOKENS`.
  2. **Đã theo dõi (Following) 2 chế độ**: `VodFollowedModel` lưu theo `UserProfile.vodFollowedModels` (tự đồng bộ QR LAN Mobile ↔ TV) cho theo dõi cục bộ `/models` + `/model/{id}/{slug}`; kết hợp đồng bộ tài khoản Web qua phiên WebView `CookieManager` (không lưu mật khẩu, best-effort `POST /interactions`).
  3. **Xác minh phiên HTTP 403 trung thực & sửa Ad-Blocker**: không dùng `r.jina.ai` hay bypass ngầm; sửa `isBlockedAdHost`/`isBlockedAdRequest` trong `VodEmbedPlayerOverlay.kt` chỉ kiểm tra **host** (hết chặn nhầm `/website/Chaturbate` & `/website/Stripchat`), thêm `verifyActionLabel`/`onVerifyDone` trên `BrowseSpaTopBar`.
  4. **Giao diện Mobile & Android TV**: tạo `MobileVodLiveCamRipsComponents.kt` và `TvVodLiveCamRipsComponents.kt`, nối vào `MobileVodScreen.kt`, `MobileVodDetailScreen.kt`, `TvVodCinematicComponents.kt`, `TvVodOverlay.kt`, `TvVodDetailOverlay.kt`.
- **Thay đổi trong `v4.2.15` (trước đó)**:
  1. Thiết kế lại cụm **`Nguồn API khác`** & **`Luồng phát (N)`** trên Mobile & TV; sửa cắt cụt **`Tập (171)`**, **`Toàn màn hình`** và remark không còn vỡ dấu ngoặc.
  2. **Tự động chuyển luồng phát tức thì** khi luồng hiện tại chết (`SlotPlaybackState.lastFailedStreamUrl` / `streamErrorCount` → `failedStreamUrls` trên Mobile & `failedVodStreamUrls` trong `TvRootScreen` trên TV).
  3. **Sửa lỗi thanh điều hướng dưới che `MobileQrScannerOverlay` & `MobileVodSourceManagerModal`** (`onOverlayVisibilityChanged` bao gồm đủ `showSourceDialog`, `showQuickSourceSheet`, `showFilterDialog`, `showSecurityDialog`, reset ở `DisposableEffect.onDispose`, tăng `contentPadding` đáy `32.dp`).
  4. **Đánh dấu nguồn 18+ thủ công** song song tự nhận diện (`VodApiSource.manualAdultOverride: Boolean? = null`, `setVodSourceAdultMark`, badge `18+` đỏ / `18+?` vàng, tách riêng `isKidsProfile` khỏi `hideAdultContent`, công tắc trên Thêm/Sửa nguồn Mobile & nút D-Pad trên TV).
  5. **Tích hợp nguồn WebView / SPA trên 1 lõi duy nhất (không tạo hệ thống WebView thứ 2)**: thêm `CustomVodProtocol.WEB_SPA`, helper thuần Kotlin `VodWebPageResolver.kt` (`player.php`, `vscloud.club`, `data-video` Base64 → `emb.cd-vs.com`, `iframejav`/`xhamster`, `.vl` HLS, guard trang cha `ditnhau`), ép `MimeTypes.APPLICATION_M3U8` trong `TvPlayerController.kt`, nâng cấp `VodEmbedPlayerOverlay.kt` (2 chế độ `PLAYER`/`BROWSE_SPA`, third-party cookie, lifecycle `ON_PAUSE/ON_RESUME`, 28+ ad-hosts, `JS_SPA_CLEANER`/`JS_PLAYER_BOOSTER`, Sniffer bắt `.vl`), và mở rộng `fetchVodRepoPreview()` hỗ trợ thêm schema `B_lay_duoc_stream_truc_tiep` / `A_phai_dung_webview` (tự gắn `18+` + chặn search/failover vào `WEB_SPA`).
  6. **Hotfix `v4.2.15`**: chặn script/banner tự host & sửa deadlock popup `C168` / `#age-gate` (`inert`) trên `vnphich.com`; gom 3 header `WEB_SPA` Mobile thành 1 hàng gọn `BrowseSpaTopBar` phía trên WebView; thêm `.clipToBounds()` + nâng cấp `JS_ISOLATE_PLAYER` chờ player JS dựng trễ; khử trùng `[WebView]` badge & tự co `effectiveEpCols` cho phim 1–2 tập; sửa báo giả chặn quảng cáo trên NguonC (`streamc.xyz`) bằng cách gỡ selector mồi `.ad`/`.adsbox`, thêm `isAntiAdblockEmbedPage()` tách `GOOGLE_BAIT_DOMAINS` + `JS_SOFT_AUTOPLAY` và trả `application/javascript` cho `.js` bị chặn; thêm `probeHttpRaw()` nhận diện trang HTML (`200`/`403`/`503`) là `WEB_SPA` (hết lỗi `<!DOCTYPE`), lưu `protocolHint` + công tắc `Chế độ duyệt Web (WebView)` trên Mobile & TV, và nhận diện iframe `uqload` trong `VodWebPageResolver.kt`.
- **Kết quả kiểm chứng cục bộ gần nhất**:
  - `assembleMobileDebug assembleTvDebug` → **`BUILD SUCCESSFUL`** (1m 50s).
  - `dexdump.exe` (`C:\Android\build-tools\37.0.0\dexdump.exe`):
    - `app-mobile-debug.apk`: `13,573` methods, max `232` regs, **`>= 240: 0`**
    - `app-tv-debug.apk`: `11,015` methods, max `234` regs, **`>= 240: 0`**

---

## 2. Bản đồ kiến trúc & tệp cốt lõi

### Shared Core (`android-app/app/src/main/java/com/quangln/tv/`)
- `core/player/TvPlayerController.kt` — Media3 ExoPlayer 1.5.1, `SlotPlaybackState` (kèm `lastFailedStreamUrl`, `streamErrorCount`, `failoverMessage`), Watchdog Fail-Fast, GPU Upscaler GLES, Multi-Window.
- `core/vod/VodModels.kt` — `VodApiSource` (`manualAdultOverride`), `VodSourceGroup` (6 nhóm: `VIETSUB`, `ANIME`, `TVSHOW`, `ADDON`, `CUSTOM`, `ADULT18`), `CustomVodProtocol` (`MACCMS`, `KKPHIM_REST`, `NGUONC_REST`, `STREMIO_ADDON`, `WP_REST`, `WEB_SPA`), `VodItem.toPlaybackChannel`.
- `core/vod/VodRepository.kt`, `VodWpRestAdapter.kt`, `VodWebPageResolver.kt`, `VodViewModel.kt` — Tải/lọc/gộp đa nguồn, Stremio L1+L2 (lazy episodes, xếp `Season >= 1` trước `Season 0`, gộp chéo stream addon, fallback Cinemeta, Season Picker, `/subtitles/`), WP-REST 4 dạng, `WEB_SPA` & resolver trang chi tiết (`player.php`, `vscloud.club`, `cd-vs`, `ditnhau` guard, `.vl`), tìm kiếm song ngữ.
- `core/vod/VodAdultContentFilter.kt` — Tự nhận diện (`isAutoDetectedAdultSource`) + override thủ công (`manualAdultOverride`) cho 18+, mục `scan:quay-len` (`Quay lén`).
- `core/vod/VodVietnameseTranslator.kt`, `VodFavorites.kt` — Việt hóa 2 tầng & Phim yêu thích theo hồ sơ.
- `core/vod/VodAudioLookAheadEngine.kt`, `VodSubtitleController.kt`, `VodDubbingEngine.kt`, `core/player/LiveTvVietsubController.kt`, `LiveAudioTapProcessor.kt`, `LiveAudioAsrClient.kt` — Vietsub & Thuyết minh AI Hybrid 3 lớp (`PP4`) cho VOD + Vietsub Live TV Hybrid 2 tầng (`Hướng 4`).
- `ui/shared/QuanglnViewModel.kt` — Quản lý nguồn VOD (`addVodSource`, `updateVodSource`, `setVodSourceAdultMark`, `cycleVodSourceGroup`), hồ sơ, khóa PIN 6 số, ẩn/hiện 18+, LAN TV Companion Sync.
- `ui/shared/VodEmbedPlayerOverlay.kt` — WebView Player + Sniffer (`m3u8` / `mp4` / `googlevideo`) + Ad-Blocker.

### Android Mobile (`android-app/app/src/mobile/java/com/quangln/tv/ui/mobile/`)
- `MobileVodScreen.kt` — Tab Phim VOD, quản lý modal & bottom-nav visibility, instant auto-failover.
- `MobileVodDetailScreen.kt` — Trang chi tiết phim, player 16:9 / fullscreen / xoay kiểu Cốc Cốc, `MobileVodAltSourcesBar` (`Nguồn API khác`), `MobileVodStremioStreamBar` (`Luồng phát (N)` + `MobileVodStreamCard`).
- `MobileVodCinematicComponents.kt`, `MobileVodExoPlayerBox.kt` — UI Cinematic Glass & trình phát ExoPlayer Mobile.
- `MobileVodSourceManager.kt`, `MobileVodRepoImportTab.kt` — Trung tâm nguồn phim, nhập `vod_repo.json` / Stremio `manifest.json`, badge `18+` / `18+?`, chip & công tắc gắn dấu 18+.
- `MobileQrScannerOverlay.kt`, `MobileVodSubtitleModal.kt` — Quét QR CameraX + ZXing, tùy chỉnh phụ đề/thuyết minh.

### Android TV (`android-app/app/src/tv/java/com/quangln/tv/ui/tv/`)
- `TvRootScreen.kt` — Điều phối phát TV & VOD, OSD, instant auto-failover cho `isMultiStreamMirror`.
- `TvVodOverlay.kt`, `TvVodDetailOverlay.kt` — Kho phim 10-foot, `TvVodPlaybackSession` (`isMultiStreamMirror`), `TvVodStremioStreamBar`.
- `TvVodCinematicComponents.kt` — Hero spotlight, bộ lọc quốc gia & combobox năm tối ưu tương phản D-Pad.
- `TvVodSourceManagerOverlay.kt`, `TvVodRepoComponents.kt`, `TvVodSubtitleOverlay.kt` — Quản lý nguồn + QR LAN + nút D-Pad `Đánh dấu 18+`.

### Pipeline & Tài liệu
- `pipeline/live_whisper_server.py` — Server Whisper LAN trả về `segments` kèm timestamp.
- `CHANGELOG.md`, `README.md`, `docs/`.

---

## 3. Quy trình build, kiểm thử & phát hành (Bắt buộc)
1. **Build cục bộ nhanh** (chỉ build Debug, KHÔNG tự ý build Release R8 local trừ khi user yêu cầu):
   ```powershell
   Set-Location "d:\APP MOBILE\QUANGLN TV\android-app"; .\gradlew.bat assembleMobileDebug assembleTvDebug --max-workers=2 --console=plain
   ```
2. **Release APK (R8)**: Để **GitHub Actions** build khi push tag `vX.Y.Z`.
3. **Quét thanh ghi DEX (`< 240` regs)**: Luôn chạy `dexdump.exe` (`C:\Android\build-tools\*\dexdump.exe`) trên cả `app-mobile-debug.apk` và `app-tv-debug.apk`, đảm bảo **0 method `>= 240` regs** trong `Lcom/quangln/tv/` (phòng lỗi `VerifyError`).
4. **Không tự ý commit / push / tạo tag**: Chỉ thực hiện khi người dùng yêu cầu rõ. Trên Windows PowerShell 5.1, push bằng `cmd /c "git push ..."`.
5. **Bảo mật tệp nhạy cảm**: Tuyệt đối không commit `*.keystore`, `*.jks`, `keystore.properties`, `*PRIVATE*.txt`, `hs_err_*.log`, `replay_*.log`.

---

## 4. Quy tắc kỹ thuật & bẫy cần tránh
- **Shell**: Windows PowerShell 5.1 — không dùng `&&` hoặc `||`; dùng `;` và kiểm tra `$LASTEXITCODE`.
- **Media3**: Chỉ dùng `androidx.media3.*` (không dùng ExoPlayer2 cũ).
- **Android ICU Regex**: Mọi `Regex(...)` trong Kotlin phải escape ký tự đặc biệt `[`, `]`, `{`, `}`, `)` (từng gây crash `PatternSyntaxException` trên `v4.2.9`).
- **Compose for TV (`TvSurface`)**: `TvSurface` không lan truyền `LocalContentColor` của Material3 — luôn truyền tường minh `color` / `tint` cho `Text` và `Icon` bên trong `TvSurface`.
- **Tên trường dễ nhầm**:
  - `LiveTvVietsubConfig` dùng `asrEngineId` (không phải `engineId`).
  - `SlotPlaybackState` không có trường `error` — dùng `failoverMessage`, `lastFailedStreamUrl`, `streamErrorCount`.
- **Tách `isKidsProfile` và `hideAdultContent`**: Profile người lớn dù đang tắt hiển thị 18+ vẫn phải gắn dấu `18+` được cho nguồn mới thêm; chỉ `ProfileMode.KIDS` mới ẩn toàn bộ điều khiển 18+.
- **Giao tiếp**: Trả lời ngắn gọn bằng tiếng Việt, gắn link `file:///` bấm được cho mọi tệp được nhắc tới.
- **Bảo trì bộ nhớ**: Sau mỗi lần phát hành hoặc thay đổi kiến trúc lớn, cập nhật lại `GEMINI.md` và `CHANGELOG.md`.
