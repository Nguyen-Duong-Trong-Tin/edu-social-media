# 00 · HỢP ĐỒNG CHUNG – Tính năng họp trực tuyến "EduMeet" (giống Google Meet)

> **Dán file này cho AI trước mỗi task**, hoặc bảo AI đọc `edu-social-media/docs/google-meet/00-hop-dong-chung.md`.
> Mọi tên bảng, cột, enum, API, DTO, sự kiện và biến môi trường phải **đúng như file này**. Có vậy các task do nhiều phiên AI khác nhau làm mới khớp được với nhau.
> Nếu task cần thứ chưa có ở đây thì AI được thêm, nhưng phải ghi rõ trong báo cáo cuối (§12).

---

## 0. Tổng quan

**Ba repo** nằm trong thư mục `edu-social-media-system/`:

| Repo | Vai trò | Công nghệ, cổng |
|---|---|---|
| `edu-social-media/` | Backend | Spring Boot 4, Java 21, PostgreSQL + Flyway, cổng **8081** |
| `edu-social-media-frontend/` | Web người dùng | Vue 3, Vuex, Vite, Tailwind 3, cổng 5173 |
| `edu-social-media-admin/` | Trang quản trị | Vue 3, Vuex, cổng 5173/5174 |

Thư mục `social-media-fe/` nằm cạnh ba repo này là bản React cũ của web người dùng. **Không sửa ở đó.**

**Mục tiêu:** họp video giống Google Meet, gồm:
- link cố định dạng `…/meet/abc-defg-hij`
- họp tức thì, tạo link để dùng sau, lên lịch
- màn hình chờ, "Yêu cầu tham gia"
- lưới video, trình bày màn hình
- chat, giơ tay, thả cảm xúc
- điều khiển của người tổ chức
- ghi hình, điểm danh, phụ đề, ghi chú AI

**Kiến trúc:**
- **LiveKit** (SFU, chạy bằng Docker) xử lý toàn bộ audio, video và data channel.
- **LiveKit Egress** ghi hình rồi đẩy file lên **S3/MinIO**.
- **Backend** làm phần điều khiển: phân quyền, tạo link, ký token LiveKit, nhận webhook, lưu DB, đẩy sự kiện realtime qua **STOMP WebSocket**.
- **FE** dùng `livekit-client` và `@livekit/components-core` (phần logic không phụ thuộc framework; giao diện phòng họp tự viết bằng Vue).
- **Nguyên tắc:**
  - Backend không bao giờ đụng vào luồng media.
  - FE không bao giờ tự cấp quyền; mọi token LiveKit đều do backend ký sau khi đã kiểm tra quyền.
- **Thương hiệu:** trải nghiệm theo kiểu Meet, nhưng dùng tên "EduMeet" và logo EduSocial. **Không** dùng logo hay tên của Google.

---

## 1. Quy ước code của từng repo (bắt buộc)

### 1.1 Backend `edu-social-media`

**Cấu trúc package.** Package gốc là `com.eduSocialMedia`. Mỗi module gồm:
- `controllers/client/Client<X>Controller` và `controllers/admin/Admin<X>Controller`
- `services/client/Client<X>Service` (interface) và `services/client/impls/Client<X>ServiceImpl`; phía admin tương tự
- `dtos/<xs>/` gồm `…CreateDto`, `…UpdateDto`, `…FindDto`, `…ResponseDto`
- `converters/<X>Converter` (dùng ModelMapper)
- `repositories/<X>Repository`, kèm `customs/<X>RepositoryCustom` và `customs/impls/<X>RepositoryCustomImpl` có `Specification hasCriteria(FindDto)`
- `repositories/entities/<X>Entity`
- `enums/<X>Enum`

**Vị trí các phần dùng chung:**
- Service dùng chung (LiveKit, Storage, Mail, Realtime…): `services/<X>Service` và `services/impls/<X>ServiceImpl`
- Domain event: `events/`
- Job định kỳ: `jobs/`

**Entity:**
- Kế thừa `BaseEntity` (đã có `id`, `createdAt`, `updatedAt`).
- Lombok: `@SuperBuilder @NoArgsConstructor @AllArgsConstructor @Getter @Setter`.
- Field có giá trị mặc định dùng `@Builder.Default`.
- Enum lưu bằng `@Enumerated(EnumType.STRING)`.
- Quan hệ dùng `@ManyToOne(fetch = FetchType.LAZY)`.

**Service:**
- Trả về `ResponseEntity<ResponseDto<T>>` thông qua `ResponseDto.success / created / notFound(msg) / forbidden(List) / badRequest(List) / tooManyRequests(List)`.
- Task T01 thêm `conflict(List)` (409) và `serviceUnavailable(List)` (503).
- Mã lỗi nghiệp vụ là **phần tử đầu tiên** của `errors` (xem §7). Không tìm thấy meeting thì dùng `ResponseDto.notFound("Meeting not found")`.

**Controller:**
- Endpoint cho người dùng: `@Auth({ AuthTypeEnum.USER })` và tham số `@CurrentUser UserEntity me`.
- Endpoint admin: `@Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.X)`.
- Endpoint không cần token **bắt buộc** có `@PublicApi`, vì interceptor mặc định chặn mọi endpoint `/v1/**` thiếu annotation.

**Kiểm tra vai trò trong nhóm:** dùng `GroupMembershipUtil` (OWNER/TEACHER/MEMBER, trạng thái APPROVED).

**Mẫu tham khảo đầy đủ:** `ClientGroupTaskController`, `ClientGroupTaskServiceImpl`, `GroupTaskConverter`, `GroupTaskRepositoryCustomImpl`.

**Schema do Flyway quản lý** (`src/main/resources/db/migration`, cấu hình `ddl-auto: validate`):
- Mỗi bảng hoặc cột mới phải có migration mới `V{n}__mo_ta.sql`, với **n = số version lớn nhất đang có + 1**.
- Entity phải khớp 100% với migration (tên cột snake_case, kiểu dữ liệu).
- **Không sửa migration cũ.**
- Có thêm quyền hoặc sidebar link thì cập nhật cả `sql.txt` (seed cho DB rỗng), dùng `ON CONFLICT … DO NOTHING`.

**Cấu hình:**
- Đọc bằng `@Value("${...}")` từ `src/main/resources/application-dev.yaml`.
- Biến môi trường mới khai báo trong `.env.example`, chỉ ghi giá trị mẫu, không ghi bí mật thật.

**Việc phụ sau khi commit** (gửi realtime, gửi mail): dùng `TransactionUtil.runAfterCommit(...)` hoặc `@TransactionalEventListener(phase = AFTER_COMMIT)`.

**Gọi LiveKit hoặc S3 qua HTTP:**
- Không giữ transaction DB trong lúc gọi.
- Lỗi phía LiveKit thì ném `LiveKitException`; handler trả HTTP 503 với mã `LIVEKIT_UNAVAILABLE`.

**Build kiểm tra:** `./mvnw -q -DskipTests package` và `./mvnw test`, sau đó chạy app với profile dev. Flyway validate phải qua.

### 1.2 Frontend `edu-social-media-frontend`

