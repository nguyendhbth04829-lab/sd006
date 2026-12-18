-- =========================================================================
-- SIMPLAIN - MODULE GIAO CA (ca làm việc tại quầy, phiếu thu/chi, gắn ca vào đơn POS)
-- Tương thích: Microsoft SQL Server (database Simpl6). Chạy lại nhiều lần không lỗi.
-- Ứng dụng cũng tự tạo các ràng buộc này lúc khởi động (config/GiaoCaDataConfig.java).
-- =========================================================================
USE Simpl6;
GO
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- ============================== PHẦN LÊN (UP) ==============================

IF OBJECT_ID('ca_lam_viec', 'U') IS NULL
BEGIN
    CREATE TABLE ca_lam_viec (
        id                   BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        ma_ca                VARCHAR(30)   NOT NULL CONSTRAINT UQ_ca_lam_viec_ma_ca UNIQUE,
        trang_thai           VARCHAR(20)   NOT NULL,
        ma_nhan_vien_mo_id   BIGINT        NOT NULL,
        thoi_gian_mo         DATETIME2(6)  NOT NULL,
        tien_dau_ca          DECIMAL(18,2) NOT NULL,
        tien_ca_truoc_de_lai DECIMAL(18,2) NULL,
        ghi_chu_mo_ca        NVARCHAR(500) NULL,
        thoi_gian_dong       DATETIME2(6)  NULL,
        ma_nhan_vien_dong_id BIGINT        NULL,
        la_dong_ho           BIT           NOT NULL CONSTRAINT DF_ca_lam_viec_la_dong_ho DEFAULT 0,
        ly_do_dong_ho        NVARCHAR(500) NULL,
        chi_tiet_menh_gia    NVARCHAR(1000) NULL,
        tien_mat_thuc_dem    DECIMAL(18,2) NULL,
        tien_mat_dem_lan_dau DECIMAL(18,2) NULL,
        so_lan_nop_dem       INT           NOT NULL CONSTRAINT DF_ca_lam_viec_so_lan_nop_dem DEFAULT 0,
        tong_tien_mat_don    DECIMAL(18,2) NULL,
        tong_phieu_thu       DECIMAL(18,2) NULL,
        tong_phieu_chi       DECIMAL(18,2) NULL,
        tien_mat_ky_vong     DECIMAL(18,2) NULL,
        chenh_lech           DECIMAL(18,2) NULL,
        ly_do_chenh_lech     NVARCHAR(500) NULL,
        tien_de_lai_ket      DECIMAL(18,2) NULL,
        tien_nop_quy         DECIMAL(18,2) NULL,
        so_don_pos           INT           NULL,
        dt_tien_mat          DECIMAL(18,2) NULL,
        dt_qr_chuyen_khoan   DECIMAL(18,2) NULL,
        dt_shopeepay         DECIMAL(18,2) NULL,
        dt_khac              DECIMAL(18,2) NULL,
        tong_doanh_thu_pos   DECIMAL(18,2) NULL
    );
    PRINT N'-> Đã tạo bảng ca_lam_viec';
END;
GO

IF OBJECT_ID('phieu_thu_chi_ca', 'U') IS NULL
BEGIN
    CREATE TABLE phieu_thu_chi_ca (
        id                  BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        ma_phieu            VARCHAR(30)   NOT NULL CONSTRAINT UQ_phieu_thu_chi_ca_ma UNIQUE,
        ma_ca_lam_viec_id   BIGINT        NOT NULL,
        loai                VARCHAR(10)   NOT NULL,
        so_tien             DECIMAL(18,2) NOT NULL,
        ly_do               NVARCHAR(255) NOT NULL,
        ma_nhan_vien_tao_id BIGINT        NOT NULL,
        ngay_tao            DATETIME2(6)  NOT NULL
    );
    PRINT N'-> Đã tạo bảng phieu_thu_chi_ca';
END;
GO

