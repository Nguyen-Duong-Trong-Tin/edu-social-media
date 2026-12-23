# T03 · FE: phiên đăng nhập trên backend Java và http client dùng chung

> **Repo:** `edu-social-media-frontend` · **Cần xong trước:** backend chạy được (nên xong T02) · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem §1.2, §10.2, §11.

## Bối cảnh
- Trang đăng nhập và đăng ký đã gọi **backend Java** (`http://localhost:8081`), nhưng còn thiếu 4 phần mà tính năng họp cần:
  - địa chỉ API đang viết cứng trong code
  - token hết hạn thì mọi request đều lỗi, vì chưa tự refresh
  - chưa có "người dùng hiện tại" dùng chung cho mọi trang
  - trang cần đăng nhập chưa chặn người chưa đăng nhập
- Trang chủ và phần bài viết trên trang hồ sơ còn dùng dữ liệu mẫu. Nối chúng với backend nằm **ngoài phạm vi** task này.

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
- Thêm `VITE_API_BASE_URL`, `VITE_WS_URL` (theo §10.2) vào `.env.example`.
- Đọc chúng ở `src/configs/index.ts`, kèm giá trị mặc định cho máy dev.
- Khai báo kiểu cho các biến này trong `env.d.ts`.

### 2. `src/utils/session.ts`
Mọi thao tác với cookie phiên nằm ở file này:
- `getAccessToken()`, `getRefreshToken()`, `saveAccessToken(accessToken)`, `clearSession()`.
- `saveSession(accessToken, refreshToken)`: hai cookie đều sống 7 ngày, bằng refresh token.
- `getLoginUrl()`: `/login?redirect=` kèm trang hiện tại.
- `getSafeRedirect(redirect)`: chỉ chấp nhận path bắt đầu bằng `/` và **không** bắt đầu bằng `//` hay `/\` (để tránh open redirect); còn lại trả `/`.

### 3. `src/apis/index.ts`
- axios instance có `baseURL = VITE_API_BASE_URL`.
- Request interceptor: gắn `Authorization: Bearer <cookie accessToken>`.
- Response interceptor, khi gặp 401 (trừ chính request login/refresh):
  1. Gọi `POST /v1/auth/refresh-token`. Nếu nhiều request cùng bị 401 thì **dùng chung một promise refresh**.
  2. Lưu cookie `accessToken` mới.
  3. Gửi lại request ban đầu **1 lần**.
- Nếu refresh thất bại:
  - Backend trả 4xx, nghĩa là phiên đã hết: gọi `clearSession()` rồi chuyển tới `getLoginUrl()`.
  - Lỗi mạng hoặc 5xx: **giữ** phiên, chỉ báo lỗi cho request đó.
- Response có `status = 0` phải tính là lỗi mạng. Firefox trả về như vậy khi người dùng rời trang giữa chừng, và axios coi đó là thành công.
- Export `http.get/post/put/patch/delete` (trả thẳng body) và `downloadApi(url, tên dự phòng)` để tải file.

### 4. `src/apis/auth.ts`
- Các hàm: `loginUserAuthApi`, `registerAuthApi`, `meUserAuthApi`, `verifyTokenAuthApi`, `logoutAuthApi`.
- Kiểu dữ liệu ở `src/interfaces/auth.ts`; người dùng là `IUser` trong `src/interfaces/users.ts`:
  - `id: number`
  - `fullName: string`
  - `slug: string`
  - `email: string`
  - `avatar: string | null`
  - `coverPhoto: string | null`
  - `bio: string | null`
  - `isActive: boolean`

### 5. `useAuth()`
- Dữ liệu nằm ở Vuex module `src/stores/modules/auth.ts`; các trang chỉ dùng composable `src/composables/useAuth.ts`.
- Cung cấp `currentUser`, `isLoading`, `setCurrentUser(user)`, `refreshMe()`, `logout()`.
- `App.vue` gọi `refreshMe()` một lần khi mở app; có token thì gọi `meUserAuthApi`.

### 6. Trang đăng nhập: `src/views/login/LoginView.vue`
- Gọi `loginUserAuthApi`, rồi `saveSession` và `setCurrentUser`.
- Sau khi đăng nhập, điều hướng tới `getSafeRedirect(route.query.redirect)`.
- Giữ nguyên giao diện.

### 7. Trang đăng ký: `src/views/register/RegisterView.vue`
- Gửi `fullName, email, password` (và `bio` nếu có).
- Kiểm tra `confirmPassword` ở phía client.
- Đăng ký thành công thì chuyển về `/login`, giữ nguyên `redirect` nếu có.

### 8. Chặn trang: `src/router/index.ts`
- Các trang cần đăng nhập là route con của `DefaultLayout`, nơi có `meta: { requiresAuth: true }`.
- Trong `router.beforeEach`:
  - Trang cần đăng nhập mà không có token: chuyển tới `/login?redirect=…`.
  - Đã có token mà mở `/login` hoặc `/register`: chuyển tới `redirect` nếu có, ngược lại về `/`.

### 9. Header: `src/components/app/AccountMenu.vue`
Nút đăng xuất gọi `logout()` của `useAuth()`:
1. Gọi `logoutAuthApi`, bỏ qua nếu lỗi.
2. Xoá cookie và người dùng hiện tại.
3. Chuyển về `/login`.

## Kiểm tra
- Đăng ký rồi đăng nhập; cookie được lưu đúng.
- Reload trang vẫn giữ trạng thái đăng nhập.
- Đặt `JWT_EXPIRATION_MS_AC=60000` ở backend: sau 1 phút, request vẫn chạy nhờ tự refresh.
- Chưa đăng nhập mà mở `/profile`: được chuyển tới `/login?redirect=/profile`, đăng nhập xong thì quay lại `/profile`.
- Mở `/login?redirect=//example.com` và đăng nhập: về trang chủ, không ra khỏi app.
- Tắt backend rồi tải lại trang: vẫn giữ phiên, bật lại backend là dùng tiếp được.
- `npm run build`, `npx oxlint .` và `npx eslint .` không có lỗi mới.

## Không làm trong task này
Không nối trang chủ và phần bài viết trên trang hồ sơ với backend.

Báo cáo theo §12.
