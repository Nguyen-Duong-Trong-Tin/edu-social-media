# T31 · FE: ghi hình: nút ghi, chỉ báo REC, xác nhận, xem lại

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** T23, T24, T25, backend T30 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §2.9, §8 (`RECORDING_READY`), §9.4 (`recording`), §11.

## Mục tiêu
Trải nghiệm ghi hình giống Meet:
- Host bật/tắt ghi.
- Mọi người đều thấy chỉ báo **REC** và được thông báo rõ ràng.
- Người vào giữa chừng thấy hộp thoại "Cuộc họp này đang được ghi".
- Xem lại và tải bản ghi ở trang nhóm hoặc trang `/meet`.

## Việc cần làm

### 1. Bật/tắt ghi trong phòng (chỉ người có quyền host)
Thêm mục "Ghi lại cuộc họp" vào menu "⋮" và panel "Hoạt động". Bấm vào mở panel "Ghi lại":
- Mô tả: "Bản ghi gồm người đang nói và nội dung trình bày. Mọi người trong cuộc gọi sẽ được thông báo."
- Nút "Bắt đầu ghi":
  1. Hỏi xác nhận: "Hãy đảm bảo mọi người đồng ý được ghi hình. Bắt đầu ghi?"
  2. Gọi `startRecording(code)`.
- Khi đang ghi: hiện đồng hồ thời lượng và nút "Dừng ghi" (có xác nhận), gọi `stopRecording(code)`.
- Lỗi 409 hoặc 503 thì hiện toast dễ hiểu.

### 2. Chỉ báo đang ghi
- Chấm đỏ nhấp nháy kèm chữ "REC" ở góc trên bên trái phòng họp, tooltip "Cuộc họp này đang được ghi lại".
- Lấy trạng thái từ `recording.active` trong metadata phòng (`useRoomState`).

### 3. Xác nhận và thông báo
- **Bắt đầu ghi khi đang họp:** mọi người thấy modal "Cuộc họp này đang được ghi lại", kèm dòng "Người tổ chức đã bắt đầu ghi. Nếu tiếp tục, bạn đồng ý được ghi lại." và 2 nút:
  - "Đã hiểu"
  - "Rời khỏi cuộc họp"
- **Vào phòng khi đang ghi:** thấy cùng modal ngay sau khi vào.
- **Dừng ghi:** toast "Đã dừng ghi. Bản ghi sẽ sẵn sàng sau ít phút".

### 4. `src/components/meet/MeetingRecordingsDialog.vue`
- **Props:** `code`, `sessionId?`.
- **Danh sách** từ `getMeetingRecordings`:
  - ngày giờ, thời lượng (mm:ss), dung lượng (MB)
  - trạng thái: "Đang xử lý", "Sẵn sàng" hoặc "Lỗi"
- **Các nút với bản ghi đã sẵn sàng:**
  | Nút | Hành động |
  |---|---|
  | "Xem" | Mở player `<video controls>` với URL từ `getRecordingPlaybackUrl(id)`. URL hết hạn hoặc video báo lỗi thì tự lấy URL mới. |
  | "Tải xuống" | Gọi `getRecordingPlaybackUrl(id, true)` rồi mở URL |
  | "Xoá" | Chỉ người có quyền host; có xác nhận |
- Danh sách có bản ghi "Đang xử lý" thì tự tải lại mỗi 10 giây.

### 5. Chỗ gắn modal
| Vị trí | Cách mở |
|---|---|
| Mục "Các buổi đã họp" ở T25 | Nút "Bản ghi" của từng session (truyền `sessionId`) |
| Trang `/meet` | Hành động "Bản ghi" trong danh sách cuộc họp |
| URL `/meet?recordings={code}` | Tự mở modal; toast `RECORDING_READY` ở T21 dẫn tới đây |

## Kiểm tra
1. Host bắt đầu ghi: chỉ báo REC hiện ở mọi máy, và mọi người thấy modal thông báo.
2. Một người vào giữa chừng: thấy modal xác nhận.
3. Dừng ghi: host nhận toast "đã sẵn sàng".
4. Xem, tải xuống và xoá bản ghi đều hoạt động; link hết hạn thì tự lấy lại.
5. `npm run build` xanh.

## Không làm trong task này
Không làm trang admin.

Báo cáo theo §12.
