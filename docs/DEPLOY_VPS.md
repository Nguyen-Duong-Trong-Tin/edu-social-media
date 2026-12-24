# Triển khai backend lên VPS, từ đầu đến cuối

Làm lần lượt từ mục 1 đến 10. Mục 11 và 12 để dùng về sau.

```
Trình duyệt ──► Vercel (web người dùng, trang admin)
     ├──HTTPS, WSS──► api.example.com ─► VPS: Nginx ─► backend ─► PostgreSQL
     └──hình, tiếng─► LiveKit Cloud ──bản ghi──► Cloudflare R2
```

**Quy ước.** Thay những giá trị này bằng giá trị thật ở mọi lệnh:

| Trong hướng dẫn | Là |
|---|---|
| `<IP>` | IP của VPS |
| `api.example.com` | domain của backend (mục 4) |
| `app.example.com`, `admin.example.com` | địa chỉ web người dùng và trang admin trên Vercel, ví dụ `ten-project.vercel.app` |

Mỗi khối lệnh ghi rõ chạy ở **[máy của bạn]** hay **[VPS]**. Máy Windows thì dùng Git Bash.

## 1. Thuê VPS

| Mục | Chọn |
|---|---|
| Hệ điều hành | **Ubuntu 24.04**, bản trống, không kèm control panel |
| Cấu hình | Tối thiểu 2 vCPU, 2 GB RAM, 30 GB SSD. Nên lấy 4 GB nếu đủ ngân sách |
| Ảo hoá | **KVM** |
| IP | Một **IPv4 public riêng**, không phải IP NAT |
| Kỳ hạn | 1 tháng đầu tiên, chạy ổn rồi mới trả dài hạn |

Gửi nhà cung cấp trước khi trả tiền:

> Mình cần VPS chạy Docker trên Ubuntu 24.04. Gói này có phải KVM và có IPv4 public riêng không? Có chặn cổng ra 587 hay cổng vào 80, 443 không? Giá theo tháng gồm VAT và giá gia hạn là bao nhiêu? Không dùng được thì có hoàn tiền không?

Thanh toán xong, bạn nhận được IP, tài khoản `root` và mật khẩu. Nếu trang quản lý của họ có tường lửa riêng thì mở cổng 22, 80, 443 ở đó.

## 2. Đăng nhập và khoá máy

**[máy của bạn]** Tạo SSH key (bỏ qua nếu đã có) và đưa lên VPS:

```bash
ls ~/.ssh/id_ed25519.pub || ssh-keygen -t ed25519
ssh-copy-id root@<IP>
ssh root@<IP>
```

**[VPS, root]** Đổi mật khẩu root, tạo người dùng `deploy`:

```bash
passwd
adduser deploy
usermod -aG sudo deploy
cp -r ~/.ssh /home/deploy/ && chown -R deploy:deploy /home/deploy/.ssh
```

**Giữ nguyên cửa sổ này.** Mở cửa sổ khác, **[máy của bạn]**:

```bash
ssh deploy@<IP>
sudo whoami                      # phải ra: root
```

Dùng nhiều máy tính thì chạy `ssh-copy-id deploy@<IP>` từ từng máy ngay bây giờ. Sau bước dưới đây, máy chưa có key sẽ không vào được.

**[VPS, deploy]** Tắt đăng nhập bằng mật khẩu và đăng nhập root:

```bash
printf 'PasswordAuthentication no\nPermitRootLogin no\n' | sudo tee /etc/ssh/sshd_config.d/00-lock.conf
sudo sshd -t && sudo systemctl restart ssh
```

Bật tường lửa. Nhà cung cấp dùng cổng SSH khác 22 thì thay `OpenSSH` bằng cổng đó, ví dụ `2222/tcp`, nếu không bạn sẽ tự khoá mình ở ngoài:

```bash
sudo apt update && sudo apt install -y ufw
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
```

Không mở 8081 và 5432. Mở một cửa sổ mới, thử `ssh deploy@<IP>` lần nữa rồi mới đóng các cửa sổ cũ. Từ đây luôn dùng `deploy`.

## 3. Cài phần mềm

