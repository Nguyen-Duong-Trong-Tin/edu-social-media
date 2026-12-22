# T21 · FE: kết nối realtime (STOMP) và sự kiện toàn cục (đổ chuông, lời mời, cuộc họp bắt đầu)

> **Repo:** `social-media-fe` · **Cần xong trước:** T03, backend T14 (T16 cho đổ chuông và lời mời) · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §8, §10.2, §11.2.

## Mục tiêu
FE nhận được sự kiện realtime từ backend Java ở **mọi trang**:
- có người gọi → hiện modal đổ chuông
- được mời họp, cuộc họp của nhóm vừa bắt đầu, sắp tới giờ họp → hiện thông báo

Các trang họp nghe thêm sự kiện riêng của chúng thông qua hook `useMeetingEvent`.

## Việc cần làm

### 1. Cài thư viện
`@stomp/stompjs`

### 2. `src/services/realtime.ts`
Tạo một `Client` dùng chung (singleton):
- `brokerURL = VITE_WS_URL`
- `reconnectDelay: 5000`
- `heartbeatIncoming: 10000`, `heartbeatOutgoing: 10000`
- trong `beforeConnect`, gán `connectHeaders = { Authorization: 'Bearer ' + <cookie accessToken mới nhất> }`

Export các hàm:
- `connectRealtime()`
- `disconnectRealtime()`
- `onMeetingEvent(handler) => unsubscribe`
  - Chỉ subscribe `/user/queue/meetings` một lần, rồi phát lại cho nhiều handler.
  - Phải subscribe lại sau mỗi lần reconnect.

### 3. `src/contexts/RealtimeContext.tsx`
- Kết nối khi `useAuth().currentUser` có giá trị; ngắt khi đăng xuất.
- Cung cấp `connected: boolean`.

### 4. `src/hooks/useMeetingEvent.ts`
- `useMeetingEvent(types: string | string[], handler: (e) => void)`.
- Tự huỷ đăng ký khi component unmount.
- Handler luôn dùng phiên bản mới nhất (lưu trong ref).

### 5. `src/helpers/sound.ts`
- Tách logic tạo âm (`playTone`, `startRingtone`, `stopRingtone`) đang nằm trong `src/pages/RoomChat/index.tsx` ra thành helper dùng chung.
- Thêm `playChime(kind: 'join' | 'leave' | 'knock' | 'message' | 'hand')`: dùng oscillator, âm lượng nhỏ, mỗi loại một cao độ.
- RoomChat có thể chuyển sang dùng helper này, nhưng **không được đổi hành vi** của RoomChat.

### 6. `src/contexts/MeetingEventsProvider.tsx`
Gắn trong `App.tsx`, nằm bên trong `RealtimeProvider`. Xử lý các sự kiện:

**`RING`**
- Mở modal toàn cục giữa màn hình: "{callerName} đang gọi bạn", có avatar và tiêu đề; chuông lặp lại.
- Nút "Từ chối": gọi `declineRing(code)`.
- Nút "Trả lời" (màu xanh): `navigate('/meet/' + code + '?autojoin=1')`.
- Tự đóng sau 30 giây.
- Nhận `RING_CANCELED` thì đóng modal và tắt chuông.

**`MEETING_INVITED`**
- Toast: "{invitedByName} mời bạn tham gia '{title}'" (kèm giờ nếu có) và nút "Xem" → `/meet/{code}`.

**`MEETING_STARTED`**
- Toast: "'{title}' đã bắt đầu" (kèm tên nhóm nếu có) và nút "Tham gia".
- **Không** hiện nếu người dùng đang ở đúng trang `/meet/{code}` đó.

**`MEETING_REMINDER`**
- Toast: "'{title}' sẽ bắt đầu lúc HH:mm" và nút "Tham gia".

**`RECORDING_READY`**
- Toast: "Bản ghi của '{title}' đã sẵn sàng" và nút "Xem" → `/meet?recordings={code}`. Modal xem bản ghi do T31 làm.

**Các sự kiện bỏ qua ở đây:** `JOIN_REQUEST_*`, `MEETING_ENDED`, `RING_DECLINED`, `NOTES_READY`, `BREAKOUT_*`. Trang họp tự nghe các sự kiện này bằng `useMeetingEvent`.

## Kiểm tra
1. Đăng nhập 2 user ở 2 trình duyệt.
2. Dùng Postman tạo `instant-call`, vào phòng bằng `/join`, rồi gọi `/ring`: bên kia hiện modal và nghe chuông.
3. Bấm Từ chối: phía người gọi nhận `RING_DECLINED` (xem bằng log).
4. Mời qua `/invitations`: bên được mời hiện toast.
5. Tắt backend: client tự kết nối lại khi backend bật lên.
6. `npm run build` xanh.

## Không làm trong task này
Chưa làm màn hình chờ (T22).

Báo cáo theo §12.
