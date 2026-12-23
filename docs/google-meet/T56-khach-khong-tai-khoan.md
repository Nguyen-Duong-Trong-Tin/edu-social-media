# T56 · Khách không có tài khoản xin vào cuộc họp (backend + FE). Tuỳ chọn

> **Repo:** `edu-social-media` và `edu-social-media-frontend` · **Cần xong trước:** T14, T22, T24 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.5, §8 (`JOIN_REQUEST_CREATED` có `guest`), §9.1–9.3.

## Mục tiêu
Giống Meet cho phép khách bên ngoài: người **không có tài khoản** mở link, nhập tên, bấm "Yêu cầu tham gia", và host duyệt.

Chỉ áp dụng khi host bật "Cho phép khách" **và** meeting không ở chế độ `RESTRICTED`.

## Phần backend

### 1. Migration `V{n}__create_meeting_guests.sql`
- Thêm cột `meetings.allow_guests boolean NOT NULL DEFAULT false`.
- Cập nhật entity, DTO (`allowGuests`), `PATCH`, và metadata phòng (thêm vào khối `settings`).
- Tạo bảng `meeting_guest_requests`:

| Cột | Kiểu |
|---|---|
| `id` | |
| `session_id` | FK |
| `guest_key` | `varchar(64) NOT NULL UNIQUE` |
| `display_name` | `varchar(100) NOT NULL` |
| `status` | `varchar(20) CHECK IN ('PENDING','ADMITTED','DENIED','REMOVED')` |
| `resolved_at` | `timestamp(6)` |
| `resolved_by` | FK users |
| `created_at`, `updated_at` | |

### 2. Khách gửi yêu cầu
`POST /v1/meetings/{code}/guest-requests`, có `@PublicApi`, body `{ displayName }`:
- Chỉ chấp nhận khi đủ 3 điều kiện: `allowGuests = true`, `accessType != RESTRICTED`, và đang có session.
- `displayName` sau khi trim dài 2–50 ký tự.
- Giới hạn theo IP, lấy ý tưởng từ `LoginAttemptUtil` (ví dụ tối đa 5 yêu cầu mỗi 10 phút).
- Sinh `guest_key` ngẫu nhiên bằng UUID và SecureRandom.
- Trả `{ guestKey, status: "PENDING" }`.
- Gửi `JOIN_REQUEST_CREATED` tới người có quyền host, với `data.guest = true`, `data.guestRequestId`, `data.fullName = displayName`.

### 3. Khách hỏi trạng thái
`GET /v1/meetings/{code}/guest-requests/{guestKey}`, có `@PublicApi`. Khách gọi định kỳ mỗi 3 giây.
- Trả `{ status }`.
- Khi `ADMITTED`: trả thêm `{ serverUrl, token, identity: "guest-{id}", roomName, sessionId }`. Token có:
  - metadata `{ "guest": true, "fullName": displayName, "role": "PARTICIPANT", "userId": null, "avatar": null, "handRaisedAt": null }`
  - quyền publish như PARTICIPANT
  - TTL 10 phút

### 4. Host duyệt
- `GET /v1/meetings/{code}/guest-requests` (quyền host): danh sách đang `PENDING`.
- `POST /v1/meetings/{code}/guest-requests/{id}/approve` hoặc `…/deny` (quyền host).

### 5. Host mời khách ra
Mở rộng endpoint `remove` của T15 để nhận identity `guest-…`, hoặc thêm `POST …/guest-requests/{id}/remove`. Xử lý: `removeParticipant` và đặt `status = REMOVED`.

### 6. Điểm danh
Webhook bỏ qua identity `guest-`. Ghi chú hành vi này trong báo cáo.

### 7. Khách không dùng được các tính năng cần đăng nhập
Khách không gửi được chat (vì cần đăng nhập) và không giơ tay được. Ghi rõ trong báo cáo; mở rộng sau nếu cần.

## Phần FE

### 8. Mở `/meet/:code` khi chưa đăng nhập
- Cần backend có endpoint công khai trả thông tin cơ bản của meeting: `title`, `allowGuests`, `live`. Thêm `GET /v1/meetings/{code}/public-info` với `@PublicApi`.
- Nếu meeting cho phép khách: hiện màn hình chờ với:
  - xem trước camera
  - ô "Tên của bạn"
  - nút "Yêu cầu tham gia"
  - link "Đăng nhập để tham gia bằng tài khoản"
- Nếu không cho phép: chuyển tới `/login?redirect=…` như cũ.

### 9. Chờ duyệt và vào phòng
Hỏi trạng thái mỗi 3 giây; khi được duyệt thì vào phòng bằng token nhận được. Khách không dùng STOMP.

### 10. Giao diện cho host
- Danh sách chờ (T24) hiện nhãn "Khách" cạnh tên.
- Ô video và danh sách người tham gia cũng hiện nhãn "Khách".

### 11. Công tắc cho host
Thêm công tắc "Cho phép khách không có tài khoản" vào panel "Điều khiển của người tổ chức".

## Kiểm tra
- Mở link bằng cửa sổ ẩn danh, nhập tên, xin vào: host duyệt thì khách vào được.
- Host từ chối thì khách thấy thông báo bị từ chối.
- Meeting `RESTRICTED`, hoặc tắt "cho phép khách": khách không gửi được yêu cầu.
- Gửi quá nhiều yêu cầu từ một IP thì bị 429.
- `./mvnw test` và `npm run build` đều xanh.

Báo cáo theo §12.