**[VPS]** Tạo swap (build cần thêm bộ nhớ) và cài Docker:

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab

sudo apt upgrade -y
sudo apt install -y certbot git curl nano netcat-openbsd
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker deploy
exit
```

Đăng nhập lại rồi kiểm tra:

```bash
docker run --rm hello-world
nc -zvw5 smtp.gmail.com 587      # phải ra: succeeded. Không được thì nhờ nhà cung cấp mở cổng
```

## 4. Domain

Tạo bản ghi **A** cho `api.example.com` trỏ tới `<IP>`. Chưa có domain thì tạo tên miền phụ miễn phí ở https://www.duckdns.org, ví dụ `edu-api.duckdns.org`.

**[VPS]** Kiểm tra, chưa đúng thì đợi thêm vài phút:

```bash
getent ahostsv4 api.example.com  # phải ra IP của VPS
```

## 5. Chuẩn bị các dịch vụ ngoài

Lấy các giá trị sau, lưu vào trình quản lý mật khẩu để điền ở mục 6. Backend cần **có đủ tên biến** mới khởi động được. Dịch vụ nào chưa dùng thì điền tạm chữ `none`, chỉ tính năng đó không chạy. Riêng ba biến địa chỉ `LIVEKIT_URL`, `LIVEKIT_API_URL`, `S3_ENDPOINT` phải **giữ nguyên giá trị trong file mẫu**: điền `none` thì backend không khởi động được.

**Gmail** (email mời họp, ghi chú họp): bật xác minh 2 bước, tạo app password mới tại https://myaccount.google.com/apppasswords. Bỏ dấu cách. **Thu hồi app password cũ**: nó nằm trong lịch sử git của một repo public.

**Cloudinary** (ảnh, tệp): cloud name, API key và API secret trong Dashboard.

**Gemini** (ghi chú AI): API key. Có thể để trống.

**LiveKit Cloud** (họp video): tạo project tại https://cloud.livekit.io, lấy ba giá trị trong Settings → Keys: URL `wss://….livekit.cloud`, API key, API secret. Webhook tạo ở mục 9.

**Cloudflare R2** (bản ghi cuộc họp). Có thể làm sau:

1. Dashboard → R2 → tạo bucket, để **private**. Cloudflare có thể yêu cầu thêm phương thức thanh toán để bật R2.
2. R2 → Overview → API Tokens → Manage: tạo token quyền Object Read & Write, chỉ cho bucket này. Chép Access Key ID, Secret Access Key (chỉ hiện một lần) và endpoint `https://<account>.r2.cloudflarestorage.com`.
3. Bucket → Settings → CORS policy, dán vào và sửa domain (không có `/` ở cuối):

   ```json
   [
     {
       "AllowedOrigins": ["https://app.example.com", "https://admin.example.com"],
       "AllowedMethods": ["GET", "HEAD"],
       "AllowedHeaders": ["Range"],
       "ExposeHeaders": ["Content-Length", "Content-Range", "Accept-Ranges"],
       "MaxAgeSeconds": 3600
     }
   ]
   ```

Backend tự xoá bản ghi sau 90 ngày.

**Đăng nhập Google**: code hiện chưa có tính năng này. Để nguyên các biến `GOOGLE_OAUTH_*` như trong file mẫu.

## 6. Lấy mã nguồn và điền cấu hình

**[VPS]**

```bash
cd ~
git clone https://github.com/Nguyen-Duong-Trong-Tin/edu-social-media.git
cd edu-social-media/docker/api
cp .env.example .env && chmod 600 .env

# Tạo mật khẩu DB và hai khoá JWT, chép vào .env
echo "DB_PASSWORD=$(openssl rand -hex 24)"
echo "JWT_SIGNING_KEY_AC=$(openssl rand -hex 64)"
echo "JWT_SIGNING_KEY_RF=$(openssl rand -hex 64)"

nano .env                        # lưu: Ctrl+O, Enter. Thoát: Ctrl+X
```

