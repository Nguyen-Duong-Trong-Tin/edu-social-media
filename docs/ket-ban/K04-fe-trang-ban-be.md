# K04 · FE: API bạn bè, realtime, nút kết bạn và trang Bạn bè mới

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** backend K02, K03 · **Độ lớn:** L
> Dán kèm `00-hop-dong-chung.md`. Xem §4, §5, §6, §7.

## Mục tiêu
- Làm trang `/friends` trên **backend Java**. FE chưa có trang này.
- Bố cục giống mục "Bạn bè" của Facebook: lời mời, gợi ý, tất cả bạn bè, lời mời đã gửi, người đã chặn.
- Có component `FriendshipButton` để dùng lại ở mọi nơi.

## Việc cần làm

### 1. Kiểu dữ liệu và API
- `src/interfaces/friends.ts`: type cho mọi DTO ở §4 và enum dạng union string.
- `src/apis/friends.ts`: **đủ các hàm ở §7.2**, gọi qua `http` của `src/apis/index.ts`.
- `src/apis/users.ts`: thêm `getUserProfile(slug)`.

### 2. Realtime
- `src/utils/realtime.ts`: subscribe thêm `/user/queue/social`, export `onSocialEvent`. Subscribe lại sau mỗi lần reconnect, theo cách kênh họp đang làm.
- `src/composables/useRealtime.ts`: thêm `useSocialEvent`, giống `useMeetingEvent`.

### 3. `src/components/users/FriendshipButton.vue`
- Làm theo §7.4.
- Khi bấm: đổi giao diện ngay, gọi API, lỗi thì trả nút về trạng thái cũ và hiện toast.
- Xử lý mã lỗi:
  | Mã | Thông báo |
  |---|---|
  | `REQUEST_COOLDOWN` | "Bạn có thể gửi lại lời mời sau ít ngày" |
  | `TOO_MANY_REQUESTS` | "Bạn đang gửi lời mời quá nhanh" |
  | `BLOCKED` | Ẩn nút |
  | `ALREADY_FRIENDS` | Đổi sang trạng thái `FRIENDS` |
- Nghe `useSocialEvent` để tự cập nhật khi người kia chấp nhận hoặc huỷ lời mời liên quan tới `userId` này.
- Backend chỉ báo cho người kia. Khi chính mình đổi quan hệ, các nút và danh sách khác trên cùng trang cập nhật theo qua composable `useRelationshipChange`.

### 4. `src/components/users/UserCard.vue`
- Thẻ dọc: ảnh đại diện vuông lớn, tên (bấm vào mở `/profile/{slug}`), dòng "{n} bạn chung" kèm tối đa 3 avatar nhỏ, và vùng `actions` (slot) phía dưới.
- Khi không có ảnh đại diện: hiện chữ cái đầu trên nền màu.

### 5. Trang `/friends`: `src/views/friends/FriendsView.vue`
Route là con của `DefaultLayout`. Mỗi danh sách là một component trong `src/views/friends/components/`.

**Bố cục:** cột trái là menu, cột phải là lưới thẻ. Trên mobile, menu chuyển thành tab ngang. Tab đang mở lưu vào query `?tab=`.

| Tab | Nội dung |
|---|---|
| **Trang chủ** (mặc định) | Phần "Lời mời kết bạn" (tối đa 8 thẻ + "Xem tất cả") và phần "Những người bạn có thể biết" (tối đa 12 thẻ + "Xem tất cả") |
| **Lời mời kết bạn** | `getReceivedRequests`, có phân trang "Xem thêm". Mỗi thẻ có nút "Xác nhận" và "Xoá" |
| **Gợi ý** | `getSuggestions(50)`. Mỗi thẻ: "Thêm bạn bè" (sau khi gửi đổi thành "Huỷ lời mời") và "Gỡ" (`dismissSuggestion`, thẻ biến mất) |
| **Tất cả bạn bè** | Ô tìm theo tên (debounce 300ms) và `getFriends({ keyword })`. Mỗi thẻ có menu: Nhắn tin (khoá kèm tooltip "Sắp có"), Gọi video (`useStartCall`), Huỷ kết bạn, Chặn |
| **Lời mời đã gửi** | `getSentRequests`, mỗi thẻ có nút "Huỷ lời mời" |
| **Đã chặn** | `getBlockedUsers`, mỗi dòng có nút "Bỏ chặn" |

**Realtime trên trang:**
- `FRIEND_REQUEST_RECEIVED`: thêm thẻ lên đầu danh sách lời mời.
- `FRIEND_REQUEST_CANCELED`: gỡ thẻ tương ứng.
- `FRIEND_REQUEST_ACCEPTED`: tải lại danh sách bạn bè.

**Trạng thái trống:** mỗi danh sách có minh hoạ và câu dẫn riêng, ví dụ: "Khi có người gửi lời mời, bạn sẽ thấy ở đây".

### 6. Thay số liệu mẫu ở trang chủ
Số bạn bè trên trang chủ (`src/views/home/HomeView.vue`) lấy từ `getUserProfile` của mình thay cho con số mẫu. Phần bài viết ở đó giữ nguyên.

## Kiểm tra
Dùng 2 trình duyệt với 2 user:
1. A gửi lời mời từ tab Gợi ý; tab Lời mời của B có thẻ mới ngay, không cần reload.
2. B xác nhận; tab Tất cả bạn bè của A có B.
3. A huỷ kết bạn, rồi chặn B; B nằm trong tab Đã chặn của A; A bỏ chặn được.
4. Mobile (rộng 400px) hiển thị đúng.
5. `npm run build`, `npx oxlint .` và `npx eslint .` không có lỗi mới.

## Không làm trong task này
Chưa làm trang cá nhân, header, trang tìm kiếm (K05).

Báo cáo theo §10, kèm tên commit.
