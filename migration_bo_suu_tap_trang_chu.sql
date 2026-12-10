-- =====================================================================
-- Chuẩn hóa 4 bộ sưu tập nổi bật ở trang chủ (01/12/2026)
-- - "hello" (id 1)  -> "Công Sở Thanh Lịch"
-- - "hello2" (id 2) -> "Phố Thu Cá Tính"
-- - "Bộ Sưu Tập Hè Năng Động 2027" (id 320): đổi ảnh banner
-- - Thêm mới "Nữ Tính Dịu Dàng"
-- Ảnh banner: Unsplash (giấy phép Unsplash, dùng miễn phí), lưu tại /uploads/bo-suu-tap-moi/
-- Sản phẩm được gán theo mã sản phẩm (ma_san_pham). Chạy lại nhiều lần vẫn an toàn.
-- =====================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Công Sở Thanh Lịch', duong_dan_slug = 'cong-so-thanh-lich',
       hinh_banner_url = '/uploads/bo-suu-tap-moi/cong-so-thanh-lich.jpg', kich_hoat = 1
WHERE id = 1 AND (ten_bo_suu_tap = N'hello' OR duong_dan_slug = 'cong-so-thanh-lich');

UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Phố Thu Cá Tính', duong_dan_slug = 'pho-thu-ca-tinh',
       hinh_banner_url = '/uploads/bo-suu-tap-moi/pho-thu-ca-tinh.jpg', kich_hoat = 1
WHERE id = 2 AND (ten_bo_suu_tap = N'hello2' OR duong_dan_slug = 'pho-thu-ca-tinh');

UPDATE bo_suu_tap SET hinh_banner_url = '/uploads/bo-suu-tap-moi/he-nang-dong-2027.jpg', kich_hoat = 1
WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027';

IF NOT EXISTS (SELECT 1 FROM bo_suu_tap WHERE duong_dan_slug = 'nu-tinh-diu-dang')
    INSERT INTO bo_suu_tap (ten_bo_suu_tap, duong_dan_slug, hinh_banner_url, kich_hoat)
    VALUES (N'Nữ Tính Dịu Dàng', 'nu-tinh-diu-dang', '/uploads/bo-suu-tap-moi/nu-tinh-diu-dang.jpg', 1);

DECLARE @congSo BIGINT = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'cong-so-thanh-lich');
DECLARE @phoThu BIGINT = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'pho-thu-ca-tinh');
DECLARE @he     BIGINT = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'bo-suu-tap-he-nang-dong-2027');
DECLARE @nuTinh BIGINT = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'nu-tinh-diu-dang');

-- Công sở: sơ mi, quần tây, áo kiểu thanh lịch
UPDATE san_pham SET ma_bo_suu_tap_id = @congSo WHERE ma_san_pham IN
    ('SP-SOMI-OXFORD', 'SP-SOMI-CONGSO-XANH', 'SP-SOMI-DENIM', 'SP-TAY-CARO', 'SP-TAY-XANHDAM', 'SP-AOKIEU-NOCO', 'SP-KAKI-DEN-SLIM');

-- Phố thu: áo khoác, jean, áo thun đường phố, mũ lưỡi trai
UPDATE san_pham SET ma_bo_suu_tap_id = @phoThu WHERE ma_san_pham IN
    ('SP-KHOAC-DA-BIKER', 'SP-KHOAC-BOMBER', 'SP-JEAN-RACH', 'SP-JEAN-SLIM', 'SP-THUN-NAM-HOATIET', 'SP-THUN-NAM-DEN705', 'SP-MU-LUOITRAI-XAM');

-- Hè năng động: polo, áo thun, short, kính mát (giữ các món đang có trong bộ này)
UPDATE san_pham SET ma_bo_suu_tap_id = @he WHERE ma_san_pham IN
    ('SP-POLO-EXCOOL-01', 'SP-POLO-CAM-SANHO', 'SP-POLO-NAM-XANHLA', 'SP-THUN-TRANG-COTRON', 'SP-SHORT-JEAN', 'SP-SHORT-KAKI-DO', 'SP-KINH-WAYFARER', 'SP-KINH-GONGTRON');
-- Áo thun nam cotton (id 2) đang thuộc "hello": chuyển sang Hè năng động
UPDATE san_pham SET ma_bo_suu_tap_id = @he WHERE id = 2 AND ma_bo_suu_tap_id = 1 AND @congSo = 1
    AND ten_san_pham LIKE N'Áo Thun Nam Cotton%';

-- Nữ tính: áo kiểu, chân váy, đồ bộ, trang sức
UPDATE san_pham SET ma_bo_suu_tap_id = @nuTinh WHERE ma_san_pham IN
    ('SP-AOKIEU-HOANHI', 'SP-AOKIEU-TRATVAI', 'SP-CHANVAY-LUA-BE', 'SP-CHANVAY-XOE-DEN', 'SP-DOBO-JUMPSUIT', 'SP-DAYCHUYEN-NGOCTRAI', 'SP-VONGTAY-VANGHONG', 'SP-NHAN-DAHONG');

COMMIT TRANSACTION;
