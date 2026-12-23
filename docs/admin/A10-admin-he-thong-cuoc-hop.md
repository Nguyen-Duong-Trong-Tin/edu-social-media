# A10 · Admin: Hệ thống và gộp trang Cuộc họp

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** A02, A03, A06 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem Q5, Q7, Q8, §6.

## Hệ thống (`/system`)

**Tab "Quản trị viên"** (`VIEW_ACCOUNTS`)
- Tên, tên đăng nhập, vai trò, trạng thái. Thêm, sửa, đổi vai trò, khoá/mở, đặt lại mật khẩu, xoá.
- Dòng của chính mình có nhãn "Bạn" và không có nút khoá, xoá, đổi vai trò.

**Tab "Vai trò"** (`VIEW_ROLES`)
- Trái: danh sách vai trò. Phải: **bảng quyền dạng lưới**, mỗi dòng là một mục (Người dùng, Nhóm, Bài viết…), mỗi cột là Xem, Thêm, Sửa, Xoá, Khác.
- Tick "Thêm/Sửa/Xoá" thì tự tick "Xem"; bỏ "Xem" thì bỏ luôn các quyền còn lại của dòng.
- Có nút "Sao chép từ vai trò khác". Hiện "Có thay đổi chưa lưu" và hỏi trước khi rời trang.
- Tên quyền hiển thị bằng tiếng Việt, khai báo trong `src/configs/permissionLabels.ts`; quyền chưa có nhãn vẫn hiện bằng tên gốc.
- Bỏ màn hình tạo/xoá mã quyền.

**Tab "Nhật ký"** (`VIEW_AUDIT_LOGS`)
- Mỗi dòng là một câu dễ đọc: "**Tín** đã khoá người dùng **Nguyễn A**, lý do: spam". Bấm vào để xem chi tiết và IP.
- Lọc theo người làm, hành động, loại đối tượng, khoảng ngày.

**Tab "Thùng rác"** (`RESTORE_DATA`)
- Chọn loại, xem ai xoá và lúc nào, nút "Khôi phục".

## Cuộc họp (`/meetings`)
- Gộp thành 2 tab: Cuộc họp, Bản ghi. Dùng lại phần đang có, chuyển sang `DataTable`.
- Dịch sang tiếng Việt; **không đổi** hành vi.

## Dọn dẹp
Xoá các view và store cũ của accounts, roles, permissions, settings, settingSidebarLinks.

## Kiểm tra
- Đổi quyền một vai trò: tài khoản thuộc vai trò đó thấy menu thay đổi sau khi tải lại.
- Xoá một nhóm, vào Thùng rác khôi phục, nhóm trở lại; Nhật ký có đủ 2 dòng.
- `npm run build` xanh. Không còn chữ tiếng Anh sót trên giao diện.
