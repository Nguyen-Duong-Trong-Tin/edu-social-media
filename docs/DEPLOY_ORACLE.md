# Triển khai backend lên Oracle Cloud Always Free

Một máy ARM chạy backend, Nginx (HTTPS) và PostgreSQL bằng Docker. FE và admin vẫn ở Vercel, họp video dùng LiveKit Cloud, bản ghi để ở Cloudflare R2.

```
Trình duyệt ──HTTPS, WSS──► api.example.com:443 ─► Nginx ─► backend 127.0.0.1:8081 ─► PostgreSQL (mạng Docker)
```

File cấu hình: [docker/api](../docker/api), [Dockerfile](../Dockerfile). Ý nghĩa từng biến môi trường: [RUNBOOK mục 4](meet/RUNBOOK.md). Thay `api.example.com` bằng domain thật ở mọi lệnh.

## 1. Tạo máy

1. Đăng ký tại https://www.oracle.com/cloud/free/. Chọn **home region Singapore**: sau này không đổi được, và máy Always Free chỉ tạo được ở home region.
2. Compute → Instances → Create instance:
   - Image: **Ubuntu 24.04** (bản aarch64)
   - Shape: Ampere, `VM.Standard.A1.Flex`, **2 OCPU, 12 GB RAM**. Kiểm tra có nhãn "Always Free-eligible".
   - Networking: gán public IPv4
   - SSH keys: tải private key về và giữ kỹ
3. Báo "Out of capacity" là region đang hết máy ARM: thử lại sau hoặc đổi availability domain.
4. Nên đổi IP sang loại **Reserved** (Networking → Reserved public IPs) để IP không đổi khi tạo lại máy.

## 2. Mở cổng

Phải mở ở **cả hai** lớp. Chỉ mở một lớp thì vẫn không vào được.

**Lớp 1, Oracle Console:** VCN của máy → Security List → Add Ingress Rules, source `0.0.0.0/0`, TCP, cổng đích `80` và `443`. **Không mở 8081 và 5432.** Nên giới hạn cổng 22 về IP của bạn.

**Lớp 2, trên máy** (image Ubuntu của Oracle chặn sẵn bằng iptables):

```bash
ssh -i <private key> ubuntu@<IP public>
sudo iptables -I INPUT 1 -p tcp -m multiport --dports 80,443 -j ACCEPT
sudo netfilter-persistent save
```

Cổng 80 chỉ dùng lúc xin và gia hạn chứng chỉ.

## 3. Domain

Tạo bản ghi A `api.example.com` trỏ tới IP public. Chưa có domain thì tạo tên miền phụ miễn phí ở https://www.duckdns.org. Kiểm tra trước khi đi tiếp:

```bash
getent hosts api.example.com     # phải ra IP public của máy
```

## 4. Cài phần mềm

```bash
sudo apt update && sudo apt install -y certbot git
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
exit                             # đăng nhập SSH lại để dùng docker không cần sudo
```

## 5. Lấy mã nguồn và điền cấu hình

```bash
git clone -b <nhánh> https://github.com/Nguyen-Duong-Trong-Tin/edu-social-media.git
cd edu-social-media/docker/api
cp .env.example .env && chmod 600 .env
nano .env
```

Repo private thì dùng deploy key chỉ đọc (GitHub → Settings → Deploy keys).

- Không đặt giá trị trong dấu nháy, không ghi chú thích cuối dòng.
- `API_DOMAIN` là domain ở bước 3, không có `https://`.
- Tạo khoá JWT, mật khẩu DB **mới**, không chép từ máy dev.
- Thiếu một biến hoàn toàn thì backend dừng lúc khởi động. Biến **có tên nhưng để trống** có thể không bị báo, chỉ lỗi khi dùng tới tính năng đó.

## 6. Chứng chỉ HTTPS

```bash
sudo certbot certonly --standalone -d api.example.com \
  --deploy-hook "docker exec edu-api-nginx-1 nginx -s reload || true"
```

Certbot tự gia hạn. Thử trước: `sudo certbot renew --dry-run`.

## 7. Database

**Mặc định là PostgreSQL trên chính máy này** (`COMPOSE_PROFILES=db`). Lý do không dùng Neon Free: gói này có 100 CU-giờ mỗi tháng, tức khoảng 400 giờ ở mức 0,25 CU. Job nhắc họp truy vấn DB mỗi phút nên Neon không ngủ được, hết hạn mức sau khoảng 17 ngày rồi dừng tới kỳ sau. Dùng Neon trả phí thì để trống `COMPOSE_PROFILES` và đặt `DB_URL` với host **không có** `-pooler`, kèm `?sslmode=require`.

DB mới chưa có tài khoản và vai trò. Muốn mang dữ liệu từ Neon sang thì làm **trước khi chạy backend lần đầu**:

