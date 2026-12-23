# A05 · Backend: số liệu tổng quan thật và tìm kiếm chung

> **Repo:** `edu-social-media` · **Cần xong trước:** A04 · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §4.2 (dòng A05), §4.4 (OverviewDto).

## Mục tiêu
Thay số liệu giả trên dashboard bằng số thật, trong **một** lần gọi API. Cho header một ô tìm kiếm dùng được.

## Việc cần làm
1. **`GET /v1/admin/overview?days=`** (chỉ nhận 7, 30, 90):
   - `totals`: tổng, số mới trong kỳ, và % so với kỳ liền trước cùng độ dài. Kỳ trước bằng 0 → `change = null`.
   - `todo`: báo cáo đang mở, thành viên nhóm chờ duyệt, tài khoản sắp hết hạn khoá trong 24 giờ.
   - `daily`: `GROUP BY` ngày theo múi giờ `Asia/Ho_Chi_Minh`; ngày trống trả 0.
   - Phần nào account không có quyền xem → `null`, và **không chạy** truy vấn đó.
   - Cache 60 giây trong bộ nhớ theo `days`. Cache số liệu gốc, lọc quyền sau.
2. **`GET /v1/admin/search?q=`:**
   - `q` ít nhất 2 ký tự. Tìm người dùng (tên, email), nhóm (tên), cuộc họp (mã, tiêu đề).
   - Mỗi loại tối đa 5 dòng: `{ type, id, title, subtitle, avatar }`. Chỉ tìm loại có quyền xem.
   - Dùng `QueryUtil.escapeLike`.

## Kiểm tra
- Đối chiếu số liệu bằng SQL trên DB thử.
- Account chỉ có `VIEW_GROUPS`: `totals.users = null`, tìm kiếm không trả người dùng.
- Tìm `%` không trả về toàn bộ dữ liệu.
