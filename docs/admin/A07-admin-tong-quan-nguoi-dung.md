# A07 · Admin: trang Tổng quan và Người dùng

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** A05, A06 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem Q1, Q4, §4.4, §6.

## Tổng quan (`/`)
Xếp từ trên xuống theo mức độ cần chú ý:
1. **Việc cần xử lý:** thẻ "3 báo cáo chờ xử lý", "7 người chờ vào nhóm". Bấm vào mở đúng danh sách đã lọc. Không có việc thì hiện "Không có việc nào đang chờ".
2. **Số liệu:** người dùng, nhóm, bài viết, cuộc họp; mỗi thẻ có tổng, số mới, % thay đổi. `change = null` thì không hiện %.
3. **Một biểu đồ** theo ngày, đổi được loại số liệu; chọn kỳ 7/30/90 ngày.
4. **Đang họp** và dung lượng bản ghi (giữ từ `MeetingStats`).

Xoá toàn bộ số liệu viết cứng, "Course Enrollments" và bảng "Recent Users".

## Danh sách người dùng (`/users`)
- **Cột:** người dùng (avatar, tên, email), ngày tham gia, số bạn, trạng thái.
- **Lọc:** trạng thái (Hoạt động, Bị khoá), khoảng ngày tham gia.
- **Nút chính:** "Thêm người dùng". Bên cạnh: "Xuất CSV".
- **`⋯` mỗi dòng:** Xem, Sửa, Khoá/Mở khoá, Đặt lại mật khẩu, Đăng xuất mọi thiết bị, Xoá.
- **Chọn nhiều dòng:** Khoá, Mở khoá, Xoá. Xong thì báo "Đã khoá 9/10", kèm danh sách dòng lỗi.

## Chi tiết người dùng (`/users/:id`)
- Đầu trang: thông tin, trạng thái. Nếu bị khoá thì hiện khung đỏ gồm lý do, hạn, người khoá và nút "Mở khoá".
- Hàng số liệu từ `/summary`; bấm vào số thì mở tab tương ứng.
- **Tab:** Nhóm, Bài viết, Bạn bè, Đã chặn (dùng lại `UserRelations`), Báo cáo (`VIEW_ABUSE_REPORTS`), Lịch sử xử lý (`VIEW_AUDIT_LOGS`).

## Hai hộp thoại quan trọng
- **Khoá:** chọn 1 ngày, 7 ngày, 30 ngày hoặc "Đến khi mở lại"; lý do bắt buộc, có vài lý do gợi ý sẵn. Ghi rõ: "Người dùng sẽ bị đăng xuất ngay và **nhìn thấy lý do này** khi đăng nhập."
- **Đặt lại mật khẩu:** xác nhận xong hiện mật khẩu tạm kèm nút sao chép và dòng "Mật khẩu này chỉ hiện một lần". Đóng hộp thoại thì xoá khỏi bộ nhớ.

## Kiểm tra
- Số trên Tổng quan khớp API; không còn số viết cứng (`grep` trong code).
- Khoá, mở, đặt lại mật khẩu, thao tác hàng loạt, xuất CSV đều chạy.
- Vai trò chỉ có `VIEW_USERS`: không thấy nút thao tác nào.
