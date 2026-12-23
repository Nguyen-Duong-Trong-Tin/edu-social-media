# A06 · Admin: khung mới, menu gọn và bộ component dùng chung

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** A02 (đổi mật khẩu), A05 (tìm kiếm) · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §0.2, §0.3, §6.

## Mục tiêu
Dựng khung dùng chung để các trang sau chỉ cần khai báo cột và nút. Đây là task quyết định trang admin có "dễ dùng" hay không, nên làm kỹ.

## Việc cần làm
1. **Cấu hình:** `API_BASE_URL` đọc từ `VITE_API_BASE_URL`, mặc định `http://localhost:8081`. Thêm `.env.example`.
2. **`apis/index.ts`:** gặp 401 thì làm mới token (nhiều request dùng chung một lần), gửi lại 1 lần; thất bại thì về `/auth/login?redirect=…`. Bỏ việc gọi `verify-token` mỗi lần chuyển trang.
3. **Menu:** `src/configs/menu.ts` theo §0.3, lọc theo quyền. Mục "Báo cáo" có số đang chờ, cập nhật mỗi 60 giây khi tab đang mở. Thêm route mới và chuyển hướng route cũ. Route nào cũng có `meta.permissions`; thiếu quyền thì hiện trang "Bạn không có quyền xem mục này".
   - Trang mới chưa có (A07–A10) thì **tạm trỏ vào view cũ**, để app luôn chạy được sau mỗi task.
4. **Header:**
   - Ô tìm kiếm chạy thật (`/v1/admin/search`), mở nhanh bằng `Ctrl/⌘+K`, chọn bằng phím mũi tên.
   - **Bỏ chuông** vì chưa có chức năng.
   - Menu tài khoản: "Đổi tên hiển thị", "Đổi mật khẩu", "Đăng xuất". Avatar là chữ cái đầu tên, bỏ ảnh mẫu.
5. **Component dùng chung** ở §6. Thêm trang nội bộ `/dev/components` (chỉ có ở môi trường dev) để xem từng trạng thái.
6. **`utils/errorMessage.ts`:** đổi mã lỗi (§5) và lỗi mạng thành câu tiếng Việt. Mọi toast lỗi đi qua hàm này.
7. **Dọn dẹp:** bỏ `pinia` nếu không dùng, bỏ `stores/modules/auth.ts` đang rỗng.

## Kiểm tra
- Đứng yên tới khi token hết hạn rồi bấm một nút: vẫn chạy, không bị đăng xuất.
- Lọc và sang trang 3, tải lại trình duyệt: vẫn đúng trang 3 với bộ lọc đó.
- Gõ nhanh vào ô tìm: kết quả cuối cùng khớp với chữ đang có trong ô.
- Vai trò ít quyền: menu chỉ hiện mục được phép; gõ thẳng URL khác thì thấy trang báo không có quyền.
- Màn hình rộng 768px dùng được. `npm run build` xanh.
