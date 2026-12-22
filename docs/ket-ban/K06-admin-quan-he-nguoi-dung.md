# K06 · Admin: bạn bè, chặn và thống kê kết bạn (tuỳ chọn)

> **Repo:** `edu-social-media` và `edu-social-media-admin` · **Cần xong trước:** K03 · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §8.

## Mục tiêu
Quản trị viên xem được quan hệ của từng người dùng, phục vụ hỗ trợ và kiểm duyệt: bạn bè của họ, người họ đã chặn, và số liệu kết bạn trên dashboard.

## Phần backend
1. Tạo controller và service trong `controllers/admin` và `services/admin`, với các endpoint ở §8. Tất cả cần quyền `PERM_VIEW_USERS`.
2. `GET /v1/admin/users/{id}/friends` và `GET /v1/admin/users/{id}/blocks`: có phân trang, trả `UserBriefResponseDto` kèm thời điểm.
3. `GET /v1/admin/friendships/stats`:
   - `totalFriendships` = số dòng `friendships` / 2
   - `newFriendshipsLast7Days`
   - `pendingRequests`
   - `totalBlocks`
   - `daily`: 30 ngày gần nhất, đếm theo `responded_at` của lời mời `ACCEPTED`; ngày không có thì để 0
4. Thêm cột `friendCount` vào DTO danh sách user của admin. Tính theo lô, **không** gây N+1.

## Phần admin (Vue)
5. Bảng Users (`views/users/UsersTable.vue`): thêm cột "Bạn bè".
6. Dialog hoặc trang chi tiết user: thêm 2 tab.
   - "Bạn bè": danh sách có phân trang.
   - "Đã chặn": danh sách có phân trang.
7. Dashboard: thêm thẻ "Kết bạn mới 7 ngày" và biểu đồ số lượt kết bạn theo ngày, dùng `@unovis/vue` như các biểu đồ đang có. Chỉ hiện khi account có `PERM_VIEW_USERS`.
8. Làm theo đúng khuôn Vuex/api/interface hiện có trong repo admin.

## Kiểm tra
- `sh mvnw test` xanh.
- Admin `npm run build` xanh.
- Đăng nhập Super Admin thấy số liệu khớp DB; account không có quyền thì nhận 403.

Báo cáo theo §10, kèm **2 tên commit** (một cho mỗi repo).
