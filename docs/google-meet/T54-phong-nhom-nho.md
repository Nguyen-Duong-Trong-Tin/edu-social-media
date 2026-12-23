# T54 · Phòng nhóm nhỏ (breakout rooms) (backend + FE). Tuỳ chọn, phức tạp

> **Repo:** `edu-social-media` và `edu-social-media-frontend` · **Cần xong trước:** T24 (cả T14 vì dùng STOMP) · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §8 (`BREAKOUT_*`), §9.

## Mục tiêu
Giống "Phòng họp nhóm nhỏ" của Meet:
- Host chia người tham gia thành nhiều phòng nhỏ: thủ công hoặc ngẫu nhiên, có hẹn giờ.
- Người tham gia được chuyển sang phòng nhỏ, có thể "Yêu cầu trợ giúp".
- Host ghé thăm từng phòng.
- Đóng phòng nhỏ thì mọi người quay về phòng chính.

**Nguyên lý:** mỗi phòng nhỏ là **một phòng LiveKit riêng**. Chuyển phòng nghĩa là ngắt kết nối phòng hiện tại rồi kết nối phòng khác bằng token mới.

## Phần backend

### 1. Migration `V{n}__create_meeting_breakouts.sql`
Mọi bảng đều có `created_at` và `updated_at`.

| Bảng | Các cột |
|---|---|
| `meeting_breakout_rooms` | `id`, `session_id FK`, `name varchar(100) NOT NULL`, `livekit_room varchar(100) NOT NULL UNIQUE`, `ends_at timestamp(6)`, `closed_at timestamp(6)` |
| `meeting_breakout_assignments` | `id`, `breakout_room_id FK`, `user_id FK`; `UNIQUE (breakout_room_id, user_id)` |

### 2. API
Các endpoint dưới đây cần quyền host, trừ khi ghi khác.

| Endpoint | Xử lý |
|---|---|
| `POST /v1/meetings/{code}/breakouts/shuffle` với body `{ roomCount }` | Trả đề xuất phân bổ ngẫu nhiên những người đang trong phòng chính; **không lưu** |
| `POST /v1/meetings/{code}/breakouts` với body `{ rooms: [{ name, userIds[] }], durationMinutes? }` | Tạo các phòng nhỏ (tên phòng LiveKit: `{livekitRoom chính}-br{index}`), chạy `ensureRoom` cho từng phòng, lưu phân bổ, gửi `BREAKOUT_ASSIGNED { breakoutId, name, endsAt }` cho từng người qua STOMP. Mỗi session chỉ có 1 bộ phòng nhỏ đang mở |
| `GET /v1/meetings/{code}/breakouts` (người trong session) | Danh sách phòng nhỏ đang mở, thành viên từng phòng, `endsAt` |
| `POST /v1/meetings/{code}/breakouts/{id}/join` (người được phân vào phòng đó, hoặc người có quyền host) | Trả token của phòng nhỏ: identity giữ nguyên, metadata thêm `breakoutId`. Response giống `MeetingJoinResponseDto` |
| `POST /v1/meetings/{code}/breakouts/close` | Gửi `BREAKOUT_CLOSED { returnInSeconds: 30 }` cho mọi người trong session. Sau 60 giây thì gọi `deleteRoom` cho các phòng nhỏ và điền `closed_at` |
| `POST /v1/meetings/{code}/breakouts/help` (người tham gia) | Gửi `BREAKOUT_HELP_REQUESTED` tới người có quyền host |

### 3. Hẹn giờ
Job chạy mỗi 30 giây: phòng nhỏ nào đã quá `ends_at` thì tự đóng, giống thao tác `close`.

### 4. Điểm danh
Webhook của phòng nhỏ sẽ **không** khớp tên phòng chính, nên bị bỏ qua (điểm danh chỉ tính phòng chính). Ghi chú lại hành vi này.

### 5. Session kết thúc
Đóng mọi phòng nhỏ còn mở.

## Phần FE

### 6. Phía host: panel "Hoạt động" → "Phòng nhóm nhỏ"
- **Thiết lập:**
  - chọn số phòng, nút "Xáo ngẫu nhiên" (gọi `shuffle`), kéo thả người giữa các phòng, đổi tên phòng
  - chọn thời lượng: không giới hạn, hoặc 5 / 10 / 15 / 30 phút
  - nút "Mở phòng"
- **Khi đang mở:**
  - danh sách phòng kèm số người và đồng hồ đếm ngược
  - nút "Tham gia" từng phòng: host ghé vào phòng đó
  - nút "Đóng tất cả các phòng"
  - nhận `BREAKOUT_HELP_REQUESTED` thì hiện thông báo kèm nút "Tham gia phòng đó"

### 7. Phía người tham gia
- Nhận `BREAKOUT_ASSIGNED` thì hiện modal "Bạn được chuyển vào {name}", tự chuyển sau 10 giây; có nút "Tham gia ngay".
- Khi chuyển phòng:
  1. Ngắt phòng chính.
  2. Gọi `…/breakouts/{id}/join`.
  3. Kết nối phòng nhỏ, giữ nguyên lựa chọn thiết bị.
- Trong phòng nhỏ:
  - banner trên cùng: "{name} · còn mm:ss"
  - nút "Yêu cầu trợ giúp" và "Quay lại phòng chính" (gọi lại `joinMeeting`)
- Nhận `BREAKOUT_CLOSED` thì đếm ngược 30 giây ("Phòng nhóm nhỏ sắp đóng"), rồi tự quay về phòng chính.

### 8. Không nhầm với rời phòng
Lý do ngắt kết nối khi chuyển phòng là `CLIENT_INITIATED`. Cần xử lý để **không** hiện màn hình "Bạn đã rời khỏi cuộc họp" trong trường hợp này.

## Kiểm tra
- 6 người được chia vào 2 phòng: mỗi người chỉ thấy người cùng phòng.
- Host ghé từng phòng được.
- "Yêu cầu trợ giúp" tới được host.
- Hết giờ hoặc host đóng phòng: mọi người tự quay về phòng chính.
- Chat và điểm danh của phòng chính không bị ảnh hưởng.
- `./mvnw test` và `npm run build` đều xanh.

Báo cáo theo §12.
