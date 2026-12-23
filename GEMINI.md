# QUANGLN TV — Ngữ cảnh dự án (Project Memory)

> Tệp này được Antigravity **tự động nạp** vào mọi cuộc trò chuyện trong workspace `D:\APP MOBILE\QUANGLN TV\`.
> Cập nhật mục **Trạng thái hiện tại** mỗi khi phát hành phiên bản mới hoặc thay đổi kiến trúc quan trọng.

---

## 1. Thông tin dự án & Repository
- **Ứng dụng**: **QUANGLN TV** (`com.quangln.tv`) — Tác giả: **Lương Ngọc Quảng**.
- **Nền tảng**: 2 flavor **Android Mobile / Tablet** (`src/mobile`) và **Android TV / TV Box** (`src/tv`) dùng chung lõi (`src/main`).
- **Workspace**: `D:\APP MOBILE\QUANGLN TV\` (Gradle root: `D:\APP MOBILE\QUANGLN TV\android-app\`).
- **GitHub**: `https://github.com/JackTeacher/quangln-tv` (OTA qua GitHub Pages + GitHub Actions build Release APKs).
- **Phiên bản đã phát hành trên GitHub**: **`v4.2.23`** (`versionCode = 29`).
- **Thay đổi trong `v4.2.23` (mới nhất)**:
  1. **Xem trước video 2 tầng dạng lưới `2×3` (`VodVideoPreviewEngine.kt`, `VodModels.kt`, adapter HTML Native)**: thêm `previewStoryboardUrl`; **Tầng 1** trích URL storyboard/poster từ HTML & script đóng gói (`p,a,c,k,e,d`); **Tầng 2** tự lấy 6 khung hình (`10%, 26%, 42%, 58%, 74%, 90%`) từ HLS (biến thể thấp nhất, 2 lô × 3 segment ≤ 2 MB) hoặc MP4 (`MediaMetadataRetriever`), lọc khung tối (`luma < 18`), scale ≤ `320×180` JPEG 78, cache đĩa `vod_preview_grids` (LRU 40 video).
  2. **Điều phối tua mốc & UI Mobile / Android TV**: thêm `seekToPositionMs()` trong `TvPlayerController.kt`, `detailPreview`/`detailPreviewLoading`/`loadDetailPreview()` trong `VodViewModel.kt`, hiển thị lưới `2×3` chạm tua mốc (`pendingSeekMs`) / Fit storyboard trên Mobile (`MobileVodDetailScreen.kt`, `MobileVodScreen.kt`) và `TvVodDetailPreviewSection` D-Pad trên TV (`TvVodDetailOverlay.kt`, `TvVodOverlay.kt`).
- **Thay đổi trong `v4.2.22` (trước đó)**:
  1. **Bộ lọc theo nền tảng website (`/website/{Site}/{page}`) cho nguồn HTML Native**: thêm `VOD_LCR_WEBSITE_PREFIX` + danh sách nền tảng mặc định trong `VodModels.kt`, nhánh lọc & phân trang `loadMore` trong adapter HTML Native, `activeWebsiteFilter`/`availableWebsites`/`selectWebsiteFilter()`/`clearWebsiteFilter()` trong `VodViewModel.kt` (tự gom thêm nền tảng mới phát hiện từ `siteName`).
  2. **Giao diện Mobile & Android TV**: thêm dải chip cuộn ngang lọc nền tảng website trên Mobile (cập nhật tiêu đề lưới, mở khóa nhánh `/models` khi lọc) và hàng nút D-Pad trên Android TV kèm phím `Back`/`Escape` bỏ lọc.
- **Thay đổi trong `v4.2.21` (trước đó)**:
  1. **Sửa lỗi không tải được video khi bấm vào mục chưa theo dõi** từ tab Danh sách (`/models`): thêm điều kiện `activeModelFilter == null && activeTagFilter.isNullOrBlank()` trước nhánh tải `/models` trong `VodViewModel.refresh()`, bổ sung stale-response guard cho `activeModelFilter`, `activeTagFilter`, `keyword`, fallback `GET /search/<slug>` khi `/model/<rest>` lỗi/rỗng (giữ nguyên luồng xác minh HTTP 403), và bảo vệ slug kết thúc bằng số trong `stripPagingFromPath()`.
  2. **Làm sạch tài liệu công khai**: gỡ toàn bộ tên miền/từ khóa nhạy cảm khỏi `CHANGELOG.md`, `pipeline/dist/version.json` và `GEMINI.md`.
