package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.ChiTietFlashSale;

import java.util.List;
import java.util.Optional;

/**
 * Kho dữ liệu Biến thể trong Flash Sale [chi_tiet_flash_sale] (US29 - Mod 6).
 */
@Repository
public interface ChiTietFlashSaleRepository extends JpaRepository<ChiTietFlashSale, Long> {

    List<ChiTietFlashSale> findByMaFlashSaleId(Long maFlashSaleId);

    List<ChiTietFlashSale> findByMaBienTheId(Long maBienTheId);

    boolean existsByMaBienTheId(Long maBienTheId);

    Optional<ChiTietFlashSale> findByMaFlashSaleIdAndMaBienTheId(Long maFlashSaleId, Long maBienTheId);

    long countByMaFlashSaleId(Long maFlashSaleId);

    boolean existsByMaFlashSaleIdAndMaBienTheId(Long maFlashSaleId, Long maBienTheId);

    @Modifying
    @Query("DELETE FROM ChiTietFlashSale c WHERE c.maFlashSaleId = :maFlashSaleId")
    void xoaTheoMaFlashSaleId(@Param("maFlashSaleId") Long maFlashSaleId);

    @Query("SELECT c FROM ChiTietFlashSale c JOIN c.flashSale fs " +
           "WHERE c.maBienTheId = :bienTheId " +
           "AND fs.kichHoat = true " +
           "AND fs.thoiGianBatDau <= :now AND fs.thoiGianKetThuc >= :now " +
           "ORDER BY c.id DESC")
    List<ChiTietFlashSale> timChiTietFlashSaleDangApDung(@Param("bienTheId") Long bienTheId, @Param("now") java.time.LocalDateTime now);

    @Query("SELECT c FROM ChiTietFlashSale c JOIN c.flashSale fs " +
           "WHERE fs.kichHoat = true " +
           "AND fs.thoiGianBatDau <= :now AND fs.thoiGianKetThuc >= :now")
    List<ChiTietFlashSale> timTatCaChiTietFlashSaleDangApDung(@Param("now") java.time.LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChiTietFlashSale c SET c.soLuongDaBan = COALESCE(c.soLuongDaBan, 0) + :soLuong " +
           "WHERE c.id = :id AND COALESCE(c.soLuongDaBan, 0) + :soLuong <= c.soLuongMoBan")
    int tangSoLuongDaBanAtomic(@Param("id") Long id, @Param("soLuong") int soLuong);
    /**
     * Tìm suất Flash Sale mà một dòng đơn hàng đã dùng (US5.02 / US5.03 - hoàn suất khi hủy / giao thất bại):
     * cùng biến thể, đúng giá Flash Sale khách đã trả và đợt Flash Sale bao trùm thời điểm đặt đơn.
     */
    @Query("SELECT c FROM ChiTietFlashSale c JOIN c.flashSale fs " +
           "WHERE c.maBienTheId = :bienTheId " +
           "AND c.giaFlashSale = :gia " +
           "AND fs.thoiGianBatDau <= :thoiDiem AND fs.thoiGianKetThuc >= :thoiDiem " +
           "ORDER BY fs.kichHoat DESC, c.soLuongDaBan DESC, c.id DESC")
    List<ChiTietFlashSale> timSuatFlashSaleCuaDonHang(@Param("bienTheId") Long bienTheId,
                                                     @Param("gia") java.math.BigDecimal gia,
                                                     @Param("thoiDiem") java.time.LocalDateTime thoiDiem);

    /**
     * Trả lại suất Flash Sale đã bán (trừ so_luong_da_ban) bằng một câu UPDATE nguyên tử, không để âm.
     * @return 1 nếu trừ được, 0 nếu số đã bán nhỏ hơn số cần trả.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE ChiTietFlashSale c SET c.soLuongDaBan = c.soLuongDaBan - :soLuong " +
           "WHERE c.id = :id AND c.soLuongDaBan >= :soLuong")
    int hoanSuatFlashSaleAtomic(@Param("id") Long id, @Param("soLuong") Integer soLuong);

    /** Dùng khi số đã bán ít hơn số cần trả (dữ liệu cũ lệch): đưa về 0 thay vì để âm. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE ChiTietFlashSale c SET c.soLuongDaBan = 0 WHERE c.id = :id AND c.soLuongDaBan < :soLuong")
    int datSuatFlashSaleDaBanVeKhong(@Param("id") Long id, @Param("soLuong") Integer soLuong);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChiTietFlashSale c " +
           "SET c.soLuongDaBan = CASE WHEN COALESCE(c.soLuongDaBan, 0) >= :soLuong THEN COALESCE(c.soLuongDaBan, 0) - :soLuong ELSE 0 END " +
           "WHERE c.id = :id")
    int giamSoLuongDaBanAtomic(@Param("id") Long id, @Param("soLuong") int soLuong);
}
