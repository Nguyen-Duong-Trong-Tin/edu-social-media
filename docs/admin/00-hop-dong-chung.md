# 00 · HỢP ĐỒNG CHUNG – Làm lại trang quản trị

> **Dán file này cho AI trước mỗi task A0x**, hoặc bảo AI đọc `edu-social-media/docs/admin/00-hop-dong-chung.md`.
> Tên bảng, cột, enum, API, DTO, quyền phải **đúng như file này**. Thêm thứ chưa có thì ghi rõ trong báo cáo cuối (§9).
> Quy ước code của 3 repo: xem §1 của `edu-social-media/docs/google-meet/00-hop-dong-chung.md`.

---

## 0. Hiện trạng và mục tiêu

### 0.1 Vấn đề hiện tại (đã đối chiếu với code)
| Vấn đề | Chi tiết |
|---|---|
| Menu dài, chia theo bảng DB | 15 mục ngang hàng. Muốn xử lý một nhóm phải mở 5 trang: Groups, Group articles, Group tasks, Submissions, Chat rooms |
| Thiếu thao tác cơ bản | Không khoá được người dùng (`UserUpdateDto` chỉ có `fullName`, `bio`), không đặt lại được mật khẩu, không có màn hình quản lý thành viên nhóm dù API đã có |
| **"Ẩn" không có tác dụng** | Admin đặt `isActive = false` cho bài viết hoặc nhóm, nhưng API phía người dùng không kiểm tra cờ này |
| Số liệu giả | Dashboard có `+12.5%`, `+4.2%`, `+8.1%` và 2 biểu đồ viết cứng. Tổng số lấy bằng mẹo `size=1` rồi đọc `totalPages` |
| Nút không chạy | Ô tìm kiếm trên header, chuông, nút Sửa/Xoá ở "Recent Users". "My Profile" mở `/accounts`, "Settings" mở `/` |
| Chức năng không nên có | Tạo hoặc sửa tin nhắn **dưới tên người khác**, tạo bài nộp hộ học viên, tạo/xoá mã quyền (mã nằm trong code nên tạo thêm cũng không có tác dụng), sửa menu bằng tay |
| Ô chọn bị cắt | Các ô chọn người/nhóm chỉ tải 100 dòng đầu; quá 100 là không chọn được |
| Phiên đăng nhập | Token chỉ được làm mới khi chuyển trang; đang đứng yên mà hết hạn thì API lỗi 401. Địa chỉ API viết cứng `localhost:8081` |
| Không truy vết | Không biết admin nào đã khoá hay xoá gì. Xoá nhầm không lấy lại được từ giao diện |

### 0.2 Nguyên tắc "đủ chức năng nhưng đơn giản"
1. **Menu tối đa 7 mục**, chia theo việc cần làm, không theo bảng DB.
2. **Mọi danh sách dùng chung một khuôn**: ô tìm, bộ lọc, bảng, phân trang, chọn nhiều dòng.
3. **Mọi thứ về một đối tượng nằm trong trang chi tiết của nó**, chia tab.
4. Mỗi dòng hiện **tối đa 1 nút chính**; thao tác còn lại nằm trong menu `⋯`.
5. Thao tác nguy hiểm phải **hỏi xác nhận, nói rõ hậu quả**, và cho hoàn tác nếu được.
6. Không có quyền thì **không thấy** nút hoặc mục đó. Backend vẫn luôn là nơi kiểm tra quyền.
7. Giao diện **tiếng Việt**, câu chữ ngắn, không dùng thuật ngữ kỹ thuật.