- **Thay đổi trong `v4.2.20` (trước đó)**:
  1. **Tải hết video khi bấm 1 mục đang theo dõi**: thêm `ModelVideosPage`, `fetchModelVideosPage(...)`; `loadFollowingFeed()` hiện trang 1 ngay rồi gom nền tối đa 25 trang (chống trùng `id`/lặp `htmlHash`).
  2. **Phân trang lưới theo trang (`16 video/trang`)**: thêm `FOLLOWING_GRID_PAGE_SIZE = 16`, `followingWebPageCache`, `selectFollowingFeedPage(...)`, thanh phân trang `MobileVodFollowingPaginationBar` (`‹ 1 2 3 4 5 ›`) và nút D-Pad TV tương ứng.
  3. **Sửa lỗi `✓ Đang theo dõi` giả trong `/models`**: thêm `isFollowingPageUrl()`, `getHtmlWithUrl()` kiểm tra URL sau redirect, `sliceFigureCardBlock()`, `figureCardsOnly = true` khi quét/đồng bộ trang theo dõi, gỡ đường dẫn trùng khỏi danh sách dò và chuyển `Đồng bộ lại` / `✓ Đồng bộ` sang `additive = false` (giữ nguyên mục Trên máy).
  4. **Cân đối thẻ `Tất cả` Mobile**: kích thước `82.dp × 94.dp`, vòng số `38.dp`, 3 dòng căn giữa và đưa `webStatusNote` xuống dưới hàng nút.
- **Thay đổi trong `v4.2.19` (trước đó)**:
  1. **Đồng bộ nâng cấp nguồn HTML Native (`VodRepository.kt`, `VodViewModel.kt`, adapter HTML Native)**: chuyển tìm kiếm sang `GET /search/<kw>`, sửa payload `POST /interactions` (`type=follow`, `action`, `modelid`), sửa `buildCanonicalThumbUrl`, player nhúng đa host + trích xuất title/topic, `htmlHash` chống lặp trang, `HREF_BEFORE_REL_NEXT_REGEX` trong `crawlModelsAcrossPages`, kiểm tra `capturedPageUrl` khi sync DOM WebView, tách `generalSearchMatchedModels` khỏi `modelSearchResults` & thêm stale-response guards.
  2. **Hoàn thiện phân trang `/models` & nhánh tìm kiếm HTML Native**: thêm `DiscoverModelsPage`, `fetchDiscoverModelsPage`, `loadMoreDiscoverModels`, nút `Tải thêm trang N` trên Mobile (kèm empty/retry) & Android TV; thêm nhánh `isHtmlNativeSource` riêng trong `executeSingleSourceSearch()` (bắt đúng HTTP 403, giữ phân trang thật) và bỏ dịch tự động ở `loadMore()`.
  3. **Avatar & điều hướng D-Pad TV**: hiển thị avatar thật kèm fallback chữ cái đầu trên danh sách, trang chi tiết Mobile/TV và banner lọc trên TV; đưa hộp kết quả khớp ra ngoài `when` trên Mobile; đồng bộ xử lý `Back`/`Escape`, restore focus, `onClearModelProfile` và `onClearTagFilter` trên TV.
- **Thay đổi trong `v4.2.18` (trước đó)**:
  1. **Sửa quét trang theo dõi (`/followed`)**: thêm `onVerifyDoneWithHtml` đọc trực tiếp DOM HTML (`document.documentElement.outerHTML`) trong `VodEmbedPlayerOverlay.kt`, ưu tiên `capturedHtml` trong `syncWebFollowedModels`, đưa `/followed` lên đầu & bỏ dừng sớm, mở `$origin/followed` mặc định, sửa `REL_NEXT_REGEX` (hỗ trợ cả `href` trước `rel="next"`), thêm fallback path `/{page}` và `MODEL_SLUG_ONLY_REGEX`.
  2. **Tìm kiếm theo tên (Mobile & Android TV)**: thêm `searchModels` (`GET /models?search=` + `POST /search` CSRF), `searchModelsByName`/`clearModelSearch`, tự trích dải kết quả khớp khi tìm chung; bổ sung giao diện tìm kiếm tương ứng trên Mobile & TV.
