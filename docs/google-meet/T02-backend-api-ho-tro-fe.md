# T02 · Backend: API hỗ trợ FE (nhóm theo slug, nhóm của tôi, tìm người dùng)

> **Repo:** `edu-social-media` · **Cần xong trước:** không có (làm song song với T01 được) · **Độ lớn:** S
> Dán kèm `00-hop-dong-chung.md`. Xem §1.1, §5.1 (MyGroupResponseDto, UserBriefResponseDto), §5.2 nhóm "Hỗ trợ".

## Mục tiêu
FE (sau khi chuyển sang backend Java) cần 3 API:
- lấy nhóm theo slug, kèm vai trò của mình trong nhóm
- liệt kê các nhóm mình đang tham gia (để chọn nhóm khi lên lịch họp)
- tìm người dùng (để mời họp)

## Việc cần làm

### 1. `dtos/groups/MyGroupResponseDto`
- Kế thừa `GroupResponseDto` và thêm 2 trường:
  - `GroupMemberRoleEnum myRole`
  - `GroupMemberStatusEnum myStatus`
- Cả hai là `null` nếu user không phải thành viên.
- Kiểm tra `GroupResponseDto` đang dùng `@SuperBuilder` hay chưa và điều chỉnh cho phù hợp.

### 2. `GET /v1/groups/slug/{slug}` (USER)
- Trả về `MyGroupResponseDto`.
- Trả 404 nếu không có nhóm, hoặc nhóm đã bị xoá.
- Viết trong `ClientGroupController` và `ClientGroupService(+Impl)`.

### 3. `GET /v1/groups/my` (USER)
- Trả về `List<MyGroupResponseDto>` gồm các nhóm user là thành viên **APPROVED**, sắp xếp theo tên.
- Thêm vào `GroupMemberRepository` method cần thiết, ví dụ `findAllByUserIdAndStatus(...)`. Dùng fetch join hoặc batch fetch để tránh N+1.

### 4. `dtos/users/UserBriefResponseDto`
Gồm `Long id`, `String fullName`, `String slug`, `String avatar`.

### 5. `GET /v1/users/search?q=&limit=10` (USER)
Trả về `List<UserBriefResponseDto>`:
- `q` sau khi trim phải có ít nhất 2 ký tự; ngắn hơn thì trả list rỗng.
- Một user khớp khi `full_name ILIKE %q%` **hoặc** `lower(email) = lower(q)`. Với email chỉ so khớp chính xác, không tìm gần đúng.
- Loại bỏ: user đã xoá, user không active, và chính người gọi.
- `limit` mặc định 10, tối đa 20.
- **Không** trả email trong kết quả.
- Viết trong `ClientUserController` và service tương ứng.
- Kiểm tra path `/search` không đụng `@GetMapping("/{id}")` đang có. Path dạng chữ cố định được ưu tiên hơn path variable, nhưng vẫn cần thử lại.

## Kiểm tra
1. Đăng nhập user bằng `POST /v1/auth/user/login` để lấy token.
2. Gọi 3 endpoint bằng curl hoặc Postman.
3. Thử các trường hợp: user không phải thành viên (`myRole = null`), slug không tồn tại (404), `q` chỉ có 1 ký tự (list rỗng).
4. `./mvnw test` xanh.

## Không làm trong task này
Không đổi hành vi các endpoint cũ.

Báo cáo theo §12.
