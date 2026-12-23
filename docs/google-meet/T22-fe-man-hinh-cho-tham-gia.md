# T22 · FE: trang `/meet/:code`: màn hình chờ, xin vào phòng, tham gia

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T20, T21, backend T12 và T14 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.5, §2.6, §5.1 (Detail/Join DTO), §7, §8, §11.1, §11.4.

## Mục tiêu
Mở link `…/meet/abc-defg-hij` thì thấy **màn hình chờ** giống Meet:
- xem trước camera, chọn mic, loa và camera
- biết ai đang trong cuộc gọi

Từ đó người dùng vào thẳng, hoặc "Yêu cầu tham gia" và chờ duyệt, hoặc chờ người tổ chức mở phòng.

## Việc cần làm

### 1. `src/views/meet/MeetingView.vue` và `components/UserMeeting.vue`: máy trạng thái
`MeetingView.vue` đọc mã từ route; `UserMeeting.vue` giữ các trạng thái:
`loading → lobby → asking → joining → inCall → left | ended | denied | invalid | error`

- "Chờ người tổ chức" và "không được vào" không phải trạng thái riêng, mà là `joinMode` của màn hình chờ (`lobby`).
- Bị mời ra và chuyển sang thiết bị khác là lý do rời phòng, do màn hình sau cuộc gọi hiển thị (T23).
- **Chưa đăng nhập** (không có cookie): chuyển tới `/login?redirect=/meet/{code}`. T56 sẽ thay bằng luồng khách.
- **Mã sai định dạng hoặc API trả 404**: màn hình "Không tìm thấy cuộc họp. Hãy kiểm tra lại mã hoặc đường liên kết", có nút về `/meet`.
- **Tiêu đề tab**: `"{title} – EduMeet"`.

### 2. Màn hình chờ: `src/views/meet/lobby/`
Nền sáng, 2 cột, tương tự Meet. Cột trái là `PreviewPanel.vue`, cột phải là `PreJoinScreen.vue`.

**Cột trái**
- Khung xem trước camera lớn: tỉ lệ 16:9, bo góc, hình lật gương, tên mình ở góc dưới.
- Trên khung có 2 nút tròn để bật/tắt mic và camera; tắt thì nút chuyển màu đỏ.
- Nút "Hiệu ứng" để sẵn, chưa làm gì (T50).
- Thanh mức âm lượng micrô.
- Dưới khung là 3 ô chọn thiết bị (`DeviceSelect.vue`):
  - Micrô
  - Loa: chỉ hiện nếu trình duyệt hỗ trợ `setSinkId`
  - Camera
- Composable `useDeviceChoices` nhớ lựa chọn thiết bị, dùng `loadUserChoices` và `saveUserChoices` của `@livekit/components-core`.
- Composable `usePreviewTrack` mở thiết bị để xem trước, dùng `createLocalAudioTrack` và `createLocalVideoTrack` của `livekit-client`. Mở mic và camera riêng, để cái này lỗi không kéo theo cái kia.
- Nếu `muteOnEntry` đang bật thì mặc định tắt mic.
- Lỗi quyền thiết bị (bị chặn, không có thiết bị): hiện hướng dẫn mở quyền trong trình duyệt. Người dùng vẫn được vào phòng mà không bật mic/camera.

**Cột phải**
- Tiêu đề "Bạn đã sẵn sàng tham gia?" và tên cuộc họp.
- Dòng trạng thái:
  - "Không có ai khác ở đây", hoặc
  - "{A}, {B} và {n} người khác đang tham gia" kèm các avatar xếp chồng.
- Nếu `recordingActive`: dòng "Cuộc họp này đang được ghi lại".
- **Nút chính** theo `joinMode`:

| `joinMode` | Hiển thị |
|---|---|
| `DIRECT` | Nút "Tham gia ngay" |
| `ASK` | Nút "Yêu cầu tham gia" |
| `WAIT_FOR_HOST` | Nút bị khoá, kèm dòng "Đang chờ người tổ chức bắt đầu cuộc họp…". Tự gọi lại `getMeeting` mỗi 5 giây và khi nhận `MEETING_STARTED`; khi `joinMode` đổi thì tự mở khoá. |
| `DENIED` | Dòng "Bạn không thể tham gia cuộc họp này" và nút về `/meet` |

