# V-TV Pro Studio v3.0 — Tài liệu Hệ thống Thiết kế (Design System)

## 1. Bảng màu Dark Mode chuẩn OLED (Material 3)
| Token | Mã màu | Vai trò |
| :--- | :--- | :--- |
| `Background-950` | `#020617` | Nền ứng dụng chính, tối ưu màn hình AMOLED & TV |
| `Surface-900` | `#0F172A` | Thẻ kênh, thanh điều khiển, cửa sổ nổi Glassmorphism |
| `Surface-800` | `#1E293B` | Trạng thái hover / thẻ đang chọn |
| `Primary-Cyan` | `#22D3EE` | Điểm nhấn chính, viền Focus Android TV, ô đang phát âm thanh |
| `Secondary-Indigo` | `#6366F1` | Gradient nút chính, biểu đồ phụ trợ |
| `Success` | `#10B981` | Trạng thái luồng LIVE ổn định / Auto-Failover thành công |
| `Warning` | `#F59E0B` | Cảnh báo Timeout / Fail-Fast / Nhãn 4K |
| `Danger` | `#EF4444` | Trạng thái ghi hình DVR (`● REC`) & Lỗi HTTP |

## 2. Quy chuẩn Đa Cửa Sổ (Multi-Window Breakpoints)
1. **Điện thoại dọc (`< 600dp`):**
   - Tối đa 1 ô video 16:9 hoặc 2 ô xếp dọc (Split Top/Bottom).
   - Cho phép thu gọn thành **Picture-in-Picture (PiP)** khi chuyển sang màn hình khác hoặc bấm Home.
2. **Máy tính bảng & Điện thoại xoay ngang (`600dp – 1024dp`):**
   - Hỗ trợ 2 ô song song (50/50) hoặc 1 ô lớn + ngăn kéo kênh trượt phải.
3. **Android TV / Desktop Studio (`>= 1024dp`):**
   - Hỗ trợ đầy đủ lưới **1 Ô / 2 Ô / 1+2 Ô / 4 Ô (2×2)**.
   - Viền Focus D-Pad tối thiểu `3dp` màu `#22D3EE`, phóng to thẻ `scale(1.025)` kèm đổ bóng phát sáng (`glow`) để dễ nhìn từ khoảng cách 3 mét (10-foot UI).