**Công nghệ:**
- Vue 3 với `<script setup lang="ts">`, Vite, Tailwind 3; alias `@/` trỏ tới `src/`.
- Trạng thái dùng chung: Vuex module có namespace (`src/stores/modules/*`, đăng ký ở `src/stores/index.ts`). Logic dùng lại đặt ở `src/composables/*`.
- UI: `src/components/ui/*` (shadcn-vue/reka-ui) và `src/components/common/*` (`BaseDialog`, `ConfirmDialog`, `ActionMenu`, `UserAvatar`, `SelectInput`, `RadioList`…). Tìm ở hai chỗ này trước khi viết component mới.
- Icon: `@lucide/vue`; header, trang nhóm và trang hồ sơ dùng `AppIcon` (Material Symbols).
- Toast: `vue-sonner`. Animation: CSS.

**Trang và route:**
- Mỗi trang là `src/views/<ten>/<Ten>View.vue`; phần riêng của trang để ở `components/`, `composables/`, `utils/` ngay cạnh.
- Route khai báo ở `src/router/index.ts` (vue-router). Trang cần đăng nhập là route con của `DefaultLayout`, nơi có `meta.requiresAuth`.

**Phiên đăng nhập:**
- Cookie `accessToken` và `refreshToken`, chỉ đọc và ghi qua `src/utils/session.ts`.
- Người dùng hiện tại: `useAuth().currentUser` (`src/composables/useAuth.ts`).

**Gọi backend Java:**
- **Luôn đi qua `src/apis/index.ts`** (task T03). File này dùng base URL `VITE_API_BASE_URL`, tự gắn Bearer và tự refresh token.
- `http.get/post/put/patch/delete` trả thẳng body `{ status, message, errors, data }`, nên dữ liệu lấy ở `(await xxxApi()).data`. Tải file thì dùng `downloadApi`.
- Hàm gọi API đặt ở `src/apis/<xs>.ts`, tên có hậu tố `Api`. Interface đặt ở `src/interfaces/<xs>.ts`, tên có tiền tố `I`.
- Ngày giờ gửi lên theo dạng `YYYY-MM-DDTHH:mm:ss`, giờ địa phương, không có `Z`. Dùng `dayjs`.

**Kiểm tra:** `npm run build` (có chạy vue-tsc), `npx oxlint .` và `npx eslint .` không phát sinh lỗi mới. Không dùng `npm run lint` để kiểm tra, vì lệnh này tự sửa file.

### 1.3 Admin `edu-social-media-admin`

**Công nghệ:**
- Vue 3 với `<script setup lang="ts">`.
- Vuex module có namespace (`src/stores/modules/*`, đăng ký ở `src/stores/index.ts`).
- API đi qua `src/apis/index.ts`; axios ở đây đã trả thẳng `response.data`.
- Interface đặt ở `src/interfaces/*`.
- UI ở `src/components/ui/*` (shadcn-vue/reka-ui); icon `lucide-vue-next`; toast `vue-sonner`; hộp xác nhận `components/ConfirmDialog.vue`.

**Mẫu tham khảo đầy đủ:** `views/chatRooms/*`, `stores/modules/chatRooms.ts`, `apis/chatRooms.ts`, `interfaces/chatRooms.ts`.

**Sidebar:**
- Lấy từ bảng `setting_sidebar_links` (backend seed).
- Icon phải có trong `iconMap` của `components/TheSideBar.vue`.
- Mã quyền khai báo ở `utils/permission.ts`.

**Kiểm tra:** `npm run build` (có chạy vue-tsc).

---

## 2. Quy tắc nghiệp vụ

### 2.1 Meeting và Session
- **Meeting** là "không gian họp", có **mã và link cố định**, dùng lại được nhiều lần như link Meet.
  - Có thể có lịch (`scheduledStartAt`/`scheduledEndAt`) hoặc không.
  - Link không hết hạn cho tới khi host xoá meeting.
- **Session** là một lần họp thực tế.
  - Khi có người được phép vào mà meeting chưa có session nào đang chạy, hệ thống tạo **session mới** kèm **một phòng LiveKit mới**.
  - Session kết thúc khi phòng LiveKit đóng (người cuối cùng đã rời quá `departure_timeout`), hoặc khi host bấm "Kết thúc cuộc gọi cho mọi người".
  - Mỗi meeting có tối đa 1 session đang chạy.
- Điểm danh, phòng chờ, chat, bản ghi, phụ đề và ghi chú AI đều gắn theo **session**.

### 2.2 Mã và link
- **Mã:** 10 chữ cái a–z, dạng `xxx-xxxx-xxx` (regex `^[a-z]{3}-[a-z]{4}-[a-z]{3}$`).
  - Sinh bằng `SecureRandom`.
  - Phải unique; nếu trùng thì sinh lại, tối đa 5 lần.
- **Link:** `{meeting.frontend_base_url}/meet/{code}`. Mọi `MeetingResponseDto` đều có trường `joinUrl`.
- **FE chuẩn hoá về `xxx-xxxx-xxx`** với mọi kiểu nhập:
  - link đầy đủ
  - mã có hoặc không có dấu gạch
  - chữ hoa
- **Tên phòng LiveKit** của mỗi session: `{code}-{6 ký tự [a-z0-9] ngẫu nhiên}`.

### 2.3 Vai trò hiệu lực (`MeetingRoleEnum`)
| Vai trò | Khi nào |
|---|---|
| `HOST` | `meetings.host_id` chính là user |
| `CO_HOST` | Có dòng `meeting_participants.role = 'CO_HOST'`, **hoặc** meeting thuộc nhóm và user là OWNER/TEACHER (APPROVED) của nhóm đó |
| `PARTICIPANT` | Các trường hợp còn lại |

- "Quyền host" nghĩa là HOST hoặc CO_HOST.
- **Chỉ HOST** mới được thêm/bỏ co-host và xoá meeting.
- Không ai được tắt mic hay mời HOST ra khỏi phòng.
- CO_HOST không được mời CO_HOST khác ra khỏi phòng.

### 2.4 Người tin cậy (trusted)
Gồm:
- người có quyền host
- người được mời (invitee, `meeting_participants.role = 'INVITEE'`)
- thành viên APPROVED của nhóm, nếu meeting thuộc nhóm

### 2.5 Quyền truy cập (`accessType`), giống Meet
| Giá trị | Hành vi |
|---|---|
| `OPEN` | Mọi user đã đăng nhập, có link là vào thẳng |
| `TRUSTED` (mặc định) | Người tin cậy vào thẳng; người khác phải "Yêu cầu tham gia" |
| `RESTRICTED` | Chỉ người tin cậy được vào; người khác không thể gửi yêu cầu |

