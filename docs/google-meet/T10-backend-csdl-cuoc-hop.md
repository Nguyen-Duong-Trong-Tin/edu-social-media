# T10 · Backend: CSDL, entity, enum và util phân quyền cuộc họp

> **Repo:** `edu-social-media` · **Cần xong trước:** T01 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.1, §2 (toàn bộ), §3.1, §4.

## Mục tiêu
Dựng nền dữ liệu cho tính năng họp và "bộ não" phân quyền (vai trò, người tin cậy, joinMode, quyền publish). Task này **chưa có controller**.

## Việc cần làm

### 1. Migration
- Tạo `src/main/resources/db/migration/V7__create_meetings.sql`, nội dung **đúng như §3.1**.
- Nếu V7 đã tồn tại thì dùng số kế tiếp và ghi lại trong báo cáo.

### 2. Cập nhật `sql.txt`
- Thêm 5 quyền mới vào khối `INSERT INTO permissions`. Khối này đã có `ON CONFLICT (code) DO NOTHING`.
- Thêm 2 dòng sidebar (`/meetings`, `/meeting-recordings`) vào khối `INSERT INTO setting_sidebar_links`.
- Thêm `ON CONFLICT (path) DO NOTHING` vào cuối khối sidebar đó, vì trên DB rỗng Flyway V7 sẽ chèn các dòng này trước.

### 3. `contants/PermissionCode`
Thêm các mã:
- `VIEW_MEETINGS = "PERM_VIEW_MEETINGS"`
- `EDIT_MEETINGS`
- `DELETE_MEETINGS`
- `VIEW_RECORDINGS`
- `DELETE_RECORDINGS`

### 4. Enum
Tạo các enum trong §4, **trừ** `MeetingRecordingStatusEnum` (để T30 làm).

### 5. Entity
Tạo 5 entity, mỗi field khớp đúng cột trong §3.1:
- `MeetingEntity` (bảng `meetings`)
  - quan hệ `group` (nullable) và `host`
  - các field Boolean có giá trị mặc định khai báo `@Builder.Default` cho khớp DB
- `MeetingParticipantEntity`
- `MeetingSessionEntity`
- `MeetingAttendanceEntity`
- `MeetingAdmissionEntity` (field `requestCount` mặc định 0)

### 6. Repository
| Repository | Method cần có |
|---|---|
| `MeetingRepository` (+ `JpaSpecificationExecutor`, + custom `MeetingRepositoryCustom`) | `findByCodeAndIsDeletedFalse`, `findByIdAndIsDeletedFalse`, `existsByCode` |
| `MeetingParticipantRepository` | `findByMeetingIdAndUserId`, `findAllByMeetingId`, `findAllByMeetingIdAndRole`, `existsByMeetingIdAndUserIdAndRoleIn` |
| `MeetingSessionRepository` | `findFirstByMeetingIdAndEndedAtIsNull`, `findByLivekitRoom`, `findAllByEndedAtIsNull`, `findAllByMeetingIdOrderByStartedAtDesc` |
| `MeetingAttendanceRepository` | `findByParticipantSid`, `findAllBySessionId`, `findAllBySessionIdAndLeftAtIsNull`, `existsBySessionIdAndUserId` |
| `MeetingAdmissionRepository` | `findBySessionIdAndUserId`, `findAllBySessionIdAndStatus` |
| `GroupMemberRepository` (bổ sung) | Lấy danh sách `groupId` các nhóm user là thành viên APPROVED; lấy danh sách `userId` thành viên APPROVED của 1 nhóm; lấy danh sách `userId` OWNER/TEACHER APPROVED của 1 nhóm |

### 7. `utils/MeetingCodeUtil` (component)
- `String generateUniqueCode()`: dùng `SecureRandom`, đúng regex §2.2. Nếu `existsByCode` thì sinh lại, tối đa 5 lần; vẫn trùng thì ném lỗi.
- `boolean isValid(String code)`.
- `String randomRoomSuffix()`: 6 ký tự `[a-z0-9]`.

### 8. `utils/MeetingAccessUtil` (component)
| Method | Yêu cầu |
|---|---|
| `MeetingRoleEnum resolveRole(MeetingEntity m, Long userId)` | Theo §2.3 |
| `boolean hasHostRights(MeetingEntity m, Long userId)` | |
| `boolean isTrusted(MeetingEntity m, Long userId)` | Theo §2.4 |
| `MeetingJoinModeEnum resolveJoinMode(MeetingEntity m, Long userId, MeetingSessionEntity activeSessionOrNull)` | **Đúng thứ tự** §2.6. Admission đọc từ `MeetingAdmissionRepository` |
| `List<Long> findHostUserIds(MeetingEntity m)` | Host, co-host (participant), và OWNER/TEACHER APPROVED của nhóm. Bỏ trùng |
| `List<Long> findAudienceUserIds(MeetingEntity m)` | Meeting nhóm: thành viên APPROVED. Meeting cá nhân: invitee, co-host và host |
| `List<String> publishSources(MeetingEntity m, MeetingRoleEnum role)` | Theo §2.7. Chuỗi source dùng đúng tên LiveKit: `camera`, `microphone`, `screen_share`, `screen_share_audio` |

### 9. Test
- **`MeetingAccessUtilTest`** (Mockito), phủ các trường hợp:
  - Vai trò người gọi: host, co-host (từ participant), teacher của nhóm, member của nhóm, invitee, người lạ.
  - `accessType`: `OPEN`, `TRUSTED`, `RESTRICTED`.
  - Có hoặc không có session đang chạy.
  - `hostMustJoinFirst` bật hoặc tắt.
  - Admission: `ADMITTED`, `REMOVED`, `DENIED`, `request_count = 3`.
  - Ít nhất 15 case.
- **`MeetingCodeUtilTest`**: đúng định dạng, đúng logic thử lại khi trùng.

## Kiểm tra
- Chạy app với DB dev: Flyway chạy V7 và `ddl-auto: validate` qua.
- `./mvnw test` xanh.
- Admin có thêm 2 dòng sidebar. Cần đăng nhập bằng tài khoản có quyền mới thấy; Super Admin đã được cấp sẵn.

## Không làm trong task này
Chưa có controller, chưa có API.

Báo cáo theo §12.
