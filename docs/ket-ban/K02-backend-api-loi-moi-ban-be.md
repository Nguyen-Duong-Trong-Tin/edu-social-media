# K02 · Backend: API lời mời kết bạn, danh sách bạn bè, quan hệ và realtime

> **Repo:** `edu-social-media` · **Cần xong trước:** K01 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1 (R1–R8, R10), §4, §5 (các dòng K02), §6.

## Mục tiêu
Có đủ vòng đời kết bạn qua API:
- gửi, huỷ, chấp nhận, từ chối lời mời
- huỷ kết bạn
- danh sách bạn bè, bạn chung
- danh sách lời mời đã nhận và đã gửi, số lượng trên badge
- trạng thái quan hệ, cả gọi từng người lẫn gọi theo lô

Người nhận lời mời và người gửi (khi lời mời được chấp nhận) nhận được sự kiện realtime.

## Việc cần làm

### 1. DTO
Tạo các DTO ở §4 trong `dtos/friends/` và `dtos/friendRequests/`, kèm converter. Mọi danh sách dùng `ResponseSpecification` như các module khác.

### 2. Controller và service
- `ClientFriendController` (`/v1/friends`) với `ClientFriendService(+Impl)`.
- `ClientFriendRequestController` (`/v1/friend-requests`) với `ClientFriendRequestService(+Impl)`.
- Endpoint đúng các dòng K02 ở §5.

### 3. `POST /v1/friend-requests` với body `{userId}`
Xét theo thứ tự, gặp điều kiện nào thì dừng:

| # | Điều kiện | Kết quả |
|---|---|---|
| 1 | `userId == me` | 400 `CANNOT_FRIEND_SELF` |
| 2 | User không tồn tại, không active hoặc đã xoá | 404 |
| 3 | Có chặn hai chiều | 403 `BLOCKED` |
| 4 | Đã là bạn | 409 `ALREADY_FRIENDS` |
| 5 | Mình đã gửi lời mời PENDING cho họ | 409 `REQUEST_ALREADY_SENT` |
| 6 | Họ đã gửi lời mời PENDING cho mình | **Chấp nhận luôn** lời mời đó (R3), trả quan hệ `FRIENDS` |
| 7 | Mình bị họ từ chối trong vòng 7 ngày | 409 `REQUEST_COOLDOWN` |
| 8 | Vượt 30 lời mời/giờ (`SlidingWindowLimiter`, khoá theo userId) | 429 `TOO_MANY_REQUESTS` |
| 9 | Một trong hai người đã có 5000 bạn | 409 `FRIEND_LIMIT_REACHED` |

Hợp lệ thì tạo lời mời `PENDING`, trả 201 với `RelationshipResponseDto` (`REQUEST_SENT`, kèm `requestId`).

Nếu 2 người gửi cùng lúc và đụng unique index `uk_friend_requests_pending_pair`, bắt `DataIntegrityViolationException`, đọc lại, rồi xử lý như trường hợp 5 hoặc 6.

**Realtime:** gửi `FRIEND_REQUEST_RECEIVED` cho người nhận. Trường hợp tự chấp nhận (dòng 6) thì gửi `FRIEND_REQUEST_ACCEPTED` cho người kia.

### 4. Chấp nhận, từ chối, huỷ lời mời
- `POST /{id}/accept`:
  - Chỉ người nhận, nếu không trả 403 `NOT_REQUEST_RECEIVER`.
  - Lời mời phải đang `PENDING`, nếu không trả 409 `REQUEST_NOT_PENDING`.
  - Kiểm tra lại chặn hai chiều (403) và giới hạn 5000 bạn.
  - Gọi `createFriendship`, đặt `ACCEPTED` và `respondedAt`.
  - Gửi `FRIEND_REQUEST_ACCEPTED` cho người gửi.
- `POST /{id}/decline`: chỉ người nhận; đặt `DECLINED` và `respondedAt`; **không** gửi sự kiện.
- `DELETE /{id}`:
  - Chỉ người gửi, nếu không trả 403 `NOT_REQUEST_SENDER`.
  - Đặt `CANCELED`.
  - Gửi `FRIEND_REQUEST_CANCELED` cho người nhận, để giao diện của họ gỡ lời mời.

### 5. Bạn bè
| Endpoint | Yêu cầu |
|---|---|
| `GET /v1/friends` | `userId` mặc định là mình. Xem bạn của người khác mà có chặn hai chiều thì trả 404. Kết quả **loại bỏ** những người có chặn hai chiều với **mình**. `mutualFriendCount` tính theo lô bằng `mutualFriendCounts`. |
| `DELETE /v1/friends/{userId}` | Không phải bạn thì trả 409 `NOT_FRIENDS`. Gọi `removeFriendship`. Không gửi sự kiện. |
| `GET /v1/friends/mutual/{userId}` | Danh sách bạn chung, có phân trang, sắp theo tên. Có chặn hai chiều thì trả 404. |
| `GET /v1/friends/relationship/{userId}` | Gồm `status`, `requestId`, `mutualFriendCount`, `friendCount` (số bạn của người kia). Người kia chặn mình thì trả 404. |
| `GET /v1/friends/relationships?userIds=` | Tối đa 50 id. Bỏ qua id không tồn tại và id có chặn hai chiều. **Số truy vấn cố định**, không lặp theo từng id. |
| `GET /v1/friend-requests/received`, `…/sent`, `…/count` | Các lời mời PENDING, mới nhất trước. Loại bỏ người có chặn hai chiều. |

### 6. Realtime theo §6
- Ở `RealtimeService`, thêm 2 overload có tham số `destination`. Kênh họp vẫn chạy như cũ.
- Tạo `dtos/realtime/SocialEventDto`.
- Gửi tới `/queue/social`, **sau khi commit**.

## Kiểm tra
- **Unit test service:** đủ 9 nhánh của `POST /friend-requests`; accept/decline/cancel sai người hoặc sai trạng thái; huỷ kết bạn; danh sách loại người bị chặn.
- **Thử tay bằng Postman** với 2 user (đăng nhập qua `/v1/auth/user/login`):
  1. A gửi lời mời; B thấy lời mời trong `received` và `count = 1`.
  2. B chấp nhận; cả hai thấy nhau trong `/v1/friends`.
  3. A gửi lại lời mời → 409 `ALREADY_FRIENDS`.
  4. Huỷ kết bạn, A gửi lại, B từ chối, A gửi tiếp → 409 `REQUEST_COOLDOWN`.
- **Thử STOMP:** subscribe `/user/queue/social` (có thể dùng trang HTML tạm như T14) và thấy sự kiện tới.
- `sh mvnw test` xanh.

## Không làm trong task này
Chưa làm gợi ý, chặn, trang cá nhân (K03).

Báo cáo theo §10, kèm tên commit.
