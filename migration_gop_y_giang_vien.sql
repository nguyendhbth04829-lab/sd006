-- =====================================================================
-- Simplain: sửa theo góp ý giảng viên
--   1. Trạng thái đơn: thêm GIAO_THAT_BAI, đổi tên DANG_XU_LY / HOAN_THANH
--   2. Trạng thái thanh toán riêng cho đơn (xác nhận thanh toán)
--   3. Bảng phí vận chuyển theo tỉnh/thành + phụ phí thu hộ COD
--   4. Sửa voucher có tên / mô tả không khớp mức giảm
--   5. Chỉ mục (index) tăng tốc truy vấn
-- Chạy được nhiều lần (idempotent). Ứng dụng cũng tự bổ sung phần 1-3 khi khởi động,
-- script này để cập nhật CSDL trực tiếp và để ghi vào báo cáo.
-- =====================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;

-- ---------------------------------------------------------------------
-- 0. Sao lưu bảng voucher trước khi sửa tên (chỉ tạo lần đầu)
-- ---------------------------------------------------------------------
IF OBJECT_ID('dbo._bk_ma_giam_gia_gop_y') IS NULL
    SELECT * INTO dbo._bk_ma_giam_gia_gop_y FROM dbo.ma_giam_gia;
GO

-- ---------------------------------------------------------------------
-- 1. Cột mới của đơn hàng
-- ---------------------------------------------------------------------
IF COL_LENGTH('dbo.don_hang', 'phi_thu_ho_cod') IS NULL
    ALTER TABLE dbo.don_hang ADD phi_thu_ho_cod DECIMAL(18,2) NULL;
IF COL_LENGTH('dbo.don_hang', 'trang_thai_thanh_toan') IS NULL
    ALTER TABLE dbo.don_hang ADD trang_thai_thanh_toan VARCHAR(30) NULL;
IF COL_LENGTH('dbo.don_hang', 'ngay_thanh_toan') IS NULL
    ALTER TABLE dbo.don_hang ADD ngay_thanh_toan DATETIME2 NULL;
GO

UPDATE dbo.don_hang SET phi_thu_ho_cod = 0 WHERE phi_thu_ho_cod IS NULL;

-- Đơn cũ: đã thanh toán nếu đã nhận hàng, bán tại quầy, hoặc có giao dịch cổng thanh toán thành công
UPDATE dh SET dh.trang_thai_thanh_toan =
    CASE WHEN tt.ma_trang_thai = 'HOAN_THANH' OR dh.loai_don_hang = 'TAI_QUAY'
           OR EXISTS (SELECT 1 FROM dbo.giao_dich_thanh_toan gd
                      WHERE gd.ma_don_hang_id = dh.id AND gd.trang_thai = 'THANH_CONG')
         THEN 'DA_THANH_TOAN' ELSE 'CHUA_THANH_TOAN' END
FROM dbo.don_hang dh
JOIN dbo.trang_thai_don_hang tt ON tt.id = dh.ma_trang_thai_id
WHERE dh.trang_thai_thanh_toan IS NULL;
GO

-- ---------------------------------------------------------------------
-- 2. Trạng thái đơn hàng
-- ---------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM dbo.trang_thai_don_hang WHERE ma_trang_thai = 'GIAO_THAT_BAI')
    INSERT dbo.trang_thai_don_hang (ma_trang_thai, ten_trang_thai, ma_mau_hex)
    VALUES ('GIAO_THAT_BAI', N'Giao thất bại', '#BE123C');

UPDATE dbo.trang_thai_don_hang SET ten_trang_thai = N'Đã xác nhận'  WHERE ma_trang_thai = 'DANG_XU_LY';
UPDATE dbo.trang_thai_don_hang SET ten_trang_thai = N'Đã nhận hàng' WHERE ma_trang_thai = 'HOAN_THANH';
GO

