# K01 · Backend: CSDL và lớp quan hệ người dùng (bạn bè, lời mời, chặn)

> **Repo:** `edu-social-media` · **Cần xong trước:** không có (làm trên nhánh tạo từ `feature/edumeet`, hoặc từ `main` sau khi đã merge EduMeet) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1 (R1, R2, R4, R7), §2, §3.

## Mục tiêu
Dựng nền dữ liệu và một lớp tiện ích dùng chung để trả lời các câu hỏi:
- "A và B có phải bạn không?"
- "Giữa A và B có chặn không?"
- "Quan hệ của A với B là gì?"
- "A và B có bao nhiêu bạn chung?"

Task này **chưa có controller**.

## Việc cần làm

### 1. Migration
Tạo `V{n}__create_friendships.sql`, nội dung **đúng như §2**. Hiện là V16; kiểm tra lại số lớn nhất trong `db/migration` trước khi đặt tên.

### 2. Enum
Tạo đủ các enum ở §3.

### 3. Entity
Tạo 4 entity, kế thừa `BaseEntity`, khớp đúng cột:
- `FriendRequestEntity`: `sender`, `receiver` là `@ManyToOne LAZY`; `status`; `respondedAt`.
- `FriendshipEntity`: `user`, `friend`.
- `UserBlockEntity`: `blocker`, `blocked`.
- `FriendSuggestionDismissalEntity`: `user`, `dismissedUser`.

### 4. Repository
| Repository | Method cần có |
|---|---|
| `FriendRequestRepository` | `findPendingBetween(a, b)`: lời mời PENDING theo **bất kỳ chiều nào**. `findFirstBySenderIdAndReceiverIdAndStatusOrderByRespondedAtDesc` (dùng để kiểm tra thời gian chờ 7 ngày). Phân trang lời mời nhận/gửi theo `status = PENDING`, mới nhất trước. `countByReceiverIdAndStatus`. |
| `FriendshipRepository` | `existsByUserIdAndFriendId`, `countByUserId`, `deleteByUserIdAndFriendId`, phân trang bạn của 1 user (join `friend`, lọc user active, tìm theo `keyword` trên tên, sắp theo tên). |
| `UserBlockRepository` | `existsByBlockerIdAndBlockedId`, `deleteByBlockerIdAndBlockedId`, phân trang danh sách mình đã chặn. |
| `FriendSuggestionDismissalRepository` | `existsByUserIdAndDismissedUserId`. |

### 5. `utils/FriendshipUtil` (component)
Dùng chung cho mọi task sau.

| Method | Yêu cầu |
|---|---|
| `boolean areFriends(Long a, Long b)` | |
| `boolean isBlockedEitherWay(Long a, Long b)` | Một truy vấn duy nhất, kiểm tra cả hai chiều |
| `boolean hasBlocked(Long blocker, Long blocked)` | |
| `RelationshipStatusEnum statusOf(Long me, Long other)` | Trả `SELF`, `BLOCKED` (mình đã chặn), `FRIENDS`, `REQUEST_SENT`, `REQUEST_RECEIVED` hoặc `NONE` |
| `long mutualFriendCount(Long a, Long b)` | Native query: `SELECT count(*) FROM friendships f1 JOIN friendships f2 ON f1.friend_id = f2.friend_id WHERE f1.user_id = :a AND f2.user_id = :b` |
| `Map<Long, Long> mutualFriendCounts(Long me, Collection<Long> others)` | Một truy vấn cho cả lô (dùng cho danh sách), **tránh N+1** |
| `Set<Long> blockedEitherWayIds(Long me)` | Mọi id mà mình chặn hoặc chặn mình. Dùng để lọc ở các truy vấn khác |
| `void createFriendship(UserEntity a, UserEntity b)` | Ghi đủ 2 dòng; nếu đã có thì bỏ qua (idempotent) |
| `void removeFriendship(Long a, Long b)` | Xoá đủ 2 dòng |

Các method ghi dữ liệu phải được gọi bên trong transaction của service. Ghi rõ điều này trong javadoc.

### 6. Test
- **`FriendshipUtilTest`** (Mockito hoặc `@DataJpaTest`):
  - `statusOf` đủ 6 trường hợp
  - `createFriendship` tạo đúng 2 dòng và gọi lần hai không tạo thêm
  - `removeFriendship` xoá cả 2 dòng
  - `isBlockedEitherWay` đúng theo cả hai chiều
- **Kiểm tra ràng buộc DB** (dùng test có DB thật, hoặc thử tay bằng SQL rồi ghi kết quả vào báo cáo):
  - Chèn 2 lời mời PENDING ngược chiều nhau cho cùng một cặp: bị unique index chặn.

## Kiểm tra
- Chạy app: Flyway chạy migration mới và `ddl-auto: validate` qua.
- `sh mvnw test` xanh.

## Không làm trong task này
Chưa có API (K02, K03).

Báo cáo theo §10, kèm tên commit.
