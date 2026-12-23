# RUNBOOK: họp trực tuyến EduMeet

Dành cho người triển khai và trực vận hành. File cấu hình production: [docker/meet/production](../../docker/meet/production). Thay `example.com` bằng domain thật ở mọi nơi.

## 1. Sơ đồ hệ thống

```
 Trình duyệt ──HTTPS──────────► Vercel (edu-social-media-frontend, edu-social-media-admin)
     │
     ├──HTTPS, WSS /ws────────► api.example.com ─► Nginx ─► Backend :8081 ─► PostgreSQL
     │                                                        │   ▲
     │                                          Server API    │   │ webhook có chữ ký
     │                                                        ▼   │
     ├──WSS :443──────────────► livekit.example.com ─► Nginx ─► LiveKit :7880
     ├──TURN/TLS :443─────────► turn.example.com ────► Nginx ─► LiveKit :5349
     ├──UDP 50000-60000, 3478, TCP 7881 ──────────────────────► LiveKit   (audio, video)
     │                                                            │ Redis :6379 (mạng nội bộ)
     │                                                            ▼
     └──link có chữ ký, 1 giờ─► Bucket S3/R2 (private) ◄── Egress (máy riêng, ghi hình)
```

- Audio, video không đi qua backend. Backend chỉ cấp token (hạn 10 phút), nhận webhook và ghi DB.
- **Chỉ chạy 1 bản backend.** Giới hạn tần suất, trạng thái đổ chuông và STOMP broker nằm trong bộ nhớ. Muốn chạy nhiều bản phải chuyển chúng sang Redis trước.

## 2. Chạy dev

Xem [docker/meet/README.md](../../docker/meet/README.md). Backend dùng profile `dev` mặc định.

## 3. Triển khai production

### 3.1 DNS và máy

| Tên | Trỏ tới | Cấu hình gợi ý |
|---|---|---|
| `livekit.example.com`, `turn.example.com` | IP public của máy LiveKit | Linux, 4 vCPU, 8 GB RAM, băng thông gửi ra càng lớn càng tốt (mục 7) |
| `api.example.com` | Máy backend | |
| (không cần DNS) | Máy egress, cùng mạng nội bộ với máy LiveKit | 8 vCPU cho 1 cuộc ghi, 16 vCPU cho 2 cuộc cùng lúc |

Không đặt `livekit.` và `turn.` sau proxy HTTP của CDN (ví dụ đám mây cam của Cloudflare): TURN không phải HTTP.

### 3.2 Firewall

| Máy | Cổng | Mở cho | Dùng để |
|---|---|---|---|
| LiveKit | TCP 443 | mọi nơi | WSS và TURN/TLS |
| LiveKit | UDP 50000-60000 | mọi nơi | audio, video |
| LiveKit | TCP 7881 | mọi nơi | audio, video khi UDP bị chặn |
| LiveKit | UDP 3478 | mọi nơi | TURN/UDP |
| LiveKit | TCP 80 | mọi nơi | chỉ khi xin và gia hạn chứng chỉ |
| LiveKit | TCP 6379 | chỉ máy egress | Redis |
| Backend | TCP 443 | mọi nơi | API và `/ws` |

**Không mở** `5349`, `7880` trên máy LiveKit và `8081` trên máy backend.

LiveKit luôn báo cho trình duyệt địa chỉ `turns:<domain>:443`, dù `turn.tls_port` là bao nhiêu. Vì vậy `turn.example.com:443` phải vào được từ internet; mở 5349 không có tác dụng.

### 3.3 Máy LiveKit

```bash
cd docker/meet/production
cp .env.example .env && chmod 600 .env        # điền khối "Cả hai máy" và "Máy LiveKit"
sed -i 's/example\.com/<domain thật>/g' livekit.yaml nginx/nginx.conf
sudo certbot certonly --standalone --cert-name edumeet -d livekit.<domain> -d turn.<domain> \
  --deploy-hook "docker exec edumeet-nginx-1 nginx -s reload || true"
docker compose up -d
curl https://livekit.<domain>                 # OK
```

