# A09 · Admin: Bài viết và Báo cáo

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** A04, A06 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem Q6, Q9, §4.2, §6.

## Bài viết (`/posts`)
- **2 tab:** Cá nhân (`VIEW_POSTS`), Trong nhóm (`VIEW_GROUPS`).
- **Cột:** nội dung rút gọn kèm ảnh nhỏ, tác giả, nhóm hoặc chế độ xem, ngày đăng, trạng thái.
- **Lọc:** tác giả (`RemoteSelect`), trạng thái, chế độ xem.
- Bấm một dòng mở **khung xem bên phải**, có đủ ảnh/video và các nút Ẩn/Hiện, Xoá, "Xem tác giả".
- Chọn nhiều dòng: Ẩn, Hiện, Xoá.
- Bỏ form "tạo bài thay người dùng" và ô đổi tác giả. Nội dung hiển thị dạng chữ thuần, không render HTML.

## Báo cáo (`/reports`)
Màn hình 2 cột: trái là hàng chờ, phải là chi tiết. Trên màn hẹp thì mở chi tiết thành trang riêng.

- **Hàng chờ:** loại, nội dung rút gọn, số người báo cáo, lý do nhiều nhất, thời gian chờ. Tab "Đang chờ" và "Đã xử lý".
- **Chi tiết:** nội dung bị báo cáo, chủ nội dung (kèm số lần bị báo cáo trước đây), danh sách từng báo cáo.
- **Tối đa 4 nút,** chỉ hiện nút hợp với loại và quyền:

| Nút | `action` | Hỏi thêm |
|---|---|---|
| Bỏ qua | `DISMISS` | Không |
| Ẩn nội dung | `HIDE_CONTENT` | Xác nhận |
| Xoá nội dung | `DELETE_CONTENT` | Xác nhận, nhắc là lấy lại được từ Thùng rác |
| Khoá người dùng | `LOCK_USER` | Hộp thoại khoá của A07 |

- Xử lý xong **tự chuyển sang mục kế tiếp** và giảm số trên menu.
- `REPORT_ALREADY_HANDLED`: báo "Người khác đã xử lý mục này" và tải lại hàng chờ.

## Kiểm tra
- Xử lý liên tiếp 5 báo cáo mà không cần quay lại danh sách.
- Ẩn bài rồi vào web người dùng: người khác không thấy bài.
- `npm run build` xanh.
