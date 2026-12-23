# K05 · FE: trang cá nhân, tìm kiếm, badge và thông báo lời mời

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** K04 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §4 (UserProfileResponseDto), §5, §6, §7.4.

## Mục tiêu
Kết bạn dùng được ở khắp ứng dụng:
- **Trang cá nhân**: nút quan hệ, số bạn, bạn chung, ô "Bạn bè".
- **Trang tìm kiếm**: kết quả kèm nút kết bạn.
- **Header**: badge số lời mời, cập nhật realtime.
- **Thông báo**: toast có nút "Xác nhận"/"Xoá" ngay khi nhận lời mời.

## Việc cần làm

### 1. Trang cá nhân
- **Hồ sơ người khác:** trang mới `src/views/profile/UserProfileView.vue`, route `/profile/:slug`. Mở hồ sơ của chính mình qua địa chỉ này thì chuyển về `/profile`.
- **Hồ sơ của mình:** `src/views/profile/ProfileView.vue`, route `/profile`, đã có sẵn. Thay số bạn bè và ảnh bạn bè mẫu bằng dữ liệu thật; phần bài viết mẫu giữ nguyên.
- Cả hai trang lấy hồ sơ qua composable `useUserProfile`, tự tải lại khi quan hệ thay đổi.

**Đầu trang hồ sơ**
- Gọi `getUserProfile(slug)`.
- Hiện "{friendCount} người bạn" và "· {mutualFriendCount} bạn chung" (khi xem người khác), kèm `FriendshipButton` với `relationship` có sẵn.
- Xem trang của chính mình (`SELF`) thì chỉ hiện số bạn.
- API trả 404 (bị chặn hoặc không tồn tại): toàn trang hiện "Trang này không khả dụng", kèm nút về trang chủ.

**Ô "Bạn bè"** (`src/components/users/FriendsSection.vue`)
- Lưới 3×3 lấy từ `getFriends({ userId, size: 9 })`.
- Link "Xem tất cả bạn bè" mở `FriendListDialog.vue`: danh sách đầy đủ, có ô tìm và phân trang.
- Khi xem người khác: thêm dòng "{n} bạn chung", bấm vào mở hộp thoại đó với `getMutualFriends`.

**Chặn:** khi `relationship.status = BLOCKED`, ẩn các phần nội dung của người đó và hiện "Bạn đã chặn {tên}" kèm nút "Bỏ chặn".

### 2. Trang tìm kiếm
Trang mới `src/views/search/SearchView.vue`, route `/search?q=`:
- Lấy kết quả từ `searchUsers(q)` của backend Java.
- Gọi `getRelationships(ids)` **một lần cho cả trang** kết quả.
- Mỗi dòng gồm avatar, tên (link tới hồ sơ), "{n} bạn chung" và `FriendshipButton`.
- Chỉ tìm người. Tìm nhóm nằm ngoài task này.

### 3. Header: `src/components/app/AppHeader.vue`
- Mục "Bạn bè" có badge = `getRequestCount().received`.
  - Tải số này khi đăng nhập và khi tab trình duyệt được focus lại.
  - Tăng/giảm theo `FRIEND_REQUEST_RECEIVED` và `FRIEND_REQUEST_CANCELED`.
  - Giảm khi mình chấp nhận hoặc từ chối một lời mời; dùng chung số này qua `useFriendRequestCount`.

### 4. `src/composables/useFriendNotifications.ts`
Gọi một lần trong `App.vue`.
- Số lời mời đang chờ nằm ở Vuex module `src/stores/modules/friends.ts`. Composable `useFriendRequestCount()` cung cấp `count`, `refresh()` và `adjust(delta)`.
- **Nhận `FRIEND_REQUEST_RECEIVED`:**
  - Hiện toast: avatar, "**{tên}** đã gửi cho bạn lời mời kết bạn", "{n} bạn chung", và 2 nút "Xác nhận" (`acceptFriendRequest`) và "Xoá" (`declineFriendRequest`). Bấm xong thì toast đổi thành "Đã là bạn bè" hoặc "Đã xoá lời mời".
  - Không hiện toast nếu đang mở tab lời mời ở `/friends`.
- **Nhận `FRIEND_REQUEST_ACCEPTED`:** hiện toast "**{tên}** đã chấp nhận lời mời kết bạn của bạn", kèm link tới hồ sơ.

### 5. Kiểm tra lại EduMeet
Nút "Gọi video" trong menu của bạn bè gọi đúng `useStartCall` và đổ chuông được.

## Kiểm tra
Dùng 2 trình duyệt:
1. A mở hồ sơ B, bấm "Thêm bạn bè": B thấy toast và badge tăng lên 1.
2. B bấm "Xác nhận" ngay trên toast: nút trên hồ sơ của A chuyển thành "Bạn bè ▾"; số bạn của cả hai tăng.
3. Tìm kiếm hiện đúng trạng thái từng người.
4. B chặn A: A mở hồ sơ B thấy "Trang này không khả dụng".
5. `npm run build`, `npx oxlint .` và `npx eslint .` không có lỗi mới.

## Không làm trong task này
Không nối phần bài viết của trang cá nhân với backend (đó là tính năng Bảng tin/Bài viết).

Báo cáo theo §10, kèm tên commit.
