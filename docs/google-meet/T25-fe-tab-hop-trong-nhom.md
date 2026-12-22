# T25 · FE: tab "Họp" trong trang nhóm (lớp học)

> **Repo:** `social-media-fe` · **Cần xong trước:** T20 (dùng lại `ScheduleMeetingModal` và `MeetingLinkModal`), backend T11–T13 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.3, §5.2 (meetings, meeting-sessions, attendance), §11.

## Mục tiêu
Trong trang nhóm có tab **"Họp"**:
- Giáo viên hoặc chủ nhóm: bắt đầu họp ngay, lên lịch, tạo link cố định cho lớp.
- Mọi thành viên: thấy cuộc họp đang diễn ra và lịch sắp tới.
- Giáo viên: xem điểm danh từng buổi và xuất CSV.

## Lưu ý quan trọng
- Trang `pages/GroupProfile/index.tsx` hiện vẫn lấy dữ liệu từ **backend Node cũ** (`group._id` là chuỗi).
- Vì vậy component mới phải **tự lấy dữ liệu từ backend Java** bằng `slug` trên URL (`useParams`), và không phụ thuộc prop `group` cũ.

## Việc cần làm

### 1. Thêm tab
Thêm tab "Họp" vào `Tabs` trong `pages/GroupProfile/index.tsx`, render `GroupProfileMeetings.tsx`. Đặt tab ngay sau tab "Chat".

### 2. Lấy nhóm từ backend Java
- `getGroupBySlug(slug)` → `{ id, myRole, myStatus }`.
- Nếu 404 thì hiện "Nhóm này chưa có trên hệ thống mới. Hãy liên hệ quản trị viên."

### 3. Nội dung tab

**Banner cuộc họp đang diễn ra**
- Lấy bằng `findMeetings({ groupId, scope: 'LIVE' })`.
- Hiện "Đang họp: {title} · bắt đầu lúc HH:mm" và nút "Tham gia" (màu xanh).

**Nút dành cho OWNER/TEACHER**
| Nút | Hành động |
|---|---|
| "Bắt đầu họp ngay" | `createMeeting({ groupId })` rồi `navigate('/meet/' + code + '?instant=1')` |
| "Lên lịch" | Mở `ScheduleMeetingModal` với `defaultGroupId` |
| "Tạo link họp cố định" | Tạo meeting không có lịch, rồi mở `MeetingLinkModal`. Gợi ý: "Dùng một link cho cả học kỳ" |

**Mục "Sắp tới"** (`findMeetings({ groupId, scope: 'UPCOMING' })`)
- Mỗi thẻ gồm:
  - tiêu đề, ngày giờ, người tổ chức
  - nút sao chép link
  - nút "Tham gia": chỉ bật từ 10 phút trước giờ bắt đầu, hoặc khi cuộc họp đang diễn ra
- Nếu mình là host: thêm "Sửa" và "Xoá" (có xác nhận).

**Mục "Các buổi đã họp"** (`findGroupSessions(groupId, { page, size: 10 })`)
- Bảng gồm các cột: Ngày, Giờ bắt đầu–kết thúc, Thời lượng, Số người, Tên cuộc họp. Có phân trang.
- OWNER/TEACHER có thêm nút "Điểm danh", mở `components/AttendanceModal.tsx`:
  - Bảng: Họ tên, Vào lúc, Rời lúc, Tổng thời gian (phút), Số lần vào.
  - Nút "Xuất CSV": gọi `exportAttendance` (trả Blob), rồi tải file với tên lấy từ header `Content-Disposition`.
- Để sẵn chỗ cho nút "Bản ghi" (T31), "Bản chép lời" (T51) và "Ghi chú AI" (T52).

### 4. Cập nhật realtime
- Nghe `MEETING_STARTED` bằng `useMeetingEvent`. Nếu `groupId` trùng nhóm đang xem thì tải lại banner.
- Khi người dùng quay lại tab trình duyệt (`visibilitychange`) cũng tải lại.

## Kiểm tra
- Teacher thấy đủ các nút; member chỉ thấy banner, mục "Sắp tới" và danh sách các buổi đã họp, không thấy nút "Điểm danh".
- Bắt đầu họp ngay: member đang mở tab "Họp" thấy banner hiện lên.
- Số liệu điểm danh khớp với backend; file CSV mở bằng Excel đúng tiếng Việt.
- `npm run build` xanh.

## Không làm trong task này
Chưa làm bản ghi (T31).

Báo cáo theo §12.
