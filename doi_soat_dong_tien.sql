-- SQL Server. Chỉ đọc. Dùng được với dữ liệu demo trước và sau khi chạy ứng dụng.
-- Để NULL để xem tất cả hoặc thay bằng mã đơn, ví dụ 'DH1797819444922578'.
DECLARE @MaDonHang varchar(50) = NULL;

-- Gom theo đơn trước khi nối, tránh nhân số tiền khi có nhiều dòng hàng hoặc nhiều phiếu.
WITH Hang AS (
    SELECT ma_don_hang_id AS id, SUM(thanh_tien) AS tien_luc_dat,
           SUM(CASE WHEN trang_thai_item = 'MAT_HANG' THEN thanh_tien ELSE 0 END) AS tien_mat,
           SUM(CASE WHEN trang_thai_item = 'MAT_HANG' THEN 0 ELSE so_luong END) AS sl_da_giao
    FROM dbo.chi_tiet_don_hang GROUP BY ma_don_hang_id
), GiaoDich AS (
    SELECT ma_don_hang_id AS id, COUNT(*) AS so_gd_thanh_cong, SUM(so_tien) AS thu_qua_gd
    FROM dbo.giao_dich_thanh_toan WHERE trang_thai = 'THANH_CONG' GROUP BY ma_don_hang_id
), Phieu AS (
    SELECT id, ma_don_hang_id, loai_doi_tra, trang_thai, so_tien_hoan
    FROM dbo.yeu_cau_doi_tra
    WHERE (loai_doi_tra = 'TRA_HANG_HOAN_TIEN' AND trang_thai = 'HOAN_THANH')
       OR (loai_doi_tra = 'HON_HOP' AND trang_thai IN ('DANG_GIAO_MOI', 'HOAN_THANH'))
), Hoan AS (
    SELECT ma_don_hang_id AS id, SUM(so_tien_hoan) AS da_hoan_rma
    FROM Phieu GROUP BY ma_don_hang_id
), Tra AS (
    SELECT p.ma_don_hang_id AS id, SUM(ct.so_luong_tra) AS sl_tra
    FROM Phieu p JOIN dbo.chi_tiet_san_pham_doi_tra ct ON ct.ma_yeu_cau_doi_tra_id = p.id
    WHERE p.loai_doi_tra = 'TRA_HANG_HOAN_TIEN'
       OR (ct.ma_bien_the_moi_id IS NULL AND COALESCE(ct.loai_yeu_cau_item, '') <> 'DOI_HANG')
    GROUP BY p.ma_don_hang_id
), Don AS (
    SELECT d.ma_don_hang, t.ma_trang_thai, pt.ma_phuong_thuc, d.trang_thai_thanh_toan,
           d.trang_thai_hoan_tien, d.tong_tien_hang, COALESCE(d.phi_van_chuyen,0) AS phi_da_gom_cod,
           COALESCE(d.tien_giam_gia,0) AS voucher, COALESCE(d.tien_coolcash_dung,0) AS diem,
           d.tong_thanh_toan AS gia_tri_luu, h.tien_luc_dat, COALESCE(h.tien_mat,0) AS tien_mat,
           h.sl_da_giao, COALESCE(tr.sl_tra,0) AS sl_tra, COALESCE(r.da_hoan_rma,0) AS da_hoan_rma,
           -- Cột tổng hoàn vận đơn chưa có trên bản reset cũ. Đọc tùy chọn mà không cần sửa lược đồ.
           CASE WHEN d.trang_thai_hoan_tien IS NOT NULL THEN
                TRY_CONVERT(decimal(18,2), JSON_VALUE((SELECT d.* FOR JSON PATH, WITHOUT_ARRAY_WRAPPER),
                                                     '$.tien_da_hoan_van_don')) END AS tien_da_hoan_van_don,
           g.thu_qua_gd, COALESCE(g.so_gd_thanh_cong,0) AS so_gd_thanh_cong,
           CASE WHEN d.ngay_hoan_tien IS NOT NULL OR NULLIF(d.anh_bill_hoan_tien,'') IS NOT NULL
                  OR NULLIF(d.ma_giao_dich_hoan_tien,'') IS NOT NULL THEN 1 ELSE 0 END AS co_chung_tu
    FROM dbo.don_hang d
    LEFT JOIN dbo.trang_thai_don_hang t ON t.id = d.ma_trang_thai_id
    LEFT JOIN dbo.phuong_thuc_thanh_toan pt ON pt.id = d.ma_phuong_thuc_id
    LEFT JOIN Hang h ON h.id = d.id LEFT JOIN GiaoDich g ON g.id = d.id
    LEFT JOIN Hoan r ON r.id = d.id LEFT JOIN Tra tr ON tr.id = d.id
    WHERE @MaDonHang IS NULL OR d.ma_don_hang = @MaDonHang
), Tinh AS (
    SELECT *, CASE WHEN tong_tien_hang + phi_da_gom_cod > voucher + diem
                THEN tong_tien_hang + phi_da_gom_cod - voucher - diem ELSE 0 END AS hoa_don_truoc_doi_tra,
           CASE WHEN tien_luc_dat + phi_da_gom_cod > voucher + diem
                THEN tien_luc_dat + phi_da_gom_cod - voucher - diem ELSE 0 END AS gia_tri_luc_dat
    FROM Don
), KetQua AS (
    SELECT *, hoa_don_truoc_doi_tra - da_hoan_rma AS sau_doi_tra,
           CASE WHEN ma_trang_thai IN ('DA_HUY','GIAO_THAT_BAI','HANG_THAT_LAC') OR tien_mat > 0
                THEN 1 ELSE 0 END AS co_su_co
    FROM Tinh
)
SELECT ma_don_hang, ma_trang_thai, ma_phuong_thuc, trang_thai_thanh_toan,
       tong_tien_hang, phi_da_gom_cod, voucher, diem, hoa_don_truoc_doi_tra, da_hoan_rma,
       sau_doi_tra, gia_tri_luu, gia_tri_luu - hoa_don_truoc_doi_tra AS lech_hoa_don_goc,
       thu_qua_gd, so_gd_thanh_cong, tien_mat AS tien_hang_that_lac, trang_thai_hoan_tien,
       tien_da_hoan_van_don,
       CONCAT(
          CASE WHEN tien_luc_dat IS NULL THEN N'Thiếu dòng hàng. ' END,
          CASE WHEN tien_luc_dat - tien_mat <> tong_tien_hang AND ma_trang_thai <> 'HANG_THAT_LAC'
               THEN N'Lệch tổng các dòng hàng. ' END,
          -- Từ 21/12/2026 tong_thanh_toan giữ nguyên hóa đơn gốc khi đổi/trả; đơn cũ có thể đã bị trừ sẵn phần hoàn.
          CASE WHEN gia_tri_luu <> hoa_don_truoc_doi_tra AND gia_tri_luu <> sau_doi_tra THEN N'Lệch giá trị lưu. ' END,
          CASE WHEN da_hoan_rma < 0 OR sau_doi_tra < 0 OR sl_tra > sl_da_giao
               THEN N'Hoàn quá giá trị hoặc số lượng. ' END,
          CASE WHEN ma_trang_thai = 'DA_TRA_HANG' AND sl_tra < sl_da_giao
               THEN N'Đánh dấu trả hết khi còn món giữ lại hoặc thiếu chi tiết phiếu. ' END,
          CASE WHEN COALESCE(trang_thai_thanh_toan,'') <> 'DA_THANH_TOAN'
                    AND (da_hoan_rma > 0 OR so_gd_thanh_cong > 0 OR tien_da_hoan_van_don > 0)
               THEN N'Có thu hoặc chi khi đơn chưa xác nhận thanh toán. ' END,
          CASE WHEN so_gd_thanh_cong > 1 THEN N'Nhiều giao dịch thu thành công. ' END,
          CASE WHEN thu_qua_gd <> CASE WHEN ma_phuong_thuc = 'COD' THEN hoa_don_truoc_doi_tra ELSE gia_tri_luc_dat END
               THEN N'Số tiền giao dịch khác số phải thu. ' END,
          CASE WHEN trang_thai_hoan_tien = 'CHO_HOAN_TIEN' AND (co_su_co = 0 OR co_chung_tu = 1
                    OR COALESCE(trang_thai_thanh_toan,'') <> 'DA_THANH_TOAN')
               THEN N'Kiểm tra cờ chờ hoàn vận đơn. ' END,
          CASE WHEN trang_thai_hoan_tien = 'DA_HOAN_TIEN' AND tien_da_hoan_van_don IS NULL
               THEN N'Đơn cũ cần đối chiếu biên lai vận đơn. ' END,
          CASE WHEN COALESCE(tien_da_hoan_van_don,0) + da_hoan_rma > gia_tri_luc_dat
               THEN N'Tổng hoàn vượt tiền đơn. ' END
       ) AS can_kiem_tra
