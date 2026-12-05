-- =====================================================================
-- Bổ sung sản phẩm cho các danh mục đang trống + xóa danh mục rác "de" / "333"
-- Ngày: 01/12/2026. Ảnh: Unsplash (giấy phép Unsplash, dùng miễn phí), lưu tại /uploads/san-pham-mau/
-- Chạy lặp lại an toàn (bỏ qua sản phẩm đã có theo ma_san_pham).
-- =====================================================================
SET XACT_ABORT ON;
BEGIN TRANSACTION;
DECLARE @sp BIGINT, @bt BIGINT;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-POLO-NAM-XANHLA') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 17)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (17, 'SP-POLO-NAM-XANHLA', N'Áo Polo Nam Pique Xanh Lá', 'ao-polo-xanh-la', N'Cotton Pique', N'Regular Fit', N'Áo polo nam vải cotton pique dệt mắt chim thoáng khí, cổ dệt bo, giữ form sau nhiều lần giặt.', 329000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-polo-xanh-la.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 1, 'POLO-NAM-XANHLA-REU-S', 'BC-93528803', 22, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 2, 'POLO-NAM-XANHLA-REU-M', 'BC-50738560', 29, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 3, 'POLO-NAM-XANHLA-REU-L', 'BC-62017046', 36, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 4, 'POLO-NAM-XANHLA-REU-XL', 'BC-99896449', 17, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'POLO-NAM-XANHLA-TRANG-S', 'BC-81329559', 24, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'POLO-NAM-XANHLA-TRANG-M', 'BC-39205876', 31, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'POLO-NAM-XANHLA-TRANG-L', 'BC-47437922', 38, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'POLO-NAM-XANHLA-TRANG-XL', 'BC-52073637', 19, 329000, 197400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-POLO-NAM-BACHA') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 17)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (17, 'SP-POLO-NAM-BACHA', N'Áo Polo Nam Pique Xanh Bạc Hà', 'ao-polo-xanh-bac-ha', N'Cotton Pique', N'Regular Fit', N'Polo nam tông xanh bạc hà nhã nhặn, phù hợp đi làm lẫn dạo phố, co giãn nhẹ.', 329000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-polo-xanh-bac-ha.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 1, 'POLO-NAM-BACHA-XAM-S', 'BC-42328852', 22, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 2, 'POLO-NAM-BACHA-XAM-M', 'BC-53007735', 29, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 3, 'POLO-NAM-BACHA-XAM-L', 'BC-38953441', 36, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 4, 'POLO-NAM-BACHA-XAM-XL', 'BC-10130927', 17, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'POLO-NAM-BACHA-NAVY-S', 'BC-17587005', 24, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'POLO-NAM-BACHA-NAVY-M', 'BC-81976670', 31, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'POLO-NAM-BACHA-NAVY-L', 'BC-20299464', 38, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'POLO-NAM-BACHA-NAVY-XL', 'BC-77377918', 19, 329000, 197400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-POLO-CAM-SANHO') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2411)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2411, 'SP-POLO-CAM-SANHO', N'Áo Polo Cam San Hô', 'ao-polo-cam-san-ho', N'Cotton Pique', N'Regular Fit', N'Áo polo màu cam san hô trẻ trung, chất cotton pique mềm, thấm hút mồ hôi tốt.', 299000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-polo-cam-san-ho.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 1, 'POLO-CAM-SANHO-DO-S', 'BC-23861644', 22, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 2, 'POLO-CAM-SANHO-DO-M', 'BC-75635695', 29, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 3, 'POLO-CAM-SANHO-DO-L', 'BC-93956217', 36, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 4, 'POLO-CAM-SANHO-DO-XL', 'BC-57557199', 17, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'POLO-CAM-SANHO-TRANG-S', 'BC-17484311', 24, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'POLO-CAM-SANHO-TRANG-M', 'BC-74984564', 31, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'POLO-CAM-SANHO-TRANG-L', 'BC-52422114', 38, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'POLO-CAM-SANHO-TRANG-XL', 'BC-54163837', 19, 299000, 179400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-POLO-PIQUE-NHIEUMAU') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2411)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2411, 'SP-POLO-PIQUE-NHIEUMAU', N'Áo Polo Pique Basic Nhiều Màu', 'ao-polo-pique-nhieu-mau', N'Cotton Pique', N'Slim Fit', N'Polo basic nhiều màu dễ phối, vải pique dày dặn, đường may chắc chắn.', 279000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-polo-pique-nhieu-mau.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 1, 'POLO-PIQUE-NHIEUMAU-REU-S', 'BC-85735227', 22, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 2, 'POLO-PIQUE-NHIEUMAU-REU-M', 'BC-71082072', 29, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 3, 'POLO-PIQUE-NHIEUMAU-REU-L', 'BC-49191118', 36, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 4, 'POLO-PIQUE-NHIEUMAU-REU-XL', 'BC-90316167', 17, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 1, 'POLO-PIQUE-NHIEUMAU-DO-S', 'BC-83311960', 24, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 2, 'POLO-PIQUE-NHIEUMAU-DO-M', 'BC-63084091', 31, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 3, 'POLO-PIQUE-NHIEUMAU-DO-L', 'BC-15205293', 38, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 890, 4, 'POLO-PIQUE-NHIEUMAU-DO-XL', 'BC-28393171', 19, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 1, 'POLO-PIQUE-NHIEUMAU-XAM-S', 'BC-80812549', 26, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 2, 'POLO-PIQUE-NHIEUMAU-XAM-M', 'BC-54337126', 33, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 3, 'POLO-PIQUE-NHIEUMAU-XAM-L', 'BC-49970160', 40, 279000, 167400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 4, 'POLO-PIQUE-NHIEUMAU-XAM-XL', 'BC-41235281', 21, 279000, 167400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-THUN-NAM-TRANG') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 18)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (18, 'SP-THUN-NAM-TRANG', N'Áo Thun Nam Cotton Trắng', 'ao-thun-nam-trang-cotton', N'Cotton 100%', N'Regular Fit', N'Áo thun nam cổ tròn cotton 100% định lượng 220gsm, mềm mát, không xù lông.', 199000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-thun-nam-trang-cotton.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'THUN-NAM-TRANG-TRANG-S', 'BC-16398105', 22, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'THUN-NAM-TRANG-TRANG-M', 'BC-21511034', 29, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'THUN-NAM-TRANG-TRANG-L', 'BC-47242988', 36, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'THUN-NAM-TRANG-TRANG-XL', 'BC-14202389', 17, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'THUN-NAM-TRANG-DEN-S', 'BC-14289509', 24, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'THUN-NAM-TRANG-DEN-M', 'BC-30010374', 31, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'THUN-NAM-TRANG-DEN-L', 'BC-45137808', 38, 199000, 119400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'THUN-NAM-TRANG-DEN-XL', 'BC-36904409', 19, 199000, 119400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-THUN-NAM-HOATIET') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 18)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (18, 'SP-THUN-NAM-HOATIET', N'Áo Thun Nam In Họa Tiết', 'ao-thun-nam-in-hoa-tiet', N'Cotton 100%', N'Oversize', N'Áo thun nam in họa tiết phong cách đường phố, form oversize thoải mái.', 229000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-thun-nam-in-hoa-tiet.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 1, 'THUN-NAM-HOATIET-BE-S', 'BC-76452422', 22, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 2, 'THUN-NAM-HOATIET-BE-M', 'BC-50374181', 29, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 3, 'THUN-NAM-HOATIET-BE-L', 'BC-46547635', 36, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 4, 'THUN-NAM-HOATIET-BE-XL', 'BC-20145122', 17, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'THUN-NAM-HOATIET-TRANG-S', 'BC-17483813', 24, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'THUN-NAM-HOATIET-TRANG-M', 'BC-07212870', 31, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'THUN-NAM-HOATIET-TRANG-L', 'BC-82545872', 38, 229000, 137400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'THUN-NAM-HOATIET-TRANG-XL', 'BC-92931025', 19, 229000, 137400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-THUN-NAM-DEN705') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 18)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (18, 'SP-THUN-NAM-DEN705', N'Áo Thun Nam Đen In Logo', 'ao-thun-nam-den-705', N'Cotton 100%', N'Regular Fit', N'Áo thun đen in logo tròn trước ngực, chất cotton co giãn 2 chiều.', 219000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-thun-nam-den-705.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'THUN-NAM-DEN705-DEN-S', 'BC-48399442', 22, 219000, 131400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'THUN-NAM-DEN705-DEN-M', 'BC-23129649', 29, 219000, 131400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'THUN-NAM-DEN705-DEN-L', 'BC-51768487', 36, 219000, 131400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'THUN-NAM-DEN705-DEN-XL', 'BC-06710952', 17, 219000, 131400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-THUN-TRANG-COTRON') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2410)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2410, 'SP-THUN-TRANG-COTRON', N'Áo Thun Trắng Cổ Tròn Basic', 'ao-thun-trang-co-tron', N'Cotton 100%', N'Regular Fit', N'Áo thun trắng basic unisex, dễ phối với quần jean, kaki hay short.', 179000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-thun-trang-co-tron.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'THUN-TRANG-COTRON-TRANG-S', 'BC-00071950', 22, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'THUN-TRANG-COTRON-TRANG-M', 'BC-69359981', 29, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'THUN-TRANG-COTRON-TRANG-L', 'BC-98408443', 36, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'THUN-TRANG-COTRON-TRANG-XL', 'BC-40797271', 17, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'THUN-TRANG-COTRON-DEN-S', 'BC-86998124', 24, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'THUN-TRANG-COTRON-DEN-M', 'BC-59365135', 31, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'THUN-TRANG-COTRON-DEN-L', 'BC-17840793', 38, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'THUN-TRANG-COTRON-DEN-XL', 'BC-84326914', 19, 179000, 107400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-THUN-DEN-BASIC') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2410)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2410, 'SP-THUN-DEN-BASIC', N'Áo Thun Đen Basic Unisex', 'ao-thun-den-basic', N'Cotton 100%', N'Regular Fit', N'Áo thun đen tối giản, vải dày không lộ, giữ màu sau nhiều lần giặt.', 179000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-thun-den-basic.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'THUN-DEN-BASIC-DEN-S', 'BC-57744952', 22, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'THUN-DEN-BASIC-DEN-M', 'BC-85793371', 29, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'THUN-DEN-BASIC-DEN-L', 'BC-90299597', 36, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'THUN-DEN-BASIC-DEN-XL', 'BC-21627261', 17, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 1, 'THUN-DEN-BASIC-XAM-S', 'BC-25962165', 24, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 2, 'THUN-DEN-BASIC-XAM-M', 'BC-11316694', 31, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 3, 'THUN-DEN-BASIC-XAM-L', 'BC-90080576', 38, 179000, 107400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 4, 'THUN-DEN-BASIC-XAM-XL', 'BC-22753459', 19, 179000, 107400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-SOMI-DENIM') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2412)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2412, 'SP-SOMI-DENIM', N'Áo Sơ Mi Denim Chấm Bi', 'ao-so-mi-denim', N'Denim cotton', N'Regular Fit', N'Sơ mi denim xanh họa tiết chấm bi nhỏ, chất vải mềm, mặc đơn hoặc khoác ngoài.', 389000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-so-mi-denim.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'SOMI-DENIM-NAVY-S', 'BC-87266867', 22, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'SOMI-DENIM-NAVY-M', 'BC-39591504', 29, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'SOMI-DENIM-NAVY-L', 'BC-84940486', 36, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'SOMI-DENIM-NAVY-XL', 'BC-49906743', 17, 389000, 233400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-SOMI-OXFORD') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2412)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2412, 'SP-SOMI-OXFORD', N'Áo Sơ Mi Oxford Dài Tay', 'ao-so-mi-oxford', N'Cotton Oxford', N'Slim Fit', N'Sơ mi oxford dài tay nhiều màu, ít nhăn, phù hợp môi trường công sở.', 359000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-so-mi-oxford.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'SOMI-OXFORD-TRANG-S', 'BC-42216492', 22, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'SOMI-OXFORD-TRANG-M', 'BC-99986255', 29, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'SOMI-OXFORD-TRANG-L', 'BC-04623833', 36, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'SOMI-OXFORD-TRANG-XL', 'BC-85239024', 17, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'SOMI-OXFORD-NAVY-S', 'BC-55412503', 24, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'SOMI-OXFORD-NAVY-M', 'BC-39956852', 31, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'SOMI-OXFORD-NAVY-L', 'BC-25509346', 38, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'SOMI-OXFORD-NAVY-XL', 'BC-48616861', 19, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 1, 'SOMI-OXFORD-DODO-S', 'BC-41857222', 26, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 2, 'SOMI-OXFORD-DODO-M', 'BC-89794469', 33, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 3, 'SOMI-OXFORD-DODO-L', 'BC-04266291', 40, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 4, 'SOMI-OXFORD-DODO-XL', 'BC-17464066', 21, 359000, 215400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-SOMI-CONGSO-XANH') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2412)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2412, 'SP-SOMI-CONGSO-XANH', N'Áo Sơ Mi Công Sở Xanh Nhạt', 'ao-so-mi-cong-so-xanh', N'Cotton pha Modal', N'Slim Fit', N'Sơ mi xanh nhạt cổ đức, đứng form, thoáng mát cả ngày làm việc.', 369000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-so-mi-cong-so-xanh.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'SOMI-CONGSO-XANH-NAVY-S', 'BC-53535577', 22, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'SOMI-CONGSO-XANH-NAVY-M', 'BC-06779962', 29, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'SOMI-CONGSO-XANH-NAVY-L', 'BC-22693548', 36, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'SOMI-CONGSO-XANH-NAVY-XL', 'BC-52950671', 17, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'SOMI-CONGSO-XANH-TRANG-S', 'BC-75080254', 24, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'SOMI-CONGSO-XANH-TRANG-M', 'BC-02707549', 31, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'SOMI-CONGSO-XANH-TRANG-L', 'BC-10014411', 38, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'SOMI-CONGSO-XANH-TRANG-XL', 'BC-05585962', 19, 369000, 221400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KHOAC-DA-BIKER') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2413)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2413, 'SP-KHOAC-DA-BIKER', N'Áo Khoác Da Biker', 'ao-khoac-da-biker', N'Da PU cao cấp', N'Regular Fit', N'Áo khoác da biker khóa kéo lệch, lót trong mềm, cá tính và giữ ấm tốt.', 1290000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-khoac-da-biker.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'KHOAC-DA-BIKER-DEN-S', 'BC-22495285', 22, 1290000, 774000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'KHOAC-DA-BIKER-DEN-M', 'BC-95908950', 29, 1290000, 774000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'KHOAC-DA-BIKER-DEN-L', 'BC-88610496', 36, 1290000, 774000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'KHOAC-DA-BIKER-DEN-XL', 'BC-07849614', 17, 1290000, 774000, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KHOAC-BOMBER') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2413)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2413, 'SP-KHOAC-BOMBER', N'Áo Khoác Bomber Nâu Đất', 'ao-khoac-bomber', N'Polyester chống gió', N'Regular Fit', N'Bomber nâu đất nhẹ, chống gió, bo tay và gấu co giãn.', 690000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-khoac-bomber.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 1, 'KHOAC-BOMBER-NAU-S', 'BC-42133631', 22, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 2, 'KHOAC-BOMBER-NAU-M', 'BC-05597980', 29, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 3, 'KHOAC-BOMBER-NAU-L', 'BC-79726986', 36, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 4, 'KHOAC-BOMBER-NAU-XL', 'BC-94408784', 17, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 1, 'KHOAC-BOMBER-REU-S', 'BC-52211371', 24, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 2, 'KHOAC-BOMBER-REU-M', 'BC-06104520', 31, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 3, 'KHOAC-BOMBER-REU-L', 'BC-21362526', 38, 690000, 414000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 4, 'KHOAC-BOMBER-REU-XL', 'BC-53993840', 19, 690000, 414000, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-JEAN-SLIM') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2415)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2415, 'SP-JEAN-SLIM', N'Quần Jean Slim Fit Xanh Đậm', 'quan-jean-slim', N'Denim co giãn', N'Slim Fit', N'Quần jean slim fit wash xanh đậm, co giãn nhẹ, tôn dáng.', 459000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-jean-slim.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'JEAN-SLIM-NAVY-S', 'BC-04148429', 22, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'JEAN-SLIM-NAVY-M', 'BC-52733614', 29, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'JEAN-SLIM-NAVY-L', 'BC-41078328', 36, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'JEAN-SLIM-NAVY-XL', 'BC-79346432', 17, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'JEAN-SLIM-DEN-S', 'BC-40067874', 24, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'JEAN-SLIM-DEN-M', 'BC-61624641', 31, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'JEAN-SLIM-DEN-L', 'BC-06179031', 38, 459000, 275400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'JEAN-SLIM-DEN-XL', 'BC-14905553', 19, 459000, 275400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-JEAN-RACH') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2415)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2415, 'SP-JEAN-RACH', N'Quần Jean Rách Gối Phong Cách', 'quan-jean-rach', N'Denim cotton', N'Skinny', N'Quần jean rách gối trẻ trung, phối patch cá tính.', 489000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-jean-rach.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'JEAN-RACH-NAVY-S', 'BC-64050759', 22, 489000, 293400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'JEAN-RACH-NAVY-M', 'BC-11607076', 29, 489000, 293400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'JEAN-RACH-NAVY-L', 'BC-92909746', 36, 489000, 293400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'JEAN-RACH-NAVY-XL', 'BC-86821102', 17, 489000, 293400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KAKI-BE') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2416)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2416, 'SP-KAKI-BE', N'Quần Kaki Jogger Be', 'quan-kaki-be', N'Kaki cotton', N'Jogger', N'Quần kaki jogger màu be, bo gấu, túi hộp tiện dụng.', 389000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-kaki-be.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 1, 'KAKI-BE-BE-S', 'BC-75049012', 22, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 2, 'KAKI-BE-BE-M', 'BC-74845271', 29, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 3, 'KAKI-BE-BE-L', 'BC-38119617', 36, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 4, 'KAKI-BE-BE-XL', 'BC-67735540', 17, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 1, 'KAKI-BE-REU-S', 'BC-16390360', 24, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 2, 'KAKI-BE-REU-M', 'BC-81043643', 31, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 3, 'KAKI-BE-REU-L', 'BC-19095853', 38, 389000, 233400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 4, 'KAKI-BE-REU-XL', 'BC-23883604', 19, 389000, 233400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KAKI-DEN-SLIM') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2416)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2416, 'SP-KAKI-DEN-SLIM', N'Quần Kaki Đen Slim', 'quan-kaki-den-slim', N'Kaki co giãn', N'Slim Fit', N'Quần kaki đen ống côn gọn gàng, dễ phối áo sơ mi hay áo thun.', 399000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-kaki-den-slim.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'KAKI-DEN-SLIM-DEN-S', 'BC-09174012', 22, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'KAKI-DEN-SLIM-DEN-M', 'BC-03005599', 29, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'KAKI-DEN-SLIM-DEN-L', 'BC-74235657', 36, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'KAKI-DEN-SLIM-DEN-XL', 'BC-04203569', 17, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 1, 'KAKI-DEN-SLIM-XAM-S', 'BC-83649137', 24, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 2, 'KAKI-DEN-SLIM-XAM-M', 'BC-34787858', 31, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 3, 'KAKI-DEN-SLIM-XAM-L', 'BC-80276100', 38, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 4, 'KAKI-DEN-SLIM-XAM-XL', 'BC-73585919', 19, 399000, 239400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TAY-CARO') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2417)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2417, 'SP-TAY-CARO', N'Quần Tây Kẻ Caro Xanh', 'quan-tay-ke-caro', N'Vải tuyết mưa', N'Slim Fit', N'Quần tây kẻ caro xanh lịch lãm, đứng ly, ít nhăn.', 529000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-tay-ke-caro.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'TAY-CARO-NAVY-S', 'BC-74677286', 22, 529000, 317400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'TAY-CARO-NAVY-M', 'BC-59103045', 29, 529000, 317400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'TAY-CARO-NAVY-L', 'BC-06572755', 36, 529000, 317400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'TAY-CARO-NAVY-XL', 'BC-28099204', 17, 529000, 317400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-TAY-XANHDAM') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2417)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2417, 'SP-TAY-XANHDAM', N'Quần Tây Ống Đứng Xanh Đậm', 'quan-tay-xanh-dam', N'Vải tuyết mưa', N'Regular Fit', N'Quần tây ống đứng xanh đậm, cạp liền gọn bụng, phù hợp đi làm.', 499000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-tay-xanh-dam.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'TAY-XANHDAM-NAVY-S', 'BC-86264214', 22, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'TAY-XANHDAM-NAVY-M', 'BC-01977845', 29, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'TAY-XANHDAM-NAVY-L', 'BC-20151139', 36, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'TAY-XANHDAM-NAVY-XL', 'BC-63796135', 17, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'TAY-XANHDAM-DEN-S', 'BC-90273204', 24, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'TAY-XANHDAM-DEN-M', 'BC-32392151', 31, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'TAY-XANHDAM-DEN-L', 'BC-55339585', 38, 499000, 299400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'TAY-XANHDAM-DEN-XL', 'BC-93789322', 19, 499000, 299400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-SHORT-JEAN') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2418)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2418, 'SP-SHORT-JEAN', N'Quần Short Jean Rách', 'quan-short-jean', N'Denim cotton', N'Regular Fit', N'Quần short jean xanh nhạt rách nhẹ, gấu lật trẻ trung.', 259000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-short-jean.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 1, 'SHORT-JEAN-NAVY-S', 'BC-95069033', 22, 259000, 155400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 2, 'SHORT-JEAN-NAVY-M', 'BC-27496714', 29, 259000, 155400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 3, 'SHORT-JEAN-NAVY-L', 'BC-66212764', 36, 259000, 155400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 3, 4, 'SHORT-JEAN-NAVY-XL', 'BC-54173721', 17, 259000, 155400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-SHORT-KAKI-DO') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2418)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2418, 'SP-SHORT-KAKI-DO', N'Quần Short Kaki Đỏ Đô', 'quan-short-kaki-do', N'Kaki cotton', N'Regular Fit', N'Short kaki đỏ đô dáng ngang gối, phù hợp đi biển, dạo phố.', 239000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/quan-short-kaki-do.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 1, 'SHORT-KAKI-DO-DODO-S', 'BC-40799466', 22, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 2, 'SHORT-KAKI-DO-DODO-M', 'BC-34892425', 29, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 3, 'SHORT-KAKI-DO-DODO-L', 'BC-75737375', 36, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 6, 4, 'SHORT-KAKI-DO-DODO-XL', 'BC-49452541', 17, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 1, 'SHORT-KAKI-DO-BE-S', 'BC-49458260', 24, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 2, 'SHORT-KAKI-DO-BE-M', 'BC-01133111', 31, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 3, 'SHORT-KAKI-DO-BE-L', 'BC-11871137', 38, 239000, 143400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 4, 'SHORT-KAKI-DO-BE-XL', 'BC-82354371', 19, 239000, 143400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-CHANVAY-XOE-DEN') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2422)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2422, 'SP-CHANVAY-XOE-DEN', N'Chân Váy Xòe Đen', 'chan-vay-xoe-den', N'Tuyết mưa', N'Xòe', N'Chân váy xòe đen cạp cao, dáng chữ A tôn dáng.', 329000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/chan-vay-xoe-den.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1, 'CHANVAY-XOE-DEN-DEN-S', 'BC-91107427', 22, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 2, 'CHANVAY-XOE-DEN-DEN-M', 'BC-33589248', 29, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 3, 'CHANVAY-XOE-DEN-DEN-L', 'BC-88780950', 36, 329000, 197400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 4, 'CHANVAY-XOE-DEN-DEN-XL', 'BC-92074593', 17, 329000, 197400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-CHANVAY-LUA-BE') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2422)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2422, 'SP-CHANVAY-LUA-BE', N'Chân Váy Lụa Bèo Be', 'chan-vay-lua-be', N'Lụa satin', N'Bèo nhún', N'Chân váy lụa màu be xếp bèo mềm mại, nữ tính.', 359000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/chan-vay-lua-be.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 1, 'CHANVAY-LUA-BE-BE-S', 'BC-29907789', 22, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 2, 'CHANVAY-LUA-BE-BE-M', 'BC-45750062', 29, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 3, 'CHANVAY-LUA-BE-BE-L', 'BC-59812792', 36, 359000, 215400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1281, 4, 'CHANVAY-LUA-BE-BE-XL', 'BC-87800565', 17, 359000, 215400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-AOKIEU-HOANHI') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2423)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2423, 'SP-AOKIEU-HOANHI', N'Áo Kiểu Thêu Hoa Nhí', 'ao-kieu-hoa-nhi', N'Cotton thêu', N'Croptop', N'Áo kiểu trắng thêu hoa nhí, buộc vạt trẻ trung.', 299000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-kieu-hoa-nhi.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'AOKIEU-HOANHI-TRANG-S', 'BC-05212457', 22, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'AOKIEU-HOANHI-TRANG-M', 'BC-51572042', 29, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'AOKIEU-HOANHI-TRANG-L', 'BC-72652508', 36, 299000, 179400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'AOKIEU-HOANHI-TRANG-XL', 'BC-17217695', 17, 299000, 179400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-AOKIEU-NOCO') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2423)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2423, 'SP-AOKIEU-NOCO', N'Áo Kiểu Sơ Mi Nơ Cổ', 'ao-kieu-no-co', N'Voan lụa', N'Regular Fit', N'Áo kiểu trắng thắt nơ cổ thanh lịch, phù hợp công sở.', 339000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-kieu-no-co.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'AOKIEU-NOCO-TRANG-S', 'BC-77218350', 22, 339000, 203400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'AOKIEU-NOCO-TRANG-M', 'BC-67081549', 29, 339000, 203400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'AOKIEU-NOCO-TRANG-L', 'BC-40678363', 36, 339000, 203400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'AOKIEU-NOCO-TRANG-XL', 'BC-55128052', 17, 339000, 203400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-AOKIEU-TRATVAI') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2423)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2423, 'SP-AOKIEU-TRATVAI', N'Áo Kiểu Trễ Vai Bèo', 'ao-kieu-trat-vai', N'Cotton pha', N'Trễ vai', N'Áo kiểu trễ vai bèo nhún bồng bềnh, dịu dàng.', 319000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/ao-kieu-trat-vai.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1, 'AOKIEU-TRATVAI-TRANG-S', 'BC-26230096', 22, 319000, 191400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 2, 'AOKIEU-TRATVAI-TRANG-M', 'BC-03356979', 29, 319000, 191400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 3, 'AOKIEU-TRATVAI-TRANG-L', 'BC-62111141', 36, 319000, 191400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 4, 'AOKIEU-TRATVAI-TRANG-XL', 'BC-22028202', 17, 319000, 191400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-DOBO-JUMPSUIT') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2425)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2425, 'SP-DOBO-JUMPSUIT', N'Đồ Bộ Jumpsuit Short Xanh Rêu', 'do-bo-jumpsuit', N'Đũi lạnh', N'Suông', N'Jumpsuit short 2 dây xanh rêu, đai eo, mặc nhà hay dạo phố đều đẹp.', 369000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/do-bo-jumpsuit.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 1, 'DOBO-JUMPSUIT-REU-S', 'BC-82469208', 22, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 2, 'DOBO-JUMPSUIT-REU-M', 'BC-23385915', 29, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 3, 'DOBO-JUMPSUIT-REU-L', 'BC-79093677', 36, 369000, 221400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 5, 4, 'DOBO-JUMPSUIT-REU-XL', 'BC-29071252', 17, 369000, 221400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-DOBO-JOGGER') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2425)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2425, 'SP-DOBO-JOGGER', N'Đồ Bộ Jogger Hồng Pastel', 'do-bo-jogger', N'Thun lạnh', N'Jogger', N'Bộ jogger hồng pastel mặc nhà thoải mái, bo gấu, túi hộp.', 349000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/do-bo-jogger.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, 1, 'DOBO-JOGGER-HONG-S', 'BC-89430677', 22, 349000, 209400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, 2, 'DOBO-JOGGER-HONG-M', 'BC-52771318', 29, 349000, 209400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, 3, 'DOBO-JOGGER-HONG-L', 'BC-56876128', 36, 349000, 209400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1280, 4, 'DOBO-JOGGER-HONG-XL', 'BC-63919591', 17, 349000, 209400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-VI-DA-NAU') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2433)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2433, 'SP-VI-DA-NAU', N'Ví Da Bò Gập Đôi Nâu', 'vi-da-nau', N'Da bò thật', N'Gập đôi', N'Ví da bò nâu gập đôi, nhiều ngăn thẻ, càng dùng càng bóng đẹp.', 459000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/vi-da-nau.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 1275, 'VI-DA-NAU-NAU-FREE', 'BC-23962389', 22, 459000, 275400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-VI-DA-GAP') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2433)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2433, 'SP-VI-DA-GAP', N'Ví Da Nam Dáng Ngang', 'vi-da-gap-doi', N'Da bò thật', N'Gập đôi', N'Ví nam dáng ngang mỏng gọn, đường may tay chắc chắn.', 399000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/vi-da-gap-doi.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1277, 1275, 'VI-DA-GAP-NAU-FREE', 'BC-85397184', 22, 399000, 239400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1275, 'VI-DA-GAP-DEN-FREE', 'BC-73669187', 29, 399000, 239400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-VONGTAY-VANGHONG') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2436)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2436, 'SP-VONGTAY-VANGHONG', N'Vòng Tay Mạ Vàng Hồng', 'vong-tay-vang-hong', N'Hợp kim mạ vàng hồng', N'Freesize', N'Vòng tay mạ vàng hồng đính đá nhỏ, sang trọng, không gây kích ứng.', 459000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/vong-tay-vang-hong.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1275, 'VONGTAY-VANGHONG-VANG-FREE', 'BC-15513747', 22, 459000, 275400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-VONGTAY-DALAPLANH') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2436)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2436, 'SP-VONGTAY-DALAPLANH', N'Vòng Tay Đính Đá Lấp Lánh', 'vong-tay-da-lap-lanh', N'Bạc 925 đính đá', N'Freesize', N'Vòng tay bạc 925 đính đá lấp lánh cho buổi tiệc.', 529000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/vong-tay-da-lap-lanh.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1278, 1275, 'VONGTAY-DALAPLANH-BAC-FREE', 'BC-81932761', 22, 529000, 317400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-DAYCHUYEN-NGOCTRAI') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2437)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2437, 'SP-DAYCHUYEN-NGOCTRAI', N'Dây Chuyền Ngọc Trai', 'day-chuyen-ngoc-trai', N'Ngọc trai nuôi', N'Dài 45cm', N'Dây chuyền ngọc trai trắng thanh lịch, khóa bạc chắc chắn.', 689000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/day-chuyen-ngoc-trai.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1275, 'DAYCHUYEN-NGOCTRAI-TRANG-FREE', 'BC-47751172', 22, 689000, 413400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-DAYCHUYEN-MATDA') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2437)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2437, 'SP-DAYCHUYEN-MATDA', N'Dây Chuyền Mặt Đá Xanh', 'day-chuyen-mat-da', N'Hợp kim mạ vàng', N'Dài 50cm', N'Dây chuyền mạ vàng mặt đá xanh cá tính.', 489000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/day-chuyen-mat-da.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1275, 'DAYCHUYEN-MATDA-VANG-FREE', 'BC-17453560', 22, 489000, 293400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-NHAN-DAHONG') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2438)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2438, 'SP-NHAN-DAHONG', N'Nhẫn Đính Đá Hồng', 'nhan-da-hong', N'Bạc 925 mạ vàng hồng', N'Ni 16-18', N'Nhẫn mạ vàng hồng đính đá hồng hình chữ nhật, viền đá nhỏ.', 590000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/nhan-da-hong.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1298, 'NHAN-DAHONG-VANG-N16', 'BC-19538503', 22, 590000, 354000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1299, 'NHAN-DAHONG-VANG-N17', 'BC-48054481', 29, 590000, 354000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1300, 'NHAN-DAHONG-VANG-N18', 'BC-37257792', 36, 590000, 354000, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-NHAN-BAC-DINHDA') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2438)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2438, 'SP-NHAN-BAC-DINHDA', N'Nhẫn Bạc Đính Đá Tròn', 'nhan-bac-dinh-da', N'Bạc 925', N'Ni 16-18', N'Nhẫn bạc 925 đính đá tròn, kiểu dáng cổ điển.', 520000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/nhan-bac-dinh-da.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1278, 1298, 'NHAN-BAC-DINHDA-BAC-N16', 'BC-97460962', 22, 520000, 312000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1278, 1299, 'NHAN-BAC-DINHDA-BAC-N17', 'BC-72130420', 29, 520000, 312000, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1278, 1300, 'NHAN-BAC-DINHDA-BAC-N18', 'BC-58984421', 36, 520000, 312000, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-MU-LUOITRAI-XAM') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2440)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2440, 'SP-MU-LUOITRAI-XAM', N'Mũ Lưỡi Trai Wash Xám', 'mu-luoi-trai-xam', N'Cotton wash', N'Freesize', N'Mũ lưỡi trai vải wash xám bụi, khóa điều chỉnh phía sau.', 189000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/mu-luoi-trai-xam.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 4, 1275, 'MU-LUOITRAI-XAM-XAM-FREE', 'BC-27355678', 22, 189000, 113400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-MU-LUOITRAI-TRANG') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2440)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2440, 'SP-MU-LUOITRAI-TRANG', N'Mũ Lưỡi Trai Trắng Basic', 'mu-luoi-trai-trang', N'Cotton', N'Freesize', N'Mũ lưỡi trai trắng basic, lưới thoáng khí phía sau.', 169000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/mu-luoi-trai-trang.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 2, 1275, 'MU-LUOITRAI-TRANG-TRANG-FREE', 'BC-39983161', 22, 169000, 101400, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1275, 'MU-LUOITRAI-TRANG-DEN-FREE', 'BC-63135001', 29, 169000, 101400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KINH-GONGTRON') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2442)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2442, 'SP-KINH-GONGTRON', N'Kính Mát Gọng Tròn Kim Loại', 'kinh-mat-gong-tron', N'Gọng kim loại, tròng polarized', N'Freesize', N'Kính mát gọng tròn kim loại, tròng phân cực chống tia UV400.', 399000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/kinh-mat-gong-tron.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1279, 1275, 'KINH-GONGTRON-VANG-FREE', 'BC-63654827', 22, 399000, 239400, 1);
END;

