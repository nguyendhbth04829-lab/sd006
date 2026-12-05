package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Kết quả tính phí vận chuyển theo tỉnh/thành.
 * daCoDiaChi = false nghĩa là khách chưa chọn tỉnh/thành, chưa tính phí (phí = 0).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PhiVanChuyenDto {
    private boolean daCoDiaChi;
    private String tinhThanh;
    private String vung;
    private String tenVung;
    private BigDecimal phiGiaoHang;
    private BigDecimal phiThuHoCod;
    private BigDecimal tongPhi;
    private String thoiGianDuKien;
}
