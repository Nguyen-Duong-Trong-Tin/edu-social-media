# A01 · Backend: nền móng quản trị (nhật ký, cột khoá/xoá, tổng số dòng)

> **Repo:** `edu-social-media` · **Cần xong trước:** – · **Độ lớn:** M
> Dán kèm `00-hop-dong-chung.md`. Xem Q7, Q8, §2.1, §2.4, §3, §4.1.

## Mục tiêu
Có chỗ ghi lại mọi thao tác của admin, và có đủ cột dữ liệu cho các task sau.

## Việc cần làm
1. **Migration** §2.1, kèm các quyền của A01 (§2.4). Thêm field vào entity cho khớp. Cập nhật `sql.txt`.
2. **`ResponseSpecification.totalItems`**: thêm trường và điền ở **mọi** nơi đang build (cả client lẫn admin). Nên thêm hàm `ResponseSpecification.of(Page<?> page, List<T> items)` và thay các đoạn lặp lại.
3. **`services/AuditLogService`** (+Impl):
   - `record(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel, String detail)`
   - Tự lấy tài khoản từ `SecurityUtil.getPrincipal()` và IP từ request.
   - `recordSystem(...)` dùng cho job, `account_name = "Hệ thống"`.
   - Chạy trong transaction đang có (`Propagation.MANDATORY`), để thao tác lỗi thì nhật ký cũng không được ghi.
4. **Gắn nhật ký** vào các thao tác ghi đang có trong `services/admin/impls/*`: tạo, sửa, xoá, đổi vai trò, đổi quyền, kết thúc cuộc họp, xoá bản ghi. Với UPDATE, `detail` ghi **tên các trường đã đổi**. Không ghi mật khẩu, token.
5. **Xoá bởi admin** với 5 loại ở §2.1: ghi `deleted_at` và `deleted_by_account_id`. Phía người dùng tự xoá thì giữ như cũ, để hai cột này trống.
6. **`GET /v1/admin/audit-logs`** với bộ lọc và phân trang.

## Kiểm tra
- Flyway và `ddl-auto: validate` qua.
- Sửa một nhóm: có đúng 1 dòng nhật ký, đúng người và đúng IP.
- Thao tác bị rollback: không có dòng nhật ký.
- Test: nhật ký không bao giờ chứa mật khẩu.

## Không làm
Chưa làm khoá người dùng (A02), thùng rác (A03).
