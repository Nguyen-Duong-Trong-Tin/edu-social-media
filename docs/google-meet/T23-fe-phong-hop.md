# T23 · FE: phòng họp: lưới video, trình bày, thanh điều khiển, rời và kết thúc

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T22 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.7, §2.8, §9.2, §9.4, §9.7, §11.2, §11.4.

## Mục tiêu
Thay bản tạm ở T22 bằng **phòng họp tự viết** theo phong cách Meet:
- giao diện tối, lưới video
- làm nổi người đang nói, ghim người
- trình bày màn hình, đổi bố cục
- thanh điều khiển dưới
- rời phòng hoặc kết thúc cho mọi người
- màn hình sau cuộc gọi

## Việc cần làm

Các đường dẫn `room/…` dưới đây tính từ `src/views/meet/`.

### 1. `room/MeetingRoom.vue`
- Tạo `new Room({ adaptiveStream: true, dynacast: true, publishDefaults: { simulcast: true } })` và chia sẻ cho các component con bằng composable `useRoom`.
- Composable `useRoomConnection` lo việc kết nối:
  - gọi `room.connect(serverUrl, token)`, rồi bật mic và camera theo lựa chọn ở màn hình chờ
  - phát tiếng của người khác: gặp `RoomEvent.TrackSubscribed` với track audio thì gọi `track.attach()`
  - gặp `RoomEvent.Disconnected` thì báo lý do ra ngoài
  - ngắt kết nối khi component unmount
- Khi trình duyệt chặn tiếng (`room.canPlaybackAudio = false`): hiện nút "Nhấn để bật âm thanh", bấm thì gọi `room.startAudio()`.
- Composable `useMeetingUi` giữ những gì chỉ có trên máy mình: panel đang mở, ô đang ghim, bố cục.

### 2. Giao diện
- Màu sắc theo §11.4, viết bằng Tailwind.
- Component tự viết bằng Vue. `@livekit/components-core` chỉ dùng cho phần logic, ví dụ `sortTrackReferences` và `updatePages` để xếp ô video và phân trang.
- Tạo các composable dùng chung trong `room/composables/`:
  - `useRoomState()`: parse metadata phòng (§9.4), có giá trị mặc định an toàn.
  - `useParticipantMeta(() => participant)`: parse metadata participant (§9.2). `useIsSpeaking` và `useConnectionQuality` nằm cùng file `useParticipant.ts`.
  - `useMyRole()`.

### 3. Bố cục
Có menu "Thay đổi bố cục", lựa chọn lưu vào localStorage. Bốn chế độ:

| Chế độ | Hành vi |
|---|---|
| **Tự động** | Có người trình bày: màn hình chia sẻ hiện lớn, kèm một dải người tham gia. Không ai trình bày: lưới, ưu tiên người đang nói. |
| **Xếp kề** | Lưới, có thanh trượt "Số ô tối đa" từ 6 đến 49; nhiều người hơn thì phân trang. |
| **Tiêu điểm** | Chỉ hiện người đang nói hoặc người được ghim. |
| **Thanh bên** | Một người hiện lớn, những người khác ở cột bên phải. |

Có thêm 2 tuỳ chọn: "Ẩn ô không có video" và "Hiển thị chính mình".

### 4. `room/layouts/ParticipantTile.vue`
- Có video thì hiện video; video của chính mình lật gương.
- Tắt camera thì hiện avatar tròn: ảnh lấy từ metadata, không có ảnh thì dùng chữ cái đầu trên nền màu (màu tính theo `userId`).
- Tên ở góc dưới bên trái: hiện "Bạn" với chính mình, thêm "(Người tổ chức)" nếu là HOST.
- Icon mic tắt.
- Khi đang nói (`useIsSpeaking`): viền xanh và biểu tượng sóng âm.
- Icon mạng yếu (`useConnectionQuality`).
- Nút ghim xuất hiện khi rê chuột vào.
- Huy hiệu ✋ nếu metadata có `handRaisedAt`.

