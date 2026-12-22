# T12 · Backend: tham gia (cấp token LiveKit), vòng đời session, kết thúc cuộc họp

> **Repo:** `edu-social-media` · **Cần xong trước:** T11 (và docker T00 đang chạy) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.1, §2.6, §2.7, §2.12, §9.2–9.4, §5.2 nhóm "Tham gia".

## Mục tiêu
- Người được phép bấm "Tham gia" thì nhận được token LiveKit để vào phòng.
- Session được tạo và kết thúc đúng quy tắc.
- Host kết thúc được cuộc gọi cho mọi người.

## Việc cần làm

### 1. `services/MeetingRoomStateService` (+Impl)
| Method | Yêu cầu |
|---|---|
| `String buildRoomMetadata(MeetingEntity m, MeetingSessionEntity s)` | JSON đúng §9.4. Các khối `recording`, `captions`, `transcript`, `notes` để giá trị mặc định; task sau sẽ mở rộng |
| `void pushRoomMetadata(MeetingEntity m)` | Nếu có session đang chạy thì gọi `liveKitService.updateRoomMetadata(...)` |
| `String buildParticipantMetadata(UserEntity u, MeetingRoleEnum role, Long handRaisedAt)` | JSON đúng §9.2, dùng `ObjectMapper` |
| `Map<String,Object> parseParticipantMetadata(String json)` | JSON lỗi thì trả map rỗng |

### 2. `services/MeetingSessionLifecycleService` (+Impl)
- `void endSession(MeetingSessionEntity session, LocalDateTime endedAt)`:
  1. Đặt `endedAt`.
  2. Đóng mọi attendance còn mở của session: điền `left_at` và `duration_seconds`.
  3. Publish `MeetingSessionEndedEvent`.
- **Idempotent:** session đã kết thúc rồi thì bỏ qua.
- T13 và các task sau sẽ dùng lại service này.

### 3. `services/MeetingSessionWriter` (bean riêng)
- `MeetingSessionEntity createSession(MeetingEntity m, UserEntity startedBy)`, chú thích `@Transactional(propagation = REQUIRES_NEW)`.
- Tạo session với:
  - `livekitRoom = code + "-" + MeetingCodeUtil.randomRoomSuffix()`
  - `startedBy`
  - `startedAt = now`
- **Xử lý 2 người vào cùng lúc:** nếu vi phạm unique index `uk_meeting_sessions_active` thì bắt `DataIntegrityViolationException` và đọc lại session đang chạy.
- Tạo mới thành công thì publish `MeetingSessionStartedEvent`.

### 4. `POST /v1/meetings/{code}/join` → `MeetingJoinResponseDto`
**Bước 1.** Tìm meeting (404 nếu không có) và session đang chạy (nếu có).

**Bước 2. Kiểm tra phòng LiveKit còn sống.** Nếu đang có session nhưng `liveKitService.roomExists(room) == false` (phòng đã đóng mà webhook chưa tới):
- Session bắt đầu cách đây hơn 30 giây: `endSession(now)` rồi coi như chưa có session.
- Session mới tạo dưới 30 giây: giữ nguyên session.

**Bước 3.** Tính `joinMode`. Nếu khác `DIRECT` thì trả 403, với `errors[0]` là `ASK_TO_JOIN`, `WAIT_FOR_HOST` hoặc `ACCESS_DENIED`.

**Bước 4.** Chưa có session thì gọi `sessionWriter.createSession(...)`.

**Bước 5.** Gọi `liveKitService.ensureRoom(room, buildRoomMetadata(...))`.

**Bước 6.** Tạo token:
- identity `user-{id}`
- name = `fullName`
- metadata: §9.2, với `role` = vai trò hiệu lực, `handRaisedAt = null`
- publishSources: `MeetingAccessUtil.publishSources(...)`

**Bước 7.** Trả `{serverUrl: liveKitService.getClientUrl(), token, identity, roomName, sessionId, role}`.

**Lưu ý chung:**
- Method `/join` **không** để `@Transactional` bao toàn bộ, vì có gọi HTTP sang LiveKit.
- Nếu trong session đang chạy có admission `ADMITTED` thì user được vào thẳng; `MeetingAccessUtil` đã xử lý trường hợp này.

### 5. `POST /v1/meetings/{code}/end` (quyền host)
1. Không có session đang chạy thì trả 409 `MEETING_NOT_LIVE`.
2. Gọi `liveKitService.deleteRoom(room)` (bỏ qua nếu phòng không tồn tại).
3. Gọi `endSession(session, now)`.

### 6. Mở rộng `DELETE /v1/meetings/{code}` (T11)
Nếu đang có session thì kết thúc như `/end` trước, sau đó mới xoá mềm.

## Kiểm tra
Chạy thử thủ công:
1. Host gọi `/join`, nhận được token.
2. Mở một client LiveKit (ví dụ https://meet.livekit.io → Custom, URL `ws://localhost:7880`, dán token) và thấy mình trong phòng.
3. DB có thêm 1 dòng `meeting_sessions`.
4. User B (member của nhóm) gọi `/join` và vào **cùng phòng**.
5. Người lạ với meeting `TRUSTED` bị 403 `ASK_TO_JOIN`.
6. Meeting nhóm mà host chưa vào: member bị 403 `WAIT_FOR_HOST`.
7. Gọi `/end`: cả 2 client bị ngắt và session có `ended_at`.

Test tự động: unit test cho các mã 403 và cho trường hợp tạo session đồng thời (mock repository). `./mvnw test` xanh.

## Không làm trong task này
Chưa làm webhook và điểm danh (T13), chưa làm phòng chờ (T14).

Báo cáo theo §12.