Certbot tự gia hạn; nạp lại Nginx không làm rớt cuộc họp. Khởi động lại container `livekit` thì **có**.

### 3.4 Máy egress

```bash
cd docker/meet/production
cp .env.example .env && chmod 600 .env        # điền khối "Cả hai máy" và "Máy egress"
docker compose -f docker-compose.egress.yml up -d
```

Khi hết CPU, egress từ chối bản ghi mới. Thêm máy egress thứ hai với cùng cấu hình là có thêm chỗ, không cần sửa gì khác.

### 3.5 Bucket

1. Tạo bucket **private** (S3 hoặc Cloudflare R2) và một cặp key chỉ có quyền trên bucket đó.
2. CORS và tự xoá (sửa domain trong `cors.json` trước):
   ```bash
   aws s3api put-bucket-cors --bucket <bucket> --cors-configuration file://storage/cors.json
   aws s3api put-bucket-lifecycle-configuration --bucket <bucket> --lifecycle-configuration file://storage/lifecycle.json
   # R2: thêm --endpoint-url https://<account>.r2.cloudflarestorage.com
   ```

Backend tự xoá bản ghi quá `RECORDING_RETENTION_DAYS` (mặc định 90). Lifecycle để 97 ngày, chỉ là lớp dự phòng. **Đổi số ngày lưu thì đổi cả hai**; đặt `RECORDING_RETENTION_DAYS=0` (giữ mãi) thì phải bỏ lifecycle.

### 3.6 Backend

```bash
sh mvnw package
TZ=Asia/Ho_Chi_Minh SPRING_PROFILES_ACTIVE=prod java -jar target/edu-social-media-*.jar
```

- **Sao lưu DB trước lần chạy đầu.** Flyway sẽ chạy các migration còn thiếu (phần họp là V7 đến V15).
- Đặt [nginx/api.conf](../../docker/meet/production/nginx/api.conf) trước backend. File này xử lý `/ws` (header `Upgrade`, timeout dài) và **ghi đè** `X-Forwarded-For`.
- Profile `prod` tin header đó để biết IP thật. Nếu proxy *nối thêm* thay vì ghi đè, hoặc cổng 8081 vào được trực tiếp, người dùng có thể tự khai IP để né giới hạn đăng nhập và giới hạn khách xin vào họp.
- Thiếu biến bắt buộc thì backend dừng ngay khi khởi động.

### 3.7 Frontend (Vercel)

Web người dùng là repo `edu-social-media-frontend`, trang quản trị là `edu-social-media-admin`. Mỗi repo là một project Vercel.

| Biến | Repo cần | Giá trị |
|---|---|---|
| `VITE_API_BASE_URL` | cả hai | `https://api.example.com` |
| `VITE_WS_URL` | web người dùng | `wss://api.example.com/ws` |

Địa chỉ của web người dùng phải trùng với `MEETING_FRONTEND_BASE_URL`; địa chỉ của cả hai phải có trong `CORS_ALLOWED_ORIGINS` (mục 4) và `cors.json` của bucket (mục 3.5).

Trang HTTPS không gọi được `ws://` hay `http://`; camera và micro cũng chỉ chạy trên HTTPS. Đổi biến xong phải deploy lại, vì Vite nhúng giá trị lúc build.

### 3.8 Dùng LiveKit Cloud thay cho 3.3 và 3.4

Đổi bốn biến `LIVEKIT_*` của backend và khai báo webhook `https://api.example.com/v1/livekit/webhook` trong trang quản lý project. Bucket phải truy cập được từ internet.

## 4. Biến môi trường của backend

Mẫu đầy đủ: `.env.example`. Với `prod`, cột "Bắt buộc" là những biến không có giá trị mặc định.

