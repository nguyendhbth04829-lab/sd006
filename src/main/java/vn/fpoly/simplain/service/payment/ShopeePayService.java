package vn.fpoly.simplain.service.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vn.fpoly.simplain.dto.PaymentUrlResponse;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.util.CryptoUtils;
import vn.fpoly.simplain.util.EmvQrUtils;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Dịch vụ Tích hợp Cổng Ví điện tử ShopeePay (Sandbox & Production).
 * Hỗ trợ tạo mã QR thanh toán kiểu napthe.vn, ký HMAC-SHA256 và xác thực Return / IPN.
 */
@Slf4j
@Service
public class ShopeePayService {

    public static final String SHOPEEPAY_DEFAULT_CLIENT_ID = "SPPAY_SIMPLAIN_CLIENT";
    public static final String SHOPEEPAY_DEFAULT_SECRET_KEY = "SPPAY_SECRET_KEY_2026";
    public static final String SHOPEEPAY_DEFAULT_MERCHANT_EXT_ID = "SIMPLAIN_MERCHANT_01";
    public static final String SHOPEEPAY_DEFAULT_STORE_EXT_ID = "SIMPLAIN_STORE_01";
    public static final String SHOPEEPAY_DEFAULT_ENDPOINT = "https://api.uat.wallet.airpay.vn/v3/merchant-host/qr/create";
    public static final String SHOPEEPAY_DEFAULT_QR_RAW =
            "00020101021138630010A000000727013300069704360119SPAY1262459285565400208QRIBFTTA53037045802VN6304AA81";
    public static final String SHOPEEPAY_DEFAULT_ACCOUNT_NAME = "DO HUU BAO NGUYEN";
    public static final String SHOPEEPAY_DEFAULT_QR_BACKUP = "/uploads/qr-shopeepay-shop.jpg";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sinh URL Thanh toán và Mã QR thanh toán qua Ví ShopeePay.
     */
    public PaymentUrlResponse taoUrlThanhToan(
            DonHang donHang,
            String maGiaoDichNoiBo,
            String ipAddress,
            String returnUrl,
            PhuongThucThanhToan pttt) {

        String clientId = SHOPEEPAY_DEFAULT_CLIENT_ID;
        String merchantExtId = SHOPEEPAY_DEFAULT_MERCHANT_EXT_ID;
        String storeExtId = SHOPEEPAY_DEFAULT_STORE_EXT_ID;
        String qrRaw = SHOPEEPAY_DEFAULT_QR_RAW;
        String tenChuVi = SHOPEEPAY_DEFAULT_ACCOUNT_NAME;
        String backupQrUrl = SHOPEEPAY_DEFAULT_QR_BACKUP;

        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("client_id") && !json.get("client_id").asText().isBlank()) {
                    clientId = json.get("client_id").asText().trim();
                } else if (json.has("clientId") && !json.get("clientId").asText().isBlank()) {
                    clientId = json.get("clientId").asText().trim();
                }
                if (json.has("merchant_ext_id") && !json.get("merchant_ext_id").asText().isBlank()) {
                    merchantExtId = json.get("merchant_ext_id").asText().trim();
                } else if (json.has("merchantExtId") && !json.get("merchantExtId").asText().isBlank()) {
                    merchantExtId = json.get("merchantExtId").asText().trim();
                }
                if (json.has("store_ext_id") && !json.get("store_ext_id").asText().isBlank()) {
                    storeExtId = json.get("store_ext_id").asText().trim();
                } else if (json.has("storeExtId") && !json.get("storeExtId").asText().isBlank()) {
                    storeExtId = json.get("storeExtId").asText().trim();
                }
                if (json.has("qr_raw") && !json.get("qr_raw").asText().isBlank()) {
                    qrRaw = json.get("qr_raw").asText().trim();
                } else if (json.has("shopeeQrRaw") && !json.get("shopeeQrRaw").asText().isBlank()) {
                    qrRaw = json.get("shopeeQrRaw").asText().trim();
                }
                if (json.has("ten_chu_vi") && !json.get("ten_chu_vi").asText().isBlank()) {
                    tenChuVi = json.get("ten_chu_vi").asText().trim();
                } else if (json.has("shopeeTenChuVi") && !json.get("shopeeTenChuVi").asText().isBlank()) {
                    tenChuVi = json.get("shopeeTenChuVi").asText().trim();
                }
                if (json.has("qrCodeUrl") && !json.get("qrCodeUrl").asText().isBlank()) {
                    backupQrUrl = json.get("qrCodeUrl").asText().trim();
                }
            } catch (Exception e) {
                log.warn("Không thể parse cấu hình ShopeePay, sử dụng cấu hình mặc định: {}", e.getMessage());
            }
        }

        BigDecimal soTien = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO;
        long amount = soTien.longValue();
        String noiDungCk = "DH " + donHang.getMaDonHang();

        String qrPayload = EmvQrUtils.taoChuoiEmvQrDong(qrRaw, amount, noiDungCk);
        if (qrPayload.isBlank()) {
            qrPayload = "SHOPEEPAY|CLIENT=" + clientId
                    + "|MERCHANT=" + merchantExtId
                    + "|STORE=" + storeExtId
                    + "|ORDER=" + donHang.getMaDonHang()
                    + "|TXN=" + maGiaoDichNoiBo
                    + "|AMOUNT=" + amount;
        }
        String taiKhoanVi = EmvQrUtils.trichXuatTaiKhoanTuTag38(qrRaw);
        if (taiKhoanVi == null || taiKhoanVi.isBlank()) {
            taiKhoanVi = "SPAY126245928556540";
        }

        String qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&ecc=H&data=" + urlEncode(qrPayload);

        String sandboxGatewayUrl = "/thanh-toan/shopeepay-gateway?orderId=" + urlEncode(maGiaoDichNoiBo)
                + "&amount=" + amount
                + "&maDonHang=" + urlEncode(donHang.getMaDonHang())
                + "&returnUrl=" + urlEncode(returnUrl);

        String tenPhuongThuc = (pttt != null && pttt.getTenPhuongThuc() != null && !pttt.getTenPhuongThuc().isBlank())
                ? pttt.getTenPhuongThuc()
                : "Ví ShopeePay";
        String maPhuongThuc = (pttt != null && pttt.getMaPhuongThuc() != null && !pttt.getMaPhuongThuc().isBlank())
                ? pttt.getMaPhuongThuc()
                : "SHOPEEPAY";

        log.info("Khởi tạo thanh toán ShopeePay (EMVCo QR thật) cho đơn [{}], Txn: {}", donHang.getMaDonHang(), maGiaoDichNoiBo);

        return PaymentUrlResponse.builder()
                .paymentUrl(sandboxGatewayUrl)
                .qrCodeUrl(qrCodeUrl)
                .maDonHang(donHang.getMaDonHang())
                .maGiaoDichNoiBo(maGiaoDichNoiBo)
                .soTien(soTien)
                .tenPhuongThuc(tenPhuongThuc)
                .maPhuongThuc(maPhuongThuc)
                .loaiCong("SHOPEEPAY")
                .noiDungChuyenKhoan(noiDungCk)
                .tenDonViThuHuong(tenChuVi)
                .soTaiKhoan(taiKhoanVi)
                .anhQrDuPhong(backupQrUrl)
                .sandboxGatewayUrl(sandboxGatewayUrl)
                .thoiGianHetHanPhut(15)
                .build();
    }

    /**
     * Tạo Return URL có chữ ký HMAC-SHA256 hợp lệ phục vụ luồng Sandbox nội bộ.
     */
    public String taoUrlReturnHopLe(
            DonHang donHang,
            String orderId,
            PhuongThucThanhToan pttt,
            String returnBaseUrl,
            boolean thanhCong) {

        String clientId = SHOPEEPAY_DEFAULT_CLIENT_ID;
        String secretKey = SHOPEEPAY_DEFAULT_SECRET_KEY;

        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("client_id") && !json.get("client_id").asText().isBlank()) {
                    clientId = json.get("client_id").asText().trim();
                } else if (json.has("clientId") && !json.get("clientId").asText().isBlank()) {
                    clientId = json.get("clientId").asText().trim();
                }
                if (json.has("secret_key") && !json.get("secret_key").asText().isBlank()) {
                    secretKey = json.get("secret_key").asText().trim();
                } else if (json.has("secretKey") && !json.get("secretKey").asText().isBlank()) {
                    secretKey = json.get("secretKey").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }

        String amount = String.valueOf((donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO).longValue());
        String transId = "SPP" + (System.currentTimeMillis() % 1000000000L);
        String resultCode = thanhCong ? "0" : "1006";
        String message = thanhCong ? "Thanh toán Ví ShopeePay thành công." : "Người dùng đã hủy thanh toán ShopeePay.";
        String responseTime = String.valueOf(System.currentTimeMillis());

        String rawData = clientId + "|" + orderId + "|" + donHang.getMaDonHang() + "|" + amount + "|" + transId + "|" + resultCode + "|" + responseTime;
        String signature = CryptoUtils.hmacSHA256(secretKey, rawData);

        return returnBaseUrl
                + "?clientId=" + urlEncode(clientId)
                + "&orderId=" + urlEncode(orderId)
                + "&maDonHang=" + urlEncode(donHang.getMaDonHang())
                + "&amount=" + amount
                + "&transId=" + urlEncode(transId)
                + "&resultCode=" + resultCode
                + "&message=" + urlEncode(message)
                + "&responseTime=" + responseTime
                + "&signature=" + signature;
    }

    /**
     * Xác thực chữ ký số HMAC-SHA256 cho Return URL và IPN Webhook của ShopeePay.
     */
    public boolean xacThucChuKy(Map<String, String> params, String secretKey) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        String signature = params.get("signature");
        if (signature == null || signature.isBlank()) {
            return false;
        }
        String secret = (secretKey != null && !secretKey.isBlank()) ? secretKey : SHOPEEPAY_DEFAULT_SECRET_KEY;
        String rawData = params.getOrDefault("clientId", "")
                + "|" + params.getOrDefault("orderId", "")
                + "|" + params.getOrDefault("maDonHang", "")
                + "|" + params.getOrDefault("amount", "")
                + "|" + params.getOrDefault("transId", "")
                + "|" + params.getOrDefault("resultCode", "")
                + "|" + params.getOrDefault("responseTime", "");
        String calculated = CryptoUtils.hmacSHA256(secret, rawData);
        return calculated.equalsIgnoreCase(signature);
    }

    private String urlEncode(String val) {
        try {
            return URLEncoder.encode(val, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return val;
        }
    }
}
