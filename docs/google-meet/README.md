# Bộ prompt làm tính năng họp trực tuyến "EduMeet" (giống Google Meet)

Mỗi file `Txx-*.md` là **một prompt độc lập** để giao cho AI lập trình. File `00-hop-dong-chung.md` là "hợp đồng chung": tên bảng, API, sự kiện và quy tắc. Nhờ file này, các task do nhiều phiên AI khác nhau làm vẫn ghép khớp với nhau.

## Cách dùng
1. **Mở AI ở thư mục gốc `edu-social-media-system/`** để AI thấy được cả 3 repo: `edu-social-media` (backend), `edu-social-media-frontend` (web người dùng) và `edu-social-media-admin` (trang quản trị). **Không** làm ở `social-media-fe`, đó là bản React cũ. Nên dùng công cụ AI đọc và sửa được code trong repo, ví dụ Claude Code, Cursor, Copilot Agent hay Windsurf.
2. **Mỗi task một phiên AI mới.** Có 2 cách giao việc:
   - Dán nội dung `00-hop-dong-chung.md`, rồi dán file task.
   - Hoặc gõ: *"Đọc `edu-social-media/docs/google-meet/00-hop-dong-chung.md` và `edu-social-media/docs/google-meet/T10-backend-csdl-cuoc-hop.md` rồi thực hiện T10."*
3. Nếu dùng AI dạng chat **không đọc được repo**, hãy dán thêm các file mẫu mà task nhắc tới, ví dụ `ClientGroupTaskServiceImpl.java`.
4. **Sau mỗi task:**
   - Chạy đúng các bước trong mục "Kiểm tra" của task.
   - Xem lại diff.
   - Commit. Mỗi repo là một git riêng; nên tạo nhánh `feature/meet` ở cả 3 repo.
5. Nếu AI đặt tên khác hợp đồng, yêu cầu sửa lại cho đúng. Nếu thật sự cần đổi, sửa file `00` trước khi làm các task sau.

## Thứ tự làm

| Đợt | Task | Repo | Cần xong trước | Xong thì thấy gì |
|---|---|---|---|---|
| **0. Nền móng** | T00 Hạ tầng LiveKit/Egress/MinIO | backend (docker) | – | `docker compose up` chạy, có bucket |
| | T01 Backend nền móng LiveKit | backend | T00 | Log "LiveKit OK", CORS đọc từ env |
| | T02 API hỗ trợ FE | backend | – | Nhóm theo slug, nhóm của tôi, tìm user |
| | T03 FE phiên đăng nhập và http client | fe | T02 | Reload vẫn đăng nhập, token tự làm mới |
| **1. Lõi họp (BE)** | T10 CSDL và phân quyền | backend | T01 | Flyway V7 chạy, test quyền xanh |
| | T11 API tạo link | backend | T10 | Có link `…/meet/abc-defg-hij` |
| | T12 Tham gia và session | backend | T11 | Lấy token vào phòng LiveKit được |
| | T13 Webhook và điểm danh | backend | T12 | Có dữ liệu điểm danh, xuất CSV |
| | T14 Realtime và phòng chờ | backend | T12 | "Yêu cầu tham gia" và duyệt qua STOMP |
| | T15 Điều khiển của host | backend | T12 | Tắt mic, mời ra, co-host, giơ tay |
| | T16 Mời, nhắc lịch, gọi | backend | T11, T14 | Mail kèm `.ics`, nhắc trước 10 phút, đổ chuông |
| | T17 Chat trong họp | backend | T12 | Chat qua data channel |
| **2. Giao diện (FE)** | T20 Trang `/meet` và tạo link | fe | T03, T11 | Trang giống Meet: họp mới / nhập mã |
| | T21 Realtime FE | fe | T03, T14 | Modal đổ chuông, toast lời mời |
| | T22 Màn hình chờ và tham gia | fe | T20, T21, T12, T14 | Vào được phòng (giao diện tạm) |
| | T23 Phòng họp | fe | T22 | Lưới video, trình bày, rời/kết thúc |
| | T24 Panel và tương tác | fe | T23, T15, T16, T17 | Mọi người / chat / giơ tay / cảm xúc / host |
| | T25 Tab "Họp" trong nhóm | fe | T20, T13 | Lớp học có lịch họp và điểm danh |
| **3. Ghi hình** | T30 Ghi hình (BE) | backend | T13, T14 | File MP4 trên MinIO |
| | T31 Ghi hình (FE) | fe | T23–T25, T30 | REC, xác nhận, xem lại |
| **4. Admin** | T40 API admin | backend | T13, T30 | API quản trị và thống kê |
| | T41 Trang admin | admin | T40 | Mục Meetings và Recordings, dashboard |
| **5. Nâng cao (chọn làm)** | T50 Hiệu ứng nền | fe | T23 | Làm mờ, thay nền |
| | T51 Phụ đề và chép lời | backend + fe | T24 | Phụ đề, file chép lời |
| | T52 Ghi chú AI (Gemini) | backend + fe | T51 hoặc T30 | Tóm tắt và việc cần làm sau buổi họp |
| | T53 Bình chọn và hỏi đáp | backend + fe | T24 | Poll và Q&A trong phòng |
| | T54 Phòng nhóm nhỏ | backend + fe | T24 | Breakout rooms |
| | T55 Gọi trực tiếp | fe | T21, T22, T16 | Gọi video đổ chuông |
| | T56 Khách không tài khoản | backend + fe | T14, T22, T24 | Khách xin vào bằng tên |
| **6. Phát hành** | T60 Production và kiểm thử | tất cả | đợt muốn phát hành | TURN, HTTPS, checklist bảo mật |

