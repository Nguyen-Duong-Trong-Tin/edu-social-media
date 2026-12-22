# T30 · Backend: ghi hình (LiveKit Egress → S3/MinIO)

> **Repo:** `edu-social-media` · **Cần xong trước:** T13, T14 (docker T00 đang chạy) · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §2.9, §3.2 (dòng T30), §5.1 (Recording DTO), §5.2 nhóm "Ghi hình", §8 (`RECORDING_READY`), §9.4, §10.1 (`storage`).

## Mục tiêu
Host bấm "Ghi" thì hệ thống ghi lại cuộc họp (người đang nói và nội dung trình bày, 720p) thành file MP4 trên MinIO/S3. Đồng thời ghi thêm một file âm thanh OGG để T52 dùng cho AI.

Mọi người trong phòng thấy chỉ báo đang ghi. Ghi xong thì hệ thống báo bản ghi đã sẵn sàng. Người được phép xem lại hoặc tải xuống qua link có thời hạn.

## Việc cần làm

### 1. Dependency và cấu hình
- Thêm `software.amazon.awssdk:s3` vào `pom.xml`, quản lý phiên bản qua BOM `software.amazon.awssdk:bom` bản mới.
- Thêm khối `storage.s3.*` và `meeting.recording_retention_days` vào cấu hình, theo §10.1.
- Thêm biến tương ứng vào `.env.example`. Lưu ý có 2 endpoint khác nhau:
  - `S3_ENDPOINT=http://localhost:9000`: backend dùng, và là địa chỉ trình duyệt mở link phát video.
  - `S3_EGRESS_ENDPOINT=http://minio:9000`: container egress dùng để upload.

### 2. Lưu trữ
- `configs/StorageConfig` tạo 2 bean `S3Client` và `S3Presigner`, cùng cấu hình:
  - `endpointOverride(storage.s3.endpoint)`, `region`
  - `StaticCredentialsProvider`
  - `forcePathStyle(true)` (bắt buộc với MinIO)
- `services/StorageService` (+Impl):
  | Method | Yêu cầu |
  |---|---|
  | `void ensureBucket()` | Gọi lúc khởi động nếu `auto_create_bucket = true`. Lỗi chỉ log. |
  | `PlaybackUrl presignGet(String key, Duration ttl, String downloadFileNameOrNull)` | Có tên file thì đặt `responseContentDisposition("attachment; filename=…")`. |
  | `void delete(String key)` | |
  | `boolean exists(String key)` | |

### 3. Egress
- `LiveKitConfig`: thêm bean `EgressServiceClient`.
- `LiveKitService`: thêm các method sau.

| Method | Yêu cầu |
|---|---|
| `LivekitEgress.EgressInfo startRoomCompositeMp4(String roomName, String filepath)` | Layout `speaker`, preset `H264_720P_30`. `EncodedFileOutput` loại MP4, `filepath` = key. Upload qua `S3Upload` với endpoint = `storage.s3.egress_endpoint`, bucket, access key, secret, region, `forcePathStyle = true`. |
| `LivekitEgress.EgressInfo startRoomCompositeAudio(String roomName, String filepath)` | `audioOnly = true`, file OGG, cấu hình S3 như trên. |
| `void stopEgress(String egressId)` | Egress đã dừng rồi thì bỏ qua. |

Đối chiếu tên method và tham số với SDK thật đang dùng.

### 4. Dữ liệu
- Migration `V{n}__create_meeting_recordings.sql` theo §3.2.
- `MeetingRecordingEntity`, enum `MeetingRecordingStatusEnum`, `MeetingRecordingRepository`.
- `MeetingRecordingResponseDto`, `PlaybackUrlResponseDto`, `MeetingRecordingConverter`.

### 5. API ghi hình (§5.2)

**`POST /v1/meetings/{code}/recordings`** (quyền host)
1. Không có session đang chạy thì trả 409 `MEETING_NOT_LIVE`.
2. Session đã có bản ghi đang `STARTING` hoặc `RECORDING` thì trả 409 `ALREADY_RECORDING`.
3. Đặt key file:
   - video: `recordings/{code}/{sessionId}/{yyyyMMdd-HHmmss}.mp4`
   - audio: cùng tên, đuôi `.ogg`
