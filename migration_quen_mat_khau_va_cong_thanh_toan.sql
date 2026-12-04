-- =========================================================================================
-- BỔ SUNG DATABASE CHO TÍNH NĂNG:
-- Quên mật khẩu xác thực qua Gmail (Bảng: quen_mat_khau_otp)
-- =========================================================================================

IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'quen_mat_khau_otp')
BEGIN
    CREATE TABLE quen_mat_khau_otp (
        id BIGINT IDENTITY(1,1) PRIMARY KEY,
        email VARCHAR(150) NOT NULL,
        ma_otp VARCHAR(10) NOT NULL,
        loai_nguoi_dung VARCHAR(20) DEFAULT 'KHACH_HANG', -- KHACH_HANG hoặc NHAN_VIEN
        thoi_gian_tao DATETIME2 DEFAULT SYSDATETIME(),
        thoi_gian_het_han DATETIME2 NOT NULL,
        da_su_dung BIT DEFAULT 0,
        so_lan_sai INT DEFAULT 0
    );
    CREATE INDEX idx_quen_mat_khau_email ON quen_mat_khau_otp(email);
    PRINT 'Đã tạo bảng quen_mat_khau_otp thành công!';
END
GO