-- Cột nullable, không default: chỉ sửa metadata, không khóa lâu bảng don_hang, không backfill đơn cũ
IF COL_LENGTH('don_hang', 'ma_ca_lam_viec_id') IS NULL
BEGIN
    ALTER TABLE don_hang ADD ma_ca_lam_viec_id BIGINT NULL;
    PRINT N'-> Đã thêm cột don_hang.ma_ca_lam_viec_id';
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_ca_lam_viec_dang_mo' AND object_id = OBJECT_ID('ca_lam_viec')) CREATE UNIQUE NONCLUSTERED INDEX UX_ca_lam_viec_dang_mo ON ca_lam_viec(trang_thai) WHERE trang_thai = 'DANG_MO';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_ca_lam_viec_nv_mo' AND object_id = OBJECT_ID('ca_lam_viec')) CREATE NONCLUSTERED INDEX IX_ca_lam_viec_nv_mo ON ca_lam_viec(ma_nhan_vien_mo_id, thoi_gian_mo);
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_trang_thai') ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_trang_thai CHECK (trang_thai IN ('DANG_MO','DA_DONG'));
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_tien_dau_ca') ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_tien_dau_ca CHECK (tien_dau_ca >= 0);
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_de_lai_ket') ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_de_lai_ket CHECK (tien_de_lai_ket IS NULL OR (tien_de_lai_ket >= 0 AND tien_de_lai_ket <= tien_mat_thuc_dem));
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_ca_lam_viec_nv_mo') ALTER TABLE ca_lam_viec ADD CONSTRAINT FK_ca_lam_viec_nv_mo FOREIGN KEY (ma_nhan_vien_mo_id) REFERENCES nhan_vien(id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_ca_lam_viec_nv_dong') ALTER TABLE ca_lam_viec ADD CONSTRAINT FK_ca_lam_viec_nv_dong FOREIGN KEY (ma_nhan_vien_dong_id) REFERENCES nhan_vien(id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_phieu_thu_chi_ca_loai') ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT CK_phieu_thu_chi_ca_loai CHECK (loai IN ('THU','CHI'));
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_phieu_thu_chi_ca_so_tien') ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT CK_phieu_thu_chi_ca_so_tien CHECK (so_tien > 0);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_phieu_thu_chi_ca_ca') ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT FK_phieu_thu_chi_ca_ca FOREIGN KEY (ma_ca_lam_viec_id) REFERENCES ca_lam_viec(id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_phieu_thu_chi_ca_nv') ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT FK_phieu_thu_chi_ca_nv FOREIGN KEY (ma_nhan_vien_tao_id) REFERENCES nhan_vien(id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_phieu_thu_chi_ca_ca' AND object_id = OBJECT_ID('phieu_thu_chi_ca')) CREATE NONCLUSTERED INDEX IX_phieu_thu_chi_ca_ca ON phieu_thu_chi_ca(ma_ca_lam_viec_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_don_hang_ca_lam_viec') ALTER TABLE don_hang ADD CONSTRAINT FK_don_hang_ca_lam_viec FOREIGN KEY (ma_ca_lam_viec_id) REFERENCES ca_lam_viec(id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_don_hang_ma_ca_lam_viec_id' AND object_id = OBJECT_ID('don_hang')) CREATE NONCLUSTERED INDEX IX_don_hang_ma_ca_lam_viec_id ON don_hang(ma_ca_lam_viec_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_don_hang_ca_chi_pos') ALTER TABLE don_hang ADD CONSTRAINT CK_don_hang_ca_chi_pos CHECK (ma_ca_lam_viec_id IS NULL OR loai_don_hang = 'TAI_QUAY');
GO

-- ============================== PHẦN GỠ (DOWN) ==============================
-- Chạy tay khi cần gỡ module. PHẢI gỡ code module trước, nếu không ddl-auto=update sẽ tạo lại bảng.
-- Không đụng dữ liệu đơn hàng cũ (chỉ mất dữ liệu ca và phiếu thu/chi).
/*
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_don_hang_ca_chi_pos') ALTER TABLE don_hang DROP CONSTRAINT CK_don_hang_ca_chi_pos;
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_don_hang_ma_ca_lam_viec_id' AND object_id = OBJECT_ID('don_hang')) DROP INDEX IX_don_hang_ma_ca_lam_viec_id ON don_hang;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_don_hang_ca_lam_viec') ALTER TABLE don_hang DROP CONSTRAINT FK_don_hang_ca_lam_viec;
IF COL_LENGTH('don_hang', 'ma_ca_lam_viec_id') IS NOT NULL ALTER TABLE don_hang DROP COLUMN ma_ca_lam_viec_id;
IF OBJECT_ID('phieu_thu_chi_ca', 'U') IS NOT NULL DROP TABLE phieu_thu_chi_ca;
IF OBJECT_ID('ca_lam_viec', 'U') IS NOT NULL DROP TABLE ca_lam_viec;
GO
*/