4. Bắt đầu 2 egress (video và audio).
5. Lưu bản ghi với `status = STARTING`, `storage_key`, `audio_storage_key`, `egress_id`, `audio_egress_id`, `started_by`.
6. Cập nhật metadata phòng: `recording = { active: true, recordingId, startedByName }`.

**`POST /v1/meetings/{code}/recordings/stop`** (quyền host)
1. Không có bản ghi đang chạy thì trả 409 `NOT_RECORDING`.
2. Dừng cả 2 egress.
3. Cập nhật metadata phòng: `recording.active = false`.

**`GET /v1/meetings/{code}/recordings?sessionId=`** (người được xem theo §2.9)
- Danh sách bản ghi chưa xoá, mới nhất trước.

**`GET /v1/meeting-recordings/{id}/playback-url?download=false`** (người được xem)
- Bản ghi chưa `READY` thì trả 409 `RECORDING_NOT_READY`.
- Trả link presigned có hạn 1 giờ.
- Nếu `download=true`: tên file tải về là `ghi-hinh-{code}-{yyyyMMdd-HHmm}.mp4`.

**`DELETE /v1/meeting-recordings/{id}`** (quyền host của meeting)
- Xoá cả object `.mp4` và `.ogg` trên S3, rồi đặt `is_deleted = true`.

### 6. Mở rộng webhook (T13)
Tìm bản ghi theo `egress_id` hoặc `audio_egress_id`, rồi xử lý:

| Sự kiện | Xử lý |
|---|---|
| `egress_started` | Chuyển sang `RECORDING`, điền `started_at` |
| `egress_ended`, egress **video** hoàn tất (`EGRESS_COMPLETE`, hoặc `EGRESS_LIMIT_REACHED` mà có file) | Chuyển sang `READY`; điền `size_bytes`, `duration_seconds` (đổi ns sang s), `ended_at` |
| `egress_ended`, egress video thất bại (các trạng thái khác) | Chuyển sang `FAILED`, điền `error` |
| `egress_ended`, egress **audio** | Chỉ ghi nhận. Nếu thất bại thì đặt `audio_storage_key = null` |

Khi video chuyển sang `READY`:
- Gửi `RECORDING_READY` (STOMP) tới `findHostUserIds`.
- Nếu phòng vẫn còn: cập nhật metadata phòng `recording.active = false`.

### 7. Khi session kết thúc
Lắng nghe `MeetingSessionEndedEvent`: bản ghi nào còn `STARTING` hoặc `RECORDING` thì gọi `stopEgress` (bỏ qua lỗi).

### 8. Điền dữ liệu thật cho các trường cũ
- `MeetingDetailResponseDto.recordingActive`
- `MeetingSessionResponseDto.recordingCount`

### 9. Tự xoá bản ghi cũ
`jobs/RecordingRetentionJob` chạy lúc 03:00 hằng ngày (cron): bản ghi `READY` cũ hơn `recording_retention_days` thì xoá object trên S3 và đặt `is_deleted = true`.

## Kiểm tra
1. Docker T00 đang chạy, 2 người trong phòng (dùng FE T23 hoặc một client LiveKit).
2. Bắt đầu ghi, đợi khoảng 1 phút, rồi dừng.
3. Webhook về: bản ghi chuyển sang `READY`.
4. Trên MinIO console có file `.mp4` và `.ogg`.
5. Link presigned phát được trên trình duyệt; `download=true` tải về đúng tên file.
6. Ghi lần thứ hai khi đang ghi thì nhận 409.
7. Kết thúc phòng khi đang ghi: bản ghi vẫn được lưu.

`./mvnw test` xanh (mock các SDK).

## Không làm trong task này
Không làm giao diện (T31) và không làm trang admin (T40, T41).

Báo cáo theo §12.
