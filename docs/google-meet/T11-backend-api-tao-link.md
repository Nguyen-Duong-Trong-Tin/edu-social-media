# T11 · Backend: API tạo link và quản lý cuộc họp

> **Repo:** `edu-social-media` · **Cần xong trước:** T10 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.1–2.6, §5.1, §5.2 nhóm "Meeting", §7.

## Mục tiêu
Tạo được cuộc họp theo đủ 3 cách như Meet:
- tạo link để dùng sau
- họp tức thì: FE tạo meeting rồi vào luôn
- lên lịch

Mỗi meeting có link `{frontend_base_url}/meet/abc-defg-hij`. Kèm theo là các API xem danh sách, xem chi tiết (cho màn hình chờ), sửa và xoá.

## Việc cần làm

### 1. DTO trong `dtos/meetings/`
Tạo các DTO theo §5.1:
- `MeetingCreateDto`
- `MeetingUpdateDto`
- `MeetingFindDto`
- `MeetingResponseDto`
- `MeetingDetailResponseDto` (kế thừa `MeetingResponseDto`)
- `MeetingLiveParticipantDto`

Validate:
- `title` tối đa 255 ký tự.
- Nếu có một trong hai `scheduledStartAt` / `scheduledEndAt` thì phải có cả hai.
- `end > start`.
- `start` không được sớm hơn thời điểm hiện tại quá 5 phút. Lỗi validate trả 400.

### 2. `converters/MeetingConverter`
Map entity sang DTO và điền thêm các trường tính toán:
- `joinUrl = meeting.frontend_base_url + "/meet/" + code`
- `groupName`, `groupSlug`, `hostName`, `hostAvatar`
- `live`, `activeSessionId`, `liveStartedAt`: lấy từ session đang chạy

### 3. `ClientMeetingController` và `ClientMeetingService(+Impl)`

**`POST /v1/meetings`** → 201
- Nếu có `groupId`:
  - Nhóm phải tồn tại, nếu không trả 404.
  - User phải là OWNER/TEACHER APPROVED của nhóm, nếu không trả 403 `NOT_GROUP_MANAGER`.
- Giá trị mặc định:
  - `title`: `"Họp nhóm {groupName}"` hoặc `"Cuộc họp của {fullName}"`
  - `accessType = TRUSTED`
  - `hostMustJoinFirst = (groupId != null)`
  - `muteOnEntry = false`
- Sinh code bằng `MeetingCodeUtil`.
- Lưu meeting, kèm dòng `meeting_participants` với role `HOST` cho người tạo.
- Với mỗi id trong `inviteeIds` (bỏ trùng, bỏ chính mình, bỏ id không tồn tại): thêm 1 dòng role `INVITEE`.

**`GET /v1/meetings`** (`MeetingFindDto` + `Pageable`) → `ResponseSpecification<MeetingResponseDto>`
- Chỉ trả meeting **chưa xoá** mà user "nhìn thấy được". User nhìn thấy meeting khi:
  - là host, **hoặc**
  - có dòng trong `meeting_participants`, **hoặc**
  - meeting thuộc nhóm mà user là thành viên APPROVED.
- Ý nghĩa của `scope`:
  | scope | Điều kiện | Sắp xếp |
  |---|---|---|
  | `UPCOMING` | `scheduledStartAt >= now - 30 phút` và không có session đang chạy | `scheduledStartAt ASC` |
  | `LIVE` | Có session đang chạy | |
  | `PAST` | Đã có ít nhất 1 session kết thúc | Session gần nhất trước |
  | `ALL` (mặc định) | Tất cả | `id DESC` |
- Lọc thêm theo `groupId` và `keyword` (`title` hoặc `code`, dùng ILIKE).
- Viết điều kiện trong `MeetingRepositoryCustomImpl` (Specification, subquery `exists`), hoặc dùng JPQL. Tránh N+1.

**`GET /v1/meetings/{code}`** → `MeetingDetailResponseDto`
- Mọi user đã đăng nhập đều gọi được, để màn hình chờ hiển thị thông tin. Kể cả khi `joinMode = DENIED` vẫn trả thông tin cơ bản.
- Điền `myRole`, `joinMode` (qua `MeetingAccessUtil`) và `myAdmissionStatus`.
- Nếu có session đang chạy:
  1. Gọi `liveKitService.listParticipants(room)`.
  2. Chỉ giữ identity bắt đầu bằng `user-` hoặc `guest-` (để loại recorder của egress).
  3. Parse metadata theo §9.2, điền `liveParticipants` (tối đa 6) và `liveParticipantCount`.
  4. `alreadyInCall = true` nếu có identity `user-{me.id}`.
- LiveKit lỗi ở endpoint này thì **không** trả 503: để phần live rỗng và log WARN.
- `recordingActive = false` (T30 sẽ điền giá trị thật).

**`PATCH /v1/meetings/{code}`** (quyền host, nếu không trả 403 `NOT_HOST`)
- Chỉ cập nhật các trường có giá trị (ModelMapper đã bật `skipNull`).
- Validate lịch như lúc tạo.
- T15 sẽ bổ sung phần "áp dụng ngay cho phòng đang họp"; T16 bổ sung phần "gửi lại ICS".

**`DELETE /v1/meetings/{code}`** (chỉ HOST)
- Đặt `isDeleted = true`.
- T12 sẽ bổ sung phần kết thúc session đang chạy.

**Không tìm thấy hoặc đã xoá:** trả `ResponseDto.notFound("Meeting not found")`.

## Kiểm tra
- Tạo meeting cá nhân thành công.
- Tạo meeting nhóm: teacher tạo được, member bị 403 `NOT_GROUP_MANAGER`.
- `joinUrl` có dạng `http://localhost:5173/meet/xxx-xxxx-xxx`.
- List theo từng `scope` và theo `groupId` trả đúng.
- `GET /v1/meetings/{code}` với 3 user khác nhau (host, thành viên, người lạ) trả đúng `myRole`/`joinMode`, khớp bảng §2.6.
- Test service cho phần validate và phân quyền tạo meeting. `./mvnw test` xanh.

## Không làm trong task này
Chưa cấp token, chưa có `/join` (T12).

Báo cáo theo §12.
