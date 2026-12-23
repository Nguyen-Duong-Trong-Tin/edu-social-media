# T21 · FE: kết nối realtime (STOMP) và sự kiện toàn cục (đổ chuông, lời mời, cuộc họp bắt đầu)

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T03, backend T14 (T16 cho đổ chuông và lời mời) · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §8, §10.2, §11.2.

## Mục tiêu
FE nhận được sự kiện realtime từ backend Java ở **mọi trang**:
- có người gọi → hiện modal đổ chuông
- được mời họp, cuộc họp của nhóm vừa bắt đầu, sắp tới giờ họp → hiện thông báo

Các trang họp nghe thêm sự kiện riêng của chúng thông qua composable `useMeetingEvent`.

## Việc cần làm

### 1. Cài thư viện
`@stomp/stompjs`

### 2. `src/utils/realtime.ts`
Tạo một `Client` dùng chung (singleton):
- `brokerURL = VITE_WS_URL`
- `reconnectDelay: 5000`
- `heartbeatIncoming: 10000`, `heartbeatOutgoing: 10000`
- trong `beforeConnect`, gán `connectHeaders = { Authorization: 'Bearer ' + getAccessToken() }` để luôn dùng token mới nhất
- nếu lần kết nối trước bị backend từ chối, gọi `verifyTokenAuthApi()` trước khi nối lại, để http client làm mới token đã hết hạn

Export các hàm:
- `connectRealtime()`
- `disconnectRealtime()`
- `onMeetingEvent(handler) => unsubscribe`
  - Chỉ subscribe `/user/queue/meetings` một lần, rồi phát lại cho nhiều handler.
  - Phải subscribe lại sau mỗi lần reconnect.
- `onRealtimeConnection(handler) => unsubscribe`: báo khi kết nối được hoặc mất kết nối

### 3. Kết nối: `useRealtimeConnection()` trong `src/composables/useRealtime.ts`
- Gọi một lần trong `App.vue`.
- Kết nối khi `useAuth().currentUser` có giá trị; ngắt khi đăng xuất.

### 4. Nghe sự kiện: cùng file `src/composables/useRealtime.ts`
- `useMeetingEvent(types: string | string[], handler: (e) => void)`: tự huỷ đăng ký khi component unmount (`onScopeDispose`).
- `useReconnect(handler)`: chạy khi có kết nối trở lại. Sự kiện gửi trong lúc mất kết nối đã mất, nên trang cần tải lại dữ liệu ở đây.

### 5. `src/utils/sound.ts`
- `playTone(frequency, durationMs, volume?, delayMs?)`: tạo âm bằng `AudioContext`. Trình duyệt chặn âm thanh khi người dùng chưa bấm gì vào trang; khi đó bỏ qua, không báo lỗi.
- `startRingtone(kind: 'incoming' | 'outgoing')`: chuông lặp lại, trả về hàm để dừng chuông.
- `playChime(kind: 'join' | 'leave' | 'knock' | 'message' | 'hand')`: âm lượng nhỏ, mỗi loại một cao độ.

### 6. `src/components/app/MeetingNotifier.vue`
Gắn một lần trong `App.vue`. Xử lý các sự kiện:

**`RING`**
- Mở modal toàn cục giữa màn hình: "{callerName} đang gọi bạn", có avatar và tiêu đề; chuông lặp lại.
- Nút "Từ chối": gọi `declineRing(code)`.
- Nút "Trả lời" (màu xanh): `router.push('/meet/' + code + '?autojoin=1')`.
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
- Toast: "Bản ghi của '{title}' đã sẵn sàng" và nút "Xem" → `/meet?recordings={code}`. Hộp thoại xem bản ghi do T31 làm.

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
