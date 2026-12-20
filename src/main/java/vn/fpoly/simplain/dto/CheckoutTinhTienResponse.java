package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO trả về kết quả tính toán chi phí Checkout động qua AJAX (US19).
 * - Công thức: Tổng thanh toán = Hàng - Voucher - Điểm + Ship.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutTinhTienResponse {

    private boolean hopLe;
    private String thongBao;
    private BigDecimal tongTienHang;
    private BigDecimal tienGiamGia;
    /** true khi voucher đang áp là mã freeship: tienGiamGia trừ vào phí ship, không trừ vào tiền hàng. */
    private boolean voucherVanChuyen;
    private BigDecimal tienCoolcashDung;
    private BigDecimal phiVanChuyen;
    /** false khi khách chưa chọn tỉnh/thành: phí ship chưa được tính. */
    private boolean daTinhPhiVanChuyen;
    private BigDecimal phiGiaoHang;
    private BigDecimal phiGiaoHangGoc;
    private boolean mienPhiGiaoHang;
    private BigDecimal phiThuHoCod;
    private String tenVungGiaoHang;
    private String thoiGianGiaoDuKien;
    private BigDecimal tongThanhToan;
    private String maVoucher;
    private Long maGiamGiaId;
    private BigDecimal soTienConThieu;
    private BigDecimal soDiemCoolcash;

    @Builder.Default
    private boolean choPhepCod = true;
    private String lyDoChanCod;
}