### 0.3 Menu mới
| Mục | Route | Bên trong | Hiện khi có một trong các quyền |
|---|---|---|---|
| Tổng quan | `/` | Việc cần xử lý, số liệu, biểu đồ | luôn hiện |
| Người dùng | `/users`, `/users/:id` | Danh sách; chi tiết có tab | `VIEW_USERS` |
| Nhóm học | `/groups`, `/groups/:id` | Tab: Nhóm, Chủ đề. Chi tiết: Thành viên, Bài viết, Bài tập, Cuộc họp, Phòng chat | `VIEW_GROUPS` |
| Bài viết | `/posts` | Tab: Cá nhân, Trong nhóm | `VIEW_POSTS`, `VIEW_GROUPS` |
| Cuộc họp | `/meetings`, `/meetings/:id` | Tab: Cuộc họp, Bản ghi | `VIEW_MEETINGS`, `VIEW_RECORDINGS` |
| Báo cáo | `/reports` | Hàng chờ xử lý, có số trên menu | `VIEW_ABUSE_REPORTS` |
| Hệ thống | `/system` | Tab: Quản trị viên, Vai trò, Nhật ký, Thùng rác, Thông báo chung | có quyền ở ít nhất 1 tab |

Menu viết trong code (`src/configs/menu.ts`), **không đọc từ `setting_sidebar_links` nữa**. Bảng và API cũ giữ nguyên, chỉ ngừng dùng.

**Chuyển hướng route cũ:** `/accounts`, `/roles…`, `/settings` → `/system`; `/group-topics` → `/groups?tab=topics`; `/group-articles`, `/user-articles` → `/posts`; `/group-tasks`, `/group-task-submissions`, `/chat-rooms`, `/chat-messages` → `/groups`; `/meeting-recordings` → `/meetings?tab=recordings`.

---

## 1. Quy tắc nghiệp vụ

| # | Quy tắc |
|---|---|
| Q1 | **Khoá người dùng** = `users.is_active = false`, kèm lý do (bắt buộc) và thời hạn (`null` = tới khi mở). Khoá xong gọi `TokenVersionUtil.revokeTokens` để đăng xuất mọi thiết bị. Mở khoá thì xoá các cột khoá. |
| Q2 | Khoá có thời hạn: job chạy mỗi 5 phút để tự mở. Khi đăng nhập cũng kiểm tra, quá hạn thì mở luôn. |
| Q3 | Người bị khoá đăng nhập **đúng mật khẩu** nhận 403 `USER_LOCKED` kèm lý do và thời hạn. Sai mật khẩu thì vẫn trả lỗi chung như cũ, **không để lộ** là tài khoản bị khoá. |
| Q4 | **Đặt lại mật khẩu**: backend sinh mật khẩu tạm 12 ký tự bằng `SecureRandom`, trả về **đúng một lần**, thu hồi mọi token. Không ghi mật khẩu vào log hay nhật ký. |
| Q5 | Với quản trị viên (`accounts`): không tự khoá, tự xoá hoặc đổi vai trò của mình; không tác động lên người có quyền mà mình không có. Dùng lại `hasAllPermissionsOf` trong `AdminAccountServiceImpl`. |
| Q6 | **Ẩn nội dung** = `is_active = false`. API phía người dùng **phải** lọc: bài viết ẩn chỉ chủ bài thấy; nhóm ẩn thì thành viên không mở được nhóm, bài viết và bài tập bên trong. |
| Q7 | **Xoá là xoá mềm.** Admin xoá thì ghi thêm `deleted_at`, `deleted_by_account_id`. **Thùng rác** chỉ hiện thứ **do admin xoá**; thứ người dùng tự xoá thì không hiện và không khôi phục được. |
| Q8 | **Nhật ký**: mọi thao tác ghi của admin tạo đúng một dòng, **trong cùng transaction**. Chỉ thêm, không có API sửa hoặc xoá nhật ký. |
| Q9 | Báo cáo gom **theo đối tượng**: 5 người báo cáo cùng một bài là 1 dòng trong hàng chờ. Xử lý một lần sẽ đóng cả 5. |
| Q10 | Một người chỉ có 1 báo cáo đang mở cho mỗi đối tượng. Tối đa 20 báo cáo/giờ (`SlidingWindowLimiter`). Không tự báo cáo mình. **Không bao giờ** cho người bị báo cáo biết ai đã báo cáo. |
| Q11 | **Tin nhắn riêng tư:** admin chỉ xem tin nhắn của phòng loại `GROUP`; không xem phòng `FRIEND`. Bỏ quyền tạo và sửa tin nhắn thay người khác. |
| Q12 | Thao tác hàng loạt: tối đa 100 dòng, xử lý từng dòng, trả về dòng nào lỗi và vì sao. |
| Q13 | Mỗi nhóm luôn còn ít nhất 1 OWNER. Xoá hoặc hạ quyền OWNER cuối cùng → 409 `LAST_OWNER`. |

