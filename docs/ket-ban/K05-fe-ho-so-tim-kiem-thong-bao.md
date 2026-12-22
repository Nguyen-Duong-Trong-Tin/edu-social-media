# K05 · FE: trang cá nhân, tìm kiếm, badge và thông báo lời mời

> **Repo:** `social-media-fe` · **Cần xong trước:** K04 · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §4 (UserProfileResponseDto), §5, §6, §7.4.

## Mục tiêu
Kết bạn dùng được ở khắp ứng dụng:
- **Trang cá nhân**: nút quan hệ, số bạn, bạn chung, ô "Bạn bè".
- **Trang tìm kiếm**: kết quả kèm nút kết bạn.
- **Header**: badge số lời mời, cập nhật realtime.
- **Thông báo**: toast có nút "Xác nhận"/"Xoá" ngay khi nhận lời mời.

## Việc cần làm

### 1. Trang cá nhân `/profile/:slug`
Trang này hiện vẫn lấy dữ liệu chính từ backend Node. Vì vậy các phần mới **tự lấy dữ liệu từ backend Java** theo `slug` trên URL, giống cách T25 đã làm. Không phụ thuộc vào object `user` cũ.

**Header hồ sơ** (`ProfileHeader.tsx`, hoặc component mới `ProfileRelationshipBar`)
- Gọi `getUserProfile(slug)`.
- Hiện "{friendCount} người bạn" và "· {mutualFriendCount} bạn chung" (khi xem người khác), kèm `FriendshipButton` với `relationship` có sẵn.
- Xem trang của chính mình (`SELF`) thì chỉ hiện số bạn.
- API trả 404 (bị chặn hoặc không tồn tại): toàn trang hiện "Trang này không khả dụng", kèm nút về trang chủ.

**Ô "Bạn bè"** (`FriendsSection.tsx`)
- Lưới 3×3 lấy từ `getFriends({ userId, size: 9 })`.
- Link "Xem tất cả bạn bè" mở modal danh sách đầy đủ, có ô tìm và phân trang.
- Khi xem người khác: thêm dòng "{n} bạn chung", bấm vào mở modal `getMutualFriends`.

**Chặn:** khi `relationship.status = BLOCKED`, ẩn các phần nội dung của người đó và hiện "Bạn đã chặn {tên}" kèm nút "Bỏ chặn".

### 2. Trang tìm kiếm
Tab người dùng (`pages/Search/FriendsSearch.tsx`):
- Lấy kết quả từ `searchUsers(q)` của backend Java.
- Gọi `getRelationships(ids)` **một lần cho cả trang** kết quả.
- Mỗi dòng gồm avatar, tên (link tới hồ sơ), "{n} bạn chung" và `FriendshipButton`.
- Tab nhóm giữ nguyên.

### 3. Header
- Icon "Bạn bè" có badge = `getRequestCount().received`.
  - Tải số này khi đăng nhập và khi tab trình duyệt được focus lại.
  - Tăng/giảm theo `FRIEND_REQUEST_RECEIVED` và `FRIEND_REQUEST_CANCELED`.
  - Giảm khi mình chấp nhận hoặc từ chối một lời mời; dùng chung state qua `SocialEventsProvider`.
- Thay chỗ lấy `counts.friendRequests` từ `NotificationContext` cũ (backend Node) bằng số này. Không đụng phần đếm tin nhắn cũ.

### 4. `src/contexts/SocialEventsProvider.tsx`
Gắn trong `App.tsx`, cạnh `MeetingEventsProvider`.
- Cung cấp `friendRequestCount`, `refreshFriendRequestCount()` và `adjustFriendRequestCount(delta)`.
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
5. `npm run build` và `npm run lint` không có lỗi mới.

## Không làm trong task này
Không chuyển phần bài viết và nhóm của trang cá nhân sang backend Java (đó là tính năng Bảng tin/Bài viết).

Báo cáo theo §10, kèm tên commit.
