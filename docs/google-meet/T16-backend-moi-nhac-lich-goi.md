# T16 · Backend: mời họp (email + .ics), nhắc lịch, gọi đổ chuông

> **Repo:** `edu-social-media` · **Cần xong trước:** T11, T14 · **Độ lớn:** M–L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.4, §3.2 (dòng T16), §5.2 nhóm "Mời/gọi", §8.

## Mục tiêu
Làm giống trải nghiệm Google Calendar + Meet:
- Người được mời nhận email kèm file lịch `.ics`, mở bằng Google Calendar hoặc Outlook đều đúng giờ.
- Đổi lịch hoặc huỷ họp thì người được mời nhận bản cập nhật.
- Có nhắc trước 10 phút.
- Có tính năng "Gọi" đổ chuông như gọi video trong Meet.

## Việc cần làm

### 1. Migration
- Tạo `V{n}__meeting_invitations.sql` theo §3.2: thêm cột `ics_sequence` và `reminder_sent_at`.
- Thêm 2 field tương ứng vào `MeetingEntity`.

### 2. `services/MailService` (+Impl)
- Dùng `JavaMailSender`. Hiện chưa có code gửi mail nào; cấu hình `spring.mail` đã có sẵn.
- Bật `@EnableAsync` và tạo executor `mailExecutor`. Method gửi mail chạy `@Async("mailExecutor")`.
- `void sendHtml(String to, String subject, String html, String icsContentOrNull, String icsMethodOrNull)`:
  - Có ICS thì đính kèm file `invite.ics` với content-type `text/calendar; charset=UTF-8; method=REQUEST|CANCEL`.
  - From lấy từ `edu_social_media.mail.from`.
  - Lỗi gửi mail chỉ log, không làm hỏng request.
- Template HTML tiếng Việt, gọn gàng:
  - tiêu đề cuộc họp, thời gian, người tổ chức
  - nút "Tham gia cuộc họp" trỏ tới `joinUrl`
  - mã cuộc họp

### 3. `utils/IcsUtil`
`String build(MeetingEntity m, UserEntity organizer, List<String> attendeeEmails, String method, int sequence)`:
- Cấu trúc `VCALENDAR` (`PRODID:-//EduSocial//EduMeet//VI`, `VERSION:2.0`, `METHOD`) chứa `VEVENT`.
- `UID:{code}@edusocial`, `SEQUENCE`, `DTSTAMP`.
- `DTSTART` và `DTEND` đổi sang **UTC**, định dạng `yyyyMMdd'T'HHmmss'Z'`.
- `SUMMARY`; `DESCRIPTION` gồm mô tả và link; `LOCATION` và `URL` là `joinUrl`.
- `ORGANIZER;CN=…:mailto:…`, mỗi người được mời một dòng `ATTENDEE;CN=…;RSVP=TRUE:mailto:…`.
- `STATUS:CONFIRMED`, hoặc `CANCELLED` khi huỷ.
- Escape các ký tự `\ , ; \n`, gập dòng ở 75 octet, xuống dòng bằng CRLF.
- Viết unit test.

### 4. API mời

**`POST /v1/meetings/{code}/invitations`** (quyền host), body `{ userIds?: number[], emails?: string[] }`
- Mỗi userId, hoặc email trùng với một user đã có tài khoản:
  - upsert `meeting_participants` với role `INVITEE` (không hạ người đang là `CO_HOST`)
  - gửi `MEETING_INVITED` qua STOMP
  - gửi mail
- Email chưa có tài khoản: vẫn gửi mail kèm link và dòng "Bạn cần đăng ký tài khoản bằng email này để tham gia".
- Meeting có lịch thì mail đính kèm ICS (`REQUEST`).
- Trả `List<MeetingInviteeResponseDto>` của những người đã thêm.

**`GET /v1/meetings/{code}/invitees`** (quyền host)
- Danh sách người có role `CO_HOST` hoặc `INVITEE`.

**`DELETE /v1/meetings/{code}/invitees/{userId}`** (quyền host)
- Không xoá được `CO_HOST` qua API này.

**Gắn vào luồng có sẵn:**
| Luồng | Việc thêm |
|---|---|
| T11 tạo meeting có lịch và có `inviteeIds` | Gửi lời mời |
| T11 PATCH đổi lịch hoặc tiêu đề | `ics_sequence + 1`, gửi bản cập nhật (`REQUEST`) cho người được mời |
| DELETE meeting có lịch | Gửi `CANCEL` |

### 5. Nhắc lịch: `jobs/MeetingReminderJob`, chạy mỗi 60 giây
- Lấy meeting thoả cả 3 điều kiện: chưa xoá, `reminder_sent_at` là null, và `scheduledStartAt` nằm trong khoảng `[now + 9 phút, now + 11 phút]`.
- Gửi `MEETING_REMINDER` tới host, co-host, invitee và thành viên nhóm.
- Gửi mail nhắc cho host và invitee.
- Đặt `reminder_sent_at`.

### 6. Gọi đổ chuông (giống "Gọi" của Meet)

**`POST /v1/meetings/instant-call`**, body `{ userIds: number[], title?: string }`
- Tạo meeting cá nhân với:
  - `accessType = TRUSTED`
  - `hostMustJoinFirst = false`
  - `title` mặc định `"Cuộc gọi của {fullName}"`
  - invitee = `userIds`
- Trả `MeetingResponseDto`. FE sẽ vào phòng rồi gọi `/ring`.

**`POST /v1/meetings/{code}/ring`**, body `{ userIds }`
- Người gọi phải có `joinMode = DIRECT` và session đang chạy, nếu không trả 409 `MEETING_NOT_LIVE`.
- Thêm từng người được gọi làm `INVITEE`.
- Gửi `RING` cho từng người.
- Lưu trạng thái đổ chuông trong bộ nhớ: map `code → calleeId → callerId`, mỗi mục hết hạn sau 45 giây.

**`POST /v1/meetings/{code}/ring/cancel`**, body `{ userIds? }`
- Gửi `RING_CANCELED` cho người được gọi (bỏ trống `userIds` nghĩa là tất cả).

**`POST /v1/meetings/{code}/ring/decline`** (người được gọi bấm)
- Gửi `RING_DECLINED` cho người gọi.

**Lắng nghe `MeetingParticipantJoinedEvent`:** người được gọi đã vào phòng thì xoá trạng thái đổ chuông và gửi `RING_CANCELED` cho chính họ (để tắt modal trên các tab hoặc thiết bị khác).

## Kiểm tra
- Mail tới hộp thư thật (dùng `MAIL_*` trong `.env`). File `.ics` import vào Google Calendar hiển thị đúng giờ Việt Nam.
- Đổi lịch: lịch cũ được cập nhật chứ không bị nhân đôi (nhờ cùng UID, SEQUENCE tăng).
- Huỷ họp: sự kiện bị huỷ.
- Lên lịch 10 phút sau: nhận nhắc lịch qua STOMP và mail.
- `ring`, `decline`, `cancel`: phía bên kia nhận đúng sự kiện.
- `./mvnw test` xanh.

## Không làm trong task này
Không làm giao diện FE (T21, T24, T55).

Báo cáo theo §12.
