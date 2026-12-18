package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Trạng thái ca hiện tại cho POS. ĐẾM MÙ: tuyệt đối không có tổng tiền, số đơn, kỳ vọng hay chênh lệch.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaHienTaiDto {
    private boolean coCaMo;
    private boolean laCuaToi;
    private boolean laAdmin;
    private Long id;
    private String maCa;
    private Long chuCaId;
    private String tenChuCa;
    private LocalDateTime thoiGianMo;
    private boolean quaHan;
    /** Chỉ chủ ca mới thấy (chính họ nhập). */
    private BigDecimal tienDauCa;
    /** Khi chưa có ca mở: tiền ca DA_DONG gần nhất để lại két (gợi ý cho form mở ca). */
    private BigDecimal tienCaTruocDeLai;
}
