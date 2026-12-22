# T60 · Triển khai production và kiểm thử tổng

> **Repo:** cả 3 repo và hạ tầng · **Cần xong trước:** các đợt bạn muốn phát hành · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §0, §10.

## Mục tiêu
- Đưa tính năng họp lên môi trường thật một cách an toàn: HTTPS/WSS, TURN cho mạng trường học hay chặn UDP, bucket private, bí mật để trong biến môi trường.
- Có bộ kiểm thử tổng trước khi phát hành.

## Việc cần làm

### 1. LiveKit production
Đặt file trong `edu-social-media/docker/meet/production/`.

**Cấu hình `livekit.yaml`:**
- `rtc.use_external_ip: true`, dải UDP 50000–60000, `tcp_port: 7881`.
- **Bật TURN:**
  - `turn.enabled: true`
  - `turn.domain: turn.<domain>`
  - `turn.tls_port: 5349` (hoặc 443 nếu đặt sau load balancer TLS)
  - `turn.udp_port: 3478`
  - Mạng trường học và doanh nghiệp thường chặn UDP; khi đó chỉ TURN/TLS ở cổng 443 mới kết nối được.
- `keys` lấy từ biến môi trường, dùng **secret mạnh**.
- `webhook.urls: https://api.<domain>/v1/livekit/webhook`.
- Redis riêng, có mật khẩu.

**Hạ tầng xung quanh:**
- Reverse proxy TLS cho `wss://livekit.<domain>`; kèm hướng dẫn mở firewall.
- **Egress chạy trên máy riêng.** Mỗi bản ghi chạy đồng thời cần khoảng 2–4 vCPU; chỉnh `cpu_cost` theo tài liệu LiveKit.

**Phương án thay thế: LiveKit Cloud.** Chỉ cần đổi các biến `LIVEKIT_*`. Bucket S3/R2 phải truy cập được từ internet.

### 2. Backend
- Biến môi trường production: các khối §10.1, cùng DB, JWT, MAIL, `GEMINI_API_KEY`.
- `CORS_ALLOWED_ORIGINS` = domain của FE và admin.
- Reverse proxy (ví dụ Nginx) cho `/ws`: cần header `Upgrade` và `Connection: upgrade`, `proxy_read_timeout` dài.
- Khi chạy sau proxy thì bật `server.forward-headers-strategy: framework` (đã có ghi chú sẵn trong `application.yaml`).
- Tạo profile `application-prod.yaml` nếu chưa có, giữ nguyên cấu trúc key như bản dev.

### 3. Lưu trữ
- Bucket R2 hoặc S3 để **private**.
- Lifecycle rule tự xoá theo số ngày lưu trữ.
- Cấu hình CORS của bucket cho phép domain FE dùng phương thức `GET`, để thẻ `<video>` phát được presigned URL.

### 4. FE trên Vercel
- `VITE_API_BASE_URL=https://api.<domain>`
- `VITE_WS_URL=wss://api.<domain>/ws`

Bắt buộc dùng HTTPS/WSS: trang chạy HTTPS thì không được gọi `ws://` hay `http://`. Camera và mic cũng chỉ hoạt động trên HTTPS.

### 5. Checklist bảo mật
- [ ] `LIVEKIT_API_SECRET` và S3 key không bao giờ lộ ra FE hay vào git.
- [ ] Webhook luôn kiểm tra chữ ký.
- [ ] Token LiveKit có TTL 10 phút; `canUpdateOwnMetadata = false`.
- [ ] Mọi endpoint họp đều có `@Auth`; chỉ webhook và các endpoint khách (T56) dùng `@PublicApi`.
- [ ] Rate limit cho join-requests, chat, ring và guest-requests.
- [ ] Bản ghi chỉ truy cập qua presigned URL ngắn hạn.
- [ ] Có thông báo rõ ràng khi ghi hình, chép lời hoặc dùng AI.
- [ ] **Thu hồi app password Gmail cũ** từng nằm trong `.env.example` (đã đẩy lên GitHub) và dùng app password mới chỉ đặt trong biến môi trường.

### 6. Kiểm thử
- **Ma trận quyền** (test tự động ở backend): vai trò × `accessType` × hành động, gồm join, ask, mute, remove, record, chat.
- **Tải:**
  - Chạy `lk load-test --url wss://… --api-key … --api-secret … --room load-test --video-publishers 10 --subscribers 40 --duration 2m`.
  - Theo dõi CPU và băng thông của server LiveKit; ghi lại giới hạn thực tế (bao nhiêu người mỗi phòng, bao nhiêu phòng cùng lúc).
- **Mạng:**
  - Chặn UDP (chỉ còn TURN/TLS) mà vẫn họp được.
  - Giả lập mạng "Slow 4G" bằng Chrome DevTools: video tự giảm chất lượng, không bị rớt.
- **Trình duyệt:** Chrome, Edge, Firefox, Safari (macOS và iOS), Chrome Android.
- **Kịch bản E2E:**
  1. Tạo link.
  2. Vào phòng; người lạ xin vào, host duyệt.
  3. Trình bày màn hình, chat, giơ tay.
  4. Ghi hình rồi kết thúc.
  5. Kiểm tra bản ghi, điểm danh, ghi chú AI.
- **Sự cố:**
  - Tắt LiveKit giữa chừng: FE báo lỗi dễ hiểu, backend trả 503.
  - Chặn webhook: job đối soát vẫn kết thúc session sau tối đa 2 phút.

### 7. Runbook
Viết `edu-social-media/docs/meet/RUNBOOK.md`, gồm:
- sơ đồ hệ thống
- cách chạy dev và prod
- bảng biến môi trường
- cách xem log của LiveKit và egress
- xử lý sự cố thường gặp: không thấy video (ICE/TURN), ghi hình lỗi (`node_ip`, S3), webhook không tới

## Kiểm tra
- Checklist bảo mật đã tick hết.
- Có kết quả load test và kết quả các kịch bản E2E (ghi vào RUNBOOK).

Báo cáo theo §12.
