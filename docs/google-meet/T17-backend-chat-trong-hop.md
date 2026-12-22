# T17 · Backend: chat trong cuộc họp

> **Repo:** `edu-social-media` · **Cần xong trước:** T12 · **Độ lớn:** S
> Dán kèm `00-hop-dong-chung.md`. Xem §2.10, §3.2 (dòng T17), §5.2 nhóm "Chat", §9.5 (topic `chat`).

## Mục tiêu
Có chat trong cuộc gọi giống Meet. Khác với Meet ở 2 điểm:
- Tin nhắn **được lưu** theo session.
- Người vào sau vẫn đọc được tin nhắn cũ.

Tin nhắn mới được đẩy realtime tới mọi người qua LiveKit data channel, do server gửi.

## Việc cần làm

### 1. Migration và lớp dữ liệu
- Tạo `V{n}__create_meeting_messages.sql` theo §3.2.
- Tạo `MeetingMessageEntity`, `MeetingMessageRepository` và `MeetingMessageResponseDto` (§5.1).

### 2. `GET /v1/meetings/{code}/messages?limit=200`
- Trả tin nhắn của session đang chạy, cũ trước mới sau, tối đa 500 tin.
- Người gọi phải là "người trong phòng" (§2.6), nếu không trả 403 `NOT_IN_MEETING`.
- Không có session đang chạy thì trả `[]`.

### 3. `POST /v1/meetings/{code}/messages`, body `{ content }`
- `content` sau khi trim phải dài 1–2000 ký tự.
- Không có session đang chạy thì trả 409 `MEETING_NOT_LIVE`.
- Người gửi phải là "người trong phòng", nếu không trả 403 `NOT_IN_MEETING`.
- Nếu `allowChat = false` và người gửi không có quyền host thì trả 403 `CHAT_DISABLED`.
- Giới hạn: tối đa 10 tin trong 10 giây cho mỗi người, vượt thì trả 429 `TOO_MANY_REQUESTS`.
- Các bước:
  1. Lưu tin nhắn.
  2. Gọi `liveKitService.sendData(room, "chat", {"type":"MESSAGE_CREATED","data":<dto>}, [])`. Gọi bước này **sau khi commit**.
  3. Trả DTO với mã 201.

### 4. `DELETE /v1/meetings/{code}/messages/{id}`
- Chỉ tác giả tin nhắn hoặc người có quyền host được xoá.
- Đặt `is_deleted = true`.
- Gửi `{"type":"MESSAGE_DELETED","data":{"id":…}}` qua topic `chat`.

### 5. Hiển thị nội dung
Lưu nội dung dạng text thuần. FE tự escape khi hiển thị; backend không render HTML.

## Kiểm tra
- 2 người trong phòng: gửi và xoá tin nhắn được.
- Người thứ ba vào sau gọi `GET` và thấy lịch sử tin nhắn.
- Host tắt chat (`PATCH allowChat = false`): người thường gửi thì nhận 403 `CHAT_DISABLED`, host vẫn gửi được.
- Vượt giới hạn thì nhận 429.
- Có thể kiểm tra dữ liệu realtime qua log hoặc đợi FE T24.
- `./mvnw test` xanh.

## Không làm trong task này
Không làm giao diện chat (T24).

Báo cáo theo §12.
