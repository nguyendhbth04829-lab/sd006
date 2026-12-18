package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Đóng ca / đóng hộ. Client chỉ gửi số tờ theo mệnh giá (đếm mù), server tự cộng ra tiền thực đếm.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DongCaRequest {
    private Long caId;
    /** Mệnh giá (VD "500000") → số tờ. */
    private Map<String, Integer> menhGia;
    private BigDecimal tienDeLaiKet;
    private String lyDoChenhLech;
    /** Chỉ dùng khi ADMIN đóng hộ (bắt buộc). */
    private String lyDoDongHo;
}