IF NOT EXISTS (SELECT 1 FROM san_pham WHERE ma_san_pham = 'SP-KINH-WAYFARER') AND EXISTS (SELECT 1 FROM danh_muc WHERE id = 2442)
BEGIN
    INSERT INTO san_pham (ma_danh_muc_id, ma_san_pham, ten_san_pham, duong_dan_slug, chat_lieu, form_dang, mo_ta_chi_tiet, gia_co_ban, noi_bat, kich_hoat, ngay_tao)
    VALUES (2442, 'SP-KINH-WAYFARER', N'Kính Mát Wayfarer Đen', 'kinh-mat-wayfarer', N'Gọng nhựa acetate', N'Freesize', N'Kính mát dáng wayfarer đen cổ điển, chống UV400.', 359000, 0, 1, SYSDATETIME());
    SET @sp = SCOPE_IDENTITY();
    INSERT INTO hinh_anh (ma_san_pham_id, ma_bien_the_id, duong_dan_anh, la_anh_dai_dien, thu_tu) VALUES (@sp, NULL, '/uploads/san-pham-mau/kinh-mat-wayfarer.jpg', 1, 1);
    INSERT INTO bien_the_san_pham (ma_san_pham_id, ma_mau_sac_id, ma_kich_thuoc_id, ma_sku, ma_vach_barcode, so_luong, gia_ban, gia_goc, kich_hoat) VALUES (@sp, 1, 1275, 'KINH-WAYFARER-DEN-FREE', 'BC-24177499', 22, 359000, 215400, 1);
