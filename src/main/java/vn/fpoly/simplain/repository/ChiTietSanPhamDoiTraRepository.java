package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.ChiTietSanPhamDoiTra;

import java.util.List;

/**
 * Kho dữ liệu cho thực thể Chi tiết sản phẩm đổi/trả [chi_tiet_san_pham_doi_tra] (US24).
 */
@Repository
public interface ChiTietSanPhamDoiTraRepository extends JpaRepository<ChiTietSanPhamDoiTra, Long> {

    /**
     * Lấy danh sách các sản phẩm đổi/trả thuộc về một phiếu RMA.
     * Eager fetch chiTietDonHang và bienTheMoi để chống LazyInitializationException khi cập nhật tồn kho.
     */
    @Query("SELECT c FROM ChiTietSanPhamDoiTra c LEFT JOIN FETCH c.chiTietDonHang LEFT JOIN FETCH c.bienTheMoi WHERE c.maYeuCauDoiTraId = :maYeuCauDoiTraId")
    List<ChiTietSanPhamDoiTra> findByMaYeuCauDoiTraId(@Param("maYeuCauDoiTraId") Long maYeuCauDoiTraId);

    /**
     * Lấy danh sách các yêu cầu đổi trả có chứa chi tiết đơn hàng cụ thể.
     */
    List<ChiTietSanPhamDoiTra> findByMaChiTietDonHangId(Long maChiTietDonHangId);

    /**
     * Lấy tất cả dòng đổi trả đã HOÀN THÀNH của một đơn hàng để tính số lượng đã đổi/trả (hỗ trợ Partial Return).
     */
    @Query("SELECT c FROM ChiTietSanPhamDoiTra c JOIN c.yeuCauDoiTra r " +
           "WHERE r.maDonHangId = :maDonHangId AND r.trangThai = 'HOAN_THANH'")
    List<ChiTietSanPhamDoiTra> findDaHoanThanhByMaDonHangId(@Param("maDonHangId") Long maDonHangId);

    /**
     * Lấy tất cả dòng đổi trả đang xử lý hoặc đã hoàn thành của một đơn hàng
     * để tính chính xác số lượng còn lại có thể đổi/trả cho các món khác trong đơn.
     */
    @Query("SELECT c FROM ChiTietSanPhamDoiTra c JOIN c.yeuCauDoiTra r " +
           "WHERE r.maDonHangId = :maDonHangId " +
           "AND r.trangThai IN ('CHO_XU_LY', 'DA_TIEP_NHAN', 'DANG_XU_LY', 'DANG_GIAO_MOI', 'HOAN_THANH')")
    List<ChiTietSanPhamDoiTra> findDangXuLyHoacHoanThanhByMaDonHangId(@Param("maDonHangId") Long maDonHangId);
}