```bash
# Chuỗi kết nối lấy ở Neon Console, tắt "Connection pooling". Chỉ đọc, không sửa gì trên Neon
read -rs NEON_URL && export NEON_URL
docker run --rm postgres:17-alpine psql "$NEON_URL" -Atc 'show server_version'
docker run --rm postgres:17-alpine pg_dump "$NEON_URL" -Fc -n public --no-owner --no-acl > neon.dump
unset NEON_URL

docker compose up -d --wait postgres
docker compose exec -T postgres pg_restore -U edu -d edu --clean --if-exists --no-owner --no-acl < neon.dump
```

- Neon chạy PostgreSQL mới hơn 17 thì đổi `17` thành đúng phiên bản đó ở các lệnh trên **và** trong `docker-compose.yml`, trước khi tạo volume.
- `edu` sau `-U` là `DB_USERNAME`.
- Flyway tự chạy các migration còn thiếu khi backend khởi động.

## 8. Chạy

```bash
docker compose up -d --build      # lần đầu mất vài phút
docker compose ps                 # backend phải là (healthy)
docker compose logs -f backend    # chờ dòng "Started EduSocialMediaApplication"
```

Kiểm tra từ máy của bạn:

```bash
curl -i https://api.example.com/                                  # 404 dạng JSON là đúng, backend đã trả lời
curl -s -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/webhook+json' -d '{}' https://api.example.com/v1/livekit/webhook   # 401
curl -m 5 http://<IP public>:8081                                 # phải KHÔNG vào được
```

Rồi đăng nhập thử, đăng ký để xem email có tới không, và mở một cuộc họp.

## 9. Nối các dịch vụ khác

| Nơi | Việc cần làm |
|---|---|
| Vercel (FE, admin) | `VITE_API_BASE_URL=https://api.example.com`, `VITE_WS_URL=wss://api.example.com/ws`, rồi **deploy lại** |
| Google Cloud Console | Thêm redirect URI `https://api.example.com/v1/auth/google/callback` |
| LiveKit Cloud | Webhook `https://api.example.com/v1/livekit/webhook`, ký bằng đúng API key trong `.env` |
| Cloudflare R2 | Bucket private, CORS và lifecycle theo [RUNBOOK mục 3.5](meet/RUNBOOK.md) |

## 10. Vận hành

**Cập nhật phiên bản** (backend ngừng khoảng nửa phút, `/ws` bị ngắt):

```bash
cd ~/edu-social-media && git pull
cd docker/api && docker compose up -d --build && docker image prune -f
```

**Sao lưu DB hằng ngày.** Tạo `~/backup.sh`, `chmod +x`, rồi `crontab -e` thêm `0 2 * * * $HOME/backup.sh`:

```bash
#!/bin/bash
set -euo pipefail
mkdir -p ~/backups && chmod 700 ~/backups
cd ~/edu-social-media/docker/api
f=~/backups/edu-$(date +%F).dump
docker compose exec -T postgres pg_dump -U edu -d edu -Fc --no-owner --no-acl > "$f.tmp"
mv "$f.tmp" "$f"
find ~/backups -name 'edu-*.dump' -mtime +14 -delete
```

Oracle có thể thu hồi máy Always Free ít hoạt động (CPU, mạng và RAM đều dưới 20% trong 7 ngày), và dữ liệu nằm trên chính máy đó. **Định kỳ chép `~/backups` và `.env` ra ngoài**, ví dụ từ máy của bạn: `scp -i <key> 'ubuntu@<IP>:backups/*' .`

Không chạy `docker compose down -v`: `-v` xoá luôn dữ liệu PostgreSQL.

## 11. Sự cố thường gặp

| Hiện tượng | Kiểm tra |
|---|---|
| Trình duyệt chờ mãi rồi timeout | Thiếu một trong hai lớp ở mục 2 |
| Certbot báo timeout | Cổng 80 chưa mở, hoặc domain chưa trỏ đúng IP |
| Nginx khởi động lại liên tục | `docker compose logs nginx`; thường là chưa có chứng chỉ cho `API_DOMAIN` |
| 502 | Backend chưa chạy xong hoặc bị lỗi: `docker compose logs backend` |
| `Could not resolve placeholder` | Thiếu biến đó trong `.env` |
| `password authentication failed` | Đổi `DB_PASSWORD` sau khi DB đã tạo: mật khẩu cũ vẫn nằm trong volume |
| Lỗi CORS, `/ws` trả 403 | `CORS_ALLOWED_ORIGINS` phải trùng khớp domain FE, không có `/` ở cuối |
| Sửa `.env` mà không thấy đổi | Chạy lại `docker compose up -d` (`restart` không nạp lại `.env`) |
| Không gửi được email | App password Gmail; thử `nc -zv smtp.gmail.com 587` |
