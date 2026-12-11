package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO trả về thông tin URL thanh toán và mã QR (US20 - Tiêu chí 1).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentUrlResponse {

    /**
     * URL chuyển tiếp tới Cổng thanh toán trực tuyến (VNPay / MoMo).
     */
    private String paymentUrl;

    /**
     * URL hình ảnh mã QR quét thanh toán trực tiếp (VietQR / VNPay QR / MoMo QR).
     */
    private String qrCodeUrl;

    /**
     * Mã đơn hàng liên kết.
     */
    private String maDonHang;

    /**
     * Mã giao dịch nội bộ được sinh ra (TxnRef).
     */
    private String maGiaoDichNoiBo;

    /**
     * Mã giao dịch phía cổng thanh toán (ví dụ app_trans_id của ZaloPay).
     */
    private String maGiaoDichCong;

    /**
     * Số tiền thanh toán (VNĐ).
     */
    private BigDecimal soTien;

    /**
     * Tên phương thức / Cổng thanh toán.
     */
    private String tenPhuongThuc;

    /**
     * Mã phương thức thanh toán (VNPAY_QR, MOMO_WALLET, ZALOPAY, COD).
     */
    private String maPhuongThuc;

    /**
     * Loại cổng chuẩn hóa để nhận diện thương hiệu UI (VNPAY, MOMO, ZALOPAY, VIETQR).
     */
    private String loaiCong;

    /**
     * Nội dung chuyển khoản gợi ý khi quét QR.
     */
    private String noiDungChuyenKhoan;

    /**
     * Tên đơn vị thụ hưởng hiển thị trên màn hình thanh toán.
     */
    private String tenDonViThuHuong;

    /**
     * Đường dẫn cổng Sandbox nội bộ (chỉ dùng khi bật giả lập kiểm thử).
     */
    private String sandboxGatewayUrl;

    /**
     * Mã BIN ngân hàng thụ hưởng (VietQR / QR Pay).
     */
    private String maNganHang;

    /**
     * Tên ngân hàng thụ hưởng (VD: VietinBank).
     */
    private String tenNganHang;

    /**
     * Số tài khoản ngân hàng thụ hưởng.
     */
    private String soTaiKhoan;

    /**
     * Chi nhánh ngân hàng thụ hưởng.
     */
    private String chiNhanh;

    /**
     * Ảnh QR dự phòng (do Admin cấu hình/tải lên).
     */
    private String anhQrDuPhong;

    /**
     * Thời gian hết hạn thanh toán (phút).
     */
    @Builder.Default
    private Integer thoiGianHetHanPhut = 15;
}