### 2.6 Thuật toán `joinMode`
Hàm `MeetingAccessUtil.resolveJoinMode(meeting, userId, activeSessionOrNull)`. Xét lần lượt, gặp điều kiện nào đúng thì dừng:
1. Có quyền host → `DIRECT`.
2. Có session đang chạy và admission của user trong session đó là `ADMITTED` → `DIRECT`.
3. Admission là `REMOVED` hoặc `DENIED` → `ASK`. Ngoại lệ: meeting `RESTRICTED`, hoặc `request_count ≥ 3`, thì trả `DENIED`.
4. Chưa có session đang chạy và `hostMustJoinFirst = true` → `WAIT_FOR_HOST`.
5. Theo `accessType`:
   - `OPEN` → `DIRECT`
   - `TRUSTED` → người tin cậy thì `DIRECT`, ngược lại `ASK`
   - `RESTRICTED` → người tin cậy thì `DIRECT`, ngược lại `DENIED`
6. Nếu kết quả là `ASK` mà chưa có session đang chạy → đổi thành `WAIT_FOR_HOST` (vì chưa có ai để duyệt).

"Người trong phòng" trong tài liệu này nghĩa là user có `joinMode = DIRECT` ở session đang chạy.

### 2.7 Quyền publish trong LiveKit
- **Người có quyền host:** `camera, microphone, screen_share, screen_share_audio`.
- **PARTICIPANT**, tuỳ cài đặt của meeting:
  - `microphone` nếu `allowMicrophone`
  - `camera` nếu `allowCamera`
  - `screen_share` và `screen_share_audio` nếu `allowScreenShare`
- Danh sách rỗng thì `canPublish = false`.
- Luôn đặt: `canSubscribe = true`, `canPublishData = true`, `canUpdateOwnMetadata = false`. Không cấp `roomAdmin`.

### 2.8 Điều khiển của host (giống "Host controls" của Meet)
- Tắt mic một người hoặc tất cả. Không bật hộ người khác được.
- Dừng phần trình bày của một người.
- Mời một người ra khỏi phòng: admission chuyển thành `REMOVED`; muốn vào lại thì phải gửi yêu cầu.
- Cấp hoặc bỏ quyền co-host (chỉ HOST).
- Hạ tay một người hoặc tất cả.
- Đổi cài đặt (`allow*`, `accessType`, `hostMustJoinFirst`, `muteOnEntry`); thay đổi **áp dụng ngay** cho session đang chạy.
- Kết thúc cuộc gọi cho mọi người.

### 2.9 Ghi hình
- Chỉ người có quyền host được bật ghi hình. Mỗi session có tối đa 1 bản ghi đang chạy.
- Cấu hình ghi: RoomComposite layout `speaker`, file MP4 720p30, kèm 1 egress audio-only dạng OGG (dùng cho AI).
- Ai được xem bản ghi:
  - Meeting của nhóm: thành viên APPROVED của nhóm.
  - Meeting cá nhân: host, co-host, invitee, và người đã tham dự session đó.
- Ai được xoá: người có quyền host.
- Bản ghi tự xoá sau `meeting.recording_retention_days` ngày.

### 2.10 Chat trong cuộc họp
- Tin nhắn lưu DB theo session.
- Chỉ "người trong phòng" mới đọc và gửi được.
- Khi `allowChat = false`, chỉ người có quyền host gửi được.
- Người vào sau vẫn xem được tin nhắn cũ của session đó.

### 2.11 Thời gian
- Dùng `LocalDateTime` theo giờ server, quy ước múi giờ `Asia/Ho_Chi_Minh` (cấu hình `meeting.timezone`).
- JSON có dạng `"2026-12-20T19:00:00"` (không kèm offset).

### 2.12 Domain event nội bộ
Dùng Spring `ApplicationEventPublisher`, để task sau cắm thêm xử lý mà không phải sửa code cũ. Các event là `record`, đặt trong package `com.eduSocialMedia.events`.

| Event | Phát ở | Dùng ở |
|---|---|---|
| `MeetingSessionStartedEvent(Long sessionId, Long meetingId, Long startedByUserId)` | T12 | T14 (gửi `MEETING_STARTED`) |
| `MeetingSessionEndedEvent(Long sessionId, Long meetingId)` | T12/T13 (lifecycle) | T14, T30, T52 |
| `MeetingParticipantJoinedEvent(Long sessionId, Long meetingId, Long userId)` | T13 | T16 (ngừng đổ chuông) |

Listener dùng `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`.

---

## 3. Cơ sở dữ liệu

### 3.1 `V7__create_meetings.sql` (task T10)
```sql
CREATE TABLE meetings (
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    code varchar(12) NOT NULL,
    title varchar(255) NOT NULL,
    description text,
    group_id bigint REFERENCES groups (id),            -- NULL = họp cá nhân
    host_id bigint NOT NULL REFERENCES users (id),
    scheduled_start_at timestamp(6),
    scheduled_end_at timestamp(6),
    access_type varchar(20) NOT NULL DEFAULT 'TRUSTED' CHECK (access_type IN ('OPEN', 'TRUSTED', 'RESTRICTED')),
    host_must_join_first boolean NOT NULL DEFAULT false,
    mute_on_entry boolean NOT NULL DEFAULT false,
    allow_screen_share boolean NOT NULL DEFAULT true,
    allow_chat boolean NOT NULL DEFAULT true,
    allow_reactions boolean NOT NULL DEFAULT true,
    allow_microphone boolean NOT NULL DEFAULT true,
    allow_camera boolean NOT NULL DEFAULT true,
    is_deleted boolean NOT NULL DEFAULT false,
    created_at timestamp(6),
    updated_at timestamp(6),
    CONSTRAINT uk_meetings_code UNIQUE (code)
);
CREATE INDEX idx_meetings_group_start ON meetings (group_id, scheduled_start_at) WHERE is_deleted = false;
CREATE INDEX idx_meetings_host ON meetings (host_id) WHERE is_deleted = false;

CREATE TABLE meeting_participants (                     -- vai trò lâu dài trong meeting
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    meeting_id bigint NOT NULL REFERENCES meetings (id),
    user_id bigint NOT NULL REFERENCES users (id),
    role varchar(20) NOT NULL CHECK (role IN ('HOST', 'CO_HOST', 'INVITEE')),
    created_at timestamp(6),
    updated_at timestamp(6),
    CONSTRAINT uk_meeting_participants UNIQUE (meeting_id, user_id)
);
CREATE INDEX idx_meeting_participants_user ON meeting_participants (user_id);

CREATE TABLE meeting_sessions (
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    meeting_id bigint NOT NULL REFERENCES meetings (id),
    livekit_room varchar(100) NOT NULL,
    started_by bigint REFERENCES users (id),
    started_at timestamp(6) NOT NULL,
    ended_at timestamp(6),
    created_at timestamp(6),
    updated_at timestamp(6),
    CONSTRAINT uk_meeting_sessions_room UNIQUE (livekit_room)
);
-- Mỗi meeting chỉ có tối đa 1 session đang chạy
CREATE UNIQUE INDEX uk_meeting_sessions_active ON meeting_sessions (meeting_id) WHERE ended_at IS NULL;
CREATE INDEX idx_meeting_sessions_meeting ON meeting_sessions (meeting_id, started_at DESC);

CREATE TABLE meeting_attendances (                      -- mỗi lần vào/ra, ghi từ webhook
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    session_id bigint NOT NULL REFERENCES meeting_sessions (id),
    meeting_id bigint NOT NULL REFERENCES meetings (id),
    user_id bigint NOT NULL REFERENCES users (id),
    participant_sid varchar(64) NOT NULL,
    joined_at timestamp(6) NOT NULL,
    left_at timestamp(6),
    duration_seconds integer,
    created_at timestamp(6),
    updated_at timestamp(6),
    CONSTRAINT uk_meeting_attendances_sid UNIQUE (participant_sid)
);
CREATE INDEX idx_meeting_attendances_session_user ON meeting_attendances (session_id, user_id);

CREATE TABLE meeting_admissions (                       -- phòng chờ / bị mời ra, theo session
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    session_id bigint NOT NULL REFERENCES meeting_sessions (id),
    user_id bigint NOT NULL REFERENCES users (id),
    status varchar(20) NOT NULL CHECK (status IN ('PENDING', 'ADMITTED', 'DENIED', 'REMOVED')),
    request_count integer NOT NULL DEFAULT 0,
    requested_at timestamp(6),
    resolved_at timestamp(6),
    resolved_by bigint REFERENCES users (id),
    created_at timestamp(6),
    updated_at timestamp(6),
    CONSTRAINT uk_meeting_admissions UNIQUE (session_id, user_id)
);

INSERT INTO permissions (name, code, category, created_at, updated_at) VALUES
('View Meetings', 'PERM_VIEW_MEETINGS', 'Meeting Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Edit Meetings', 'PERM_EDIT_MEETINGS', 'Meeting Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Meetings', 'PERM_DELETE_MEETINGS', 'Meeting Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('View Recordings', 'PERM_VIEW_RECORDINGS', 'Meeting Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Recordings', 'PERM_DELETE_RECORDINGS', 'Meeting Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.name = 'Super Admin' AND p.category = 'Meeting Management'
ON CONFLICT DO NOTHING;

INSERT INTO setting_sidebar_links (name, path, icon, is_exact, sort_order, permission_code, created_at, updated_at) VALUES
('Meetings', '/meetings', 'Video', FALSE, 11, 'PERM_VIEW_MEETINGS', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Meeting recordings', '/meeting-recordings', 'Film', FALSE, 12, 'PERM_VIEW_RECORDINGS', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (path) DO NOTHING;
```

