package vn.fpoly.simplain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.PhiVanChuyenTinhThanh;

@Repository
public interface PhiVanChuyenTinhThanhRepository extends JpaRepository<PhiVanChuyenTinhThanh, Long> {
}