| Biến | Điền |
|---|---|
| `API_DOMAIN` | domain ở mục 4, **không** có `https://` |
| `COMPOSE_PROFILES`, `DB_URL`, `DB_USERNAME` | giữ nguyên |
| `BACKEND_MEMORY` | máy 2 GB: `1200m`. Máy 4 GB: `2g` |
| `DB_PASSWORD`, `JWT_SIGNING_KEY_*` | giá trị vừa tạo. Không dùng lại khoá của máy dev |
| `JWT_ISSUER` | `https://api.example.com` |
| `CLOUDINARY_*`, `GEMINI_API_KEY`, `MAIL_*`, `S3_*` | mục 5 |
| `LIVEKIT_URL` | `wss://….livekit.cloud` |
| `LIVEKIT_API_URL` | cùng địa chỉ, đổi `wss` thành `https` |
| `MEETING_FRONTEND_BASE_URL` | `https://app.example.com` |
| `CORS_ALLOWED_ORIGINS` | `https://app.example.com,https://admin.example.com`, không có `/` ở cuối, không có dấu cách |

**Không đặt giá trị trong dấu nháy, không ghi chú thích cuối dòng.**

## 7. Chứng chỉ HTTPS

**[VPS]**

```bash
sudo certbot certonly --standalone -d api.example.com \
  --deploy-hook "docker exec edu-api-nginx-1 nginx -s reload || true"
sudo certbot renew --dry-run     # thử gia hạn. Certbot sẽ tự gia hạn
```

## 8. Database và chạy backend

PostgreSQL chạy ngay trên VPS. Không dùng Neon Free cho production: gói này chỉ có 100 CU-giờ mỗi tháng, mà job nhắc họp truy vấn DB mỗi phút nên hết hạn mức sau khoảng 17 ngày.

### 8.1 Chuyển dữ liệu từ Neon

DB mới chưa có vai trò và tài khoản admin nào, nên cần chuyển dữ liệu cũ sang. Làm **trước khi chạy backend lần đầu**. Các lệnh chỉ đọc Neon, không sửa gì ở đó.

Vào Neon Console → Connect, **tắt "Connection pooling"**, chép chuỗi `postgresql://…`.

**[VPS]**, vẫn ở `~/edu-social-media/docker/api`:

```bash
read -rs NEON_URL && export NEON_URL        # dán chuỗi kết nối (không hiện ra), Enter
docker run --rm postgres:17-alpine psql "$NEON_URL" -Atc 'show server_version'
```

Ra 17 trở xuống thì làm tiếp. Ra 18 thì đổi `postgres:17-alpine` thành `postgres:18-alpine` ở lệnh `pg_dump` bên dưới; đồng thời trong `docker-compose.yml` đổi image tương tự và đổi `/var/lib/postgresql/data` thành `/var/lib/postgresql`.

```bash
docker run --rm postgres:17-alpine pg_dump "$NEON_URL" -Fc -n public --no-owner --no-acl > ~/neon.dump
unset NEON_URL
ls -lh ~/neon.dump                          # phải lớn hơn 0

docker compose up -d --wait postgres
docker compose exec -T postgres pg_restore -U edu -d edu --clean --if-exists --no-owner --no-acl < ~/neon.dump
docker compose exec -T postgres psql -U edu -d edu -c 'select count(*) from accounts'
```

### 8.2 Chạy

```bash
docker compose up -d --build                # lần đầu mất vài phút
docker compose ps                           # backend phải là (healthy)
docker compose logs --tail 50 backend       # có dòng "Started EduSocialMediaApplication"
```

Các thay đổi cấu trúc DB còn thiếu được chạy tự động lúc khởi động.

**[máy của bạn]** Kiểm tra từ ngoài:

```bash
curl -i https://api.example.com/            # 404 dạng JSON là đúng: backend đã trả lời
curl -m 5 http://<IP>:8081                  # phải KHÔNG vào được
```

## 9. Nối web và LiveKit

**Vercel**, Project Settings → Environment Variables, rồi **deploy lại** (biến được nhúng lúc build):

| Project | Biến | Giá trị |
|---|---|---|
| `edu-social-media-frontend`, `edu-social-media-admin` | `VITE_API_BASE_URL` | `https://api.example.com` |
| `edu-social-media-frontend` | `VITE_WS_URL` | `wss://api.example.com/ws` |

