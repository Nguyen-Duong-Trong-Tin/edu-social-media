# T55 · FE: gọi trực tiếp (đổ chuông)

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T21, T22, T23, backend T16 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §5.2 nhóm "Mời/gọi", §8 (`RING*`), §11.1 (`ring=`).

## Mục tiêu
Giống tính năng "Gọi" của Meet:
- Chọn một hoặc nhiều người rồi bấm "Gọi video".
- Phía người được gọi đổ chuông; phần nhận cuộc gọi đã có ở T21.
- Phía người gọi thấy màn hình "Đang gọi…" cho tới khi có người bắt máy.

## Việc cần làm

### 1. Composable `src/composables/useStartCall.ts`
`startCall(people: ICallee[])`, với `ICallee` gồm `id`, `fullName`, `avatar`:
1. Gọi `createInstantCall({ userIds })`.
2. `router.push` tới `/meet/{code}?autojoin=1&ring={userIds}`, kèm danh sách người được gọi trong `state: { callees }`.

### 2. Đổ chuông sau khi vào phòng: `src/views/meet/room/overlays/OutgoingCall.vue`
Khi đã kết nối phòng thì gọi `ringUsers(code, ids)` với những người có **cả** trong `ring=` lẫn trong `history.state.callees`, rồi hiện overlay "Đang gọi…". Mở một link có sẵn `ring=` thì **không** gọi ai, để không ai dùng link khiến người khác gọi điện hộ mình.

Overlay gồm:
- avatar và tên của từng người được gọi
- âm chờ phía người gọi (`startRingtone('outgoing')` trong `src/utils/sound.ts`)
- nút "Huỷ": gọi `cancelRing(code)`

**Overlay biến mất khi:**
- có người được gọi vào phòng (thấy participant `user-{id}` tương ứng), hoặc
- sau 45 giây: hiện "Không có ai trả lời", nút "Gọi lại" và "Rời"

**Khi nhận `RING_DECLINED`:** toast "{fullName} đã từ chối cuộc gọi". Nếu mọi người được gọi đều đã từ chối thì hiện "Cuộc gọi bị từ chối".

### 3. Thẻ "Gọi" trên trang `/meet`
- Ô tìm người (`searchUsers`), cho chọn nhiều người (hiện dạng chip có avatar).
- Nút "Gọi video" gọi `startCall`.
- Đặt ở `src/components/meet/CallCard.vue`.

### 4. Gọi thêm người khi đang họp
Trong `InviteDialog` (T24), thêm nút "Gọi" cạnh mỗi kết quả tìm kiếm. Bấm thì gọi `ringUsers(code, [id])` ngay trong phòng đang họp.

### 5. Trang chat
Web người dùng chưa có trang chat. Khi làm trang đó, nút gọi video của cuộc trò chuyện dùng lại `startCall([người kia])`, không viết luồng gọi riêng.

## Kiểm tra
1. User A gọi user B từ trang `/meet`: B thấy modal đổ chuông (T21) và bấm Trả lời → cả hai vào cùng phòng, overlay phía A biến mất.
2. B bấm Từ chối: A nhận toast.
3. Không ai bắt máy: sau 45 giây hiện "Không có ai trả lời".
4. Gọi thêm người khi đang họp được.
5. `npm run build` xanh.

Báo cáo theo §12.
