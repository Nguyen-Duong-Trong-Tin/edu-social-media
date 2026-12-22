# T00 · Hạ tầng dev: LiveKit, Egress, Redis, MinIO (Docker)

> **Repo:** `edu-social-media` (tạo thư mục mới `docker/meet/`) · **Cần xong trước:** không có · **Độ lớn:** S
> Dán kèm `00-hop-dong-chung.md`. Xem §0, §10.3.

## Mục tiêu
Trên máy dev, chạy được LiveKit Server, LiveKit Egress, Redis và MinIO bằng **một lệnh**, kèm hướng dẫn tiếng Việt. Task này chưa đụng vào code Java.

## Việc cần làm

### 1. `docker/meet/docker-compose.yml`
Gồm 5 service:

- **`redis`**: image `redis:7-alpine`.
- **`livekit`**:
  - image `livekit/livekit-server:latest`
  - `command: --config /etc/livekit.yaml --node-ip ${LIVEKIT_NODE_IP}`
  - mount `./livekit.yaml:/etc/livekit.yaml:ro`
  - ports: `7880:7880`, `7881:7881`, `50000-50100:50000-50100/udp`
  - `extra_hosts: ["host.docker.internal:host-gateway"]` để gửi webhook về backend đang chạy trên máy
  - `depends_on: [redis]`
- **`egress`**:
  - image `livekit/egress:latest`
  - env `EGRESS_CONFIG_FILE=/etc/egress.yaml`
  - mount `./egress.yaml:/etc/egress.yaml:ro`
  - `cap_add: [SYS_ADMIN]`
  - `extra_hosts` giống service livekit
  - `depends_on: [livekit, redis]`
- **`minio`**:
  - image `minio/minio:latest`
  - `command: server /data --console-address ":9001"`
  - ports `9000:9000` và `9001:9001`
  - env `MINIO_ROOT_USER` và `MINIO_ROOT_PASSWORD` lấy từ `.env`
  - volume `minio-data:/data`
- **`minio-init`**:
  - image `minio/mc`
  - đợi MinIO sẵn sàng, chạy `mc alias set` rồi `mc mb --ignore-existing local/${S3_BUCKET}`
  - **giữ bucket ở chế độ private** (không đặt anonymous)
  - xong thì thoát

### 2. `docker/meet/livekit.yaml`
```yaml
port: 7880
rtc:
  tcp_port: 7881
  port_range_start: 50000
  port_range_end: 50100
  use_external_ip: false
redis:
  address: redis:6379
keys:
  devkey: <chuỗi bí mật ≥ 32 ký tự, chỉ dùng cho dev>
room:
  auto_create: false        # backend tự tạo phòng trước khi cấp token
  empty_timeout: 300
  departure_timeout: 120
webhook:
  api_key: devkey
  urls:
    - http://host.docker.internal:8081/v1/livekit/webhook
logging:
  level: info
```

### 3. `docker/meet/egress.yaml`
Khai báo:
- `api_key: devkey`
- `api_secret:` giống secret trong `livekit.yaml`
- `ws_url: ws://livekit:7880`
- `redis: { address: redis:6379 }`
- `health_port: 8080`
- `log_level: info`

### 4. `docker/meet/.env.example`
```
LIVEKIT_NODE_IP=192.168.1.10
MINIO_ROOT_USER=minioadmin
MINIO_ROOT_PASSWORD=minioadmin123
S3_BUCKET=meeting-recordings
```
Kiểm tra `.gitignore` của repo: phải bỏ qua `docker/meet/.env`. Pattern hiện có là `.env` và `.env.*` (trừ `.env.example`); xác nhận pattern này có áp dụng cho thư mục con.

### 5. `docker/meet/README.md` (tiếng Việt)
Nội dung cần có:

- **Lấy IP LAN của máy:**
  - macOS: `ipconfig getifaddr en0`
  - Windows: `ipconfig`
  - Linux: `hostname -I`
- **Không dùng `127.0.0.1`.** Container egress cũng phải kết nối media tới IP này; nếu đặt `127.0.0.1` thì ghi hình sẽ lỗi.
- **Các bước chạy:**
  1. `cp .env.example .env`
  2. Sửa `LIVEKIT_NODE_IP` thành IP LAN vừa lấy.
  3. `docker compose up -d`
- **Kiểm tra:**
  - `curl http://localhost:7880` trả về `OK`.
  - MinIO console mở được ở `http://localhost:9001` và có bucket.
  - `docker compose logs egress` không có lỗi kết nối Redis hay LiveKit.
- **Thử nhanh khi chưa có backend:**
  1. Cài LiveKit CLI: `brew install livekit-cli`.
  2. Tạo token: `lk token create --api-key devkey --api-secret <secret> --join --room test --identity a --valid-for 1h`. Lưu ý `auto_create: false`, nên phải tạo phòng trước bằng `lk room create test …`.
  3. Dùng token đó trên một trang client LiveKit mẫu để thấy video, ví dụ https://meet.livekit.io → Custom → URL `ws://localhost:7880`.
- **Dừng:** `docker compose down`; thêm `-v` nếu muốn xoá cả dữ liệu MinIO.
- **Dùng LiveKit Cloud thay vì tự chạy:**
  - Đổi các biến `LIVEKIT_*` ở backend, không chạy 3 service livekit/egress/redis.
  - Bucket phải là S3 hoặc R2 truy cập được từ internet (MinIO trên localhost không dùng được).

## Kiểm tra
- `docker compose up -d` thì cả 5 service đều chạy; `minio-init` chạy xong và thoát với mã 0.
- `curl localhost:7880` trả về `OK`.
- Bucket tồn tại và đang ở chế độ private.

## Không làm trong task này
Không sửa code Java và không sửa `application*.yaml`.

Báo cáo theo §12.
