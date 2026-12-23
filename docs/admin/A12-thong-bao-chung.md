# A12 · Thông báo chung cho toàn hệ thống (tuỳ chọn)

> **Repo:** cả 3 · **Cần xong trước:** A10 · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §4.2, §4.3 (dòng A12).

## Mục tiêu
Admin đăng thông báo ngắn (bảo trì, nghỉ lễ, quy định mới); mọi người dùng thấy dải thông báo trên đầu web.

## Việc cần làm
1. **Backend:** migration §2.3, quyền `PERM_MANAGE_ANNOUNCEMENTS`, CRUD cho admin có ghi nhật ký. `GET /v1/announcements/active` trả tối đa 3 thông báo đang trong thời gian hiệu lực, `WARNING` trước, cache 60 giây.
2. **Admin:** tab "Thông báo chung" trong Hệ thống: tiêu đề, nội dung, mức độ, thời gian bắt đầu/kết thúc, có xem trước. Trạng thái tự tính: Sắp hiện, Đang hiện, Đã hết.
3. **Web người dùng:** dải thông báo dưới header, tắt được từng thông báo (nhớ trong `localStorage` theo `id`). **Không hiện** trong phòng họp. Nội dung là chữ thuần.

## Kiểm tra
- Hẹn giờ bắt đầu và kết thúc đúng múi giờ Việt Nam.
- Tắt thông báo rồi tải lại trang: không hiện lại.
- Build cả 3 repo xanh.
