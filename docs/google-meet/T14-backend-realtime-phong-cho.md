# T14 · Backend: realtime STOMP và phòng chờ ("Yêu cầu tham gia")

> **Repo:** `edu-social-media` · **Cần xong trước:** T12 (nên xong cả T13) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.5, §2.6, §2.12, §5.2 nhóm "Phòng chờ", §7, §8.

## Mục tiêu
- Có kênh realtime giữa backend và FE, dùng cho các việc ngoài phòng họp: xin vào phòng, được duyệt, cuộc họp bắt đầu, lời mời, đổ chuông…
- Có luồng "Yêu cầu tham gia" và "Cho phép / Từ chối" giống Meet.

## Việc cần làm

### 1. Dependency
Thêm `spring-boot-starter-websocket` vào `pom.xml`.

### 2. `configs/WebSocketConfig` (`@EnableWebSocketMessageBroker`)
- Endpoint `/ws`, `setAllowedOriginPatterns` lấy từ `cors.allowed_origins`.
- Simple broker cho `/queue`:
  - heartbeat 10s/10s
  - cần một `ThreadPoolTaskScheduler` riêng, đặt tên bean `stompTaskScheduler` để không đụng scheduler của `@EnableScheduling`
- Application prefix `/app`, user prefix `/user`.
- Đăng ký interceptor ở bước 3.

### 3. `configs/StompAuthChannelInterceptor`
| Lệnh STOMP | Xử lý |
|---|---|
| `CONNECT` | Đọc native header `Authorization: Bearer …` → `JwtUtil.validateAndExtractAC`. Role phải là `USER`. Tìm user đang active theo email, rồi `accessor.setUser(new StompPrincipal(userId.toString()))` (`StompPrincipal` là record implements `Principal`). Không hợp lệ thì ném `MessagingException`. |
| `SUBSCRIBE` | Chỉ cho phép destination bắt đầu bằng `/user/queue/`. |
| `SEND` | Từ chối. |

Endpoint `/ws` nằm ngoài `/v1/**`, nên `AuthInterceptor` hiện có không chạy ở đây. Như vậy là đúng.

### 4. Gửi sự kiện
- `dtos/realtime/RealtimeEventDto`: `{String type; String meetingCode; Object data; String sentAt}`. `sentAt` là chuỗi ISO.
- `services/RealtimeService` (+Impl):
  - `sendToUser(Long userId, RealtimeEventDto e)`
  - `sendToUsers(Collection<Long> userIds, RealtimeEventDto e)`
- Cả hai dùng `SimpMessagingTemplate.convertAndSendToUser(userId.toString(), "/queue/meetings", e)`.
- Kiểm tra JSON gửi ra serialize đúng, kể cả với Jackson của Spring Boot 4.

### 5. Lắng nghe domain event
Dùng `@TransactionalEventListener(AFTER_COMMIT, fallbackExecution = true)`.

| Event | Xử lý |
|---|---|
| `MeetingSessionStartedEvent` | Gửi `MEETING_STARTED` tới `findAudienceUserIds(meeting)`, trừ người đã bắt đầu. `data` theo §8. |
| `MeetingSessionEndedEvent` | Chuyển mọi admission `PENDING` của session sang `DENIED`, rồi gửi `MEETING_ENDED` cho những người đó. |

### 6. API phòng chờ (§5.2)

**`POST /v1/meetings/{code}/join-requests`**

| Tình huống | Kết quả |
|---|---|
| Không có session đang chạy | 409 `MEETING_NOT_LIVE` |
| `joinMode = DIRECT` | Trả `{status: "ADMITTED"}`; client tự gọi `/join` |
| `joinMode = DENIED` | 403 `ACCESS_DENIED` |
| `joinMode = WAIT_FOR_HOST` | 409 `MEETING_NOT_LIVE` |
| `joinMode = ASK` | Upsert admission: `status = PENDING`, `request_count + 1`, `requested_at = now`, xoá `resolved_*`. Gửi `JOIN_REQUEST_CREATED` tới `findHostUserIds`. |

Giới hạn tần suất: tối đa 1 yêu cầu mỗi 10 giây, tính cho mỗi người trong mỗi session. Vượt thì trả 429 `TOO_MANY_REQUESTS`.

**`GET /v1/meetings/{code}/join-requests/me`**
- Trả admission của mình trong session đang chạy, hoặc `data = null`.

**`DELETE /v1/meetings/{code}/join-requests/me`**
- Xoá admission đang `PENDING`.
- Gửi `JOIN_REQUEST_CANCELED` tới những người có quyền host.

**`GET /v1/meetings/{code}/join-requests`** (quyền host)
- Danh sách yêu cầu đang `PENDING`, cũ nhất trước.

**`POST /v1/meetings/{code}/join-requests/{userId}/approve`**, **`…/deny`**, **`POST /v1/meetings/{code}/join-requests/approve-all`** (quyền host)
- Đổi trạng thái thành `ADMITTED` hoặc `DENIED`, điền `resolved_at` và `resolved_by`.
- Gửi `JOIN_REQUEST_APPROVED` hoặc `JOIN_REQUEST_DENIED` cho người đã xin.
- Gửi `JOIN_REQUEST_RESOLVED` cho những người có quyền host còn lại.

## Kiểm tra
Có thể dùng một trang HTML tạm (stompjs qua CDN) hoặc script Node nhỏ để kết nối STOMP:
1. Kết nối bằng token sai: bị từ chối.
2. Subscribe `/topic/x`: bị từ chối.
3. Host kết nối và subscribe `/user/queue/meetings`.
4. Người lạ gửi yêu cầu vào meeting `TRUSTED` đang họp: host nhận `JOIN_REQUEST_CREATED`.
5. Host gọi `approve`: người xin nhận `JOIN_REQUEST_APPROVED`, sau đó gọi `/join` thành công.
6. Kết thúc phòng khi còn người đang chờ: người đó nhận `MEETING_ENDED`.

Unit test cho logic upsert admission và rate limit. `./mvnw test` xanh.

## Không làm trong task này
Không làm FE (T21, T22, T24).

Báo cáo theo §12.
