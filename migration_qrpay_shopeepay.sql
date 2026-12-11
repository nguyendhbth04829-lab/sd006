-- =========================================================================================
-- CẤU HÌNH CỔNG THANH TOÁN QR PAY (VIETQR - VIETINBANK) & SHOPEEPAY (KIỂU NAPTHE.VN)
-- Chỉ bật kích hoạt: QR_PAY, SHOPEEPAY, COD (Online) và TIEN_MAT (POS tại quầy).
-- =========================================================================================

-- 1. Cổng QR Pay (VietinBank - VietQR 24/7)
IF EXISTS (SELECT 1 FROM phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'QR_PAY')
BEGIN
    UPDATE phuong_thuc_thanh_toan
    SET ten_phuong_thuc = N'QR Pay - Chuyển khoản VietQR (VietinBank)',
        la_truc_tuyen = 1,
        loai_cong = 'VIETQR',
        kich_hoat = 1,
        mo_ta = N'Quét mã VietQR qua ứng dụng Ngân hàng (VietinBank / Napas 247) để thanh toán tự động nhanh chóng.',
        bieu_tuong = 'fa-solid fa-qrcode text-[#005BAA]',
        cau_hinh = N'{"maNganHang":"970415","tenNganHang":"VietinBank","soTaiKhoan":"106886470388","tenChuTaiKhoan":"DO HUU BAO NGUYEN","chiNhanh":"CN TP HA NOI - HOI SO","cuPhapChuyenKhoan":"DH {maDonHang}","qrCodeUrl":"/uploads/qr-vietinbank-shop.jpg"}'
    WHERE ma_phuong_thuc = 'QR_PAY';
END
ELSE
BEGIN
    INSERT INTO phuong_thuc_thanh_toan (ma_phuong_thuc, ten_phuong_thuc, la_truc_tuyen, loai_cong, kich_hoat, mo_ta, bieu_tuong, cau_hinh)
    VALUES (
        'QR_PAY',
        N'QR Pay - Chuyển khoản VietQR (VietinBank)',
        1,
        'VIETQR',
        1,
        N'Quét mã VietQR qua ứng dụng Ngân hàng (VietinBank / Napas 247) để thanh toán tự động nhanh chóng.',
        'fa-solid fa-qrcode text-[#005BAA]',
        N'{"maNganHang":"970415","tenNganHang":"VietinBank","soTaiKhoan":"106886470388","tenChuTaiKhoan":"DO HUU BAO NGUYEN","chiNhanh":"CN TP HA NOI - HOI SO","cuPhapChuyenKhoan":"DH {maDonHang}","qrCodeUrl":"/uploads/qr-vietinbank-shop.jpg"}'
    );
END
GO

-- 2. Cổng Ví điện tử ShopeePay
IF EXISTS (SELECT 1 FROM phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'SHOPEEPAY')
BEGIN
    UPDATE phuong_thuc_thanh_toan
    SET ten_phuong_thuc = N'Ví ShopeePay (Quét mã QR / Ứng dụng Shopee)',
        la_truc_tuyen = 1,
        loai_cong = 'SHOPEEPAY',
        kich_hoat = 1,
        mo_ta = N'Quét mã QR bằng ứng dụng Shopee hoặc Ví ShopeePay để thanh toán tức thì và áp mã ưu đãi.',
        bieu_tuong = 'fa-solid fa-wallet text-[#EE4D2D]',
        cau_hinh = N'{"client_id":"SPPAY_SIMPLAIN_CLIENT","secret_key":"SPPAY_SECRET_KEY_2026","merchant_ext_id":"SIMPLAIN_MERCHANT_01","store_ext_id":"SIMPLAIN_STORE_01","endpoint":"https://api.uat.wallet.airpay.vn/v3/merchant-host/qr/create","ten_chu_vi":"DO HUU BAO NGUYEN","qr_raw":"00020101021138630010A000000727013300069704360119SPAY1262459285565400208QRIBFTTA53037045802VN6304AA81","qrCodeUrl":"/uploads/qr-shopeepay-shop.jpg"}'
    WHERE ma_phuong_thuc = 'SHOPEEPAY';
END
ELSE
BEGIN
    INSERT INTO phuong_thuc_thanh_toan (ma_phuong_thuc, ten_phuong_thuc, la_truc_tuyen, loai_cong, kich_hoat, mo_ta, bieu_tuong, cau_hinh)
    VALUES (
        'SHOPEEPAY',
        N'Ví ShopeePay (Quét mã QR / Ứng dụng Shopee)',
        1,
        'SHOPEEPAY',
        1,
        N'Quét mã QR bằng ứng dụng Shopee hoặc Ví ShopeePay để thanh toán tức thì và áp mã ưu đãi.',
        'fa-solid fa-wallet text-[#EE4D2D]',
        N'{"client_id":"SPPAY_SIMPLAIN_CLIENT","secret_key":"SPPAY_SECRET_KEY_2026","merchant_ext_id":"SIMPLAIN_MERCHANT_01","store_ext_id":"SIMPLAIN_STORE_01","endpoint":"https://api.uat.wallet.airpay.vn/v3/merchant-host/qr/create","ten_chu_vi":"DO HUU BAO NGUYEN","qr_raw":"00020101021138630010A000000727013300069704360119SPAY1262459285565400208QRIBFTTA53037045802VN6304AA81","qrCodeUrl":"/uploads/qr-shopeepay-shop.jpg"}'
    );
END
GO

-- 3. Đảm bảo COD và TIEN_MAT được bật
UPDATE phuong_thuc_thanh_toan SET kich_hoat = 1, loai_cong = 'COD' WHERE ma_phuong_thuc = 'COD';
UPDATE phuong_thuc_thanh_toan SET kich_hoat = 1, loai_cong = 'COD' WHERE ma_phuong_thuc = 'TIEN_MAT';

-- 4. Tạm ẩn các cổng cũ (VNPay, MoMo, ZaloPay, Chuyển khoản cũ)
UPDATE phuong_thuc_thanh_toan
SET kich_hoat = 0
WHERE ma_phuong_thuc NOT IN ('QR_PAY', 'SHOPEEPAY', 'COD', 'TIEN_MAT');
GO