### 3.2 Migration của các task sau
Version = số lớn nhất đang có + 1. Kiểu thời gian dùng `timestamp(6)`; bảng nào cũng có `created_at` và `updated_at`.

| Task | File gợi ý | Nội dung |
|---|---|---|
| T16 | `V{n}__meeting_invitations.sql` | Thêm cột `meetings.ics_sequence integer NOT NULL DEFAULT 0` và `meetings.reminder_sent_at timestamp(6)` |
| T17 | `V{n}__create_meeting_messages.sql` | Bảng `meeting_messages(id, session_id FK, meeting_id FK, user_id FK, content text NOT NULL, is_deleted boolean NOT NULL DEFAULT false)`, index `(session_id, created_at)` |
| T30 | `V{n}__create_meeting_recordings.sql` | Bảng `meeting_recordings(id, meeting_id FK, session_id FK, started_by FK users, egress_id varchar(64) NOT NULL UNIQUE, audio_egress_id varchar(64) UNIQUE, status varchar(20) CHECK IN ('STARTING','RECORDING','READY','FAILED'), storage_key text, audio_storage_key text, size_bytes bigint, duration_seconds integer, started_at, ended_at, error text, is_deleted boolean NOT NULL DEFAULT false)`, index `(meeting_id, created_at DESC)` |
| T51 | `V{n}__create_meeting_transcripts.sql` | Bảng `meeting_transcript_segments(id, session_id FK, user_id FK, text text NOT NULL, lang varchar(10), spoken_at timestamp(6) NOT NULL)`, index `(session_id, spoken_at)` |
| T52 | `V{n}__create_meeting_notes.sql` | Bảng `meeting_notes(id, session_id FK UNIQUE, status varchar(20) CHECK IN ('PENDING','PROCESSING','READY','FAILED'), source varchar(20) CHECK IN ('TRANSCRIPT','AUDIO'), content_markdown text, model varchar(100), error text, requested_by FK users)` |
| T53 | `V{n}__create_meeting_polls_qna.sql` | Chi tiết trong T53 |
| T54 | `V{n}__create_meeting_breakouts.sql` | Chi tiết trong T54 |
| T56 | `V{n}__create_meeting_guests.sql` | Chi tiết trong T56 |

---

## 4. Enum (package `com.eduSocialMedia.enums`)
- `MeetingAccessTypeEnum { OPEN, TRUSTED, RESTRICTED }`
- `MeetingParticipantRoleEnum { HOST, CO_HOST, INVITEE }`: giá trị cột `meeting_participants.role`.
- `MeetingRoleEnum { HOST, CO_HOST, PARTICIPANT }`: vai trò hiệu lực, được tính ra chứ không lưu.
- `MeetingJoinModeEnum { DIRECT, ASK, WAIT_FOR_HOST, DENIED }`
- `MeetingAdmissionStatusEnum { PENDING, ADMITTED, DENIED, REMOVED }`
- `MeetingListScopeEnum { ALL, UPCOMING, LIVE, PAST }`
- `MeetingTrackSourceEnum { MICROPHONE, CAMERA, SCREEN_SHARE }`
- `MeetingRecordingStatusEnum { STARTING, RECORDING, READY, FAILED }` (thêm ở T30)

---

## 5. REST API phía người dùng
Base path `/v1`. Mặc định mọi endpoint có `@Auth({USER})` trừ khi ghi khác. Mọi response đều được bọc trong `ResponseDto`.