### 5. Trình bày màn hình
- Bật bằng `localParticipant.setScreenShareEnabled(true, { audio: true, selfBrowserSurface: 'exclude' })`.
- Khi mình đang trình bày: banner "Bạn đang trình bày" với nút "Dừng trình bày". Bố cục tự chuyển theo.
- **Khi bị host khoá** (đọc từ metadata phòng):
  - `allowScreenShare = false` và mình không có quyền host: khoá nút, tooltip "Người tổ chức đã tắt tính năng chia sẻ màn hình".
  - `allowMicrophone = false` và `allowCamera = false` xử lý tương tự.
  - Đang bật mà bị khoá thì hiện toast, ví dụ "Người tổ chức đã tắt micrô của mọi người".

### 6. `room/controls/ControlBar.vue`: thanh điều khiển dưới
**Bên trái:** giờ hiện tại (HH:mm) và mã cuộc họp.

**Ở giữa:**
- Mic, kèm mũi tên chọn thiết bị
- Camera, kèm mũi tên chọn thiết bị
- CC: để chỗ, T51 làm
- Cảm xúc: để chỗ, T24 làm
- Trình bày
- Giơ tay: để chỗ, T24 làm
- Nút "⋮" mở menu: Thay đổi bố cục, Cài đặt, Phím tắt; T31 thêm "Ghi lại", T50 thêm "Hiệu ứng"
- Nút đỏ rời phòng

**Bên phải:**
- Chi tiết cuộc họp (ⓘ)
- Mọi người, kèm số người
- Chat
- Hoạt động
- Điều khiển của người tổ chức: chỉ hiện với người có quyền host

Các panel bên phải để trống chờ T24. **Riêng "Chi tiết cuộc họp"** làm luôn trong task này: thông tin tham gia gồm link, nút sao chép và mã.

### 7. Rời phòng và kết thúc
- Người thường bấm nút đỏ thì rời ngay.
- Người có quyền host bấm nút đỏ thì mở menu:
  - "Rời cuộc gọi"
  - "Kết thúc cuộc gọi cho mọi người": hỏi xác nhận, rồi gọi `endMeeting`

### 8. `src/views/meet/components/PostCallScreen.vue`
Hiện theo `DisconnectReason`:

| Lý do | Màn hình |
|---|---|
| `CLIENT_INITIATED` | "Bạn đã rời khỏi cuộc họp", nút "Tham gia lại" và "Quay lại màn hình chính", đếm ngược 60 giây rồi tự về `/meet` |
| `PARTICIPANT_REMOVED` | "Bạn đã bị người tổ chức xoá khỏi cuộc họp", nút "Yêu cầu tham gia lại" |
| `ROOM_DELETED` | "Cuộc họp đã kết thúc" |
| `DUPLICATE_IDENTITY` | "Bạn đã tham gia cuộc họp này trên thiết bị khác", nút "Chuyển về đây" |

Khi mất mạng, LiveKit tự kết nối lại. Trong lúc đó hiện banner "Đang kết nối lại…", dựa vào `ConnectionState`.

### 9. Hộp thoại "Cài đặt": `room/overlays/SettingsDialog.vue`
- Chọn micrô, loa và camera bằng `DeviceField.vue`.
- Chất lượng video gửi và nhận: Tự động / HD 720p / SD 360p.

### 10. Phím tắt
- `Ctrl/⌘+D`: bật/tắt mic.
- `Ctrl/⌘+E`: bật/tắt camera.
- Có bảng liệt kê phím tắt trong menu "⋮".

### 11. Responsive
Khi màn hình rộng dưới 768px:
- lưới tối đa 4 ô
- thanh điều khiển thu gọn, các nút phụ đưa vào menu "⋮"
- panel bên phải hiện dạng `BottomSheet` kéo từ dưới lên

## Kiểm tra
Thử với 3 tab hoặc 2 máy:
- Video và tiếng chạy; viền người đang nói đổi đúng.
- Ghim một người được.
- Trình bày màn hình: bố cục tự chuyển.
- Đổi đủ 4 bố cục; reload vẫn giữ lựa chọn.
- Rời rồi tham gia lại được.
- Host kết thúc cho mọi người: tất cả thấy màn hình "Cuộc họp đã kết thúc".
- Host khoá mic (`PATCH allowMicrophone = false`): người thường không bật được mic.
- Màn hình hẹp hiển thị đúng.
- `npm run build` xanh.

## Không làm trong task này
Chưa làm các panel Mọi người, Chat, Host, Cảm xúc, Giơ tay (T24).

Báo cáo theo §12.
