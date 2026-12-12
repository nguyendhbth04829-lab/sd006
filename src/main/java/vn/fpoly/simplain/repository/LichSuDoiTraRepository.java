package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.LichSuDoiTra;

import java.util.List;

/**
 * Kho dữ liệu lịch sử xử lý phiếu Đổi/Trả (RMA Timeline).
 */
@Repository
public interface LichSuDoiTraRepository extends JpaRepository<LichSuDoiTra, Long> {

    List<LichSuDoiTra> findByMaYeuCauDoiTraIdOrderByThoiGianAscIdAsc(Long maYeuCauDoiTraId);
}