### 5.1 DTO (JSON)
```jsonc
// MeetingResponseDto
{
  "id": 12, "code": "abc-defg-hij", "joinUrl": "http://localhost:5173/meet/abc-defg-hij",
  "title": "Toán 12A – Ôn tập", "description": null,
  "groupId": 5, "groupName": "Toán 12A", "groupSlug": "toan-12a",        // null nếu họp cá nhân
  "hostId": 3, "hostName": "Nguyễn Văn A", "hostAvatar": null,
  "scheduledStartAt": "2026-12-20T19:00:00", "scheduledEndAt": "2026-12-20T20:30:00",
  "accessType": "TRUSTED", "hostMustJoinFirst": true, "muteOnEntry": false,
  "allowScreenShare": true, "allowChat": true, "allowReactions": true,
  "allowMicrophone": true, "allowCamera": true,
  "live": true, "activeSessionId": 44, "liveStartedAt": "2026-12-20T19:01:12",
  "createdAt": "2026-12-15T10:00:00", "updatedAt": "2026-12-15T10:00:00"
}

// MeetingDetailResponseDto = MeetingResponseDto + các trường sau
{
  "myRole": "PARTICIPANT", "joinMode": "ASK",
  "liveParticipants": [{ "userId": 3, "fullName": "Nguyễn Văn A", "avatar": null }],  // tối đa 6
  "liveParticipantCount": 5, "alreadyInCall": false,
  "recordingActive": false, "myAdmissionStatus": null                                   // PENDING|ADMITTED|DENIED|REMOVED
}

// MeetingJoinResponseDto
{ "serverUrl": "ws://localhost:7880", "token": "eyJ…", "identity": "user-7",
  "roomName": "abc-defg-hij-k3x9q2", "sessionId": 44, "role": "PARTICIPANT" }

// MeetingSessionResponseDto
{ "id": 44, "meetingId": 12, "meetingCode": "abc-defg-hij", "meetingTitle": "…",
  "startedAt": "…", "endedAt": null, "durationSeconds": 3600,
  "startedById": 3, "startedByName": "…", "participantCount": 25, "recordingCount": 1 }

// MeetingAttendanceResponseDto (gộp theo user trong 1 session)
{ "userId": 7, "fullName": "…", "email": "…", "avatar": null,
  "firstJoinedAt": "…", "lastLeftAt": "…", "totalSeconds": 3400, "joinCount": 2 }

// MeetingJoinRequestResponseDto
{ "userId": 9, "fullName": "…", "avatar": null, "status": "PENDING", "requestedAt": "…" }

// MeetingInviteeResponseDto
{ "userId": 9, "fullName": "…", "avatar": null, "email": "…", "role": "INVITEE" }   // role: CO_HOST|INVITEE

// MeetingMessageResponseDto
{ "id": 100, "sessionId": 44, "userId": 7, "fullName": "…", "avatar": null,
  "content": "…", "createdAt": "…" }

// MeetingRecordingResponseDto
{ "id": 5, "meetingId": 12, "meetingCode": "…", "meetingTitle": "…", "sessionId": 44,
  "status": "READY", "startedById": 3, "startedByName": "…", "startedAt": "…", "endedAt": "…",
  "durationSeconds": 1800, "sizeBytes": 123456789, "hasAudio": true, "createdAt": "…" }

// PlaybackUrlResponseDto
{ "url": "http://localhost:9000/meeting-recordings/…", "expiresAt": "…" }

// UserBriefResponseDto
{ "id": 9, "fullName": "…", "slug": "…", "avatar": null }

// MyGroupResponseDto = GroupResponseDto (id, name, slug, description, invitation, avatar,
//                      coverPhoto, isActive, groupTopicId, createdAt, updatedAt) + 2 trường:
{ "myRole": "TEACHER", "myStatus": "APPROVED" }                                    // null nếu không phải thành viên
```

**DTO của request:**
- `MeetingCreateDto`: `{ title?, description?, groupId?, scheduledStartAt?, scheduledEndAt?, accessType?, hostMustJoinFirst?, muteOnEntry?, inviteeIds?: number[] }`
- `MeetingUpdateDto` (mọi trường đều tuỳ chọn): `{ title, description, scheduledStartAt, scheduledEndAt, accessType, hostMustJoinFirst, muteOnEntry, allowScreenShare, allowChat, allowReactions, allowMicrophone, allowCamera }`
- `MeetingFindDto` (query string): `{ groupId?, scope?: ALL|UPCOMING|LIVE|PAST, keyword?, page, size }`

### 5.2 Danh sách endpoint
| Nhóm | Method và path | Ai được gọi | Body/Query → `data` | Task |
|---|---|---|---|---|
| Hỗ trợ | GET `/v1/groups/slug/{slug}` | USER | → MyGroupResponseDto | T02 |
| | GET `/v1/groups/my` | USER | → MyGroupResponseDto[] (chỉ nhóm APPROVED) | T02 |
| | GET `/v1/users/search?q=&limit=10` | USER | → UserBriefResponseDto[] | T02 |
| Meeting | POST `/v1/meetings` | USER (meeting nhóm thì phải là OWNER/TEACHER) | MeetingCreateDto → MeetingResponseDto (201) | T11 |
| | GET `/v1/meetings?groupId&scope&keyword&page&size` | USER | → `ResponseSpecification<MeetingResponseDto>` | T11 |
| | GET `/v1/meetings/{code}` | USER | → MeetingDetailResponseDto | T11 |
| | PATCH `/v1/meetings/{code}` | quyền host | MeetingUpdateDto → MeetingResponseDto | T11 (T15 thêm áp dụng ngay khi đang họp, T16 thêm gửi lại ICS) |
| | DELETE `/v1/meetings/{code}` | HOST | → null | T11 (T12 và T16 bổ sung) |
| Tham gia | POST `/v1/meetings/{code}/join` | USER | → MeetingJoinResponseDto | T12 |
| | POST `/v1/meetings/{code}/end` | quyền host | → null | T12 |
| Điểm danh | GET `/v1/meetings/{code}/sessions` | quyền host | → MeetingSessionResponseDto[] | T13 |
| | GET `/v1/meeting-sessions?groupId&page&size` | thành viên APPROVED của nhóm | → `ResponseSpecification<MeetingSessionResponseDto>` | T13 |
| | GET `/v1/meetings/{code}/sessions/{sessionId}/attendance` | quyền host | → MeetingAttendanceResponseDto[] | T13 |
| | GET `/v1/meetings/{code}/sessions/{sessionId}/attendance/export` | quyền host | → file CSV | T13 |
| Webhook | POST `/v1/livekit/webhook` | `@PublicApi` + kiểm tra chữ ký | body do LiveKit gửi | T13 |
| Phòng chờ | POST `/v1/meetings/{code}/join-requests` | USER | → MeetingJoinRequestResponseDto | T14 |
| | GET `/v1/meetings/{code}/join-requests/me` | USER | → MeetingJoinRequestResponseDto hoặc null | T14 |
| | DELETE `/v1/meetings/{code}/join-requests/me` | USER | → null | T14 |
| | GET `/v1/meetings/{code}/join-requests` | quyền host | → MeetingJoinRequestResponseDto[] (PENDING) | T14 |
| | POST `/v1/meetings/{code}/join-requests/{userId}/approve`, `…/deny` | quyền host | → MeetingJoinRequestResponseDto | T14 |
| | POST `/v1/meetings/{code}/join-requests/approve-all` | quyền host | → MeetingJoinRequestResponseDto[] | T14 |
| Host | POST `/v1/meetings/{code}/participants/{userId}/mute` | quyền host | `{ source }` → null | T15 |
| | POST `/v1/meetings/{code}/mute-all` | quyền host | → null | T15 |
| | POST `/v1/meetings/{code}/participants/{userId}/remove` | quyền host | → null | T15 |
| | PUT và DELETE `/v1/meetings/{code}/co-hosts/{userId}` | HOST | → null | T15 |
| | POST `/v1/meetings/{code}/hand` | người trong phòng | `{ raised }` → null | T15 |
| | POST `/v1/meetings/{code}/participants/{userId}/lower-hand` | quyền host | → null | T15 |
| | POST `/v1/meetings/{code}/lower-all-hands` | quyền host | → null | T15 |
| Mời/gọi | POST `/v1/meetings/{code}/invitations` | quyền host | `{ userIds?, emails? }` → MeetingInviteeResponseDto[] | T16 |
| | GET `/v1/meetings/{code}/invitees` | quyền host | → MeetingInviteeResponseDto[] | T16 |
| | DELETE `/v1/meetings/{code}/invitees/{userId}` | quyền host | → null | T16 |
| | POST `/v1/meetings/instant-call` | USER | `{ userIds, title? }` → MeetingResponseDto | T16 |
| | POST `/v1/meetings/{code}/ring` | người trong phòng | `{ userIds }` → null | T16 |
| | POST `/v1/meetings/{code}/ring/cancel` | người gọi | `{ userIds? }` → null | T16 |
| | POST `/v1/meetings/{code}/ring/decline` | người được gọi | → null | T16 |
| Chat | GET `/v1/meetings/{code}/messages?limit=200` | người trong phòng | → MeetingMessageResponseDto[] | T17 |
| | POST `/v1/meetings/{code}/messages` | người trong phòng | `{ content }` → MeetingMessageResponseDto | T17 |
| | DELETE `/v1/meetings/{code}/messages/{id}` | tác giả hoặc quyền host | → null | T17 |
| Ghi hình | POST `/v1/meetings/{code}/recordings` | quyền host | → MeetingRecordingResponseDto | T30 |
| | POST `/v1/meetings/{code}/recordings/stop` | quyền host | → MeetingRecordingResponseDto | T30 |
| | GET `/v1/meetings/{code}/recordings?sessionId=` | người được xem (§2.9) | → MeetingRecordingResponseDto[] | T30 |
| | GET `/v1/meeting-recordings/{id}/playback-url?download=false` | người được xem | → PlaybackUrlResponseDto | T30 |
| | DELETE `/v1/meeting-recordings/{id}` | quyền host | → null | T30 |
| Phụ đề | POST `/v1/meetings/{code}/captions` | người trong phòng bật được; chỉ quyền host tắt được | `{ enabled }` → null | T51 |
| | POST `/v1/meetings/{code}/transcript/start`, `…/stop` | quyền host | → null | T51 |
| | POST `/v1/meetings/{code}/transcript-segments` | người trong phòng | `{ segments: [{ text, lang, spokenAt }] }` → null | T51 |
| | GET `/v1/meetings/{code}/sessions/{sessionId}/transcript`, `…/transcript/export` | người đã tham dự hoặc quyền host | → danh sách đoạn / file .txt | T51 |
| AI | POST `/v1/meetings/{code}/notes/enable` | quyền host | → null | T52 |
| | GET và POST `/v1/meetings/{code}/sessions/{sessionId}/notes` | người đã tham dự / quyền host | → MeetingNotesResponseDto | T52 |
| Hoạt động | `/v1/meetings/{code}/polls…`, `/questions…` | xem T53 | | T53 |
| | `/v1/meetings/{code}/breakouts…` | xem T54 | | T54 |
| Khách | `/v1/meetings/{code}/guest-requests…` | xem T56 | | T56 |

