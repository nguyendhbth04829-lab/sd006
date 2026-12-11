package vn.fpoly.simplain.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Khởi tạo mặc định cổng thanh toán QR Pay (VietQR - VietinBank) và Ví ShopeePay
 * khi hệ thống khởi động lần đầu (nếu chưa tồn tại trong bảng phuong_thuc_thanh_toan).
 * Chỉ tắt các cổng cũ trong lần bootstrap đầu tiên để tôn trọng thao tác Bật/Tắt của Admin sau này.
 */
@Slf4j
@Component
@Order(110)
@RequiredArgsConstructor
public class PaymentGatewaySeederConfig implements CommandLineRunner {

    private static final String QR_PAY_CONFIG_JSON =
            "{\"maNganHang\":\"970415\",\"tenNganHang\":\"VietinBank\","
            + "\"soTaiKhoan\":\"106886470388\",\"tenChuTaiKhoan\":\"DO HUU BAO NGUYEN\","
            + "\"chiNhanh\":\"CN TP HA NOI - HOI SO\","
            + "\"cuPhapChuyenKhoan\":\"DH {maDonHang}\","
            + "\"qrCodeUrl\":\"/uploads/qr-vietinbank-shop.jpg\"}";

    private static final String SHOPEEPAY_CONFIG_JSON =
            "{\"client_id\":\"SPPAY_SIMPLAIN_CLIENT\",\"secret_key\":\"SPPAY_SECRET_KEY_2026\","
            + "\"merchant_ext_id\":\"SIMPLAIN_MERCHANT_01\",\"store_ext_id\":\"SIMPLAIN_STORE_01\","
            + "\"endpoint\":\"https://api.uat.wallet.airpay.vn/v3/merchant-host/qr/create\","
            + "\"ten_chu_vi\":\"DO HUU BAO NGUYEN\","
            + "\"qr_raw\":\"00020101021138630010A000000727013300069704360119SPAY1262459285565400208QRIBFTTA53037045802VN6304AA81\","
            + "\"qrCodeUrl\":\"/uploads/qr-shopeepay-shop.jpg\"}";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        try {
            Integer qrPayCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [phuong_thuc_thanh_toan] WHERE UPPER([ma_phuong_thuc]) = 'QR_PAY'",
                    Integer.class);
            Integer shopeeCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [phuong_thuc_thanh_toan] WHERE UPPER([ma_phuong_thuc]) = 'SHOPEEPAY'",
                    Integer.class);

            boolean isInitialBootstrap = (qrPayCount == null || qrPayCount == 0)
                    || (shopeeCount == null || shopeeCount == 0);

            if (qrPayCount == null || qrPayCount == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [phuong_thuc_thanh_toan] "
                        + "([ma_phuong_thuc], [ten_phuong_thuc], [la_truc_tuyen], [loai_cong], [kich_hoat], [mo_ta], [bieu_tuong], [cau_hinh]) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        "QR_PAY",
                        "QR Pay - Chuyển khoản VietQR (VietinBank)",
                        true,
                        "VIETQR",
                        true,
                        "Quét mã VietQR qua ứng dụng Ngân hàng (VietinBank / Napas 247) để thanh toán tự động nhanh chóng.",
                        "fa-solid fa-qrcode text-[#005BAA]",
                        QR_PAY_CONFIG_JSON
                );
                log.info("Đã khởi tạo cổng thanh toán QR_PAY (VietinBank - VietQR).");
            }

            if (shopeeCount == null || shopeeCount == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [phuong_thuc_thanh_toan] "
                        + "([ma_phuong_thuc], [ten_phuong_thuc], [la_truc_tuyen], [loai_cong], [kich_hoat], [mo_ta], [bieu_tuong], [cau_hinh]) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        "SHOPEEPAY",
                        "Ví ShopeePay (Quét mã QR / Ứng dụng Shopee)",
                        true,
                        "SHOPEEPAY",
                        true,
                        "Quét mã QR bằng ứng dụng Shopee hoặc Ví ShopeePay để thanh toán tức thì và áp mã ưu đãi.",
                        "fa-solid fa-wallet text-[#EE4D2D]",
                        SHOPEEPAY_CONFIG_JSON
                );
                log.info("Đã khởi tạo cổng thanh toán SHOPEEPAY.");
            }

            if (isInitialBootstrap) {
                // Đảm bảo COD và TIEN_MAT được bật
                jdbcTemplate.update(
                        "UPDATE [phuong_thuc_thanh_toan] SET [kich_hoat] = 1 WHERE UPPER([ma_phuong_thuc]) IN ('COD', 'TIEN_MAT')");

                // Tắt các cổng cũ (VNPay, MoMo, ZaloPay, Chuyển khoản cũ) trong lần bootstrap đầu tiên
                jdbcTemplate.update(
                        "UPDATE [phuong_thuc_thanh_toan] SET [kich_hoat] = 0 "
                        + "WHERE UPPER([ma_phuong_thuc]) NOT IN ('QR_PAY', 'SHOPEEPAY', 'COD', 'TIEN_MAT')");
                log.info("Đã bật QR_PAY, SHOPEEPAY, COD, TIEN_MAT và tạm tắt các cổng thanh toán cũ.");
            }
        } catch (Exception e) {
            log.warn("Không thể khởi tạo tự động cổng QR_PAY / SHOPEEPAY: {}", e.getMessage());
        }
    }
}
