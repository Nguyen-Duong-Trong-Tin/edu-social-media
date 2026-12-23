# T24 · FE: các panel Mọi người / Chat / Điều khiển host, giơ tay, cảm xúc, duyệt người vào

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T23, backend T14, T15, T16 (phần mời), T17 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §2.8, §2.10, §8, §9.2, §9.4, §9.5, §11.3.

## Mục tiêu
Hoàn thiện phần tương tác trong cuộc gọi giống Meet:
- danh sách người tham gia, kèm các thao tác của host
- duyệt người xin vào
- chat
- giơ tay, thả cảm xúc
- bảng "Điều khiển của người tổ chức"

## Việc cần làm

### 1. Khung panel bên phải
- Rộng 360px, có nút đóng; mỗi lúc chỉ mở 1 panel.
- Trên mobile hiện dạng `BottomSheet`.
- Nút mở panel trên `ControlBar` có badge số lượng.

### 2. Panel "Mọi người"
- Ô tìm kiếm.
- Nút "Thêm người": mở `src/views/meet/room/overlays/InviteDialog.vue`, gồm tìm user (`searchUsers`), mời (`inviteToMeeting`) và sao chép link.

**Mục "Đang chờ"** (chỉ người có quyền host thấy):
- Danh sách lấy từ `getJoinRequests`.
- Cập nhật realtime qua `useMeetingEvent` với `JOIN_REQUEST_CREATED`, `JOIN_REQUEST_CANCELED`, `JOIN_REQUEST_RESOLVED`.
- Mỗi người có 2 nút "Cho phép" và "Từ chối". Có thêm nút "Cho phép tất cả".

**Mục "Trong cuộc họp (n)"**
- Mỗi người hiện: avatar; tên kèm nhãn "(Bạn)", "Người tổ chức" hoặc "Người đồng tổ chức"; icon mic; ✋ nếu đang giơ tay.
- Người đang giơ tay xếp lên đầu, theo thứ tự `handRaisedAt`.
- Menu ⋮ của mỗi người (chỉ người có quyền host thấy):
  - Ghim
  - Tắt tiếng (`muteParticipant` với `MICROPHONE`)
  - Dừng trình bày (`SCREEN_SHARE`)
  - Đặt hoặc bỏ đồng tổ chức (chỉ HOST): `addCoHost` / `removeCoHost`
  - Hạ tay
  - Xoá khỏi cuộc họp: hỏi xác nhận, rồi `removeParticipant`
- Nút "Tắt tiếng tất cả" (`muteAll`) và "Hạ tay tất cả" (`lowerAllHands`).

### 3. Báo có người xin vào (người có quyền host, khi panel Mọi người đang đóng)
- Hiện toast ở góc, giữ tới khi xử lý xong: "{name} muốn tham gia cuộc gọi này", kèm nút "Cho phép" và "Xem" (mở panel), và phát âm `knock`.
- Nhiều người cùng xin thì gộp thành: "{n} người muốn tham gia".

### 4. Panel "Chat" (tin nhắn trong cuộc gọi)
**Tải và nhận tin nhắn**
- Vào phòng thì tải lịch sử bằng `getMeetingMessages`.
- Nhận realtime qua `RoomEvent.DataReceived` với topic `chat`, gồm `MESSAGE_CREATED` và `MESSAGE_DELETED`. Bỏ tin trùng theo `id`.

**Gửi tin nhắn**
- Gửi bằng `sendMeetingMessage`.
- Enter để gửi, Shift+Enter để xuống dòng.

**Hiển thị**
- Mỗi tin gồm tên người gửi, giờ (HH:mm) và nội dung.
- Link trong nội dung tự thành thẻ `<a target="_blank" rel="noopener">`.
- **Không** render HTML.
- Trên cùng panel có dòng ghi chú: "Tin nhắn được lưu lại trong cuộc họp này. Người tham gia sau vẫn xem được."

**Khi chat bị khoá** (`allowChat = false` và mình không có quyền host)
- Khoá ô nhập, hiện dòng "Người tổ chức đã tắt tính năng nhắn tin".

**Khi panel đang đóng**
- Nút Chat có badge số tin chưa đọc.
- Popup xem trước tin mới hiện ở góc dưới trong 3 giây.
- Phát âm `message`.

### 5. Giơ tay
- Nút ✋ trên thanh điều khiển, phím tắt `Ctrl/⌘+Alt+H`. Bấm thì gọi `setHand(code, !raised)`.
- Thứ tự giơ tay hiện trên ô video và trong danh sách.
- Người có quyền host nhận toast "{name} đã giơ tay" kèm nút "Mở danh sách", và phát âm `hand`.
- Host hạ tay người khác được.

### 6. Cảm xúc
- Thanh emoji: 💖 👍 🎉 👏 😂 😮 😢 🤔 👎.
- Bấm thì gửi `localParticipant.publishData(encode(payload), { reliable: false, topic: 'reaction' })`, với payload theo §9.5.
- Hiển thị (animation bằng CSS):
  - emoji bay lên từ góc dưới bên trái, kèm tên người gửi
  - emoji đó cũng hiện ngắn trên ô video của người gửi
- Ẩn nút nếu `allowReactions = false`, trừ người có quyền host.
- Giới hạn tối đa 1 cảm xúc mỗi 0,5 giây.

### 7. Panel "Điều khiển của người tổ chức" (chỉ người có quyền host)
- Nhóm công tắc "Cho phép mọi người":
  - Chia sẻ màn hình
  - Gửi tin nhắn trò chuyện
  - Gửi biểu tượng cảm xúc
  - Bật micrô
  - Bật video
- "Quyền truy cập cuộc họp": Mở / Tin cậy / Hạn chế, mỗi lựa chọn kèm mô tả ngắn.
- "Người tổ chức phải tham gia trước".
- "Tắt tiếng người tham gia khi vào".
- Mỗi thay đổi gọi `updateMeeting(code, {…})`.
- Trạng thái các công tắc đọc từ metadata phòng (`useRoomState`), nên tự cập nhật trên máy của mọi host.

### 8. Panel "Hoạt động"
Liệt kê các mục: Ghi lại (T31), Phụ đề và bản chép lời (T51), Ghi chú cho tôi (T52), Bình chọn và Hỏi đáp (T53), Phòng nhóm nhỏ (T54). Mục chưa làm thì hiện nhãn "Sắp ra mắt".

### 9. Âm thanh vào/ra
Khi phòng có tối đa 8 người, phát âm `join` khi có người vào và `leave` khi có người ra.

## Kiểm tra
Thử với 3 trình duyệt:
- Mỗi thao tác của host (tắt tiếng, xoá, đồng tổ chức, hạ tay, khoá chat/mic/màn hình) hiện đúng trên máy khác.
- Duyệt người xin vào ngay trong cuộc gọi.
- Chat 2 chiều; người vào sau thấy được tin cũ.
- Cảm xúc và giơ tay hiện ở mọi máy.
- `npm run build` xanh.

## Không làm trong task này
Chưa làm ghi hình (T31), chưa làm phụ đề (T51).

Báo cáo theo §12.