---

## 2. Cơ sở dữ liệu
Version = số lớn nhất đang có + 1 (hiện tại là **V17**).

### 2.1 `V{n}__admin_foundation.sql` (A01)
```sql
ALTER TABLE users
    ADD COLUMN locked_reason varchar(500),
    ADD COLUMN locked_at timestamp(6),
    ADD COLUMN locked_until timestamp(6),               -- NULL = tới khi admin mở
    ADD COLUMN locked_by_account_id bigint REFERENCES accounts (id);
CREATE INDEX idx_users_locked_until ON users (locked_until) WHERE locked_until IS NOT NULL;

-- Lặp lại 2 cột này cho: users, groups, user_articles, group_articles, group_tasks
ALTER TABLE users
    ADD COLUMN deleted_at timestamp(6),
    ADD COLUMN deleted_by_account_id bigint REFERENCES accounts (id);

-- Từ nay is_active được dùng để lọc, nên không để NULL (lặp lại cho 5 bảng trên)
UPDATE users SET is_active = true WHERE is_active IS NULL;

CREATE TABLE admin_audit_logs (
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    account_id bigint REFERENCES accounts (id),         -- NULL = hệ thống tự làm
    account_name varchar(100) NOT NULL,                 -- chụp lại tên lúc thao tác
    action varchar(50) NOT NULL,
    target_type varchar(30) NOT NULL,
    target_id bigint,
    target_label varchar(255),
    detail text,                                        -- lý do, thay đổi; không chứa mật khẩu/token
    ip varchar(64),
    created_at timestamp(6) NOT NULL,
    updated_at timestamp(6)
);
CREATE INDEX idx_admin_audit_logs_created ON admin_audit_logs (created_at DESC);
CREATE INDEX idx_admin_audit_logs_target ON admin_audit_logs (target_type, target_id, created_at DESC);
CREATE INDEX idx_admin_audit_logs_account ON admin_audit_logs (account_id, created_at DESC);
```

### 2.2 `V{n}__create_abuse_reports.sql` (A04)
```sql
CREATE TABLE abuse_reports (
    id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    reporter_id bigint NOT NULL REFERENCES users (id),
    target_type varchar(30) NOT NULL CHECK (target_type IN ('USER', 'USER_ARTICLE', 'GROUP', 'GROUP_ARTICLE')),
    target_id bigint NOT NULL,
    reason varchar(30) NOT NULL CHECK (reason IN ('SPAM', 'HARASSMENT', 'VIOLENCE', 'SEXUAL_CONTENT', 'FAKE_ACCOUNT', 'OTHER')),
    note varchar(500),
    status varchar(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    resolution varchar(30),
    handled_by_account_id bigint REFERENCES accounts (id),
    handled_at timestamp(6),
    created_at timestamp(6),
    updated_at timestamp(6)
);
CREATE UNIQUE INDEX uk_abuse_reports_open ON abuse_reports (reporter_id, target_type, target_id) WHERE status = 'OPEN';
CREATE INDEX idx_abuse_reports_queue ON abuse_reports (status, target_type, target_id);
```

### 2.3 `V{n}__create_announcements.sql` (A12)
`announcements(id, title varchar(150) NOT NULL, content varchar(1000) NOT NULL, level CHECK IN ('INFO','WARNING'), starts_at NOT NULL, ends_at, is_active boolean NOT NULL DEFAULT true, created_by_account_id FK accounts, created_at, updated_at)`