FROM KetQua
ORDER BY ma_don_hang DESC;

-- Các khoản hoàn theo phiếu. Một phiếu hỗn hợp chuyển sang trả hàng có thể có hai biên lai.
-- so_tien_hoan là tổng của cả phiếu sau lần chi cuối, không cộng thêm biên lai lần đầu.
SELECT d.ma_don_hang, r.ma_yeu_cau_rma, r.loai_doi_tra, r.trang_thai, r.so_tien_hoan AS gia_tri_phieu,
       CASE WHEN (r.loai_doi_tra = 'TRA_HANG_HOAN_TIEN' AND r.trang_thai = 'HOAN_THANH')
              OR (r.loai_doi_tra = 'HON_HOP' AND r.trang_thai IN ('DANG_GIAO_MOI','HOAN_THANH'))
            THEN COALESCE(r.so_tien_hoan,0) ELSE 0 END AS da_chi,
       CASE WHEN NULLIF(r.hinh_anh_bill,'') IS NULL THEN 0 ELSE 1 END AS co_bien_lai
FROM dbo.yeu_cau_doi_tra r JOIN dbo.don_hang d ON d.id = r.ma_don_hang_id
WHERE @MaDonHang IS NULL OR d.ma_don_hang = @MaDonHang
ORDER BY d.ma_don_hang, r.id;

-- Mã tham chiếu xuất hiện nhiều lần ở giao dịch thành công cần đối chiếu với sao kê.
WITH Thu AS (
    SELECT ma_don_hang_id, ma_giao_dich_cong, so_tien, ngay_tao,
           COUNT(*) OVER (PARTITION BY ma_giao_dich_cong) AS so_lan
    FROM dbo.giao_dich_thanh_toan WHERE trang_thai = 'THANH_CONG'
)
SELECT d.ma_don_hang, g.ngay_tao, g.ma_giao_dich_cong, g.so_tien, g.so_lan
FROM Thu g JOIN dbo.don_hang d ON d.id = g.ma_don_hang_id
WHERE (@MaDonHang IS NULL AND g.so_lan > 1 AND NULLIF(g.ma_giao_dich_cong,'') IS NOT NULL)
   OR d.ma_don_hang = @MaDonHang
ORDER BY d.ma_don_hang, g.ngay_tao;