- **Thay đổi trong `v4.2.17` (trước đó)**:
  1. **Feed Following trực tiếp (`loadMore` vô hạn) & quét theo lô `+5 trang`**: thêm `FollowingFeedPage`, `fetchWebFollowingFeedPage(...)` (1 request/trang, regex phân trang không giới hạn số trang), `scanFollowingModelsBatch(...)`, `loadMoreFollowingFeed`, `scanMoreFollowingModels`, mở rộng `MODEL_LINK_REGEX` (slug có `.`/URL-encoded) và nâng `fetchFollowingFeed` lên 15 mục theo lô 5.
  2. **Tích lũy cộng dồn & lưu bền vững URL**: thêm `UserProfile.vodWebFollowingUrl` (tự đồng bộ QR LAN), chuyển `mergeWebFollowedModels` sang `additive = true` (giới hạn `500` mục), cho phép `toggleVodFollowedModel` bỏ theo dõi cả mục Web/Máy, nhận mọi URL con hợp lệ khi bấm `✓ Đồng bộ`.
  3. **Thu gọn UI sau khi đồng bộ**: ẩn hoàn toàn khung thẻ đồng bộ lớn khi `webLoggedIn || webCount > 0 || hasSavedWebUrl`, thay bằng cụm nút gọn `↻` / `+5` / `Web` trên Mobile và `+5 trang cũ` trên TV, hiển thị `avatarUrl` thật kèm fallback chữ cái đầu và bỏ giới hạn cứng `30`/`24` video.
- **Thay đổi trong `v4.2.16` (trước đó)**:
  1. **Lưới Poster HTML Native (Hướng 3)**: thêm chế độ HTML Native hỗ trợ `parseList`, phân trang `/category/{Cat}/{page}`, `/tag/{slug}/{page}`, trang chi tiết, `POST /search` CSRF, player nhúng chuyển luồng HLS + AJAX `/video/{id}/related`, `/models`, mở rộng bộ từ khóa lọc trong `VodAdultContentFilter.ADULT_URL_TOKENS`.
  2. **Đã theo dõi (Following) 2 chế độ**: `VodFollowedModel` lưu theo `UserProfile.vodFollowedModels` (tự đồng bộ QR LAN Mobile ↔ TV) cho theo dõi cục bộ; kết hợp đồng bộ tài khoản Web qua phiên WebView `CookieManager` (không lưu mật khẩu, best-effort `POST /interactions`).
  3. **Xác minh phiên HTTP 403 trung thực & sửa Ad-Blocker**: không bypass ngầm; sửa `isBlockedAdHost`/`isBlockedAdRequest` trong `VodEmbedPlayerOverlay.kt` chỉ kiểm tra **host**, thêm `verifyActionLabel`/`onVerifyDone` trên `BrowseSpaTopBar`.
  4. **Giao diện Mobile & Android TV**: nối đầy đủ các component HTML Native vào `MobileVodScreen.kt`, `MobileVodDetailScreen.kt`, `TvVodCinematicComponents.kt`, `TvVodOverlay.kt`, `TvVodDetailOverlay.kt`.