| Biến | Bắt buộc | Ý nghĩa, giá trị production |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | có | `prod` |
| `TZ` | nên có | `Asia/Ho_Chi_Minh`, cùng múi giờ với `MEETING_TIMEZONE` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | có | PostgreSQL |
| `JWT_*` | có | khoá ký riêng cho production |
| `MAIL_*` | có | SMTP; `MAIL_FROM` mặc định là `MAIL_USERNAME` |
| `CLOUDINARY_*`, `GOOGLE_OAUTH_*` | có | như cũ, redirect URI đổi sang domain thật |
| `GEMINI_API_KEY` | không | thiếu thì không bật được ghi chú AI |
| `LIVEKIT_URL` | có | `wss://livekit.example.com` (trình duyệt dùng) |
| `LIVEKIT_API_URL` | có | `https://livekit.example.com` (backend dùng) |
| `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET` | có | trùng với `.env` của máy LiveKit và máy egress |
| `MEETING_FRONTEND_BASE_URL` | có | `https://app.example.com`, dùng tạo link trong email |
| `MEETING_MAX_PARTICIPANTS` | không | 100 |
| `RECORDING_RETENTION_DAYS` | không | 90; 0 là giữ mãi |
| `S3_ENDPOINT` | không | để trống với AWS; R2: `https://<account>.r2.cloudflarestorage.com` |
| `S3_EGRESS_ENDPOINT` | không | mặc định bằng `S3_ENDPOINT` |
| `S3_REGION`, `S3_BUCKET`, `S3_ACCESS_KEY`, `S3_SECRET_KEY` | có | region của R2 là `auto` |
| `S3_FORCE_PATH_STYLE` | không | `false`; MinIO cần `true` |
| `CORS_ALLOWED_ORIGINS` | có | `https://app.example.com,https://admin.example.com`, dùng cho cả API và `/ws` |

Đổi `LIVEKIT_API_SECRET`: sửa cả ba nơi rồi khởi động lại LiveKit, egress, backend. Các cuộc họp đang chạy sẽ rớt.

## 5. Xem log và trạng thái

```bash
docker compose logs -f --since 10m livekit                            # máy LiveKit
docker compose logs livekit | grep <mã cuộc họp>                      # một cuộc họp: tên phòng bắt đầu bằng mã
docker compose -f docker-compose.egress.yml logs -f egress            # máy egress
docker compose -f docker-compose.egress.yml logs egress | grep <egress id>                         # cột egress_id của meeting_recordings
```

- `participant active` cho biết người đó nối bằng đường nào. Chỉ có ứng viên `relay` nghĩa là họ đi qua TURN.
- `egress_active` rồi `egress_complete` là một bản ghi bình thường. Video bắt đầu sau khi bấm ghi khoảng 3 giây.
- Backend: tìm `LiveKit`, `Ending meeting session`, `Skipped checking`.

Cuộc họp đang mở và bản ghi lỗi:

```sql
select m.code, s.id, s.livekit_room, s.started_at from meeting_sessions s join meetings m on m.id = s.meeting_id where s.ended_at is null;
select id, egress_id, status, error, created_at from meeting_recordings where status in ('FAILED', 'STARTING') order by id desc limit 20;
```

## 6. Sự cố thường gặp

