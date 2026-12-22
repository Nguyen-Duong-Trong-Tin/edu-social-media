# T41 · Admin: trang quản lý cuộc họp, bản ghi và thống kê

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** backend T40 (và T10 để có sidebar link) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.3, §6.

## Mục tiêu
Trang quản trị có 2 mục mới trên sidebar:
- **Meetings**: danh sách, chi tiết, buộc kết thúc, xoá
- **Meeting recordings**: danh sách, xem, xoá

Dashboard có thêm các thẻ số liệu và biểu đồ về họp.

## Việc cần làm

### 1. Phần nền
Làm theo đúng mẫu module chatRooms:
- `src/interfaces/meetings.ts`, `src/interfaces/meetingRecordings.ts`
- `src/apis/meetings.ts`, `src/apis/meetingRecordings.ts`
- Vuex `src/stores/modules/meetings.ts` và `meetingRecordings.ts` (namespaced), đăng ký trong `src/stores/index.ts`

### 2. Route trong `src/router/index.ts`
| Route | View |
|---|---|
| `/meetings` | `views/meetings/MeetingsView.vue` |
| `/meetings/:id` | `views/meetings/MeetingDetailView.vue` |
| `/meeting-recordings` | `views/meetingRecordings/MeetingRecordingsView.vue` |

### 3. `MeetingsView.vue` và `MeetingsTable.vue`
Theo mẫu `ChatRoomsTable.vue`.
- **Tìm và lọc:** ô tìm (mã/tiêu đề), lọc theo nhóm, theo trạng thái "Đang họp", theo khoảng ngày; có phân trang.
- **Cột:** Mã, Tiêu đề, Nhóm, Người tổ chức, Lịch, Trạng thái (badge xanh "Đang họp" hoặc xám "Không hoạt động"), Số phiên, Phiên gần nhất.
- **Hành động:**
  - Xem (sang trang chi tiết)
  - Kết thúc: chỉ hiện khi đang họp; dùng `ConfirmDialog`; cần quyền `EDIT_MEETINGS`
  - Xoá: dùng `ConfirmDialog`; cần quyền `DELETE_MEETINGS`

### 4. `MeetingDetailView.vue`
- Phần đầu: thông tin cuộc họp và các cài đặt (accessType, các cờ allow*), link tham gia có nút sao chép.
- **Tab Phiên:** bảng các session. Bấm vào một phiên thì hiện bảng điểm danh và nút "Xuất CSV" (tải blob). Có thêm "Log chat" nếu backend hỗ trợ.
- **Tab Người được mời.**
- **Tab Bản ghi:** các bản ghi của meeting này, dùng chung component player ở mục 5.

### 5. `MeetingRecordingsView.vue` và `MeetingRecordingsTable.vue`
- **Lọc:** mã cuộc họp, trạng thái, khoảng ngày.
- **Cột:** Cuộc họp, Phiên, Bắt đầu, Thời lượng, Dung lượng (hiện MB hoặc GB), Trạng thái, Người ghi.
- **Hành động:**
  - Xem: mở `RecordingPlayerDialog.vue`, phát `<video controls>` bằng playback-url
  - Tải xuống
  - Xoá: cần quyền `DELETE_RECORDINGS`

### 6. Sidebar và quyền
- Thêm icon `Video` và `Film` (từ `lucide-vue-next`) vào `iconMap` trong `components/TheSideBar.vue`. Migration V7 đã thêm link với 2 icon này.
- Thêm vào `utils/permission.ts` các mã: `VIEW_MEETINGS`, `EDIT_MEETINGS`, `DELETE_MEETINGS`, `VIEW_RECORDINGS`, `DELETE_RECORDINGS`.
- Ẩn các nút hành động theo `hasPermission`.

### 7. Dashboard (`views/dashboard/DashboardView.vue`)
Chỉ hiện khi account có `PERM_VIEW_MEETINGS`.
- **Một hàng thẻ:**
  - "Đang họp": `liveMeetings` phòng và `liveParticipants` người
  - "Phút họp tháng này"
  - "Dung lượng bản ghi"
- **Biểu đồ** số phiên theo ngày trong 30 ngày, dùng `@unovis/vue` theo cách các biểu đồ đang có trong dashboard.

## Kiểm tra
- `npm run build` xanh (có chạy vue-tsc).
- Đăng nhập Super Admin: thấy 2 mục sidebar mới, mọi thao tác chạy.
- Account thiếu quyền: không thấy mục sidebar hoặc nút tương ứng.

## Không làm trong task này
Không sửa backend.

Báo cáo theo §12.
