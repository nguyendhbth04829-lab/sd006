-- =====================================================================================
-- DỮ LIỆU DEMO TRANG CHỦ / CỬA HÀNG (chạy sau migration_replace_catalog_tokyolife.sql)
--  1. Cột san_pham.gioi_tinh (NAM / NU / UNISEX) + bo_suu_tap.thu_tu_hien_thi, phân loại 107 SP
--  2. 4 bộ sưu tập mới (banner tĩnh /images/bo-suu-tap/*.webp), bỏ 3 bộ cũ
--  3. Ngày tạo SP xen kẽ theo nhóm (mục Mới về không dồn một loại)
--  4. 8 khách hàng demo + 25 đơn ONLINE hoàn thành trong 30 ngày (đồ thu đông bán chạy)
--  5. Đánh giá 4-5 sao gắn chi_tiet_don_hang đã mua + lượt yêu thích
--  6. Combo 449/185, Flash Sale 314, banner 28/60, tác giả blog, mô tả mâu thuẫn chất liệu
-- Chạy lại nhiều lần không nhân đôi dữ liệu (IF NOT EXISTS / UPDATE theo mã).
-- =====================================================================================
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

-- 1. Cột mới
IF COL_LENGTH('san_pham', 'gioi_tinh') IS NULL
    ALTER TABLE san_pham ADD gioi_tinh VARCHAR(16) NOT NULL CONSTRAINT DF_san_pham_gioi_tinh DEFAULT 'UNISEX';
GO
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_san_pham_gioi_tinh')
    ALTER TABLE san_pham ADD CONSTRAINT CK_san_pham_gioi_tinh CHECK (gioi_tinh IN ('NAM', 'NU', 'UNISEX'));
GO
IF COL_LENGTH('bo_suu_tap', 'thu_tu_hien_thi') IS NULL
    ALTER TABLE bo_suu_tap ADD thu_tu_hien_thi INT NULL;
GO

UPDATE san_pham SET gioi_tinh = 'NAM' WHERE ma_san_pham IN ('SP-TL-001', 'SP-TL-002', 'SP-TL-007', 'SP-TL-008', 'SP-TL-009', 'SP-TL-010', 'SP-TL-011', 'SP-TL-012', 'SP-TL-013', 'SP-TL-014', 'SP-TL-015', 'SP-TL-016', 'SP-TL-017', 'SP-TL-018', 'SP-TL-019', 'SP-TL-020', 'SP-TL-021', 'SP-TL-022', 'SP-TL-030', 'SP-TL-031', 'SP-TL-032', 'SP-TL-033', 'SP-TL-034', 'SP-TL-035', 'SP-TL-036', 'SP-TL-037', 'SP-TL-038', 'SP-TL-052', 'SP-TL-056', 'SP-TL-058', 'SP-TL-059', 'SP-TL-061', 'SP-TL-062', 'SP-TL-072', 'SP-TL-073', 'SP-TL-074', 'SP-TL-075', 'SP-TL-076', 'SP-TL-077', 'SP-TL-084', 'SP-TL-085', 'SP-TL-086', 'SP-TL-089', 'SP-TL-090', 'SP-TL-095', 'SP-TL-096', 'SP-TL-097', 'SP-TL-098', 'SP-TL-099', 'SP-TL-100', 'SP-TL-101', 'SP-TL-102', 'SP-TL-103', 'SP-TL-104', 'SP-TL-105', 'SP-TL-106') AND gioi_tinh <> 'NAM';
UPDATE san_pham SET gioi_tinh = 'NU' WHERE ma_san_pham IN ('SP-TL-003', 'SP-TL-004', 'SP-TL-005', 'SP-TL-006', 'SP-TL-023', 'SP-TL-024', 'SP-TL-025', 'SP-TL-026', 'SP-TL-027', 'SP-TL-028', 'SP-TL-029', 'SP-TL-039', 'SP-TL-040', 'SP-TL-041', 'SP-TL-042', 'SP-TL-043', 'SP-TL-044', 'SP-TL-045', 'SP-TL-046', 'SP-TL-047', 'SP-TL-048', 'SP-TL-049', 'SP-TL-050', 'SP-TL-051', 'SP-TL-053', 'SP-TL-060', 'SP-TL-063', 'SP-TL-064', 'SP-TL-065', 'SP-TL-069', 'SP-TL-070', 'SP-TL-071', 'SP-TL-079', 'SP-TL-080', 'SP-TL-087', 'SP-TL-088', 'SP-TL-092', 'SP-TL-093', 'SP-TL-094') AND gioi_tinh <> 'NU';
UPDATE san_pham SET gioi_tinh = 'UNISEX' WHERE ma_san_pham IN ('SP-TL-054', 'SP-TL-055', 'SP-TL-057', 'SP-TL-066', 'SP-TL-067', 'SP-TL-068', 'SP-TL-078', 'SP-TL-081', 'SP-TL-082', 'SP-TL-083', 'SP-TL-091', 'SP-TL-107') AND gioi_tinh <> 'UNISEX';
GO

-- 2. Bộ sưu tập: gỡ SP khỏi bộ cũ, xoá bộ cũ, tạo/cập nhật 4 bộ mới
UPDATE san_pham SET ma_bo_suu_tap_id = NULL
WHERE ma_bo_suu_tap_id IN (SELECT id FROM bo_suu_tap WHERE duong_dan_slug NOT IN ('thu-dong-am-ap-2026', 'cong-so-thanh-lich', 'nang-dong-moi-ngay', 'phong-cach-nu-hien-dai'));
DELETE FROM bo_suu_tap WHERE duong_dan_slug NOT IN ('thu-dong-am-ap-2026', 'cong-so-thanh-lich', 'nang-dong-moi-ngay', 'phong-cach-nu-hien-dai');
IF NOT EXISTS (SELECT 1 FROM bo_suu_tap WHERE duong_dan_slug = 'thu-dong-am-ap-2026')
    INSERT INTO bo_suu_tap (ten_bo_suu_tap, duong_dan_slug, hinh_banner_url, kich_hoat, thu_tu_hien_thi)
    VALUES (N'Thu Đông Ấm Áp 2026', 'thu-dong-am-ap-2026', '/images/bo-suu-tap/thu-dong-am-ap-2026.webp', 1, 1);
UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Thu Đông Ấm Áp 2026', hinh_banner_url = '/images/bo-suu-tap/thu-dong-am-ap-2026.webp', kich_hoat = 1, thu_tu_hien_thi = 1
WHERE duong_dan_slug = 'thu-dong-am-ap-2026';
UPDATE san_pham SET ma_bo_suu_tap_id = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'thu-dong-am-ap-2026')
WHERE ma_san_pham IN ('SP-TL-018', 'SP-TL-019', 'SP-TL-020', 'SP-TL-021', 'SP-TL-022', 'SP-TL-054', 'SP-TL-055', 'SP-TL-056', 'SP-TL-057', 'SP-TL-058', 'SP-TL-059', 'SP-TL-001', 'SP-TL-002', 'SP-TL-107');
IF NOT EXISTS (SELECT 1 FROM bo_suu_tap WHERE duong_dan_slug = 'cong-so-thanh-lich')
    INSERT INTO bo_suu_tap (ten_bo_suu_tap, duong_dan_slug, hinh_banner_url, kich_hoat, thu_tu_hien_thi)
    VALUES (N'Công Sở Thanh Lịch', 'cong-so-thanh-lich', '/images/bo-suu-tap/cong-so-thanh-lich.webp', 1, 2);
UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Công Sở Thanh Lịch', hinh_banner_url = '/images/bo-suu-tap/cong-so-thanh-lich.webp', kich_hoat = 1, thu_tu_hien_thi = 2
WHERE duong_dan_slug = 'cong-so-thanh-lich';
UPDATE san_pham SET ma_bo_suu_tap_id = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'cong-so-thanh-lich')
WHERE ma_san_pham IN ('SP-TL-013', 'SP-TL-014', 'SP-TL-015', 'SP-TL-016', 'SP-TL-017', 'SP-TL-031', 'SP-TL-032', 'SP-TL-008', 'SP-TL-010', 'SP-TL-030', 'SP-TL-100', 'SP-TL-075', 'SP-TL-076', 'SP-TL-072');
IF NOT EXISTS (SELECT 1 FROM bo_suu_tap WHERE duong_dan_slug = 'nang-dong-moi-ngay')
    INSERT INTO bo_suu_tap (ten_bo_suu_tap, duong_dan_slug, hinh_banner_url, kich_hoat, thu_tu_hien_thi)
    VALUES (N'Năng Động Mỗi Ngày', 'nang-dong-moi-ngay', '/images/bo-suu-tap/nang-dong-moi-ngay.webp', 1, 3);
UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Năng Động Mỗi Ngày', hinh_banner_url = '/images/bo-suu-tap/nang-dong-moi-ngay.webp', kich_hoat = 1, thu_tu_hien_thi = 3
WHERE duong_dan_slug = 'nang-dong-moi-ngay';
UPDATE san_pham SET ma_bo_suu_tap_id = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'nang-dong-moi-ngay')
WHERE ma_san_pham IN ('SP-TL-007', 'SP-TL-033', 'SP-TL-034', 'SP-TL-036', 'SP-TL-061', 'SP-TL-062', 'SP-TL-105', 'SP-TL-106', 'SP-TL-084', 'SP-TL-085', 'SP-TL-086', 'SP-TL-103', 'SP-TL-067', 'SP-TL-081');
IF NOT EXISTS (SELECT 1 FROM bo_suu_tap WHERE duong_dan_slug = 'phong-cach-nu-hien-dai')
    INSERT INTO bo_suu_tap (ten_bo_suu_tap, duong_dan_slug, hinh_banner_url, kich_hoat, thu_tu_hien_thi)
    VALUES (N'Phong Cách Nữ Hiện Đại', 'phong-cach-nu-hien-dai', '/images/bo-suu-tap/phong-cach-nu-hien-dai.webp', 1, 4);
UPDATE bo_suu_tap SET ten_bo_suu_tap = N'Phong Cách Nữ Hiện Đại', hinh_banner_url = '/images/bo-suu-tap/phong-cach-nu-hien-dai.webp', kich_hoat = 1, thu_tu_hien_thi = 4
WHERE duong_dan_slug = 'phong-cach-nu-hien-dai';
UPDATE san_pham SET ma_bo_suu_tap_id = (SELECT id FROM bo_suu_tap WHERE duong_dan_slug = 'phong-cach-nu-hien-dai')
WHERE ma_san_pham IN ('SP-TL-005', 'SP-TL-024', 'SP-TL-039', 'SP-TL-040', 'SP-TL-041', 'SP-TL-042', 'SP-TL-043', 'SP-TL-046', 'SP-TL-048', 'SP-TL-050', 'SP-TL-069', 'SP-TL-070', 'SP-TL-092', 'SP-TL-004');
GO

-- 3. Ngày tạo xen kẽ theo nhóm sản phẩm (mỗi 6 giờ một SP, mới nhất trước)
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -2, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-018';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -8, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-039';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -14, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-003';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -20, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-023';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -26, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-054';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -32, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-044';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -38, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-007';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -44, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-027';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -50, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-057';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -56, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-050';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -62, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-013';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -68, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-031';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -74, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-084';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -80, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-069';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -86, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-033';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -92, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-060';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -98, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-049';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -104, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-051';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -110, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-066';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -116, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-092';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -122, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-063';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -128, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-079';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -134, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-081';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -140, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-075';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -146, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-072';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -152, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-087';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -158, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-089';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -164, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-019';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -170, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-040';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -176, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-001';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -182, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-095';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -188, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-055';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -194, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-045';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -200, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-008';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -206, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-030';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -212, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-058';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -218, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-014';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -224, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-032';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -230, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-085';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -236, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-070';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -242, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-034';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -248, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-061';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -254, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-052';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -260, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-067';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -266, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-093';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -272, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-064';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -278, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-078';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -284, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-082';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -290, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-076';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -296, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-073';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -302, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-088';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -308, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-090';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -314, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-020';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -320, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-041';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -326, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-004';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -332, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-024';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -338, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-056';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -344, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-046';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -350, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-009';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -356, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-028';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -362, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-059';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -368, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-015';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -374, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-086';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -380, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-071';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -386, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-035';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -392, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-062';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -398, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-053';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -404, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-068';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -410, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-094';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -416, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-065';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -422, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-080';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -428, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-083';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -434, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-077';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -440, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-074';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -446, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-091';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -452, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-021';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -458, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-042';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -464, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-002';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -470, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-096';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -476, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-047';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -482, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-010';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -488, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-099';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -494, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-016';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -500, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-036';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -506, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-105';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -512, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-107';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -518, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-022';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -524, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-043';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -530, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-005';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -536, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-025';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -542, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-048';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -548, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-011';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -554, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-029';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -560, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-017';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -566, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-037';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -572, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-106';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -578, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-102';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -584, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-097';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -590, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-012';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -596, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-100';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -602, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-038';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -608, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-006';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -614, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-026';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -620, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-101';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -626, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-103';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -632, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-098';
UPDATE san_pham SET ngay_tao = DATEADD(HOUR, -638, CAST(CAST(GETDATE() AS DATE) AS DATETIME2)) WHERE ma_san_pham = 'SP-TL-104';
GO

-- 4. Khách hàng demo (không có mật khẩu, chỉ dùng làm người mua / người đánh giá)
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-01', N'Nguyễn Thu Hà', '0912345601', 'thuha.nguyen@demo.simplain.vn', NULL, NULL, N'Nữ', '1992-01-10', 1, DATEADD(DAY, -60, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-02', N'Trần Minh Quân', '0912345602', 'minhquan.tran@demo.simplain.vn', NULL, NULL, N'Nam', '1993-02-11', 1, DATEADD(DAY, -63, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-03', N'Lê Hoàng Phúc', '0912345603', 'hoangphuc.le@demo.simplain.vn', NULL, NULL, N'Nam', '1994-03-12', 1, DATEADD(DAY, -66, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-04', N'Phạm Ngọc Anh', '0912345604', 'ngocanh.pham@demo.simplain.vn', NULL, NULL, N'Nữ', '1995-04-13', 1, DATEADD(DAY, -69, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-05', N'Vũ Đức Thắng', '0912345605', 'ducthang.vu@demo.simplain.vn', NULL, NULL, N'Nam', '1996-05-14', 1, DATEADD(DAY, -72, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-06', N'Đỗ Thảo Linh', '0912345606', 'thaolinh.do@demo.simplain.vn', NULL, NULL, N'Nữ', '1997-06-15', 1, DATEADD(DAY, -75, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-07', N'Hoàng Gia Bảo', '0912345607', 'giabao.hoang@demo.simplain.vn', NULL, NULL, N'Nam', '1998-07-16', 1, DATEADD(DAY, -78, GETDATE()));
IF NOT EXISTS (SELECT 1 FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08')
    INSERT INTO khach_hang (ma_khach_hang, ho_ten, so_dien_thoai, email, mat_khau_hash, anh_dai_dien, gioi_tinh, ngay_sinh, trang_thai, ngay_tao)
    VALUES ('KH-DEMO-08', N'Bùi Khánh Vy', '0912345608', 'khanhvy.bui@demo.simplain.vn', NULL, NULL, N'Nữ', '1999-08-17', 1, DATEADD(DAY, -81, GETDATE()));
GO

-- 5. 25 đơn ONLINE hoàn thành trong 30 ngày qua
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1001')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1086, CAST(DATEADD(DAY, -29, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1001', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 5891000, 0, 0, 0, 5891000,
        N'Nguyễn Thu Hà', '0912345601', N'Số 18 Ngõ 52 Tô Ngọc Vân, Phường Quảng An, Quận Tây Hồ, Hà Nội', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200000', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nữ ôm sát', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-XNH-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-XDG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 1, 1499000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-BE-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác hoodie nỉ thời trang bốn mùa', bt.ma_sku, 499000, 3, 1497000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-054-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-TRG-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1001', 'COD-TL1001', 5891000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1002')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 704, CAST(DATEADD(DAY, -28, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1002', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4941000, 0, 0, 0, 4941000,
        N'Trần Minh Quân', '0912345602', N'27 Nguyễn Chí Thanh, Phường Láng Thượng, Quận Đống Đa, Hà Nội', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200173', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-XDG-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans Cargo Nữ Dáng Suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-024-XDG-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-REU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 3, 1047000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-BE-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-DEN-31';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1002', 'VNPAY-TL1002', 4941000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1003')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1120, CAST(DATEADD(DAY, -27, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1003', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 6321000, 0, 0, 0, 6321000,
        N'Lê Hoàng Phúc', '0912345603', N'112 Võ Văn Tần, Phường 6, Quận 3, TP. Hồ Chí Minh', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200346', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần âu công sở nam', bt.ma_sku, 649000, 1, 649000, 389000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-031-DEN-29';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 3, 2397000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-NVY-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 3, 1347000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-REU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 2, 980000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-NVY-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1003', 'MOMO-TL1003', 6321000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1004')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 541, CAST(DATEADD(DAY, -26, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1004', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4892000, 0, 0, 0, 4892000,
        N'Phạm Ngọc Anh', '0912345604', N'45 Nguyễn Văn Linh, Phường Nam Dương, Quận Hải Châu, Đà Nẵng', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200519', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nữ ôm sát', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-XNH-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam chất liệu cotton thoáng mát', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-103-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 1, 799000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 3, 2397000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-XDG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam', bt.ma_sku, 449000, 1, 449000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-056-NAU-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-TRG-L';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1004', 'COD-TL1004', 4892000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1005')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 930, CAST(DATEADD(DAY, -25, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1005', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 5141000, 0, 0, 0, 5141000,
        N'Vũ Đức Thắng', '0912345605', N'9 Lạch Tray, Phường Lạch Tray, Quận Ngô Quyền, Hải Phòng', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200692', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam phom dáng Regular fit', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-VNG-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần âu công sở nam', bt.ma_sku, 649000, 1, 649000, 389000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-031-DEN-29';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam vải Denim', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-097-XDG-31';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 3, 2397000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-XAM-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-NAU-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-NAU-XL';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1005', 'VNPAY-TL1005', 5141000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1006')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1159, CAST(DATEADD(DAY, -24, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1006', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3244000, 0, 0, 0, 3244000,
        N'Đỗ Thảo Linh', '0912345606', N'76 Trần Hưng Đạo, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8200865', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nữ ôm sát', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans Cargo Nữ Dáng Suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-024-XDG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam vải Denim', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-097-DEN-30';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-XDG-30';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1006', 'MOMO-TL1006', 3244000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1007')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 758, CAST(DATEADD(DAY, -23, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1007', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4241000, 0, 0, 0, 4241000,
        N'Hoàng Gia Bảo', '0912345607', N'30 Hùng Vương, Phường Vĩnh Ninh, TP. Huế, Thừa Thiên Huế', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201038', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans Cargo Nữ Dáng Suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-024-XDG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-042-BE-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác hoodie nỉ thời trang bốn mùa', bt.ma_sku, 499000, 2, 998000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-054-NAU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 3, 1197000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt chui đầu nam', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-059-XAM-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1007', 'COD-TL1007', 4241000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1008')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1092, CAST(DATEADD(DAY, -22, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1008', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 5590000, 0, 0, 0, 5590000,
        N'Bùi Khánh Vy', '0912345608', N'201 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201211', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo len nữ dệt kim, thiết kế tay phồng', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-045-XAM-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-019-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác hoodie nỉ thời trang bốn mùa', bt.ma_sku, 499000, 3, 1497000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-054-XAM-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-DEN-31';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1008', 'VNPAY-TL1008', 5590000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1009')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 986, CAST(DATEADD(DAY, -21, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1009', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4443000, 0, 0, 0, 4443000,
        N'Nguyễn Thu Hà', '0912345601', N'Số 18 Ngõ 52 Tô Ngọc Vân, Phường Quảng An, Quận Tây Hồ, Hà Nội', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201384', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam thanh lịch', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-013-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-042-BE-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 1, 1499000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 1, 799000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-REU-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt chui đầu nam', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-059-NVY-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1009', 'MOMO-TL1009', 4443000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1010')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1180, CAST(DATEADD(DAY, -20, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1010', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3134000, 0, 0, 0, 3134000,
        N'Trần Minh Quân', '0912345602', N'27 Nguyễn Chí Thanh, Phường Láng Thượng, Quận Đống Đa, Hà Nội', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201557', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-XNH-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Sơ mi nam hạn chế nhăn', bt.ma_sku, 549000, 1, 549000, 329000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-014-XNH-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nữ ôm sát', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-XNH-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 1, 449000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-TIM-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 1, 490000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-DEN-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1010', 'COD-TL1010', 3134000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1011')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1138, CAST(DATEADD(DAY, -19, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1011', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4234000, 0, 0, 0, 4234000,
        N'Lê Hoàng Phúc', '0912345603', N'112 Võ Văn Tần, Phường 6, Quận 3, TP. Hồ Chí Minh', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201730', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Sơ mi nam hạn chế nhăn', bt.ma_sku, 549000, 1, 549000, 329000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-014-XNH-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-XDG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-042-BE-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 1, 1499000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-BE-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 1, 490000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-DEN-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1011', 'VNPAY-TL1011', 4234000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1012')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1049, CAST(DATEADD(DAY, -18, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1012', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 5563000, 0, 0, 0, 5563000,
        N'Phạm Ngọc Anh', '0912345604', N'45 Nguyễn Văn Linh, Phường Nam Dương, Quận Hải Châu, Đà Nẵng', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8201903', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Đầm nữ suông cotton có túi 2 bên', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-050-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam vải Denim', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-097-DEN-29';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 3, 2397000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-NVY-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-XDG-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 3, 1470000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-DEN-2XL';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1012', 'MOMO-TL1012', 5563000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1013')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 672, CAST(DATEADD(DAY, -17, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1013', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4091000, 0, 0, 0, 4091000,
        N'Vũ Đức Thắng', '0912345605', N'9 Lạch Tray, Phường Lạch Tray, Quận Ngô Quyền, Hải Phòng', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202076', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Sơ mi nam hạn chế nhăn', bt.ma_sku, 549000, 1, 549000, 329000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-014-TRG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nữ ôm sát', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-023-XDG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo len nữ dệt kim, thiết kế tay phồng', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-045-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 2, 898000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-XAM-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 3, 1197000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-DEN-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt chui đầu nam', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-059-XAM-2XL';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1013', 'COD-TL1013', 4091000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1014')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 741, CAST(DATEADD(DAY, -16, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1014', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3841000, 0, 0, 0, 3841000,
        N'Đỗ Thảo Linh', '0912345606', N'76 Trần Hưng Đạo, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202249', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-NVY-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần âu công sở nam', bt.ma_sku, 649000, 1, 649000, 389000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-031-DEN-31';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-042-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo len nữ dệt kim, thiết kế tay phồng', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-045-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-BE-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt chui đầu nam', bt.ma_sku, 349000, 3, 1047000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-059-XAM-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1014', 'VNPAY-TL1014', 3841000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1015')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1011, CAST(DATEADD(DAY, -15, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1015', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3492000, 0, 0, 0, 3492000,
        N'Hoàng Gia Bảo', '0912345607', N'30 Hùng Vương, Phường Vĩnh Ninh, TP. Huế, Thừa Thiên Huế', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202422', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam phom dáng Regular fit', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-XNH-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Sơ mi nam hạn chế nhăn', bt.ma_sku, 549000, 1, 549000, 329000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-014-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-XDG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam vải Denim', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-097-XDG-30';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-TRG-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1015', 'MOMO-TL1015', 3492000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1016')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1141, CAST(DATEADD(DAY, -14, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1016', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 7040000, 0, 0, 0, 7040000,
        N'Bùi Khánh Vy', '0912345608', N'201 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202595', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 2, 2998000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-XAM-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác hoodie nỉ thời trang bốn mùa', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-054-NAU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 3, 1047000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-NVY-L';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1016', 'COD-TL1016', 7040000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1017')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1267, CAST(DATEADD(DAY, -13, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1017', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 5389000, 0, 0, 0, 5389000,
        N'Nguyễn Thu Hà', '0912345601', N'Số 18 Ngõ 52 Tô Ngọc Vân, Phường Quảng An, Quận Tây Hồ, Hà Nội', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202768', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-XNH-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-019-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác hoodie nỉ thời trang bốn mùa', bt.ma_sku, 499000, 3, 1497000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-054-XAM-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 3, 1047000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-BE-L';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1017', 'VNPAY-TL1017', 5389000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1018')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1070, CAST(DATEADD(DAY, -12, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1018', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3193000, 0, 0, 0, 3193000,
        N'Trần Minh Quân', '0912345602', N'27 Nguyễn Chí Thanh, Phường Láng Thượng, Quận Đống Đa, Hà Nội', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8202941', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam phom dáng Regular fit', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-XNH-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần âu công sở nam', bt.ma_sku, 649000, 1, 649000, 389000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-031-DEN-29';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam chất liệu cotton thoáng mát', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-103-TRG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 1, 799000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt nam gấu bo chun, họa tiết chữ thêu trang trí', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-058-XDG-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1018', 'MOMO-TL1018', 3193000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1019')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 917, CAST(DATEADD(DAY, -11, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1019', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4182000, 0, 0, 0, 4182000,
        N'Lê Hoàng Phúc', '0912345603', N'112 Võ Văn Tần, Phường 6, Quận 3, TP. Hồ Chí Minh', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203114', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam phom dáng Regular fit', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-VNG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam vải Denim', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-097-DEN-32';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 3, 1347000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-REU-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam', bt.ma_sku, 449000, 2, 898000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-056-NAU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam dài tay Ultra Comfort cổ cao 2.5cm', bt.ma_sku, 490000, 1, 490000, 294000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-002-DEN-XL';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1019', 'COD-TL1019', 4182000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1020')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1132, CAST(DATEADD(DAY, -10, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1020', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 6742000, 0, 0, 0, 6742000,
        N'Phạm Ngọc Anh', '0912345604', N'45 Nguyễn Văn Linh, Phường Nam Dương, Quận Hải Châu, Đà Nẵng', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203287', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-NVY-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 4 mùa', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-018-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 2, 2998000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-BE-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng 2 lớp cổ cao', bt.ma_sku, 799000, 1, 799000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-021-REU-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-DEN-30';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1020', 'VNPAY-TL1020', 6742000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1021')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 874, CAST(DATEADD(DAY, -9, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1021', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4741000, 0, 0, 0, 4741000,
        N'Vũ Đức Thắng', '0912345605', N'9 Lạch Tray, Phường Lạch Tray, Quận Ngô Quyền, Hải Phòng', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203460', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-XNH-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-XDG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao', bt.ma_sku, 799000, 2, 1598000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-019-REU-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam', bt.ma_sku, 449000, 2, 898000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-056-NAU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 1, 399000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-NAU-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-XDG-30';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1021', 'MOMO-TL1021', 4741000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1022')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1264, CAST(DATEADD(DAY, -8, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1022', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 3692000, 0, 0, 0, 3692000,
        N'Đỗ Thảo Linh', '0912345606', N'76 Trần Hưng Đạo, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203633', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam phom dáng Regular fit', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-010-XNH-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy Denim chữ A trẻ trung', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-039-DEN-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Đầm nữ suông cotton có túi 2 bên', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-050-XAM-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam nữ mũ liền, chất liệu nỉ dày dặn', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-055-TRG-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans nam dáng suông', bt.ma_sku, 599000, 2, 1198000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-095-XDG-30';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1022', 'COD-TL1022', 3692000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1023')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 1061, CAST(DATEADD(DAY, -7, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1023', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 2693000, 0, 0, 0, 2693000,
        N'Hoàng Gia Bảo', '0912345607', N'30 Hùng Vương, Phường Vĩnh Ninh, TP. Huế, Thừa Thiên Huế', NULL, @t, 2, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203806', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo Polo nam viền cổ tinh tế', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-008-NVY-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-XDG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Đầm nữ suông cotton có túi 2 bên', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-050-XAM-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun nam chất liệu cotton thoáng mát', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-103-DEN-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo nỉ sweatshirt nam nữ hoạ tiết thêu chữ năng động', bt.ma_sku, 349000, 1, 349000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-057-NAU-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-NAU-M';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 2, 'TXN_DH-TL-1023', 'VNPAY-TL1023', 2693000, 'THANH_CONG', N'Thanh toán thành công qua VNPay', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1024')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 545, CAST(DATEADD(DAY, -6, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1024', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 4642000, 0, 0, 0, 4642000,
        N'Bùi Khánh Vy', '0912345608', N'201 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', NULL, @t, 3, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8203979', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Quần Jeans Cargo Nữ Dáng Suông', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-024-XNH-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Chân váy xếp ly, có túi hộp thời trang công sở, đi dạo', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-042-DEN-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác đại hàn nam siêu dày ấm áp (có phiên bản cho nữ)', bt.ma_sku, 1499000, 1, 1499000, 899000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-020-BE-M';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 2, 898000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-TIM-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam', bt.ma_sku, 449000, 1, 449000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-056-BE-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sweatshirt chui đầu nam', bt.ma_sku, 349000, 2, 698000, 209000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-059-NVY-XL';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 3, 'TXN_DH-TL-1024', 'MOMO-TL1024', 4642000, 'THANH_CONG', N'Thanh toán thành công qua MoMo', DATEADD(MINUTE, 1, @t));
END
GO
IF NOT EXISTS (SELECT 1 FROM don_hang WHERE ma_don_hang = 'DH-TL-1025')
BEGIN
    DECLARE @dh BIGINT, @t DATETIME2 = DATEADD(MINUTE, 605, CAST(DATEADD(DAY, -5, CAST(GETDATE() AS DATE)) AS DATETIME2));
    INSERT INTO don_hang (ma_don_hang, ma_khach_hang_id, ma_trang_thai_id, tong_tien_hang, tien_giam_gia, tien_coolcash_dung, phi_van_chuyen, tong_thanh_toan,
        ten_nguoi_nhan, so_dien_thoai_nhan, dia_chi_giao_hang, ghi_chu, ngay_tao, ma_phuong_thuc_id, loai_don_hang, tien_khach_dua, tien_thua_tra_khach,
        ma_nhan_vien_id, don_vi_van_chuyen, ma_van_don, trang_thai_thanh_toan, ngay_thanh_toan, ngay_cap_nhat, ma_ca_lam_viec_id)
    VALUES ('DH-TL-1025', (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), (SELECT id FROM trang_thai_don_hang WHERE ma_trang_thai = 'HOAN_THANH'), 6089000, 0, 0, 0, 6089000,
        N'Nguyễn Thu Hà', '0912345601', N'Số 18 Ngõ 52 Tô Ngọc Vân, Phường Quảng An, Quận Tây Hồ, Hà Nội', NULL, @t, 1, 'ONLINE', 0, 0,
        NULL, N'Giao Hàng Nhanh', 'GHN8204152', 'DA_THANH_TOAN', DATEADD(DAY, 2, @t), DATEADD(DAY, 2, @t), NULL);
    SET @dh = SCOPE_IDENTITY();
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo sơ mi nam Cổ tàu dáng suông kẻ sọc', bt.ma_sku, 499000, 1, 499000, 299000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-016-TRG-S';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo len nữ dệt kim, thiết kế tay phồng', bt.ma_sku, 599000, 1, 599000, 359000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-045-HNG-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác gió nam đa năng, vải gió 2 lớp cổ cao', bt.ma_sku, 799000, 3, 2397000, 479000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-019-REU-2XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo khoác lông cừu nhân tạo nam cổ cao dáng suông', bt.ma_sku, 449000, 3, 1347000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-022-DEN-L';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo hoodie nam', bt.ma_sku, 449000, 1, 449000, 269000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-056-BE-XL';
    INSERT INTO chi_tiet_don_hang (ma_don_hang_id, ma_bien_the_id, ten_san_pham, ma_sku, don_gia, so_luong, thanh_tien, gia_goc, trang_thai_item) SELECT @dh, bt.id, N'Áo thun dài tay nam cổ tròn giữ form', bt.ma_sku, 399000, 2, 798000, 239000, 'BINH_THUONG' FROM bien_the_san_pham bt WHERE bt.ma_sku = 'SP-TL-001-TRG-S';
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 1, NULL, N'Khách hàng đặt hàng online', DATEADD(MINUTE, 0, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 2, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Chờ xác nhận] sang [Đã xác nhận]', DATEADD(MINUTE, 30, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 3, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đã xác nhận] sang [Đang giao hàng]', DATEADD(MINUTE, 240, @t));
    INSERT INTO lich_su_trang_thai_don_hang (ma_don_hang_id, ma_trang_thai_moi_id, nguoi_thuc_hien_id, ghi_chu, ngay_chuyen) VALUES (@dh, 4, (SELECT TOP 1 id FROM nhan_vien WHERE ten_dang_nhap = 'superadmin'), N'Cập nhật trạng thái từ [Đang giao hàng] sang [Đã nhận hàng]', DATEADD(MINUTE, 2880, @t));
    INSERT INTO giao_dich_thanh_toan (ma_don_hang_id, ma_phuong_thuc_id, ma_giao_dich_noi_bo, ma_giao_dich_cong, so_tien, trang_thai, du_lieu_phan_hoi, ngay_tao) VALUES (@dh, 1, 'TXN_DH-TL-1025', 'COD-TL1025', 6089000, 'THANH_CONG', N'Thanh toán thành công qua COD', DATEADD(MINUTE, 2880, @t));
END
GO
-- 6. Đánh giá 4-5 sao gắn đúng dòng chi_tiet_don_hang khách đã mua
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Vải mềm, mặc mát, form chuẩn đúng như hình. Giặt máy vài lần vẫn giữ dáng, không bai cổ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1021' AND ct.ma_sku = 'SP-TL-008-XNH-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Mua size L cho chồng cao 1m72 nặng 68kg mặc vừa đẹp. Đường may chắc chắn, sẽ mua thêm màu khác.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1010' AND ct.ma_sku = 'SP-TL-008-XNH-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Màu ngoài đẹp hơn ảnh, chất vải dày dặn mà vẫn thoáng. Giao hàng nhanh, đóng gói cẩn thận.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1020' AND ct.ma_sku = 'SP-TL-008-NVY-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Áo đẹp, mặc thoải mái. Trừ một sao vì giao chậm hơn dự kiến một ngày, còn lại rất ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1017' AND ct.ma_sku = 'SP-TL-008-XNH-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Đi làm mặc rất lịch sự, ít nhăn. Bảng size chuẩn, mình 1m68 55kg lấy M vừa khít.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1014' AND ct.ma_sku = 'SP-TL-008-NVY-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-008' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1023' AND ct.ma_sku = 'SP-TL-008-NVY-2XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-010' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Đi làm mặc rất lịch sự, ít nhăn. Bảng size chuẩn, mình 1m68 55kg lấy M vừa khít.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1015' AND ct.ma_sku = 'SP-TL-010-XNH-2XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-010' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1005' AND ct.ma_sku = 'SP-TL-010-VNG-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-010' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Lần thứ hai mua ở shop, chất lượng vẫn đều. Áo lên dáng gọn, mặc cả ngày không bí.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1018' AND ct.ma_sku = 'SP-TL-010-XNH-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-010' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Vải mềm, mặc mát, form chuẩn đúng như hình. Giặt máy vài lần vẫn giữ dáng, không bai cổ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1019' AND ct.ma_sku = 'SP-TL-010-VNG-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-010' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mua size L cho chồng cao 1m72 nặng 68kg mặc vừa đẹp. Đường may chắc chắn, sẽ mua thêm màu khác.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1022' AND ct.ma_sku = 'SP-TL-010-XNH-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1008' AND ct.ma_sku = 'SP-TL-013-XAM-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Lần thứ hai mua ở shop, chất lượng vẫn đều. Áo lên dáng gọn, mặc cả ngày không bí.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1003' AND ct.ma_sku = 'SP-TL-013-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Vải mềm, mặc mát, form chuẩn đúng như hình. Giặt máy vài lần vẫn giữ dáng, không bai cổ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1002' AND ct.ma_sku = 'SP-TL-013-XAM-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Mua size L cho chồng cao 1m72 nặng 68kg mặc vừa đẹp. Đường may chắc chắn, sẽ mua thêm màu khác.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1007' AND ct.ma_sku = 'SP-TL-013-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Màu ngoài đẹp hơn ảnh, chất vải dày dặn mà vẫn thoáng. Giao hàng nhanh, đóng gói cẩn thận.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1006' AND ct.ma_sku = 'SP-TL-013-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-013' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Áo đẹp, mặc thoải mái. Trừ một sao vì giao chậm hơn dự kiến một ngày, còn lại rất ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1009' AND ct.ma_sku = 'SP-TL-013-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-014' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 4, N'Áo đẹp, mặc thoải mái. Trừ một sao vì giao chậm hơn dự kiến một ngày, còn lại rất ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1013' AND ct.ma_sku = 'SP-TL-014-TRG-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-014' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Đi làm mặc rất lịch sự, ít nhăn. Bảng size chuẩn, mình 1m68 55kg lấy M vừa khít.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1011' AND ct.ma_sku = 'SP-TL-014-XNH-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-014' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1015' AND ct.ma_sku = 'SP-TL-014-TRG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-014' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Lần thứ hai mua ở shop, chất lượng vẫn đều. Áo lên dáng gọn, mặc cả ngày không bí.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1010' AND ct.ma_sku = 'SP-TL-014-XNH-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-016' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Màu ngoài đẹp hơn ảnh, chất vải dày dặn mà vẫn thoáng. Giao hàng nhanh, đóng gói cẩn thận.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1023' AND ct.ma_sku = 'SP-TL-016-XDG-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-016' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Áo đẹp, mặc thoải mái. Trừ một sao vì giao chậm hơn dự kiến một ngày, còn lại rất ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1025' AND ct.ma_sku = 'SP-TL-016-TRG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-016' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Đi làm mặc rất lịch sự, ít nhăn. Bảng size chuẩn, mình 1m68 55kg lấy M vừa khít.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1002' AND ct.ma_sku = 'SP-TL-016-XDG-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-016' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1011' AND ct.ma_sku = 'SP-TL-016-XDG-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-016' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Lần thứ hai mua ở shop, chất lượng vẫn đều. Áo lên dáng gọn, mặc cả ngày không bí.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1022' AND ct.ma_sku = 'SP-TL-016-TRG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-031' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Mặc đi làm hay đi chơi đều hợp. Chất vải đứng form, ít nhăn, rất đáng tiền.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1003' AND ct.ma_sku = 'SP-TL-031-DEN-29';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-031' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Đặt thử một chiếc, mặc thích quá nên đặt thêm màu thứ hai. Shop tư vấn size nhiệt tình.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1014' AND ct.ma_sku = 'SP-TL-031-DEN-31';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-031' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 4, N'Quần đẹp, giao nhanh. Mong shop có thêm size cho người cao trên 1m80.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1005' AND ct.ma_sku = 'SP-TL-031-DEN-29';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-031' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Quần lên dáng đẹp, vải dày vừa phải, co giãn nhẹ nên ngồi cả ngày vẫn thoải mái.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1018' AND ct.ma_sku = 'SP-TL-031-DEN-29';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-023' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mặc đi làm hay đi chơi đều hợp. Chất vải đứng form, ít nhăn, rất đáng tiền.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1006' AND ct.ma_sku = 'SP-TL-023-DEN-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-023' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 5, N'Đặt thử một chiếc, mặc thích quá nên đặt thêm màu thứ hai. Shop tư vấn size nhiệt tình.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1001' AND ct.ma_sku = 'SP-TL-023-XNH-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-023' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 4, N'Quần đẹp, giao nhanh. Mong shop có thêm size cho người cao trên 1m80.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1013' AND ct.ma_sku = 'SP-TL-023-XDG-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-023' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Quần lên dáng đẹp, vải dày vừa phải, co giãn nhẹ nên ngồi cả ngày vẫn thoải mái.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1010' AND ct.ma_sku = 'SP-TL-023-XNH-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-023' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Size chuẩn theo bảng, eo vừa, độ dài đẹp không cần sửa. Màu vải không phai sau khi giặt.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1004' AND ct.ma_sku = 'SP-TL-023-XNH-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-024' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 5, N'Quần lên dáng đẹp, vải dày vừa phải, co giãn nhẹ nên ngồi cả ngày vẫn thoải mái.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1024' AND ct.ma_sku = 'SP-TL-024-XNH-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-024' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Size chuẩn theo bảng, eo vừa, độ dài đẹp không cần sửa. Màu vải không phai sau khi giặt.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1002' AND ct.ma_sku = 'SP-TL-024-XDG-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-024' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 4, N'Quần đẹp, đường may kỹ. Ống hơi rộng hơn mình nghĩ một chút nhưng mặc lên vẫn gọn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1006' AND ct.ma_sku = 'SP-TL-024-XDG-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-024' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Mặc đi làm hay đi chơi đều hợp. Chất vải đứng form, ít nhăn, rất đáng tiền.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1007' AND ct.ma_sku = 'SP-TL-024-XDG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 4, N'Váy đẹp như hình, vải hơi dày nên mặc trưa nắng hơi nóng, còn lại ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1016' AND ct.ma_sku = 'SP-TL-039-DEN-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mình 1m58 48kg mặc size S vừa đẹp. Màu sắc trang nhã, đường may tỉ mỉ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1022' AND ct.ma_sku = 'SP-TL-039-DEN-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Giá hợp lý mà chất lượng tốt, đóng gói cẩn thận kèm thiệp cảm ơn. Sẽ ủng hộ tiếp.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1015' AND ct.ma_sku = 'SP-TL-039-XDG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Đẹp, đúng mô tả. Túi hơi nông nhưng vẫn để vừa điện thoại.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1017' AND ct.ma_sku = 'SP-TL-039-DEN-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Váy lên dáng xinh lắm, chất vải đẹp, đứng form. Mặc đi làm được khen mấy lần.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1019' AND ct.ma_sku = 'SP-TL-039-DEN-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-039' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Cạp vừa eo, độ dài vừa phải, dễ phối với áo thun hay sơ mi. Rất hài lòng.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1021' AND ct.ma_sku = 'SP-TL-039-XDG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-042' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 4, N'Váy đẹp như hình, vải hơi dày nên mặc trưa nắng hơi nóng, còn lại ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1011' AND ct.ma_sku = 'SP-TL-042-BE-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-042' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 5, N'Mình 1m58 48kg mặc size S vừa đẹp. Màu sắc trang nhã, đường may tỉ mỉ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1009' AND ct.ma_sku = 'SP-TL-042-BE-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-042' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Giá hợp lý mà chất lượng tốt, đóng gói cẩn thận kèm thiệp cảm ơn. Sẽ ủng hộ tiếp.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1014' AND ct.ma_sku = 'SP-TL-042-DEN-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-042' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 4, N'Đẹp, đúng mô tả. Túi hơi nông nhưng vẫn để vừa điện thoại.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1007' AND ct.ma_sku = 'SP-TL-042-BE-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-042' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 5, N'Váy lên dáng xinh lắm, chất vải đẹp, đứng form. Mặc đi làm được khen mấy lần.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1024' AND ct.ma_sku = 'SP-TL-042-DEN-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-045' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Vải mềm, mặc mát, form chuẩn đúng như hình. Giặt máy vài lần vẫn giữ dáng, không bai cổ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1014' AND ct.ma_sku = 'SP-TL-045-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-045' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 5, N'Mua size L cho chồng cao 1m72 nặng 68kg mặc vừa đẹp. Đường may chắc chắn, sẽ mua thêm màu khác.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1008' AND ct.ma_sku = 'SP-TL-045-XAM-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-045' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Màu ngoài đẹp hơn ảnh, chất vải dày dặn mà vẫn thoáng. Giao hàng nhanh, đóng gói cẩn thận.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1013' AND ct.ma_sku = 'SP-TL-045-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-045' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Áo đẹp, mặc thoải mái. Trừ một sao vì giao chậm hơn dự kiến một ngày, còn lại rất ổn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1025' AND ct.ma_sku = 'SP-TL-045-HNG-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-050' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mình 1m58 48kg mặc size S vừa đẹp. Màu sắc trang nhã, đường may tỉ mỉ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1022' AND ct.ma_sku = 'SP-TL-050-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-050' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Giá hợp lý mà chất lượng tốt, đóng gói cẩn thận kèm thiệp cảm ơn. Sẽ ủng hộ tiếp.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1023' AND ct.ma_sku = 'SP-TL-050-XAM-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-050' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 4, N'Đẹp, đúng mô tả. Túi hơi nông nhưng vẫn để vừa điện thoại.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1012' AND ct.ma_sku = 'SP-TL-050-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-097' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Mặc đi làm hay đi chơi đều hợp. Chất vải đứng form, ít nhăn, rất đáng tiền.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1005' AND ct.ma_sku = 'SP-TL-097-XDG-31';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-097' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Đặt thử một chiếc, mặc thích quá nên đặt thêm màu thứ hai. Shop tư vấn size nhiệt tình.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1015' AND ct.ma_sku = 'SP-TL-097-XDG-30';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-097' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 4, N'Quần đẹp, giao nhanh. Mong shop có thêm size cho người cao trên 1m80.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1012' AND ct.ma_sku = 'SP-TL-097-DEN-29';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-097' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Quần lên dáng đẹp, vải dày vừa phải, co giãn nhẹ nên ngồi cả ngày vẫn thoải mái.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1006' AND ct.ma_sku = 'SP-TL-097-DEN-30';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-097' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Size chuẩn theo bảng, eo vừa, độ dài đẹp không cần sửa. Màu vải không phai sau khi giặt.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1019' AND ct.ma_sku = 'SP-TL-097-DEN-32';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-103' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Vải mềm, mặc mát, form chuẩn đúng như hình. Giặt máy vài lần vẫn giữ dáng, không bai cổ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1018' AND ct.ma_sku = 'SP-TL-103-TRG-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-103' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Mua size L cho chồng cao 1m72 nặng 68kg mặc vừa đẹp. Đường may chắc chắn, sẽ mua thêm màu khác.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1004' AND ct.ma_sku = 'SP-TL-103-DEN-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-103' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Màu ngoài đẹp hơn ảnh, chất vải dày dặn mà vẫn thoáng. Giao hàng nhanh, đóng gói cẩn thận.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1023' AND ct.ma_sku = 'SP-TL-103-DEN-2XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-054' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 5, N'Chất nỉ dày dặn, mềm, không xù lông sau khi giặt. Màu trung tính dễ phối đồ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1001' AND ct.ma_sku = 'SP-TL-054-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-055' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 5, N'Áo ấm mà nhẹ, mặc đi xe máy buổi tối không thấy lạnh. Khoá kéo trơn, chắc chắn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1001' AND ct.ma_sku = 'SP-TL-055-TRG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-001' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), ct.id, 4, N'Chất ổn trong tầm giá, màu đúng mô tả. Tay áo hơi dài một chút so với mình nhưng vẫn chấp nhận được.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1001' AND ct.ma_sku = 'SP-TL-001-TRG-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-058' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Mua cho cả hai vợ chồng, mặc đôi rất xinh. Giao hàng nhanh, đóng gói kỹ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1002' AND ct.ma_sku = 'SP-TL-058-BE-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-022' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Mua cho cả hai vợ chồng, mặc đôi rất xinh. Giao hàng nhanh, đóng gói kỹ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1003' AND ct.ma_sku = 'SP-TL-022-REU-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-057' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Áo ấm mà nhẹ, mặc đi xe máy buổi tối không thấy lạnh. Khoá kéo trơn, chắc chắn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1005' AND ct.ma_sku = 'SP-TL-057-NAU-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-057' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mua đúng đợt lạnh, mặc rất ấm. Form rộng vừa đủ để mặc thêm áo len bên trong.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1006' AND ct.ma_sku = 'SP-TL-057-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-059' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), ct.id, 5, N'Áo ấm mà nhẹ, mặc đi xe máy buổi tối không thấy lạnh. Khoá kéo trơn, chắc chắn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1007' AND ct.ma_sku = 'SP-TL-059-XAM-S';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-019' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 5, N'Áo ấm mà nhẹ, mặc đi xe máy buổi tối không thấy lạnh. Khoá kéo trơn, chắc chắn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1008' AND ct.ma_sku = 'SP-TL-019-DEN-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-057' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 4, N'Áo đẹp, giữ ấm tốt. Mũ hơi rộng một chút nhưng không ảnh hưởng nhiều.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1008' AND ct.ma_sku = 'SP-TL-057-XAM-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-020' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Mua đúng đợt lạnh, mặc rất ấm. Form rộng vừa đủ để mặc thêm áo len bên trong.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1011' AND ct.ma_sku = 'SP-TL-020-BE-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-058' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Áo ấm mà nhẹ, mặc đi xe máy buổi tối không thấy lạnh. Khoá kéo trơn, chắc chắn.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1012' AND ct.ma_sku = 'SP-TL-058-XDG-2XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-057' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), ct.id, 5, N'Chất nỉ dày dặn, mềm, không xù lông sau khi giặt. Màu trung tính dễ phối đồ.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1018' AND ct.ma_sku = 'SP-TL-057-DEN-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-002' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), ct.id, 5, N'Lần thứ hai mua ở shop, chất lượng vẫn đều. Áo lên dáng gọn, mặc cả ngày không bí.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1019' AND ct.ma_sku = 'SP-TL-002-DEN-XL';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-021' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Mua đúng đợt lạnh, mặc rất ấm. Form rộng vừa đủ để mặc thêm áo len bên trong.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1020' AND ct.ma_sku = 'SP-TL-021-REU-L';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-055' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), ct.id, 5, N'Mua đúng đợt lạnh, mặc rất ấm. Form rộng vừa đủ để mặc thêm áo len bên trong.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1020' AND ct.ma_sku = 'SP-TL-055-DEN-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-019' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), ct.id, 5, N'Mua đúng đợt lạnh, mặc rất ấm. Form rộng vừa đủ để mặc thêm áo len bên trong.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1021' AND ct.ma_sku = 'SP-TL-019-REU-M';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-095' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), ct.id, 5, N'Mặc đi làm hay đi chơi đều hợp. Chất vải đứng form, ít nhăn, rất đáng tiền.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1022' AND ct.ma_sku = 'SP-TL-095-XDG-30';
IF NOT EXISTS (SELECT 1 FROM danh_gia_san_pham dg JOIN san_pham sp ON sp.id = dg.ma_san_pham_id WHERE sp.ma_san_pham = 'SP-TL-020' AND dg.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'))
    INSERT INTO danh_gia_san_pham (ma_san_pham_id, ma_khach_hang_id, ma_chi_tiet_don_hang_id, so_sao, noi_dung, danh_sach_anh_json, ngay_tao)
    SELECT sp.id, (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), ct.id, 4, N'Áo đẹp, giữ ấm tốt. Mũ hơi rộng một chút nhưng không ảnh hưởng nhiều.', NULL, DATEADD(DAY, 3, d.ngay_tao)
    FROM chi_tiet_don_hang ct JOIN don_hang d ON d.id = ct.ma_don_hang_id JOIN bien_the_san_pham bt ON bt.id = ct.ma_bien_the_id JOIN san_pham sp ON sp.id = bt.ma_san_pham_id
    WHERE d.ma_don_hang = 'DH-TL-1024' AND ct.ma_sku = 'SP-TL-020-BE-M';
GO

-- 7. Lượt yêu thích
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -141, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -113, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -691, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -493, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -589, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -525, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -422, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -111, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -114, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-008' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -88, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -587, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -326, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -651, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -65, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -525, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-010' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -441, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -683, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -62, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -623, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -57, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -403, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -153, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -212, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-013' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -614, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-014' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -543, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-014' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -134, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-014' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -34, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-014' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -352, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-014' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -294, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -636, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -635, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -349, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -262, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -292, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -342, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-016' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -20, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-031' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -480, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-031' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -368, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-031' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -60, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-031' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -100, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -53, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -365, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -197, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -667, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -651, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -197, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -595, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-023' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -95, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -233, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -113, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -30, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -531, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -685, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-024' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -343, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -524, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -81, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -304, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -104, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -617, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -698, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -355, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -517, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-039' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -263, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -572, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -449, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -483, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -629, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -603, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -647, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-042' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -385, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -125, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -290, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -177, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -590, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -452, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-045' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -693, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-050' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -170, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-050' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -446, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-050' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -273, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-050' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -473, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-050' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -665, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -624, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -245, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -394, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -392, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -323, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-097' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -84, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-103' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -253, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-103' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -197, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-103' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -396, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-103' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -686, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -133, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -106, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -96, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -134, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -33, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -41, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-020' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -61, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -332, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -668, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -383, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -177, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -648, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-022' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -554, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -400, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -431, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -307, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -53, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -625, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -158, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -480, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-055' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -229, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -271, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -404, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'), sp.id, DATEADD(HOUR, -565, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-08'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'), sp.id, DATEADD(HOUR, -661, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-02'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -380, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -158, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -466, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -330, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-057' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'), sp.id, DATEADD(HOUR, -109, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-054' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-01'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -23, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-054' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'), sp.id, DATEADD(HOUR, -617, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-054' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-06'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'), sp.id, DATEADD(HOUR, -649, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-054' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-03'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'), sp.id, DATEADD(HOUR, -187, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-054' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-07'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 14), sp.id, DATEADD(HOUR, -341, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-018' AND (SELECT id FROM khach_hang WHERE id = 14) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 14));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'), sp.id, DATEADD(HOUR, -404, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-018' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-05'));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE id = 1), sp.id, DATEADD(HOUR, -233, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-018' AND (SELECT id FROM khach_hang WHERE id = 1) IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE id = 1));
INSERT INTO san_pham_yeu_thich (ma_khach_hang_id, ma_san_pham_id, ngay_them) SELECT (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'), sp.id, DATEADD(HOUR, -437, GETDATE()) FROM san_pham sp WHERE sp.ma_san_pham = 'SP-TL-018' AND (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM san_pham_yeu_thich y WHERE y.ma_san_pham_id = sp.id AND y.ma_khach_hang_id = (SELECT id FROM khach_hang WHERE ma_khach_hang = 'KH-DEMO-04'));
GO

-- 8. Combo: mã, tên, giá, số món và danh sách SP khớp nhau (3 món rẻ nhất mua lẻ: 888,000đ / 1,647,000đ)
UPDATE goi_combo SET ma_combo = 'COMBO-3AT-399K', ten_combo = N'Combo 3 Áo Thun Nam 399K', duong_dan_slug = 'combo-3-ao-thun-nam-399k',
    gia_combo = 399000, so_mon_quy_dinh = 3, kich_hoat = 1,
    mo_ta = N'Chọn 3 áo thun nam bất kỳ trong danh sách, tự do chọn màu và size, chỉ 399.000đ cho cả 3 áo.'
WHERE id = 449;
DELETE FROM san_pham_trong_combo WHERE ma_combo_id = 449;
INSERT INTO san_pham_trong_combo (ma_combo_id, ma_san_pham_id)
SELECT 449, id FROM san_pham WHERE ma_san_pham IN ('SP-TL-102', 'SP-TL-103', 'SP-TL-104', 'SP-TL-061', 'SP-TL-001') AND EXISTS (SELECT 1 FROM goi_combo WHERE id = 449);
UPDATE goi_combo SET ma_combo = 'COMBO-CS3M-1299K', ten_combo = N'Combo Công Sở 3 Món', duong_dan_slug = 'combo-cong-so-3-mon',
    gia_combo = 1299000, so_mon_quy_dinh = 3, kich_hoat = 1,
    mo_ta = N'Chọn 3 món bất kỳ gồm áo sơ mi và quần âu nam, phối sẵn cho tuần làm việc, chỉ 1.299.000đ cho cả 3 món.'
WHERE id = 185;
DELETE FROM san_pham_trong_combo WHERE ma_combo_id = 185;
INSERT INTO san_pham_trong_combo (ma_combo_id, ma_san_pham_id)
SELECT 185, id FROM san_pham WHERE ma_san_pham IN ('SP-TL-013', 'SP-TL-014', 'SP-TL-015', 'SP-TL-016', 'SP-TL-017', 'SP-TL-031', 'SP-TL-032') AND EXISTS (SELECT 1 FROM goi_combo WHERE id = 185);

-- Flash sale: tên khớp thời gian chạy thật (nhiều ngày, không phải khung 12h-14h)
UPDATE flash_sale SET tieu_de = N'Flash Sale Thu Đông Giá Sốc' WHERE id = 314;

-- Banner quảng cáo: ảnh tĩnh trong static/images, link còn tồn tại
UPDATE banner_quang_cao SET tieu_de = N'Sneaker êm chân mới về', hinh_anh_url = '/images/banner/sneaker-moi-ve.webp',
    duong_dan_dich = '/cua-hang?maDanhMucId=' + CAST((SELECT TOP 1 id FROM danh_muc WHERE duong_dan_slug = 'sneaker') AS VARCHAR(20))
WHERE id = 28;
UPDATE banner_quang_cao SET tieu_de = N'Thu Đông Ấm Áp 2026', hinh_anh_url = '/images/bo-suu-tap/thu-dong-am-ap-2026.webp',
    duong_dan_dich = '/bo-suu-tap/thu-dong-am-ap-2026'
WHERE id = 60;

-- Tác giả blog: tên tài khoản thử nghiệm -> tên ban biên tập
UPDATE nhan_vien SET ho_ten = N'Simplain Editorial'
WHERE id IN (SELECT ma_tac_gia_id FROM bai_viet_blog) AND ho_ten = N'He lo lo';
GO

-- 9. Mô tả / chất liệu không mâu thuẫn nhau
UPDATE san_pham SET mo_ta_chi_tiet = REPLACE(mo_ta_chi_tiet, N'Với chất liệu vải cotton, mang lại độ mềm mại', N'Với chất liệu Polyester pha Spandex co giãn, mang lại độ mềm mại') WHERE ma_san_pham = 'SP-TL-003';
UPDATE san_pham SET mo_ta_chi_tiet = REPLACE(mo_ta_chi_tiet, N'chất liệu Cotton thuần khiết', N'chất liệu Cotton pha Polyester') WHERE ma_san_pham = 'SP-TL-010';
UPDATE san_pham SET mo_ta_chi_tiet = REPLACE(mo_ta_chi_tiet, N'Trải nghiệm chất liệu 100% Cotton tự nhiên.', N'Trải nghiệm chất liệu 70% Cotton, 30% Polyester.') WHERE ma_san_pham = 'SP-TL-010';
UPDATE san_pham SET chat_lieu = N'100% Cotton', ma_chat_lieu_id = (SELECT TOP 1 ma_chat_lieu_id FROM san_pham WHERE ma_san_pham = 'SP-TL-039') WHERE ma_san_pham = 'SP-TL-041';
UPDATE san_pham SET mo_ta_chi_tiet = REPLACE(mo_ta_chi_tiet, N'100% Cotton phối lưới nửa sau thoáng khí.', N'Vải Polyester phối lưới nửa sau thoáng khí.') WHERE ma_san_pham = 'SP-TL-082';
UPDATE san_pham SET mo_ta_chi_tiet = REPLACE(mo_ta_chi_tiet, N'Sự kết hợp giữa Cotton và Spandex mang lại khả năng co giãn 4 chiều linh hoạt cùng', N'Chất liệu 80% Cotton, 20% Polyester mềm mại, bền form cùng') WHERE ma_san_pham = 'SP-TL-104';
UPDATE san_pham SET chat_lieu = N'100% Polyester', ma_chat_lieu_id = (SELECT TOP 1 ma_chat_lieu_id FROM san_pham WHERE ma_san_pham = 'SP-TL-105') WHERE ma_san_pham = 'SP-TL-106';
GO
PRINT N'Hoàn tất dữ liệu demo trang chủ';
