# T51 · Phụ đề trực tiếp và bản chép lời (backend + FE)

> **Repo:** `edu-social-media` và `edu-social-media-frontend` · **Cần xong trước:** T23, T24 · **Độ lớn:** M–L
> Dán kèm `00-hop-dong-chung.md`. Xem §3.2 (dòng T51), §5.2 nhóm "Phụ đề", §9.4 (`captions`, `transcript`), §9.5 (topic `caption`).

## Mục tiêu
Có tính năng giống Meet:
- **Phụ đề** chạy dưới màn hình, có tên người nói.
- **Bản chép lời** do host bật, lưu lại để xem và tải sau buổi họp.

**Cách làm, không tốn chi phí server:** mỗi trình duyệt tự nhận dạng giọng nói của **chính người đó** bằng Web Speech API, rồi phát kết quả cho cả phòng qua data channel.

## Phần backend

### 1. Dữ liệu
- Migration `V{n}__create_meeting_transcripts.sql` theo §3.2.
- Entity và repository tương ứng.

### 2. Bật/tắt phụ đề
`POST /v1/meetings/{code}/captions`, body `{ enabled }`:
- Người trong phòng được **bật**; chỉ người có quyền host được **tắt**.
- Cập nhật metadata phòng: `captions.active`.

### 3. Bật/tắt bản chép lời
`POST /v1/meetings/{code}/transcript/start` và `…/stop` (quyền host):
- Cập nhật metadata phòng: `transcript.active`.
- Lưu thời điểm bắt đầu.

### 4. Nhận các đoạn đã chép
`POST /v1/meetings/{code}/transcript-segments`, body `{ segments: [{ text, lang, spokenAt }] }`:
- Người gửi phải là người trong phòng, và phải đang `transcript.active`; nếu không trả 409.
- Mỗi lần tối đa 20 đoạn, mỗi đoạn tối đa 1000 ký tự.
- Rate limit theo người dùng.
- `spokenAt` là epoch ms, đổi sang `LocalDateTime`.

### 5. Xem và tải bản chép lời
- `GET /v1/meetings/{code}/sessions/{sessionId}/transcript`: người đã tham dự session hoặc người có quyền host. Trả `[{ userId, fullName, text, lang, spokenAt }]`, sắp theo thời gian.
- `GET …/transcript/export`: trả file `.txt` UTF-8, mỗi dòng dạng `[HH:mm:ss] Tên: nội dung`.

## Phần FE

### 6. Composable `src/views/meet/room/composables/useSpeechCaptions.ts`
- Dùng `window.SpeechRecognition || window.webkitSpeechRecognition`, với `continuous = true` và `interimResults = true`.
- Ngôn ngữ lấy theo cài đặt, mặc định `vi-VN`, có thêm `en-US`.
- **Chỉ chạy khi** `captions.active || transcript.active` **và** mic của mình đang bật.
- Tự khởi động lại khi gặp `onend` hoặc lỗi `no-speech`.
- Mỗi kết quả (interim và final) gửi qua `publishData` với topic `caption`, payload theo §9.5. Dùng `segmentId` để thay thế dòng interim bằng dòng final.
- Nếu `transcript.active`: gom các đoạn final, cứ 5 giây gọi `sendTranscriptSegments` một lần.

### 7. Hiển thị phụ đề
- Nút **CC** trên thanh điều khiển:
  - bật/tắt **hiển thị** phụ đề trên máy mình
  - nếu `captions.active` đang `false` thì đồng thời gọi `setCaptions(code, true)`
- Overlay phụ đề ở phía dưới màn hình:
  - tối đa 2–3 dòng, mỗi dòng có tên người nói
  - mờ dần sau 4 giây kể từ đoạn cuối
  - chỉnh được cỡ chữ (nhỏ, vừa, lớn) và ngôn ngữ mình nói, trong modal "Cài đặt"

### 8. Bản chép lời trong phòng
- Panel "Hoạt động" có mục "Bản chép lời" (người có quyền host): Bắt đầu / Dừng.
- Khi đang chép: mọi người thấy chỉ báo "Đang chép lời" và một toast thông báo.

### 9. Trình duyệt không hỗ trợ (ví dụ Firefox)
Hiện cảnh báo: "Trình duyệt của bạn không hỗ trợ nhận dạng giọng nói. Lời bạn nói sẽ không có phụ đề." Phụ đề của người khác vẫn hiển thị bình thường.

### 10. Thông báo quyền riêng tư
Khi bật phụ đề hoặc chép lời lần đầu, hiện dòng: "Phụ đề dùng dịch vụ nhận dạng giọng nói của trình duyệt (âm thanh có thể được gửi tới nhà cung cấp trình duyệt)."

### 11. Sau buổi họp
Trong mục "Các buổi đã họp" (T25), thêm nút "Bản chép lời": mở modal để xem và tải file `.txt`.

## Kiểm tra
- 2 người nói tiếng Việt trên Chrome: phụ đề của nhau hiện đúng tên.
- Host bật bản chép lời: sau buổi họp tải được file `.txt` đầy đủ.
- Firefox hiện cảnh báo và không bị lỗi.
- `./mvnw test` và `npm run build` đều xanh.

Báo cáo theo §12.
