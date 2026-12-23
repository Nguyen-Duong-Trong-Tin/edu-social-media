# A08 · Admin: Nhóm học (gộp 7 trang cũ thành 1)

> **Repo:** `edu-social-media-admin` · **Cần xong trước:** A03, A06 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem Q6, Q11, Q13, §6.

## Mục tiêu
Mở một nhóm là thấy và xử lý được mọi thứ của nhóm đó.

## Danh sách (`/groups`)
- **Tab "Nhóm":** cột ảnh và tên, chủ đề, ngày tạo, trạng thái. Lọc theo chủ đề, trạng thái. `⋯`: Xem, Sửa, Ẩn/Hiện, Xoá.
- **Tab "Chủ đề":** danh sách ngắn, thêm/sửa bằng `FormDialog`.

## Chi tiết (`/groups/:id`)
Đầu trang có thông tin, trạng thái, số liệu từ `/summary`. Các tab:

| Tab | Nội dung và thao tác |
|---|---|
| **Thành viên** (mở đầu tiên) | Người chờ duyệt nằm trên cùng, có "Duyệt" và "Từ chối". Tìm, lọc vai trò. Đổi vai trò (Chủ nhóm, Giáo viên, Thành viên), xoá, thêm người bằng `RemoteSelect` |
| **Bài viết** | Xem, Ẩn/Hiện, Xoá; chọn nhiều dòng |
| **Bài tập** | Danh sách, thêm/sửa/xoá. Bấm một bài để xem bài nộp: người nộp, thời điểm, nộp trễ, điểm. **Chỉ xem**, vì chấm điểm là việc của giáo viên |
| **Cuộc họp** | Dùng lại bảng cuộc họp, lọc sẵn theo nhóm |
| **Phòng chat** | Danh sách phòng, đổi tên, ẩn. Bấm vào để xem tin nhắn (chỉ xem và xoá) |

- Tab nào thiếu quyền (`VIEW_MEETINGS`, `VIEW_CHATS`) thì ẩn.
- Hạ quyền hoặc xoá chủ nhóm cuối cùng: hiện "Nhóm phải có ít nhất một chủ nhóm. Hãy chọn chủ nhóm khác trước."

## Dọn dẹp
Xoá view, store, api, interface cũ của group-articles, group-tasks, group-task-submissions, chat-rooms, chat-messages, group-topics khi không còn nơi nào dùng.

## Kiểm tra
- Duyệt thành viên, đổi vai trò, thêm người trong nhóm có hơn 100 người.
- Các route cũ chuyển hướng đúng chỗ.
- `npm run build` xanh, không còn import thừa.