-- ---------------------------------------------------------------------
-- 3. Bảng phí vận chuyển theo tỉnh/thành (cửa hàng đặt tại Hà Nội)
--    Nội thành 20K | Miền Bắc 30K | Miền Trung 35K | Miền Nam 40K | Thu hộ COD +10K
-- ---------------------------------------------------------------------
IF OBJECT_ID('dbo.phi_van_chuyen_tinh_thanh') IS NULL
BEGIN
    CREATE TABLE dbo.phi_van_chuyen_tinh_thanh (
        id                BIGINT IDENTITY(1,1) PRIMARY KEY,
        tinh_thanh        NVARCHAR(100) NOT NULL CONSTRAINT UQ_phi_van_chuyen_tinh_thanh UNIQUE,
        vung              VARCHAR(20)   NOT NULL,
        phi_giao_hang     DECIMAL(18,2) NOT NULL,
        phi_thu_ho_cod    DECIMAL(18,2) NOT NULL,
        thoi_gian_du_kien NVARCHAR(50)  NULL
    );
END
GO

;WITH du_lieu (tinh_thanh, vung) AS (
    SELECT N'Hà Nội', 'NOI_THANH'
    UNION ALL SELECT v.t, 'MIEN_BAC' FROM (VALUES (N'Hải Phòng'),(N'Bắc Giang'),(N'Bắc Kạn'),(N'Bắc Ninh'),(N'Cao Bằng'),
        (N'Điện Biên'),(N'Hà Giang'),(N'Hà Nam'),(N'Hải Dương'),(N'Hòa Bình'),(N'Hưng Yên'),(N'Lai Châu'),(N'Lạng Sơn'),
        (N'Lào Cai'),(N'Nam Định'),(N'Ninh Bình'),(N'Phú Thọ'),(N'Quảng Ninh'),(N'Sơn La'),(N'Thái Bình'),(N'Thái Nguyên'),
        (N'Tuyên Quang'),(N'Vĩnh Phúc'),(N'Yên Bái')) v(t)
    UNION ALL SELECT v.t, 'MIEN_TRUNG' FROM (VALUES (N'Thanh Hóa'),(N'Nghệ An'),(N'Hà Tĩnh'),(N'Quảng Bình'),(N'Quảng Trị'),
        (N'Thừa Thiên Huế'),(N'Đà Nẵng'),(N'Quảng Nam'),(N'Quảng Ngãi'),(N'Bình Định'),(N'Phú Yên'),(N'Khánh Hòa'),
        (N'Ninh Thuận'),(N'Bình Thuận'),(N'Kon Tum'),(N'Gia Lai'),(N'Đắk Lắk'),(N'Đắk Nông'),(N'Lâm Đồng')) v(t)
    UNION ALL SELECT v.t, 'MIEN_NAM' FROM (VALUES (N'TP. Hồ Chí Minh'),(N'Cần Thơ'),(N'An Giang'),(N'Bà Rịa - Vũng Tàu'),
        (N'Bạc Liêu'),(N'Bến Tre'),(N'Bình Dương'),(N'Bình Phước'),(N'Cà Mau'),(N'Đồng Nai'),(N'Đồng Tháp'),(N'Hậu Giang'),
        (N'Kiên Giang'),(N'Long An'),(N'Sóc Trăng'),(N'Tây Ninh'),(N'Tiền Giang'),(N'Trà Vinh'),(N'Vĩnh Long')) v(t)
)
INSERT dbo.phi_van_chuyen_tinh_thanh (tinh_thanh, vung, phi_giao_hang, phi_thu_ho_cod, thoi_gian_du_kien)
SELECT d.tinh_thanh, d.vung,
       CASE d.vung WHEN 'NOI_THANH' THEN 20000 WHEN 'MIEN_BAC' THEN 30000 WHEN 'MIEN_TRUNG' THEN 35000 ELSE 40000 END,
       10000,
       CASE d.vung WHEN 'NOI_THANH' THEN N'1-2 ngày' WHEN 'MIEN_BAC' THEN N'2-3 ngày'
                   WHEN 'MIEN_TRUNG' THEN N'3-4 ngày' ELSE N'3-5 ngày' END
FROM du_lieu d
WHERE NOT EXISTS (SELECT 1 FROM dbo.phi_van_chuyen_tinh_thanh p WHERE p.tinh_thanh = d.tinh_thanh);
GO

