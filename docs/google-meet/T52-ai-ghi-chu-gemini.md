# T52 · AI "Ghi chú cho tôi" bằng Gemini (backend + FE)

> **Repo:** `edu-social-media` và `edu-social-media-frontend` · **Cần xong trước:** T51 (nguồn bản chép lời) và/hoặc T30 (nguồn audio) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §3.2 (dòng T52), §5.2 nhóm "AI", §8 (`NOTES_READY`), §9.4 (`notes`), §10.1 (`gemini`).

## Mục tiêu
Giống "Take notes for me" của Meet: khi cuộc họp kết thúc, AI tự tạo **ghi chú** gồm tóm tắt, các ý chính, quyết định, việc cần làm và câu hỏi còn mở, rồi gửi cho host.

## Phần backend

### 1. Sửa cấu hình
- Trong `application-dev.yaml`, khối `geimini` đang viết sai. Đổi thành `gemini: { api_key: ${GEMINI_API_KEY:}, model: ${GEMINI_MODEL:gemini-2.5-flash} }`.
- `.env.example` đã có sẵn `GEMINI_API_KEY`.

### 2. `services/GeminiService` (+Impl)
Dùng SDK `com.google.genai`, đã có trong pom nhưng chưa được dùng.
- `String generateText(String prompt)`
- `String generateFromAudio(String prompt, byte[] audio, String mimeType)`: upload qua Files API rồi gọi `generateContent`.
- Kiểm tra API thật của bản SDK đang dùng.
- Chưa cấu hình API key thì ném lỗi rõ ràng.

### 3. Dữ liệu
- Migration `V{n}__create_meeting_notes.sql` theo §3.2.
- Entity, repository và `MeetingNotesResponseDto` gồm `{ status, source, contentMarkdown, model, updatedAt }`.

### 4. Bật ghi chú khi đang họp
`POST /v1/meetings/{code}/notes/enable` (quyền host, cần đang họp):
- Tạo bản ghi `meeting_notes` cho session với `status = PENDING` và `requested_by`.
- Cập nhật metadata phòng: `notes.active = true`.
- Nếu `transcript.active` đang `false` thì **tự bật** luôn, để có nguồn dữ liệu.

### 5. Tạo ghi chú khi session kết thúc
Lắng nghe `MeetingSessionEndedEvent`: nếu session có `meeting_notes` đang `PENDING` thì xử lý nền (`@Async`):

**Bước 1. Chọn nguồn dữ liệu**, theo thứ tự ưu tiên:
1. Bản chép lời, nếu có tổng cộng từ 200 ký tự trở lên (`source = TRANSCRIPT`).
2. Không đủ thì dùng file audio OGG của bản ghi `READY` (`source = AUDIO`), tải từ S3.
3. Không có cả hai thì chuyển sang `FAILED` với lý do "Không có dữ liệu để tạo ghi chú".

**Bước 2. Gọi Gemini.** Trạng thái chuyển sang `PROCESSING`. Prompt viết bằng tiếng Việt, yêu cầu trả về **Markdown** gồm các mục:
- **Tóm tắt** (3–5 câu)
- **Các ý chính**
- **Quyết định**
- **Việc cần làm**: dạng checklist, ghi người phụ trách và hạn chót nếu có nhắc tới
- **Câu hỏi còn mở**

Yêu cầu thêm trong prompt: không bịa thông tin; phần nào không có thì ghi "Không có".

**Bước 3. Lưu và thông báo**
- Lưu `content_markdown`, `model`, và chuyển sang `READY`.
- Gửi `NOTES_READY` (STOMP) tới host.
- Gửi mail cho host, nội dung là ghi chú đã chuyển từ Markdown sang HTML đơn giản.

**Lỗi:** chuyển sang `FAILED` và lưu `error`.

### 6. API xem và tạo lại
- `GET /v1/meetings/{code}/sessions/{sessionId}/notes`: người đã tham dự hoặc người có quyền host.
- `POST /v1/meetings/{code}/sessions/{sessionId}/notes` (quyền host): tạo mới hoặc tạo lại cho session **đã kết thúc**.

## Phần FE

### 7. Bật trong phòng
- Panel "Hoạt động" có mục "Ghi chú cho tôi" (người có quyền host), bấm thì gọi `enableNotes(code)`.
- Mọi người thấy chỉ báo "Đang ghi chú bằng AI", lấy từ metadata phòng `notes.active`.

### 8. Xem sau buổi họp
- Mục "Các buổi đã họp" (T25) có nút "Ghi chú AI", mở `src/components/meet/MeetingNotesDialog.vue` hiển thị Markdown. Dùng `markdown-it` với `html: false`; link và ảnh chỉ giữ phần chữ, vì ghi chú sinh ra từ lời của bất kỳ ai trong cuộc họp.
- Trạng thái `PROCESSING` thì hiện spinner và tự tải lại.
- Host có nút "Tạo lại".

### 9. Toast `NOTES_READY`
Thêm vào `src/components/app/MeetingNotifier.vue` (T21), kèm nút "Xem" → `/meet?notes={code}&session={sessionId}`.

### 10. Thông báo quyền riêng tư
Khi bật, hiện dòng: "Nội dung cuộc họp sẽ được gửi tới Google Gemini để tạo ghi chú."

## Kiểm tra
- Họp khoảng 3 phút có bật chép lời và "Ghi chú cho tôi". Sau khi kết thúc, ghi chú `READY` trong vòng 1 phút và host nhận được mail.
- Session không có bản chép lời nhưng có bản ghi: ghi chú được tạo từ audio.
- Không có cả hai nguồn thì trạng thái là `FAILED` và giao diện báo rõ lý do.
- `./mvnw test` (mock Gemini) và `npm run build` đều xanh.

Báo cáo theo §12.
