# K03 · Backend: gợi ý bạn bè, chặn người dùng, trang cá nhân và quyền xem bài viết

> **Repo:** `edu-social-media` · **Cần xong trước:** K02 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1 (R2, R7, R9, R11), §4, §5 (các dòng K03).

## Mục tiêu
- Có "Những người bạn có thể biết", gỡ được từng gợi ý.
- Chặn và bỏ chặn được.
- Có API trang cá nhân kèm trạng thái quan hệ.
- **Áp dụng chặn và chế độ "Bạn bè"** cho các chức năng đã có: tìm người dùng và bài viết.

## Việc cần làm

### 1. Gợi ý: `GET /v1/friends/suggestions?limit=20`
- Đúng R11. `limit` mặc định 20, tối đa 50.
- **Một native query (CTE)** trong repository, trả về `(user_id, mutual_count, group_count, score)`:
  - `fof`: bạn của bạn. Mỗi bạn chung cộng 3 điểm.
  - `same_group`: thành viên APPROVED cùng nhóm, từ bảng `group_members`. Mỗi nhóm chung cộng 1 điểm.
  - Cộng điểm, rồi loại: chính mình, bạn hiện tại, lời mời PENDING theo cả hai chiều, chặn hai chiều, `friend_suggestion_dismissals`, user không active hoặc đã xoá.
  - `ORDER BY score DESC, user_id DESC LIMIT :limit`.
- Chưa đủ `limit` thì bổ sung user mới đăng ký gần đây, với cùng bộ điều kiện loại trừ và `reason = NEW_MEMBER`.
- `reason`: có bạn chung thì `MUTUAL_FRIENDS`; không có bạn chung mà có nhóm chung thì `SAME_GROUP`.
- `mutualFriendsPreview`: tối đa 3 bạn chung mỗi người. Lấy bằng một truy vấn theo lô, **không** lặp theo từng người.
- Thêm index nếu `EXPLAIN` cho thấy cần, bằng một migration mới.

### 2. Gỡ gợi ý: `POST /v1/friends/suggestions/{userId}/dismiss`
- Lưu vào `friend_suggestion_dismissals`. Đã có thì bỏ qua (idempotent).

### 3. Chặn
| Endpoint | Yêu cầu |
|---|---|
| `POST /v1/blocks` với body `{userId}` | Không tự chặn mình (400 `CANNOT_FRIEND_SELF` hoặc mã riêng `CANNOT_BLOCK_SELF`; ghi lại mã đã chọn trong báo cáo). Áp dụng R7 **trong một transaction**: thêm `user_blocks`, xoá quan hệ bạn bè, chuyển các lời mời PENDING hai chiều thành `CANCELED`. Đã chặn rồi thì bỏ qua. Không gửi sự kiện. |
| `DELETE /v1/blocks/{userId}` | Xoá dòng chặn. **Không** khôi phục quan hệ bạn bè. |
| `GET /v1/blocks` | Danh sách người mình đã chặn, mới nhất trước. |

### 4. Trang cá nhân: `GET /v1/users/profile/{slug}`
- Trả `UserProfileResponseDto`. Viết trong `ClientUserController` và service tương ứng.
- Người đó chặn mình, hoặc user không active hay đã xoá: trả 404 `"User not found"`.
- Mình chặn người đó: vẫn trả hồ sơ, với `relationship.status = BLOCKED`, `friendCount = 0` và `mutualFriendCount = 0`.

### 5. Áp dụng chặn vào chức năng đã có
- **`GET /v1/users/search` (T02):** loại các id trong `FriendshipUtil.blockedEitherWayIds(me)`.
- **Bài viết người dùng** (`ClientUserArticleServiceImpl`), theo R9:
  - Sửa `userArticleRepository.isVisibleTo(meId)` (Specification dùng cho danh sách) và `isVisibleTo(entity, me)` (dùng cho xem chi tiết).
  - Điều kiện xem được: `owner = me` **HOẶC** (`status = PUBLIC` **VÀ** không có chặn hai chiều) **HOẶC** (`status = FRIENDS` **VÀ** là bạn **VÀ** không có chặn).
  - Viết bằng subquery `EXISTS` trên `friendships` và `user_blocks`, không tải danh sách vào Java.
  - **Giữ nguyên** hành vi với `PRIVATE`.
- Ghi chú trong báo cáo (không làm trong task này): EduMeet chưa áp dụng chặn, ví dụ đổ chuông hay mời họp người đã chặn mình.

### 6. Test
- Gợi ý:
  - người có bạn chung xếp trên người chỉ chung nhóm
  - không trả bạn hiện tại, người đang có lời mời, người bị chặn, người đã gỡ
  - có phần bổ sung `NEW_MEMBER` khi thiếu
- Chặn: quan hệ bạn bè và lời mời bị huỷ đúng.
- Bài viết `FRIENDS`:
  - bạn bè xem được
  - người lạ không xem được
  - bị chặn thì không xem được cả bài `PUBLIC`
- Trang cá nhân bị chặn thì 404.

## Kiểm tra
- Thử tay với 3–4 user: tạo bạn chung, cho vào cùng nhóm, kiểm tra thứ tự gợi ý.
- B chặn A: A tìm B không ra; A gọi `/v1/users/profile/{slugB}` nhận 404; bài viết `PUBLIC` của B biến mất khỏi danh sách của A.
- `sh mvnw test` xanh.

## Không làm trong task này
Không làm FE (K04, K05).

Báo cáo theo §10, kèm tên commit.