### 2.4 Quyền mới
| Mã | Nhóm | Thêm ở |
|---|---|---|
| `PERM_LOCK_USERS` | User Management | A01 |
| `PERM_VIEW_AUDIT_LOGS`, `PERM_RESTORE_DATA` | System Settings | A01 |
| `PERM_EXPORT_DATA` (đã có trong `sql.txt`, chưa có trong migration) | Analytics | A01 |
| `PERM_VIEW_ABUSE_REPORTS`, `PERM_HANDLE_ABUSE_REPORTS` | Moderation | A04 |
| `PERM_MANAGE_ANNOUNCEMENTS` | System Settings | A12 |

Mỗi quyền: thêm vào migration (`ON CONFLICT DO NOTHING`), cấp cho `Super Admin`, thêm vào `PermissionCode`, `sql.txt`, và `utils/permission.ts` của admin.

---

## 3. Enum
- `AuditActionEnum { CREATE, UPDATE, DELETE, RESTORE, HIDE, SHOW, LOCK, UNLOCK, RESET_PASSWORD, FORCE_LOGOUT, CHANGE_ROLE, CHANGE_PERMISSIONS, EXPORT, HANDLE_REPORT, END_MEETING }`
- `AuditTargetEnum { USER, ACCOUNT, ROLE, GROUP, GROUP_TOPIC, GROUP_MEMBER, GROUP_ARTICLE, GROUP_TASK, GROUP_TASK_SUBMISSION, USER_ARTICLE, CHAT_ROOM, CHAT_MESSAGE, MEETING, MEETING_RECORDING, ANNOUNCEMENT }`
- `ReportTargetEnum`, `ReportReasonEnum`, `ReportStatusEnum`: đúng các giá trị ở §2.2.
- `ReportActionEnum { DISMISS, HIDE_CONTENT, DELETE_CONTENT, LOCK_USER }`
- `TrashTypeEnum { USER, GROUP, USER_ARTICLE, GROUP_ARTICLE, GROUP_TASK }`

---

## 4. API

### 4.1 Thay đổi chung (A01)
- `ResponseSpecification` thêm `totalItems` (long). Chỉ thêm trường nên FE cũ không bị ảnh hưởng. Mọi nơi đang tạo đối tượng này phải điền giá trị.
- Body thao tác hàng loạt: `{ ids: number[], action, reason? }` → `{ succeeded: number, failed: [{ id, error }] }`.

### 4.2 Endpoint admin
Base `/v1/admin`, dùng `@Auth(value = {ACCOUNT}, permissions = …)`.

