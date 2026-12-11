package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.ChiTietPhieuNhapHang;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ChiTietPhieuNhapHangRepository extends JpaRepository<ChiTietPhieuNhapHang, Long> {

    List<ChiTietPhieuNhapHang> findByMaPhieuNhapId(Long maPhieuNhapId);

    void deleteByMaPhieuNhapId(Long maPhieuNhapId);

    @Query("SELECT ct.giaNhap FROM ChiTietPhieuNhapHang ct " +
           "JOIN PhieuNhapHang p ON p.id = ct.maPhieuNhapId " +
           "WHERE ct.maBienTheId = :bienTheId AND p.trangThai = 'DA_NHAP' " +
           "ORDER BY p.ngayNhap DESC, ct.id DESC")
    List<BigDecimal> timLichSuGiaNhapHoanTat(@Param("bienTheId") Long bienTheId);

    @Query("SELECT ct.maBienTheId, ct.giaNhap FROM ChiTietPhieuNhapHang ct " +
           "JOIN PhieuNhapHang p ON p.id = ct.maPhieuNhapId " +
           "WHERE p.trangThai = 'DA_NHAP' " +
           "ORDER BY p.ngayNhap DESC, ct.id DESC")
    List<Object[]> timTatCaLichSuGiaNhapHoanTat();
}
