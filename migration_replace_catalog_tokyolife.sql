-- =====================================================================================
-- Thay toàn bộ sản phẩm demo bằng bộ 94 SP thời trang (nguồn ảnh/giá: tokyolife.vn, đã đổi thương hiệu Simplain)
-- Ảnh: /images/san-pham-demo/*.webp (đóng gói trong src/main/resources/static, có trong Git)
-- PHẦN 1 chỉ chạy khi DB còn SP cũ (không phải SP-TL-*); PHẦN 2-3 dùng IF NOT EXISTS nên chạy lại không nhân đôi.
-- Backup trước khi chạy: BACKUP DATABASE Simpl6 TO DISK = '/var/opt/mssql/data/Simpl6_truoc_tokyolife.bak'
-- =====================================================================================
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

-- =====================================================================================
-- PHẦN 1: DỌN SẠCH SẢN PHẨM CŨ + DỮ LIỆU PHÁT SINH (theo thứ tự FK con -> cha)
-- =====================================================================================
IF EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham NOT LIKE 'SP-TL-%')
BEGIN
    BEGIN TRANSACTION;
    -- Giữ lịch sử điểm của khách, chỉ gỡ liên kết tới đơn sắp xóa
    UPDATE bien_dong_diem SET ma_don_hang_id = NULL WHERE ma_don_hang_id IS NOT NULL;
    -- Đổi trả + đánh giá (tham chiếu chi_tiet_don_hang / bien_the / san_pham)
    DELETE FROM chi_tiet_san_pham_doi_tra;
    DELETE FROM yeu_cau_doi_tra;
    DELETE FROM danh_gia_san_pham;
    -- Đơn hàng
    DELETE FROM chi_tiet_don_hang;
    DELETE FROM lich_su_trang_thai_don_hang;
    DELETE FROM giao_dich_thanh_toan;
    DELETE FROM don_hang;
    -- Giao ca (module mới a7dbd09)
    DELETE FROM phieu_thu_chi_ca;
    DELETE FROM ca_lam_viec;
    -- Hóa đơn chờ POS, giỏ hàng
    DELETE FROM chi_tiet_hoa_don_cho;
    DELETE FROM hoa_don_cho;
    DELETE FROM chi_tiet_gio_hang;
    -- Nhập hàng
    DELETE FROM chi_tiet_phieu_nhap_hang;
    DELETE FROM phieu_nhap_hang;
    -- Khuyến mãi gắn biến thể / sản phẩm (giữ nguyên goi_combo, flash_sale)
    DELETE FROM chi_tiet_flash_sale;
    DELETE FROM san_pham_trong_combo;
    -- Sản phẩm
    DELETE FROM san_pham_yeu_thich;
    DELETE FROM video_san_pham;
    DELETE FROM hinh_anh;
    DELETE FROM bien_the_san_pham;
    DELETE FROM san_pham;
    -- Tài khoản test của module giao ca
    DELETE FROM nhan_vien WHERE ten_dang_nhap = 'nv_test_gc';

    COMMIT TRANSACTION;
    PRINT N'Đã dọn sạch sản phẩm cũ và dữ liệu phát sinh';
END
GO

-- Danh mục rác / cây cũ đã tắt (xóa lá trước cha vì self-FK ma_danh_muc_cha)
DECLARE @rac TABLE (slug VARCHAR(255));
INSERT INTO @rac VALUES ('nguyen1'),('333'),('tat'),('ao-polo-nam'),('ao-thun-nam'),('ao-khoac-nam'),('vay-nu'),('dam-nu'),
    ('vi-bop'),('mu-non'),('thoi-trang-nam'),('ao-nam'),('quan-nam'),('thoi-trang-nu'),('ao-nu'),('quan-nu'),
    ('vi-va-balo'),('phu-kien'),('kinh');
DECLARE @xoa INT = 1;
WHILE @xoa > 0
BEGIN
    DELETE dm FROM danh_muc dm
    WHERE dm.duong_dan_slug IN (SELECT slug FROM @rac)
      AND NOT EXISTS (SELECT 1 FROM danh_muc con WHERE con.ma_danh_muc_cha = dm.id)
      AND NOT EXISTS (SELECT 1 FROM san_pham sp WHERE sp.ma_danh_muc_id = dm.id);
    SET @xoa = @@ROWCOUNT;
END
GO

-- Ẩn danh mục không có sản phẩm (TokyoLife không bán kính mắt / trang sức)
UPDATE danh_muc SET kich_hoat = 0
WHERE duong_dan_slug IN ('kinh-mat', 'dong-ho', 'vong-tay', 'day-chuyen', 'nhan', 'trang-suc');
GO

-- =====================================================================================
-- PHẦN 2: NẠP BỘ SẢN PHẨM MỚI SP-TL-001 .. SP-TL-107
-- =====================================================================================

IF NOT EXISTS (SELECT 1 FROM mau_sac WHERE ma_mau = '#2563EB') INSERT INTO mau_sac (ma_mau, ten_mau, kich_hoat) VALUES ('#2563EB', N'Xanh Dương', 1);
IF NOT EXISTS (SELECT 1 FROM mau_sac WHERE ma_mau = '#93C5FD') INSERT INTO mau_sac (ma_mau, ten_mau, kich_hoat) VALUES ('#93C5FD', N'Xanh Nhạt', 1);
IF NOT EXISTS (SELECT 1 FROM mau_sac WHERE ma_mau = '#7C3AED') INSERT INTO mau_sac (ma_mau, ten_mau, kich_hoat) VALUES ('#7C3AED', N'Tím', 1);
IF NOT EXISTS (SELECT 1 FROM mau_sac WHERE ma_mau = '#FACC15') INSERT INTO mau_sac (ma_mau, ten_mau, kich_hoat) VALUES ('#FACC15', N'Vàng', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Da bò thật', N'Da bò thật 100%, bền đẹp theo thời gian', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Da tổng hợp PU', N'Da tổng hợp PU / Suede mềm, dễ vệ sinh', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Nhựa EVA siêu nhẹ', N'Nhựa EVA đúc nguyên khối, siêu nhẹ, chống trơn', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Vải Rayon - Viscose mềm rủ', N'Sợi Rayon/Viscose mềm rủ, thoáng mát', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Len Acrylic pha Wool') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Len Acrylic pha Wool', N'Len Acrylic pha Wool giữ ấm', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Cotton pha Polyester', N'Cotton pha Polyester bền màu, ít nhăn', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Vải Polyester bền màu', N'Polyester/Nylon bền màu, nhanh khô', 1);
IF NOT EXISTS (SELECT 1 FROM chat_lieu WHERE ten_chat_lieu = N'Vải Mesh thoáng khí') INSERT INTO chat_lieu (ten_chat_lieu, mo_ta, kich_hoat) VALUES (N'Vải Mesh thoáng khí', N'Vải lưới Mesh thoáng khí', 1);
GO

-- SP-TL-001 | ao-thun | Áo thun dài tay nam cổ tròn giữ form
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-001')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-001', N'Áo thun dài tay nam cổ tròn giữ form', 'ao-thun-dai-tay-nam-co-tron-giu-form-tl001', N'100% Cotton', N'Regular Fit', N'Áo thun dài tay nam cổ tròn sở hữu phom dáng suông vừa vặn, thiết kế tối giản kết hợp chi tiết thêu tinh tế, mang đến vẻ ngoài thanh lịch, chỉn chu và hiện đại.
Áo thun dài tay nam được làm từ 100% Cotton cao cấp, bề mặt vải mềm mịn, thấm hút mồ hôi tốt, tạo cảm giác dễ chịu khi mặc.
Áo thun dài tay nam có khả năng giữ phom ổn định sau nhiều lần giặt, kết hợp chất vải thoáng khí, mang lại sự thoải mái suốt ngày dài.
Áo thun dài tay nam phù hợp đi làm, đi học hoặc dạo phố. Dễ dàng phối cùng quần jeans, quần âu hoặc khoác thêm áo ngoài trong những ngày giao mùa.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 399000, 1, 1, DATEADD(HOUR, -2, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-nau.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-001-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-001-TRG-S', 'BC-TL-001-TRG-S', 51, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-001-TRG-M', 'BC-TL-001-TRG-M', 17, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-001-TRG-L', 'BC-TL-001-TRG-L', 43, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-001-TRG-XL', 'BC-TL-001-TRG-XL', 59, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-001-NVY-S', 'BC-TL-001-NVY-S', 39, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-001-NVY-M', 'BC-TL-001-NVY-M', 41, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-001-NVY-L', 'BC-TL-001-NVY-L', 49, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-001-NVY-XL', 'BC-TL-001-NVY-XL', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-001-NAU-S', 'BC-TL-001-NAU-S', 26, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-001-NAU-M', 'BC-TL-001-NAU-M', 34, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-001-NAU-L', 'BC-TL-001-NAU-L', 44, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-001-NAU-XL', 'BC-TL-001-NAU-XL', 52, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-001-nau.webp', 1, 1);
END
GO
-- SP-TL-002 | ao-thun | Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-002')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-002', N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', 'ao-thun-nam-dai-tay-ultra-comfort-co-cao-2-5cm-tl002', N'95% Modal, 5% spandex', N'Regular Fit', N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm với chất liệu vải thun cao cấp co giãn tối đa, đem tới trải nghiệm mùa đông ấm áp.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 490000, 0, 1, DATEADD(HOUR, -9, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Modal Sợi Sồi Sinh Học'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-002-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-002-DEN-S', 'BC-TL-002-DEN-S', 23, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-002-DEN-M', 'BC-TL-002-DEN-M', 24, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-002-DEN-L', 'BC-TL-002-DEN-L', 40, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-002-DEN-XL', 'BC-TL-002-DEN-XL', 40, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-002-DEN-2XL', 'BC-TL-002-DEN-2XL', 38, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-002-XAM-S', 'BC-TL-002-XAM-S', 53, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-002-XAM-M', 'BC-TL-002-XAM-M', 39, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-002-XAM-L', 'BC-TL-002-XAM-L', 3, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-002-XAM-XL', 'BC-TL-002-XAM-XL', 22, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-002-XAM-2XL', 'BC-TL-002-XAM-2XL', 59, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-002-NVY-S', 'BC-TL-002-NVY-S', 8, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-002-NVY-M', 'BC-TL-002-NVY-M', 52, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-002-NVY-L', 'BC-TL-002-NVY-L', 0, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-002-NVY-XL', 'BC-TL-002-NVY-XL', 53, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-002-NVY-2XL', 'BC-TL-002-NVY-2XL', 21, 490000, 294000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-002-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-003 | ao-thun | Áo thun nữ tay dài dáng ôm cổ leo thời trang
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-003')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-003', N'Áo thun nữ tay dài dáng ôm cổ leo thời trang', 'ao-thun-nu-tay-dai-dang-om-co-leo-thoi-trang-tl003', N'97% Polyester, 3% Spandex', N'Slim Fit', N'ĐẶC ĐIỂM SẢN PHẨM
- Áo tay dài cổ leo dáng ôm là sự kết hợp hoàn hảo giữa phong cách trẻ trung
- Với chất liệu vải cotton, mang lại độ mềm mại giúp bạn luôn thoải mái suốt cả ngày dài.
- Kiểu dáng ôm sát vừa vặn dễ dàng tôn lên vóc dáng, bạn có thể mix cùng quần jeans, chân váy,... thích hợp diện đi làm, đi học, đi chơi...
- Đây là lựa chọn lý tưởng cho những ai yêu thích phong cách basic, năng động.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 149000, 0, 1, DATEADD(HOUR, -16, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Slim Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-tim.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-xanh-reu.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-xanh-nhat.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-den.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-003-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-003-TIM-S', 'BC-TL-003-TIM-S', 59, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-003-TIM-M', 'BC-TL-003-TIM-M', 55, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-003-TIM-L', 'BC-TL-003-TIM-L', 31, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-003-TIM-XL', 'BC-TL-003-TIM-XL', 45, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-003-REU-S', 'BC-TL-003-REU-S', 5, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-003-REU-M', 'BC-TL-003-REU-M', 0, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-003-REU-L', 'BC-TL-003-REU-L', 1, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-003-REU-XL', 'BC-TL-003-REU-XL', 44, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-003-XNH-S', 'BC-TL-003-XNH-S', 60, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-003-XNH-M', 'BC-TL-003-XNH-M', 31, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-003-XNH-L', 'BC-TL-003-XNH-L', 36, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-003-XNH-XL', 'BC-TL-003-XNH-XL', 55, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-003-DEN-S', 'BC-TL-003-DEN-S', 53, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-003-DEN-M', 'BC-TL-003-DEN-M', 59, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-003-DEN-L', 'BC-TL-003-DEN-L', 37, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-003-DEN-XL', 'BC-TL-003-DEN-XL', 52, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-003-den.webp', 1, 1);
END
GO
-- SP-TL-004 | ao-thun | Áo thun nữ dài tay Ultra Comfort
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-004')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-004', N'Áo thun nữ dài tay Ultra Comfort', 'ao-thun-nu-dai-tay-ultra-comfort-tl004', N'95% Modal, 5% spandex', N'Regular Fit', N'Áo thun nữ dài tay Ultra Comfort Simplain - Giữ ấm mềm êm tôn dáng, tôn nét nữ tính nhẹ nhàng.
Thiết kế mỏng nhẹ, tôn dáng: Thiết kế cổ tròn trẻ trung kết hợp dáng ôm vừa vặn giúp tôn đường nét cơ thể. Chất liệu mỏng nhẹ, dễ mặc và không tạo cảm giác cộm cấn khi phối nhiều lớp áo.
Lưu giữ hơi ấm hiệu quả: Thiết kế ôm vừa vặn giúp hạn chế thất thoát nhiệt lượng, mang đến cảm giác êm ái và thoải mái suốt mọi hoạt động.
Công nghệ giữ ấm hiện đại: Hỗ trợ ổn định thân nhiệt hiệu quả, mang lại sự ấm áp dễ chịu trong những ngày trời trở lạnh.
Co giãn thoải mái: Chất vải thun mềm mại, co giãn 4 chiều linh hoạt, giúp vận động dễ dàng và thoải mái.
Phối đồ đa năng, dễ dàng mix-match: Bảng màu đa dạng, phom gọn nhẹ giúp bạn thoải mái mặc riêng hay làm áo giữ nhiệt bên trong blazer, áo khoác.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 299000, 0, 1, DATEADD(HOUR, -23, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Modal Sợi Sồi Sinh Học'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-hong.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-004-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-004-TRG-S', 'BC-TL-004-TRG-S', 30, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-004-TRG-M', 'BC-TL-004-TRG-M', 18, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-004-TRG-L', 'BC-TL-004-TRG-L', 19, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-004-TRG-XL', 'BC-TL-004-TRG-XL', 53, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-004-TRG-2XL', 'BC-TL-004-TRG-2XL', 0, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-004-DEN-S', 'BC-TL-004-DEN-S', 21, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-004-DEN-M', 'BC-TL-004-DEN-M', 3, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-004-DEN-L', 'BC-TL-004-DEN-L', 41, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-004-DEN-XL', 'BC-TL-004-DEN-XL', 60, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-004-DEN-2XL', 'BC-TL-004-DEN-2XL', 37, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-004-HNG-S', 'BC-TL-004-HNG-S', 53, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-004-HNG-M', 'BC-TL-004-HNG-M', 16, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-004-HNG-L', 'BC-TL-004-HNG-L', 28, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-004-HNG-XL', 'BC-TL-004-HNG-XL', 39, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-004-HNG-2XL', 'BC-TL-004-HNG-2XL', 3, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-004-hong.webp', 1, 1);
END
GO
-- SP-TL-005 | ao-thun | Áo thun nữ giữ form Simplain TechWear dáng dài tay
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-005')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-005', N'Áo thun nữ giữ form Simplain TechWear dáng dài tay', 'ao-thun-nu-giu-form-simplain-techwear-dang-dai-tay-tl005', N'65% Cotton, 35% Polyester', N'Regular Fit', N'Áo thun giữ phom nữ dài tay Simplain TechWear cổ tròn sở hữu gam màu trẻ trung, dễ phối đồ phù hợp mặc hằng ngày trong những ngày se lạnh, mang đến vẻ ngoài năng động và thời trang.
Áo thun nữ dài tay cổ tròn thêu chim hạc Simplain sở hữu phom suông vừa vặn, tôn dáng, thêu chim hạc tinh tế, tạo nét thanh lịch, tối giản và dễ dàng phối hợp nhiều phong cách.
Áo thun nữ dài tay được làm từ 65% Cotton mềm mại, thoáng khí kết hợp 35% Polyester giúp giữ phom đẹp, hạn chế nhăn xù và bền form sau nhiều lần giặt.
Áo thun nữ giữ form dài tay dễ dàng mặc đơn khi đi làm, dạo phố hoặc phối lót giữ ấm nhẹ nhàng khi trời trở lạnh, phù hợp nhiều phong cách.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -30, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-hong.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-do-do.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-005-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-005-DEN-S', 'BC-TL-005-DEN-S', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-005-DEN-M', 'BC-TL-005-DEN-M', 36, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-005-DEN-L', 'BC-TL-005-DEN-L', 31, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-005-DEN-XL', 'BC-TL-005-DEN-XL', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-005-TRG-S', 'BC-TL-005-TRG-S', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-005-TRG-M', 'BC-TL-005-TRG-M', 53, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-005-TRG-L', 'BC-TL-005-TRG-L', 2, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-005-TRG-XL', 'BC-TL-005-TRG-XL', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-005-HNG-S', 'BC-TL-005-HNG-S', 57, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-005-HNG-M', 'BC-TL-005-HNG-M', 44, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-005-HNG-L', 'BC-TL-005-HNG-L', 22, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-005-HNG-XL', 'BC-TL-005-HNG-XL', 18, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-005-DDO-S', 'BC-TL-005-DDO-S', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-005-DDO-M', 'BC-TL-005-DDO-M', 2, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-005-DDO-L', 'BC-TL-005-DDO-L', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-005-DDO-XL', 'BC-TL-005-DDO-XL', 44, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-005-do-do.webp', 1, 1);
END
GO
-- SP-TL-006 | ao-thun | Áo thun nữ dáng suông cổ tròn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-006')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-006', N'Áo thun nữ dáng suông cổ tròn', 'ao-thun-nu-dang-suong-co-tron-tl006', N'63% Polyester, 37% Spandex', N'Relaxed Fit', N'Áo thun nữ Basic 40001215 sở hữu dáng suông vừa năng động trên nền vải Poly-Spandex siêu co giãn giữ form tốt, mang lại sự thoải mái tuyệt đối cho phái đẹp từ công sở ra phố thị.
Thiết kế dáng suông vừa và cổ tròn gọn gàng. Kiểu dáng tối giản này giúp tôn lên vóc dáng tự nhiên, mang lại cho phái đẹp diện mạo đầy trẻ trung và năng động.
Chất vải thun Poly-Spandex sở hữu độ siêu co giãn và khả năng thấm hút mồ hôi cực tốt. Đi cùng đường may tinh xảo, sản phẩm luôn bền màu, giữ form chuẩn mực và không lo bị bai dão sau nhiều lần giặt.
Sản phẩm cực kỳ linh hoạt để diện đi làm, đi chơi hay dạo phố. Áo dễ dàng phối cùng quần short, jeans hoặc chân váy, mang lại cảm giác nhẹ tênh và thoải mái vận động suốt ngày dài.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 299000, 0, 1, DATEADD(HOUR, -37, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-nau.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-006-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-006-TRG-S', 'BC-TL-006-TRG-S', 47, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-006-TRG-M', 'BC-TL-006-TRG-M', 33, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-006-TRG-L', 'BC-TL-006-TRG-L', 22, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-006-TRG-XL', 'BC-TL-006-TRG-XL', 28, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-006-TRG-2XL', 'BC-TL-006-TRG-2XL', 46, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-006-BE-S', 'BC-TL-006-BE-S', 52, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-006-BE-M', 'BC-TL-006-BE-M', 41, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-006-BE-L', 'BC-TL-006-BE-L', 40, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-006-BE-XL', 'BC-TL-006-BE-XL', 53, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-006-BE-2XL', 'BC-TL-006-BE-2XL', 1, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-006-DEN-S', 'BC-TL-006-DEN-S', 25, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-006-DEN-M', 'BC-TL-006-DEN-M', 53, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-006-DEN-L', 'BC-TL-006-DEN-L', 21, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-006-DEN-XL', 'BC-TL-006-DEN-XL', 39, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-006-DEN-2XL', 'BC-TL-006-DEN-2XL', 32, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-006-NAU-S', 'BC-TL-006-NAU-S', 0, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-006-NAU-M', 'BC-TL-006-NAU-M', 33, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-006-NAU-L', 'BC-TL-006-NAU-L', 52, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-006-NAU-XL', 'BC-TL-006-NAU-XL', 7, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-006-NAU-2XL', 'BC-TL-006-NAU-2XL', 48, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-006-nau.webp', 1, 1);
END
GO
-- SP-TL-007 | ao-polo | Áo polo nam kẻ ngang thoáng mát, co giãn linh hoạt
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-007')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-007', N'Áo polo nam kẻ ngang thoáng mát, co giãn linh hoạt', 'ao-polo-nam-ke-ngang-thoang-mat-co-gian-linh-hoat-tl007', N'50% Cotton, 50% Polyester', N'Regular Fit', N'Áo polo nam Simplain - trải nghiệm sự khác biệt – thoải mái, năng động và tinh tế trong từng chi tiết.
Thoáng mát và thấm hút vượt trội: Công nghệ vải siêu thoáng khí giúp mồ hôi thoát nhanh, giữ cơ thể luôn khô ráo.
Chống nhăn và kháng khuẩn tự nhiên: Giúp bạn tự tin cả ngày dài mà không lo mùi khó chịu.
Co giãn linh hoạt – ôm dáng vừa vặn: Chất liệu vải thun mềm mại giúp bạn dễ dàng vận động mà vẫn giữ form chuẩn.
Dù là đi làm, đi chơi hay dạo phố, áo polo Simplain với thiết kế Regular Fit luôn mang đến vẻ ngoài gọn gàng, hiện đại và dễ phối đồ.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 1, 1, DATEADD(HOUR, -44, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-trang.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-007-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-007-DEN-S', 'BC-TL-007-DEN-S', 45, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-007-DEN-M', 'BC-TL-007-DEN-M', 7, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-007-DEN-L', 'BC-TL-007-DEN-L', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-007-DEN-XL', 'BC-TL-007-DEN-XL', 24, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-007-DEN-2XL', 'BC-TL-007-DEN-2XL', 31, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-007-XAM-S', 'BC-TL-007-XAM-S', 58, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-007-XAM-M', 'BC-TL-007-XAM-M', 15, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-007-XAM-L', 'BC-TL-007-XAM-L', 36, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-007-XAM-XL', 'BC-TL-007-XAM-XL', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-007-XAM-2XL', 'BC-TL-007-XAM-2XL', 35, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-007-TRG-S', 'BC-TL-007-TRG-S', 46, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-007-TRG-M', 'BC-TL-007-TRG-M', 16, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-007-TRG-L', 'BC-TL-007-TRG-L', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-007-TRG-XL', 'BC-TL-007-TRG-XL', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-007-TRG-2XL', 'BC-TL-007-TRG-2XL', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-007-REU-S', 'BC-TL-007-REU-S', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-007-REU-M', 'BC-TL-007-REU-M', 33, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-007-REU-L', 'BC-TL-007-REU-L', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-007-REU-XL', 'BC-TL-007-REU-XL', 52, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-007-REU-2XL', 'BC-TL-007-REU-2XL', 59, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-007-xanh-reu.webp', 1, 1);
END
GO
-- SP-TL-008 | ao-polo | Áo Polo nam viền cổ tinh tế
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-008')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), NULL, 'SP-TL-008', N'Áo Polo nam viền cổ tinh tế', 'ao-polo-nam-vien-co-tinh-te-tl008', N'50% Cotton, 50% Polyester', N'Regular Fit', N'Áo Polo Regular Fit màu Beige thanh lịch viền cổ tinh tế tôn dáng chỉn chu hiện đại, chất vải Cotton pha Poly cao cấp thoáng khí thấm hút tốt ít nhăn giữ form bền bỉ không tốn công là ủi, dễ dàng phối cùng quần Tây đi làm hay quần Shorts dạo phố.
Polo Regular Fit sở hữu form suông vừa vặn tôn dáng cùng sắc Beige thanh lịch kết hợp viền cổ tinh tế, mang lại diện mạo chỉn chu và hiện đại cho phái mạnh.
Áo polo nam ít nhăn này được may từ chất vải Cotton và Poly cao cấp mềm mại, thoáng khí và thấm hút mồ hôi tốt, đặc biệt giữ form bền bỉ và hạn chế nhăn tối đa giúp tiết kiệm thời gian là ủi.
Áo thun có cổ nam công sở cực kỳ linh hoạt cho mọi điểm đến, lịch lãm nơi làm việc khi phối cùng quần Tây và năng động khi dạo phố cùng quần Shorts.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -51, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-be.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-008-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-008-XNH-S', 'BC-TL-008-XNH-S', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-008-XNH-M', 'BC-TL-008-XNH-M', 58, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-008-XNH-L', 'BC-TL-008-XNH-L', 37, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-008-XNH-XL', 'BC-TL-008-XNH-XL', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-008-XNH-2XL', 'BC-TL-008-XNH-2XL', 28, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-008-NVY-S', 'BC-TL-008-NVY-S', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-008-NVY-M', 'BC-TL-008-NVY-M', 8, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-008-NVY-L', 'BC-TL-008-NVY-L', 33, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-008-NVY-XL', 'BC-TL-008-NVY-XL', 53, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-008-NVY-2XL', 'BC-TL-008-NVY-2XL', 20, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-008-BE-S', 'BC-TL-008-BE-S', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-008-BE-M', 'BC-TL-008-BE-M', 35, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-008-BE-L', 'BC-TL-008-BE-L', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-008-BE-XL', 'BC-TL-008-BE-XL', 47, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-008-BE-2XL', 'BC-TL-008-BE-2XL', 31, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-008-be.webp', 1, 1);
END
GO
-- SP-TL-009 | ao-polo | Áo polo nam cổ khoá kéo zip trẻ trung, lịch lãm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-009')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), NULL, 'SP-TL-009', N'Áo polo nam cổ khoá kéo zip trẻ trung, lịch lãm', 'ao-polo-nam-co-khoa-keo-zip-tre-trung-lich-lam-tl009', N'70% Cotton, 30% Polyester', N'Regular Fit', N'Áo Polo Zipper Simplain dáng suông vừa vặn nổi bật với thiết kế khóa kéo kim loại và cổ viền kẻ hiện đại sở hữu chất vải Cotton pha Polyester đanh mịn thoáng khí ít nhăn, mang lại diện mạo lịch lãm, chỉn chu cho phái mạnh tự tin diện đi làm hay dạo phố.
Áo có cổ nam Simplain sở hữu dáng suông vừa vặn giúp tôn phom dáng tự nhiên, nổi bật với điểm nhấn khóa kéo kim loại và cổ bẻ họa tiết viền kẻ mang lại diện mạo hiện đại, lịch lãm cho phái mạnh.
Áo polo nam ứng dụng chất vải Cotton pha Polyester cao cấp thoáng khí thấm hút tốt, mang đến mặt vải đanh mịn giúp giữ phom bền bỉ và hạn chế nhăn nhàu hiệu quả sau nhiều lần giặt.
Áo thun cổ bẻ khóa kéo là item linh hoạt trong mọi bối cảnh từ chỉn chu nơi công sở cho đến thoải mái khi dạo phố, dễ dàng phối hợp hoàn hảo cùng quần Tây, Khaki hoặc Jeans.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -58, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-do.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-009-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-009-TRG-S', 'BC-TL-009-TRG-S', 24, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-009-TRG-M', 'BC-TL-009-TRG-M', 53, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-009-TRG-L', 'BC-TL-009-TRG-L', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-009-TRG-XL', 'BC-TL-009-TRG-XL', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-009-TRG-2XL', 'BC-TL-009-TRG-2XL', 38, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-009-DO-S', 'BC-TL-009-DO-S', 17, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-009-DO-M', 'BC-TL-009-DO-M', 45, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-009-DO-L', 'BC-TL-009-DO-L', 51, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-009-DO-XL', 'BC-TL-009-DO-XL', 44, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-009-DO-2XL', 'BC-TL-009-DO-2XL', 39, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-009-DEN-S', 'BC-TL-009-DEN-S', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-009-DEN-M', 'BC-TL-009-DEN-M', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-009-DEN-L', 'BC-TL-009-DEN-L', 52, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-009-DEN-XL', 'BC-TL-009-DEN-XL', 22, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-009-DEN-2XL', 'BC-TL-009-DEN-2XL', 48, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-009-XDG-S', 'BC-TL-009-XDG-S', 3, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-009-XDG-M', 'BC-TL-009-XDG-M', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-009-XDG-L', 'BC-TL-009-XDG-L', 48, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-009-XDG-XL', 'BC-TL-009-XDG-XL', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-009-XDG-2XL', 'BC-TL-009-XDG-2XL', 49, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-009-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-010 | ao-polo | Áo Polo nam phom dáng Regular fit
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-010')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), NULL, 'SP-TL-010', N'Áo Polo nam phom dáng Regular fit', 'ao-polo-nam-phom-dang-regular-fit-tl010', N'70% Cotton, 30% Polyester', N'Regular Fit', N'Áo Polo Form Regular là sự kết hợp hoàn hảo giữa chất liệu Cotton thuần khiết và phom dáng lịch lãm cho quý ông hiện đại.
Thiết kế Regular Fit chuẩn mực. Với dáng suông vừa vặn, mẫu áo không chỉ tôn lên phom người tự nhiên mà còn mang lại cảm giác thoải mái tuyệt đối. Đặc biệt, điểm nhấn nằm ở phần cổ bo viền tinh tế, giúp bạn hoàn thiện diện mạo chỉn chu nhưng vẫn đầy nét hiện đại.
Trải nghiệm chất liệu 100% Cotton tự nhiên. Nhờ ưu điểm bề mặt mềm mịn và khả năng thấm hút mồ hôi vượt trội, dòng vải này giúp làn da luôn được "thở". Chính vì thế, cơ thể bạn sẽ luôn giữ được sự mát mẻ, khô ráo bất chấp ngày dài năng động.
Linh hoạt tối đa trong mọi bối cảnh. Dù là vẻ lịch lãm nơi công sở hay phong cách năng động khi dạo phố, chiếc áo này đều đáp ứng trọn vẹn. Bạn có thể dễ dàng biến tấu khi phối cùng quần Tây hoặc Khaki để khẳng định gu thời trang tối giản mà sang trọng.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -65, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-vang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-010-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-010-XAM-S', 'BC-TL-010-XAM-S', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-010-XAM-M', 'BC-TL-010-XAM-M', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-010-XAM-L', 'BC-TL-010-XAM-L', 15, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-010-XAM-XL', 'BC-TL-010-XAM-XL', 50, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-010-XAM-2XL', 'BC-TL-010-XAM-2XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-010-VNG-S', 'BC-TL-010-VNG-S', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-010-VNG-M', 'BC-TL-010-VNG-M', 49, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-010-VNG-L', 'BC-TL-010-VNG-L', 45, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-010-VNG-XL', 'BC-TL-010-VNG-XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-010-VNG-2XL', 'BC-TL-010-VNG-2XL', 41, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-010-NVY-S', 'BC-TL-010-NVY-S', 48, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-010-NVY-M', 'BC-TL-010-NVY-M', 1, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-010-NVY-L', 'BC-TL-010-NVY-L', 60, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-010-NVY-XL', 'BC-TL-010-NVY-XL', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-010-NVY-2XL', 'BC-TL-010-NVY-2XL', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-010-XNH-S', 'BC-TL-010-XNH-S', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-010-XNH-M', 'BC-TL-010-XNH-M', 36, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-010-XNH-L', 'BC-TL-010-XNH-L', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-010-XNH-XL', 'BC-TL-010-XNH-XL', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-010-XNH-2XL', 'BC-TL-010-XNH-2XL', 51, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-010-xanh-nhat.webp', 1, 1);
END
GO
-- SP-TL-011 | ao-polo | Áo polo nam cổ bẻ, khoá kéo zip
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-011')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), NULL, 'SP-TL-011', N'Áo polo nam cổ bẻ, khoá kéo zip', 'ao-polo-nam-co-be-khoa-keo-zip-tl011', N'70% Cotton, 30% Polyester', N'Regular Fit', N'Áo polo nam 40004728 với form thiết kế modern Fit hiện đại là sự kết hợp giữa Regular Fit và Slim Fit, mang tới sự vừa vặn nhưng không quá ôm sát, giúp bạn thoải mái mỗi lần mặc.
Áo có cổ khóa kéo hiện đại, tinh giản. Diện mạo lịch lãm, trẻ trung cho quý ông thành thị.
Chất liệu vải cao cấp, bề mặt đanh mịn, thấm hút mồ hôi tức thì. Giữ form chuẩn, không nhăn nhàu, bền bỉ sau nhiều lần giặt.
Linh hoạt mọi hoàn cảnh. Chỉn chu nơi công sở, năng động khi dạo phố hoặc chơi Golf. Dễ dàng phối cùng quần Âu, Khaki.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -72, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-vang.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-011-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-011-TRG-S', 'BC-TL-011-TRG-S', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-011-TRG-M', 'BC-TL-011-TRG-M', 30, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-011-TRG-L', 'BC-TL-011-TRG-L', 39, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-011-TRG-XL', 'BC-TL-011-TRG-XL', 19, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-011-TRG-2XL', 'BC-TL-011-TRG-2XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-011-BE-S', 'BC-TL-011-BE-S', 38, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-011-BE-M', 'BC-TL-011-BE-M', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-011-BE-L', 'BC-TL-011-BE-L', 7, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-011-BE-XL', 'BC-TL-011-BE-XL', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-011-BE-2XL', 'BC-TL-011-BE-2XL', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-011-XAM-S', 'BC-TL-011-XAM-S', 48, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-011-XAM-M', 'BC-TL-011-XAM-M', 41, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-011-XAM-L', 'BC-TL-011-XAM-L', 29, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-011-XAM-XL', 'BC-TL-011-XAM-XL', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-011-XAM-2XL', 'BC-TL-011-XAM-2XL', 41, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-011-VNG-S', 'BC-TL-011-VNG-S', 46, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-011-VNG-M', 'BC-TL-011-VNG-M', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-011-VNG-L', 'BC-TL-011-VNG-L', 1, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-011-VNG-XL', 'BC-TL-011-VNG-XL', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-011-VNG-2XL', 'BC-TL-011-VNG-2XL', 26, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-011-vang.webp', 1, 1);
END
GO
-- SP-TL-012 | ao-polo | Áo Polo nam form Regular suông nhẹ tôn dáng
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-012')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-polo'), NULL, 'SP-TL-012', N'Áo Polo nam form Regular suông nhẹ tôn dáng', 'ao-polo-nam-form-regular-suong-nhe-ton-dang-tl012', N'64.6% Cotton, 35.4% Polyester', N'Relaxed Fit', N'Áo Polo nam 40004732 form Regular suông nhẹ tôn dáng cổ trụ tối giản thanh lịch hiện đại, chất vải Cotton pha Polyester cao cấp mềm mịn thoáng khí thấm hút nhanh hạn chế nhăn giữ form bền bỉ, dễ phối cùng quần Tây, Khaki hay Short đi làm và dạo phố mỗi ngày.
Áo Polo nam sở hữu form Regular suông nhẹ giúp tôn dáng tự nhiên, kết hợp thiết kế cổ trụ tối giản mang lại diện mạo thanh lịch và hiện đại trong từng đường nét.
Áo polo nam cotton poly này được may từ chất liệu Cotton pha Polyester cao cấp mềm mịn, bề mặt vải thoáng khí và thấm hút mồ hôi nhanh, giúp giữ form dáng bền bỉ cùng khả năng hạn chế tối đa nhăn nhàu sau khi giặt.
Áo thun có cổ nam công sở cực kỳ linh hoạt cho mọi lịch trình, giữ trọn vẻ chỉn chu nơi làm việc và thoải mái khi dạo phố, dễ dàng kết hợp cùng quần Tây, Khaki hoặc quần Short.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -79, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-012-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-012-XNH-S', 'BC-TL-012-XNH-S', 16, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-012-XNH-M', 'BC-TL-012-XNH-M', 37, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-012-XNH-L', 'BC-TL-012-XNH-L', 39, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-012-XNH-XL', 'BC-TL-012-XNH-XL', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-012-XNH-2XL', 'BC-TL-012-XNH-2XL', 19, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-012-BE-S', 'BC-TL-012-BE-S', 35, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-012-BE-M', 'BC-TL-012-BE-M', 22, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-012-BE-L', 'BC-TL-012-BE-L', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-012-BE-XL', 'BC-TL-012-BE-XL', 41, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-012-BE-2XL', 'BC-TL-012-BE-2XL', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-012-NVY-S', 'BC-TL-012-NVY-S', 49, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-012-NVY-M', 'BC-TL-012-NVY-M', 22, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-012-NVY-L', 'BC-TL-012-NVY-L', 2, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-012-NVY-XL', 'BC-TL-012-NVY-XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-012-NVY-2XL', 'BC-TL-012-NVY-2XL', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-012-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-013 | ao-so-mi | Áo sơ mi nam thanh lịch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-013')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-so-mi'), NULL, 'SP-TL-013', N'Áo sơ mi nam thanh lịch', 'ao-so-mi-nam-thanh-lich-tl013', N'100% cotton', N'Regular Fit', N'Áo sơ mi nam dài tay Simplain - Giữ phom phẳng phiu, phong thái lịch lãm.
Áo sơ mi nam dài tay Simplain tôn lên nét nam tính, thanh lịch nhờ phom dáng vừa vặn, hiện đại. Sở hữu chất vải hạn chế nhăn nhàu, giữ áo luôn phẳng phiu. Giúp các quý ông luôn tự tin, chuyên nghiệp và thu hút trong mọi ánh nhìn.
Áo sơ mi nam dài tay Simplain sở hữu phom dáng Regular Fit vừa vặn, gọn gàng. Thiết kế thanh lịch, tối giản mang lại diện mạo lịch lãm, hiện đại.
Áo sơ mi nam Simplain với chất liệu 100% Cotton mềm, thoáng, co giãn và thấm hút mồ hôi. Bề mặt vải hạn chế nhăn nhàu, giữ áo luôn phẳng phiu, thoáng mát suốt ngày dài.
Áo sơ mi nam Simplain phù hợp cho môi trường công sở, gặp gỡ đối tác hay dự sự kiện. Dễ dàng sơ vin cùng quần âu, kaki tạo phong thái chuyên nghiệp, chỉn chu.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 1, 1, DATEADD(HOUR, -86, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-013-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-013-XAM-S', 'BC-TL-013-XAM-S', 36, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-013-XAM-M', 'BC-TL-013-XAM-M', 2, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-013-XAM-L', 'BC-TL-013-XAM-L', 44, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-013-XAM-XL', 'BC-TL-013-XAM-XL', 16, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-013-TRG-S', 'BC-TL-013-TRG-S', 25, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-013-TRG-M', 'BC-TL-013-TRG-M', 30, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-013-TRG-L', 'BC-TL-013-TRG-L', 29, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-013-TRG-XL', 'BC-TL-013-TRG-XL', 56, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-013-trang.webp', 1, 1);
END
GO
-- SP-TL-014 | ao-so-mi | Áo Sơ mi nam hạn chế nhăn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-014')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-so-mi'), NULL, 'SP-TL-014', N'Áo Sơ mi nam hạn chế nhăn', 'ao-so-mi-nam-han-che-nhan-tl014', N'64% cotton, 36% polyester', N'Regular Fit', N'Sơ mi nam ngắn tay 40005822 ghi điểm với sắc xanh thanh lịch và chất vải Cotton pha hạn chế nhăn, mang lại diện mạo chỉn chu, phẳng phiu suốt ngày dài làm việc.
Sở hữu form Regular Fit vừa vặn cùng sắc xanh thanh lịch, chiếc Sơ mi nam 40005822 mang đến diện mạo vô cùng chỉn chu. Thiết kế ngắn tay hiện đại giúp phái mạnh luôn giữ được vẻ ngoài gọn gàng và phong độ trong mọi tình huống.
Nhờ sự kết hợp giữa Cotton và Polyester, chất vải không chỉ mềm mại, thấm hút tự nhiên mà còn hạn chế nhăn nhàu hiệu quả. Ưu điểm này giúp áo luôn phẳng phiu, co giãn linh hoạt và tiết kiệm tối đa thời gian là ủi mỗi ngày.
Sản phẩm là lựa chọn tối ưu cho môi trường công sở hoặc những buổi gặp gỡ đối tác quan trọng. Với khả năng giữ phom tốt, chiếc áo giúp bạn luôn tự tin và duy trì phong thái chuyên nghiệp từ sáng đến tối.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 549000, 0, 1, DATEADD(HOUR, -93, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-014-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-014-TRG-S', 'BC-TL-014-TRG-S', 30, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-014-TRG-M', 'BC-TL-014-TRG-M', 42, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-014-TRG-L', 'BC-TL-014-TRG-L', 19, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-014-TRG-XL', 'BC-TL-014-TRG-XL', 51, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-014-TRG-2XL', 'BC-TL-014-TRG-2XL', 0, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-014-XNH-S', 'BC-TL-014-XNH-S', 45, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-014-XNH-M', 'BC-TL-014-XNH-M', 19, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-014-XNH-L', 'BC-TL-014-XNH-L', 40, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-014-XNH-XL', 'BC-TL-014-XNH-XL', 33, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-014-XNH-2XL', 'BC-TL-014-XNH-2XL', 42, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-014-xanh-nhat.webp', 1, 1);
END
GO
-- SP-TL-015 | ao-so-mi | Áo sơ mi nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-015')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-so-mi'), NULL, 'SP-TL-015', N'Áo sơ mi nam', 'ao-so-mi-nam-tl015', N'55% Cotton, 45% Polyester', N'Regular Fit', N'Sơ mi nam 40004219 khẳng định phong cách lịch lãm với sắc xanh thanh lịch trên nền vải Cotton & Polyester thoáng khí, chống nhăn vượt trội giúp quý ông luôn chỉn chu ngày bận rộn.
Sở hữu dáng suông cùng thiết kế tay dài có túi ngực cổ điển. Sắc xanh thanh lịch và tôn da mang lại cho phái mạnh diện mạo vô cùng chỉn chu, vững chãi và thu hút.
Sự kết hợp giữa Cotton và Polyester giúp áo luôn thoáng khí và thấm hút mồ hôi tốt. Đặc biệt, chất vải có khả năng chống nhăn hiệu quả và giữ form bền bỉ, giúp bạn tiết kiệm tối đa thời gian là ủi mỗi sáng.
Cực kỳ lịch lãm nơi công sở và chuyên nghiệp khi gặp gỡ đối tác. Bạn có thể dễ dàng phối áo cùng quần tây hoặc khaki để tự tin xuất hiện trong mọi sự kiện quan trọng.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 0, 1, DATEADD(HOUR, -100, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-015-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-015-TRG-S', 'BC-TL-015-TRG-S', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-015-TRG-M', 'BC-TL-015-TRG-M', 27, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-015-TRG-L', 'BC-TL-015-TRG-L', 19, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-015-TRG-XL', 'BC-TL-015-TRG-XL', 43, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-015-TRG-2XL', 'BC-TL-015-TRG-2XL', 4, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-015-XDG-S', 'BC-TL-015-XDG-S', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-015-XDG-M', 'BC-TL-015-XDG-M', 46, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-015-XDG-L', 'BC-TL-015-XDG-L', 44, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-015-XDG-XL', 'BC-TL-015-XDG-XL', 1, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-015-XDG-2XL', 'BC-TL-015-XDG-2XL', 60, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-015-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-016 | ao-so-mi | Áo sơ mi nam Cổ tàu dáng suông kẻ sọc
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-016')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-so-mi'), NULL, 'SP-TL-016', N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', 'ao-so-mi-nam-co-tau-dang-suong-ke-soc-tl016', N'100% Cotton', N'Relaxed Fit', N'Áo sơ mi nam Cổ tàu 40004277 dáng suông kẻ sọc xanh nhạt trẻ trung lịch lãm chỉn chu, chất liệu vải thô 100% Cotton tự nhiên thoáng khí thấm hút mồ hôi vượt trội mềm mại giữ form chuẩn bền bỉ dễ chăm sóc, dễ dàng phối cùng quần Tây hay Khaki diện đi làm công sở và dạo phố mỗi ngày.
Áo sơ mi nam Cổ tàu sở hữu dáng suông hiện đại tinh giản kết hợp họa tiết kẻ sọc xanh nhạt trang nhã, mang lại diện mạo trẻ trung, lịch lãm và chỉn chu cho phái mạnh.
Áo sơ mi nam cổ tàu cotton 100% này được may từ chất liệu Cotton tự nhiên với nền vải thô thoáng khí, thấm hút mồ hôi vượt trội, bề mặt mềm mại giúp áo giữ chuẩn form dáng, bền bỉ và vô cùng dễ chăm sóc.
Áo sơ mi nam công sở cổ tàu cực kỳ linh hoạt trong mọi bối cảnh, mang đến vẻ ngoài lịch sự nơi công sở và phóng khoáng khi dạo phố, dễ dàng phối cùng quần Tây hoặc Khaki cho phong cách hoàn hảo mỗi ngày.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 499000, 0, 1, DATEADD(HOUR, -107, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-trang.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-016-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-016-XDG-S', 'BC-TL-016-XDG-S', 0, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-016-XDG-M', 'BC-TL-016-XDG-M', 57, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-016-XDG-L', 'BC-TL-016-XDG-L', 25, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-016-XDG-XL', 'BC-TL-016-XDG-XL', 19, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-016-XAM-S', 'BC-TL-016-XAM-S', 50, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-016-XAM-M', 'BC-TL-016-XAM-M', 0, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-016-XAM-L', 'BC-TL-016-XAM-L', 30, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-016-XAM-XL', 'BC-TL-016-XAM-XL', 20, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-016-DEN-S', 'BC-TL-016-DEN-S', 41, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-016-DEN-M', 'BC-TL-016-DEN-M', 34, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-016-DEN-L', 'BC-TL-016-DEN-L', 49, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-016-DEN-XL', 'BC-TL-016-DEN-XL', 0, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-016-TRG-S', 'BC-TL-016-TRG-S', 5, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-016-TRG-M', 'BC-TL-016-TRG-M', 20, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-016-TRG-L', 'BC-TL-016-TRG-L', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-016-TRG-XL', 'BC-TL-016-TRG-XL', 47, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-016-trang.webp', 1, 1);
END
GO
-- SP-TL-017 | ao-so-mi | Áo sơ mi nam Oxford tay ngắn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-017')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-so-mi'), NULL, 'SP-TL-017', N'Áo sơ mi nam Oxford tay ngắn', 'ao-so-mi-nam-oxford-tay-ngan-tl017', N'55% Cotton, 45% Polyester', N'Regular Fit', N'Áo sơ mi Oxford tay ngắn sở hữu phom suông hiện đại, thiết kế tối giản giúp tôn vẻ ngoài lịch lãm và trẻ trung cho phái mạnh.
Áo sơ mi nam Oxford kết hợp Cotton và Polyester vừa thoáng khí, thấm hút tốt, vừa bền màu, hạn chế nhăn và giữ form áo phẳng phiu suốt ngày dài.
Phù hợp cho môi trường công sở lẫn dạo phố cuối tuần, áo sơ mi nam Oxford cực kỳ dễ phối đồ, mang lại sự gọn gàng và linh hoạt.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 0, 1, DATEADD(HOUR, -114, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-017-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-017-XDG-S', 'BC-TL-017-XDG-S', 47, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-017-XDG-M', 'BC-TL-017-XDG-M', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-017-XDG-L', 'BC-TL-017-XDG-L', 20, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-017-XDG-XL', 'BC-TL-017-XDG-XL', 38, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-017-XDG-2XL', 'BC-TL-017-XDG-2XL', 54, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-017-TRG-S', 'BC-TL-017-TRG-S', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-017-TRG-M', 'BC-TL-017-TRG-M', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-017-TRG-L', 'BC-TL-017-TRG-L', 57, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-017-TRG-XL', 'BC-TL-017-TRG-XL', 35, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-017-TRG-2XL', 'BC-TL-017-TRG-2XL', 41, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-017-trang.webp', 1, 1);
END
GO
-- SP-TL-018 | ao-khoac | Áo khoác gió nam đa năng 4 mùa
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-018')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-khoac'), NULL, 'SP-TL-018', N'Áo khoác gió nam đa năng 4 mùa', 'ao-khoac-gio-nam-da-nang-4-mua-tl018', N'100% Polyester', N'Regular Fit', N'Áo khoác gió nam đa năng mang thiết kế dáng suông tối giản, nam tính kết hợp cùng chất liệu vải gió Polyester 2 lớp cản gió, kháng nước nhẹ, đem lại sự linh hoạt tối đa suốt 4 mùa và là lựa chọn hoàn hảo cho mọi hoạt động từ đi làm đến dã ngoại.
Áo khoác gió nam đa năng sở hữu form dáng suông hiện đại, gọn gàng cùng thiết kế tối giản, mang đến diện mạo nam tính và hoàn toàn phù hợp với mọi vóc dáng phái mạnh.
Chiếc áo khoác gió nam đa năng này được chế tác từ chất liệu vải gió 100% Polyester 2 lớp mang lại khả năng chống gió, kháng nước nhẹ, bền màu, không nhăn, kết hợp cùng hệ thống túi khóa kéo tiện lợi giúp bảo mật an toàn các vật dụng cá nhân.
Mẫu áo gió nam này chính là người bạn đồng hành lý tưởng suốt 4 mùa, mang tính ứng dụng linh hoạt từ chốn công sở đến dạo phố hay dã ngoại, ghi điểm nhờ thiết kế gọn nhẹ, vô cùng dễ dàng gấp gọn để mang theo hàng ngày.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 799000, 1, 1, DATEADD(HOUR, -121, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-018-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-018-XAM-S', 'BC-TL-018-XAM-S', 6, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-018-XAM-M', 'BC-TL-018-XAM-M', 56, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-018-XAM-L', 'BC-TL-018-XAM-L', 0, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-018-XAM-XL', 'BC-TL-018-XAM-XL', 42, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-018-XAM-2XL', 'BC-TL-018-XAM-2XL', 57, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-018-DEN-S', 'BC-TL-018-DEN-S', 31, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-018-DEN-M', 'BC-TL-018-DEN-M', 25, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-018-DEN-L', 'BC-TL-018-DEN-L', 20, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-018-DEN-XL', 'BC-TL-018-DEN-XL', 19, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-018-DEN-2XL', 'BC-TL-018-DEN-2XL', 4, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-018-NVY-S', 'BC-TL-018-NVY-S', 28, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-018-NVY-M', 'BC-TL-018-NVY-M', 54, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-018-NVY-L', 'BC-TL-018-NVY-L', 4, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-018-NVY-XL', 'BC-TL-018-NVY-XL', 50, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-018-NVY-2XL', 'BC-TL-018-NVY-2XL', 48, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-018-XDG-S', 'BC-TL-018-XDG-S', 8, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-018-XDG-M', 'BC-TL-018-XDG-M', 23, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-018-XDG-L', 'BC-TL-018-XDG-L', 27, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-018-XDG-XL', 'BC-TL-018-XDG-XL', 4, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-018-XDG-2XL', 'BC-TL-018-XDG-2XL', 37, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-018-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-019 | ao-khoac | Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-019')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-khoac'), NULL, 'SP-TL-019', N'Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao', 'ao-khoac-gio-nam-da-nang-vai-gio-2-lop-co-cao-tl019', N'100% Polyester', N'Regular Fit', N'Áo khoác gió đa năng mang thiết kế dáng suông tối giản, cổ bẻ thanh lịch kết hợp cùng chất liệu vải gió 2 lớp bền bỉ, cản bụi và chống nhăn, đem lại giải pháp trang phục linh hoạt, tôn lên vẻ ngoài nam tính cho nam giới hiện đại trong mọi hoạt động hàng ngày.
Áo khoác gió đa năng sở hữu form dáng suông cùng chi tiết cổ bẻ thanh lịch, nổi bật với đường nét thiết kế tối giản giúp tôn dáng, mang lại vẻ ngoài gọn gàng và vô cùng nam tính cho phái mạnh.
Chiếc áo khoác gió đa năng này được chế tác từ chất liệu vải gió 2 lớp bền bỉ, mang đến khả năng chống gió và cản bụi hiệu quả, kết hợp cùng bề mặt phẳng mịn không nhăn, trọng lượng nhẹ giúp giữ form dáng chuẩn chỉnh ngay cả sau nhiều lần giặt.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 799000, 0, 1, DATEADD(HOUR, -128, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-019-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-019-REU-S', 'BC-TL-019-REU-S', 46, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-019-REU-M', 'BC-TL-019-REU-M', 37, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-019-REU-L', 'BC-TL-019-REU-L', 1, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-019-REU-XL', 'BC-TL-019-REU-XL', 52, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-019-REU-2XL', 'BC-TL-019-REU-2XL', 57, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-019-DEN-S', 'BC-TL-019-DEN-S', 59, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-019-DEN-M', 'BC-TL-019-DEN-M', 2, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-019-DEN-L', 'BC-TL-019-DEN-L', 15, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-019-DEN-XL', 'BC-TL-019-DEN-XL', 24, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-019-DEN-2XL', 'BC-TL-019-DEN-2XL', 3, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-019-den.webp', 1, 1);
END
GO
-- SP-TL-020 | ao-khoac | Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-020')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-khoac'), NULL, 'SP-TL-020', N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', 'ao-khoac-dai-han-nam-sieu-day-am-ap-co-phien-ban-cho-nu-tl020', N'Vải chính: 100% polyester Vải lót: 100% nylon', N'Regular Fit', N'Áo Khoác Phao Nam Đại Hàn Siêu Dày - Lá Chắn Vững Chắc, Ấm Áp Cùng Em
Bất chấp cái rét đại hàn, chiếc áo khoác phao này là một pháo đài ấm áp, được thiết kế để bảo vệ bạn tuyệt đối. Đây là lựa chọn hoàn hảo để bạn giữ trọn phong độ và sự ấm áp, tự tin sải bước cùng người thương trong những ngày đông giá rét nhất.
Thiết kế chần bông trẻ trung: Sự kết hợp giữa phom dáng suông gọn và các đường chần bông tinh xảo tạo nên tổng thể trẻ trung, mạnh mẽ, chuẩn gu tối giản cho phái mạnh.
Thiết kế bảo vệ toàn diện: Mũ trùm đầu rộng rãi và cổ cao giúp ngăn gió lạnh xâm nhập, bảo vệ trọn vẹn vùng đầu và cổ của bạn.
Bề mặt cản gió, trượt nước: Lớp vải ngoài cao cấp giúp cản gió mạnh và trượt nước hiệu quả, giữ cho bạn luôn khô ráo và ấm cúng khi ở ngoài trời.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 1499000, 0, 1, DATEADD(HOUR, -135, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-020-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-020-BE-S', 'BC-TL-020-BE-S', 43, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-020-BE-M', 'BC-TL-020-BE-M', 20, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-020-BE-L', 'BC-TL-020-BE-L', 39, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-020-BE-XL', 'BC-TL-020-BE-XL', 7, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-020-BE-2XL', 'BC-TL-020-BE-2XL', 31, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-020-XAM-S', 'BC-TL-020-XAM-S', 45, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-020-XAM-M', 'BC-TL-020-XAM-M', 52, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-020-XAM-L', 'BC-TL-020-XAM-L', 29, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-020-XAM-XL', 'BC-TL-020-XAM-XL', 35, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-020-XAM-2XL', 'BC-TL-020-XAM-2XL', 0, 1499000, 899000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-020-xam.webp', 1, 1);
END
GO
-- SP-TL-021 | ao-khoac | Áo khoác gió nam đa năng 2 lớp cổ cao
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-021')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-khoac'), NULL, 'SP-TL-021', N'Áo khoác gió nam đa năng 2 lớp cổ cao', 'ao-khoac-gio-nam-da-nang-2-lop-co-cao-tl021', N'100% Polyester', N'Regular Fit', N'Áo khoác gió nam 2 lớp mang thiết kế dáng suông tối giản, cổ cao đứng form khỏe khoắn kết hợp cùng chất liệu 100% Polyester bền nhẹ, đem lại giải pháp cản gió, chống thấm nước hiệu quả và mang đến sự tiện lợi linh hoạt trong mọi hoạt động hàng ngày.
Áo khoác gió nam 2 lớp sở hữu form dáng suông hiện đại cùng chi tiết cổ cao đứng form, nổi bật với thiết kế tối giản giúp tôn lên nét nam tính và diện mạo vô cùng khỏe khoắn cho phái mạnh.
Áo khoác gió nam 2 lớp được dệt từ chất liệu 100% Polyester bền nhẹ, mang đến khả năng chống thấm nước, cản gió và che nắng hiệu quả, kết hợp cùng hệ thống túi khóa kéo bảo mật hỗ trợ giữ ấm tay tối ưu.
Áo khoác gió nam 2 lớp chính là người bạn đồng hành mang tính ứng dụng cao khi đi làm, dạo phố hay vận động ngoài trời, đem lại sự tiện lợi tối đa trước những cơn mưa phùn nhờ đặc tính dễ giặt, nhanh khô và hoàn toàn không nhăn.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 799000, 0, 1, DATEADD(HOUR, -142, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-021-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-021-REU-S', 'BC-TL-021-REU-S', 34, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-021-REU-M', 'BC-TL-021-REU-M', 51, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-021-REU-L', 'BC-TL-021-REU-L', 19, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-021-REU-XL', 'BC-TL-021-REU-XL', 28, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-021-REU-2XL', 'BC-TL-021-REU-2XL', 27, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-021-XDG-S', 'BC-TL-021-XDG-S', 39, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-021-XDG-M', 'BC-TL-021-XDG-M', 48, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-021-XDG-L', 'BC-TL-021-XDG-L', 21, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-021-XDG-XL', 'BC-TL-021-XDG-XL', 35, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-021-XDG-2XL', 'BC-TL-021-XDG-2XL', 42, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-021-XAM-S', 'BC-TL-021-XAM-S', 36, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-021-XAM-M', 'BC-TL-021-XAM-M', 55, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-021-XAM-L', 'BC-TL-021-XAM-L', 32, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-021-XAM-XL', 'BC-TL-021-XAM-XL', 25, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-021-XAM-2XL', 'BC-TL-021-XAM-2XL', 45, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-021-xam.webp', 1, 1);
END
GO
-- SP-TL-022 | ao-khoac | Áo khoác lông cừu nhân tạo nam cổ cao dáng suông
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-022')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-khoac'), NULL, 'SP-TL-022', N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', 'ao-khoac-long-cuu-nhan-tao-nam-co-cao-dang-suong-tl022', N'100% Polyester', N'Relaxed Fit', N'Với thiết kế thời trang, trẻ trung, áo khoác lông cừu cao cấp 40000200 mang tới khả năng giữ ấm, giữ nhiệt vượt trội gấp 3 lần so với áo khoác thông thường. Áo khoác lông cừu 2 mặt vừa diện vừa ấm chính là lựa chọn hoàn hảo cho phái nam trong dịp Tết này!', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 449000, 0, 1, DATEADD(HOUR, -149, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-tim.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-den.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-022-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-022-REU-S', 'BC-TL-022-REU-S', 59, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-022-REU-M', 'BC-TL-022-REU-M', 47, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-022-REU-L', 'BC-TL-022-REU-L', 5, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-022-REU-XL', 'BC-TL-022-REU-XL', 6, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-022-REU-2XL', 'BC-TL-022-REU-2XL', 56, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-022-XAM-S', 'BC-TL-022-XAM-S', 53, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-022-XAM-M', 'BC-TL-022-XAM-M', 15, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-022-XAM-L', 'BC-TL-022-XAM-L', 6, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-022-XAM-XL', 'BC-TL-022-XAM-XL', 59, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-022-XAM-2XL', 'BC-TL-022-XAM-2XL', 16, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-022-TIM-S', 'BC-TL-022-TIM-S', 40, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-022-TIM-M', 'BC-TL-022-TIM-M', 57, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-022-TIM-L', 'BC-TL-022-TIM-L', 21, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-022-TIM-XL', 'BC-TL-022-TIM-XL', 55, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-022-TIM-2XL', 'BC-TL-022-TIM-2XL', 58, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-tim.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-022-DEN-S', 'BC-TL-022-DEN-S', 18, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-022-DEN-M', 'BC-TL-022-DEN-M', 34, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-022-DEN-L', 'BC-TL-022-DEN-L', 43, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-022-DEN-XL', 'BC-TL-022-DEN-XL', 56, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-022-DEN-2XL', 'BC-TL-022-DEN-2XL', 45, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-022-den.webp', 1, 1);
END
GO
-- SP-TL-023 | quan-jean | Quần Jeans nữ ôm sát
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-023')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-023', N'Quần Jeans nữ ôm sát', 'quan-jeans-nu-om-sat-tl023', N'97% Cotton, 3% Spandex', N'Slim Fit', N'Quần Jeans Nữ Skinny 40002003 form ôm sát định hình vóc dáng sở hữu chất liệu Denim Cotton pha Spandex co giãn đa chiều mềm mại, mang lại giải pháp thời trang "quốc dân" giúp nàng thoải mái vận động từ công sở ra phố.
Quần Jeans Nữ Skinny sở hữu form ôm sát giúp định hình vóc dáng hiệu quả, khéo léo tôn lên đường cong tự nhiên và tạo hiệu ứng đôi chân thon dài, gọn gàng cho phái đẹp.
Mẫu denim cao cấp này ứng dụng chất liệu Cotton pha Spandex với bề mặt vô cùng mềm mại, mang lại khả năng co giãn đa chiều giúp bạn vận động linh hoạt và thoải mái suốt ngày dài mà không lo gò bó.
Chiếc quần đa năng xứng đáng là item "quốc dân" cho mọi dịp, dễ dàng biến hóa thanh lịch khi đi làm hay năng động lúc dạo phố chỉ bằng cách kết hợp cùng một chiếc áo sơ mi hoặc áo thun tối giản.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 1, 1, DATEADD(HOUR, -156, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim co giãn Spandex'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Slim Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-xanh-nhat.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-xanh-duong.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-023-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-023-DEN-S', 'BC-TL-023-DEN-S', 31, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-023-DEN-M', 'BC-TL-023-DEN-M', 24, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-023-DEN-L', 'BC-TL-023-DEN-L', 56, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-023-DEN-XL', 'BC-TL-023-DEN-XL', 8, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-023-XNH-S', 'BC-TL-023-XNH-S', 25, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-023-XNH-M', 'BC-TL-023-XNH-M', 20, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-023-XNH-L', 'BC-TL-023-XNH-L', 19, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-023-XNH-XL', 'BC-TL-023-XNH-XL', 15, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-023-XDG-S', 'BC-TL-023-XDG-S', 42, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-023-XDG-M', 'BC-TL-023-XDG-M', 22, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-023-XDG-L', 'BC-TL-023-XDG-L', 34, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-023-XDG-XL', 'BC-TL-023-XDG-XL', 29, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-023-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-024 | quan-jean | Quần Jeans Cargo Nữ Dáng Suông
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-024')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-024', N'Quần Jeans Cargo Nữ Dáng Suông', 'quan-jeans-cargo-nu-dang-suong-tl024', N'100% Cotton', N'Ống suông (Straight Leg)', N'Quần Jeans Cargo Nữ Dáng Suông - Túi Hộp Cá Tính, Cạp Chun Thoải Mái
Bắt nhịp xu hướng Streetwear cực chất với mẫu Quần Jeans Cargo (Quần bò túi hộp) nữ dáng suông từ Simplain. Sự kết hợp hoàn hảo giữa phong cách Y2K bụi bặm và thiết kế thông minh, đây là item "must-have" giúp nàng biến hóa diện mạo trở nên năng động và "cool ngầu" ngay tức thì.
Vải Jeans wash màu xanh blue basic, độ dày vừa phải, đứng form nhưng vẫn đủ mềm để nàng thoải mái di chuyển cả ngày dài.
Điểm nhấn nổi bật là hệ thống túi hộp to bản hai bên hông và túi ốp vuông phía trước cực cá tính. Không chỉ tạo hiệu ứng thị giác ấn tượng, thiết kế này còn mang lại sự tiện lợi tối đa để đựng điện thoại, son môi hay ví nhỏ.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 599000, 0, 1, DATEADD(HOUR, -163, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim 12oz dệt thoi'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống suông (Straight Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-xanh-nhat.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-024-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-024-XNH-S', 'BC-TL-024-XNH-S', 40, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-024-XNH-M', 'BC-TL-024-XNH-M', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-024-XNH-L', 'BC-TL-024-XNH-L', 19, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-024-XNH-XL', 'BC-TL-024-XNH-XL', 35, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-024-XDG-S', 'BC-TL-024-XDG-S', 1, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-024-XDG-M', 'BC-TL-024-XDG-M', 42, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-024-XDG-L', 'BC-TL-024-XDG-L', 1, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-024-XDG-XL', 'BC-TL-024-XDG-XL', 16, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-024-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-025 | quan-jean | Quần Jeans nữ dáng ống loe
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-025')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-025', N'Quần Jeans nữ dáng ống loe', 'quan-jeans-nu-dang-ong-loe-tl025', N'98% Cotton, 2% Spandex', N'Ống rộng (Wide Leg)', N'Quần Jeans Ống Loe Cạp Cao form dáng Y2K thời thượng sở hữu chất vải Denim co giãn nhẹ cùng chi tiết gấu tua rua cá tính, mang lại hiệu ứng kéo dài chân hoàn hảo và sự thoải mái tối đa từ công sở xuống phố.
Mẫu quần bò nữ này ứng dụng chất liệu 98% Cotton và 2% Spandex mang đến bề mặt vải Denim mềm mại, co giãn nhẹ và thấm hút mồ hôi tốt, nổi bật với chi tiết gấu cắt tua rua tạo điểm nhấn bụi bặm đầy cá tính.
Chiếc quần denim sành điệu chứng minh sự linh hoạt tuyệt đối từ lúc đi làm đến khi xuống phố, không chỉ che khuyết điểm bắp chân cực kỳ hiệu quả mà còn giúp nàng thoải mái vận động cả ngày dài hoàn toàn không gò bó.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 0, 1, DATEADD(HOUR, -170, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim co giãn Spandex'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống rộng (Wide Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-025-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-025-XDG-S', 'BC-TL-025-XDG-S', 56, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-025-XDG-M', 'BC-TL-025-XDG-M', 59, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-025-XDG-L', 'BC-TL-025-XDG-L', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-025-XDG-XL', 'BC-TL-025-XDG-XL', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-025-DEN-S', 'BC-TL-025-DEN-S', 36, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-025-DEN-M', 'BC-TL-025-DEN-M', 1, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-025-DEN-L', 'BC-TL-025-DEN-L', 22, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-025-DEN-XL', 'BC-TL-025-DEN-XL', 3, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-025-den.webp', 1, 1);
END
GO
-- SP-TL-026 | quan-jean | Quần Jeans nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-026')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-026', N'Quần Jeans nữ', 'quan-jeans-nu-tl026', N'100% Cotton', N'Regular Fit', N'Quần Jeans Nữ Dáng Suông (40003648) – Thiết kế ống rộng hiện đại tôn dáng tối ưu trên nền vải Cotton Denim mềm mại, giữ form chuẩn bền bỉ.
Kiểu dáng ống rộng hiện đại giúp tôn dáng tối ưu và che khuyết điểm chân hiệu quả. Thiết kế mang lại cảm giác tự do, phóng khoáng, giúp phái đẹp luôn tự tin trong mọi chuyển động.
100% Cotton Denim. Chất vải Denim cao cấp mềm mại, thoáng khí và thấm hút mồ hôi cực tốt mà không gây bí bách cho da. Quần sở hữu độ bền bỉ vượt trội, giúp giữ form chuẩn xác ngay cả sau nhiều lần giặt giũ.
Sản phẩm là lựa chọn hoàn hảo cho các buổi dạo phố, đi làm hay đi dã ngoại. Bạn có thể dễ dàng phối chiếc quần này cùng áo len hoặc vest lông để tạo nên phong cách năng động, trẻ trung mỗi ngày.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 599000, 0, 1, DATEADD(HOUR, -177, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim 12oz dệt thoi'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-026-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-026-XDG-S', 'BC-TL-026-XDG-S', 44, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-026-XDG-M', 'BC-TL-026-XDG-M', 8, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-026-XDG-L', 'BC-TL-026-XDG-L', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-026-XDG-XL', 'BC-TL-026-XDG-XL', 51, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-026-TRG-S', 'BC-TL-026-TRG-S', 35, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-026-TRG-M', 'BC-TL-026-TRG-M', 15, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-026-TRG-L', 'BC-TL-026-TRG-L', 46, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-026-TRG-XL', 'BC-TL-026-TRG-XL', 17, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-026-trang.webp', 1, 1);
END
GO
-- SP-TL-027 | quan-kaki | Quần dài Khakis nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-027')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-027', N'Quần dài Khakis nữ', 'quan-dai-khakis-nu-tl027', N'100% Polyester', N'Regular Fit', N'Quần dài Khakis nữ có thiết kế ống suông rộng thanh lịch, tối giản với đường cắt may gọn gàng, giúp che khuyết điểm và tôn dáng tự nhiên.
Quần dài Khakis nữ được làm từ chất liệu 100% Polyester bền bỉ, giữ form tốt và hạn chế nhăn hiệu quả.
Quần dài Khakis nữ sở hữu bề mặt vải đứng dáng, thoáng nhẹ, mang lại cảm giác thoải mái suốt ngày dài.
Quần dài Khakis nữ dễ dàng phối cùng áo sơ mi hoặc áo thun, phù hợp đi làm, đi chơi hay dạo phố, mang lại outfit thanh lịch.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 649000, 1, 1, DATEADD(HOUR, -184, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-027-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-027-BE-S', 'BC-TL-027-BE-S', 47, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-027-BE-M', 'BC-TL-027-BE-M', 18, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-027-BE-L', 'BC-TL-027-BE-L', 19, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-027-BE-XL', 'BC-TL-027-BE-XL', 42, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-027-DEN-S', 'BC-TL-027-DEN-S', 53, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-027-DEN-M', 'BC-TL-027-DEN-M', 2, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-027-DEN-L', 'BC-TL-027-DEN-L', 34, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-027-DEN-XL', 'BC-TL-027-DEN-XL', 40, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-027-den.webp', 1, 1);
END
GO
-- SP-TL-028 | quan-kaki | Quần khakis nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-028')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-028', N'Quần khakis nữ', 'quan-khakis-nu-tl028', N'100% Cotton', N'Regular Fit', N'Quần Khaki nữ có thiết kế cạp thường ôm gọn vòng eo, kết hợp ống suông rộng tạo hiệu ứng đôi chân dài, thon gọn mang đến phong cách tối giản, thanh lịch.
Quần Khaki nữ sử dụng chất liệu Cotton mềm mại, thoáng khí và thấm hút mồ hôi tốt, mang lại cảm giác dễ chịu khi mặc.
Quần Khaki nữ có chất vải cứng cáp, bền màu, hạn chế nhăn và giữ phom đứng dáng suốt ngày dài.
Quần Khaki nữ phù hợp đi làm, đi học hoặc dạo phố. Dễ dàng kết hợp cùng áo thun hay áo sơ mi để tạo phong cách thanh lịch, năng động.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 649000, 0, 1, DATEADD(HOUR, -191, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-028-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-028-DEN-S', 'BC-TL-028-DEN-S', 22, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-028-DEN-M', 'BC-TL-028-DEN-M', 53, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-028-DEN-L', 'BC-TL-028-DEN-L', 15, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-028-DEN-XL', 'BC-TL-028-DEN-XL', 42, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-028-BE-S', 'BC-TL-028-BE-S', 34, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-028-BE-M', 'BC-TL-028-BE-M', 27, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-028-BE-L', 'BC-TL-028-BE-L', 5, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-028-BE-XL', 'BC-TL-028-BE-XL', 54, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-028-be.webp', 1, 1);
END
GO
-- SP-TL-029 | quan-kaki | Quần Khaki Nữ Túi Hộp ống rộng cạp chun
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-029')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-029', N'Quần Khaki Nữ Túi Hộp ống rộng cạp chun', 'quan-khaki-nu-tui-hop-ong-rong-cap-chun-tl029', N'100% cotton', N'Ống rộng (Wide Leg)', N'Quần Khaki Túi Hộp ống rộng cạp chun linh hoạt che khuyết điểm chân năng động hiện đại, chất liệu 100% Cotton tự nhiên đứng form thoáng khí thấm hút tốt bền màu, dễ phối cùng áo thun hay croptop diện đi làm, dạo phố và du lịch.
Quần Khaki Túi Hộp sở hữu thiết kế ống rộng phóng khoáng kết hợp cạp chun linh hoạt giúp che khuyết điểm chân hiệu quả, mang lại diện mạo năng động và hiện đại cho người mặc.
Quần kaki nữ túi hộp này được may từ chất liệu 100% Cotton tự nhiên đứng form, thoáng khí và thấm hút mồ hôi vượt trội, tích hợp túi hộp tiện lợi cùng chất vải bền bỉ, giữ màu sắc nguyên bản sau thời gian dài sử dụng.
Quần ống rộng khaki cá tính cực kỳ phù hợp khi dạo phố, đi làm hoặc du lịch, dễ dàng phối cùng áo thun hay croptop để định hình phong cách tối giản, cá tính mỗi ngày.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 599000, 0, 1, DATEADD(HOUR, -198, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống rộng (Wide Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-do-do.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-029-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-029-DDO-S', 'BC-TL-029-DDO-S', 2, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-029-DDO-M', 'BC-TL-029-DDO-M', 50, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-029-DDO-L', 'BC-TL-029-DDO-L', 42, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-029-DDO-XL', 'BC-TL-029-DDO-XL', 43, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-029-XDG-S', 'BC-TL-029-XDG-S', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-029-XDG-M', 'BC-TL-029-XDG-M', 40, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-029-XDG-L', 'BC-TL-029-XDG-L', 21, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-029-XDG-XL', 'BC-TL-029-XDG-XL', 34, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-029-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-030 | quan-kaki | Quần dài kaki nam ống đứng
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-030')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-030', N'Quần dài kaki nam ống đứng', 'quan-dai-kaki-nam-ong-dung-tl030', N'70% Chenille, 25% Polyester, 5% Spandex', N'Ống suông (Straight Leg)', N'Quần Kaki nam ống đứng Simplain với form dáng chuẩn mực, chất liệu co giãn bền bỉ giúp quý ông tự tin làm chủ mọi phong cách.
Quần Kaki dáng suông Simplain sở hữu form đứng chuẩn xác, sản phẩm không chỉ giúp tôn chiều cao mà còn khéo léo che khuyết điểm chân. Với thiết kế tối giản nhưng đầy hiện đại, bạn sẽ dễ dàng làm chủ mọi khung hình trong bất kỳ outfit nào.
Chất Kaki co giãn nhờ sử dụng dòng vải mềm và thoáng khí, sản phẩm mang lại cảm giác vận động thoải mái suốt cả ngày dài. Hơn nữa, chất liệu này cực kỳ bền bỉ, giúp giữ form đứng dáng hoàn hảo ngay cả sau nhiều lần giặt.
Đa năng mọi hoàn cảnh, giúp bạn có thể diện quần thật chỉn chu khi đi làm, hoặc biến hóa năng động lúc xuống phố và đi học. Đặc biệt, sản phẩm rất dễ kết hợp hoàn hảo với áo thun, sơ mi hay những đôi giày sneaker trẻ trung.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 449000, 0, 1, DATEADD(HOUR, -205, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống suông (Straight Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-030-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-030-DEN-S', 'BC-TL-030-DEN-S', 8, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-030-DEN-M', 'BC-TL-030-DEN-M', 40, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-030-DEN-L', 'BC-TL-030-DEN-L', 4, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-030-DEN-XL', 'BC-TL-030-DEN-XL', 56, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-030-NAU-S', 'BC-TL-030-NAU-S', 22, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-030-NAU-M', 'BC-TL-030-NAU-M', 43, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-030-NAU-L', 'BC-TL-030-NAU-L', 56, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-030-NAU-XL', 'BC-TL-030-NAU-XL', 37, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-030-nau.webp', 1, 1);
END
GO
-- SP-TL-031 | quan-tay | Quần âu công sở nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-031')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-tay'), NULL, 'SP-TL-031', N'Quần âu công sở nam', 'quan-au-cong-so-nam-tl031', N'95% Polyester, 5% Spandex', N'Regular Fit', N'Quần âu công sở nam sở hữu thiết kế ống đứng tối giản, form dáng cứng cáp, tôn dáng chuẩn mực, mang đến vẻ ngoài lịch lãm, chỉn chu và hiện đại.
Quần âu nam có chất vải bền bỉ, hạn chế nhăn nhàu và giữ phom ổn định suốt ngày dài, đồng thời đảm bảo sự linh hoạt trong mọi chuyển động.
Quần âu nam sử dụng chất liệu pha Spandex co giãn nhẹ, bề mặt vải phẳng mịn, tạo cảm giác thoải mái khi mặc.
Quần âu nam phù hợp với môi trường công sở, các buổi họp quan trọng, sự kiện hoặc tiệc trang trọng. Dễ dàng kết hợp cùng áo sơ mi hay áo polo để hoàn thiện phong cách lịch lãm.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 649000, 1, 1, DATEADD(HOUR, -212, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-031-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-031-DEN-29', 'BC-TL-031-DEN-29', 23, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-031-DEN-30', 'BC-TL-031-DEN-30', 4, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-031-DEN-31', 'BC-TL-031-DEN-31', 51, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-031-DEN-32', 'BC-TL-031-DEN-32', 43, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-031-DEN-33', 'BC-TL-031-DEN-33', 7, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-031-XAM-29', 'BC-TL-031-XAM-29', 24, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-031-XAM-30', 'BC-TL-031-XAM-30', 51, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-031-XAM-31', 'BC-TL-031-XAM-31', 25, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-031-XAM-32', 'BC-TL-031-XAM-32', 0, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-031-XAM-33', 'BC-TL-031-XAM-33', 48, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-031-xam.webp', 1, 1);
END
GO
-- SP-TL-032 | quan-tay | Quần âu nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-032')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-tay'), NULL, 'SP-TL-032', N'Quần âu nam', 'quan-au-nam-tl032', N'72% Polyester, 24% Viscose, 4% Spandex', N'Regular Fit', N'Quần Âu Nam 40004027 – Phom đứng chuẩn dáng thanh lịch hòa quyện cùng sợi Viscose mềm mát, mang đến giải pháp phẳng phiu tự nhiên không cần là ủi.
Dáng suông thanh lịch giúp tôn chiều cao khéo léo. Nhờ phom đứng chuẩn xác, quần mang lại diện mạo gọn gàng, hiện đại và chỉn chu cho phái mạnh.
Sợi Viscose và Spandex co giãn. Chất vải mềm mát, co giãn thoải mái và bền màu. Đặc biệt, quần có khả năng chống nhăn tự nhiên, luôn phẳng phiu mà không tốn công là ủi.
Sản phẩm dễ dàng kết hợp hoàn hảo cùng sơ mi lịch lãm khi đi làm, hoặc phối với áo Polo năng động khi xuống phố.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 599000, 0, 1, DATEADD(HOUR, -219, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-032-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-032-NVY-29', 'BC-TL-032-NVY-29', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-032-NVY-30', 'BC-TL-032-NVY-30', 44, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-032-NVY-31', 'BC-TL-032-NVY-31', 32, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-032-NVY-32', 'BC-TL-032-NVY-32', 27, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-032-NVY-33', 'BC-TL-032-NVY-33', 54, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-032-DEN-29', 'BC-TL-032-DEN-29', 5, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-032-DEN-30', 'BC-TL-032-DEN-30', 24, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-032-DEN-31', 'BC-TL-032-DEN-31', 34, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-032-DEN-32', 'BC-TL-032-DEN-32', 42, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-032-DEN-33', 'BC-TL-032-DEN-33', 45, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-032-den.webp', 1, 1);
END
GO
-- SP-TL-033 | quan-short | Quần soóc nam cạp chun
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-033')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-033', N'Quần soóc nam cạp chun', 'quan-sooc-nam-cap-chun-tl033', N'65% Cotton, 32% Viscose, 3% Spandex', N'Regular Fit', N'Quần soóc nam Simplain - Thiết kế tối giản, diện mạo trẻ trung.
Quần soóc nam Simplain phối hợp phom suông cạp chun dây rút khỏe khoắn và chất vải thun mềm nhẹ, co giãn thoáng khí. Với khả năng giữ form chuẩn, không gây bí cùng tính ứng dụng cao từ mặc nhà đến tập luyện hay dạo phố, đây là item cất cánh cho phong cách năng động của nam giới.
Quần soóc nam Simplain với form suông thoải mái, cạp chun luồn dây tùy chỉnh vừa vặn. Thiết kế tối giản, khỏe khoắn, mang lại diện mạo trẻ trung và gọn gàng mỗi ngày.
Quần soóc nam Simplain sở hữu vải thun mềm nhẹ, co giãn tự nhiên và thoáng khí. Bề mặt vải êm ái, thấm hút mồ hôi, giữ form tốt và không gây bí khi vận động.
Quần soóc nam Simplain tiện lợi cho những buổi dạo phố, tập luyện nhẹ nhàng hay mặc nhà thư giãn. Phối hoàn hảo cùng áo thun cộc tay, sneaker để tạo nên set đồ năng động cuối tuần.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 299000, 1, 1, DATEADD(HOUR, -226, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-xanh-navy.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-033-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-033-NVY-S', 'BC-TL-033-NVY-S', 17, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-033-NVY-M', 'BC-TL-033-NVY-M', 27, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-033-NVY-L', 'BC-TL-033-NVY-L', 30, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-033-NVY-XL', 'BC-TL-033-NVY-XL', 38, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-033-DEN-S', 'BC-TL-033-DEN-S', 22, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-033-DEN-M', 'BC-TL-033-DEN-M', 52, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-033-DEN-L', 'BC-TL-033-DEN-L', 54, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-033-DEN-XL', 'BC-TL-033-DEN-XL', 17, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-033-den.webp', 1, 1);
END
GO
-- SP-TL-034 | quan-short | Quần soóc nam Cargo Simplain form suông cạp chun túi hộp
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-034')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), NULL, 'SP-TL-034', N'Quần soóc nam Cargo Simplain form suông cạp chun túi hộp', 'quan-sooc-nam-cargo-simplain-form-suong-cap-chun-tui-hop-tl034', N'100% Nylon', N'Relaxed Fit', N'Quần Soóc Cargo Simplain form suông cạp chun túi hộp hiện đại khỏe khoắn nam tính, chất 100% Nylon cao cấp siêu nhẹ thoáng khí nhanh khô chống nhăn giữ form bền bỉ, dễ phối cùng áo thun lý tưởng cho dạo phố, du lịch và vận động ngoài trời.
Quần Soóc Cargo Simplain sở hữu form suông kết hợp cạp chun linh hoạt cùng thiết kế túi hộp hiện đại, mang lại diện mạo khỏe khoắn, nam tính và vô cùng gọn gàng cho phái mạnh.
Quần short nam túi hộp vải nylon này được may từ chất liệu 100% Nylon cao cấp siêu nhẹ, thoáng khí và nhanh khô, bề mặt vải bền bỉ có khả năng chống nhăn vượt trội và giữ chuẩn form dáng dù vận động liên tục.
Quần soóc nam dạo phố du lịch là lựa chọn lý tưởng cho các buổi dạo phố, du lịch hay tham gia hoạt động ngoài trời, cực kỳ dễ phối cùng áo thun mang lại cảm giác nhẹ tênh, thoải mái suốt cả ngày dài.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 499000, 0, 1, DATEADD(HOUR, -233, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-034-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-034-XAM-29', 'BC-TL-034-XAM-29', 41, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-034-XAM-30', 'BC-TL-034-XAM-30', 40, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-034-XAM-31', 'BC-TL-034-XAM-31', 50, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-034-XAM-32', 'BC-TL-034-XAM-32', 18, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-034-XAM-33', 'BC-TL-034-XAM-33', 42, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-034-BE-29', 'BC-TL-034-BE-29', 54, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-034-BE-30', 'BC-TL-034-BE-30', 22, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-034-BE-31', 'BC-TL-034-BE-31', 8, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-034-BE-32', 'BC-TL-034-BE-32', 0, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-034-BE-33', 'BC-TL-034-BE-33', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-034-be.webp', 1, 1);
END
GO
-- SP-TL-035 | quan-short | Quần Soóc Nam dáng suông lửng cạp chun
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-035')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), NULL, 'SP-TL-035', N'Quần Soóc Nam dáng suông lửng cạp chun', 'quan-sooc-nam-dang-suong-lung-cap-chun-tl035', N'100% Polyester', N'Relaxed Fit', N'Quần Soóc Nam 40003490 dáng suông lửng cạp chun linh hoạt thiết kế tối giản trẻ trung dễ phối đồ, chất 100% Polyester cao cấp đanh mịn thoát nhiệt nhanh không nhăn giữ form bền đẹp, lựa chọn tối ưu khi dạo phố, du lịch và mặc nhà mùa hè.
Quần Soóc Nam sở hữu dáng suông lửng kết hợp cạp chun linh hoạt cùng thiết kế tối giản, mang lại vẻ ngoài trẻ trung và cực kỳ dễ kết hợp với mọi trang phục thường nhật.
Quần đùi nam polyester cao cấp này được may từ chất liệu 100% Polyester cao cấp với bề mặt đanh mịn, không nhăn và thoát nhiệt nhanh, giúp giữ chuẩn form dáng sau nhiều lần giặt cùng cảm giác nhẹ tênh, khô thoáng tối đa khi vận động.
Quần short nam mặc nhà dạo phố là lựa chọn tối ưu cho những buổi dạo phố, du lịch hè hay mặc nhà, đem lại sự thoải mái tối đa khi phối cùng áo thun và giày sneakers cho mọi hoạt động năng động.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 399000, 0, 1, DATEADD(HOUR, -240, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-vang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-035-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-035-XAM-S', 'BC-TL-035-XAM-S', 51, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-035-XAM-M', 'BC-TL-035-XAM-M', 35, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-035-XAM-L', 'BC-TL-035-XAM-L', 39, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-035-XAM-XL', 'BC-TL-035-XAM-XL', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-035-XAM-2XL', 'BC-TL-035-XAM-2XL', 28, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-035-VNG-S', 'BC-TL-035-VNG-S', 48, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-035-VNG-M', 'BC-TL-035-VNG-M', 43, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-035-VNG-L', 'BC-TL-035-VNG-L', 56, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-035-VNG-XL', 'BC-TL-035-VNG-XL', 58, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#FACC15'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-035-VNG-2XL', 'BC-TL-035-VNG-2XL', 39, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-vang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-035-XDG-S', 'BC-TL-035-XDG-S', 15, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-035-XDG-M', 'BC-TL-035-XDG-M', 51, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-035-XDG-L', 'BC-TL-035-XDG-L', 37, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-035-XDG-XL', 'BC-TL-035-XDG-XL', 30, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-035-XDG-2XL', 'BC-TL-035-XDG-2XL', 25, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-035-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-036 | quan-short | Quần short nam Kaki Cotton
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-036')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), NULL, 'SP-TL-036', N'Quần short nam Kaki Cotton', 'quan-short-nam-kaki-cotton-tl036', N'71%Cotton,26%Polyester,3%Spandex', N'Regular Fit', N'Quần Soóc Kaki Basic: Thiết kế tối giản lịch lãm, chất Kaki Cotton co giãn thấm hút vượt trội cùng túi sườn sâu tiện lợi – lựa chọn hoàn hảo cho những buổi cafe, hẹn hò dạo phố.
Quần short đứng form dáng gọn gàng, lịch lãm với thiết kế tối giản tôn lên nét nam tính hiện đại và chỉn chu cho phái mạnh.
Quần sooc nam chất vải Kaki Cotton mang lại khả năng co giãn thoải mái và thấm hút vượt trội. Sợi vải bền bỉ, hoàn toàn không lo bai xù sau nhiều lần giặt, kết hợp cùng thiết kế túi sườn sâu vô cùng tiện lợi.
Chiếc quần shorts này cực kỳ linh hoạt từ nhà ra phố, dù là đi cafe, hẹn hò hay dạo bộ. Quần rất dễ dàng phối cùng áo Polo, T-shirt và giày thể thao để tạo nên một outfit năng động.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 499000, 0, 1, DATEADD(HOUR, -247, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-036-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-036-BE-29', 'BC-TL-036-BE-29', 38, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-036-BE-30', 'BC-TL-036-BE-30', 26, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-036-BE-31', 'BC-TL-036-BE-31', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-036-BE-32', 'BC-TL-036-BE-32', 19, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-036-BE-33', 'BC-TL-036-BE-33', 39, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-036-NVY-29', 'BC-TL-036-NVY-29', 38, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-036-NVY-30', 'BC-TL-036-NVY-30', 54, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-036-NVY-31', 'BC-TL-036-NVY-31', 56, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-036-NVY-32', 'BC-TL-036-NVY-32', 6, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-036-NVY-33', 'BC-TL-036-NVY-33', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-036-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-037 | quan-short | Quần shorts nam dáng suông bền màu
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-037')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), NULL, 'SP-TL-037', N'Quần shorts nam dáng suông bền màu', 'quan-shorts-nam-dang-suong-ben-mau-tl037', N'100%Polyester', N'Relaxed Fit', N'Quần Shorts Nam 40001267 – Dáng suông năng động tôn phom khỏe khoắn trên nền vải Polyester bền màu, chống nhăn và co giãn nhẹ nhàng.
Chiếc quần short nam này có kiểu dáng suông năng động giúp người mặc luôn gọn gàng. Thiết kế tinh thần tối giản khéo léo tôn phom dáng khỏe khoắn, nam tính nhưng vẫn giữ được nét lịch sự cần thiết.
Quần chất liệu 100% Polyester cao cấp. Chất vải cho khả năng thấm hút mồ hôi tốt và co giãn nhẹ nhàng. Chiếc quần short không nhăn, không bai xù, rất bền màu đi kèm thiết kế túi sườn sâu tiện dụng.
Đây là chiếc quần sooc phù hợp cho các buổi đi cafe, dạo bộ hay hẹn hò cuối tuần. Quần cực kỳ dễ phối cùng áo T-shirt, sơ mi và giày thể thao giúp bạn thoải mái vận động cả ngày.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 0, 1, DATEADD(HOUR, -254, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-be.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-037-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-037-XAM-S', 'BC-TL-037-XAM-S', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-037-XAM-M', 'BC-TL-037-XAM-M', 21, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-037-XAM-L', 'BC-TL-037-XAM-L', 58, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-037-XAM-XL', 'BC-TL-037-XAM-XL', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-037-XAM-2XL', 'BC-TL-037-XAM-2XL', 42, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-037-NVY-S', 'BC-TL-037-NVY-S', 48, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-037-NVY-M', 'BC-TL-037-NVY-M', 27, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-037-NVY-L', 'BC-TL-037-NVY-L', 4, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-037-NVY-XL', 'BC-TL-037-NVY-XL', 47, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-037-NVY-2XL', 'BC-TL-037-NVY-2XL', 59, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-037-BE-S', 'BC-TL-037-BE-S', 18, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-037-BE-M', 'BC-TL-037-BE-M', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-037-BE-L', 'BC-TL-037-BE-L', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-037-BE-XL', 'BC-TL-037-BE-XL', 57, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-037-BE-2XL', 'BC-TL-037-BE-2XL', 26, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-037-be.webp', 1, 1);
END
GO
-- SP-TL-038 | quan-short | Quần short nam vải Kaki Cotton thấm hút tốt
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-038')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-short'), NULL, 'SP-TL-038', N'Quần short nam vải Kaki Cotton thấm hút tốt', 'quan-short-nam-vai-kaki-cotton-tham-hut-tot-tl038', N'70% Cotton, 29% Polyester, 1% Spandex', N'Regular Fit', N'Quần Soóc Khaki Simplain – Form Regular trẻ trung, tôn chân gọn gàng trên nền vải Khaki Cotton thấm hút tốt và giữ form bền bỉ.
Quần short với dáng Regular trẻ trung giúp tôn chân gọn gàng. Thiết kế tối giản, hiện đại, dễ dàng kết hợp ăn ý với mọi loại trang phục trong tủ đồ.
Chiếc quần sooc này sử dụng vải Kaki Cotton co giãn, 70% Cotton mang lại khả năng thấm hút mồ hôi tốt và co giãn nhẹ. Chất vải đanh mịn, không bai xù, giữ form bền bỉ sau nhiều lần giặt.
Quần dễ dàng phối cùng T-shirt năng động hoặc sơ mi thanh lịch. Đây là lựa chọn tối ưu khi đi cafe, dạo phố hay mặc thoải mái tại nhà.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 499000, 0, 1, DATEADD(HOUR, -261, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-038-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-038-DEN-29', 'BC-TL-038-DEN-29', 51, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-038-DEN-30', 'BC-TL-038-DEN-30', 44, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-038-DEN-31', 'BC-TL-038-DEN-31', 46, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-038-DEN-32', 'BC-TL-038-DEN-32', 31, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-038-DEN-33', 'BC-TL-038-DEN-33', 58, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-038-NAU-29', 'BC-TL-038-NAU-29', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-038-NAU-30', 'BC-TL-038-NAU-30', 58, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-038-NAU-31', 'BC-TL-038-NAU-31', 27, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-038-NAU-32', 'BC-TL-038-NAU-32', 27, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-038-NAU-33', 'BC-TL-038-NAU-33', 41, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-038-nau.webp', 1, 1);
END
GO
-- SP-TL-039 | chan-vay | Chân váy Denim chữ A trẻ trung
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-039')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'chan-vay'), NULL, 'SP-TL-039', N'Chân váy Denim chữ A trẻ trung', 'chan-vay-denim-chu-a-tre-trung-tl039', N'100% Cotton', N'Xòe chữ A (A-Line)', N'Quần váy Denim chữ A trẻ trung tôn dáng kết hợp nét nữ tính của chân váy cùng sự năng động kín đáo của quần short, chất 100% Cotton Denim tự nhiên mềm mại thoáng khí bền bỉ cạp chun co giãn linh hoạt thoải mái, dễ phối áo thun hay sơ mi tự tin dạo phố, du lịch và đi học.
Quần váy Denim chữ A sở hữu thiết kế trẻ trung, tôn dáng, kết hợp hoàn hảo giữa nét nữ tính của chân váy và sự năng động, kín đáo của quần short giúp phái đẹp luôn tự tin khi xuất hiện.
Quần giả váy jeans denim co giãn này được dệt từ chất liệu 100% Cotton Denim tự nhiên mềm mại, thoáng khí và bền bỉ, kết hợp cạp chun co giãn linh hoạt đảm bảo sự thoải mái tuyệt đối cho mọi chuyển động suốt cả ngày dài.
Quần váy denim dạo phố du lịch là lựa chọn tối ưu cho các buổi dạo phố, du lịch hay đi học, cực kỳ dễ phối cùng áo thun hoặc sơ mi giúp bạn tự do di chuyển năng động mà không lo hớ hênh.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 1, 1, DATEADD(HOUR, -268, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Xòe chữ A (A-Line)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-039-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-039-XDG-S', 'BC-TL-039-XDG-S', 45, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-039-XDG-M', 'BC-TL-039-XDG-M', 1, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-039-XDG-L', 'BC-TL-039-XDG-L', 36, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-039-XDG-XL', 'BC-TL-039-XDG-XL', 22, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-039-DEN-S', 'BC-TL-039-DEN-S', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-039-DEN-M', 'BC-TL-039-DEN-M', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-039-DEN-L', 'BC-TL-039-DEN-L', 15, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-039-DEN-XL', 'BC-TL-039-DEN-XL', 58, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-039-den.webp', 1, 1);
END
GO
-- SP-TL-040 | chan-vay | Chân váy nữ chun trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-040')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'chan-vay'), NULL, 'SP-TL-040', N'Chân váy nữ chun trang trí', 'chan-vay-nu-chun-trang-tri-tl040', N'100% Rayon', N'Regular Fit', N'Chân váy ngắn 40004266 dáng chữ A tôn chân dài với cạp chun trẻ trung, chất vải Rayon mềm mát tích hợp sẵn quần lót trong giúp nàng thoải mái, tự tin vận động mọi lúc mọi nơi.
Sở hữu dáng chữ A năng động giúp hack chân dài cực đỉnh. Thiết kế thêm phần trẻ trung nhờ phần cạp chun luồn dây linh hoạt, dễ dàng vừa vặn với mọi vóc dáng.
Được làm từ 100% Rayon mềm mát và ít nhăn, váy còn tích hợp túi ốp tiện lợi. Đặc biệt, nhờ lớp quần bảo hộ lót trong tinh tế, bạn có thể hoàn toàn thoải mái vận động mọi tư thế mà vẫn kín đáo tuyệt đối.
Đây là lựa chọn hoàn hảo cho những buổi dạo phố, đi chơi hay hoạt động ngoài trời. Chỉ cần kết hợp cùng áo thun và sneakers, bạn đã có ngay một diện mạo khỏe khoắn, hiện đại.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 399000, 0, 1, DATEADD(HOUR, -275, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-do-do.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-xanh-nhat.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-040-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-040-XAM-S', 'BC-TL-040-XAM-S', 55, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-040-XAM-M', 'BC-TL-040-XAM-M', 24, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-040-XAM-L', 'BC-TL-040-XAM-L', 47, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-040-XAM-XL', 'BC-TL-040-XAM-XL', 40, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-040-DEN-S', 'BC-TL-040-DEN-S', 59, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-040-DEN-M', 'BC-TL-040-DEN-M', 35, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-040-DEN-L', 'BC-TL-040-DEN-L', 33, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-040-DEN-XL', 'BC-TL-040-DEN-XL', 54, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-040-DDO-S', 'BC-TL-040-DDO-S', 21, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-040-DDO-M', 'BC-TL-040-DDO-M', 53, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-040-DDO-L', 'BC-TL-040-DDO-L', 44, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-040-DDO-XL', 'BC-TL-040-DDO-XL', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-do-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-040-XNH-S', 'BC-TL-040-XNH-S', 49, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-040-XNH-M', 'BC-TL-040-XNH-M', 37, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-040-XNH-L', 'BC-TL-040-XNH-L', 51, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-040-XNH-XL', 'BC-TL-040-XNH-XL', 57, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-040-xanh-nhat.webp', 1, 1);
END
GO
-- SP-TL-041 | chan-vay | Chân váy bò dáng suông
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-041')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'chan-vay'), NULL, 'SP-TL-041', N'Chân váy bò dáng suông', 'chan-vay-bo-dang-suong-tl041', N'Cotton pha Polyester', N'Relaxed Fit', N'Chân váy Denim dáng suông A thiết kế cạp cao tôn dáng giấu khuyết điểm, chất vải 100% cotton giữ form không nhăn, dễ dàng biến hóa mọi phong cách từ công sở đến dạo phố.
Sở hữu thiết kế cạp cao giúp tôn dáng và che khuyết điểm đôi chân cực đỉnh. Item này mang lại cho nàng một diện mạo đầy hiện đại, trẻ trung nhưng không kém phần thanh lịch.
Được làm từ 100% Cotton Denim cao cấp, chất vải vừa mềm mại, thoáng khí lại vừa bền màu. Điểm cộng lớn là khả năng giữ form suông A cực chuẩn và hoàn toàn không bị nhăn nhúm sau nhiều lần giặt.
Chiếc váy này cực kỳ linh hoạt để diện đi làm hay dạo phố khi dễ dàng mix-match cùng áo thun, sơ mi hoặc boots cá tính, giúp nàng thoải mái vận động tự tin suốt cả ngày dài.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 0, 1, DATEADD(HOUR, -282, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-xanh-nhat.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-041-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-041-XNH-S', 'BC-TL-041-XNH-S', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-041-XNH-M', 'BC-TL-041-XNH-M', 28, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-041-XNH-L', 'BC-TL-041-XNH-L', 54, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-041-XNH-XL', 'BC-TL-041-XNH-XL', 53, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-041-DEN-S', 'BC-TL-041-DEN-S', 52, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-041-DEN-M', 'BC-TL-041-DEN-M', 22, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-041-DEN-L', 'BC-TL-041-DEN-L', 4, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-041-DEN-XL', 'BC-TL-041-DEN-XL', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-041-den.webp', 1, 1);
END
GO
-- SP-TL-042 | chan-vay | Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-042')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'chan-vay'), NULL, 'SP-TL-042', N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', 'chan-vay-xep-ly-co-tui-hop-thoi-trang-cong-so-di-dao-tl042', N'100% Cotton', N'Xếp ly thanh lịch', N'Chân váy Khaki dáng A: Thiết kế cạp tôn eo kết hợp túi hộp hiện đại, chất vải 100% Cotton thoáng mát giữ phom chuẩn – lựa chọn đa phong cách hoàn hảo từ công sở ra phố.
Sở hữu thiết kế tối giản giúp tôn vòng eo và che khuyết điểm hiệu quả. Điểm nhấn túi hộp hiện đại mang lại diện mạo trẻ trung, trong khi phom dáng chuẩn giúp nàng luôn tự tin.
Được làm từ 100% Cotton tự nhiên, chất vải mềm mại, co giãn nhẹ và thoáng khí tối ưu. Sản phẩm cực kỳ bền bỉ, giữ phom tốt, mang lại cảm giác dễ chịu suốt ngày dài.
Đây là item linh hoạt cho mọi điểm đến, dễ dàng diện thanh lịch nơi công sở cùng sơ mi hoặc năng động dạo phố với áo phông, croptop. Đúng nghĩa một món đồ, đa phong cách.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 0, 1, DATEADD(HOUR, -289, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Xếp ly thanh lịch'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-042-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-042-BE-S', 'BC-TL-042-BE-S', 59, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-042-BE-M', 'BC-TL-042-BE-M', 19, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-042-BE-L', 'BC-TL-042-BE-L', 55, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-042-BE-XL', 'BC-TL-042-BE-XL', 47, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-042-DEN-S', 'BC-TL-042-DEN-S', 26, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-042-DEN-M', 'BC-TL-042-DEN-M', 52, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-042-DEN-L', 'BC-TL-042-DEN-L', 45, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-042-DEN-XL', 'BC-TL-042-DEN-XL', 46, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-042-den.webp', 1, 1);
END
GO
-- SP-TL-043 | chan-vay | Chân váy dáng suông
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-043')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'chan-vay'), NULL, 'SP-TL-043', N'Chân váy dáng suông', 'chan-vay-dang-suong-tl043', N'71% Polyester 29% Nylon', N'Relaxed Fit', N'Chân váy suông túi hộp dáng dài cạp cao tôn eo thanh lịch, chất vải gió mềm mại ít nhăn giữ phom chuẩn, dễ dàng biến hóa linh hoạt từ công sở chuyên nghiệp đến xuống phố năng động.
Sở hữu dáng dài thanh lịch cùng thiết kế cạp cao tôn eo tinh tế. Sự kết hợp giữa phong cách tối giản và hiện đại mang lại diện mạo năng động, gọn gàng cho người mặc.
Được làm từ chất vải gió (Polyester & Nylon) mềm mại, váy mang lại khả năng co giãn nhẹ, thoáng mát và đặc biệt ít nhăn. Chất liệu này giúp giữ phom dáng chuẩn, bền bỉ và cực kỳ dễ chăm sóc.
Đây là item đa năng trong mọi bối cảnh, dễ dàng phối cùng sơ mi khi đi làm chuyên nghiệp hoặc mix với áo phông, croptop xuống phố năng động. Một lựa chọn tối ưu cho phong cách mỗi ngày.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 499000, 0, 1, DATEADD(HOUR, -296, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-043-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-043-XAM-S', 'BC-TL-043-XAM-S', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-043-XAM-M', 'BC-TL-043-XAM-M', 36, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-043-XAM-L', 'BC-TL-043-XAM-L', 31, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-043-XAM-XL', 'BC-TL-043-XAM-XL', 30, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-043-DEN-S', 'BC-TL-043-DEN-S', 34, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-043-DEN-M', 'BC-TL-043-DEN-M', 56, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-043-DEN-L', 'BC-TL-043-DEN-L', 44, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-043-DEN-XL', 'BC-TL-043-DEN-XL', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-043-den.webp', 1, 1);
END
GO
-- SP-TL-044 | ao-kieu | Áo len polo nữ phối kẻ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-044')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-kieu'), NULL, 'SP-TL-044', N'Áo len polo nữ phối kẻ', 'ao-len-polo-nu-phoi-ke-tl044', N'89% Viscose, 11% Nylon', N'Regular Fit', N'Áo len nữ cổ polo phối kẻ Simplain - Chất vải cao cấp, vẻ đẹp vượt thời gian.
Áo len polo nữ phối kẻ với chất vải dệt kim phom tay lỡ hiện đại, cổ bẻ chỉn chu kết hợp phối kẻ viền tối giản, mang đậm phong cách thanh lịch.
Áo len polo nữ phối kẻ với chất liệu Viscose phối Nylon cao cấp co giãn và thoáng khí giúp áo giữ phom chuẩn, không lo bai nhão sau giặt.
Áo len nữ cổ polo phối kẻ cực kỳ dễ kết hợp cùng quần âu hay chân váy, mang lại diện mạo chỉn chu nơi công sở, đi cafe lẫn dạo phố nhẹ nhàng.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 1, 1, DATEADD(HOUR, -303, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-044-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-044-TRG-S', 'BC-TL-044-TRG-S', 7, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-044-TRG-M', 'BC-TL-044-TRG-M', 58, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-044-TRG-L', 'BC-TL-044-TRG-L', 39, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-044-TRG-XL', 'BC-TL-044-TRG-XL', 30, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-044-NVY-S', 'BC-TL-044-NVY-S', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-044-NVY-M', 'BC-TL-044-NVY-M', 26, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-044-NVY-L', 'BC-TL-044-NVY-L', 41, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-044-NVY-XL', 'BC-TL-044-NVY-XL', 25, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-044-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-045 | ao-kieu | Áo len nữ dệt kim, thiết kế tay phồng
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-045')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-kieu'), NULL, 'SP-TL-045', N'Áo len nữ dệt kim, thiết kế tay phồng', 'ao-len-nu-det-kim-thiet-ke-tay-phong-tl045', N'49.3% Viscose, 27.7% Polyester, 23%Nylon', N'Regular Fit', N'Áo len nữ dệt kim tay phồng – Dệt kim cao cấp, thanh lịch xuống phố.
Áo len nữ dệt kim tay phồng phom dáng ôm nhẹ tinh tế, mang lại nét thanh lịch và nữ tính cho phái đẹp.
Áo len nữ với chất len cao cấp mềm mại, thoáng khí, co giãn tốt, bề mặt mịn màng êm da và giữ phom bền bỉ sau nhiều lần giặt.
Áo len nữ dệt kim tay phồng hoàn hảo diện đi làm hay dạo phố nhẹ nhàng, cực kỳ dễ phối cùng chân váy hoặc quần âu cho vẻ ngoài thanh lịch, chỉn chu.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 0, 1, DATEADD(HOUR, -310, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-hong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-045-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-045-HNG-S', 'BC-TL-045-HNG-S', 45, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-045-HNG-M', 'BC-TL-045-HNG-M', 1, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-045-HNG-L', 'BC-TL-045-HNG-L', 60, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-045-HNG-XL', 'BC-TL-045-HNG-XL', 24, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-045-XAM-S', 'BC-TL-045-XAM-S', 47, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-045-XAM-M', 'BC-TL-045-XAM-M', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-045-XAM-L', 'BC-TL-045-XAM-L', 54, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-045-XAM-XL', 'BC-TL-045-XAM-XL', 15, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-045-xam.webp', 1, 1);
END
GO
-- SP-TL-046 | ao-kieu | Áo thun nhún eo trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-046')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-kieu'), NULL, 'SP-TL-046', N'Áo thun nhún eo trang trí', 'ao-thun-nhun-eo-trang-tri-tl046', N'88% Polyester, 12% Spandex', N'Regular Fit', N'Áo thun nhún eo Nữ', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -317, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-046-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-046-DEN-S', 'BC-TL-046-DEN-S', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-046-DEN-M', 'BC-TL-046-DEN-M', 20, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-046-DEN-L', 'BC-TL-046-DEN-L', 15, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-046-DEN-XL', 'BC-TL-046-DEN-XL', 50, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-046-BE-S', 'BC-TL-046-BE-S', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-046-BE-M', 'BC-TL-046-BE-M', 39, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-046-BE-L', 'BC-TL-046-BE-L', 45, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-046-BE-XL', 'BC-TL-046-BE-XL', 35, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-046-NVY-S', 'BC-TL-046-NVY-S', 17, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-046-NVY-M', 'BC-TL-046-NVY-M', 56, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-046-NVY-L', 'BC-TL-046-NVY-L', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-046-NVY-XL', 'BC-TL-046-NVY-XL', 53, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-046-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-047 | ao-kieu | Áo thun nữ babytee, phối màu thời trang
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-047')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-kieu'), NULL, 'SP-TL-047', N'Áo thun nữ babytee, phối màu thời trang', 'ao-thun-nu-babytee-phoi-mau-thoi-trang-tl047', N'92.8% Cotton, 7.2% Polyester', N'Regular Fit', N'Áo thun Babytee Simplain phom ôm Raglan mang đậm phong cách Y2K trẻ trung cùng chất vải Cotton co giãn êm ái, giúp tôn lên đường cong tự nhiên và mang lại sự thoải mái cho nàng xuống phố.
Thiết kế dáng ôm tôn đường cong kết hợp cùng tay Raglan phối màu tương phản cá tính. Chiếc áo mang đậm phong cách Y2K trẻ trung, gọn gàng và nữ tính.
92.8% Cotton & 7.2% Polyester. Chất vải mềm mịn, thấm hút mồ hôi vượt trội và co giãn êm ái. Áo sở hữu độ bền cao, giữ phom dáng bền bỉ và hạn chế nhăn nhàu sau khi giặt.
Lựa chọn hoàn hảo cho nàng diện đi học, dạo phố hay hẹn hò cà phê. Áo kết hợp hoàn hảo cùng quần jeans ống rộng hoặc chân váy, mang lại cảm giác thoải mái tối đa.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 199000, 0, 1, DATEADD(HOUR, -324, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-047-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-047-TRG-S', 'BC-TL-047-TRG-S', 35, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-047-TRG-M', 'BC-TL-047-TRG-M', 19, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-047-TRG-L', 'BC-TL-047-TRG-L', 0, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-047-TRG-XL', 'BC-TL-047-TRG-XL', 53, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-047-TRG-2XL', 'BC-TL-047-TRG-2XL', 46, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-047-BE-S', 'BC-TL-047-BE-S', 6, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-047-BE-M', 'BC-TL-047-BE-M', 50, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-047-BE-L', 'BC-TL-047-BE-L', 39, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-047-BE-XL', 'BC-TL-047-BE-XL', 34, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-047-BE-2XL', 'BC-TL-047-BE-2XL', 19, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-047-be.webp', 1, 1);
END
GO
-- SP-TL-048 | ao-kieu | Áo Sơ mi nữ dáng xuông đuôi tôm thời trang phong cách
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-048')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-kieu'), NULL, 'SP-TL-048', N'Áo Sơ mi nữ dáng xuông đuôi tôm thời trang phong cách', 'ao-so-mi-nu-dang-xuong-duoi-tom-thoi-trang-phong-cach-tl048', N'100% Rayon', N'Slim Fit', N'Áo sơ mi dáng suông đuôi tôm form rộng phóng khoáng che khuyết điểm vòng hai sở hữu chất vải Rayon pha Polyamide nhăn tự nhiên thoáng khí không cần là ủi, mang lại diện mạo thanh lịch, chỉn chu và sự linh hoạt tối đa cho phái đẹp trong mọi hoàn cảnh.
Áo sơ mi dáng suông đuôi tôm sở hữu form rộng phóng khoáng giúp che khuyết điểm vòng hai hiệu quả, mang lại thiết kế tối giản, hiện đại và tôn nét thanh lịch tự nhiên cho phái đẹp .
Mẫu sơ mi thô nhăn này ứng dụng chất vải Rayon pha Polyamide cao cấp với bề mặt nhăn tự nhiên, thoáng khí và thấm hút tốt, kết hợp chất liệu mềm mại không cần là ủi cầu kỳ mà vẫn giữ form bền bỉ sau nhiều lần giặt .
Chiếc áo sơ mi công sở đa năng này phù hợp mọi hoàn cảnh, từ chỉn chu nơi công sở khi phối cùng quần âu đến năng động xuống phố cùng chân váy hoặc shorts, trở thành lựa chọn tối ưu cho ngày hè bận rộn .', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 350000, 0, 1, DATEADD(HOUR, -331, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Rayon - Viscose mềm rủ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Slim Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-xam.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-048-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-048-TRG-S', 'BC-TL-048-TRG-S', 30, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-048-TRG-M', 'BC-TL-048-TRG-M', 26, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-048-TRG-L', 'BC-TL-048-TRG-L', 26, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-048-TRG-XL', 'BC-TL-048-TRG-XL', 28, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-048-DEN-S', 'BC-TL-048-DEN-S', 55, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-048-DEN-M', 'BC-TL-048-DEN-M', 0, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-048-DEN-L', 'BC-TL-048-DEN-L', 4, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-048-DEN-XL', 'BC-TL-048-DEN-XL', 51, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-048-NVY-S', 'BC-TL-048-NVY-S', 23, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-048-NVY-M', 'BC-TL-048-NVY-M', 56, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-048-NVY-L', 'BC-TL-048-NVY-L', 55, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-048-NVY-XL', 'BC-TL-048-NVY-XL', 41, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-048-XAM-S', 'BC-TL-048-XAM-S', 25, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-048-XAM-M', 'BC-TL-048-XAM-M', 39, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-048-XAM-L', 'BC-TL-048-XAM-L', 43, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-048-XAM-XL', 'BC-TL-048-XAM-XL', 16, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-048-xam.webp', 1, 1);
END
GO
-- SP-TL-049 | vay | Quần váy nữ thời trang
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-049')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'vay'), NULL, 'SP-TL-049', N'Quần váy nữ thời trang', 'quan-vay-nu-thoi-trang-tl049', N'100% Cotton', N'Regular Fit', N'Quần váy Denim 40001534: Thiết kế vạt chéo trẻ trung tôn dáng, chất liệu 100% Cotton Denim dày dặn chuẩn form, mang lại sự thoải mái và năng động cho mọi buổi dạo phố, dã ngoại.
Gây ấn tượng với thiết kế vạt chéo trẻ trung giúp hack dáng cực đỉnh, mang lại cho nàng diện mạo năng động, khỏe khoắn và hiện đại.
Nhờ chất liệu 100% Cotton Denim bền bỉ và co giãn nhẹ, vải lên form rất dày dặn, chuẩn dáng mà vẫn thoáng mát, đặc biệt là cực kỳ bền màu qua nhiều lần giặt.
Đây là lựa chọn tối ưu cho những buổi đi chơi, dã ngoại hay dạo phố khi phối hợp hoàn hảo cùng T-shirt hoặc áo Polo, giúp bạn thoải mái vận động và tự tin mọi lúc mọi nơi.', N'S: eo 64-67cm | M: eo 68-71cm | L: eo 72-75cm | XL: eo 76-80cm', 399000, 1, 1, DATEADD(HOUR, -338, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-xanh-nhat.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-049-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-049-TRG-S', 'BC-TL-049-TRG-S', 57, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-049-TRG-M', 'BC-TL-049-TRG-M', 46, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-049-TRG-L', 'BC-TL-049-TRG-L', 20, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-049-TRG-XL', 'BC-TL-049-TRG-XL', 57, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-049-DEN-S', 'BC-TL-049-DEN-S', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-049-DEN-M', 'BC-TL-049-DEN-M', 26, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-049-DEN-L', 'BC-TL-049-DEN-L', 54, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-049-DEN-XL', 'BC-TL-049-DEN-XL', 42, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-049-XNH-S', 'BC-TL-049-XNH-S', 18, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-049-XNH-M', 'BC-TL-049-XNH-M', 54, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-049-XNH-L', 'BC-TL-049-XNH-L', 46, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-049-XNH-XL', 'BC-TL-049-XNH-XL', 38, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-049-xanh-nhat.webp', 1, 1);
END
GO
-- SP-TL-050 | dam | Đầm nữ suông cotton có túi 2 bên
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-050')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'dam'), NULL, 'SP-TL-050', N'Đầm nữ suông cotton có túi 2 bên', 'dam-nu-suong-cotton-co-tui-2-ben-tl050', N'60% Cotton, 40% Polyester', N'Relaxed Fit', N'Đầm suông Cotton vai chờm với form dáng hiện đại che khuyết điểm tối ưu sở hữu chất vải Cotton pha mềm mát chống nhăn tốt phối hai túi hông tiện lợi giúp mang lại diện mạo thanh lịch, trẻ trung cho phái đẹp từ nhà ra phố.
Đầm vai chờm sở hữu dáng suông hiện đại giúp che khuyết điểm tinh tế cùng thiết kế vai chờm tạo hiệu ứng vai thon mang lại diện mạo thanh lịch và năng động cho phái đẹp.
Váy suông Simplain ứng dụng chất liệu Cotton pha mềm mại thoáng mát giúp hạn chế nhăn tối đa kết hợp hai túi dọc bên hông tiện lợi hỗ trợ giữ form dáng bền bỉ và phẳng phiu sau nhiều lần giặt giũ.
Đầm dáng suông mang đến sự đa năng cho mọi hoàn cảnh khi giúp nàng tự tin đi làm dạo phố hoặc mặc nhà, dễ dàng kết hợp hoàn hảo cùng giày thể thao hoặc sandals cho tổng thể gọn gàng trẻ trung.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 1, 1, DATEADD(HOUR, -345, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Relaxed Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-hong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-050-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-050-XAM-S', 'BC-TL-050-XAM-S', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-050-XAM-M', 'BC-TL-050-XAM-M', 57, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-050-XAM-L', 'BC-TL-050-XAM-L', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-050-XAM-XL', 'BC-TL-050-XAM-XL', 16, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-050-HNG-S', 'BC-TL-050-HNG-S', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-050-HNG-M', 'BC-TL-050-HNG-M', 20, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-050-HNG-L', 'BC-TL-050-HNG-L', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-050-HNG-XL', 'BC-TL-050-HNG-XL', 21, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-050-hong.webp', 1, 1);
END
GO
-- SP-TL-051 | do-bo | Bộ quần áo nữ mặc nhà thư giãn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-051')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-bo'), NULL, 'SP-TL-051', N'Bộ quần áo nữ mặc nhà thư giãn', 'bo-quan-ao-nu-mac-nha-thu-gian-tl051', N'Áo: 73% Cotton, 27% Polyester/ Quần: 45% Cototn, 55% Polyester', N'Regular Fit', N'Bộ mặc nhà nữ có thiết kế tối giản, trẻ trung với tay áo Raglan và họa tiết in tinh tế. Form dáng suông vừa vặn, mang đến vẻ ngoài gọn gàng, thoải mái khi ở nhà.
Bộ mặc nhà nữ kết hợp chất liệu Cotton mềm mại cùng sợi vải bền bỉ, thoáng khí và thấm hút tốt. Quần có cạp chun co giãn nhẹ nhàng, hạn chế hằn da, mang lại cảm giác dễ chịu suốt ngày dài.
Bộ mặc nhà nữ phù hợp để thư giãn, mặc ngủ hoặc vận động nhẹ nhàng tại nhà, giúp bạn luôn thoải mái trong mọi hoạt động thường ngày.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 1, 1, DATEADD(HOUR, -352, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-hong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-051-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-051-HNG-S', 'BC-TL-051-HNG-S', 29, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-051-HNG-M', 'BC-TL-051-HNG-M', 45, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-051-HNG-L', 'BC-TL-051-HNG-L', 55, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-051-HNG-XL', 'BC-TL-051-HNG-XL', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-051-TRG-S', 'BC-TL-051-TRG-S', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-051-TRG-M', 'BC-TL-051-TRG-M', 29, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-051-TRG-L', 'BC-TL-051-TRG-L', 59, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-051-TRG-XL', 'BC-TL-051-TRG-XL', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-051-trang.webp', 1, 1);
END
GO
-- SP-TL-052 | do-bo | Bộ đồ nam áo cộc tay, quần shorts
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-052')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-bo'), NULL, 'SP-TL-052', N'Bộ đồ nam áo cộc tay, quần shorts', 'bo-do-nam-ao-coc-tay-quan-shorts-tl052', N'95% Cotton, 5% Spandex', N'Regular Fit', N'Bộ đồ nam Cotton 40005891 thêu hạc thanh lịch trên nền vải co giãn đa chiều mềm mịn, mang lại diện mạo gọn gàng và sự thoải mái tối đa từ nhà ra phố.
Sở hữu dáng suông cùng thiết kế cổ tròn phóng khoáng. Sự kết hợp giữa màu sắc đơn điệu và điểm nhấn thêu hạc tinh tế mang lại cho phái mạnh diện mạo vô cùng gọn gàng, thanh lịch.
Sự kết hợp giữa Cotton tự nhiên và Spandex giúp bộ đồ có khả năng co giãn đa chiều cùng độ thấm hút vượt trội. Bề mặt vải mềm mịn cao cấp giúp giữ form dáng bền bỉ và hoàn toàn không lo bai dão sau khi giặt.
Sản phẩm cực kỳ linh hoạt để diện từ nhà ra phố, dù là đi dạo, đi cafe hay tham gia các hoạt động vận động nhẹ. Bộ đồ mang lại cảm giác thoải mái tối đa, đồng hành cùng bạn trong mọi hoạt động thường nhật.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 399000, 0, 1, DATEADD(HOUR, -359, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-nau.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-052-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-052-NAU-S', 'BC-TL-052-NAU-S', 16, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-052-NAU-M', 'BC-TL-052-NAU-M', 5, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-052-NAU-L', 'BC-TL-052-NAU-L', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-052-NAU-XL', 'BC-TL-052-NAU-XL', 48, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-052-DEN-S', 'BC-TL-052-DEN-S', 60, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-052-DEN-M', 'BC-TL-052-DEN-M', 16, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-052-DEN-L', 'BC-TL-052-DEN-L', 27, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-052-DEN-XL', 'BC-TL-052-DEN-XL', 42, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-052-den.webp', 1, 1);
END
GO
-- SP-TL-053 | do-bo | Bộ quần áo nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-053')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-bo'), NULL, 'SP-TL-053', N'Bộ quần áo nữ', 'bo-quan-ao-nu-tl053', N'100% Cotton', N'Regular Fit', N'Bộ đồ mặc nhà 40005898 nổi bật với thiết kế cổ sen tròn trẻ trung cùng chất liệu 100% Cotton xốp tự nhiên thoáng mát, mang lại sự gọn gàng và thoải mái tuyệt đối khi ở nhà.
Thiết kế form suông rộng rãi kết hợp cùng chi tiết cổ sen tròn trẻ trung. Kiểu dáng tối giản giúp tôn lên nét dịu dàng, gọn gàng của phái đẹp trong mọi hoạt động tại gia.
100% Cotton xốp tự nhiên. Chất vải mang lại khả năng thấm hút vượt trội và thoáng khí tối đa. Với bề mặt nhăn nhẹ đặc trưng, bộ đồ hoàn toàn không cần là ủi và cực kỳ êm ái cho làn da nhạy cảm.
Đây là lựa chọn hoàn hảo để bạn nghỉ ngơi, làm việc tại nhà hoặc diện đi dạo phố gần nhờ cảm giác dễ chịu, thoải mái trong từng chuyển động.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 449000, 0, 1, DATEADD(HOUR, -366, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-hong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-053-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-053-HNG-S', 'BC-TL-053-HNG-S', 27, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-053-HNG-M', 'BC-TL-053-HNG-M', 28, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-053-HNG-L', 'BC-TL-053-HNG-L', 44, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-053-HNG-XL', 'BC-TL-053-HNG-XL', 5, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-053-XDG-S', 'BC-TL-053-XDG-S', 31, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-053-XDG-M', 'BC-TL-053-XDG-M', 22, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-053-XDG-L', 'BC-TL-053-XDG-L', 16, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-053-XDG-XL', 'BC-TL-053-XDG-XL', 27, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-053-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-054 | hoodie | Áo khoác hoodie nỉ thời trang bốn mùa
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-054')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'hoodie'), NULL, 'SP-TL-054', N'Áo khoác hoodie nỉ thời trang bốn mùa', 'ao-khoac-hoodie-ni-thoi-trang-bon-mua-tl054', N'85% Cotton, 15% Poyester', N'Regular Fit', N'Áo khoác nỉ Unisex 40004135 mang phom dáng suông tối giản năng động cùng chất nỉ cao cấp mềm mịn, tích hợp khả năng chống tia UV và giữ ấm nhẹ nhàng cho mọi giới tính.
Sở hữu form dáng suông cùng bo gấu gọn gàng đầy khỏe khoắn. Với thiết kế tối giản và hiện đại, sản phẩm dễ dàng tôn lên phong cách năng động cho cả nam và nữ.
Chất liệu nỉ cao cấp dày dặn. Vải áo không chỉ mềm mịn mà còn tích hợp khả năng chống tia UV cản nắng hiệu quả.
Áo rất thoáng khí, giúp giữ ấm nhẹ nhàng khi đi xe hoặc khi ngồi trong phòng điều hòa.
Sản phẩm là lựa chọn hoàn hảo để đi làm hay dạo phố nhờ tính năng dễ phối cùng quần jeans, chân váy, kết hợp cùng khóa kéo và mũ trùm tiện lợi trước mọi điều kiện thời tiết.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 499000, 1, 1, DATEADD(HOUR, -373, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-nau.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-be.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-054-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-054-DEN-S', 'BC-TL-054-DEN-S', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-054-DEN-M', 'BC-TL-054-DEN-M', 32, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-054-DEN-L', 'BC-TL-054-DEN-L', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-054-DEN-XL', 'BC-TL-054-DEN-XL', 54, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-054-DEN-2XL', 'BC-TL-054-DEN-2XL', 20, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-054-XAM-S', 'BC-TL-054-XAM-S', 16, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-054-XAM-M', 'BC-TL-054-XAM-M', 38, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-054-XAM-L', 'BC-TL-054-XAM-L', 44, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-054-XAM-XL', 'BC-TL-054-XAM-XL', 15, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-054-XAM-2XL', 'BC-TL-054-XAM-2XL', 2, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-054-NAU-S', 'BC-TL-054-NAU-S', 37, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-054-NAU-M', 'BC-TL-054-NAU-M', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-054-NAU-L', 'BC-TL-054-NAU-L', 40, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-054-NAU-XL', 'BC-TL-054-NAU-XL', 52, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-054-NAU-2XL', 'BC-TL-054-NAU-2XL', 39, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-054-BE-S', 'BC-TL-054-BE-S', 20, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-054-BE-M', 'BC-TL-054-BE-M', 2, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-054-BE-L', 'BC-TL-054-BE-L', 45, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-054-BE-XL', 'BC-TL-054-BE-XL', 53, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-054-BE-2XL', 'BC-TL-054-BE-2XL', 0, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-054-be.webp', 1, 1);
END
GO
-- SP-TL-055 | hoodie | Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-055')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'hoodie'), NULL, 'SP-TL-055', N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', 'ao-hoodie-nam-nu-mu-lien-chat-lieu-ni-day-dan-tl055', N'58% Cotton, 42% Polyester', N'Regular Fit', N'Áo Hoodie Nam Nữ Unisex - Chất Nỉ Bông Dày Dặn, Form Rộng Trendy
Đón đầu xu hướng thu đông với mẫu áo Hoodie nam nữ (Unisex) mũ liền "quốc dân". Không quá cầu kỳ nhưng vẫn cực chất, đây là item must-have trong tủ đồ nhờ chất liệu nỉ bông dày dặn "cân" mọi đợt gió mùa, cùng phom dáng rộng rãi mang đậm phong cách Streetwear.
Áo hoodie Unisex được làm từ chất liệu nỉ bông dày dặn: Điểm "ăn tiền" nhất của sản phẩm là định lượng vải cao, mặt vải đanh, lì và siêu dày dặn . Bên trong lót lớp bông mịn giúp giữ nhiệt cực tốt, cam kết không xù lông, không bai dão sau khi giặt.
Áo hoodie Unisex được thiết kế mũ liền 2 lớp đứng form: Phần mũ trùm đầu được may 2 lớp dày dặn, to rộng và đứng form (không bị rũ xuống vai), giúp chắn gió hiệu quả và tạo nên vẻ ngoài "cool ngầu" khi đội lên.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 399000, 0, 1, DATEADD(HOUR, -380, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-055-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-055-TRG-S', 'BC-TL-055-TRG-S', 53, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-055-TRG-M', 'BC-TL-055-TRG-M', 15, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-055-TRG-L', 'BC-TL-055-TRG-L', 36, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-055-TRG-XL', 'BC-TL-055-TRG-XL', 51, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-055-TRG-2XL', 'BC-TL-055-TRG-2XL', 45, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-055-BE-S', 'BC-TL-055-BE-S', 37, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-055-BE-M', 'BC-TL-055-BE-M', 60, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-055-BE-L', 'BC-TL-055-BE-L', 1, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-055-BE-XL', 'BC-TL-055-BE-XL', 59, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-055-BE-2XL', 'BC-TL-055-BE-2XL', 45, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-055-DEN-S', 'BC-TL-055-DEN-S', 21, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-055-DEN-M', 'BC-TL-055-DEN-M', 60, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-055-DEN-L', 'BC-TL-055-DEN-L', 22, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-055-DEN-XL', 'BC-TL-055-DEN-XL', 4, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-055-DEN-2XL', 'BC-TL-055-DEN-2XL', 30, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-055-den.webp', 1, 1);
END
GO
-- SP-TL-056 | hoodie | Áo hoodie nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-056')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'hoodie'), NULL, 'SP-TL-056', N'Áo hoodie nam', 'ao-hoodie-nam-tl056', N'88% Cotton, 12% Polyester', N'Regular Fit', N'Áo hoodie nam có form suông hiện đại, thiết kế tối giản với mũ liền, dây rút và túi ốp tiện lợi, mang phong cách trẻ trung, năng động.
Áo hoodie nam được làm từ vải da cá với 88% Cotton tự nhiên, mềm mại, thoáng khí và thấm hút tốt. Chất vải bền đẹp, giữ form ổn định, giữ ấm vừa phải mà không gây bí bách khi vận động.
Áo hoodie nam phù hợp đi học, đi làm hoặc dạo phố. Dễ phối cùng quần nỉ đồng bộ, tạo set đồ trẻ trung, chỉn chu và thoải mái suốt ngày dài.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 449000, 0, 1, DATEADD(HOUR, -387, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-056-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-056-BE-S', 'BC-TL-056-BE-S', 35, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-056-BE-M', 'BC-TL-056-BE-M', 60, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-056-BE-L', 'BC-TL-056-BE-L', 21, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-056-BE-XL', 'BC-TL-056-BE-XL', 8, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-056-NAU-S', 'BC-TL-056-NAU-S', 16, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-056-NAU-M', 'BC-TL-056-NAU-M', 48, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-056-NAU-L', 'BC-TL-056-NAU-L', 53, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-056-NAU-XL', 'BC-TL-056-NAU-XL', 23, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-056-nau.webp', 1, 1);
END
GO
-- SP-TL-057 | sweater | Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-057')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sweater'), NULL, 'SP-TL-057', N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', 'ao-ni-sweatshirt-nam-nu-hoa-tiet-theu-chu-nang-dong-tl057', N'70% Cotton, 26% Polyester, 4% Spandex', N'Regular Fit', N'Áo Nỉ Unisex Cổ Tròn (Sweatshirt) Thêu Logo Chữ T - Phong Cách Preppy Năng Động
Item "must-have" cho các cặp đôi hoặc bất kỳ ai yêu thích phong cách unisex tối giản. Chiếc áo nỉ (sweatshirt) chui đầu này là đại diện hoàn hảo cho xu hướng Preppy (học đường), mang lại vẻ ngoài trẻ trung, năng động mà không kém phần sành điệu.
Chất Nỉ Mềm Mại, Giữ Ấm: Sử dụng chất liệu nỉ cao cấp, bề mặt vải mềm mịn, giúp giữ ấm cơ thể hiệu quả trong tiết trời se lạnh mà vẫn đảm bảo sự thoải mái, dễ chịu suốt cả ngày.
Điểm Nhấn Logo Thêu Chữ T: Họa tiết chữ "T" được thêu đáp (appliqué) nổi bật trên ngực, mang đậm tinh thần Varsity cổ điển, tạo điểm nhấn thu hút, cá tính cho chiếc áo.
Cổ Tròn Basic Dễ Phối Đồ: Thiết kế cổ tròn (crewneck) cơ bản giúp bạn dễ dàng "mix & match" với mọi item, từ mặc lót áo sơ mi bên trong đến phối cùng quần short, chân váy.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 1, 1, DATEADD(HOUR, -394, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-nau.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-057-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-057-XAM-S', 'BC-TL-057-XAM-S', 30, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-057-XAM-M', 'BC-TL-057-XAM-M', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-057-XAM-L', 'BC-TL-057-XAM-L', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-057-XAM-XL', 'BC-TL-057-XAM-XL', 44, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-057-XAM-2XL', 'BC-TL-057-XAM-2XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-057-DEN-S', 'BC-TL-057-DEN-S', 59, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-057-DEN-M', 'BC-TL-057-DEN-M', 53, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-057-DEN-L', 'BC-TL-057-DEN-L', 35, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-057-DEN-XL', 'BC-TL-057-DEN-XL', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-057-DEN-2XL', 'BC-TL-057-DEN-2XL', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-057-NVY-S', 'BC-TL-057-NVY-S', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-057-NVY-M', 'BC-TL-057-NVY-M', 4, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-057-NVY-L', 'BC-TL-057-NVY-L', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-057-NVY-XL', 'BC-TL-057-NVY-XL', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-057-NVY-2XL', 'BC-TL-057-NVY-2XL', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-057-NAU-S', 'BC-TL-057-NAU-S', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-057-NAU-M', 'BC-TL-057-NAU-M', 59, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-057-NAU-L', 'BC-TL-057-NAU-L', 59, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-057-NAU-XL', 'BC-TL-057-NAU-XL', 26, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-057-NAU-2XL', 'BC-TL-057-NAU-2XL', 24, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-057-nau.webp', 1, 1);
END
GO
-- SP-TL-058 | sweater | Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-058')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sweater'), NULL, 'SP-TL-058', N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', 'ao-sweatshirt-nam-gau-bo-chun-hoa-tiet-chu-theu-trang-tri-tl058', N'80% Cotton, 20% Polyester', N'Regular Fit', N'Áo sweatshirt nỉ chui đầu với thiết kế ống tay và gấu bo chun mang tới vẻ năng động cho chàng!
Áo sweatshirt chui đầu theo phong cách đơn giản, hiện đại, phù hợp mặc hằng ngày hoặc trong nhiều hoàn cảnh khác nhau. Kiểu dáng chui đầu tiện lợi, dễ mặc, mang lại sự thoải mái khi sử dụng.
Thiết kế gọn gàng kết hợp chi tiết trang trí tinh tế giúp chiếc áo dễ phối đồ, đáp ứng tốt nhu cầu mặc thường ngày.
Sản phẩm được làm từ 80% Cotton và 20% Polyester, mang đến bề mặt vải mềm mại, thoáng khí và thấm hút mồ hôi tốt. Chất liệu có độ bền cao, ít nhăn và giữ form ổn định sau nhiều lần giặt.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -401, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-058-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-058-BE-S', 'BC-TL-058-BE-S', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-058-BE-M', 'BC-TL-058-BE-M', 38, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-058-BE-L', 'BC-TL-058-BE-L', 43, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-058-BE-XL', 'BC-TL-058-BE-XL', 20, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-058-BE-2XL', 'BC-TL-058-BE-2XL', 26, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-058-XDG-S', 'BC-TL-058-XDG-S', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-058-XDG-M', 'BC-TL-058-XDG-M', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-058-XDG-L', 'BC-TL-058-XDG-L', 21, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-058-XDG-XL', 'BC-TL-058-XDG-XL', 18, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-058-XDG-2XL', 'BC-TL-058-XDG-2XL', 26, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-058-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-059 | sweater | Áo sweatshirt chui đầu nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-059')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sweater'), NULL, 'SP-TL-059', N'Áo sweatshirt chui đầu nam', 'ao-sweatshirt-chui-dau-nam-tl059', N'58% Cotton, 38% Polyester, 4% Spandex', N'Regular Fit', N'Áo sweatshirt nam – Đi làm lịch sự, dạo phố phong cách.
Phom dáng Regular fit cổ tròn kết hợp chi tiết bo gọn gàng giúp áo sweatshirt nam Simplain mang vẻ ngoài thanh lịch và thoải mái vận động.
Áo sweatshirt nam được làm từ chất dệt kim mềm nhẹ co giãn tự nhiên, giữ phom chuẩn không bai gião, thoáng khí và giữ ấm nhẹ ngày se lạnh.
Áo sweatshirt nam với thiết kế tối giản dễ ứng dụng: phối cùng sơ mi đi làm lịch sự, mix quần jeans dạo phố hay mặc đơn thoải mái tại nhà.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -8, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-059-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-059-XAM-S', 'BC-TL-059-XAM-S', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-059-XAM-M', 'BC-TL-059-XAM-M', 18, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-059-XAM-L', 'BC-TL-059-XAM-L', 52, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-059-XAM-XL', 'BC-TL-059-XAM-XL', 49, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-059-XAM-2XL', 'BC-TL-059-XAM-2XL', 28, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-059-NVY-S', 'BC-TL-059-NVY-S', 60, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-059-NVY-M', 'BC-TL-059-NVY-M', 40, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-059-NVY-L', 'BC-TL-059-NVY-L', 26, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-059-NVY-XL', 'BC-TL-059-NVY-XL', 22, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-059-NVY-2XL', 'BC-TL-059-NVY-2XL', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-059-DEN-S', 'BC-TL-059-DEN-S', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-059-DEN-M', 'BC-TL-059-DEN-M', 25, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-059-DEN-L', 'BC-TL-059-DEN-L', 7, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-059-DEN-XL', 'BC-TL-059-DEN-XL', 27, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-059-DEN-2XL', 'BC-TL-059-DEN-2XL', 17, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-059-XDG-S', 'BC-TL-059-XDG-S', 52, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-059-XDG-M', 'BC-TL-059-XDG-M', 29, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-059-XDG-L', 'BC-TL-059-XDG-L', 23, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-059-XDG-XL', 'BC-TL-059-XDG-XL', 19, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-059-XDG-2XL', 'BC-TL-059-XDG-2XL', 42, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-059-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-060 | do-the-thao | Áo chống nắng nữ Simplain Ice kiểu dáng thể thao năng động
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-060')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-the-thao'), NULL, 'SP-TL-060', N'Áo chống nắng nữ Simplain Ice kiểu dáng thể thao năng động', 'ao-chong-nang-nu-simplain-ice-kieu-dang-the-thao-nang-dong-tl060', N'80% Nylon, 20% Spandex', N'Regular Fit', N'Với thiết kế đa dạng, phong cách thể thao áo khoác chống nắng Simplain Ice 40003398 không chỉ bảo vệ toàn diện mà còn tôn lên vẻ ngoài năng động của bạn!
Thiết kế đột phá gom trọn tính năng của áo khoác, mũ rộng, khẩu trang và tay áo xỏ ngón.
Chỉ cần một chiếc áo là đủ để bảo vệ toàn diện, giúp bạn tiết kiệm thời gian và loại bỏ sự rườm rà của các phụ kiện đi kèm.
Chất vải hiện đại thấm hút tốt, mang lại cảm giác mát lạnh, sảng khoái suốt ngày hè.
Đạt chỉ số UPF 50+ đỉnh cao được Viện Dệt May Việt Nam chứng nhận, giúp ngăn chặn mọi tổn thương cho da do tia UV gây ra.
Form dáng thời trang, trẻ trung, là lựa chọn hoàn hảo cho mọi hoạt động ngoài trời như lái xe máy, đi dạo hay dã ngoại.
Mua sắm hoàn toàn an tâm tại Simplain với chính sách bảo hành 1 đổi 1 nếu không hài lòng.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 1, 1, DATEADD(HOUR, -15, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-060-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-060-DEN-S', 'BC-TL-060-DEN-S', 43, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-060-DEN-M', 'BC-TL-060-DEN-M', 27, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-060-DEN-L', 'BC-TL-060-DEN-L', 23, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-060-DEN-XL', 'BC-TL-060-DEN-XL', 47, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-060-DEN-2XL', 'BC-TL-060-DEN-2XL', 36, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-060-TRG-S', 'BC-TL-060-TRG-S', 51, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-060-TRG-M', 'BC-TL-060-TRG-M', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-060-TRG-L', 'BC-TL-060-TRG-L', 46, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-060-TRG-XL', 'BC-TL-060-TRG-XL', 34, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-060-TRG-2XL', 'BC-TL-060-TRG-2XL', 34, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-060-trang.webp', 1, 1);
END
GO
-- SP-TL-061 | do-the-thao | Áo thun thể thao nam siêu nhẹ thoáng khí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-061')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-the-thao'), NULL, 'SP-TL-061', N'Áo thun thể thao nam siêu nhẹ thoáng khí', 'ao-thun-the-thao-nam-sieu-nhe-thoang-khi-tl061', N'100% Polyester', N'Regular Fit', N'Áo thun thể thao nam Simplain với phong cách tối giản (Minimalism) có tính ứng dụng đa năng giúp bạn tự tin diện từ phòng tập ra phố, hay tham gia các hoạt động ngoại khóa mà vẫn đảm bảo sự lịch sự, năng động.
Áo thun sport hiện đại kết hợp cùng đường cắt vát tay Raglan giúp tăng phạm vi chuyển động của cánh tay, tạo diện mạo gọn gàng và nam tính.
Áo thun thể thao được làm từ 100% Polyester siêu nhẹ. Thoáng khí, khô nhanh, không nhăn nhúm. Co giãn đa chiều, bền bỉ qua nhiều lần giặt.
Sẵn sàng cho mọi vận động: tập gym, chạy bộ, dạo phố. Cảm giác nhẹ tênh, thoải mái suốt ngày dài.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 350000, 0, 1, DATEADD(HOUR, -22, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-061-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-061-NVY-S', 'BC-TL-061-NVY-S', 45, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-061-NVY-M', 'BC-TL-061-NVY-M', 46, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-061-NVY-L', 'BC-TL-061-NVY-L', 35, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-061-NVY-XL', 'BC-TL-061-NVY-XL', 29, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-061-NVY-2XL', 'BC-TL-061-NVY-2XL', 34, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-061-XAM-S', 'BC-TL-061-XAM-S', 24, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-061-XAM-M', 'BC-TL-061-XAM-M', 4, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-061-XAM-L', 'BC-TL-061-XAM-L', 33, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-061-XAM-XL', 'BC-TL-061-XAM-XL', 47, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-061-XAM-2XL', 'BC-TL-061-XAM-2XL', 57, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-061-DEN-S', 'BC-TL-061-DEN-S', 1, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-061-DEN-M', 'BC-TL-061-DEN-M', 34, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-061-DEN-L', 'BC-TL-061-DEN-L', 57, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-061-DEN-XL', 'BC-TL-061-DEN-XL', 39, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-061-DEN-2XL', 'BC-TL-061-DEN-2XL', 42, 350000, 210000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-061-den.webp', 1, 1);
END
GO
-- SP-TL-062 | do-the-thao | Áo Polo nam thể thao tay raglan mát lạnh
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-062')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-the-thao'), NULL, 'SP-TL-062', N'Áo Polo nam thể thao tay raglan mát lạnh', 'ao-polo-nam-the-thao-tay-raglan-mat-lanh-tl062', N'100% Polyester', N'Regular Fit', N'Áo Polo Thể Thao Simplain form suông tay Raglan năng động sở hữu chất thun mát lạnh thoát nhiệt nhanh, co giãn tối ưu và chống nhăn, mang lại vẻ ngoài khỏe khoắn, lịch sự cùng sự thoải mái tuyệt đối cho phái mạnh từ phòng tập ra phố.
Áo polo thể thao nam sở hữu form suông cùng thiết kế tay Raglan năng động và phối sườn tối giản, giúp tôn lên vóc dáng khỏe khoắn, hiện đại cho người mặc.
Mẫu áo polo tập gym này ứng dụng chất thun mát lạnh với bề mặt mềm mịn cho khả năng thoát nhiệt nhanh, co giãn tối ưu, chống nhăn và giữ form chuẩn sau nhiều lần giặt.
Chiếc áo thun thể thao có cổ này cực kỳ đa năng cho mọi hoạt động từ tập luyện, chơi thể thao đến dạo phố, giúp phái mạnh thoải mái vận động cả ngày dài mà vẫn giữ vẻ lịch sự.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 399000, 0, 1, DATEADD(HOUR, -29, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-062-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-062-DEN-M', 'BC-TL-062-DEN-M', 40, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-062-DEN-L', 'BC-TL-062-DEN-L', 17, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-062-DEN-XL', 'BC-TL-062-DEN-XL', 48, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-062-DEN-2XL', 'BC-TL-062-DEN-2XL', 20, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-062-NVY-M', 'BC-TL-062-NVY-M', 5, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-062-NVY-L', 'BC-TL-062-NVY-L', 43, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-062-NVY-XL', 'BC-TL-062-NVY-XL', 31, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-062-NVY-2XL', 'BC-TL-062-NVY-2XL', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-062-XAM-M', 'BC-TL-062-XAM-M', 29, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-062-XAM-L', 'BC-TL-062-XAM-L', 48, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-062-XAM-XL', 'BC-TL-062-XAM-XL', 37, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-062-XAM-2XL', 'BC-TL-062-XAM-2XL', 25, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-062-xam.webp', 1, 1);
END
GO
-- SP-TL-063 | tui-deo-cheo | Túi đeo chéo
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-063')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-deo-cheo'), NULL, 'SP-TL-063', N'Túi đeo chéo', 'tui-deo-cheo-tl063', N'Polyester', NULL, N'ĐẶC ĐIỂM SẢN PHẨM
- Túi xách nữ công sở được làm từ chất liệu da tổng hợp cao cấp, bền đẹp trong quá trình sử dụng. Form túi lớn cùng với những đường chỉ khâu vô cùng tỉ mỉ, giúp bạn chứa đồ thoải mái mà không lo ngại đều gì.
- Với item này nàng có thể đa dạng biến hóa từ style công sở sành điệu hay đi dạo phố đều được.
- Chất liệu polyester mềm mại chống thấm nước, dễ dàng vệ sinh với khăn mềm, xà phòng và nước.
- Phù hợp đi chơi, dạo phố cùng bạn bè hay đi làm công sở.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 299000, 1, 1, DATEADD(HOUR, -36, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-hong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-tim.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-063-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-063-HNG-FS', 'BC-TL-063-HNG-FS', 0, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-063-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-063-XDG-FS', 'BC-TL-063-XDG-FS', 41, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-063-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-063-DEN-FS', 'BC-TL-063-DEN-FS', 49, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-063-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#7C3AED'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-063-TIM-FS', 'BC-TL-063-TIM-FS', 35, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-063-tim.webp', 1, 1);
END
GO
-- SP-TL-064 | tui-deo-cheo | Túi đeo chéo (Đen/Be)
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-064')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-deo-cheo'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-064', N'Túi đeo chéo (Đen/Be)', 'tui-deo-cheo-den-be-tl064', N'Polyester', NULL, N'ĐẶC ĐIỂM SẢN PHẨM
- Túi xách nữ công sở được làm từ chất liệu da tổng hợp cao cấp, bền đẹp trong quá trình sử dụng. Form túi lớn cùng với những đường chỉ khâu vô cùng tỉ mỉ, giúp bạn chứa đồ thoải mái mà không lo ngại đều gì.
- Với item này nàng có thể đa dạng biến hóa từ style công sở sành điệu hay đi dạo phố đều được.
- Chất liệu polyester mềm mại chống thấm nước, dễ dàng vệ sinh với khăn mềm, xà phòng và nước.
- Phù hợp đi chơi, dạo phố cùng bạn bè hay đi làm công sở.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 0, 1, DATEADD(HOUR, -43, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-064-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-064-DEN-FS', 'BC-TL-064-DEN-FS', 28, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-064-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-064-BE-FS', 'BC-TL-064-BE-FS', 1, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-064-be.webp', 1, 1);
END
GO
-- SP-TL-065 | tui-deo-cheo | Túi đeo chéo nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-065')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-deo-cheo'), NULL, 'SP-TL-065', N'Túi đeo chéo nữ', 'tui-deo-cheo-nu-tl065', N'Vải Polyester bền màu', NULL, N'ĐẶC ĐIỂM SẢN PHẨM
- Túi xách nữ công sở được làm từ chất liệu da tổng hợp cao cấp, bền đẹp trong quá trình sử dụng. Form túi lớn cùng với những đường chỉ khâu vô cùng tỉ mỉ, giúp bạn chứa đồ thoải mái mà không lo ngại đều gì.
- Với item này nàng có thể đa dạng biến hóa từ style công sở sành điệu hay đi dạo phố đều được.
- Chất liệu da tổng hợp cao cấp, không nổ da, không bong tróc.
- Bề mặc da chống thấm nước, dễ dàng vệ sinh với khăn mềm, xà phòng và nước.
- Phù hợp đi chơi, dạo phố cùng bạn bè hay đi làm công sở.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 499000, 0, 1, DATEADD(HOUR, -50, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-065-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-065-DEN-FS', 'BC-TL-065-DEN-FS', 57, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-065-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-065-BE-FS', 'BC-TL-065-BE-FS', 7, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-065-be.webp', 1, 1);
END
GO
-- SP-TL-066 | balo | Balo thông minh chống trộm chống nước, vừa laptop 15.6 inch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-066')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'balo'), NULL, 'SP-TL-066', N'Balo thông minh chống trộm chống nước, vừa laptop 15.6 inch', 'balo-thong-minh-chong-trom-chong-nuoc-vua-laptop-15-6-inch-tl066', N'Polyester', NULL, N'Balo thông minh chống trộm, chống nước: sẵn sàng gọn nhẹ cho việc di chuyển gọn nhẹ!
Balo thông minh với kích thước 40×28×17cm đựng vừa laptop 15.6" và đồ dùng cá nhân.
Chiếc ba lô thông minh có thiết kế chống trộm đặc biệt, phù hợp với nhân viên văn phòng cần mang nhiều tài liệu, laptop, di chuyển nhiều.
Ba lô chống nước với chất liệu Polyester - Chống thấm và mưa phùn.
Balo có thiết kế đặc biệt với khoá kéo kèm khung thép chống trộm, an toàn tuyệt đối.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 899000, 1, 1, DATEADD(HOUR, -57, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-hong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-be.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-066-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-066-HNG-FS', 'BC-TL-066-HNG-FS', 26, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-066-hong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-066-DEN-FS', 'BC-TL-066-DEN-FS', 22, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-066-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-066-NVY-FS', 'BC-TL-066-NVY-FS', 39, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-066-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-066-BE-FS', 'BC-TL-066-BE-FS', 29, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-066-be.webp', 1, 1);
END
GO
-- SP-TL-067 | balo | Balo chống nước siêu nhẹ, vừa laptop 14-15 inch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-067')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'balo'), NULL, 'SP-TL-067', N'Balo chống nước siêu nhẹ, vừa laptop 14-15 inch', 'balo-chong-nuoc-sieu-nhe-vua-laptop-14-15-inch-tl067', N'Polyester', NULL, N'Balo 40001932 của Simplain với thiết kế siêu rộng chứa vừa laptop 15 inch, chất liệu chống nước bền bỉ và đệm vai êm ái chính là trợ thủ đắc lực giúp bạn bảo vệ thiết bị, sắp xếp gọn gàng đồ đạc khi đi làm hay đi học.
Chất liệu Polyester chống nước ưu việt: Bề mặt vải bền bỉ, có khả năng chống thấm nước và chống mưa phùn hiệu quả, bảo vệ an toàn tuyệt đối cho đồ đạc và thiết bị điện tử bên trong.
Kích thước siêu rộng rãi (39×29×15cm): Không gian chứa đồ bên trong balo lớn cùng thiết kế các ngăn thông minh giúp bạn phân loại và sắp xếp đồ đạc, tài liệu một cách ngăn nắp, gọn gàng, bảo vệ an toàn cho các dòng laptop từ 14 inch đến 15 inch.
Balo có thiết kế thông minh, quai đeo êm vai, dễ dàng điều chỉnh độ dài quai phù hợp. Phù hợp nhân viên văn phòng cần mang nhiều tài liệu và laptop, di chuyển đường xa,...', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 349000, 0, 1, DATEADD(HOUR, -64, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-hong.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-067-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-067-BE-FS', 'BC-TL-067-BE-FS', 0, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-067-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-067-DEN-FS', 'BC-TL-067-DEN-FS', 28, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-067-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-067-XAM-FS', 'BC-TL-067-XAM-FS', 49, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-067-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-067-HNG-FS', 'BC-TL-067-HNG-FS', 2, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-067-hong.webp', 1, 1);
END
GO
-- SP-TL-068 | balo | Balo trượt nước siêu nhẹ, vừa laptop 14 inch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-068')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'balo'), NULL, 'SP-TL-068', N'Balo trượt nước siêu nhẹ, vừa laptop 14 inch', 'balo-truot-nuoc-sieu-nhe-vua-laptop-14-inch-tl068', N'Polyester', NULL, N'Balo Siêu nhẹ Simplain sở hữu thiết kế tối giản hiện đại với chất liệu kháng nước bền bỉ và ngăn chứa rộng rãi, là người bạn đồng hành lý tưởng cân mọi hoạt động hàng ngày.
Balo chống nước sở hữu phom dáng tối giản và hiện đại, sản phẩm mang trọng lượng tối ưu nhằm đem lại cảm giác nhẹ tênh, giúp bạn luôn năng động suốt ngày dài.
Balo Simplain được làm từ chất liệu Polyester bền bỉ, nhờ khả năng trượt nước nước nhẹ, ba lô giúp bảo vệ đồ dùng an toàn dưới những cơn mưa phùn.
Chiếc balo chống chộm này có ngăn chứa được thiết kế rất rộng rãi với kích thước 42.5 x 31 x 14.5 cm – vừa vặn cho một chiếc laptop 14 inch cùng đầy đủ sạc, tài liệu và phụ kiện cá nhân.
Với thiết kế quai đeo đệm êm giúp giảm tối đa áp lực lên vai, ba lô Simplain sẽ là trợ thủ đắc lực cho bạn khi đi học, đi làm hay dạo phố. Không chỉ gọn gàng, bền bỉ, chiếc ba lô này còn cực kỳ dễ phối đồ.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 249000, 0, 1, DATEADD(HOUR, -71, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-068-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-068-DEN-FS', 'BC-TL-068-DEN-FS', 48, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-068-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-068-XAM-FS', 'BC-TL-068-XAM-FS', 47, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-068-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-068-NVY-FS', 'BC-TL-068-NVY-FS', 48, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-068-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-069 | tui-xach | Túi xách đeo vai Tote Bag dáng thang, phom đứng
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-069')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-xach'), NULL, 'SP-TL-069', N'Túi xách đeo vai Tote Bag dáng thang, phom đứng', 'tui-xach-deo-vai-tote-bag-dang-thang-phom-dung-tl069', N'100% PU', NULL, N'Túi xách nữ Tote Bag dáng thang Simplain với phom dáng thang đứng, màu tối giản và chất liệu chống trầy, khoang chứa rộng. Tính ứng dụng cao giúp chiếc túi trở thành món phụ kiện thời trang vô cùng được săn đón.
Túi xách nữ Tote Bag dáng thang Simplain nổi bật với phom đứng sắc nét, phối màu tối giản và chi tiết dây rút thanh lịch, tôn nét đẹp chuyên nghiệp, hiện đại.
Túi xách nữ Tote Bag Simplain được làm từ chất liệu PU dày dặn, sở hữu khả năng giữ phom tốt, chống trầy xước và dễ lau chùi.
Túi xách nữ Tote Bag Simplain có khoang chứa rộng rãi, tiện lợi khi đựng tài liệu, máy tính bảng và vật dụng cá nhân hằng ngày.
Túi xách nữ Tote Bag dáng thang Simplain là lựa chọn tuyệt vời cho phái đẹp khi làm hay đi cafe nhờ phom dáng thanh lịch cùng khả năng dễ phối cùng nhiều phong cách.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 699000, 1, 1, DATEADD(HOUR, -78, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-069-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-069-DEN-FS', 'BC-TL-069-DEN-FS', 39, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-069-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-069-NAU-FS', 'BC-TL-069-NAU-FS', 31, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-069-nau.webp', 1, 1);
END
GO
-- SP-TL-070 | tui-xach | Túi xách đeo vai Bucket Bag dáng mềm thanh lịch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-070')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-xach'), NULL, 'SP-TL-070', N'Túi xách đeo vai Bucket Bag dáng mềm thanh lịch', 'tui-xach-deo-vai-bucket-bag-dang-mem-thanh-lich-tl070', N'100% PU', NULL, N'Túi đeo vai nữ Bucket Bag Simplain sở hữu khả năng chống thấm nhẹ và dễ lau chùi, khoang chứa rộng rãi bảo quản tốt đồ vật cá nhân. Túi xách mang kiểu dáng nhỏ gọn mang đến vẻ đẹp trẻ trung, thanh lịch, nâng tầm thần thái chuẩn phong cách quý cô hiện đại.
Túi xách đeo vai nữ Bucket Bag nổi bật với phom cong mềm mại, phối hai tông màu hiện đại cùng chi tiết rút dây tạo điểm nhấn trẻ trung, tôn nét thanh lịch, nữ tính.
Túi xách đeo vai nữ Bucket Bag được làm từ chất liệu da PU bền đẹp, chống thấm nhẹ và dễ lau chùi, chắc chắn giữ phom tốt.
Túi xách đeo vai nữ Bucket Bag có khoang chứa rộng rãi cùng khóa kéo trơn tru giúp bảo quản tốt đồ vật.
Túi xách đeo vai nữ Bucket Bag được thiết kế nhỏ gọn, quai êm không đau vai khi mang lâu. Lý tưởng cho bạn nữ để đi làm hằng ngày, đi cà phê hay dạo phố cuối tuần; dễ phối cùng sơ mi, váy suông hoặc đồ basic giúp nâng tâm outfit.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 699000, 0, 1, DATEADD(HOUR, -85, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-nau.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-070-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-070-NAU-FS', 'BC-TL-070-NAU-FS', 25, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-070-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-070-DEN-FS', 'BC-TL-070-DEN-FS', 8, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-070-den.webp', 1, 1);
END
GO
-- SP-TL-071 | tui-xach | Túi xách nữ đeo vai kiểu dáng Bowling Bag
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-071')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'tui-xach'), NULL, 'SP-TL-071', N'Túi xách nữ đeo vai kiểu dáng Bowling Bag', 'tui-xach-nu-deo-vai-kieu-dang-bowling-bag-tl071', N'100% PU', NULL, N'Túi xách nữ đeo vai dáng Bowling Simplain với dáng Bowling Bag cứng cáp tối giản và chất liệu da cao cấp chống thấm nhẹ, ngăn chứa rộng rãi an toàn. Mang đến diện mạo hiện đại, thanh lịch, là món phụ kiện hoàn hảo nâng tầm phong cách cho phái đẹp.
Túi xách nữ đeo vai dáng Bowling Simplain sở hữu phom dáng cứng cáp, hiện đại, nổi bật với ngăn phụ phía ngoài tích hợp khóa cài kim loại chắc chắn, giúp cất giữ và bảo vệ đồ dùng cá nhân tiện lợi.
Túi xách nữ đeo vai Simplain được làm từ chất liệu da PU cao cấp, bề mặt bền bỉ, chống thấm nhẹ kết hợp khóa kéo trơn tru.
Túi xách nữ thời trang Simplain sở hữu ngăn chứa rộng rãi giúp bảo quản tốt vật dụng cá nhân.
Túi xách nữ đeo vai kiểu dáng Bowling Bag Simplain phù hợp cho phái nữ sử dụng khi đi làm, dạo phố hay gặp gỡ bạn bè. Dễ dàng phối cùng trang phục công sở hoặc đồ casual hằng ngày.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 699000, 0, 1, DATEADD(HOUR, -92, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-nau.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-071-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-071-NAU-FS', 'BC-TL-071-NAU-FS', 34, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-071-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-071-DEN-FS', 'BC-TL-071-DEN-FS', 49, 699000, 419000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-071-den.webp', 1, 1);
END
GO
-- SP-TL-072 | vi | Ví nam da bò dáng ngắn, gập ngang 8*11cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-072')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'vi'), NULL, 'SP-TL-072', N'Ví nam da bò dáng ngắn, gập ngang 8*11cm', 'vi-nam-da-bo-dang-ngan-gap-ngang-8-11cm-tl072', N'100% Da bò', NULL, N'Ví da bò nam dáng ngắn có thiết kế gập ngang tối giản, tinh tế. Kiểu dáng nhỏ gọn, dễ dàng cất trong túi quần hoặc túi áo khoác.
Ví da bò nam gập ngang được làm từ 100% da bò bền đẹp, mềm mại và hạn chế trầy xước. Thiết kế nhiều ngăn đựng thẻ, tiền mặt tiện lợi, giúp sắp xếp gọn gàng.
Ví da bò nam gập ngang là phụ kiện thiết yếu dành cho nam giới hiện đại, phù hợp sử dụng hằng ngày hoặc làm quà tặng tinh tế.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 1, 1, DATEADD(HOUR, -99, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-072-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-072-DEN-FS', 'BC-TL-072-DEN-FS', 15, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-072-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-072-NAU-FS', 'BC-TL-072-NAU-FS', 44, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-072-nau.webp', 1, 1);
END
GO
-- SP-TL-073 | vi | Ví nam da bò dáng ngắn, gập ngang 9*11cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-073')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'vi'), NULL, 'SP-TL-073', N'Ví nam da bò dáng ngắn, gập ngang 9*11cm', 'vi-nam-da-bo-dang-ngan-gap-ngang-9-11cm-tl073', N'100% Da bò', NULL, N'Ví nam da bò dáng ngắn, gập ngang có thiết kế mỏng gọn, bề mặt dập vân tinh tế, tôn vẻ nam tính, lịch lãm và chỉn chu.
Ví nam da bò dáng gập ngang được làm từ 100% da bò mềm dai, bóng đẹp và bền bỉ. Thiết kế nhiều ngăn đựng thẻ tiện lợi cùng ngăn tiền rộng rãi, giúp sắp xếp giấy tờ gọn gàng.
Ví nam da bò dáng gập ngắn phù hợp sử dụng hằng ngày, dễ dàng mang theo khi đi làm, đi chơi hoặc gặp gỡ bạn bè.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 0, 1, DATEADD(HOUR, -106, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-073-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-073-DEN-FS', 'BC-TL-073-DEN-FS', 36, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-073-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-073-NAU-FS', 'BC-TL-073-NAU-FS', 28, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-073-nau.webp', 1, 1);
END
GO
-- SP-TL-074 | vi | Ví nam da bò dáng dọc ngắn 10.5*8*1.5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-074')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'vi'), NULL, 'SP-TL-074', N'Ví nam da bò dáng dọc ngắn 10.5*8*1.5cm', 'vi-nam-da-bo-dang-doc-ngan-10-5-8-1-5cm-tl074', N'100% Da bò', NULL, N'Ví nam da bò dáng dọc có thiết kế tối giản, tinh tế với kích thước nhỏ gọn 10,5 x 8 x 1,5cm. Đây là món phụ kiện thanh lịch dành cho quý ông yêu thích sự chỉn chu.
Ví nam da bò dáng ngắn làm từ 100% da bò giúp bề mặt bền đẹp, càng dùng càng mềm mại. Thiết kế nhiều ngăn đựng thẻ, tích hợp ngăn trong suốt tiện lợi để sắp xếp giấy tờ gọn gàng.
Ví nam da bò có kích thước nhỏ gọn, dễ dàng bỏ túi quần hoặc túi áo vest mà không gây cộm. Phù hợp sử dụng hằng ngày khi đi làm, gặp đối tác hay công tác ngắn ngày.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 0, 1, DATEADD(HOUR, -113, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-074-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-074-DEN-FS', 'BC-TL-074-DEN-FS', 0, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-074-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-074-NAU-FS', 'BC-TL-074-NAU-FS', 57, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-074-nau.webp', 1, 1);
END
GO
-- SP-TL-075 | that-lung | Dây lưng nam chất liệu da thật
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-075')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'that-lung'), NULL, 'SP-TL-075', N'Dây lưng nam chất liệu da thật', 'day-lung-nam-chat-lieu-da-that-tl075', N'Dây: 100% Da bò Mặt khóa: Hợp kim Kẽm', NULL, N'ĐẶC ĐIỂM NỔI BẬT
- Thắt lưng nam không chỉ là một vật dụng thiết yếu mà còn giúp phái mạnh khẳng định đẳng cấp và sành điệu của mình.
- Khi sử dụng xong, bạn nên tháo dây thắt lưng nam ra khỏi quần, luôn treo dây lưng theo chiều thẳng đứng, không gập uốn, không cuộn tròn dây lưng cất trong hộp kín.', N'Dài 115cm: vòng eo 70-85cm | Dài 120cm: vòng eo 80-95cm | Dài 125cm: vòng eo 90-105cm (có thể cắt ngắn tại cửa hàng)', 449000, 1, 1, DATEADD(HOUR, -120, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-075-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-075-DEN-115', 'BC-TL-075-DEN-115', 20, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-075-DEN-120', 'BC-TL-075-DEN-120', 47, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-075-DEN-125', 'BC-TL-075-DEN-125', 24, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-075-NAU-115', 'BC-TL-075-NAU-115', 43, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-075-NAU-120', 'BC-TL-075-NAU-120', 18, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-075-NAU-125', 'BC-TL-075-NAU-125', 43, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-075-nau.webp', 1, 1);
END
GO
-- SP-TL-076 | that-lung | Dây lưng da thật
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-076')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'that-lung'), NULL, 'SP-TL-076', N'Dây lưng da thật', 'day-lung-da-that-tl076', N'Dây: 100% Da bò Mặt khóa: Hợp kim Kẽm', NULL, N'ĐẶC ĐIỂM NỔI BẬT
- Thắt lưng nam không chỉ là một vật dụng thiết yếu mà còn giúp phái mạnh khẳng định đẳng cấp và sành điệu của mình.
- Khi sử dụng xong, bạn nên tháo dây thắt lưng nam ra khỏi quần, luôn treo dây lưng theo chiều thẳng đứng, không gập uốn, không cuộn tròn dây lưng cất trong hộp kín.', N'Dài 115cm: vòng eo 70-85cm | Dài 120cm: vòng eo 80-95cm | Dài 125cm: vòng eo 90-105cm (có thể cắt ngắn tại cửa hàng)', 449000, 0, 1, DATEADD(HOUR, -127, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da bò thật'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-076-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-076-DEN-115', 'BC-TL-076-DEN-115', 45, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-076-DEN-120', 'BC-TL-076-DEN-120', 35, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-076-DEN-125', 'BC-TL-076-DEN-125', 43, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-076-NAU-115', 'BC-TL-076-NAU-115', 16, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-076-NAU-120', 'BC-TL-076-NAU-120', 28, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-076-NAU-125', 'BC-TL-076-NAU-125', 2, 449000, 269000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-076-nau.webp', 1, 1);
END
GO
-- SP-TL-077 | that-lung | Dây lưng da thật (Xanh/Nâu)
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-077')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'that-lung'), NULL, 'SP-TL-077', N'Dây lưng da thật (Xanh/Nâu)', 'day-lung-da-that-xanh-nau-tl077', N'Cotton pha Polyester', NULL, N'Dây lưng nam da bò cao cấp C7BEL021L
- THẮT LƯNG NAM không chỉ là một vật dụng thiết yếu mà còn giúp phái mạnh khẳng định đẳng cấp và sành điệu của mình.- Khi sử dụng xong, bạn nên tháo dây thắt lưng nam ra khỏi quần, luôn treo dây lưng theo chiều thẳng đứng, không gập uốn, không cuộn tròn dây lưng cất trong hộp kín', N'Dài 115cm: vòng eo 70-85cm | Dài 120cm: vòng eo 80-95cm | Dài 125cm: vòng eo 90-105cm (có thể cắt ngắn tại cửa hàng)', 249000, 0, 1, DATEADD(HOUR, -134, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-077-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-077-nau.webp', 0, 2);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-077-XDG-115', 'BC-TL-077-XDG-115', 8, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-077-XDG-120', 'BC-TL-077-XDG-120', 23, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-077-XDG-125', 'BC-TL-077-XDG-125', 40, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 115cm'), 'SP-TL-077-NAU-115', 'BC-TL-077-NAU-115', 18, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 120cm'), 'SP-TL-077-NAU-120', 'BC-TL-077-NAU-120', 44, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ten_kich_thuoc = N'Dài 125cm'), 'SP-TL-077-NAU-125', 'BC-TL-077-NAU-125', 32, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-077-nau.webp', 1, 1);
END
GO
-- SP-TL-078 | khan-choang | Khăn quàng cổ nam nữ kẻ vuông dáng dài 72*198cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-078')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'khan-choang'), NULL, 'SP-TL-078', N'Khăn quàng cổ nam nữ kẻ vuông dáng dài 72*198cm', 'khan-quang-co-nam-nu-ke-vuong-dang-dai-72-198cm-tl078', N'100% Polyester', NULL, N'Khăn quàng cổ Unisex nổi bật với họa tiết ô vuông kinh điển, kiểu dáng dài hiện đại, dễ phối cùng nhiều trang phục. Thiết kế thanh lịch, tinh tế, phù hợp cho cả nam và nữ.
Khăn quàng cổ Unisex được dệt từ chất liệu Polyester cao cấp, dày dặn, giữ ấm tốt.
Khăn quảng cổ có bề mặt vải mềm mại, bền màu, hạn chế nhăn nhúm, dễ bảo quản và sử dụng lâu dài.
Khăn quàng cổ là phụ kiện thiết yếu cho mùa thu đông, phù hợp choàng giữ ấm khi đi làm, đi học, dạo phố hoặc du lịch tại những vùng có khí hậu lạnh.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 299000, 1, 1, DATEADD(HOUR, -141, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-078-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-078-do.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-078-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-078-anh-2.webp', 0, 4);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-078-BE-FS', 'BC-TL-078-BE-FS', 15, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-078-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-078-DO-FS', 'BC-TL-078-DO-FS', 3, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-078-do.webp', 1, 1);
END
GO
-- SP-TL-079 | khan-choang | Khăn quàng nữ dáng vuông basic thanh lịch
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-079')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'khan-choang'), NULL, 'SP-TL-079', N'Khăn quàng nữ dáng vuông basic thanh lịch', 'khan-quang-nu-dang-vuong-basic-thanh-lich-tl079', N'100% Polyester', NULL, N'Khăn quàng nữ dáng vuông basic Simplain với thiết kế viền tua rua duyên dáng cùng chất liệu mềm mại, ít nhăn, cản gió không dặm ngứa. Với tính ứng dụng đa năng khoác văn phòng điều hòa, thắt nút dạo phố hay làm điểm nhấn trang phục du lịch, đây là phụ kiện thời trang phái nữ vô cùng yêu thích.
Khăn quàng nữ dáng vuông basic với thiết kế viền tua rua tinh tế cùng sắc đỏ đô tôn da và sắc hồng nữ tính, tạo nét thanh lịch, duyên dáng.
Khăn quàng nữ dáng vuông sở hữu chất liệu 100% Polyester dệt thoi mềm mại, ít nhăn giúp giữ ấm, cản gió dịu nhẹ, không gây ngứa.
Khăn quàng nữ là phụ kiện đa năng mỗi ngày: Khoác nhẹ giữ ấm trong văn phòng máy lạnh, thắt nút điệu đà dạo phố mùa lạnh hay làm phụ kiện tạo điểm nhấn khi đi làm, du lịch.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 0, 1, DATEADD(HOUR, -148, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-do.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-hong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-079-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-079-DO-FS', 'BC-TL-079-DO-FS', 53, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-079-do.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-079-HNG-FS', 'BC-TL-079-HNG-FS', 4, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-079-hong.webp', 1, 1);
END
GO
-- SP-TL-080 | khan-choang | Khăn quàng cổ nữ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-080')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'khan-choang'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-080', N'Khăn quàng cổ nữ', 'khan-quang-co-nu-tl080', N'100% Polyester', NULL, N'Khăn quàng cổ nữ Simplain – Tối giản cổ điển, ấm áp đi làm.
Khăn quàng cổ nữ Simplain dáng dài cổ điển với kiểu dáng tua rua tối giản thanh lịch và chất liệu mềm mại, giữ nhiệt tốt, ít nhăn nhàu. Với khả năng phối đồ linh hoạt cùng trang phục thu đông khi đi làm, dạo phố hay du lịch vùng lạnh, đây là phụ kiện giữ ấm thời trang phù hợp cho mùa giá lạnh.
Khăn quàng cổ nữ Simplain dáng dài cổ điển được thiết kế tối giản với chi tiết tua rua tinh tế, tạo điểm nhấn thanh lịch và dễ dàng phối cùng mọi trang phục mùa lạnh.
Khăn quàng cổ nữ sở hữu chất liệu 100% Polyester dệt thoi cao cấp với bề mặt mềm mại, giữ nhiệt hiệu quả, hạn chế nhăn nhàu.
Khăn quàng cổ là phụ kiện không thể thiếu cho những ngày đông. Phù hợp cho bạn nữ giữ ấm khi đi làm, dạo phố hoặc trong các chuyến du lịch vùng lạnh.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 299000, 0, 1, DATEADD(HOUR, -155, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-trang.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-hong.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-080-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-080-REU-FS', 'BC-TL-080-REU-FS', 33, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-080-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-080-XAM-FS', 'BC-TL-080-XAM-FS', 57, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-080-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-080-TRG-FS', 'BC-TL-080-TRG-FS', 55, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-080-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-080-HNG-FS', 'BC-TL-080-HNG-FS', 33, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-080-hong.webp', 1, 1);
END
GO
-- SP-TL-081 | mu | Mũ lưỡi trai thêu trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-081')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'mu'), NULL, 'SP-TL-081', N'Mũ lưỡi trai thêu trang trí', 'mu-luoi-trai-theu-trang-tri-tl081', N'83.9% Acrylic ; 16.1% Wool', N'Mũ lưỡi trai (Cap)', N'Mũ Lưỡi Trai Unisex 40006009 nổi bật với logo thêu cá tính cùng chất liệu Acrylic pha Wool cao cấp giữ phom chuẩn, mang lại diện mạo năng động và che chắn nắng gió hiệu quả.
Thiết kế chuẩn phom cứng cáp và ôm gọn đầu vừa vặn. Điểm nhấn logo thêu sắc nét, nổi bật giúp tôn lên diện mạo cá tính, hiện đại và đậm chất tối giản cho cả nam và nữ.
Chất liệu Acrylic pha Wool cao cấp. Sự kết hợp chất liệu mang lại bề mặt vải mịn màng, êm ái và thông thoáng khí tối ưu. Sản phẩm sở hữu đặc tính giữ phom bền bỉ, không phai màu và cực kỳ thân thiện với da đầu.
Chiếc mũ là món phụ kiện linh hoạt giúp bảo vệ đầu hiệu quả trước nắng gió khi dạo phố, du lịch hay tập thể thao. Thiết kế thời thượng, dễ dàng kết hợp ăn ý cùng mọi phong cách trang phục hằng ngày.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 399000, 1, 1, DATEADD(HOUR, -162, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Len Acrylic pha Wool'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Mũ lưỡi trai (Cap)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-081-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-081-do.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-081-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-081-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-081-anh-3.webp', 0, 5);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-081-DEN-FS', 'BC-TL-081-DEN-FS', 3, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-081-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-081-DO-FS', 'BC-TL-081-DO-FS', 37, 399000, 239000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-081-do.webp', 1, 1);
END
GO
-- SP-TL-082 | mu | Mũ lưỡi trai
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-082')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'mu'), NULL, 'SP-TL-082', N'Mũ lưỡi trai', 'mu-luoi-trai-tl082', N'100% Polyester', N'Mũ lưỡi trai (Cap)', N'Mũ Lưỡi Trai Unisex phối lưới nổi bật với logo hạc giấy tinh tế cùng thiết kế nửa sau thoáng khí, giúp thoát nhiệt tức thì và bảo vệ bạn tối ưu trong mọi hoạt động thể thao, dạo phố.
Sở hữu phom dáng cứng cáp với phần lưỡi trai cong che chắn nắng tối ưu. Điểm nhấn logo hạc giấy nhỏ tinh tế ở mặt trước giúp tôn lên tinh thần tối giản, hiện đại và thời thượng cho cả nam và nữ.
100% Cotton phối lưới nửa sau thoáng khí. Sự kết hợp thông minh mang lại khả năng thoát nhiệt tức thì, giữ cho da đầu luôn khô thoáng và nhẹ tênh suốt ngày dài. Chất vải cao cấp bền màu, giữ phom chuẩn và cực kỳ dễ dàng vệ sinh.
Là lựa chọn hoàn hảo cho các hoạt động ngoài trời như chạy bộ, chơi golf hay dạo phố ngày nắng. Thiết kế Unisex đi kèm khóa sau dễ dàng điều chỉnh kích cỡ, mang lại sự vừa vặn và phong cách.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 299000, 0, 1, DATEADD(HOUR, -169, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Mũ lưỡi trai (Cap)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-082-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-082-REU-FS', 'BC-TL-082-REU-FS', 51, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-082-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-082-DEN-FS', 'BC-TL-082-DEN-FS', 20, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-082-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-082-XAM-FS', 'BC-TL-082-XAM-FS', 31, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-082-xam.webp', 1, 1);
END
GO
-- SP-TL-083 | mu | Mũ lưỡi trai thời trang, hoạ tiết Simplain thêu trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-083')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'mu'), NULL, 'SP-TL-083', N'Mũ lưỡi trai thời trang, hoạ tiết Simplain thêu trang trí', 'mu-luoi-trai-thoi-trang-hoa-tiet-simplain-theu-trang-tri-tl083', N'100% Polyester', N'Mũ lưỡi trai (Cap)', N'ĐẶC ĐIỂM SẢN PHẨM:
Mũ lưỡi trai Simplain với thiết kế thời trang, kiểu dáng ôm gọn giúp bạn đội thoải mái trong suốt thời gian sử dụng.
Chất liệu vải: Polyester 100%
Kích cỡ: Freesize (phù hợp với hầu hết mọi người)
Thích hợp sử dụng khi di chuyển, khi thi đấu, tập luyện thể thao hàng ngày', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 249000, 0, 1, DATEADD(HOUR, -176, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Mũ lưỡi trai (Cap)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-083-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-083-DEN-FS', 'BC-TL-083-DEN-FS', 20, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-083-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-083-TRG-FS', 'BC-TL-083-TRG-FS', 22, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-083-trang.webp', 1, 1);
END
GO
-- SP-TL-084 | sneaker | Giày thể thao nam đế giảm chấn êm chân
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-084')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sneaker'), NULL, 'SP-TL-084', N'Giày thể thao nam đế giảm chấn êm chân', 'giay-the-thao-nam-de-giam-chan-em-chan-tl084', N'Mặt: 90% PU, 10% Mesh Đế: 100% EVA', N'Low-Top cổ thấp', N'Giày thể thao nam Simplain nổi bật với thiết kế đế giảm chấn đa tầng, cấu trúc gợn sóng và khoang rỗng độc đáo, hỗ trợ giảm áp lực khi di chuyển, mang đến cảm giác nhẹ nhàng, êm chân và thoải mái.
Giày thể thao đế giảm chấn nhiều tầng có thiết kế hiện đại, mạnh mẽ với các đường cong gợn sóng uốn lượn kết hợp hệ thống khoang rỗng hình oval chạy dọc thân đế. Cấu trúc đặc biệt này tạo điểm nhấn khác biệt cho giày, đồng thời hỗ trợ giảm chấn, giảm áp lực lên bàn chân trong quá trình di chuyển.
Phần mũi giày được bọc da lộn mềm mại, tạo điểm nhấn tinh tế và tăng tính thẩm mỹ. Phần mu bàn chân sử dụng lớp vải có cấu trúc thoáng khí, hỗ trợ lưu thông không khí, giúp đôi chân luôn dễ chịu khi mang giày trong các hoạt động hằng ngày.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 799000, 1, 1, DATEADD(HOUR, -183, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Low-Top cổ thấp'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-084-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-084-DEN-39', 'BC-TL-084-DEN-39', 0, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-084-DEN-40', 'BC-TL-084-DEN-40', 23, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-084-DEN-41', 'BC-TL-084-DEN-41', 48, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-084-DEN-42', 'BC-TL-084-DEN-42', 26, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-084-DEN-43', 'BC-TL-084-DEN-43', 21, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-084-NAU-39', 'BC-TL-084-NAU-39', 36, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-084-NAU-40', 'BC-TL-084-NAU-40', 56, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-084-NAU-41', 'BC-TL-084-NAU-41', 22, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-084-NAU-42', 'BC-TL-084-NAU-42', 58, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-084-NAU-43', 'BC-TL-084-NAU-43', 48, 799000, 479000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-084-nau.webp', 1, 1);
END
GO
-- SP-TL-085 | sneaker | Giày thể thao nam êm chân kháng khuẩn
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-085')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sneaker'), NULL, 'SP-TL-085', N'Giày thể thao nam êm chân kháng khuẩn', 'giay-the-thao-nam-em-chan-khang-khuan-tl085', N'95%Polyester, 5%Pvc', N'Low-Top cổ thấp', N'Giày thể thao nam êm chân kháng khuẩn Simplain', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 999000, 0, 1, DATEADD(HOUR, -190, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Mesh thoáng khí'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Low-Top cổ thấp'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-085-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-085-DEN-39', 'BC-TL-085-DEN-39', 39, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-085-DEN-40', 'BC-TL-085-DEN-40', 49, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-085-DEN-41', 'BC-TL-085-DEN-41', 36, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-085-DEN-42', 'BC-TL-085-DEN-42', 52, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-085-DEN-43', 'BC-TL-085-DEN-43', 15, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-085-XAM-39', 'BC-TL-085-XAM-39', 31, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-085-XAM-40', 'BC-TL-085-XAM-40', 49, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-085-XAM-41', 'BC-TL-085-XAM-41', 29, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-085-XAM-42', 'BC-TL-085-XAM-42', 53, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-085-XAM-43', 'BC-TL-085-XAM-43', 24, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-085-xam.webp', 1, 1);
END
GO
-- SP-TL-086 | sneaker | Giày thể thao nam chạy bộ êm chân
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-086')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sneaker'), NULL, 'SP-TL-086', N'Giày thể thao nam chạy bộ êm chân', 'giay-the-thao-nam-chay-bo-em-chan-tl086', N'Mặt :100% Polyester Đế: 90% EVA, 10% TPR', N'Low-Top cổ thấp', N'Giày Running Nam 40004382 nổi bật với mặt lưới siêu thoáng khí kết hợp đế EVA đàn hồi chống trượt, mang lại những bước chạy êm ái và phong cách năng động mỗi ngày.
Sở hữu dáng cổ thấp cùng phối màu trung tính hiện đại. Thiết kế tối giản giúp tôn lên vóc dáng năng động, thanh thoát cho phái mạnh.
Mặt lưới Polyester siêu thoáng khí giúp đôi chân luôn khô ráo. Hệ thống đế EVA & TPR đàn hồi tốt, bám đường hiệu quả, chống trơn trượt và bảo vệ chân tối ưu trên mọi địa hình.
Sản phẩm là lựa chọn bền bỉ, linh hoạt từ phòng tập gym, đường chạy cho đến đi bộ hàng ngày. Đôi giày mang lại cảm giác êm ái, thoải mái vận động suốt cả ngày dài.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 899000, 0, 1, DATEADD(HOUR, -197, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Low-Top cổ thấp'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-086-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-086-XAM-39', 'BC-TL-086-XAM-39', 53, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-086-XAM-40', 'BC-TL-086-XAM-40', 29, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-086-XAM-41', 'BC-TL-086-XAM-41', 25, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-086-XAM-42', 'BC-TL-086-XAM-42', 59, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-086-XAM-43', 'BC-TL-086-XAM-43', 52, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-086-DEN-39', 'BC-TL-086-DEN-39', 26, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-086-DEN-40', 'BC-TL-086-DEN-40', 40, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-086-DEN-41', 'BC-TL-086-DEN-41', 0, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-086-DEN-42', 'BC-TL-086-DEN-42', 54, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-086-DEN-43', 'BC-TL-086-DEN-43', 33, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-086-NVY-39', 'BC-TL-086-NVY-39', 20, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-086-NVY-40', 'BC-TL-086-NVY-40', 0, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-086-NVY-41', 'BC-TL-086-NVY-41', 6, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-086-NVY-42', 'BC-TL-086-NVY-42', 58, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-086-NVY-43', 'BC-TL-086-NVY-43', 32, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-086-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-087 | sandal | Sandals nữ đế cao 6.5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-087')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sandal'), NULL, 'SP-TL-087', N'Sandals nữ đế cao 6.5cm', 'sandals-nu-de-cao-6-5cm-tl087', N'Mặt: Synthetic leather Đế: PU', NULL, N'ĐẶC ĐIỂM SẢN PHẨM
- Sandal của Simplain phù hợp cho những người yêu thích sự thoải mái và phong cách cá tính.
- Sử dụng các chất liệu cao cấp như da PU, cao su để tạo ra các sản phẩm cực kỳ bền bỉ và chắc chắn.
- Mang lại sự thoải mái cho đôi chân và giúp bạn hoàn thiện phong cách của mình.
- Đa dạng về màu sắc và thiết kế, phù hợp trong nhiều hoàn cảnh như đi chơi, dạo phố, đi biển hay các buổi tụ tập bạn bè...', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 549000, 1, 1, DATEADD(HOUR, -204, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-087-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-087-DEN-36', 'BC-TL-087-DEN-36', 41, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-087-DEN-37', 'BC-TL-087-DEN-37', 2, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-087-DEN-38', 'BC-TL-087-DEN-38', 18, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-087-DEN-39', 'BC-TL-087-DEN-39', 6, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-087-NAU-36', 'BC-TL-087-NAU-36', 52, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-087-NAU-37', 'BC-TL-087-NAU-37', 54, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-087-NAU-38', 'BC-TL-087-NAU-38', 24, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-087-NAU-39', 'BC-TL-087-NAU-39', 28, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-087-nau.webp', 1, 1);
END
GO
-- SP-TL-088 | sandal | Sandals nữ đế cao 6.5cm (Đen/Be nhạt)
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-088')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'sandal'), NULL, 'SP-TL-088', N'Sandals nữ đế cao 6.5cm (Đen/Be nhạt)', 'sandals-nu-de-cao-6-5cm-den-be-nhat-tl088', N'Mặt: Synthetic leather Đế: PU', NULL, N'ĐẶC ĐIỂM SẢN PHẨM
- Sandal của Simplain phù hợp cho những người yêu thích sự thoải mái và phong cách cá tính.
- Sử dụng các chất liệu cao cấp như da PU, cao su để tạo ra các sản phẩm cực kỳ bền bỉ và chắc chắn.
- Mang lại sự thoải mái cho đôi chân và giúp bạn hoàn thiện phong cách của mình.
- Đa dạng về màu sắc và thiết kế, phù hợp trong nhiều hoàn cảnh như đi chơi, dạo phố, đi biển hay các buổi tụ tập bạn bè...', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 549000, 0, 1, DATEADD(HOUR, -211, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-be.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-088-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-088-DEN-36', 'BC-TL-088-DEN-36', 0, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-088-DEN-37', 'BC-TL-088-DEN-37', 48, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-088-DEN-38', 'BC-TL-088-DEN-38', 25, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-088-DEN-39', 'BC-TL-088-DEN-39', 59, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-088-BE-36', 'BC-TL-088-BE-36', 2, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-088-BE-37', 'BC-TL-088-BE-37', 26, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-088-BE-38', 'BC-TL-088-BE-38', 52, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-088-BE-39', 'BC-TL-088-BE-39', 31, 549000, 329000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-088-be.webp', 1, 1);
END
GO
-- SP-TL-089 | dep | Dép nhựa nam êm chân, siêu nhẹ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-089')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'dep'), (SELECT TOP 1 id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027'), 'SP-TL-089', N'Dép nhựa nam êm chân, siêu nhẹ', 'dep-nhua-nam-em-chan-sieu-nhe-tl089', N'Mặt: 100% EVA Đế: 100% EVA', NULL, N'Dép nhựa nam siêu nhẹ Simplain sở hữu thiết kế ôm vòm chân, êm ái cùng chất liệu dẻo dai, chống trượt và thoát nước nhanh, phù hợp đi nhà tắm, làm việc văn phòng, dạo phố hay đi mưa.
Dép nhựa nam siêu nhẹ Simplain mang phong cách tối giản, hiện đại với lòng dép ôm vòm chân và bề mặt hạt massage thư giãn. Thiết kế gọn gàng, nhẹ tênh, mang lại cảm giác thoải mái trong từng bước đi.
Dép nhựa nam siêu nhẹ được làm từ chất liệu 100% EVA siêu nhẹ, đàn hồi và dẻo dai, kết hợp đế rãnh ma sát tăng độ bám và rãnh thoát nước hiệu quả. Thiết kế hỗ trợ chống trơn trượt, nhanh ráo nước và hạn chế ám mùi.
Dép nhựa nam siêu nhẹ Simplain phù hợp cho nhiều hoạt động hằng ngày như đi trong nhà, sử dụng tại phòng tắm, làm việc văn phòng, dạo phố, đi biển hay đi mưa. Thiết kế tiện lợi, dễ sử dụng và linh hoạt trong mọi hoàn cảnh.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 149000, 1, 1, DATEADD(HOUR, -218, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-089-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-089-DEN-40', 'BC-TL-089-DEN-40', 8, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-089-DEN-41', 'BC-TL-089-DEN-41', 27, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-089-DEN-42', 'BC-TL-089-DEN-42', 29, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-089-DEN-43', 'BC-TL-089-DEN-43', 0, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '44'), 'SP-TL-089-DEN-44', 'BC-TL-089-DEN-44', 26, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-089-NVY-40', 'BC-TL-089-NVY-40', 60, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-089-NVY-41', 'BC-TL-089-NVY-41', 33, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-089-NVY-42', 'BC-TL-089-NVY-42', 16, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '43'), 'SP-TL-089-NVY-43', 'BC-TL-089-NVY-43', 54, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '44'), 'SP-TL-089-NVY-44', 'BC-TL-089-NVY-44', 46, 149000, 89000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-089-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-090 | dep | Dép sục nam êm chân, siêu nhẹ
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-090')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'dep'), NULL, 'SP-TL-090', N'Dép sục nam êm chân, siêu nhẹ', 'dep-suc-nam-em-chan-sieu-nhe-tl090', N'Mặt: 100% EVA Đế: 100% EVA', NULL, N'Dép sục nam siêu nhẹ Simplain - Khô thoáng dịu êm không bí bách, nâng niu bàn chân.
Dép sục nam siêu nhẹ Simplain sở hữu thiết kế tối giản, phom ôm chân thoải mái. Hệ lỗ thoáng khí dọc thân kết hợp quai hậu linh hoạt tạo vẻ ngoài năng động, gọn gàng, phù hợp sử dụng hằng ngày.
Dép sục nam siêu nhẹ được làm từ chất liệu 100% EVA siêu nhẹ, đàn hồi tốt mang lại cảm giác êm ái khi di chuyển. Lót đệm tháo rời dễ vệ sinh, kết hợp đế rãnh sóng tăng độ bám, hỗ trợ chống trơn trượt và thoát nước hiệu quả.
Dép sục nam sở hữu thiết kế xỏ nhanh tiện lợi, giúp đôi chân luôn thoải mái, thoáng nhẹ suốt ngày dài.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 199000, 0, 1, DATEADD(HOUR, -225, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-090-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-090-NAU-38', 'BC-TL-090-NAU-38', 57, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-090-NAU-39', 'BC-TL-090-NAU-39', 51, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-090-NAU-40', 'BC-TL-090-NAU-40', 38, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-090-NAU-41', 'BC-TL-090-NAU-41', 34, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-090-NAU-42', 'BC-TL-090-NAU-42', 17, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-090-DEN-38', 'BC-TL-090-DEN-38', 3, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-090-DEN-39', 'BC-TL-090-DEN-39', 40, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-090-DEN-40', 'BC-TL-090-DEN-40', 1, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-090-DEN-41', 'BC-TL-090-DEN-41', 20, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-090-DEN-42', 'BC-TL-090-DEN-42', 56, 199000, 119000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-090-den.webp', 1, 1);
END
GO
-- SP-TL-091 | dep | Dép nhựa siêu nhẹ chống trượt
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-091')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'dep'), NULL, 'SP-TL-091', N'Dép nhựa siêu nhẹ chống trượt', 'dep-nhua-sieu-nhe-chong-truot-tl091', N'100% EVA', NULL, N'Dép nhựa nam Simplain thiết kế tối giản bảng màu trung tính form dáng gọn gàng hiện đại không lỗi mốt dễ phối đồ, chất liệu 100% nhựa EVA nguyên sinh siêu nhẹ êm ái đàn hồi cao đế rãnh sâu chống trơn trượt an toàn thoáng khí không gây mùi, đa năng tiện lợi suốt 4 mùa đi trong nhà dạo phố đi biển dễ vệ sinh và bền bỉ.
Dép nhựa nam Simplain sở hữu thiết kế tối giản cùng bảng màu trung tính thời thượng, form dáng gọn gàng hiện đại và không lỗi mốt giúp phái mạnh dễ dàng kết hợp cùng mọi trang phục thường ngày.
Dép quai ngang nam EVA chống trượt được đúc từ 100% nhựa EVA nguyên sinh siêu nhẹ, êm ái và đàn hồi cao, kết hợp mặt đế rãnh sâu bám đường chống trơn trượt an toàn khi đi mưa cùng cấu trúc thoáng khí không gây mùi khó chịu.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 169000, 0, 1, DATEADD(HOUR, -232, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Nhựa EVA siêu nhẹ'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-den.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-091-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-091-NAU-38', 'BC-TL-091-NAU-38', 28, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-091-NAU-39', 'BC-TL-091-NAU-39', 28, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-091-NAU-40', 'BC-TL-091-NAU-40', 32, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-091-NAU-41', 'BC-TL-091-NAU-41', 31, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-091-NAU-42', 'BC-TL-091-NAU-42', 8, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-091-NVY-38', 'BC-TL-091-NVY-38', 41, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-091-NVY-39', 'BC-TL-091-NVY-39', 43, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-091-NVY-40', 'BC-TL-091-NVY-40', 32, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-091-NVY-41', 'BC-TL-091-NVY-41', 16, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-091-NVY-42', 'BC-TL-091-NVY-42', 2, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-091-DEN-38', 'BC-TL-091-DEN-38', 55, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-091-DEN-39', 'BC-TL-091-DEN-39', 45, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '40'), 'SP-TL-091-DEN-40', 'BC-TL-091-DEN-40', 21, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '41'), 'SP-TL-091-DEN-41', 'BC-TL-091-DEN-41', 55, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '42'), 'SP-TL-091-DEN-42', 'BC-TL-091-DEN-42', 0, 169000, 101000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-091-den.webp', 1, 1);
END
GO
-- SP-TL-092 | giay-da | Bốt cao gót 5,5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-092')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'giay-da'), NULL, 'SP-TL-092', N'Bốt cao gót 5,5cm', 'bot-cao-got-5-5cm-tl092', N'80% Suede, 20% Synthetic leather', NULL, N'Bốt cao gót 5,5cm của Simplain.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 999000, 1, 1, DATEADD(HOUR, -239, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-nau.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-092-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-092-DEN-35', 'BC-TL-092-DEN-35', 55, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-092-DEN-36', 'BC-TL-092-DEN-36', 17, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-092-DEN-37', 'BC-TL-092-DEN-37', 16, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-092-DEN-38', 'BC-TL-092-DEN-38', 27, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-092-DEN-39', 'BC-TL-092-DEN-39', 25, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-092-NAU-35', 'BC-TL-092-NAU-35', 46, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-092-NAU-36', 'BC-TL-092-NAU-36', 46, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-092-NAU-37', 'BC-TL-092-NAU-37', 4, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-092-NAU-38', 'BC-TL-092-NAU-38', 46, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-nau.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-092-NAU-39', 'BC-TL-092-NAU-39', 20, 999000, 599000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-092-nau.webp', 1, 1);
END
GO
-- SP-TL-093 | giay-da | Bốt cao gót 7.5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-093')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'giay-da'), NULL, 'SP-TL-093', N'Bốt cao gót 7.5cm', 'bot-cao-got-7-5cm-tl093', N'Da tổng hợp PU', NULL, N'Bốt cao gót 7.5cm của Simplain.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 899000, 0, 1, DATEADD(HOUR, -246, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-093-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-093-BE-35', 'BC-TL-093-BE-35', 43, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-093-BE-36', 'BC-TL-093-BE-36', 16, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-093-BE-37', 'BC-TL-093-BE-37', 54, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-093-BE-38', 'BC-TL-093-BE-38', 59, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-093-BE-39', 'BC-TL-093-BE-39', 60, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-093-DEN-35', 'BC-TL-093-DEN-35', 27, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-093-DEN-36', 'BC-TL-093-DEN-36', 22, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-093-DEN-37', 'BC-TL-093-DEN-37', 52, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-093-DEN-38', 'BC-TL-093-DEN-38', 33, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-093-DEN-39', 'BC-TL-093-DEN-39', 34, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-093-den.webp', 1, 1);
END
GO
-- SP-TL-094 | giay-da | Bốt cao gót cao 8,5cm
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-094')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'giay-da'), NULL, 'SP-TL-094', N'Bốt cao gót cao 8,5cm', 'bot-cao-got-cao-8-5cm-tl094', N'Da tổng hợp PU', NULL, N'Bốt cao gót cao 8,5cm của Simplain.', N'Đo chiều dài bàn chân: 35 = 22.5cm | 36 = 23cm | 37 = 23.5cm | 38 = 24cm | 39 = 24.5cm | 40 = 25cm | 41 = 25.5cm | 42 = 26cm | 43 = 26.5cm', 899000, 0, 1, DATEADD(HOUR, -253, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Da tổng hợp PU'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-094-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-094-BE-35', 'BC-TL-094-BE-35', 24, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-094-BE-36', 'BC-TL-094-BE-36', 24, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-094-BE-37', 'BC-TL-094-BE-37', 59, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-094-BE-38', 'BC-TL-094-BE-38', 33, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-094-BE-39', 'BC-TL-094-BE-39', 48, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '35'), 'SP-TL-094-DEN-35', 'BC-TL-094-DEN-35', 47, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '36'), 'SP-TL-094-DEN-36', 'BC-TL-094-DEN-36', 17, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '37'), 'SP-TL-094-DEN-37', 'BC-TL-094-DEN-37', 3, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '38'), 'SP-TL-094-DEN-38', 'BC-TL-094-DEN-38', 5, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '39'), 'SP-TL-094-DEN-39', 'BC-TL-094-DEN-39', 42, 899000, 539000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-094-den.webp', 1, 1);
END
GO
-- SP-TL-095 | quan-jean | Quần Jeans nam dáng suông
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-095')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-095', N'Quần Jeans nam dáng suông', 'quan-jeans-nam-dang-suong-tl095', N'98%Cotton, 2%Spandex', N'Ống suông (Straight Leg)', N'Quần Jeans nam dáng suông Simplain – Tôn dáng chuẩn mực, bền bỉ cùng thời gian.
Quần Jeans nam Simplain phom dáng suông vừa (Regular Fit) hiện đại, tôn dáng với thiết kế tối giản, nam tính và dễ phối cùng sơ mi hay áo thun.
Quần Jeans nam dáng suông Simplain được làm từ chất Denim bền bỉ dày dặn nhưng thoáng khí, giữ phom chuẩn không bai nhão và hạn chế phai màu hiệu quả sau giặt.
Quần Jeans nam Simplain là lựa chọn hoàn hảo diện đi làm, đi học hay dạo phố, sở hữu hai gam màu đen và xanh đậm cực kỳ linh hoạt phối đồ.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 599000, 0, 1, DATEADD(HOUR, -260, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim co giãn Spandex'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống suông (Straight Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-095-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-095-XDG-29', 'BC-TL-095-XDG-29', 32, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-095-XDG-30', 'BC-TL-095-XDG-30', 32, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-095-XDG-31', 'BC-TL-095-XDG-31', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-095-XDG-32', 'BC-TL-095-XDG-32', 16, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-095-XDG-33', 'BC-TL-095-XDG-33', 26, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-095-DEN-29', 'BC-TL-095-DEN-29', 22, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-095-DEN-30', 'BC-TL-095-DEN-30', 23, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-095-DEN-31', 'BC-TL-095-DEN-31', 52, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-095-DEN-32', 'BC-TL-095-DEN-32', 44, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-095-DEN-33', 'BC-TL-095-DEN-33', 28, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-095-den.webp', 1, 1);
END
GO
-- SP-TL-096 | quan-jean | Quần Jeans nam dáng baggy
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-096')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-096', N'Quần Jeans nam dáng baggy', 'quan-jeans-nam-dang-baggy-tl096', N'98%Cotton, 2%Spandex', N'Regular Fit', N'Quần Jeans nam dáng Baggy Simplain - Che khuyết điểm tinh tế, tự tin xuống phố.
Quần Jeans nam dáng Baggy nới rộng hông đùi thu nhẹ xuống gấu che khuyết điểm chân tinh tế, mang lại vóc dáng cao ráo và phong cách phóng khoáng.
Quần Jeans nam dáng Baggy được làm từ chất Denim thoáng khí, bền sợi, hạn chế phai màu và chống bai gião hiệu quả sau nhiều lần giặt.
Quần Jeans nam dáng Baggy linh hoạt diện đi làm hay dạo phố, dễ dàng phối cùng áo thun, sneaker năng động hoặc áo sơ mi lịch sự.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 599000, 0, 1, DATEADD(HOUR, -267, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim co giãn Spandex'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-096-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-096-XDG-29', 'BC-TL-096-XDG-29', 17, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-096-XDG-30', 'BC-TL-096-XDG-30', 1, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-096-XDG-31', 'BC-TL-096-XDG-31', 31, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-096-XDG-32', 'BC-TL-096-XDG-32', 34, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-096-XDG-33', 'BC-TL-096-XDG-33', 47, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-096-DEN-29', 'BC-TL-096-DEN-29', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-096-DEN-30', 'BC-TL-096-DEN-30', 5, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-096-DEN-31', 'BC-TL-096-DEN-31', 48, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-096-DEN-32', 'BC-TL-096-DEN-32', 31, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-096-DEN-33', 'BC-TL-096-DEN-33', 49, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-096-den.webp', 1, 1);
END
GO
-- SP-TL-097 | quan-jean | Quần Jeans nam vải Denim
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-097')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-097', N'Quần Jeans nam vải Denim', 'quan-jeans-nam-vai-denim-tl097', N'100%Cotton', N'Regular Fit', N'Quần Jeans Nam dáng suông Straight Fit màu xanh Denim cổ điển tối giản phóng khoáng tôn chiều cao, chất liệu 100% Cotton Denim bền bỉ mềm thoáng thấm hút mồ hôi giữ form chuẩn không bí bách, dễ dàng phối cùng áo thun hay sơ mi khi đi làm và dạo phố hàng ngày.
Quần Jeans Nam dáng suông (Straight Fit) sở hữu thiết kế tối giản cùng sắc xanh Denim cổ điển, mang đến form dáng phóng khoáng giúp tạo cảm giác thoải mái và tôn chiều cao tự nhiên cho phái mạnh.
Quần bò nam cotton 100% này được hoàn thiện từ chất liệu Cotton Denim bền bỉ, mềm mại và thoáng khí với khả năng thấm hút mồ hôi tốt, giúp giữ chuẩn form dáng sau nhiều lần giặt mà không gây bí bách khi vận động cả ngày dài.
Quần jeans nam ống suông là lựa chọn bền vững cho tủ đồ hàng ngày, cực kỳ linh hoạt để mặc đi làm lịch sự hoặc xuống phố năng động khi kết hợp dễ dàng cùng áo thun và áo sơ mi.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 599000, 0, 1, DATEADD(HOUR, -274, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim 12oz dệt thoi'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-097-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-097-DEN-29', 'BC-TL-097-DEN-29', 5, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-097-DEN-30', 'BC-TL-097-DEN-30', 32, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-097-DEN-31', 'BC-TL-097-DEN-31', 43, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-097-DEN-32', 'BC-TL-097-DEN-32', 8, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-097-DEN-33', 'BC-TL-097-DEN-33', 42, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-097-XDG-29', 'BC-TL-097-XDG-29', 32, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-097-XDG-30', 'BC-TL-097-XDG-30', 16, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-097-XDG-31', 'BC-TL-097-XDG-31', 56, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-097-XDG-32', 'BC-TL-097-XDG-32', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#2563EB'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-097-XDG-33', 'BC-TL-097-XDG-33', 8, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-097-xanh-duong.webp', 1, 1);
END
GO
-- SP-TL-098 | quan-jean | Quần Jeans Nam dáng suông thời trang
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-098')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-jean'), NULL, 'SP-TL-098', N'Quần Jeans Nam dáng suông thời trang', 'quan-jeans-nam-dang-suong-thoi-trang-tl098', N'98%Cotton,2%Spandex', N'Ống suông (Straight Leg)', N'Quần Jeans Nam Dáng Suông 40003578 màu xanh wash sáng xước nhẹ sở hữu chất vải Denim co giãn đứng form cùng khóa kéo YKK bền bỉ, mang lại diện mạo nam tính, phóng khoáng và sự thoải mái tối đa từ công sở ra phố.
Quần Jeans Nam Dáng Suông sở hữu form suông vừa vặn giúp tôn dáng hiệu quả, nổi bật với màu xanh wash sáng hiện đại điểm xuyết các vết rách xước nhẹ tinh tế, mang lại vẻ ngoài vô cùng nam tính và phóng khoáng.
Mẫu quần bò nam này ứng dụng chất liệu Denim 98% Cotton co giãn nhẹ, mang lại bề mặt vải dày dặn, đứng form nhưng vẫn mềm mại, kết hợp khóa kéo YKK bền bỉ, trơn tru giúp bạn thoải mái vận động suốt ngày dài mà không hề cảm thấy thô cứng.
Thiết kế đa năng ch ứng minh sự linh hoạt tuyệt đối khi diện đi làm, dạo phố hay hẹn hò, cực kỳ dễ dàng phối cùng áo thun, sơ mi và sneaker, xứng đáng là lựa chọn tối ưu cho phong cách trẻ trung và chỉn chu.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 499000, 0, 1, DATEADD(HOUR, -281, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Denim co giãn Spandex'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Ống suông (Straight Leg)'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-098-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-098-XNH-29', 'BC-TL-098-XNH-29', 15, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-098-XNH-30', 'BC-TL-098-XNH-30', 58, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-098-XNH-31', 'BC-TL-098-XNH-31', 49, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-098-XNH-32', 'BC-TL-098-XNH-32', 8, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, (SELECT TOP 1 id FROM mau_sac WHERE ma_mau = '#93C5FD'), (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-098-XNH-33', 'BC-TL-098-XNH-33', 35, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-xanh-nhat.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-098-DEN-29', 'BC-TL-098-DEN-29', 33, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-098-DEN-30', 'BC-TL-098-DEN-30', 4, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-098-DEN-31', 'BC-TL-098-DEN-31', 60, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-098-DEN-32', 'BC-TL-098-DEN-32', 32, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-098-DEN-33', 'BC-TL-098-DEN-33', 36, 499000, 299000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-098-den.webp', 1, 1);
END
GO
-- SP-TL-099 | quan-kaki | Quần Khakis nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-099')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-099', N'Quần Khakis nam', 'quan-khakis-nam-tl099', N'98% Cotton 2% Spandex', N'Regular Fit', N'Quần khakis nam Simplain – Che khuyết điểm chân, thoải mái vận động.
Quần khakis nam Simplain với form tôn dáng che khuyết điểm, chất vải co giãn nhẹ, thoáng khí giảm nhăn, dễ phối sơ mi, polo hay áo thun đi làm, đi chơi.
Quần khakis nam Simplain sở hữu form suông đứng (Regular fit) che khuyết điểm chân, tôn dáng tự nhiên. Thiết kế tối giản mang trọn phong cách thường nhật Nhật Bản chỉn chu.
Chất vải 98% Cotton dệt thoi đanh sợi giúp quần khakis nam Simplain giữ phom tốt, thoáng khí. Pha 2% Spandex co giãn nhẹ, giảm nhăn và giúp đứng ngồi linh hoạt.
Quần khakis nam Simplain đa năng cho mọi lịch trình: lịch sự nơi công sở khi phối cùng sơ mi, polo; năng động khi xuống phố cùng áo thun và sneaker.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 649000, 0, 1, DATEADD(HOUR, -288, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-xam.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-anh-1.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-anh-2.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-anh-3.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-099-anh-4.webp', 0, 7);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-099-BE-29', 'BC-TL-099-BE-29', 60, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-099-BE-30', 'BC-TL-099-BE-30', 18, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-099-BE-31', 'BC-TL-099-BE-31', 60, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-099-BE-32', 'BC-TL-099-BE-32', 24, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-099-BE-33', 'BC-TL-099-BE-33', 5, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-099-DEN-29', 'BC-TL-099-DEN-29', 55, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-099-DEN-30', 'BC-TL-099-DEN-30', 49, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-099-DEN-31', 'BC-TL-099-DEN-31', 35, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-099-DEN-32', 'BC-TL-099-DEN-32', 35, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-099-DEN-33', 'BC-TL-099-DEN-33', 19, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-099-XAM-29', 'BC-TL-099-XAM-29', 31, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-099-XAM-30', 'BC-TL-099-XAM-30', 4, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-099-XAM-31', 'BC-TL-099-XAM-31', 46, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-099-XAM-32', 'BC-TL-099-XAM-32', 57, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-099-XAM-33', 'BC-TL-099-XAM-33', 27, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-099-xam.webp', 1, 1);
END
GO
-- SP-TL-100 | quan-kaki | Quần Khakis công sở nam
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-100')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-100', N'Quần Khakis công sở nam', 'quan-khakis-cong-so-nam-tl100', N'97% Cotton 3% Spandex', N'Regular Fit', N'Quần Khakis nam sở hữu thiết kế tối giản, form dáng đứng hiện đại cùng đường may tinh tế, tôn dáng và mang đến vẻ ngoài lịch lãm, chỉn chu.
Quần Khakis nam sở hữu chất vải bền bỉ, thoáng khí, thấm hút mồ hôi tốt, mang lại cảm giác thoải mái suốt ngày dài.
Quần Khakis nam phù hợp đi làm, đi học hoặc dạo phố. Dễ dàng phối cùng áo Polo, sơ mi hay áo phông để tạo phong cách chỉn chu, năng động.', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 649000, 0, 1, DATEADD(HOUR, -295, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-xam.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-100-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-100-DEN-29', 'BC-TL-100-DEN-29', 54, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-100-DEN-30', 'BC-TL-100-DEN-30', 0, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-100-DEN-31', 'BC-TL-100-DEN-31', 37, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-100-DEN-32', 'BC-TL-100-DEN-32', 45, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-100-DEN-33', 'BC-TL-100-DEN-33', 18, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-100-XAM-29', 'BC-TL-100-XAM-29', 15, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-100-XAM-30', 'BC-TL-100-XAM-30', 19, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-100-XAM-31', 'BC-TL-100-XAM-31', 27, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-100-XAM-32', 'BC-TL-100-XAM-32', 16, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-100-XAM-33', 'BC-TL-100-XAM-33', 0, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-100-xam.webp', 1, 1);
END
GO
-- SP-TL-101 | quan-kaki | Quần Khakis nam (Be/Đen)
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-101')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'quan-kaki'), NULL, 'SP-TL-101', N'Quần Khakis nam (Be/Đen)', 'quan-khakis-nam-be-den-tl101', N'97% Cotton 3% Spandex', N'Regular Fit', N'Quần Khakis nam Simplain sở hữu thiết kế tối giản, form dáng đứng hiện đại. Gam màu trung tính dễ phối đồ, mang đến vẻ ngoài lịch lãm, chỉn chu và tinh tế.
Quần Khakis nam được làm từ chất liệu vải Khaki thoáng khí, bền bỉ, giữ phom tốt và tạo cảm giác thoải mái trong từng chuyển động.
Quần Khakis nam Simplain là lựa chọn hoàn hảo cho môi trường công sở, giảng đường hay những buổi dạo phố cuối tuần. Dễ dàng kết hợp cùng áo polo hoặc sơ mi cho vẻ ngoài thu hút', N'Size 29: eo 74cm | 30: eo 77cm | 31: eo 80cm | 32: eo 83cm | 33: eo 86cm', 649000, 0, 1, DATEADD(HOUR, -302, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Kaki cotton twill'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-101-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-101-BE-29', 'BC-TL-101-BE-29', 1, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-101-BE-30', 'BC-TL-101-BE-30', 56, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-101-BE-31', 'BC-TL-101-BE-31', 51, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-101-BE-32', 'BC-TL-101-BE-32', 0, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-101-BE-33', 'BC-TL-101-BE-33', 31, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-be.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '29'), 'SP-TL-101-DEN-29', 'BC-TL-101-DEN-29', 28, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '30'), 'SP-TL-101-DEN-30', 'BC-TL-101-DEN-30', 19, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '31'), 'SP-TL-101-DEN-31', 'BC-TL-101-DEN-31', 30, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '32'), 'SP-TL-101-DEN-32', 'BC-TL-101-DEN-32', 22, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '33'), 'SP-TL-101-DEN-33', 'BC-TL-101-DEN-33', 20, 649000, 389000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-101-den.webp', 1, 1);
END
GO
-- SP-TL-102 | ao-thun | Áo thun nam in trang trí
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-102')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-102', N'Áo thun nam in trang trí', 'ao-thun-nam-in-trang-tri-tl102', N'100% Polyester', N'Regular Fit', N'Áo Thun Nam Thể Thao Cổ Tròn - Nhẹ Thoáng, Vận Động Thả Ga
Chiếc áo không thể thiếu cho mùa hè năng động, kết hợp chất liệu thun xốp cao cấp và thiết kế thể thao hiện đại. Đây là giải pháp giúp cơ thể bạn luôn khô thoáng và dễ chịu, sẵn sàng cho mọi hoạt động cường độ cao.
Công nghệ vải thể thao: Chất liệu 100% polyester siêu nhẹ mang lại cảm giác "mặc như không". Công nghệ xử lý vải tiên tiến giúp áo nhanh khô, hút ẩm tốt và thoáng khí vượt trội, giữ bạn luôn thoải mái khi vận động.
Thiết kế Athletic Fit: Form áo suông rộng rãi, không bó sát, kết hợp cùng kiểu cổ tròn và tay ngắn cơ bản, đảm bảo sự linh hoạt và tự do tuyệt đối trong mọi động tác tập luyện.
Phong cách đa năng: Áo là lựa chọn lý tưởng cho nhiều hoạt động như chạy bộ, gym, đá bóng, hoặc đơn giản là mặc thường ngày, giúp bạn luôn giữ vững phong cách năng động.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 290000, 0, 1, DATEADD(HOUR, -309, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-102-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-102-XAM-S', 'BC-TL-102-XAM-S', 56, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-102-XAM-M', 'BC-TL-102-XAM-M', 43, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-102-XAM-L', 'BC-TL-102-XAM-L', 39, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-102-XAM-XL', 'BC-TL-102-XAM-XL', 19, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-102-XAM-2XL', 'BC-TL-102-XAM-2XL', 57, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-102-DEN-S', 'BC-TL-102-DEN-S', 24, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-102-DEN-M', 'BC-TL-102-DEN-M', 26, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-102-DEN-L', 'BC-TL-102-DEN-L', 31, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-102-DEN-XL', 'BC-TL-102-DEN-XL', 36, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-102-DEN-2XL', 'BC-TL-102-DEN-2XL', 32, 290000, 174000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-102-den.webp', 1, 1);
END
GO
-- SP-TL-103 | ao-thun | Áo thun nam chất liệu cotton thoáng mát
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-103')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-103', N'Áo thun nam chất liệu cotton thoáng mát', 'ao-thun-nam-chat-lieu-cotton-thoang-mat-tl103', N'92.5% Cotton, 7.5% Spandex', N'Regular Fit', N'Áo thun 40005204 ghi điểm nhờ thiết kế tối giản tôn dáng tự nhiên trên nền vải thun co giãn, thấm hút tốt, mang lại sự thoải mái và linh hoạt cho mọi hoạt động hàng ngày.
Sở hữu dáng suông cùng cổ tròn basic gọn gàng và năng động. Thiết kế hướng đến sự tối giản và hiện đại, giúp tôn lên vóc dáng tự nhiên của người mặc một cách khéo léo.
Sản phẩm sử dụng chất vải thun cao cấp có khả năng co giãn linh hoạt và thấm hút mồ hôi cực tốt. Đi cùng đường may tinh tế không chỉ thừa, áo rất bền màu và giữ được form dáng chuẩn mực sau nhiều lần giặt.
Mẫu áo cực kỳ linh hoạt trong mọi bối cảnh thường ngày từ đi làm, đi chơi cho đến vận động nhẹ. Áo dễ dàng phối cùng quần jeans hoặc short, mang lại cảm giác nhẹ nhàng và thoải mái suốt ngày dài.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 349000, 0, 1, DATEADD(HOUR, -316, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton Compact 100%'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-trang.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-103-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-103-DEN-S', 'BC-TL-103-DEN-S', 34, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-103-DEN-M', 'BC-TL-103-DEN-M', 60, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-103-DEN-L', 'BC-TL-103-DEN-L', 57, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-103-DEN-XL', 'BC-TL-103-DEN-XL', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-103-DEN-2XL', 'BC-TL-103-DEN-2XL', 8, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-103-TRG-S', 'BC-TL-103-TRG-S', 54, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-103-TRG-M', 'BC-TL-103-TRG-M', 46, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-103-TRG-L', 'BC-TL-103-TRG-L', 32, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-103-TRG-XL', 'BC-TL-103-TRG-XL', 36, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-103-TRG-2XL', 'BC-TL-103-TRG-2XL', 5, 349000, 209000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-103-trang.webp', 1, 1);
END
GO
-- SP-TL-104 | ao-thun | Áo thun nam phối tay reglan thoáng mát
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-104')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'ao-thun'), NULL, 'SP-TL-104', N'Áo thun nam phối tay reglan thoáng mát', 'ao-thun-nam-phoi-tay-reglan-thoang-mat-tl104', N'80% Cotton, 20% Polyester', N'Regular Fit', N'Áo thun nam 40003477 nổi bật với thiết kế sát nách Raglan tôn dáng vai và chất vải co giãn 4 chiều mát mịn, mang lại sự thoải mái tuyệt đối cho mọi hoạt động thể thao, dạo phố.
Gây ấn tượng với thiết kế sát nách Raglan phối màu đầy khỏe khoắn. Sở hữu form suông tối giản, chiếc áo khéo léo tôn lên dáng vai săn chắc và mang đậm phong cách thể thao hiện đại.
Sự kết hợp giữa Cotton và Spandex mang lại khả năng co giãn 4 chiều linh hoạt cùng tính năng thấm hút mồ hôi tức thì. Chất vải mềm mát này cực kỳ bền màu và hoàn toàn không bị biến dạng hay mất form sau khi giặt.
Sản phẩm là người bạn đồng hành hoàn hảo cho mọi hoạt động từ tập Gym, chạy bộ cho đến dạo phố hằng ngày. Thiết kế gọn gàng giúp bạn luôn cảm thấy thoải mái và tự tin trong từng chuyển động.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 249000, 0, 1, DATEADD(HOUR, -323, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-104-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-104-NVY-S', 'BC-TL-104-NVY-S', 48, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-104-NVY-M', 'BC-TL-104-NVY-M', 25, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-104-NVY-L', 'BC-TL-104-NVY-L', 24, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-104-NVY-XL', 'BC-TL-104-NVY-XL', 0, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-104-NVY-2XL', 'BC-TL-104-NVY-2XL', 59, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-104-DEN-S', 'BC-TL-104-DEN-S', 3, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-104-DEN-M', 'BC-TL-104-DEN-M', 39, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-104-DEN-L', 'BC-TL-104-DEN-L', 20, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-104-DEN-XL', 'BC-TL-104-DEN-XL', 33, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-104-DEN-2XL', 'BC-TL-104-DEN-2XL', 7, 249000, 149000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-104-den.webp', 1, 1);
END
GO
-- SP-TL-105 | do-the-thao | Áo polo nam thể thao Ultra Active
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-105')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-the-thao'), NULL, 'SP-TL-105', N'Áo polo nam thể thao Ultra Active', 'ao-polo-nam-the-thao-ultra-active-tl105', N'100% Polyester', N'Regular Fit', N'Áo Polo Ultra Active mang lại diện mạo chỉn chu với form Regular Fit tôn dáng khỏe khoắn trên nền vải Polyester chuyên dụng thoát khí siêu tốc, không nhăn và khô thoáng tức thì.
Sở hữu form Regular Fit vừa vặn mang lại diện mạo chỉn chu và lịch lãm. Thiết kế hướng đến sự tối giản, giúp tôn lên vóc dáng khỏe khoắn, hiện đại và nam tính cho phái mạnh.
Được làm từ 100% Polyester chuyên dụng, áo có khả năng thoát khí siêu tốc và khô thoáng tức thì ngay cả dưới thời tiết nắng nóng 37°C. Chất vải co giãn linh hoạt này hoàn toàn không nhăn và giữ form dáng bền bỉ sau nhiều lần giặt.
Đường may sắc nét tinh tế mang đến diện mạo chỉn chu cho phái mạnh.
Sản phẩm cực kỳ đa năng trong mọi bối cảnh thường nhật: vừa lịch sự nơi công sở, vừa năng động khi chơi thể thao hay dạo phố. Chỉ với một chiếc áo, bạn đã có thể đáp ứng trọn vẹn mọi nhu cầu diện đồ hằng ngày.
An tâm mua sắm online tại Simplain:', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 299000, 0, 1, DATEADD(HOUR, -330, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-den.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-xam.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-anh-1.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-anh-2.webp', 0, 6);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-anh-3.webp', 0, 7);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-105-anh-4.webp', 0, 8);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-105-TRG-S', 'BC-TL-105-TRG-S', 16, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-105-TRG-M', 'BC-TL-105-TRG-M', 39, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-105-TRG-L', 'BC-TL-105-TRG-L', 20, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-105-TRG-XL', 'BC-TL-105-TRG-XL', 34, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-105-TRG-2XL', 'BC-TL-105-TRG-2XL', 24, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-trang.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-105-DEN-S', 'BC-TL-105-DEN-S', 23, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-105-DEN-M', 'BC-TL-105-DEN-M', 38, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-105-DEN-L', 'BC-TL-105-DEN-L', 23, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-105-DEN-XL', 'BC-TL-105-DEN-XL', 28, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-105-DEN-2XL', 'BC-TL-105-DEN-2XL', 27, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-105-NVY-S', 'BC-TL-105-NVY-S', 35, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-105-NVY-M', 'BC-TL-105-NVY-M', 43, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-105-NVY-L', 'BC-TL-105-NVY-L', 0, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-105-NVY-XL', 'BC-TL-105-NVY-XL', 29, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-105-NVY-2XL', 'BC-TL-105-NVY-2XL', 19, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-105-XAM-S', 'BC-TL-105-XAM-S', 58, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-105-XAM-M', 'BC-TL-105-XAM-M', 49, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-105-XAM-L', 'BC-TL-105-XAM-L', 39, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-105-XAM-XL', 'BC-TL-105-XAM-XL', 60, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xam.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-105-XAM-2XL', 'BC-TL-105-XAM-2XL', 4, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-105-xam.webp', 1, 1);
END
GO
-- SP-TL-106 | do-the-thao | Bộ đồ thể thao nam áo polo, quần shorts co giãn, thấm hút tốt
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-106')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'do-the-thao'), NULL, 'SP-TL-106', N'Bộ đồ thể thao nam áo polo, quần shorts co giãn, thấm hút tốt', 'bo-do-the-thao-nam-ao-polo-quan-shorts-co-gian-tham-hut-tot-tl106', N'Cotton pha Polyester', N'Regular Fit', N'Combo Bộ đồ thể thao nam gồm Áo polo nam Ultra Active thoát khí không nhăn kết hợp Quần shorts nam cạp chun dệt lỗ siêu thoáng – giải pháp trang phục năng động, khô thoáng và chỉn chu từ phòng tập ra phố.
Áo polo nam Ultra Active mang lại diện mạo chỉn chu, lịch lãm nhờ phom Regular Fit tôn dáng khỏe khoắn. Sản phẩm làm từ 100% Polyester chuyên dụng có khả năng thoát khí siêu tốc và khô thoáng tức thì ngay cả dưới nắng nóng 37*C , đồng thời co giãn linh hoạt, hoàn toàn không nhăn và giữ phom bền bỉ sau nhiều lần giặt.
Quần shorts nam dáng suông cạp chun luồn dây mang thiết kế năng động, dễ dàng điều chỉnh vừa vặn. Được dệt từ 100% Polyester cấu trúc lỗ thoáng khí, sản phẩm giúp thấm hút mồ hôi vượt trội, khô nhanh, không xù lông và cực kỳ tiện lợi nhờ tích hợp túi chéo sâu an toàn khi tập gym, dạo phố hay mặc nhà.', N'S: 1m50-1m60, 45-52kg | M: 1m60-1m68, 53-60kg | L: 1m68-1m74, 61-68kg | XL: 1m74-1m80, 69-77kg | 2XL: trên 1m80, 78-85kg', 599000, 0, 1, DATEADD(HOUR, -337, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Cotton pha Polyester'), (SELECT TOP 1 id FROM form_dang WHERE ten_form_dang = N'Regular Fit'), NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-anh-2.webp', 0, 4);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-anh-3.webp', 0, 5);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-106-anh-4.webp', 0, 6);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-106-DEN-S', 'BC-TL-106-DEN-S', 48, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-106-DEN-M', 'BC-TL-106-DEN-M', 28, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-106-DEN-L', 'BC-TL-106-DEN-L', 31, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-106-DEN-XL', 'BC-TL-106-DEN-XL', 29, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-106-DEN-2XL', 'BC-TL-106-DEN-2XL', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-den.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'S'), 'SP-TL-106-NVY-S', 'BC-TL-106-NVY-S', 0, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'M'), 'SP-TL-106-NVY-M', 'BC-TL-106-NVY-M', 28, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'L'), 'SP-TL-106-NVY-L', 'BC-TL-106-NVY-L', 27, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'XL'), 'SP-TL-106-NVY-XL', 'BC-TL-106-NVY-XL', 30, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = '2XL'), 'SP-TL-106-NVY-2XL', 'BC-TL-106-NVY-2XL', 46, 599000, 359000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-106-xanh-navy.webp', 1, 1);
END
GO
-- SP-TL-107 | khan-choang | Khăn quàng cổ nam nữ kẻ caro dáng dài
IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TL-107')
BEGIN
    DECLARE @sp BIGINT, @bt BIGINT;
    INSERT INTO san_pham (ma_danh_muc_id, ma_bo_suu_tap_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, huong_dan_chon_size, gia_co_ban, noi_bat, kich_hoat, ngay_tao, ma_chat_lieu_id, ma_form_dang_id, video_url)
    VALUES ((SELECT id FROM danh_muc WHERE duong_dan_slug = 'khan-choang'), NULL, 'SP-TL-107', N'Khăn quàng cổ nam nữ kẻ caro dáng dài', 'khan-quang-co-nam-nu-ke-caro-dang-dai-tl107', N'100% Polyester', NULL, N'Khăn quàng cổ Unisex nổi bật với họa tiết caro cổ điển, dáng dài thời thượng cùng gam màu trung tính dễ phối đồ. Thiết kế thanh lịch, phù hợp cho cả nam và nữ.
Khăn quàng cổ Unisex được dệt từ Polyester bền bỉ, bề mặt mềm mịn và giữ ấm tốt trong thời tiết lạnh.
Khăn quàng cổ sở hữu chất vải hạn chế xù lông, giữ form ổn định sau nhiều lần sử dụng.
Khăn quàng cổ là phụ kiện thiết yếu cho mùa thu đông, phù hợp cho cả nam và nữ khi đi làm, dạo phố hoặc du lịch. Ngoài ra, sản phẩm còn là món quà ý nghĩa dành tặng người thân trong những ngày se lạnh.', N'Freesize - một kích cỡ phù hợp đa số khách hàng. Kích thước chi tiết xem trong phần mô tả.', 299000, 0, 1, DATEADD(HOUR, -344, GETDATE()), (SELECT TOP 1 id FROM chat_lieu WHERE ten_chat_lieu = N'Vải Polyester bền màu'), NULL, NULL);
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-107-xanh-reu.webp', 1, 1);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-107-do.webp', 0, 2);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-107-anh-1.webp', 0, 3);
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/images/san-pham-demo/sp-tl-107-anh-2.webp', 0, 4);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-107-REU-FS', 'BC-TL-107-REU-FS', 19, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-107-xanh-reu.webp', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, (SELECT TOP 1 id FROM kich_thuoc WHERE ma_kich_thuoc = 'Freesize'), 'SP-TL-107-DO-FS', 'BC-TL-107-DO-FS', 43, 299000, 179000, 1);
    SET @bt = SCOPE_IDENTITY(); INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, @bt, '/images/san-pham-demo/sp-tl-107-do.webp', 1, 1);
END
GO

-- =====================================================================================
-- PHẦN 3: GẮN LẠI COMBO / FLASH SALE + DỮ LIỆU DEMO (phiếu nhập, ca đã đóng, 5 đơn hoàn thành)
-- =====================================================================================
INSERT INTO san_pham_trong_combo (ma_combo_id, ma_san_pham_id)
SELECT 449, sp.id FROM san_pham sp WHERE sp.ma_san_pham IN ('SP-TL-001', 'SP-TL-002', 'SP-TL-003', 'SP-TL-007', 'SP-TL-008', 'SP-TL-009')
  AND EXISTS (SELECT 1 FROM goi_combo WHERE id = 449) AND NOT EXISTS (SELECT 1 FROM san_pham_trong_combo x WHERE x.ma_combo_id = 449 AND x.ma_san_pham_id = sp.id);
INSERT INTO san_pham_trong_combo (ma_combo_id, ma_san_pham_id)
SELECT 185, sp.id FROM san_pham sp WHERE sp.ma_san_pham IN ('SP-TL-019', 'SP-TL-020', 'SP-TL-021')
  AND EXISTS (SELECT 1 FROM goi_combo WHERE id = 185) AND NOT EXISTS (SELECT 1 FROM san_pham_trong_combo x WHERE x.ma_combo_id = 185 AND x.ma_san_pham_id = sp.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 209000, 10, 0 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-004-TRG-M' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 244000, 10, 1 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-XAM-L' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 349000, 10, 2 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-XDG-L' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 419000, 10, 3 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-024-XNH-L' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 279000, 10, 0 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-M' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 629000, 10, 1 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-066-DEN-FS' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 174000, 10, 2 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-083-TRG-FS' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 314, bt.id, 384000, 10, 3 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-087-DEN-37' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 314)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 314 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 155, bt.id, 419000, 10, 0 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-M' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 155)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 155 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 155, bt.id, 244000, 10, 1 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-046-DEN-L' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 155)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 155 AND x.ma_bien_the_id = bt.id);
INSERT INTO chi_tiet_flash_sale (ma_flash_sale_id, ma_bien_the_id, gia_flash_sale, so_luong_mo_ban, so_luong_da_ban)
SELECT 155, bt.id, 314000, 10, 2 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-075-DEN-120' AND EXISTS (SELECT 1 FROM flash_sale WHERE id = 155)
  AND NOT EXISTS (SELECT 1 FROM chi_tiet_flash_sale x WHERE x.ma_flash_sale_id = 155 AND x.ma_bien_the_id = bt.id);
GO

IF NOT EXISTS (SELECT 1 FROM phieu_nhap_hang WHERE ma_phieu_nhap = 'PN-TL-0001')
BEGIN
    DECLARE @pn BIGINT;
    INSERT INTO phieu_nhap_hang (ghi_chu, ma_nha_cung_cap_id, ma_nhan_vien_id, ma_phieu_nhap, ngay_nhap, tong_so_luong, tong_tien, trang_thai)
    VALUES (N'Nhập lô hàng thu đông bộ sưu tập mới', (SELECT TOP 1 id FROM nha_cung_cap ORDER BY id), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'),
            'PN-TL-0001', DATEADD(HOUR, 9, CAST(DATEADD(DAY, -6, CAST(GETDATE() AS DATE)) AS DATETIME2)), 160, 40640000, 'DA_NHAP');
    SET @pn = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 239000, bt.id, @pn, bt.ma_vach_barcode, 20, 4780000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-TRG-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 209000, bt.id, @pn, bt.ma_vach_barcode, 20, 4180000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-007-DEN-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 209000, bt.id, @pn, bt.ma_vach_barcode, 20, 4180000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-012-XNH-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 299000, bt.id, @pn, bt.ma_vach_barcode, 20, 5980000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-DEN-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 389000, bt.id, @pn, bt.ma_vach_barcode, 20, 7780000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-027-BE-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 179000, bt.id, @pn, bt.ma_vach_barcode, 20, 3580000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-033-NVY-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 359000, bt.id, @pn, bt.ma_vach_barcode, 20, 7180000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-060-DEN-L';
    INSERT INTO chi_tiet_phieu_nhap_hang (ghi_chu, gia_nhap, ma_bien_the_id, ma_phieu_nhap_id, ma_vach_barcode, so_luong_nhap, thanh_tien) SELECT NULL, 149000, bt.id, @pn, bt.ma_vach_barcode, 20, 2980000 FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-083-DEN-FS';
END
GO

-- Ca làm việc mẫu đã đóng hợp lệ (2 ngày trước, 08:00 - 17:30), lệch 0đ
IF NOT EXISTS (SELECT 1 FROM ca_lam_viec WHERE ma_ca = 'CA-TL-DEMO-0001')
BEGIN
    DECLARE @ngayCa DATETIME2 = CAST(DATEADD(DAY, -2, CAST(GETDATE() AS DATE)) AS DATETIME2);
    INSERT INTO ca_lam_viec (ma_ca, trang_thai, ma_nhan_vien_mo_id, thoi_gian_mo, tien_dau_ca, tien_ca_truoc_de_lai, ghi_chu_mo_ca, thoi_gian_dong, ma_nhan_vien_dong_id,
        la_dong_ho, ly_do_dong_ho, chi_tiet_menh_gia, tien_mat_thuc_dem, tien_mat_dem_lan_dau, so_lan_nop_dem, tong_tien_mat_don, tong_phieu_thu, tong_phieu_chi,
        tien_mat_ky_vong, chenh_lech, ly_do_chenh_lech, tien_de_lai_ket, tien_nop_quy, so_don_pos, dt_tien_mat, dt_qr_chuyen_khoan, dt_shopeepay, dt_khac, tong_doanh_thu_pos)
    VALUES ('CA-TL-DEMO-0001', 'DA_DONG', ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')), DATEADD(MINUTE, 480, @ngayCa), 1000000, 1000000, N'Ca sáng - chiều', DATEADD(MINUTE, 1050, @ngayCa), ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')),
        0, NULL, '{"500000":4,"200000":0,"100000":1,"50000":0,"20000":1,"10000":1,"5000":1,"2000":2,"1000":0}', 2139000, 2139000, 1, 1139000, 0, 0,
        2139000, 0, NULL, 1000000, 1139000, 2, 1139000, 1147000, 0, 0, 2286000);
END
GO

IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-POS-TL-0001')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 565, CAST(DATEADD(DAY, -2, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-POS-TL-0001', NULL, 4, 1139000, 0, 0, 0, 1139000, N'Khách lẻ tại quầy', '0000000000', N'Mua và nhận hàng trực tiếp tại quầy SIMPLAIN STORE', NULL, @t, 226, 'TAI_QUAY', 1150000, 11000,
        ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')), NULL, NULL, 'DA_THANH_TOAN', @t, @t, (SELECT id FROM ca_lam_viec WHERE ma_ca = 'CA-TL-DEMO-0001'));
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 1, 490000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-DEN-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần âu công sở nam', bt.ma_sku, 649000, 1, 649000, 389000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-031-DEN-30';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')), N'Bán hàng và thanh toán trực tiếp tại quầy thu ngân (Tiền mặt tại quầy), khách đã nhận hàng', @t);
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 226, 'TXN-POS-TL-0001', 'POS-CASH-TL0001', 1139000, 'THANH_CONG', N'Thanh toán thành công tại quầy thu ngân qua cổng Tiền mặt tại quầy', @t);
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-POS-TL-0002')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 910, CAST(DATEADD(DAY, -2, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-POS-TL-0002', NULL, 4, 1147000, 0, 0, 0, 1147000, N'Khách lẻ tại quầy', '0000000000', N'Mua và nhận hàng trực tiếp tại quầy SIMPLAIN STORE', NULL, @t, 713, 'TAI_QUAY', 1147000, 0,
        ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')), NULL, NULL, 'DA_THANH_TOAN', @t, @t, (SELECT id FROM ca_lam_viec WHERE ma_ca = 'CA-TL-DEMO-0001'));
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-BE-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Ví nam da bò dáng ngắn, gập ngang 9*11cm', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-073-DEN-FS';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Khăn quàng nữ dáng vuông basic thanh lịch', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-079-DO-FS';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, ISNULL((SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'bh1'), (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin')), N'Bán hàng và thanh toán trực tiếp tại quầy thu ngân (QR Pay - Chuyển khoản VietQR (VietinBank)), khách đã nhận hàng', @t);
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 713, 'TXN-POS-TL-0002', 'POS-QRPAY-TL0002', 1147000, 'THANH_CONG', N'Thanh toán thành công tại quầy thu ngân qua cổng QR Pay - Chuyển khoản VietQR (VietinBank)', @t);
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-0003')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 605, CAST(DATEADD(DAY, -6, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-0003', (SELECT id FROM khach_hang WHERE id = 1), 4, 1048000, 0, 0, 0, 1048000, ISNULL((SELECT ho_ten FROM khach_hang WHERE id = 1), N'Nguyễn Minh Anh'), ISNULL((SELECT so_dien_thoai FROM khach_hang WHERE id = 1), '0901234567'), N'Số 12 Trần Phú, Phường Điện Biên, Quận Ba Đình, Hà Nội', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8100411', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Sơ mi nam hạn chế nhăn', bt.ma_sku, 549000, 1, 549000, 329000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-014-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy dáng suông', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-043-XAM-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-0003', 'COD-TL0003', 1048000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-0004')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1240, CAST(DATEADD(DAY, -4, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-0004', (SELECT id FROM khach_hang WHERE id = 14), 4, 999000, 0, 0, 0, 999000, ISNULL((SELECT ho_ten FROM khach_hang WHERE id = 14), N'Nguyễn Minh Anh'), ISNULL((SELECT so_dien_thoai FROM khach_hang WHERE id = 14), '0901234567'), N'45 Nguyễn Văn Linh, Phường Nam Dương, Quận Hải Châu, Đà Nẵng', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8100548', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Giày thể thao nam êm chân kháng khuẩn', bt.ma_sku, 999000, 1, 999000, 599000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-085-DEN-40';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-0004', 'VNPAY-TL0004', 999000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-0005')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 675, CAST(DATEADD(DAY, -1, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-0005', (SELECT id FROM khach_hang WHERE id = 1), 4, 1097000, 0, 0, 0, 1097000, ISNULL((SELECT ho_ten FROM khach_hang WHERE id = 1), N'Nguyễn Minh Anh'), ISNULL((SELECT so_dien_thoai FROM khach_hang WHERE id = 1), '0901234567'), N'88 Lê Lợi, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8100685', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần váy nữ thời trang', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-049-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Balo chống nước siêu nhẹ, vừa laptop 14-15 inch', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-067-DEN-FS';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-0005', 'MOMO-TL0005', 1097000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
PRINT N'Hoàn tất nạp bộ sản phẩm demo Simplain (nguồn TokyoLife)';
