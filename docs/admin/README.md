# Làm lại trang quản trị: bộ prompt

Gộp 15 mục menu thành 7, thêm các chức năng quản lý còn thiếu, và bỏ những chỗ giả hoặc không nên có. Lý do chi tiết ở §0 của `00-hop-dong-chung.md`.

## Cách dùng
Mỗi task một phiên AI: đưa `00-hop-dong-chung.md` cùng một file task. Làm trên nhánh `feature/admin` cắt từ `main` ở mỗi repo; xong thì merge vào `main` rồi xoá nhánh.

## Thứ tự
| Task | Repo | Cần trước | Xong thì có |
|---|---|---|---|
| A01 Nền móng | backend | – | Nhật ký thao tác, tổng số dòng thật |
| A02 Người dùng, tài khoản | backend | A01 | Khoá có thời hạn, đặt lại mật khẩu, hàng loạt, CSV |
| A03 Nội dung, thùng rác | backend | A01 | Ẩn có hiệu lực thật, duyệt thành viên, khôi phục |
| A04 Báo cáo | backend | A02, A03 | Nhận và xử lý báo cáo vi phạm |
| A05 Tổng quan, tìm kiếm | backend | A04 | Số liệu thật, tìm kiếm chung |
| A06 Khung giao diện | admin | A02, A05 | Menu 7 mục, bảng dùng chung, tự làm mới token |
| A07 Tổng quan, Người dùng | admin | A05, A06 | 2 trang dùng nhiều nhất |
| A08 Nhóm học | admin | A03, A06 | 7 trang cũ gộp thành 1 |
| A09 Bài viết, Báo cáo | admin | A04, A06 | Kiểm duyệt nhanh |
| A10 Hệ thống, Cuộc họp | admin | A02, A03, A06 | Vai trò dạng lưới, nhật ký, thùng rác |
| A11 Nút báo cáo | web người dùng | A02, A04 | Người dùng gửi được báo cáo, tự đổi mật khẩu |
| A12 Thông báo chung (tuỳ chọn) | cả 3 | A10 | Dải thông báo trên web |

- A02 và A03 làm song song được. A07, A08, A09, A10 cũng vậy, sau khi xong A06.
- **Muốn có kết quả sớm:** A01 → A02 → A03 → A04 → A05 → A06 → A07 là đã có trang Tổng quan và Người dùng mới; các mục khác tạm dùng màn hình cũ.

## Điều đã tự chốt (muốn khác thì sửa file `00` trước khi làm)
1. Giao diện admin chuyển sang **tiếng Việt**.
2. Admin **không** đọc được chat riêng 1-1, và không tạo/sửa tin nhắn thay người khác.
3. Menu nằm trong code, bỏ màn hình tự sửa menu.
4. Đặt lại mật khẩu bằng mật khẩu tạm do admin gửi cho người dùng, vì chưa có chức năng quên mật khẩu qua email.
