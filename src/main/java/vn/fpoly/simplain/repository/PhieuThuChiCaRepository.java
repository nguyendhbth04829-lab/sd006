package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.PhieuThuChiCa;

import java.util.List;

/**
 * Repository phiếu thu/chi trong ca [phieu_thu_chi_ca] (module Giao ca).
 */
@Repository
public interface PhieuThuChiCaRepository extends JpaRepository<PhieuThuChiCa, Long> {

    List<PhieuThuChiCa> findByMaCaLamViecIdOrderByNgayTaoAscIdAsc(Long maCaLamViecId);
}
