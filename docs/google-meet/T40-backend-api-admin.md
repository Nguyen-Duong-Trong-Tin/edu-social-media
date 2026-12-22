# T40 · Backend: API quản trị cuộc họp, bản ghi và thống kê

> **Repo:** `edu-social-media` · **Cần xong trước:** T13, T30 (T17 nếu muốn xem log chat) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.1 (phần admin), §6, §3.1 (mã quyền).

## Mục tiêu
Trang admin (Vue) quản lý được:
- danh sách cuộc họp và chi tiết từng cuộc họp (các phiên, điểm danh, người được mời, log chat)
- buộc kết thúc, xoá cuộc họp
- quản lý bản ghi
- xem số liệu thống kê

## Việc cần làm

### 1. Controller và service
- `controllers/admin/AdminMeetingController` và `controllers/admin/AdminMeetingRecordingController`.
- Service tương ứng trong `services/admin/` và `services/admin/impls/`.
- Endpoint và quyền **đúng như §6**, dùng `@Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.…)`.

### 2. DTO
- `AdminMeetingFindDto`: `keyword` (tìm theo title hoặc code), `groupId`, `hostName`, `live` (Boolean), `from`, `to` (lọc theo `createdAt`).
- `AdminMeetingResponseDto`: `MeetingResponseDto` cộng thêm `sessionCount` và `lastSessionAt`.
- `AdminMeetingDetailResponseDto`:
  - `meeting: AdminMeetingResponseDto`
  - `sessions: MeetingSessionResponseDto[]`
  - `invitees: MeetingInviteeResponseDto[]`
- `AdminMeetingRecordingFindDto`: `meetingCode`, `status`, `from`, `to`.
- `MeetingStatsResponseDto`:
  | Trường | Ý nghĩa |
  |---|---|
  | `liveMeetings` | Số session đang chạy |
  | `liveParticipants` | Số attendance đang mở |
  | `sessionsToday` | Số session bắt đầu hôm nay |
  | `minutesThisMonth` | Tổng thời lượng các session trong tháng, tính bằng phút |
  | `recordingsCount` | Số bản ghi `READY` chưa xoá |
  | `recordingsBytes` | Tổng dung lượng của các bản ghi đó |
  | `daily` | 30 ngày gần nhất, mỗi phần tử `{ date: "2026-12-01", sessions, minutes }`. Ngày không có session thì để 0. |

### 3. Danh sách và tìm kiếm
- Dùng Specification và phân trang, trả `ResponseSpecification`, giống các module admin đang có (ví dụ `AdminGroupTaskController`).
- Mặc định sắp xếp `id DESC`.

### 4. Hành động
- **Kết thúc** (`POST /{id}/end`): dùng lại logic `/end` của T12, gồm `deleteRoom` và `lifecycle.endSession`.
- **Xoá** (`DELETE /{id}`): đang họp thì kết thúc trước, rồi xoá mềm.
- **Bản ghi:** playback và xoá dùng lại `StorageService` của T30.

### 5. Điểm danh và chat
- Điểm danh: dùng lại logic gộp và logic CSV của T13. Viết thành method dùng chung, **không copy code**.
- `GET /v1/admin/meetings/{id}/sessions/{sessionId}/messages`: trả toàn bộ tin nhắn của session, kể cả tin đã xoá (gắn cờ `deleted: true`). Chỉ làm nếu đã có T17.

## Kiểm tra
1. Đăng nhập admin bằng `POST /v1/auth/login` (`userName`/`password`) với tài khoản Super Admin, rồi gọi đủ các endpoint.
2. Account không có quyền gọi thì bị 403.
3. Số liệu stats khớp với dữ liệu thử.
4. Buộc kết thúc một phòng đang họp: mọi client bị ngắt.
5. `./mvnw test` xanh.

## Không làm trong task này
Không làm giao diện (T41).

Báo cáo theo §12.