| Method và path | Quyền | Ghi chú | Task |
|---|---|---|---|
| GET `/audit-logs?accountId&action&targetType&targetId&from&to` | VIEW_AUDIT_LOGS | Mới nhất trước | A01 |
| GET `/users` | VIEW_USERS | Thêm lọc `keyword` (tên hoặc email), `createdFrom`, `createdTo` | A02 |
| GET `/users/{id}/summary` | VIEW_USERS | `UserSummaryDto` | A02 |
| GET `/users/{id}/groups` | VIEW_USERS | Nhóm và vai trò, phân trang | A02 |
| POST `/users/{id}/lock` | LOCK_USERS | `{ reason, days?: 1\|7\|30\|null }` | A02 |
| POST `/users/{id}/unlock`, `/users/{id}/force-logout` | LOCK_USERS | | A02 |
| POST `/users/{id}/reset-password` | EDIT_USERS | → `{ temporaryPassword }` | A02 |
| POST `/users/bulk` | LOCK_USERS; riêng DELETE cần DELETE_USERS | `LOCK \| UNLOCK \| DELETE` | A02 |
| GET `/users/export` | EXPORT_DATA + VIEW_USERS | CSV theo bộ lọc hiện tại, tối đa 10.000 dòng | A02 |
| POST `/accounts/{id}/lock`, `/unlock`, `/reset-password` | EDIT_ACCOUNTS | Theo Q4, Q5 | A02 |
| PATCH `/auth/profile`, POST `/auth/change-password` | chỉ cần đăng nhập | `{ fullName }` / `{ currentPassword, newPassword }` | A02 |
| POST `/user-articles/bulk` | EDIT_POST; DELETE cần DELETE_POST | `HIDE \| SHOW \| DELETE` | A03 |
| POST `/group-articles/bulk` | EDIT_GROUPS; DELETE cần DELETE_GROUPS | như trên | A03 |
| GET `/groups/{id}/summary` | VIEW_GROUPS | Số thành viên, chờ duyệt, bài viết, bài tập, cuộc họp | A03 |
| POST `/groups/{groupId}/members/{userId}/approve` | EDIT_GROUPS | PENDING → APPROVED | A03 |
| GET `/trash?type=&keyword=` | RESTORE_DATA | `{ type, id, label, deletedAt, deletedByName }` | A03 |
| POST `/trash/{type}/{id}/restore` | RESTORE_DATA | | A03 |
| GET `/reports?status&targetType` | VIEW_ABUSE_REPORTS | Gom theo đối tượng (Q9) | A04 |
| GET `/reports/open-count` | VIEW_ABUSE_REPORTS | `{ count }` | A04 |
| GET `/reports/{targetType}/{targetId}` | VIEW_ABUSE_REPORTS | Nội dung bị báo cáo và từng báo cáo | A04 |
| POST `/reports/{targetType}/{targetId}/handle` | HANDLE_ABUSE_REPORTS + quyền của hành động | `{ action, lockDays?, note? }` | A04 |
| GET `/overview?days=7\|30\|90` | chỉ cần đăng nhập | Phần nào không có quyền thì trả `null` | A05 |
| GET `/search?q=` | chỉ cần đăng nhập | Mỗi loại tối đa 5 kết quả, lọc theo quyền | A05 |
| CRUD `/announcements` | MANAGE_ANNOUNCEMENTS | | A12 |

**Gỡ bỏ (A03):** `POST` và `PATCH` của `/chat-messages`; `POST` của `/group-task-submissions`; `POST`, `PATCH`, `DELETE` của `/permissions`. Gỡ cả bản tương ứng dành cho ACCOUNT ở `ClientChatMessageController`.

### 4.3 Endpoint người dùng (`@Auth({USER})`)
| Method và path | Ghi chú | Task |
|---|---|---|
| POST `/v1/users/me/change-password` | `{ currentPassword, newPassword }` | A02 |
| POST `/v1/reports` | `{ targetType, targetId, reason, note? }` → 201 | A04 |
| GET `/v1/announcements/active` | | A12 |

### 4.4 DTO chính
```jsonc
// AdminUserResponseDto: thêm
{ "lockedReason": null, "lockedAt": null, "lockedUntil": null }

// UserSummaryDto
{ "friendCount": 12, "groupCount": 3, "articleCount": 20, "submissionCount": 8,
  "hostedMeetingCount": 2, "openReportCount": 1 }

// ReportQueueItemDto
{ "targetType": "USER_ARTICLE", "targetId": 5, "targetLabel": "Nội dung bài viết…",
  "owner": { "id": 9, "fullName": "…", "slug": "…", "avatar": null },
  "reportCount": 5, "topReason": "SPAM", "firstReportedAt": "…", "lastReportedAt": "…",
  "status": "OPEN", "targetExists": true }

// OverviewDto: "change" là % so với kỳ liền trước; null nếu kỳ trước bằng 0
{ "totals": { "users": { "total": 1200, "new": 80, "change": 12.5 }, "groups": {…}, "articles": {…}, "meetings": {…} },
  "todo": { "openReports": 3, "pendingMembers": 7, "expiringLocks": 1 },
  "daily": [ { "date": "2026-12-01", "users": 5, "articles": 9, "meetings": 2 } ] }
```

