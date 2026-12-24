# Triển khai backend lên VPS (thuê ở Việt Nam)

Dùng cho VPS Ubuntu có từ 2 GB RAM. Các bước giống hệt nhau với mọi nhà cung cấp thì xem ở [DEPLOY_ORACLE.md](DEPLOY_ORACLE.md); file này thay cho mục 1, 2 và 4 của file đó. Thay `api.example.com` và `<IP>` bằng giá trị thật.

## 1. Thuê máy

| Mục | Chọn |
|---|---|
| Hệ điều hành | **Ubuntu 24.04** (hoặc 22.04), bản trống, không kèm control panel |
| Cấu hình | Tối thiểu 2 vCPU, 2 GB RAM, 30 GB SSD. Nên dùng 4 GB nếu đủ ngân sách |
| Ảo hoá | **KVM** (OpenVZ, LXC hay lỗi với Docker) |
| IP | Một **IPv4 public riêng**, không phải IP NAT |
| Kỳ hạn | 1 tháng đầu tiên, chạy ổn rồi mới trả dài hạn |

Hỏi trước khi trả tiền: có KVM và IPv4 riêng không; có chặn cổng ra 587 (gửi email) hay cổng vào 80, 443 không; chính sách hoàn tiền; giá gia hạn và VAT.

Sau khi thanh toán, nhà cung cấp gửi IP, tài khoản `root` và mật khẩu.

## 2. Đăng nhập và khoá máy

Trên máy của bạn:

```bash
ls ~/.ssh/id_ed25519.pub || ssh-keygen -t ed25519
ssh-copy-id root@<IP>            # nhập mật khẩu nhà cung cấp gửi
ssh root@<IP>
```

Trên VPS, tạo người dùng riêng:

```bash
passwd                           # đổi mật khẩu root
adduser deploy
usermod -aG sudo deploy
rsync -a --chown=deploy:deploy ~/.ssh /home/deploy/
```

**Giữ cửa sổ này mở**, mở cửa sổ khác thử `ssh deploy@<IP>` và `sudo whoami`. Cả hai được rồi mới tắt đăng nhập bằng mật khẩu:

```bash
printf 'PasswordAuthentication no\nPermitRootLogin no\n' | sudo tee /etc/ssh/sshd_config.d/00-lock.conf
sudo sshd -t && sudo systemctl restart ssh
```

Tường lửa (nếu nhà cung cấp đổi cổng SSH thì thay `OpenSSH` bằng cổng đó, ví dụ `2222/tcp`, nếu không sẽ tự khoá mình ở ngoài):

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
```

Không mở 8081 và 5432.

## 3. Swap và phần mềm

Build cần thêm bộ nhớ, máy 2 GB nên có swap:

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab

sudo apt update && sudo apt upgrade -y
sudo apt install -y certbot git netcat-openbsd
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker deploy
exit                             # đăng nhập lại
```

Kiểm tra cổng gửi email: `nc -zvw5 smtp.gmail.com 587` phải ra `succeeded`. Không được thì yêu cầu nhà cung cấp mở.

## 4. Phần còn lại

Làm tiếp theo [DEPLOY_ORACLE.md](DEPLOY_ORACLE.md): mục 3 (domain), rồi 5 (mã nguồn, `.env`; nhánh là `main`), 6 (chứng chỉ), 7 (database), 8 (chạy), 9 (nối dịch vụ), 10 (vận hành). Chỗ nào ghi người dùng `ubuntu` thì thay bằng `deploy`.

`BACKEND_MEMORY` trong `.env`: máy 2 GB để `1200m`, máy 4 GB đặt `2g`.