END;

-- Xóa danh mục rác "de" (id 1) và danh mục con "333" (id 1443).
-- 2 sản phẩm thử (iPhone 16, ggggg) không có đơn hàng: xóa hẳn.
-- Sản phẩm thử "Iphone" (id 1065) đã nằm trong 3 dòng đơn hàng cũ nên KHÔNG xóa (giữ lịch sử đơn):
-- ẩn khỏi cửa hàng (kich_hoat = 0) và chuyển sang danh mục "Phụ kiện" để xóa được danh mục "de".
DECLARE @spRac TABLE (id BIGINT);
INSERT INTO @spRac SELECT id FROM san_pham WHERE ma_danh_muc_id IN (SELECT id FROM danh_muc WHERE ten_danh_muc IN (N'de', N'333') AND id IN (1, 1443))
    AND NOT EXISTS (SELECT 1 FROM chi_tiet_don_hang c JOIN bien_the_san_pham b ON b.id = c.ma_bien_the_id WHERE b.ma_san_pham_id = san_pham.id);
DELETE FROM hinh_anh WHERE ma_san_pham_id IN (SELECT id FROM @spRac) OR ma_bien_the_id IN (SELECT id FROM bien_the_san_pham WHERE ma_san_pham_id IN (SELECT id FROM @spRac));
DELETE FROM video_san_pham WHERE ma_san_pham_id IN (SELECT id FROM @spRac);
DELETE FROM san_pham_trong_combo WHERE ma_san_pham_id IN (SELECT id FROM @spRac);
DELETE FROM san_pham_yeu_thich WHERE ma_san_pham_id IN (SELECT id FROM @spRac);
DELETE FROM danh_gia_san_pham WHERE ma_san_pham_id IN (SELECT id FROM @spRac);
DELETE FROM chi_tiet_gio_hang WHERE ma_bien_the_id IN (SELECT id FROM bien_the_san_pham WHERE ma_san_pham_id IN (SELECT id FROM @spRac));
DELETE FROM bien_the_san_pham WHERE ma_san_pham_id IN (SELECT id FROM @spRac);
DELETE FROM san_pham WHERE id IN (SELECT id FROM @spRac);
UPDATE san_pham SET kich_hoat = 0, ma_danh_muc_id = (SELECT TOP 1 id FROM danh_muc WHERE duong_dan_slug = 'phu-kien')
    WHERE ma_danh_muc_id IN (1, 1443) AND EXISTS (SELECT 1 FROM danh_muc WHERE duong_dan_slug = 'phu-kien');
DELETE FROM danh_muc WHERE id = 1443 AND ten_danh_muc = N'333';
DELETE FROM danh_muc WHERE id = 1 AND ten_danh_muc = N'de';

COMMIT TRANSACTION;