**LiveKit Cloud** → Settings → Webhooks → Create new webhook: URL `https://api.example.com/v1/livekit/webhook`, Signing API key chọn **đúng key đã điền trong `.env`**. Bấm "Send a test event" để thử.

## 10. Kiểm tra lần cuối

- [ ] Đăng nhập được web người dùng và trang admin
- [ ] Đăng một bài có ảnh (Cloudinary)
- [ ] Mở hai trình duyệt với hai tài khoản: tin nhắn hiện ngay, không cần tải lại (`/ws`)
- [ ] Hai người vào chung một cuộc họp, thấy hình và nghe tiếng nhau
- [ ] Mời một người vào cuộc họp, email tới nơi
- [ ] Ghi hình ngắn, xem lại được (nếu đã làm R2)
- [ ] `sudo reboot`, đợi 2 phút, web vẫn chạy
- [ ] Xoá file dữ liệu tạm: `rm ~/neon.dump`
- [ ] Đã đặt sao lưu (mục 11)

## 11. Vận hành

Các lệnh `docker compose` chạy trong `~/edu-social-media/docker/api`.

**Sao lưu hằng ngày.** Tạo file `~/backup.sh`:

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

```bash
chmod +x ~/backup.sh && ~/backup.sh && ls -lh ~/backups
(crontab -l 2>/dev/null; echo '0 2 * * * $HOME/backup.sh') | crontab -
```

VPS hỏng thì mất cả bản sao lưu, nên hằng tuần hãy chép về **[máy của bạn]**: `scp 'deploy@<IP>:backups/*' .`

**Phục hồi** (ghi đè dữ liệu hiện tại):

```bash
docker compose stop backend
docker compose exec -T postgres pg_restore -U edu -d edu --clean --if-exists --no-owner --no-acl < ~/backups/<file>.dump
docker compose start backend
```

**Cập nhật phiên bản** (backend ngừng khoảng nửa phút):

```bash
~/backup.sh
cd ~/edu-social-media && git pull
cd docker/api && docker compose up -d --build && docker image prune -f
```

**Xem log và tài nguyên:** `docker compose logs -f --since 10m backend`, `docker stats`, `df -h`.

- Sửa `.env` xong chạy `docker compose up -d`. Lệnh `restart` không nạp lại `.env`.
- **Không chạy `docker compose down -v`**: `-v` xoá luôn dữ liệu.
- Chỉ chạy một bản backend.

## 12. Sự cố thường gặp

| Hiện tượng | Kiểm tra |
|---|---|
| Không vào được web, chờ mãi rồi timeout | `sudo ufw status`, tường lửa của nhà cung cấp, bản ghi A |
| Certbot báo lỗi | Cổng 80 chưa mở, hoặc domain chưa trỏ đúng IP |
| Nginx khởi động lại liên tục | `docker compose logs nginx`; thường là chưa có chứng chỉ cho `API_DOMAIN` |
| 502 | Backend chưa chạy xong hoặc bị lỗi: `docker compose logs backend` |
| `Expected URL scheme` hoặc `Illegal character in authority` | `LIVEKIT_API_URL` hoặc `S3_ENDPOINT` không phải địa chỉ `https://` hợp lệ |
| `Could not resolve placeholder 'X'` | Thiếu biến `X` trong `.env` |
| `password authentication failed` | Đã đổi `DB_PASSWORD` sau khi tạo DB. Đặt lại mật khẩu cũ |
| Build bị `Killed` | Hết RAM: `free -h` phải thấy swap 2 GB |
| Lỗi CORS, hoặc tin nhắn không tới ngay | `CORS_ALLOWED_ORIGINS` phải trùng khớp địa chỉ web; `VITE_WS_URL` phải là `wss://…/ws` |
| Vào họp báo lỗi máy chủ họp | Bốn biến `LIVEKIT_*` |
| Cuộc họp đã tan vẫn hiện "Đang họp" | Webhook LiveKit sai URL hoặc sai signing key |
| Không gửi được email | App password; thử lại lệnh `nc` ở mục 3 |

Sự cố trong cuộc họp: xem thêm [RUNBOOK](meet/RUNBOOK.md).
