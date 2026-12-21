package vn.fpoly.simplain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.fpoly.simplain.entity.DonHang;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO dữ liệu đơn hàng và các mặt hàng hỗ trợ tạo biểu mẫu Đổi/Trả (US24).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thông tin đơn hàng hiển thị trên form Đổi/Trả (US24)")
public class DonHangDoiTraInfoDto {

    private DonHang donHang;
    private java.math.BigDecimal giamTrenHang;
    private java.math.BigDecimal hangTraTruoc;
    private java.math.BigDecimal tienHoanTruoc;
    private LocalDateTime ngayHoanThanh;
    private LocalDateTime hanHoanTien;
    private LocalDateTime hanDoiHang;
    private long soNgayConLaiHoanTien;
    private long soNgayConLaiDoiHang;
    @Builder.Default
    private boolean coTheHoanTien = true;
    @Builder.Default
    private boolean coTheDoiHang = true;
    private boolean hopLeDeDoiTra;
    private String lyDoKhongHopLe;
    private boolean daDanhGiaHet;
    /** Số tiền tối đa còn lại có thể hoàn (sau khi trừ các phiếu hoàn tiền trước đó trên cùng đơn). */
    private BigDecimal soTienConLaiCoTheHoan;
    @Builder.Default
    private List<ItemDoiTraFormDto> danhSachItem = new ArrayList<>();
}