---

## 6. REST API admin
Mọi endpoint dùng `@Auth(value = {ACCOUNT}, permissions = …)` (task T40).

| Method và path | Quyền | Ghi chú |
|---|---|---|
| GET `/v1/admin/meetings` | PERM_VIEW_MEETINGS | `AdminMeetingFindDto{keyword, groupId, hostName, live, from, to}` + phân trang → `ResponseSpecification<AdminMeetingResponseDto>` |
| GET `/v1/admin/meetings/stats` | PERM_VIEW_MEETINGS | → `MeetingStatsResponseDto` |
| GET `/v1/admin/meetings/{id}` | PERM_VIEW_MEETINGS | → `AdminMeetingDetailResponseDto` (gồm meeting, sessions, invitees) |
| GET `/v1/admin/meetings/{id}/sessions/{sessionId}/attendance` (+ `/export`) | PERM_VIEW_MEETINGS | |
| GET `/v1/admin/meetings/{id}/sessions/{sessionId}/messages` | PERM_VIEW_MEETINGS | Chỉ khi đã làm T17 |
| POST `/v1/admin/meetings/{id}/end` | PERM_EDIT_MEETINGS | |
| DELETE `/v1/admin/meetings/{id}` | PERM_DELETE_MEETINGS | |
| GET `/v1/admin/meeting-recordings` | PERM_VIEW_RECORDINGS | `AdminMeetingRecordingFindDto{meetingCode, status, from, to}` + phân trang |
| GET `/v1/admin/meeting-recordings/{id}/playback-url?download=` | PERM_VIEW_RECORDINGS | |
| DELETE `/v1/admin/meeting-recordings/{id}` | PERM_DELETE_RECORDINGS | |

---

## 7. Mã lỗi
Mã lỗi nằm ở `errors[0]`.

| Mã | HTTP | Ý nghĩa |
|---|---|---|
| `ASK_TO_JOIN` | 403 | Phải gửi yêu cầu tham gia |
| `WAIT_FOR_HOST` | 403 | Đang chờ người tổ chức bắt đầu |
| `ACCESS_DENIED` | 403 | Không được phép vào |
| `NOT_HOST` | 403 | Cần quyền host |
| `NOT_GROUP_MANAGER` | 403 | Cần là OWNER hoặc TEACHER của nhóm |
| `NOT_IN_MEETING` | 403 | Không phải người trong phòng |
| `CHAT_DISABLED` | 403 | Host đã tắt chat |
| `MEETING_NOT_LIVE` | 409 | Không có session đang chạy |
| `PARTICIPANT_NOT_IN_ROOM` | 409 | Người bị tác động không đang kết nối trong phòng |
| `ALREADY_RECORDING` / `NOT_RECORDING` / `RECORDING_NOT_READY` | 409 | Lỗi trạng thái ghi hình |
| `TOO_MANY_REQUESTS` | 429 | Gọi quá nhanh |
| `LIVEKIT_UNAVAILABLE` | 503 | Máy chủ họp đang lỗi |

---

## 8. Realtime: STOMP WebSocket

**Kết nối:**
- Endpoint `ws://localhost:8081/ws` (WebSocket thuần, không dùng SockJS). FE dùng `@stomp/stompjs`.
- Frame CONNECT gửi header `Authorization: Bearer <accessToken>`. Chỉ chấp nhận token USER.
- Principal name là `userId` dạng chuỗi.
- Client **chỉ được** subscribe `/user/queue/meetings`. Client không gửi gì lên qua STOMP.

**Gói tin chung (envelope):**
```json
{ "type": "MEETING_STARTED", "meetingCode": "abc-defg-hij", "data": { }, "sentAt": "2026-12-20T19:01:12" }
```