-- ---------------------------------------------------------------------
-- 4. Voucher: tên / mô tả phải khớp mức giảm thực tế
--    Chỉ sửa dòng đang sai, dòng đã đúng giữ nguyên (chạy lại không đổi gì).
-- ---------------------------------------------------------------------
-- Hàm dựng chuỗi "Giảm 10% tối đa 50K cho đơn từ 200K" / "Giảm 30K cho đơn từ 100K"
;WITH v AS (
    SELECT id, ten_voucher, mo_ta,
        N'Giảm ' +
        CASE WHEN loai_giam_gia = 'PERCENT'
             THEN CAST(CAST(gia_tri_giam AS INT) AS NVARCHAR(10)) + N'%' +
                  CASE WHEN ISNULL(giam_toi_da, 0) > 0
                       THEN N' tối đa ' + CAST(CAST(giam_toi_da / 1000 AS INT) AS NVARCHAR(10)) + N'K' ELSE N'' END
             ELSE CAST(CAST(gia_tri_giam / 1000 AS INT) AS NVARCHAR(10)) + N'K' END +
        CASE WHEN ISNULL(gia_tri_don_toi_thieu, 0) > 0
             THEN N' cho đơn từ ' + CAST(CAST(gia_tri_don_toi_thieu / 1000 AS INT) AS NVARCHAR(10)) + N'K'
             ELSE N' cho mọi đơn hàng' END AS ten_dung,
        CASE WHEN LEN(ten_voucher) > 2 AND ten_voucher = REPLICATE(LEFT(ten_voucher, 1), LEN(ten_voucher)) THEN 1
             WHEN loai_giam_gia <> 'PERCENT' AND ten_voucher LIKE N'%[0-9][%]%' THEN 1
             ELSE 0 END AS ten_sai,
        CASE WHEN mo_ta IS NULL OR LTRIM(RTRIM(mo_ta)) = N'' THEN 1
             WHEN LEN(mo_ta) > 2 AND mo_ta = REPLICATE(LEFT(mo_ta, 1), LEN(mo_ta)) THEN 1
             ELSE 0 END AS mo_ta_sai
    FROM dbo.ma_giam_gia
)
UPDATE v SET
    ten_voucher = CASE WHEN ten_sai = 1 THEN ten_dung ELSE ten_voucher END,
    mo_ta       = CASE WHEN mo_ta_sai = 1 THEN ten_dung + N'. Áp dụng khi đặt hàng trực tuyến và tại quầy.' ELSE mo_ta END
WHERE ten_sai = 1 OR mo_ta_sai = 1;

-- FREESHIP30K là mã giảm 30K vào tổng đơn, không phải miễn phí vận chuyển hoàn toàn
UPDATE dbo.ma_giam_gia
SET ten_voucher = N'Hỗ trợ phí vận chuyển 30K',
    mo_ta = N'Giảm 30K vào tổng đơn để hỗ trợ phí vận chuyển.'
WHERE ma_code = 'FREESHIP30K' AND ten_voucher = N'Miễn phí vận chuyển 30K';
GO

-- ---------------------------------------------------------------------
-- 5. Chỉ mục tăng tốc
-- ---------------------------------------------------------------------
-- Cột khóa ngoại trong SQL Server không tự có index: thêm index cho các cột hay lọc/join
-- (ảnh & biến thể theo sản phẩm, chi tiết đơn theo đơn, đơn theo khách / trạng thái...)
IF OBJECT_ID('dbo.hinh_anh') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_hinh_anh_san_pham' AND object_id = OBJECT_ID('dbo.hinh_anh'))
    CREATE NONCLUSTERED INDEX IX_hinh_anh_san_pham ON dbo.hinh_anh (ma_san_pham_id, ma_bien_the_id);
IF OBJECT_ID('dbo.hinh_anh') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_hinh_anh_bien_the' AND object_id = OBJECT_ID('dbo.hinh_anh'))
    CREATE NONCLUSTERED INDEX IX_hinh_anh_bien_the ON dbo.hinh_anh (ma_bien_the_id);
