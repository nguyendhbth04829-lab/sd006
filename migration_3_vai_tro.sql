-- =====================================================================
-- Simplain: rút gọn còn 3 vai trò
--   Khách hàng (bảng khach_hang, đăng nhập ở trang bán hàng, không có vai trò CMS)
--   NHAN_VIEN  (gộp thu ngân tại quầy, chăm sóc khách hàng, nhập kho)
--   ADMIN      (toàn quyền)
-- Chạy được nhiều lần (idempotent). Có sao lưu trước khi sửa.
-- =====================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRAN;

-- 0. Sao lưu (chỉ tạo lần đầu)
IF OBJECT_ID('dbo._bk_vai_tro') IS NULL
    SELECT * INTO dbo._bk_vai_tro FROM dbo.vai_tro;
IF OBJECT_ID('dbo._bk_vai_tro_quyen_han') IS NULL
    SELECT * INTO dbo._bk_vai_tro_quyen_han FROM dbo.vai_tro_quyen_han;
IF OBJECT_ID('dbo._bk_nhan_vien_vai_tro') IS NULL
    SELECT id, ma_vai_tro_id INTO dbo._bk_nhan_vien_vai_tro FROM dbo.nhan_vien;

DECLARE @idAdmin BIGINT = (SELECT id FROM dbo.vai_tro WHERE ma_vai_tro = 'ADMIN');
IF @idAdmin IS NULL
BEGIN
    INSERT dbo.vai_tro (ma_vai_tro, ten_vai_tro, mo_ta, trang_thai)
    VALUES ('ADMIN', N'Quản trị viên', N'Toàn quyền cấu hình hệ thống', 1);
    SET @idAdmin = SCOPE_IDENTITY();
END
ELSE
    UPDATE dbo.vai_tro SET ten_vai_tro = N'Quản trị viên', mo_ta = N'Toàn quyền cấu hình hệ thống', trang_thai = 1
    WHERE id = @idAdmin;

-- 1. Vai trò NHAN_VIEN: dùng lại dòng CSKH (id 2) nếu chưa có NHAN_VIEN
DECLARE @idNV BIGINT = (SELECT id FROM dbo.vai_tro WHERE ma_vai_tro = 'NHAN_VIEN');
IF @idNV IS NULL
BEGIN
    SET @idNV = (SELECT id FROM dbo.vai_tro WHERE ma_vai_tro = 'CSKH');
    IF @idNV IS NOT NULL
        UPDATE dbo.vai_tro SET ma_vai_tro = 'NHAN_VIEN' WHERE id = @idNV;
    ELSE
    BEGIN
        INSERT dbo.vai_tro (ma_vai_tro, ten_vai_tro, mo_ta, trang_thai)
        VALUES ('NHAN_VIEN', N'Nhân viên', N'', 1);
        SET @idNV = SCOPE_IDENTITY();
    END
END
UPDATE dbo.vai_tro
SET ten_vai_tro = N'Nhân viên',
    mo_ta = N'Bán hàng tại quầy, xử lý đơn hàng, duyệt đổi trả, hỗ trợ khách hàng và nhập kho',
    trang_thai = 1
WHERE id = @idNV;

-- 2. Mọi nhân viên không phải ADMIN chuyển sang NHAN_VIEN
UPDATE dbo.nhan_vien SET ma_vai_tro_id = @idNV
WHERE ma_vai_tro_id NOT IN (@idAdmin, @idNV);

-- 3. Xóa các vai trò khác (CSKH, BAN_HANG, QUAN_LY_KHO, ...) và quyền của chúng
DELETE FROM dbo.vai_tro_quyen_han WHERE ma_vai_tro_id NOT IN (@idAdmin, @idNV);
DELETE FROM dbo.vai_tro WHERE id NOT IN (@idAdmin, @idNV);

-- 4. Đặt lại quyền
DELETE FROM dbo.vai_tro_quyen_han WHERE ma_vai_tro_id IN (@idAdmin, @idNV);
INSERT dbo.vai_tro_quyen_han (ma_vai_tro_id, ma_quyen)
SELECT @idAdmin, q FROM (VALUES ('DASHBOARD'),('SAN_PHAM'),('BAN_HANG_POS'),('DON_HANG'),('DOI_TRA'),
                               ('KHUYEN_MAI'),('THANH_TOAN'),('NOI_DUNG'),('KHACH_HANG'),('HE_THONG')) v(q);
INSERT dbo.vai_tro_quyen_han (ma_vai_tro_id, ma_quyen)
SELECT @idNV, q FROM (VALUES ('DASHBOARD'),('SAN_PHAM'),('BAN_HANG_POS'),('DON_HANG'),('DOI_TRA'),('KHACH_HANG')) v(q);

COMMIT;

SELECT v.id, v.ma_vai_tro, v.ten_vai_tro,
       (SELECT COUNT(*) FROM dbo.nhan_vien n WHERE n.ma_vai_tro_id = v.id) AS so_nhan_vien,
       (SELECT STRING_AGG(ma_quyen, ', ') FROM dbo.vai_tro_quyen_han q WHERE q.ma_vai_tro_id = v.id) AS quyen
FROM dbo.vai_tro v ORDER BY v.id;