| Hiện tượng | Nguyên nhân và cách xử lý |
|---|---|
| Vào phòng được nhưng đứng ở "Đang tham gia…", không có hình | Media không tới được LiveKit. Kiểm tra firewall UDP 50000-60000, TCP 7881; log lúc khởi động có đúng IP public ở `nodeIP` không. Máy sau NAT không tự gọi lại IP public của mình được: thêm `rtc.skip_external_ip_validation: true`. |
| Chỉ người ở trường hoặc công ty không vào được | Mạng đó chỉ mở 443. Thử `openssl s_client -connect turn.example.com:443 -servername turn.example.com`: phải ra chứng chỉ hợp lệ của `turn.`. |
| "Máy chủ họp tạm thời không khả dụng" | Backend không gọi được `LIVEKIT_API_URL` (trả 503). Kiểm tra container `livekit`, `nginx` và cặp key. |
| Bấm ghi báo lỗi | Egress không chạy, không nối được Redis (6379, mật khẩu) hoặc hết CPU. Log egress nói rõ. |
| Bản ghi `FAILED` | Xem cột `error`. Lỗi S3: sai key, bucket hoặc `S3_EGRESS_ENDPOINT`. Lỗi kết nối phòng: egress không vào được `wss://livekit.example.com`; ở dev thường do `LIVEKIT_NODE_IP` sai. |
| Bản ghi xem không được dù `READY` | CORS của bucket thiếu domain FE (`cors.json` chưa thử được trên bucket thật, MinIO không hỗ trợ lệnh này), hoặc `S3_ENDPOINT` không vào được từ trình duyệt. |
| Cuộc họp đã tan vẫn hiện "Đang họp" | Webhook không tới. Log LiveKit có `failed to send webhook`: 401 là lệch secret, còn lại là lỗi mạng hoặc URL. Job đối soát tự sửa trong vài phút (mục 7). |
| Thông báo realtime không tới, chuông không reo | `/ws` hỏng: kiểm tra header `Upgrade` ở Nginx và `CORS_ALLOWED_ORIGINS` (sai origin trả 403). |
| Mọi người cùng bị 429 | Nginx không gửi `X-Forwarded-For`, nên backend thấy tất cả chung một IP. |
| Giờ họp lệch 7 tiếng | Thiếu `TZ=Asia/Ho_Chi_Minh`. |

## 7. Kết quả kiểm thử (22/12/2026)

Đo trên máy dev (Docker trên Mac, 10 nhân). **Chưa đo trên máy chủ thật.** Trước khi phát hành phải làm lại các mục ghi "Chưa thử".

Ngày 23/12/2026 giao diện chuyển từ `social-media-fe` (React) sang `edu-social-media-frontend` (Vue). Trên bản Vue đã chạy lại: tắt LiveKit giữa cuộc họp, kịch bản E2E và phần trình duyệt. Phần bóp mạng bên dưới đo trên bản React, chưa chạy lại; hai bản dùng cùng phiên bản `livekit-client`.

### Tải

`lk perf load-test`, LiveKit 1.14.1 với `livekit.yaml` production. Máy tạo tải và máy chủ là một, nên mạng không phải giới hạn.

| Kịch bản | Track nhận | CPU LiveKit (100% = 1 nhân) | RAM | Gửi ra | Mất gói |
|---|---|---|---|---|---|
| 10 camera, 40 người xem, 2 phút | 240/400 (bố cục mặc định `speaker`) | TB 48%, đỉnh 68% | 0,3 GB | 114 Mbps | 0,002% |
| 25 camera, 75 người xem, lưới 5x5, 75 giây | 1875/1875 | TB 75%, đỉnh 83% | 1 GB | 332 Mbps | 0% |

Nút thắt là băng thông, không phải CPU: khoảng 3-4,5 Mbps gửi ra cho mỗi người xem. **Ước tính** với đường truyền 1 Gbps và chừa 30%: khoảng 2 phòng 75 người xem lưới 5x5, hoặc 200 người xem kiểu lớp học. Chưa tìm ra điểm gãy.

Chạy lại trên máy chủ thật, từ một máy khác:

```bash
lk room create --url https://livekit.example.com --api-key … --api-secret … load-test
lk perf load-test --url wss://livekit.example.com --api-key … --api-secret … \
  --room load-test --video-publishers 10 --subscribers 40 --duration 2m
```

Phải tạo phòng trước vì `auto_create: false`.

### Mạng và sự cố

