# T20 · FE: cài LiveKit, API họp, trang `/meet` và tạo link (giống trang chủ Meet)

> **Repo:** `social-media-fe` · **Cần xong trước:** T03, backend T11 (T02 cho phần chọn nhóm và tìm người) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.2, §2.2, §2.5, §5, §11.

## Mục tiêu
Có trang `/meet` tương tự trang chủ meet.google.com, gồm:
- nút **"Cuộc họp mới"** với 3 lựa chọn: tạo link dùng sau, họp tức thì, lên lịch
- ô **"Nhập mã hoặc đường liên kết"**
- danh sách cuộc họp đang diễn ra và sắp tới

Đồng thời đặt nền cho các task FE sau: kiểu dữ liệu, các hàm gọi API, tiện ích xử lý mã họp, route.

## Việc cần làm

### 1. Cài thư viện
- `livekit-client`, `@livekit/components-react`, `@livekit/components-styles`: bản mới nhất có hỗ trợ React 19.
- `dayjs`: khai báo trong `dependencies` nếu chưa có.

### 2. Kiểu dữ liệu
Tạo `src/interfaces/meeting.interface.ts`, gồm type cho:
- mọi DTO ở §5.1
- các enum ở §4, viết dưới dạng union string, ví dụ `type MeetingJoinMode = 'DIRECT' | 'ASK' | 'WAIT_FOR_HOST' | 'DENIED'`

### 3. Các hàm gọi API
- `src/services/meetingApi.ts`: **đủ mọi hàm ở §11.3**, đều gọi qua `http.ts` và trả `data` đã unwrap. Hàm cho endpoint backend chưa làm vẫn khai báo sẵn.
- `src/services/groupApi.ts`: `getMyGroups()`, `getGroupBySlug(slug)`.
- `src/services/userApi.ts`: `searchUsers(q, limit?)`.

### 4. Tiện ích mã họp: `src/pages/Meet/utils/meetingCode.ts`
- `normalizeMeetingCode(input): string | null`
  - Nhận được: link chứa `/meet/<code>`, mã có hoặc không có dấu gạch, chữ hoa hay thường, có khoảng trắng thừa.
  - Đủ 10 chữ cái a–z thì trả về dạng `xxx-xxxx-xxx`; ngược lại trả `null`.
- `isValidMeetingCode(code)`
- `buildJoinUrl(code)`: `${window.location.origin}/meet/${code}`
- `copyToClipboard(text)`: dùng `navigator.clipboard`, không có thì fallback sang `textarea` + `execCommand`.

### 5. Route trong `src/routes/index.tsx`
| Route | Vị trí | Component |
|---|---|---|
| `meet` | Con của `LayoutDefault` | `pages/Meet/index.tsx` |
| `meet/:code` | Con trực tiếp của `App`, **ngoài** `LayoutDefault`, để hiển thị toàn màn hình | `pages/Meet/MeetingPage.tsx` |

Trong task này `MeetingPage.tsx` chỉ hiển thị "Đang phát triển"; T22 sẽ làm thật.

### 6. Header
Thêm mục "Họp" (icon `VideoCameraOutlined`), bấm thì điều hướng tới `/meet`. Giữ phong cách các mục đang có.

### 7. Trang `/meet`
Nền sáng, bố cục 2 cột trên desktop, 1 cột trên mobile.

**Cột trái**
- Tiêu đề lớn: "Họp video cho lớp học và nhóm của bạn".
- Mô tả: "Kết nối, cộng tác và học tập ở mọi nơi với EduMeet".
- Nút chính **"Cuộc họp mới"** (màu `#1a73e8`, icon video). Bấm vào mở `Dropdown` gồm 3 mục:

| Mục (icon) | Hành động |
|---|---|
| "Tạo cuộc họp để dùng sau" (`LinkOutlined`) | Gọi `createMeeting({})`, rồi mở **`MeetingLinkModal`** |
| "Bắt đầu cuộc họp tức thì" (`PlusOutlined`) | Gọi `createMeeting({})`, rồi `navigate('/meet/' + code + '?instant=1')` |
| "Lên lịch cuộc họp" (`CalendarOutlined`) | Mở `ScheduleMeetingModal` |

- Ô **"Nhập mã hoặc đường liên kết"** (icon bàn phím) và nút "Tham gia":
  - nút chỉ bật khi `normalizeMeetingCode` trả kết quả hợp lệ
  - nhấn Enter cũng tham gia
  - mã sai thì hiện lỗi ngay dưới ô

`MeetingLinkModal` (dùng chung ở nhiều chỗ):
- Tiêu đề "Đây là đường liên kết đến cuộc họp của bạn".
- Ô link chỉ đọc, kèm nút sao chép; bấm thì toast "Đã sao chép đường liên kết".
- Ghi chú: "Hãy lưu lại để dùng sau. Bạn có thể dùng đường liên kết này nhiều lần."

**Cột phải**: danh sách
- "Đang diễn ra": `findMeetings({ scope: 'LIVE' })`.
- "Sắp tới": `findMeetings({ scope: 'UPCOMING', size: 10 })`.
- Mỗi mục gồm:
  - tiêu đề; giờ dạng `dd/MM HH:mm`; tên nhóm nếu có; người tổ chức
  - nút "Tham gia", nút sao chép link
  - nếu mình là host: thêm "Sửa" (mở `ScheduleMeetingModal` ở chế độ sửa) và "Xoá" (có xác nhận)
- Danh sách trống thì hiện hình minh hoạ kèm dòng "Chưa có cuộc họp nào".

### 8. `src/pages/Meet/components/ScheduleMeetingModal.tsx`
Component này sẽ được dùng lại ở T25.
- **Props:** `{ open, onClose, defaultGroupId?, meeting?, onSaved(meeting) }`. Truyền `meeting` nghĩa là đang sửa.
- **Các trường của form:**
  - Tiêu đề, Mô tả.
  - Nhóm: `Select` lấy từ `getMyGroups()`, chỉ hiện nhóm mình là OWNER/TEACHER; có thêm lựa chọn "Không thuộc nhóm".
  - Bắt đầu và Kết thúc: `DatePicker showTime`. Mặc định bắt đầu ở giờ tròn kế tiếp, kéo dài 60 phút.
  - Quyền truy cập: `Radio` gồm Mở / Tin cậy / Hạn chế, mỗi lựa chọn kèm mô tả ngắn theo §2.5.
  - "Người tổ chức phải tham gia trước": mặc định bật khi có chọn nhóm.
  - Mời người tham gia: `Select mode="multiple"` có tìm kiếm qua `searchUsers` (debounce 300ms), hiển thị avatar và tên.
- **Khi lưu:** gọi `createMeeting` hoặc `updateMeeting`, gọi `onSaved`, rồi mở `MeetingLinkModal`.

### 9. Thời gian gửi lên
Dùng định dạng `YYYY-MM-DDTHH:mm:ss` (giờ địa phương, **không có `Z`**).

## Kiểm tra
- Tạo đủ 3 kiểu cuộc họp. Link sao chép có dạng `http://localhost:5173/meet/xxx-xxxx-xxx`.
- Dán vào ô nhập các dạng sau đều chuyển tới `/meet/abc-defg-hij`: link đầy đủ, `abcdefghij`, `ABC-DEFG-HIJ`.
- Lên lịch có mời người: cuộc họp xuất hiện trong mục "Sắp tới".
- `npm run build` và `npm run lint` không có lỗi mới.

## Không làm trong task này
Chưa làm phòng họp (T22, T23).

Báo cáo theo §12.