---

## 5. Mã lỗi (`errors[0]`)
| Mã | HTTP |
|---|---|
| `USER_LOCKED` (kèm `errors[1]` = lý do, `errors[2]` = thời hạn ISO hoặc rỗng) | 403 |
| `CANNOT_TARGET_SELF`, `HIGHER_PRIVILEGE` | 403 |
| `WRONG_CURRENT_PASSWORD`, `WEAK_PASSWORD` (dưới 8 ký tự) | 400 |
| `ALREADY_LOCKED`, `NOT_LOCKED`, `LAST_OWNER`, `ALREADY_REPORTED`, `REPORT_ALREADY_HANDLED`, `ACTION_NOT_ALLOWED_FOR_TARGET` | 409 |
| `TOO_MANY_REQUESTS` | 429 |

---

## 6. Khuôn giao diện admin (A06 dựng, các task sau dùng lại)

| Component | Vai trò |
|---|---|
| `PageHeader` | Tiêu đề, mô tả một dòng, chỗ đặt nút chính |
| `DataTable` | Cột khai báo bằng mảng; ô tìm (debounce 300ms), bộ lọc, sắp xếp, phân trang, "Tổng N", chọn nhiều dòng. Có sẵn trạng thái đang tải, trống, lỗi (nút "Thử lại") |
| `useListQuery` | Đồng bộ tìm, lọc, trang với **query trên URL**, để tải lại hoặc gửi link vẫn đúng màn hình. Bỏ kết quả của request cũ về trễ |
| `RowActions` | Menu `⋯`; tự ẩn mục không có quyền |
| `FormDialog` | Khung form thêm/sửa; hiện lỗi validate từ backend; chặn bấm hai lần |
| `ConfirmDialog` (sửa bản cũ) | Nói rõ hậu quả; tuỳ chọn bắt nhập lý do |
| `RemoteSelect` | Ô chọn người/nhóm, **tìm trên server**; thay các `<select>` tải 100 dòng |
| `StatusBadge` | Màu thống nhất: xanh = hoạt động, xám = đang ẩn, đỏ = bị khoá, vàng = chờ xử lý |
| `DetailTabs` | Tab lưu ở `?tab=` |

- **Dữ liệu:** trang mới gọi API qua `useListQuery` và composable, **không cần thêm Vuex module**. Vuex chỉ giữ tài khoản đang đăng nhập và số báo cáo đang mở.
- **Màn hình hẹp:** dưới 1024px menu thu thành nút; bảng cuộn ngang trong khung riêng.
- **Bàn phím:** dialog đóng bằng Esc, giữ focus bên trong; nút chỉ có icon phải có `aria-label`.

---

## 7. Ngoài phạm vi
- Trung tâm thông báo cho người dùng, thống kê nâng cao, xác thực 2 bước cho admin.
- Báo cáo tin nhắn chat (web người dùng chưa có trang chat).
- Nối phần bài viết của web người dùng (trang chủ, trang hồ sơ, trang nhóm) với backend Java. **Hệ quả:** tới khi làm xong, web người dùng chưa đăng được bài thật, nên admin chỉ quản lý được những bài đã có trong DB.

---

## 8. Kiểm thử chung
- **Backend:** mỗi thao tác có test đủ ba trường hợp: có quyền, thiếu quyền (403), đối tượng không tồn tại. Kiểm tra nhật ký được ghi đúng một dòng. `sh mvnw test` xanh.
- **Admin:** `npm run build` xanh. Thử với Super Admin **và** một vai trò ít quyền.

## 9. "Xong" và báo cáo
Tóm tắt, danh sách file, cách chạy thử, chỗ lệch hợp đồng, TODO, **tên commit** cho từng repo (tiếng Anh, chữ thường, câu mệnh lệnh ngắn).
