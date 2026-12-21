package vn.fpoly.simplain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request thực hiện thanh toán hóa đơn bán hàng tại quầy (POS).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PosThanhToanRequest {

    @NotNull(message = "ID hóa đơn chờ không được để trống")
    private Long maHoaDonChoId;

    private Long maKhachHangId;

    private String tenKhachHang;

    private String soDienThoaiKhach;

    @NotNull(message = "Vui lòng chọn phương thức thanh toán")
    private Long maPhuongThucId;

    @Builder.Default
    private BigDecimal tienGiamGia = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal tienCoolcashDung = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal tienKhachDua = BigDecimal.ZERO;

    private String ghiChu;

    /** Mã voucher áp dụng tại quầy (máy chủ tự tính số tiền giảm, bỏ qua tienGiamGia gửi lên). */
    private String maVoucher;

    /** NHAN_TAI_QUAY (mặc định, đơn ở trạng thái Đã nhận) hoặc GIAO_HANG (đơn ở trạng thái Giao hàng). */
    private String hinhThucNhanHang;

    /** Bắt buộc khi GIAO_HANG: tỉnh/thành để tính phí vận chuyển và địa chỉ giao đầy đủ. */
    private String tinhThanh;
    private String diaChiGiaoHang;

    /** Tổng tiền hàng thu ngân đang thấy trên màn hình (null = bỏ qua kiểm tra, tương thích ngược). */
    private BigDecimal tongTienHangHienThi;

    /** Mức giảm voucher thu ngân đang thấy (null = bỏ qua kiểm tra). Không dùng lại tienGiamGia ở trên. */
    private BigDecimal tienGiamGiaHienThi;
}