**Làm song song được:**
- T02 song song với T01.
- Sau T12: T13, T15, T17 làm song song được.
- T25 song song với T23.
- T40/T41 làm bất kỳ lúc nào sau T30.

**Các mốc chạy thử:**
- Sau T12: lấy token qua Postman rồi vào phòng bằng client LiveKit mẫu.
- Sau T24: dùng được như Google Meet cơ bản ngay trong app.
- Sau T31: có ghi hình.

**Ước lượng cho 1 người làm cùng AI:**
| Đợt | Thời gian |
|---|---|
| Đợt 0 | khoảng 1 tuần |
| Đợt 1 | khoảng 2 tuần |
| Đợt 2 | khoảng 2–3 tuần |
| Đợt 3 | khoảng 1 tuần |
| Đợt 4 | khoảng 1 tuần |
| Đợt 5 | 2–4 tuần, tuỳ số task chọn |

## Giả định đã chốt (đổi được: sửa file `00` trước khi làm)
1. **Backend Java là backend chính thức của web người dùng `edu-social-media-frontend` (Vue 3).**
   - T03 làm phiên đăng nhập và http client dùng chung cho mọi trang.
   - Trang chủ và phần bài viết trên trang hồ sơ còn dùng dữ liệu mẫu. Việc nối chúng với backend nằm ngoài bộ task này.
2. **Môi trường dev** chạy LiveKit bằng Docker. **Production** tự host (T60) hoặc dùng LiveKit Cloud.
3. **Bản ghi** lưu trên MinIO khi dev, S3 hoặc Cloudflare R2 khi chạy thật; giữ 90 ngày.
4. **Có cả hai loại họp:** họp trong nhóm/lớp (giáo viên và chủ nhóm là đồng tổ chức) và họp cá nhân.
5. **Thương hiệu:** giao diện theo phong cách Meet nhưng mang tên "EduMeet", **không dùng logo hay tên Google**.

## ⚠️ Việc cần làm ngay, ngoài code
File `edu-social-media/.env.example` đang chứa **email và app password Gmail thật**, và đã được đẩy lên GitHub.
1. Vào tài khoản Google, thu hồi app password đó.
2. Tạo app password mới và chỉ đặt trong `.env`.

T01 sẽ thay giá trị trong `.env.example` bằng giá trị mẫu. Tuy vậy, mật khẩu cũ vẫn còn trong lịch sử git, nên **bắt buộc phải thu hồi**.