- **Thay đổi trong `v4.2.15` (trước đó)**:
  1. Thiết kế lại cụm **`Nguồn API khác`** & **`Luồng phát (N)`** trên Mobile & TV; sửa cắt cụt **`Tập (171)`**, **`Toàn màn hình`** và remark không còn vỡ dấu ngoặc.
  2. **Tự động chuyển luồng phát tức thì** khi luồng hiện tại chết (`SlotPlaybackState.lastFailedStreamUrl` / `streamErrorCount` → `failedStreamUrls` trên Mobile & `failedVodStreamUrls` trong `TvRootScreen` trên TV).
  3. **Sửa lỗi thanh điều hướng dưới che `MobileQrScannerOverlay` & `MobileVodSourceManagerModal`** (`onOverlayVisibilityChanged` bao gồm đủ `showSourceDialog`, `showQuickSourceSheet`, `showFilterDialog`, `showSecurityDialog`, reset ở `DisposableEffect.onDispose`, tăng `contentPadding` đáy `32.dp`).
  4. **Đánh dấu nguồn 18+ thủ công** song song tự nhận diện (`VodApiSource.manualAdultOverride: Boolean? = null`, `setVodSourceAdultMark`, badge `18+` đỏ / `18+?` vàng, tách riêng `isKidsProfile` khỏi `hideAdultContent`, công tắc trên Thêm/Sửa nguồn Mobile & nút D-Pad trên TV).
  5. **Tích hợp nguồn WebView / SPA trên 1 lõi duy nhất (không tạo hệ thống WebView thứ 2)**: thêm `CustomVodProtocol.WEB_SPA`, helper thuần Kotlin `VodWebPageResolver.kt` (giải mã player nhúng đa dạng, `.vl` HLS, guard tránh bắt nhầm trang cha), ép `MimeTypes.APPLICATION_M3U8` trong `TvPlayerController.kt`, nâng cấp `VodEmbedPlayerOverlay.kt` (2 chế độ `PLAYER`/`BROWSE_SPA`, third-party cookie, lifecycle `ON_PAUSE/ON_RESUME`, 28+ ad-hosts, `JS_SPA_CLEANER`/`JS_PLAYER_BOOSTER`, Sniffer bắt `.vl`), và mở rộng `fetchVodRepoPreview()` hỗ trợ thêm schema `B_lay_duoc_stream_truc_tiep` / `A_phai_dung_webview` (tự gắn `18+` + chặn search/failover vào `WEB_SPA`).
  6. **Hotfix `v4.2.15`**: chặn script/banner tự host & sửa deadlock cổng xác nhận độ tuổi / popup quảng cáo; gom 3 header `WEB_SPA` Mobile thành 1 hàng gọn `BrowseSpaTopBar` phía trên WebView; thêm `.clipToBounds()` + nâng cấp `JS_ISOLATE_PLAYER` chờ player JS dựng trễ; khử trùng `[WebView]` badge & tự co `effectiveEpCols` cho phim 1–2 tập; sửa báo giả chặn quảng cáo trên NguonC bằng cách gỡ selector mồi `.ad`/`.adsbox`, thêm `isAntiAdblockEmbedPage()` tách `GOOGLE_BAIT_DOMAINS` + `JS_SOFT_AUTOPLAY` và trả `application/javascript` cho `.js` bị chặn; thêm `probeHttpRaw()` nhận diện trang HTML (`200`/`403`/`503`) là `WEB_SPA` (hết lỗi `<!DOCTYPE`), lưu `protocolHint` + công tắc `Chế độ duyệt Web (WebView)` trên Mobile & TV, và bổ sung nhận diện iframe nhúng trong `VodWebPageResolver.kt`.
- **Kết quả kiểm chứng cục bộ gần nhất**:
  - `assembleMobileDebug assembleTvDebug` → **`BUILD SUCCESSFUL`** (5m 41s).
  - `dexdump.exe` (`C:\Android\build-tools\37.0.0\dexdump.exe`):
    - `app-mobile-debug.apk`: `13,819` methods, max `232` regs, **`>= 240: 0`**
    - `app-tv-debug.apk`: `11,226` methods, max `234` regs, **`>= 240: 0`**

---

## 2. Bản đồ kiến trúc & tệp cốt lõi

### Shared Core (`android-app/app/src/main/java/com/quangln/tv/`)
- `core/player/TvPlayerController.kt` — Media3 ExoPlayer 1.5.1, `SlotPlaybackState` (kèm `lastFailedStreamUrl`, `streamErrorCount`, `failoverMessage`), Watchdog Fail-Fast, GPU Upscaler GLES, Multi-Window.
- `core/vod/VodModels.kt` — `VodApiSource` (`manualAdultOverride`), `VodSourceGroup` (6 nhóm: `VIETSUB`, `ANIME`, `TVSHOW`, `ADDON`, `CUSTOM`, `ADULT18`), `CustomVodProtocol` (`MACCMS`, `KKPHIM_REST`, `NGUONC_REST`, `STREMIO_ADDON`, `WP_REST`, `WEB_SPA`), `VodItem.toPlaybackChannel`.
- `core/vod/VodRepository.kt`, `VodWpRestAdapter.kt`, `VodWebPageResolver.kt`, `VodViewModel.kt` — Tải/lọc/gộp đa nguồn, Stremio L1+L2 (lazy episodes, xếp `Season >= 1` trước `Season 0`, gộp chéo stream addon, fallback Cinemeta, Season Picker, `/subtitles/`), WP-REST 4 dạng, `WEB_SPA` & resolver trang chi tiết, HTML Native & tìm kiếm song ngữ.
- `core/vod/VodAdultContentFilter.kt` — Tự nhận diện (`isAutoDetectedAdultSource`) + override thủ công (`manualAdultOverride`) cho 18+, danh mục lọc mở rộng.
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
