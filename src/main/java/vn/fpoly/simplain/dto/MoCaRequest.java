package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Mở ca: số tiền thực đếm trong két và ghi chú (bắt buộc khi khác tiền ca trước để lại). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MoCaRequest {
    private BigDecimal tienDauCa;
    private String ghiChu;
}
