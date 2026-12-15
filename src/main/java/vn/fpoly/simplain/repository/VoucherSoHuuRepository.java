package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.VoucherSoHuu;

import java.util.List;
import java.util.Optional;

/**
 * Repository truy vấn dữ liệu Voucher sở hữu của khách hàng [voucher_so_huu] (US27).
 */
@Repository
public interface VoucherSoHuuRepository extends JpaRepository<VoucherSoHuu, Long> {

    /**
     * Lấy danh sách voucher trong ví của một khách hàng (kèm nạp thông tin MaGiamGia).
     */
    @Query("""
        SELECT v FROM VoucherSoHuu v
        JOIN FETCH v.maGiamGia m
        WHERE v.maKhachHangId = :khachHangId
        ORDER BY v.ngayNhan DESC
    """)
    List<VoucherSoHuu> layDanhSachVoucherCuaKhachHang(@Param("khachHangId") Long khachHangId);

    /**
     * Lấy danh sách voucher khả dụng (chưa sử dụng) của khách hàng.
     */
    @Query("""
        SELECT v FROM VoucherSoHuu v
        JOIN FETCH v.maGiamGia m
        WHERE v.maKhachHangId = :khachHangId AND (v.daSuDung IS NULL OR v.daSuDung = false)
        ORDER BY v.ngayNhan DESC
    """)
    List<VoucherSoHuu> layDanhSachChuaSuDung(@Param("khachHangId") Long khachHangId);

    /**
     * Lấy danh sách voucher đã sử dụng của khách hàng.
     */
    @Query("""
        SELECT v FROM VoucherSoHuu v
        JOIN FETCH v.maGiamGia m
        WHERE v.maKhachHangId = :khachHangId AND v.daSuDung = true
        ORDER BY v.ngaySuDung DESC
    """)
    List<VoucherSoHuu> layDanhSachDaSuDung(@Param("khachHangId") Long khachHangId);

    /**
     * Kiểm tra khách hàng đã có voucher này trong ví mà chưa sử dụng hay chưa.
     */
    boolean existsByMaKhachHangIdAndMaGiamGiaIdAndDaSuDung(Long maKhachHangId, Long maGiamGiaId, Boolean daSuDung);

    /**
     * Đếm tổng số lần khách hàng đã nhận voucher này (cả đã dùng và chưa dùng).
     */
    long countByMaKhachHangIdAndMaGiamGiaId(Long maKhachHangId, Long maGiamGiaId);

    /**
     * Đếm số lần khách hàng đã dùng voucher này.
     */
    long countByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungTrue(Long maKhachHangId, Long maGiamGiaId);

    /**
     * Đếm số voucher chưa sử dụng trong ví.
     */
    long countByMaKhachHangIdAndDaSuDungFalse(Long maKhachHangId);

    /** Bảng voucher_so_huu có unique (ma_giam_gia_id, ma_khach_hang_id): mỗi khách tối đa 1 dòng cho mỗi voucher. */
    Optional<VoucherSoHuu> findFirstByMaKhachHangIdAndMaGiamGiaId(Long maKhachHangId, Long maGiamGiaId);

    /**
     * Lấy bản ghi voucher chưa sử dụng đầu tiên để đánh dấu khi đặt hàng.
     */
    Optional<VoucherSoHuu> findFirstByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungFalseOrderByNgayNhanAsc(Long maKhachHangId, Long maGiamGiaId);

    /**
     * Đánh dấu voucher trong ví khách đã sử dụng một cách nguyên tử (chặn 2 tab dùng cùng 1 mã).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE VoucherSoHuu v SET v.daSuDung = true, v.ngaySuDung = :now " +
           "WHERE v.id = :id AND (v.daSuDung IS NULL OR v.daSuDung = false)")
    int danhDauDaSuDungAtomic(@Param("id") Long id, @Param("now") java.time.LocalDateTime now);

    /**
     * Lấy bản ghi voucher đã sử dụng gần nhất để hoàn lại vào ví khi hủy đơn.
     */
    Optional<VoucherSoHuu> findFirstByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungTrueOrderByNgaySuDungDesc(Long maKhachHangId, Long maGiamGiaId);

    /**
     * Kiểm tra voucher đã từng được sử dụng trong ví khách hàng hay chưa.
     */
    boolean existsByMaGiamGiaIdAndDaSuDungTrue(Long maGiamGiaId);

    /**
     * Xóa tất cả bản ghi khách hàng đã lưu voucher vào ví (chưa dùng) trước khi xóa chương trình voucher.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM VoucherSoHuu v WHERE v.maGiamGiaId = :maGiamGiaId")
    void xoaTheoMaGiamGiaId(@Param("maGiamGiaId") Long maGiamGiaId);
}
