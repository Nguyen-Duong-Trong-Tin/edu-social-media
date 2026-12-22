# T01 · Backend nền móng: cấu hình, CORS, LiveKitService

> **Repo:** `edu-social-media` · **Cần xong trước:** T00 (để chạy thử) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.1, §9, §10.1.

## Mục tiêu
Backend có sẵn cấu hình LiveKit, CORS đọc từ biến môi trường, và một service bọc LiveKit Server SDK. Các task sau sẽ dùng lại service này.

## Việc cần làm

### 1. Thêm dependency
- Trong `pom.xml`, thêm `io.livekit:livekit-server`, lấy bản ổn định mới nhất trên Maven Central.
- SDK này viết bằng Kotlin, sẽ kéo theo kotlin-stdlib, OkHttp và Retrofit. Nếu bị xung đột phiên bản thì xử lý bằng `dependencyManagement`.
- Build phải xanh.

### 2. Cấu hình
- Thêm vào `application-dev.yaml` các khối `livekit`, `meeting`, `cors` đúng như §10.1.
- Trong `.env.example`, thêm các biến tương ứng với giá trị mẫu cho dev:
  - `LIVEKIT_URL=ws://localhost:7880`
  - `LIVEKIT_API_URL=http://localhost:7880`
  - `LIVEKIT_API_KEY=devkey`
  - `LIVEKIT_API_SECRET=` (để trống, ghi chú "giống secret trong docker/meet/livekit.yaml")
  - `MEETING_FRONTEND_BASE_URL=http://localhost:5173`
  - `CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174`
- **Dọn bí mật:** trong `.env.example`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` đang chứa giá trị thật. Thay bằng giá trị mẫu `your-email@gmail.com`, `your-app-password`. **Không** sửa file `.env`.

### 3. `configs/CorsConfig`
- Đọc `cors.allowed_origins` (danh sách cách nhau bằng dấu phẩy; trim từng phần tử) thay cho origin đang viết cứng.
- Giữ nguyên các cấu hình còn lại.

### 4. `dtos/ResponseDto`
Thêm 2 hàm, viết theo đúng phong cách các hàm đang có:
- `conflict(List<String> errors)`: trả HTTP 409
- `serviceUnavailable(List<String> errors)`: trả HTTP 503

### 5. Exception cho LiveKit
- Tạo `exceptions/LiveKitException` (kế thừa `RuntimeException`).
- Thêm handler trong `GlobalExceptionHandler`: trả `ResponseDto.serviceUnavailable(List.of("LIVEKIT_UNAVAILABLE"))`.

### 6. `configs/LiveKitConfig`
Khai báo 2 bean:
- `RoomServiceClient`: tạo từ `livekit.api_url`, key và secret.
- `WebhookReceiver`: tạo từ key và secret.

### 7. `utils/LiveKitIdentityUtil`
- `String identityOf(Long userId)`: trả `"user-" + userId`.
- `Long userIdOf(String identity)`: trả userId, hoặc `null` nếu chuỗi không đúng dạng.

### 8. `services/LiveKitService` và `services/impls/LiveKitServiceImpl`
Bọc SDK theo các quy tắc:
- Mọi lỗi HTTP hoặc IO đều ném `LiveKitException`.
- Riêng trường hợp "không tìm thấy phòng hoặc participant": **trả rỗng / `Optional.empty()` / bỏ qua**, không ném lỗi.

Các method cần có:

| Method | Yêu cầu |
|---|---|
| `String createJoinToken(String roomName, String identity, String name, String metadataJson, List<String> publishSources)` | Grant theo §9.3. `canPublish = !publishSources.isEmpty()`. TTL 10 phút. |
| `void ensureRoom(String roomName, String metadataJson)` | Gọi `createRoom` với `emptyTimeout = meeting.empty_timeout_seconds`, `departureTimeout = meeting.departure_timeout_seconds` (nếu SDK hỗ trợ), `maxParticipants = meeting.max_participants`, và metadata. `createRoom` của LiveKit là idempotent. |
| `boolean roomExists(String roomName)` | |
| `void deleteRoom(String roomName)` | |
| `List<LivekitModels.Room> listRooms()` | |
| `List<LivekitModels.ParticipantInfo> listParticipants(String roomName)` | |
| `Optional<LivekitModels.ParticipantInfo> getParticipant(String roomName, String identity)` | |
| `void removeParticipant(String roomName, String identity)` | |
| `void mutePublishedTrack(String roomName, String identity, String trackSid, boolean muted)` | |
| `void updateParticipantMetadata(String roomName, String identity, String metadataJson)` | |
| `void updateParticipantPermission(String roomName, String identity, List<String> publishSources)` | `canSubscribe` và `canPublishData` luôn là `true`. |
| `void updateRoomMetadata(String roomName, String metadataJson)` | |
| `void sendData(String roomName, String topic, String jsonPayload, List<String> destinationIdentities)` | Gửi kiểu reliable. Danh sách rỗng nghĩa là gửi cả phòng. |
| `String getClientUrl()` | Trả về `livekit.url`. |

Lưu ý: SDK viết bằng Kotlin nên khi gọi từ Java có thể không có giá trị mặc định cho tham số. Hãy **đọc chữ ký thật** của SDK đã cài và truyền đủ tham số (dùng `null` nếu được phép).

### 9. Kiểm tra kết nối lúc khởi động
- Khi app khởi động, gọi `listRooms()` một lần, bọc trong try/catch.
- Thành công thì log INFO `"LiveKit OK"`; lỗi thì log WARN.
- **Không** để app chết vì LiveKit không chạy.

### 10. Test JUnit
- `LiveKitServiceImplTest`: tạo token rồi decode bằng nimbus-jose-jwt (đã có trong pom). Kiểm tra:
  - `sub` = identity
  - claim `video.room` và `video.roomJoin`
  - `video.canPublishSources` đúng như đã truyền
  - `metadata` đúng như đã truyền
- `LiveKitIdentityUtilTest`.

## Kiểm tra
- `./mvnw test` và `./mvnw -q -DskipTests package` đều xanh.
- Bật docker của T00 rồi chạy app: log có `"LiveKit OK"`.
- Tắt docker rồi chạy app: app vẫn khởi động, chỉ có log WARN.
- Gọi một API bất kỳ từ origin `http://localhost:5174`: không bị lỗi CORS.

## Không làm trong task này
Chưa tạo bảng và chưa tạo endpoint họp.

Báo cáo theo §12.
