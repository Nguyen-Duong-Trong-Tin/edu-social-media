# A02 · Backend: khoá, đặt lại mật khẩu, thao tác hàng loạt, tài khoản admin

> **Repo:** `edu-social-media` · **Cần xong trước:** A01 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem Q1–Q5, Q12, §4.2 (dòng A02), §4.3, §5.

## Mục tiêu
Admin làm được các việc thường gặp nhất với tài khoản: tìm, khoá có thời hạn, mở khoá, cấp lại mật khẩu, đăng xuất từ xa, xuất danh sách.

## Việc cần làm
1. **Khoá và mở khoá** người dùng theo Q1. Đã khoá → 409 `ALREADY_LOCKED`; chưa khoá mà mở → 409 `NOT_LOCKED`.
2. **Đăng nhập khi bị khoá** (`ClientAuthServiceImpl.loginUser`) theo Q2 và Q3:
   - Hiện đang tìm bằng `…IsActiveTrue`. Đổi sang tìm user chưa xoá, **so mật khẩu trước**, đúng rồi mới xét khoá.
   - Vẫn tính lượt sai như cũ.
   - Kiểm tra lại các đường khác dùng `isActive` (làm mới token, STOMP, `@CurrentUser`): người bị khoá phải bị chặn ở tất cả.
3. **`jobs/UnlockUsersJob`** mỗi 5 phút, ghi nhật ký bằng `recordSystem`.
4. **Đặt lại mật khẩu** (người dùng và tài khoản admin) theo Q4. Trả header `Cache-Control: no-store`.
5. **Đăng xuất từ xa** bằng `revokeTokens`.
6. **Danh sách người dùng:** thêm `keyword`, `createdFrom`, `createdTo`. Sắp xếp được theo `createdAt`, `fullName`; chỉ nhận các cột trong danh sách cho phép.
7. **`/users/{id}/summary`** và **`/users/{id}/groups`**: đếm bằng truy vấn, không tải cả danh sách.
8. **`/users/bulk`** theo Q12, mỗi dòng một transaction. Kiểm tra quyền theo từng `action`.
9. **`/users/export`**: dùng `CsvUtil` (đã chống chèn công thức Excel). Quá 10.000 dòng thì cắt và trả header `X-Truncated: true`. Ghi nhật ký EXPORT kèm bộ lọc.
10. **Tài khoản admin:** lock, unlock, reset-password theo Q5.
11. **Hồ sơ của mình:** `PATCH /auth/profile`, `POST /auth/change-password`. Đổi mật khẩu xong thu hồi token, người dùng đăng nhập lại.
12. **Người dùng tự đổi mật khẩu:** `POST /v1/users/me/change-password`, cùng quy tắc.

## Kiểm tra
- Khoá một user đang đăng nhập: request kế tiếp của họ bị 401.
- User đó đăng nhập đúng mật khẩu → `USER_LOCKED` kèm lý do; sai mật khẩu → lỗi chung.
- Khoá 1 ngày, sửa `locked_until` về quá khứ: đăng nhập được ngay.
- Admin ít quyền không khoá hay đổi mật khẩu được Super Admin.
- Bulk có 1 id không tồn tại: các id khác vẫn thành công.