| Thử | Kết quả |
|---|---|
| Client chỉ tới được TCP 443 (không UDP, không 7881) | Đạt: đi qua TURN/TLS, 1,1 Mbps, mất 0 gói. Thử bằng `lk`, chứng chỉ tự ký |
| Bóp mạng 1600/750 kbps, trễ 150 ms | Đạt: ở lại phòng, khoảng 19 khung/giây |
| 500 kbps | Đạt: hình của người khác tự giảm từ 640 xuống 320 |
| 200 kbps, trễ 300 ms | Không rớt, còn khoảng 6 khung/giây |
| Tắt LiveKit giữa cuộc họp | Đạt: hiện "Đang kết nối lại…", sau khoảng 40-55 giây chuyển sang "Đã mất kết nối" kèm nút vào lại; API trả 503 |
| Mất webhook | Đạt: job đối soát chạy 2 phút một lần, đóng session 80 giây sau khi phòng LiveKit tan. Phòng tan sau `MEETING_DEPARTURE_TIMEOUT_SECONDS` (120 giây) kể từ khi người cuối rời đi |
| Giả `X-Forwarded-For` qua `api.conf` | Đạt: vẫn bị chặn sau 5 lần đăng nhập sai |

Chrome DevTools không bóp được WebRTC. Muốn thử tay hãy dùng Network Link Conditioner (macOS, iOS) hoặc `tc` (Linux).

### Kịch bản E2E

Đạt trên Chromium: tạo link → hai người xin vào, được duyệt → trình bày, chat, giơ tay → ghi hình, bật ghi chú AI → kết thúc cho mọi người → bản ghi phát được qua link có chữ ký, điểm danh đủ 3 người, ghi chú AI sau 20 giây. Camera là thiết bị giả và Gemini là máy chủ giả.

### Trình duyệt

| Trình duyệt | Trạng thái |
|---|---|
| Chromium (kèm khung hình di động) | Đạt |
| Firefox | Các trang, phòng chờ và phòng họp mở được; **chưa thử được hình, tiếng trong phòng** (bản tự động trên máy thử không tạo được kết nối WebRTC nào) |
| Edge, Safari macOS, Safari iOS, Chrome Android | **Chưa thử** |

### Chưa thử

Trình duyệt ở bảng trên · camera, micro và giọng nói thật · Gemini thật · ghi hình trên máy egress riêng · S3 hoặc R2 thật · tải trên máy chủ thật.

## 8. Checklist bảo mật

- [x] `LIVEKIT_API_SECRET` và S3 key không có trong FE. Trong git chỉ có secret dev (`docker/meet/livekit.yaml`, `egress.yaml`), không dùng cho production.
- [x] Webhook kiểm tra chữ ký; thiếu chữ ký trả 401.
- [x] Token LiveKit hạn 10 phút, `canUpdateOwnMetadata = false`.
- [x] Mọi endpoint họp có `@Auth`; chỉ webhook và 4 endpoint khách là `@PublicApi`. `EndpointSecurityTest` giữ điều này.
- [x] Ma trận vai trò × kiểu truy cập × hành động: `MeetingPermissionMatrixTest`, `MeetingAccessUtilTest`.
- [x] Giới hạn tần suất cho join-requests, chat, ring, guest-requests.
- [x] Bản ghi chỉ xem qua link có chữ ký, hạn 1 giờ; link không chữ ký trả 403.
- [x] Có thông báo khi ghi hình, chép lời, dùng AI.
- [ ] **Thu hồi app password Gmail cũ.** Mật khẩu này nằm trong lịch sử git đã đẩy lên GitHub. Tạo cái mới ở https://myaccount.google.com/apppasswords và chỉ đặt trong biến môi trường.
- [ ] Khoá production (JWT, LiveKit, Redis, S3) tạo mới, không dùng lại giá trị dev.
- [ ] Bucket production là private; firewall đúng mục 3.2.
