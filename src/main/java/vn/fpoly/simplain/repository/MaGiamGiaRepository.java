package vn.fpoly.simplain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.MaGiamGia;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repository truy vấn dữ liệu Chương trình Mã giảm giá / Voucher [ma_giam_gia] (US26).
 */
@Repository
public interface MaGiamGiaRepository extends JpaRepository<MaGiamGia, Long> {

    /**
     * Kiểm tra mã code đã tồn tại chưa (không phân biệt hoa thường).
     */
    boolean existsByMaCodeIgnoreCase(String maCode);

    /**
     * Kiểm tra mã code đã tồn tại trên bản ghi khác chưa (dùng khi cập nhật).
     */
    boolean existsByMaCodeIgnoreCaseAndIdNot(String maCode, Long id);

    /**
     * Tìm voucher theo mã code.
     */
    Optional<MaGiamGia> findByMaCodeIgnoreCase(String maCode);

    /**
     * Tìm kiếm và phân trang mã giảm giá dành cho Admin với các tiêu chí lọc đa chiều.
     */
    @Query("""
        SELECT m FROM MaGiamGia m
        WHERE (:tuKhoa IS NULL OR :tuKhoa = '' OR LOWER(m.maCode) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR LOWER(m.tenVoucher) LIKE LOWER(CONCAT('%', :tuKhoa, '%')))
          AND (:loaiGiamGia IS NULL OR :loaiGiamGia = '' OR m.loaiGiamGia = :loaiGiamGia)
          AND (:kichHoat IS NULL OR m.kichHoat = :kichHoat)
          AND (:giaTriDonToiThieu IS NULL OR m.giaTriDonToiThieu >= :giaTriDonToiThieu)
        ORDER BY m.id DESC
    """)
    Page<MaGiamGia> timKiemPhanTrang(
            @Param("tuKhoa") String tuKhoa,
            @Param("loaiGiamGia") String loaiGiamGia,
            @Param("kichHoat") Boolean kichHoat,
            @Param("giaTriDonToiThieu") BigDecimal giaTriDonToiThieu,
            Pageable pageable
    );

    /**
     * Tìm kiếm và phân trang mã giảm giá dành cho Admin với bộ lọc trạng thái xử lý trực tiếp trên DB (không cắt trang trên RAM).
     */
    @Query("""
        SELECT m FROM MaGiamGia m
        WHERE (:tuKhoa IS NULL OR :tuKhoa = '' OR LOWER(m.maCode) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR LOWER(m.tenVoucher) LIKE LOWER(CONCAT('%', :tuKhoa, '%')))
          AND (:loaiGiamGia IS NULL OR :loaiGiamGia = '' OR m.loaiGiamGia = :loaiGiamGia)
          AND (:giaTriDonToiThieu IS NULL OR m.giaTriDonToiThieu >= :giaTriDonToiThieu)
          AND (
              :trangThai IS NULL OR :trangThai = '' OR :trangThai = 'TAT_CA'
              OR (:trangThai = 'TAM_NGUNG' AND m.kichHoat = false)
              OR (:trangThai = 'DANG_DIEN_RA' AND m.kichHoat = true
                  AND (m.ngayBatDau IS NULL OR m.ngayBatDau <= :now)
                  AND (m.ngayKetThuc IS NULL OR m.ngayKetThuc >= :now)
                  AND (m.tongSoLuong IS NULL OR COALESCE(m.soLuongDaDung, 0) < m.tongSoLuong)
                  AND (m.nganSach IS NULL OR COALESCE(m.nganSachDaDung, 0) < m.nganSach))
              OR (:trangThai = 'SAP_DIEN_RA' AND m.kichHoat = true AND m.ngayBatDau > :now)
              OR (:trangThai = 'DA_KET_THUC' AND m.ngayKetThuc < :now)
              OR (:trangThai = 'HET_LUOT' AND (
                  (m.tongSoLuong IS NOT NULL AND COALESCE(m.soLuongDaDung, 0) >= m.tongSoLuong)
                  OR (m.nganSach IS NOT NULL AND COALESCE(m.nganSachDaDung, 0) >= m.nganSach)
              ))
          )
        ORDER BY m.id DESC
    """)
    Page<MaGiamGia> timKiemPhanTrangTheoTrangThai(
            @Param("tuKhoa") String tuKhoa,
            @Param("loaiGiamGia") String loaiGiamGia,
            @Param("trangThai") String trangThai,
            @Param("giaTriDonToiThieu") BigDecimal giaTriDonToiThieu,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    /**
     * Cộng lượt sử dụng và ngân sách đã dùng một cách nguyên tử, chặn vượt tổng số lượng và ngân sách tối đa.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE MaGiamGia m
        SET m.soLuongDaDung = COALESCE(m.soLuongDaDung, 0) + 1,
            m.nganSachDaDung = COALESCE(m.nganSachDaDung, 0) + :tienGiam
        WHERE m.id = :id
          AND (m.kichHoat IS NULL OR m.kichHoat = true)
          AND (m.ngayBatDau IS NULL OR m.ngayBatDau <= CURRENT_TIMESTAMP)
          AND (m.ngayKetThuc IS NULL OR m.ngayKetThuc >= CURRENT_TIMESTAMP)
          AND (m.tongSoLuong IS NULL OR COALESCE(m.soLuongDaDung, 0) < m.tongSoLuong)
          AND (m.nganSach IS NULL OR COALESCE(m.nganSachDaDung, 0) + :tienGiam <= m.nganSach)
    """)
    int tangLuotDungVaNganSachAtomic(@Param("id") Long id, @Param("tienGiam") BigDecimal tienGiam);

    /**
     * Đếm số voucher đang hoạt động trong khung giờ.
     */
    long countByKichHoatTrueAndNgayBatDauLessThanEqualAndNgayKetThucGreaterThanEqual(
            LocalDateTime now1, LocalDateTime now2
    );

    /**
     * Đếm số voucher sắp diễn ra.
     */
    long countByKichHoatTrueAndNgayBatDauAfter(LocalDateTime now);

    /**
     * Đếm số voucher đã kết thúc / hết hạn.
     */
    long countByNgayKetThucBefore(LocalDateTime now);

    /**
     * Đếm số voucher đang bị tạm ngưng kích hoạt.
     */
    long countByKichHoatFalse();

    /**
     * Lấy danh sách các voucher đang kích hoạt và chưa hết hạn để hiển thị cho Khách hàng thu thập (US27).
     */
    @Query("""
        SELECT m FROM MaGiamGia m
        WHERE m.kichHoat = true
          AND m.ngayKetThuc >= :now
        ORDER BY m.id DESC
    """)
    java.util.List<MaGiamGia> layDanhSachVoucherKhaDungChoKhachHang(@Param("now") LocalDateTime now);
}