**Các loại sự kiện:**
| `type` | Gửi tới | `data` | Task |
|---|---|---|---|
| `MEETING_STARTED` | Người liên quan (§T10 `findAudienceUserIds`), trừ người bắt đầu | `{title, groupId, groupName, startedByName, sessionId}` | T14 |
| `MEETING_ENDED` | Người đang chờ duyệt | `{title}` | T14 |
| `JOIN_REQUEST_CREATED` | Người có quyền host | `{userId, fullName, avatar, requestedAt, guest: false, guestRequestId: null}` | T14 (khách thêm ở T56) |
| `JOIN_REQUEST_CANCELED` | Người có quyền host | `{userId}` | T14 |
| `JOIN_REQUEST_RESOLVED` | Người có quyền host | `{userId, status, resolvedByName}` | T14 |
| `JOIN_REQUEST_APPROVED` / `JOIN_REQUEST_DENIED` | Người đã gửi yêu cầu | `{}` | T14 |
| `MEETING_INVITED` | Người được mời | `{title, scheduledStartAt, invitedByName}` | T16 |
| `MEETING_REMINDER` | Host, co-host, invitee, thành viên nhóm | `{title, scheduledStartAt}` | T16 |
| `RING` | Người được gọi | `{callerId, callerName, callerAvatar, title}` | T16 |
| `RING_CANCELED` | Người được gọi | `{}` | T16 |
| `RING_DECLINED` | Người gọi | `{userId, fullName}` | T16 |
| `RECORDING_READY` | Người có quyền host | `{recordingId, sessionId, title, durationSeconds}` | T30 |
| `NOTES_READY` | Host | `{sessionId, title}` | T52 |
| `BREAKOUT_ASSIGNED` | Người được phân vào phòng nhỏ | `{breakoutId, name, endsAt}` | T54 |
| `BREAKOUT_CLOSED` | Mọi người trong session | `{returnInSeconds: 30}` | T54 |
| `BREAKOUT_HELP_REQUESTED` | Người có quyền host | `{breakoutId, breakoutName, userId, fullName}` | T54 |

---

## 9. LiveKit

### 9.1 Identity
- Người dùng: `user-{userId}`. Khách (T56): `guest-{guestRequestId}`.
- `name` của participant = `fullName`.

### 9.2 Metadata của participant
Là chuỗi JSON, **chỉ backend được ghi**:
```json
{ "userId": 3, "fullName": "Nguyễn Văn A", "avatar": null, "role": "HOST", "handRaisedAt": null, "guest": false }
```
`handRaisedAt` là epoch milliseconds hoặc null.

### 9.3 Grant trong token
- `roomJoin = true`
- `room = <livekit_room>`
- `canSubscribe = true`
- `canPublish = (danh sách source không rỗng)`
- `canPublishSources = […]` theo §2.7
- `canPublishData = true`
- `canUpdateOwnMetadata = false`
- TTL 10 phút
- Có `name` và `metadata` theo §9.2

### 9.4 Metadata của phòng
Là chuỗi JSON, chỉ backend ghi. FE đọc `room.metadata` qua composable `useRoomState` (T23):
```json
{
  "meetingId": 12, "code": "abc-defg-hij", "sessionId": 44, "title": "Toán 12A",
  "settings": { "accessType": "TRUSTED", "allowScreenShare": true, "allowChat": true, "allowReactions": true,
                "allowMicrophone": true, "allowCamera": true, "muteOnEntry": false },
  "recording": { "active": false, "recordingId": null, "startedByName": null },
  "captions": { "active": false },
  "transcript": { "active": false },
  "notes": { "active": false }
}
```

### 9.5 Data topic
| Topic | Chiều gửi | Payload |
|---|---|---|
| `chat` | server → cả phòng | `{"type":"MESSAGE_CREATED","data":<MeetingMessageResponseDto>}` hoặc `{"type":"MESSAGE_DELETED","data":{"id":1}}` |
| `reaction` | client → cả phòng (`reliable: false`) | `{"emoji":"👍","userId":3,"fullName":"…","sentAt":1734250000000}` |
| `caption` | client → cả phòng | `{"segmentId":"uuid","userId":3,"fullName":"…","text":"…","isFinal":false,"lang":"vi-VN","sentAt":…}` |
| `poll` / `qa` | server → cả phòng | `{"type":"POLL_UPDATED"\|"POLL_DELETED"\|"QUESTION_UPDATED"\|"QUESTION_DELETED","data":…}` |

### 9.6 Webhook backend cần xử lý
- `participant_joined`, `participant_left`, `room_started`, `room_finished` (T13)
- `egress_started`, `egress_updated`, `egress_ended` (T30)

### 9.7 Lý do ngắt kết nối FE phải xử lý
`DisconnectReason.CLIENT_INITIATED`, `PARTICIPANT_REMOVED`, `ROOM_DELETED`, `DUPLICATE_IDENTITY`.

---

## 10. Cấu hình và biến môi trường

### 10.1 Backend: thêm vào `application-dev.yaml`
Thêm dần theo từng task:
```yaml
livekit:                                             # T01
  url: ${LIVEKIT_URL:ws://localhost:7880}            # URL trình duyệt kết nối (prod: wss://…)
  api_url: ${LIVEKIT_API_URL:http://localhost:7880}  # URL backend gọi Server API
  api_key: ${LIVEKIT_API_KEY:devkey}
  api_secret: ${LIVEKIT_API_SECRET}

meeting:                                             # T01
  frontend_base_url: ${MEETING_FRONTEND_BASE_URL:http://localhost:5173}
  timezone: ${MEETING_TIMEZONE:Asia/Ho_Chi_Minh}
  max_participants: ${MEETING_MAX_PARTICIPANTS:100}
  empty_timeout_seconds: ${MEETING_EMPTY_TIMEOUT_SECONDS:300}
  departure_timeout_seconds: ${MEETING_DEPARTURE_TIMEOUT_SECONDS:120}
  recording_retention_days: ${RECORDING_RETENTION_DAYS:90}

cors:                                                # T01
  allowed_origins: ${CORS_ALLOWED_ORIGINS:http://localhost:5173,http://localhost:5174}

storage:                                             # T30
  s3:
    endpoint: ${S3_ENDPOINT:http://localhost:9000}         # backend và trình duyệt dùng
    egress_endpoint: ${S3_EGRESS_ENDPOINT:http://minio:9000} # container egress dùng
    region: ${S3_REGION:us-east-1}
    bucket: ${S3_BUCKET:meeting-recordings}
    access_key: ${S3_ACCESS_KEY:minioadmin}
    secret_key: ${S3_SECRET_KEY:minioadmin123}
    force_path_style: ${S3_FORCE_PATH_STYLE:true}
    auto_create_bucket: ${S3_AUTO_CREATE_BUCKET:true}

gemini:                                              # T52 (thay cho khối "geimini" đang viết sai)
  api_key: ${GEMINI_API_KEY:}
  model: ${GEMINI_MODEL:gemini-2.5-flash}
```

### 10.2 Frontend `edu-social-media-frontend/.env`
```
VITE_API_BASE_URL=http://localhost:8081
VITE_WS_URL=ws://localhost:8081/ws
```
Không có file `.env` thì FE dùng đúng hai giá trị này (`src/configs/index.ts`).

### 10.3 Docker dev
Nằm trong `edu-social-media/docker/meet/` (T00):
- LiveKit `7880` (HTTP/WS), `7881` (TCP), `7882/udp` (một cổng UDP cho mọi media, `rtc.udp_port`; không dùng dải `50000-50100` vì dải này nằm trong khoảng cổng tạm của macOS/Windows nên hay bị app khác chiếm)
- MinIO `9000` (API) và `9001` (console)
- API key `devkey`; secret đặt trong `livekit.yaml` (dev)