IF OBJECT_ID('dbo.bien_the_san_pham') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_bien_the_san_pham_san_pham' AND object_id = OBJECT_ID('dbo.bien_the_san_pham'))
    CREATE NONCLUSTERED INDEX IX_bien_the_san_pham_san_pham ON dbo.bien_the_san_pham (ma_san_pham_id);
IF OBJECT_ID('dbo.san_pham') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_san_pham_danh_muc' AND object_id = OBJECT_ID('dbo.san_pham'))
    CREATE NONCLUSTERED INDEX IX_san_pham_danh_muc ON dbo.san_pham (ma_danh_muc_id);
IF OBJECT_ID('dbo.chi_tiet_don_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_chi_tiet_don_hang_don_hang' AND object_id = OBJECT_ID('dbo.chi_tiet_don_hang'))
    CREATE NONCLUSTERED INDEX IX_chi_tiet_don_hang_don_hang ON dbo.chi_tiet_don_hang (ma_don_hang_id);
IF OBJECT_ID('dbo.chi_tiet_don_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_chi_tiet_don_hang_bien_the' AND object_id = OBJECT_ID('dbo.chi_tiet_don_hang'))
    CREATE NONCLUSTERED INDEX IX_chi_tiet_don_hang_bien_the ON dbo.chi_tiet_don_hang (ma_bien_the_id);
IF OBJECT_ID('dbo.don_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_don_hang_khach_hang' AND object_id = OBJECT_ID('dbo.don_hang'))
    CREATE NONCLUSTERED INDEX IX_don_hang_khach_hang ON dbo.don_hang (ma_khach_hang_id, ngay_tao);
IF OBJECT_ID('dbo.don_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_don_hang_trang_thai_ngay' AND object_id = OBJECT_ID('dbo.don_hang'))
    CREATE NONCLUSTERED INDEX IX_don_hang_trang_thai_ngay ON dbo.don_hang (ma_trang_thai_id, ngay_tao);
IF OBJECT_ID('dbo.lich_su_trang_thai_don_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_lich_su_trang_thai_don_hang_don' AND object_id = OBJECT_ID('dbo.lich_su_trang_thai_don_hang'))
    CREATE NONCLUSTERED INDEX IX_lich_su_trang_thai_don_hang_don ON dbo.lich_su_trang_thai_don_hang (ma_don_hang_id);
IF OBJECT_ID('dbo.giao_dich_thanh_toan') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_giao_dich_thanh_toan_don_hang' AND object_id = OBJECT_ID('dbo.giao_dich_thanh_toan'))
    CREATE NONCLUSTERED INDEX IX_giao_dich_thanh_toan_don_hang ON dbo.giao_dich_thanh_toan (ma_don_hang_id);
IF OBJECT_ID('dbo.danh_gia_san_pham') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_danh_gia_san_pham_san_pham' AND object_id = OBJECT_ID('dbo.danh_gia_san_pham'))
    CREATE NONCLUSTERED INDEX IX_danh_gia_san_pham_san_pham ON dbo.danh_gia_san_pham (ma_san_pham_id);
IF OBJECT_ID('dbo.chi_tiet_gio_hang') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_chi_tiet_gio_hang_gio_hang' AND object_id = OBJECT_ID('dbo.chi_tiet_gio_hang'))
    CREATE NONCLUSTERED INDEX IX_chi_tiet_gio_hang_gio_hang ON dbo.chi_tiet_gio_hang (ma_gio_hang_id);
IF OBJECT_ID('dbo.bien_dong_diem') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_bien_dong_diem_khach_hang' AND object_id = OBJECT_ID('dbo.bien_dong_diem'))
    CREATE NONCLUSTERED INDEX IX_bien_dong_diem_khach_hang ON dbo.bien_dong_diem (ma_khach_hang_id);
IF OBJECT_ID('dbo.voucher_so_huu') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_voucher_so_huu_khach_hang' AND object_id = OBJECT_ID('dbo.voucher_so_huu'))
    CREATE NONCLUSTERED INDEX IX_voucher_so_huu_khach_hang ON dbo.voucher_so_huu (ma_khach_hang_id);
GO

PRINT N'Hoàn tất migration góp ý giảng viên.';