- Nếu `alreadyInCall`: hiện dòng "Bạn đang tham gia cuộc họp này trên một thiết bị khác" và nút "Chuyển sang thiết bị này". Nút này vẫn gọi join; LiveKit sẽ tự ngắt thiết bị cũ.

### 3. Luồng "Yêu cầu tham gia"
- Gọi `createJoinRequest(code)`, rồi chuyển sang màn hình `asking`:
  - spinner, dòng "Đang yêu cầu tham gia… Bạn sẽ vào khi có người cho phép"
  - nút "Huỷ" → gọi `cancelJoinRequest`
  - vẫn giữ khung xem trước camera
- Nếu API trả `status = ADMITTED` thì join luôn.
- Nghe các sự kiện bằng `useMeetingEvent`, đồng thời gọi `getMyJoinRequest` mỗi 3 giây để dự phòng:

| Sự kiện | Xử lý |
|---|---|
| `JOIN_REQUEST_APPROVED` | Tự động join |
| `JOIN_REQUEST_DENIED` | Màn hình "Ai đó trong cuộc gọi đã từ chối yêu cầu của bạn", có nút "Yêu cầu lại" |
| `MEETING_ENDED` | Màn hình "Cuộc họp đã kết thúc" |

### 4. Join
Gọi `joinMeeting(code)` và xử lý kết quả:

| Kết quả | Xử lý |
|---|---|
| 403 `ASK_TO_JOIN` | Về màn hình chờ với `joinMode = ASK` |
| 403 `WAIT_FOR_HOST` | Về màn hình chờ với `joinMode = WAIT_FOR_HOST` |
| 403 `ACCESS_DENIED` | Về màn hình chờ với `joinMode = DENIED` |
| 503 | Toast "Máy chủ họp tạm thời không khả dụng, vui lòng thử lại" |
| Thành công | Chuyển sang `inCall` với `{ serverUrl, token, role, sessionId }` cùng lựa chọn thiết bị, rồi hiện `room/MeetingRoom.vue` |

**Riêng task này**, `MeetingRoom` chỉ là bản tạm để test ngay:
```ts
const room = new Room()
const media = useTemplateRef<HTMLElement>('media')

room
  .on(RoomEvent.TrackSubscribed, (track) => media.value?.append(track.attach()))
  .on(RoomEvent.TrackUnsubscribed, (track) => track.detach().forEach((element) => element.remove()))
  .on(RoomEvent.Disconnected, () => emit('left'))

onMounted(async () => {
  await room.connect(props.join.serverUrl, props.join.token)
  await room.localParticipant.enableCameraAndMicrophone()
})
onBeforeUnmount(() => room.disconnect())
```
T23 sẽ thay bằng phòng họp thật.

### 5. Query string
- `?instant=1` hoặc `?autojoin=1`, và `joinMode = DIRECT`: bỏ qua màn hình chờ, vào luôn với lựa chọn thiết bị đã lưu.
- Riêng `instant=1`: sau khi vào, hiện thẻ "Cuộc họp của bạn đã sẵn sàng" gồm:
  - link và nút sao chép
  - nút "Thêm người khác" (mở `InviteDialog` ở T24; tạm thời có thể chỉ sao chép link)
  - dòng ghi chú "Người dùng link này cần được bạn cho phép khi không thuộc danh sách tin cậy"

### 6. Login quay lại đúng trang
Kiểm tra trang Login đã điều hướng về `redirect` (T03 đã làm). Nếu chưa thì sửa.

## Kiểm tra
Dùng 2 trình duyệt với 2 user khác nhau:
1. Host mở link và vào thẳng.
2. User ngoài nhóm, với meeting `TRUSTED`, bấm "Yêu cầu tham gia".
3. Host duyệt bằng Postman (`approve`): user tự vào phòng.
4. Deny thì user thấy màn hình bị từ chối.
5. Meeting nhóm: member thấy "Đang chờ người tổ chức…"; host vào thì member tự được mở khoá.
6. `alreadyInCall` hoạt động: mở tab thứ hai rồi bấm "Chuyển sang thiết bị này".
7. `npm run build` xanh.

## Không làm trong task này
Chưa làm giao diện phòng họp thật (T23).

Báo cáo theo §12.
