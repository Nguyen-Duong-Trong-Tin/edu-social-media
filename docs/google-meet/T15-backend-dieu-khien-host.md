# T15 · Backend: điều khiển của host, giơ tay, áp dụng cài đặt ngay khi đang họp

> **Repo:** `edu-social-media` · **Cần xong trước:** T12 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §2.7, §2.8, §9.2–9.4, §5.2 nhóm "Host", §7.

## Mục tiêu
Người tổ chức có đủ các quyền như "Host controls" của Meet:
- tắt mic một người hoặc tất cả
- dừng phần trình bày của một người
- mời một người ra khỏi phòng
- cấp quyền đồng tổ chức
- hạ tay

Người tham gia giơ và hạ tay được. Khi host đổi cài đặt (khoá chat, mic, camera, chia sẻ màn hình…), thay đổi có hiệu lực **ngay** trong phòng.

## Quy tắc chung
- Mọi endpoint ở đây đều cần có session đang chạy, nếu không trả 409 `MEETING_NOT_LIVE`.
- Người bị tác động phải đang kết nối trong phòng (`getParticipant` có kết quả), nếu không trả 409 `PARTICIPANT_NOT_IN_ROOM`.
- Không có quyền thì trả 403 `NOT_HOST`.
- Áp dụng §2.3:
  - Không ai tác động được lên HOST.
  - CO_HOST không mời CO_HOST khác ra.
  - Chỉ HOST mới cấp hoặc bỏ co-host.

## Việc cần làm

### 1. Tắt mic, camera hoặc trình bày của một người
`POST /v1/meetings/{code}/participants/{userId}/mute`, body `{ "source": "MICROPHONE" | "CAMERA" | "SCREEN_SHARE" }`. Mặc định là `MICROPHONE`.
- Lấy các track của participant theo source. `SCREEN_SHARE` gồm cả `SCREEN_SHARE_AUDIO`.
- Gọi `mutePublishedTrack(room, identity, trackSid, true)` cho từng track.
- Không có tính năng bật hộ.

### 2. Tắt mic tất cả
`POST /v1/meetings/{code}/mute-all`: tắt microphone của mọi participant có `role = PARTICIPANT` trong metadata.

### 3. Mời ra khỏi phòng
`POST /v1/meetings/{code}/participants/{userId}/remove`:
1. Gọi `removeParticipant`.
2. Upsert admission của session thành `REMOVED`, điền `resolved_by` và `resolved_at`.

Người bị mời ra muốn vào lại thì phải gửi yêu cầu (T14).

### 4. Cấp hoặc bỏ đồng tổ chức (chỉ HOST)
`PUT /v1/meetings/{code}/co-hosts/{userId}` và `DELETE /v1/meetings/{code}/co-hosts/{userId}`:
- **PUT:** upsert `meeting_participants` với role `CO_HOST`.
- **DELETE:** hạ role về `INVITEE`, để người đó vẫn là người tin cậy.
- Hai endpoint này không bắt buộc người kia đang trong phòng. Nếu người đó đang trong phòng thì cập nhật luôn:
  - metadata: `role` mới
  - quyền publish mới: `updateParticipantPermission`
- Với meeting nhóm, OWNER/TEACHER **luôn** là CO_HOST theo §2.3, nên DELETE không có tác dụng với họ. Khi đó trả 409 kèm message giải thích.

### 5. Giơ tay
`POST /v1/meetings/{code}/hand`, body `{ "raised": true | false }`:
- Chỉ áp dụng cho chính mình, và mình phải đang kết nối trong phòng.
- Đọc metadata hiện tại, sửa `handRaisedAt` (epoch ms hoặc `null`), rồi ghi lại bằng `updateParticipantMetadata`.

### 6. Hạ tay người khác (quyền host)
- `POST /v1/meetings/{code}/participants/{userId}/lower-hand`
- `POST /v1/meetings/{code}/lower-all-hands`

### 7. Mở rộng `PATCH /v1/meetings/{code}` (T11)
Sau khi lưu, nếu đang có session:
1. Gọi `MeetingRoomStateService.pushRoomMetadata(meeting)`.
2. Với mọi participant có `role = PARTICIPANT`: gọi `updateParticipantPermission(publishSources mới)`.
3. Nếu vừa **tắt** `allowMicrophone`, `allowCamera` hoặc `allowScreenShare`, tắt luôn các track tương ứng đang bật của những participant đó.

### 8. Gom code đọc và ghi metadata participant
Đặt trong `MeetingRoomStateService`, dùng chung cho mọi chỗ. Metadata là JSON lỗi thì coi như object rỗng và giữ các trường mặc định.

## Kiểm tra
Dùng 2–3 client LiveKit với token lấy từ `/join` (hoặc đợi FE T23):
- `mute` làm track bị tắt trên mọi client.
- `remove`: người bị mời bị ngắt kết nối; gọi `/join` lại thì nhận 403 `ASK_TO_JOIN`.
- Cấp co-host: metadata `role` đổi, và người đó trình bày được dù `allowScreenShare = false`.
- Giơ tay: metadata `handRaisedAt` thay đổi.
- `PATCH allowMicrophone = false` khi đang họp: participant không bật được mic nữa.

Unit test cho các quy tắc quyền (ai được tác động lên ai). `./mvnw test` xanh.

## Không làm trong task này
Chưa làm chat (T17), chưa làm mời qua email (T16).

Báo cáo theo §12.
