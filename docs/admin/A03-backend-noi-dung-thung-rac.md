# A03 · Backend: ẩn nội dung có hiệu lực, thành viên nhóm, thùng rác

> **Repo:** `edu-social-media` · **Cần xong trước:** A01 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem Q6, Q7, Q11, Q12, Q13, §4.2 (dòng A03).

## Mục tiêu
"Ẩn" phải ẩn thật, xoá nhầm lấy lại được, và quản lý được thành viên nhóm.

## Việc cần làm
1. **Sửa lỗi ẩn không có tác dụng (Q6):**
   - Bài viết cá nhân: thêm điều kiện `isActive` vào `UserArticleRepositoryCustomImpl.isVisibleTo` và vào chỗ kiểm tra khi xem chi tiết. Chủ bài vẫn thấy, kèm `isActive = false`.
   - Bài viết nhóm, bài tập, nhóm: API client chỉ trả thứ đang hiện. Nhóm bị ẩn thì các API con cũng trả 404.
   - Phía client **bỏ qua** tham số `isActive` gửi từ query, để không lách được bộ lọc.
   - API admin vẫn thấy tất cả.
   - Cuộc họp của nhóm bị ẩn: không cho mở phiên mới.
2. **Bulk** cho `user-articles` và `group-articles` theo Q12.
3. **Thành viên nhóm:**
   - Thêm `POST …/approve`.
   - Áp dụng Q13 cho đổi vai trò và xoá (hiện API chưa chặn). Khoá dòng khi đếm OWNER để hai admin thao tác cùng lúc không làm nhóm mất chủ.
   - `GET …/members` thêm lọc `keyword`, `status`, `role`, phân trang và avatar. Endpoint này đang trả mảng: **tạo path mới** `GET /v1/admin/groups/{groupId}/member-page`, giữ path cũ.
4. **`/groups/{id}/summary`.**
5. **Thùng rác:** danh sách theo loại, và khôi phục.
   - Khôi phục thì xoá `deleted_at`, `deleted_by_account_id`, đặt `is_deleted = false`.
   - Đối tượng cha đang bị xoá (ví dụ bài viết thuộc nhóm đã xoá): trả 409 kèm message "Hãy khôi phục nhóm trước".
   - Chỉ nhận thứ do admin xoá (Q7).
6. **Gỡ endpoint** ở cuối §4.2. Tin nhắn admin chỉ trả phòng `GROUP` (Q11), áp dụng cho cả danh sách lẫn xem chi tiết theo id.

## Kiểm tra
- Ẩn một bài: người khác không thấy ở danh sách và chi tiết; chủ bài vẫn thấy.
- Gọi API client với `?isActive=false`: không lộ bài ẩn.
- Hạ quyền OWNER cuối cùng → 409 `LAST_OWNER`.
- Xoá rồi khôi phục: dữ liệu trở lại như cũ.
- Bài do người dùng tự xoá không nằm trong thùng rác, gọi khôi phục thẳng theo id cũng bị từ chối.
