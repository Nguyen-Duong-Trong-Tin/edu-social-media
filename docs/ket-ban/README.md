# Tính năng Kết bạn: bộ prompt

Kết bạn là nền cho phần lớn tính năng còn thiếu của mạng xã hội:
- bài viết chế độ "Bạn bè"
- bảng tin
- chat 1-1
- gợi ý kết nối

Vì vậy nên làm tính năng này **trước**.

## Cách dùng
Giống bộ `edu-social-media/docs/google-meet/`: mỗi task một phiên AI. Dán `00-hop-dong-chung.md` cùng file task, hoặc bảo AI đọc 2 file đó.

**Trước khi bắt đầu:**
- Nên merge `feature/edumeet` vào `main` ở cả 3 repo, rồi tạo nhánh `feature/friends`.
- Nếu chưa merge thì tạo `feature/friends` từ `feature/edumeet`.
- Lý do: migration của tính năng này nối tiếp số version của EduMeet (V16). Nếu làm trên `main` cũ rồi mới merge EduMeet sau, Flyway sẽ báo lỗi thứ tự migration.

## Thứ tự

| Task | Repo | Cần trước | Xong thì thấy gì |
|---|---|---|---|
| K01 CSDL và lớp quan hệ | backend | – | Có các bảng bạn bè, lời mời, chặn; test quy tắc xanh |
| K02 API lời mời và bạn bè | backend | K01 | Gửi/chấp nhận/từ chối/huỷ qua API; sự kiện realtime |
| K03 Gợi ý, chặn, hồ sơ, quyền xem bài | backend | K02 | Có "Những người bạn có thể biết"; chặn; bài viết "Bạn bè" chạy đúng |
| K04 Trang Bạn bè mới | fe | K02, K03 | `/friends` chạy trên backend Java, cập nhật realtime |
| K05 Hồ sơ, tìm kiếm, thông báo | fe | K04 | Nút kết bạn ở hồ sơ và tìm kiếm; badge; toast có nút Xác nhận |
| K06 Admin (tuỳ chọn) | backend + admin | K03 | Xem bạn bè/chặn của user; thống kê |

Ước lượng khoảng 1,5–2 tuần cho 1 người làm cùng AI.

## Các tính năng còn thiếu, theo thứ tự nên làm sau Kết bạn
1. **Bài viết và bảng tin:**
   - nối trang chủ và phần bài viết trên trang hồ sơ với backend Java (hiện là dữ liệu mẫu)
   - thích (cảm xúc), bình luận, chia sẻ
   - trang chủ có bảng tin từ bạn bè và nhóm
2. **Thông báo:** bảng `notifications` lưu DB, có chuông và danh sách đã đọc/chưa đọc. Chuông trên header của web người dùng hiện chưa mở gì.
3. **Chat 1-1 và chat nhóm cho người dùng:**
   - API chat hiện chỉ dành cho admin
   - web người dùng chưa có trang chat
   - dùng STOMP, kèm đã xem và đang gõ
4. **Tài khoản:**
   - quên/đặt lại mật khẩu
   - đăng nhập Google (backend đã có cấu hình nhưng chưa có code)
   - đổi mật khẩu
5. **Hoàn thiện trang nhóm:** bài viết, bài tập, chủ đề và thành viên. Trang nhóm hiện chỉ có tab "Họp".
6. **An toàn và kiểm duyệt:** báo cáo bài viết hoặc người dùng; hàng chờ kiểm duyệt trong admin.
7. **Mở rộng:** theo dõi (follow), hashtag, nhắc tên (@), lưu bài, story, trạng thái online.
