# A11 · Web người dùng: nút Báo cáo, thông báo bị khoá, đổi mật khẩu

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** A02, A04 · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem Q3, Q10, §4.3, §5.

## Mục tiêu
Không có task này thì hàng chờ Báo cáo của admin sẽ luôn trống.

## Việc cần làm
1. **`src/components/app/ReportDialog.vue`** dùng chung: chọn lý do (tiếng Việt), ghi chú tối đa 500 ký tự. Gửi xong hiện "Cảm ơn bạn. Chúng tôi sẽ xem xét." `ALREADY_REPORTED` thì hiện "Bạn đã báo cáo nội dung này rồi".
2. **Đặt nút Báo cáo:**
   - Trang cá nhân người khác, trong menu `⋯` của `FriendshipButton`.
   - Trang nhóm (`src/views/groups/GroupView.vue`): lấy id bằng `getGroupBySlug`.
   - **Bài viết:** trang chủ và trang hồ sơ còn hiện bài viết mẫu, chưa có id thật. Viết sẵn `ReportDialog` nhận `USER_ARTICLE`, `GROUP_ARTICLE` nhưng **chưa gắn nút**; ghi TODO.
3. **Đăng nhập khi bị khoá:** `USER_LOCKED` → hiện "Tài khoản của bạn đang bị khoá", lý do, và "Mở lại lúc HH:mm dd/MM/yyyy" hoặc "Khoá đến khi quản trị viên mở lại".
4. **Đổi mật khẩu:** thêm vào menu tài khoản trên header (`src/components/app/AccountMenu.vue`). Đổi xong thì đăng nhập lại. Cần cho người vừa được admin cấp mật khẩu tạm.

## Kiểm tra
- Báo cáo một người: hàng chờ admin có mục mới.
- Đăng nhập bằng tài khoản bị khoá thấy đúng lý do và hạn.
- `npm run build`, `npx oxlint .` và `npx eslint .` không có lỗi mới.
