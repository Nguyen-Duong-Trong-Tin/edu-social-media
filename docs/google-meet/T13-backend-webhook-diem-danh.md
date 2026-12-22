# T13 · Backend: webhook LiveKit, điểm danh, job đối soát

> **Repo:** `edu-social-media` · **Cần xong trước:** T12 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.1, §2.12, §5.1 (Session/Attendance DTO), §5.2 nhóm "Điểm danh" và "Webhook", §9.6.

## Mục tiêu
- Ghi lại chính xác ai vào, ai ra, lúc nào: đây là điểm danh tự động, giống báo cáo điểm danh của Meet for Education.
- Tự kết thúc session khi phòng đóng.
- Có API xem điểm danh và xuất CSV.

## Việc cần làm

### 1. `controllers/client/LiveKitWebhookController`
- Endpoint `POST /v1/livekit/webhook`, có `@PublicApi`.
- Nhận `@RequestBody String body` (raw) và header `Authorization`, rồi gọi `webhookReceiver.receive(body, authHeader)`.
  - Chữ ký sai thì trả 401.
  - Xử lý xong trả 200.
  - Lỗi nội bộ thì log và trả 500; LiveKit sẽ gửi lại, nên phần xử lý phải idempotent.
- Đảm bảo nhận được Content-Type `application/webhook+json`.

### 2. `services/MeetingWebhookService` (+Impl)
Xử lý theo `event.getEvent()`:

| Sự kiện | Xử lý |
|---|---|
| `participant_joined` | Tìm session theo tên phòng (`findByLivekitRoom`), không thấy thì bỏ qua. Lấy userId từ identity bằng `LiveKitIdentityUtil.userIdOf`; không phải `user-` thì bỏ qua. Nếu chưa có `participant_sid` thì thêm 1 dòng `meeting_attendances` (`joined_at` = thời điểm join của participant, không có thì dùng `createdAt` của event). Publish `MeetingParticipantJoinedEvent`. |
| `participant_left` | Tìm theo `participant_sid`, điền `left_at` và `duration_seconds`. Đã có `left_at` rồi thì bỏ qua. |
| `room_finished` | Tìm session theo phòng, gọi `lifecycle.endSession(session, thời điểm event)`. |
| `room_started` | Chỉ log. |
| Sự kiện khác | Bỏ qua. T30 sẽ thêm `egress_*`. |

Thời gian từ LiveKit có thể là epoch giây hoặc nano giây: đổi sang `LocalDateTime` theo `meeting.timezone`.

### 3. Job đối soát
- Tạo class cấu hình riêng `configs/SchedulingConfig`, gắn `@EnableScheduling`.
- `jobs/MeetingReconcileJob`, chạy mỗi 2 phút:
  - Với mỗi session đang chạy, bắt đầu cách đây hơn 2 phút, mà phòng không còn trong `listRooms()`: gọi `endSession(now)`.
  - Đồng thời đóng các attendance còn mở của những session đã kết thúc.
  - LiveKit lỗi thì bỏ qua lượt chạy đó và log WARN.

### 4. API điểm danh

**`GET /v1/meetings/{code}/sessions`** (quyền host) → `List<MeetingSessionResponseDto>`
- Session mới nhất trước.
- `participantCount` = số user khác nhau.
- `recordingCount = 0` (T30 sẽ điền).

**`GET /v1/meeting-sessions?groupId=&page=&size=`** (thành viên APPROVED của nhóm) → `ResponseSpecification<MeetingSessionResponseDto>`
- Gồm các session đã và đang diễn ra của mọi meeting thuộc nhóm, mới nhất trước.

**`GET /v1/meetings/{code}/sessions/{sessionId}/attendance`** (quyền host) → `List<MeetingAttendanceResponseDto>`
- Gộp theo user, sắp xếp theo tên.
- `firstJoinedAt`, `lastLeftAt`, `totalSeconds`, `joinCount`.
- Dòng còn mở (người đó vẫn đang trong phòng) thì tính thời lượng tới hiện tại.

**`GET /v1/meetings/{code}/sessions/{sessionId}/attendance/export`** (quyền host)
- Trả file CSV UTF-8 **có BOM**, để Excel hiển thị đúng tiếng Việt.
- Header `Content-Disposition: attachment; filename="diem-danh-{code}-{yyyyMMdd-HHmm}.csv"`.
- Các cột: `STT, Họ tên, Email, Vào lúc, Rời lúc, Tổng thời gian (phút), Số lần vào`.
- Định dạng thời gian `dd/MM/yyyy HH:mm`.

## Kiểm tra
- Unit test cho webhook service với event giả:
  1. Chuỗi joined → left → room_finished cho kết quả đúng.
  2. Gửi lặp mỗi event 2 lần: không sinh dữ liệu trùng.
  3. Event của phòng không có trong DB thì bị bỏ qua.
- Chạy thật với docker T00 (webhook trỏ về `host.docker.internal:8081`):
  - 2 user vào phòng bằng token từ T12, rồi rời: thấy dữ liệu attendance.
  - Tất cả cùng rời: sau `departure_timeout` session được kết thúc.
  - Tải file CSV và mở bằng Excel: tiếng Việt hiển thị đúng.
- `./mvnw test` xanh.

## Không làm trong task này
Chưa xử lý egress (T30).

Báo cáo theo §12.
