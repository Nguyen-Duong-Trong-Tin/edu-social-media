# T50 · FE: hiệu ứng nền (làm mờ, thay nền) và lọc tiếng ồn

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T22, T23 · **Độ lớn:** S–M
> Dán kèm `00-hop-dong-chung.md`. Xem §11.2.

## Mục tiêu
Có tính năng như "Áp dụng hiệu ứng hình ảnh" của Meet:
- làm mờ nền
- thay nền bằng ảnh có sẵn hoặc ảnh tự tải lên

Dùng được cả ở màn hình chờ lẫn trong phòng. Kèm theo là tuỳ chọn lọc tiếng ồn.

## Việc cần làm

### 1. Thư viện và điều kiện hỗ trợ
- Cài `@livekit/track-processors`.
- Kiểm tra bằng `supportsBackgroundProcessors()`. Trình duyệt không hỗ trợ thì ẩn mục "Hiệu ứng" và hiện tooltip giải thích.

### 2. Panel "Hiệu ứng"
- Mở từ 2 chỗ:
  - nút "Hiệu ứng" trên khung xem trước ở màn hình chờ (T22)
  - menu "⋮" trong phòng (T23)
- Các lựa chọn:

| Lựa chọn | Cách làm |
|---|---|
| Không dùng hiệu ứng | |
| Làm mờ nhẹ | `BackgroundBlur(5)` |
| Làm mờ mạnh | `BackgroundBlur(15)` |
| 6 ảnh nền có sẵn | `VirtualBackground(url)`. Đặt ảnh ở `public/meet-backgrounds/1.jpg` … `6.jpg`; chọn ảnh miễn phí bản quyền, nén dưới 300KB |
| "Tải ảnh của bạn lên" | Chỉ dùng trên máy qua `URL.createObjectURL`, **không** upload lên server |

- Có ô xem trước hiệu ứng ngay trong panel.
- Áp dụng bằng `track.setProcessor(...)`, gỡ bằng `track.stopProcessor()`, trên camera track.
- Lưu lựa chọn vào localStorage và **tự áp dụng lại** khi vào phòng. Riêng ảnh tự tải lên thì không cần lưu sau khi reload.

### 3. Âm thanh (thêm vào modal "Cài đặt" ở T23)
- Công tắc "Lọc tiếng ồn" (`noiseSuppression`) và "Khử tiếng vọng" (`echoCancellation`). Mặc định bật cả hai.
- Khi đổi: áp dụng qua `audioCaptureDefaults`, rồi khởi động lại micro track.

## Kiểm tra
- Người khác thấy hiệu ứng của mình.
- Đổi qua lại giữa các hiệu ứng không làm treo camera.
- CPU ở mức chấp nhận được trên laptop phổ thông.
- Trình duyệt không hỗ trợ thì không bị lỗi.
- `npm run build` xanh.

Báo cáo theo §12.