---

## 11. Frontend: route, thư mục, hàm API

### 11.1 Route
| Route | Mô tả |
|---|---|
| `/meet` | Trang chủ họp, là route con của `DefaultLayout` |
| `/meet/:code` | Trang họp toàn màn hình, là route riêng nằm ngoài `DefaultLayout` |
| `/meet?recordings={code}` | Mở sẵn hộp thoại bản ghi |
| `/login?redirect=/meet/…` | Đăng nhập xong thì quay lại |

Query string của `/meet/:code`:
- `instant=1`: vừa tạo họp tức thì
- `autojoin=1`: vào thẳng không qua màn hình chờ
- `ring=1,2`: sau khi vào thì gọi các user này. Chỉ gọi những người vừa được chọn trong app (T55); mở một link có sẵn `ring=` thì không gọi ai

### 11.2 Thư mục
```
src/apis/                    index.ts (http client) · auth.ts · meetings.ts · groups.ts · users.ts
src/interfaces/              auth.ts · meetings.ts · groups.ts · users.ts · realtime.ts
src/stores/modules/auth.ts   người dùng hiện tại
src/composables/             useAuth.ts · useRealtime.ts (useMeetingEvent, useReconnect…) · useStartCall.ts
src/utils/                   session.ts · realtime.ts · sound.ts · meetingCode.ts · meetingError.ts
src/components/app/          AppHeader.vue · AccountMenu.vue · MeetingNotifier.vue (đổ chuông, toast)
src/components/meet/         phần dùng ở nhiều trang: ScheduleMeetingDialog, MeetingLinkDialog,
                             MeetingRecordingsDialog, MeetingTranscriptDialog, MeetingNotesDialog,
                             AttendanceDialog, MeetingList, UserSelect, CallCard
src/views/meet/MeetView.vue      trang chủ họp (/meet)
src/views/meet/MeetingView.vue   trang họp (/meet/:code)
src/views/meet/components/       UserMeeting, GuestMeeting (máy trạng thái), PostCallScreen, MessageScreen
src/views/meet/composables/      useDeviceChoices, usePreviewTrack, useDevices, useCameraEffect
src/views/meet/lobby/            PreJoinScreen, AskingScreen, GuestForm, PreviewPanel, DeviceSelect
src/views/meet/room/             MeetingRoom.vue và
                                 controls/ (ControlBar), layouts/ (RoomLayout, TileGrid, ParticipantTile),
                                 panels/ (SidePanel, BottomSheet, PeoplePanel, ChatPanel…),
                                 overlays/ (InviteDialog, SettingsDialog, RoomBanners, FlyingReactions…),
                                 composables/ (useRoom, useRoomState, useParticipant, useMyRole, useMeetingUi…)
src/views/groups/GroupView.vue   trang nhóm; components/GroupMeetings.vue và GroupSessions.vue là tab "Họp"
```

### 11.3 Tên hàm trong `src/apis/meetings.ts`
Tên cố định, dùng lại ở mọi task. Trong code, mỗi hàm có thêm **hậu tố `Api`** theo quy ước của repo: `createMeeting` là `createMeetingApi`, `getMyGroups` là `getMyGroupsApi`. Hợp đồng và các task viết tên ngắn cho gọn.
- **Meeting:** `createMeeting(dto)`, `findMeetings(params)`, `getMeeting(code)`, `updateMeeting(code, dto)`, `deleteMeeting(code)`, `joinMeeting(code)`, `endMeeting(code)`
- **Session / điểm danh:** `getMeetingSessions(code)`, `findGroupSessions(groupId, params)`, `getAttendance(code, sessionId)`, `exportAttendance(code, sessionId)` (trả `File`, tên lấy từ `Content-Disposition`)
- **Phòng chờ:** `createJoinRequest(code)`, `getMyJoinRequest(code)`, `cancelJoinRequest(code)`, `getJoinRequests(code)`, `approveJoinRequest(code, userId)`, `denyJoinRequest(code, userId)`, `approveAllJoinRequests(code)`
- **Host:** `muteParticipant(code, userId, source?)`, `muteAll(code)`, `removeParticipant(code, userId)`, `addCoHost(code, userId)`, `removeCoHost(code, userId)`, `setHand(code, raised)`, `lowerHand(code, userId)`, `lowerAllHands(code)`
- **Mời / gọi:** `inviteToMeeting(code, {userIds?, emails?})`, `getInvitees(code)`, `removeInvitee(code, userId)`, `createInstantCall({userIds, title?})`, `ringUsers(code, userIds)`, `cancelRing(code, userIds?)`, `declineRing(code)`
- **Chat:** `getMeetingMessages(code)`, `sendMeetingMessage(code, content)`, `deleteMeetingMessage(code, id)`
- **Ghi hình:** `startRecording(code)`, `stopRecording(code)`, `getMeetingRecordings(code, sessionId?)`, `getRecordingPlaybackUrl(id, download?)`, `deleteRecording(id)`
- **Phụ đề / AI (T51–T52):** `setCaptions(code, enabled)`, `startTranscript(code)`, `stopTranscript(code)`, `sendTranscriptSegments(code, segments)`, `getTranscript(code, sessionId)`, `exportTranscript(code, sessionId)`, `enableNotes(code)`, `getNotes(code, sessionId)`, `generateNotes(code, sessionId)`

Các file API khác:
- `src/apis/groups.ts`: `getMyGroups()`, `getGroupBySlug(slug)`
- `src/apis/users.ts`: `searchUsers(q, limit?)`

### 11.4 Giao diện
- **Màn hình chờ và trang `/meet`:** nền sáng, chữ tối, nút chính dùng màu `primary` của app.
- **Phòng họp:** nền tối. Các màu dưới đây khai báo ở class `.meeting-room` trong `src/style.css`; trong component thì dùng tên màu (`bg-background`, `bg-secondary`, `text-foreground`…), không viết mã màu.

| Thành phần | Màu |
|---|---|
| Nền | `#202124` |
| Ô video và nút | `#3c4043` |
| Chữ | `#e8eaed` |
| Viền khi đang nói | `#8ab4f8` |
| Nút rời phòng | `#ea4335` |
| Bo góc ô video | 12px |

---

## 12. Định nghĩa "xong" và báo cáo (áp dụng cho mọi task)

**Điều kiện "xong":**
1. Build và test của mọi repo đã sửa đều xanh (§1). App chạy được thật.
2. Chỉ sửa trong phạm vi của task. Không đổi hành vi các tính năng cũ ngoài phần được yêu cầu.
3. Đúng tên theo hợp đồng. Biến môi trường mới có trong `.env.example` hoặc `.env.example` của FE.
4. Nếu chữ ký SDK (LiveKit, AWS, Gemini…) khác với mô tả trong task, điều chỉnh theo SDK thật nhưng giữ nguyên hành vi.

**Báo cáo cuối task**, gồm:
- (a) tóm tắt đã làm
- (b) danh sách file tạo và file sửa
- (c) cách chạy thử từng bước
- (d) chỗ nào lệch hợp đồng và lý do
- (e) việc còn dở hoặc TODO
