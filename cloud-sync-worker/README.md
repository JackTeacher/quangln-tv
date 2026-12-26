# QUANGLN TV Cloud Sync Worker (100% Free Tier, Zero-Knowledge E2EE)

Backend đồng bộ xuyên Internet miễn phí dùng **Cloudflare Workers Free** + **Cloudflare D1 (SQLite) Free**:
- **Không tốn phí**: 100.000 request/ngày (Workers Free), 5M row reads & 5 GB storage (D1 Free), domain `*.workers.dev` miễn phí.
- **Bảo mật Zero-Knowledge E2EE**: thiết bị tự dẫn xuất 2 khóa độc lập bằng `PBKDF2-HMAC-SHA256` (100.000 vòng) — server chỉ lưu bản hash lần hai của `authVerifier` và dữ liệu mã hóa `AES-256-GCM`.
- **Quét QR đăng nhập TV**: dùng trao đổi khóa `ECDH P-256` tạm thời để bọc khóa `e2eeKey` chuyển trực tiếp từ điện thoại sang TV (mã dùng 1 lần, hết hạn sau 5 phút).
