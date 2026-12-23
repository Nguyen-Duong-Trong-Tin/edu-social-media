# A04 · Backend: báo cáo vi phạm

> **Repo:** `edu-social-media` · **Cần xong trước:** A02, A03 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem Q9, Q10, §2.2, §4.2 (dòng A04), §4.3.

## Mục tiêu
Người dùng báo cáo được nội dung xấu; admin có một hàng chờ và xử lý trong một lần bấm.

## Việc cần làm
1. Migration §2.2 và 2 quyền mới.
2. **`POST /v1/reports`:**
   - Chỉ báo cáo được thứ mình **nhìn thấy được** (dùng lại quy tắc hiển thị). Không thấy → 404.
   - Tự báo cáo mình hoặc nội dung của mình → 403 `CANNOT_TARGET_SELF`.
   - Đang có báo cáo mở → 409 `ALREADY_REPORTED`. Quá 20 lần/giờ → 429.
3. **Hàng chờ:** gom theo `(target_type, target_id)` bằng SQL. Sắp theo số báo cáo giảm dần rồi cũ nhất trước. Lấy tên và chủ nội dung theo lô, không N+1. Nội dung đã xoá thì `targetExists = false`.
4. **Xử lý** `POST /reports/{targetType}/{targetId}/handle`:

| `action` | Áp dụng cho | Quyền cần thêm | Kết quả |
|---|---|---|---|
| `DISMISS` | mọi loại | – | Báo cáo → `DISMISSED` |
| `HIDE_CONTENT` | bài viết, nhóm | EDIT_POST / EDIT_GROUPS | Ẩn, → `RESOLVED` |
| `DELETE_CONTENT` | bài viết, nhóm | DELETE_POST / DELETE_GROUPS | Vào thùng rác, → `RESOLVED` |
| `LOCK_USER` | người dùng, hoặc chủ bài viết cá nhân | LOCK_USERS | Khoá theo `lockDays`, → `RESOLVED` |

   - Gọi lại service của A02 và A03, **không viết lại logic**.
   - Tất cả trong một transaction, đóng mọi báo cáo `OPEN` của đối tượng, ghi nhật ký `HANDLE_REPORT`.
   - Không còn báo cáo mở → 409 `REPORT_ALREADY_HANDLED` (hai admin cùng bấm).
   - Hành động không hợp với loại → 409 `ACTION_NOT_ALLOWED_FOR_TARGET`.

## Kiểm tra
- 3 người báo cáo 1 bài: hàng chờ 1 dòng, `reportCount = 3`; xử lý một lần đóng cả 3.
- Admin có quyền xử lý báo cáo nhưng thiếu `LOCK_USERS`: khoá thì bị 403, không có gì thay đổi.
- Không API nào phía người dùng trả về thông tin người báo cáo.
