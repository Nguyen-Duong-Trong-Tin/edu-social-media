# T55 · FE: gọi trực tiếp (đổ chuông) và thay cuộc gọi 1-1 cũ

> **Repo:** `social-media-fe` · **Cần xong trước:** T21, T22, T23, backend T16 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §5.2 nhóm "Mời/gọi", §8 (`RING*`), §11.1 (`ring=`).

## Mục tiêu
Giống tính năng "Gọi" của Meet:
- Chọn một hoặc nhiều người rồi bấm "Gọi video".
- Phía người được gọi đổ chuông; phần nhận cuộc gọi đã có ở T21.
- Phía người gọi thấy màn hình "Đang gọi…" cho tới khi có người bắt máy.

Về lâu dài, tính năng này thay cho cuộc gọi P2P cũ trong RoomChat.

## Việc cần làm

### 1. Hook `src/hooks/useStartCall.ts`
`startCall(userIds: number[])`:
1. Gọi `createInstantCall({ userIds })`.
2. `navigate('/meet/' + code + '?autojoin=1&ring=' + userIds.join(','))`.

### 2. Đổ chuông sau khi vào phòng (`MeetingPage` / `MeetingRoom`)
Khi URL có `ring=` và đã kết nối phòng thì gọi `ringUsers(code, ids)`, rồi hiện overlay "Đang gọi…":
- avatar và tên của từng người được gọi (lấy qua `searchUsers` hoặc dữ liệu đã chọn trước đó, truyền qua `location.state`)
- âm chờ phía người gọi (`startRingtone('outgoing')` trong `helpers/sound.ts`)
- nút "Huỷ": gọi `cancelRing(code)`

**Overlay biến mất khi:**
- có người được gọi vào phòng (thấy participant `user-{id}` tương ứng), hoặc
- sau 45 giây: hiện "Không có ai trả lời", nút "Gọi lại" và "Rời"

**Khi nhận `RING_DECLINED`:** toast "{fullName} đã từ chối cuộc gọi". Nếu mọi người được gọi đều đã từ chối thì hiện "Cuộc gọi bị từ chối".

### 3. Thẻ "Gọi" trên trang `/meet`
- Ô tìm người (`searchUsers`), cho chọn nhiều người (hiện dạng chip có avatar).
- Nút "Gọi video" gọi `startCall`.

### 4. Gọi thêm người khi đang họp
Trong `InviteModal` (T24), thêm nút "Gọi" cạnh mỗi kết quả tìm kiếm. Bấm thì gọi `ringUsers(code, [id])` ngay trong phòng đang họp.

### 5. RoomChat cũ
`pages/RoomChat` đang có cuộc gọi P2P, signaling qua socket.io của backend Node cũ.
- **Chỉ thay** nút gọi audio/video trong RoomChat bằng `startCall([otherUserId])` **khi** RoomChat đã dùng dữ liệu của backend Java, tức là đã có `userId` dạng số của người kia.
- Nếu chưa thì để TODO trong code, ghi rõ trong báo cáo, và **không xoá** code P2P cũ.

## Kiểm tra
1. User A gọi user B từ trang `/meet`: B thấy modal đổ chuông (T21) và bấm Trả lời → cả hai vào cùng phòng, overlay phía A biến mất.
2. B bấm Từ chối: A nhận toast.
3. Không ai bắt máy: sau 45 giây hiện "Không có ai trả lời".
4. Gọi thêm người khi đang họp được.
5. `npm run build` xanh.

Báo cáo theo §12.
