# T03 · FE: chuyển đăng nhập sang backend Java và tạo http client dùng chung

> **Repo:** `social-media-fe` · **Cần xong trước:** backend chạy được (nên xong T02) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.2, §10.2, §11.

## Bối cảnh
- FE hiện đang gọi một **backend Node cũ** qua `VITE_BACKEND_V1` và socket.io. Backend đó không nằm trong dự án.
- Tính năng họp chạy trên **backend Java** (`http://localhost:8081`), nên đăng nhập phải chuyển sang backend Java.
- Các trang khác vẫn gọi API Node (bài viết, chat, bạn bè…) sẽ **lỗi cho tới khi được chuyển**. Việc đó nằm **ngoài phạm vi** task này.

## API backend Java đang có
| Endpoint | Body | Kết quả |
|---|---|---|
| `POST /v1/auth/user/login` | `{email, password}` | `{accessToken, refreshToken, user: UserResponseDto}` |
| `POST /v1/auth/register` | `{fullName, email, password, bio?}` | |
| `POST /v1/auth/refresh-token` | `{accessToken, refreshToken}` | `{accessToken}` |
| `POST /v1/auth/user/me` | | Thông tin user hiện tại |
| `POST /v1/auth/verify-token` | | |
| `POST /v1/auth/logout` | | |

Refresh token sống 7 ngày.

## Việc cần làm

### 1. Biến môi trường
- Thêm `VITE_API_BASE_URL`, `VITE_WS_URL`, `VITE_LEGACY_SOCKET` (theo §10.2) vào `.env.example`, và vào `.env` nếu file đã có.
- Khai báo kiểu cho các biến này trong `src/vite-env.d.ts`.

### 2. `src/services/http.ts`
- Tạo axios instance với `baseURL = VITE_API_BASE_URL`.
- Request interceptor: gắn `Authorization: Bearer <cookie accessToken>`.
- Response interceptor, khi gặp 401 (trừ chính request login/refresh):
  1. Gọi `POST /v1/auth/refresh-token`. Nếu nhiều request cùng bị 401 thì **dùng chung một promise refresh**.
  2. Lưu cookie `accessToken` mới.
  3. Gửi lại request ban đầu **1 lần**.
- Nếu refresh thất bại:
  1. Xoá các cookie `accessToken`, `refreshToken`, `userId`, `userSlug`.
  2. `window.location.href = '/login?redirect=' + encodeURIComponent(path hiện tại)`.
- Export thêm helper `unwrap<T>(p)` trả về `res.data.data`.

### 3. `src/services/authApi.ts`
- Các hàm: `loginUser(email, password)`, `registerUser({fullName, email, password, bio?})`, `getMe()`, `verifyToken()`, `logout()`.
- Tạo `src/interfaces/authUser.interface.ts` với interface `IAuthUser`:
  - `id: number`
  - `fullName: string`
  - `slug: string`
  - `email: string`
  - `avatar: string | null`
  - `coverPhoto: string | null`
  - `bio: string | null`
  - `isActive: boolean`

### 4. `src/contexts/AuthContext.tsx`
- `AuthProvider`: khi có token thì gọi `getMe()`.
- Cung cấp `currentUser`, `loading`, `refreshMe()`, `logout()`.
- Thêm hook `useAuth()`.
- Bọc provider trong `App.tsx`, nằm bên trong router.

### 5. Trang Login
- Dùng `loginUser`.
- Lưu cookie:
  - `accessToken`: 3 ngày
  - `refreshToken`: 7 ngày
  - `userId = String(user.id)`
  - `userSlug = user.slug`
- Sau khi đăng nhập, điều hướng tới `redirect` nếu có, ngược lại về `/`.
  - Chỉ chấp nhận `redirect` là path bắt đầu bằng `/` và **không** bắt đầu bằng `//` (để tránh open redirect).
- Ẩn nút "Đăng nhập Google" bằng một cờ, vì backend Java chưa hỗ trợ.
- Giữ nguyên giao diện.

### 6. Trang Register
- Gửi `fullName, email, password` (và `bio` nếu có). Không gửi `phone` nữa.
- Kiểm tra `confirmPassword` ở phía client.
- Đăng ký thành công thì chuyển về `/login`.

### 7. `layouts/default.tsx`
- Bỏ cách kiểm tra token cũ, thay bằng `verifyToken()` gọi qua `http`; interceptor tự lo việc refresh.
- Không có token thì chuyển tới `/login?redirect=…`.

### 8. Header
Nút đăng xuất:
1. Gọi `logout()`, bỏ qua nếu lỗi.
2. Xoá cookie.
3. Chuyển về `/login`.

### 9. `App.tsx`
- Chỉ gọi `socket.connect()` khi `VITE_LEGACY_SOCKET === "true"`.
- Mục đích: tránh lỗi tràn console vì backend Node không chạy.

### 10. Không xoá `services/auth.ts` cũ
Hai trang quên mật khẩu và đặt lại mật khẩu vẫn đang dùng file này; backend Java chưa có API tương ứng.

## Kiểm tra
- Đăng ký rồi đăng nhập bằng backend Java; cookie được lưu đúng.
- Reload trang vẫn giữ trạng thái đăng nhập.
- Đặt `JWT_EXPIRATION_MS_AC=60000` ở backend: sau 1 phút, request vẫn chạy nhờ tự refresh.
- Mở `/login?redirect=/meet` và đăng nhập: được chuyển về `/meet`.
- `npm run build` và `npm run lint` không có lỗi mới.

## Không làm trong task này
Không chuyển các trang bài viết, nhóm, chat, bạn bè sang backend Java.

Báo cáo theo §12.
