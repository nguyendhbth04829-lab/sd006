package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.CaLamViec;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository ca làm việc tại quầy [ca_lam_viec] (module Giao ca).
 */
@Repository
public interface CaLamViecRepository extends JpaRepository<CaLamViec, Long> {

    Optional<CaLamViec> findFirstByTrangThai(String trangThai);

    boolean existsByTrangThai(String trangThai);

    Optional<CaLamViec> findFirstByTrangThaiOrderByThoiGianDongDescIdDesc(String trangThai);

    @Query("SELECT c FROM CaLamViec c WHERE "
            + "(:tuNgay IS NULL OR c.thoiGianMo >= :tuNgay) "
            + "AND (:denNgay IS NULL OR c.thoiGianMo < :denNgay) "
            + "AND (:nhanVienId IS NULL OR c.maNhanVienMoId = :nhanVienId) "
            + "AND (:trangThai IS NULL OR c.trangThai = :trangThai) "
            + "ORDER BY c.thoiGianMo DESC, c.id DESC")
    List<CaLamViec> timKiem(@Param("tuNgay") LocalDateTime tuNgay,
                            @Param("denNgay") LocalDateTime denNgay,
                            @Param("nhanVienId") Long nhanVienId,
                            @Param("trangThai") String trangThai);
}
