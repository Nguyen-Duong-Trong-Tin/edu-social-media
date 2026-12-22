# Hạ tầng họp trực tuyến EduMeet (môi trường dev)

Thư mục này chạy LiveKit Server, LiveKit Egress, Redis và MinIO trên máy dev bằng một lệnh.

Triển khai production: xem [RUNBOOK](../../docs/meet/RUNBOOK.md).

| Service | Vai trò | Cổng trên máy |
|---|---|---|
| `livekit` | Máy chủ họp (SFU): âm thanh, video, data channel | `7880` (HTTP/WebSocket), `7881` (TCP), `7882/udp` (media) |
| `egress` | Ghi hình phòng họp rồi đẩy file lên MinIO | không mở cổng |
| `redis` | Kênh trao đổi giữa LiveKit và Egress | không mở cổng |
| `minio` | Lưu file ghi hình (tương thích S3) | `9000` (API), `9001` (trang quản trị), chỉ mở cho `localhost` |
| `minio-init` | Tạo bucket (private) rồi thoát | không mở cổng |

MinIO chạy bằng image `pgsty/minio` và `pgsty/mc`, là bản fork do Pigsty duy trì. Image chính thức `minio/minio` và `minio/mc` đã bị gỡ khỏi Docker Hub và quay.io. Bản fork giữ nguyên lệnh, biến môi trường và API của MinIO.

API key là `devkey`. Secret nằm trong `livekit.yaml` (khối `keys`) và `egress.yaml` (`api_secret`); hai chỗ phải giống nhau. **Secret này chỉ dùng cho dev**, không bao giờ dùng cho production.

Media của mọi người tham gia đi chung một cổng UDP `7882` (`rtc.udp_port`). Không dùng dải `50000-50100`, vì dải này nằm trong khoảng cổng tạm của macOS và Windows: Teams, Zoom hay Chrome có thể chiếm ngẫu nhiên một cổng trong đó, và `docker compose up` sẽ báo `bind: address already in use`.

## 1. Lấy IP LAN của máy

| Hệ điều hành | Lệnh |
|---|---|
| macOS | `ipconfig getifaddr en0`. Không ra kết quả thì thử `ipconfig getifaddr en1` (một số máy Mac để Wi-Fi ở `en1`) |
| Windows | `ipconfig`, xem dòng `IPv4 Address` của card mạng đang dùng |
| Linux | `hostname -I`, lấy địa chỉ đầu tiên |

**Không dùng `127.0.0.1`.** LiveKit gửi IP này cho mọi bên kết nối media, kể cả container `egress`. Bên trong container, `127.0.0.1` là chính container đó, nên egress không kết nối được và ghi hình sẽ lỗi.

IP LAN đổi khi bạn đổi mạng Wi-Fi. Khi đó sửa lại `.env` rồi chạy lại `docker compose up -d`.

## 2. Chạy

```bash
cd edu-social-media/docker/meet
cp .env.example .env
# Sửa LIVEKIT_NODE_IP trong .env thành IP LAN vừa lấy
docker compose up -d
```

Lần đầu Docker phải tải image, riêng `livekit/egress` nặng gần 4 GB nên sẽ hơi lâu.

## 3. Kiểm tra

- `docker compose ps -a`: `livekit`, `egress`, `redis`, `minio` đang chạy; `minio-init` ở trạng thái `Exited (0)`.
- `curl http://localhost:7880` trả về `OK`.
- `docker compose logs minio-init` có dòng ``Access permission for `local/meeting-recordings` is `private` ``.
- Mở MinIO console ở http://localhost:9001, đăng nhập bằng `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD` trong `.env`: thấy bucket `meeting-recordings`.
- `docker compose logs egress` không có lỗi kết nối Redis hay LiveKit.

## 4. Thử nhanh khi chưa có backend

Thay `<secret>` trong các lệnh dưới bằng giá trị của `devkey` trong `livekit.yaml`.

1. Cài LiveKit CLI: `brew install livekit-cli` (lệnh tên là `lk`).
2. Tạo phòng. Vì `livekit.yaml` đặt `auto_create: false`, phải tạo phòng trước khi vào:
   ```bash
   lk room create --api-key devkey --api-secret <secret> test
   ```
   Phòng không có ai vào sẽ tự đóng sau 5 phút (`empty_timeout: 300`); khi đó chạy lại lệnh này.
3. Tạo token:
   ```bash
   lk token create --api-key devkey --api-secret <secret> --join --room test --identity a --valid-for 1h
   ```
4. Mở https://meet.livekit.io, chọn tab **Custom**, nhập URL `ws://localhost:7880` và dán token: thấy video của mình là chạy. Muốn thử 2 người thì tạo thêm token với `--identity b` rồi mở ở một tab khác.

## 5. Dừng

```bash
docker compose down      # dừng, giữ lại dữ liệu MinIO
docker compose down -v   # dừng và xoá luôn dữ liệu MinIO
```

## 6. Dùng LiveKit Cloud thay vì tự chạy

- Đổi các biến `LIVEKIT_*` của backend (`LIVEKIT_URL`, `LIVEKIT_API_URL`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`) sang thông tin project LiveKit Cloud.
- Không chạy 3 service `livekit`, `egress`, `redis`.
- Bucket phải là S3 hoặc Cloudflare R2 truy cập được từ internet. MinIO trên localhost không dùng được, vì egress của LiveKit Cloud không với tới máy bạn.
- Webhook cũng phải trỏ tới một URL công khai (ví dụ dùng ngrok hoặc cloudflared mở tunnel tới cổng 8081 của backend), khai báo trong phần cài đặt project trên LiveKit Cloud.

## Lỗi thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| `docker compose` báo `required variable LIVEKIT_NODE_IP is missing a value` | Chưa tạo `.env` (bước 2). |
| Vào phòng được nhưng không thấy hình, không nghe tiếng, hoặc kết nối mãi không xong | `LIVEKIT_NODE_IP` sai hoặc máy đã đổi mạng: lấy lại IP, sửa `.env`, chạy lại `docker compose up -d`. Tường lửa phải cho phép UDP `7882` và TCP `7881`; nếu macOS hỏi có cho Docker nhận kết nối đến không, chọn cho phép. |
| Log của `livekit` có `failed to send webhook` hoặc `dropped webhook` | Bình thường khi backend chưa chạy ở cổng 8081, hoặc chưa có endpoint `/v1/livekit/webhook` (task T13). |
| Báo cổng đã bị dùng (`address already in use`) | Tìm chương trình đang chiếm cổng, ví dụ `lsof -nP -i :9000` (TCP) hoặc `lsof -nP -iUDP:7882` (UDP), rồi tắt nó. |
