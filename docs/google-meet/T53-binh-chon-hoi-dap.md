# T53 · Bình chọn và Hỏi đáp trong cuộc họp (backend + FE)

> **Repo:** `edu-social-media` và `edu-social-media-frontend` · **Cần xong trước:** T24 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §9.5 (topic `poll`/`qa`).

## Mục tiêu
Giống "Thăm dò ý kiến" và "Hỏi đáp" của Meet:
- Host tạo câu hỏi bình chọn; mọi người chọn đáp án; kết quả cập nhật trực tiếp.
- Người tham gia đặt câu hỏi và upvote câu hỏi của người khác.
- Host đánh dấu câu hỏi đã trả lời hoặc ẩn câu hỏi.

## Phần backend

### 1. Migration `V{n}__create_meeting_polls_qna.sql`
Mọi bảng đều có `created_at` và `updated_at`.

| Bảng | Các cột |
|---|---|
| `meeting_polls` | `id`, `session_id FK`, `created_by FK users`, `question varchar(300) NOT NULL`, `status varchar(20) CHECK IN ('OPEN','CLOSED')`, `show_results boolean NOT NULL DEFAULT true` |
| `meeting_poll_options` | `id`, `poll_id FK`, `label varchar(200) NOT NULL`, `sort_order integer NOT NULL` |
| `meeting_poll_votes` | `id`, `poll_id FK`, `option_id FK`, `user_id FK`; `UNIQUE (poll_id, user_id)` |
| `meeting_questions` | `id`, `session_id FK`, `user_id FK`, `content varchar(1000) NOT NULL`, `is_answered boolean NOT NULL DEFAULT false`, `is_hidden boolean NOT NULL DEFAULT false` |
| `meeting_question_upvotes` | `id`, `question_id FK`, `user_id FK`; `UNIQUE (question_id, user_id)` |

### 2. API bình chọn
Áp dụng cho session đang chạy; người gọi phải là người trong phòng.

| Endpoint | Ai gọi | Ghi chú |
|---|---|---|
| `GET /v1/meetings/{code}/polls` | Người trong phòng | |
| `POST /v1/meetings/{code}/polls` | Quyền host | Body `{ question, options: string[] (2–10), showResults }` |
| `POST /v1/meetings/{code}/polls/{id}/vote` | Người trong phòng | Body `{ optionId }`. Đổi phiếu được khi poll còn `OPEN` |
| `POST /v1/meetings/{code}/polls/{id}/close` | Quyền host | |
| `DELETE /v1/meetings/{code}/polls/{id}` | Quyền host | |

Dữ liệu trả về của mỗi poll:
- `options[{ id, label, count }]`, `totalVotes`, `myOptionId`, `status`, `showResults`.
- Nếu `showResults = false` và poll đang `OPEN` thì **ẩn `count`** với người không có quyền host.

### 3. API hỏi đáp
| Endpoint | Ai gọi |
|---|---|
| `GET /v1/meetings/{code}/questions` | Người trong phòng. Câu đã ẩn chỉ người có quyền host thấy |
| `POST /v1/meetings/{code}/questions` với body `{ content }` | Người trong phòng |
| `POST /v1/meetings/{code}/questions/{id}/upvote` (bấm lần nữa để bỏ) | Người trong phòng |
| `POST /v1/meetings/{code}/questions/{id}/answered`, `…/hide` | Quyền host |
| `DELETE /v1/meetings/{code}/questions/{id}` | Tác giả hoặc người có quyền host |

### 4. Đẩy realtime
Mỗi thay đổi gọi `liveKitService.sendData(room, "poll" | "qa", {"type":"POLL_UPDATED"|"POLL_DELETED"|"QUESTION_UPDATED"|"QUESTION_DELETED","data":…})`. Gửi **sau khi commit**.

- Payload gửi cho cả phòng **không chứa** `myOptionId`; FE tự giữ lựa chọn của mình.
- Nếu đang ẩn kết quả thì payload cũng không chứa `count`.

### 5. Xuất CSV sau buổi họp
`GET /v1/meetings/{code}/sessions/{sessionId}/polls/export` (quyền host): file CSV gồm câu hỏi, đáp án và số phiếu.

## Phần FE

### 6. Panel "Hoạt động" → "Bình chọn"
- **Người có quyền host:**
  - form tạo poll: câu hỏi, các đáp án (thêm hoặc xoá dòng), công tắc "Hiển thị kết quả cho mọi người"
  - mỗi poll có nút Đóng và Xoá
- **Người tham gia:** chọn một đáp án bằng radio.
- **Kết quả:** thanh phần trăm và số phiếu, cập nhật realtime qua topic `poll`.

### 7. Panel "Hoạt động" → "Hỏi đáp"
- Ô đặt câu hỏi.
- Danh sách sắp xếp theo "Phổ biến" (nhiều upvote nhất) hoặc "Mới nhất".
- Nút upvote, hiện số lượt.
- Người có quyền host: nút "Đã trả lời" và "Ẩn".
- Câu đã trả lời chuyển xuống nhóm riêng.

### 8. Báo có nội dung mới
Nút "Hoạt động" hiện badge khi có poll mới hoặc câu hỏi mới. Người tham gia nhận toast "Có cuộc thăm dò mới".

## Kiểm tra
- 3 người cùng bình chọn: kết quả cập nhật trực tiếp; chế độ ẩn kết quả hoạt động đúng.
- Upvote, đánh dấu đã trả lời, ẩn câu hỏi đều chạy.
- Xuất CSV sau buổi họp được.
- `./mvnw test` và `npm run build` đều xanh.

Báo cáo theo §12.
