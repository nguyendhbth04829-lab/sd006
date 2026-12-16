package vn.fpoly.simplain.service.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vn.fpoly.simplain.dto.PaymentUrlResponse;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.util.CryptoUtils;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Dịch vụ Tích hợp Cổng Ví điện tử MoMo (US20).
 * - Tiêu chí 1: Generate URL quét QR MoMo (HMAC-SHA256).
 * - Tiêu chí 2: Xác thực chữ ký IPN Webhook và Return URL từ MoMo.
 */
@Slf4j
@Service
public class MoMoService {

    public static final String MOMO_DEFAULT_PARTNER_CODE = "MOMOSIMPLAIN";
    public static final String MOMO_DEFAULT_ACCESS_KEY = "KL98394821";
    public static final String MOMO_DEFAULT_SECRET_KEY = "SECRET98394821";
    public static final String MOMO_DEFAULT_ENDPOINT = "https://test-payment.momo.vn/v2/gateway/api/create";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sinh URL Thanh toán và Mã QR thanh toán qua Ví MoMo (US20 - Tiêu chí 1).
     */
    public PaymentUrlResponse taoUrlThanhToan(DonHang donHang, String maGiaoDichNoiBo, String ipAddress, String returnUrl, PhuongThucThanhToan pttt) {
        String partnerCode = MOMO_DEFAULT_PARTNER_CODE;
        String accessKey = MOMO_DEFAULT_ACCESS_KEY;
        String secretKey = MOMO_DEFAULT_SECRET_KEY;
        String endpoint = MOMO_DEFAULT_ENDPOINT;

        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("partner_code")) partnerCode = json.get("partner_code").asText().trim();
                if (json.has("access_key")) accessKey = json.get("access_key").asText().trim();
                if (json.has("secret_key")) secretKey = json.get("secret_key").asText().trim();
                if (json.has("endpoint")) endpoint = json.get("endpoint").asText().trim();
            } catch (Exception e) {
                log.warn("Không thể parse cấu hình MoMo, sử dụng cấu hình mặc định: {}", e.getMessage());
            }
        }

        BigDecimal soTien = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO;
        String amount = String.valueOf(soTien.longValue());
        String orderId = maGiaoDichNoiBo;
        String requestId = "REQ_" + System.currentTimeMillis();
        String orderInfo = "Thanh toan don hang #" + donHang.getMaDonHang() + " qua Vi MoMo";
        String ipnUrl = returnUrl.replace("/thanh-toan/momo-return", "/api/payment/momo-ipn");
        String extraData = "";
        String requestType = "captureWallet";

        // Chuỗi ký chuẩn của MoMo All-in-one
        String rawSignature = "accessKey=" + accessKey
                + "&amount=" + amount
                + "&extraData=" + extraData
                + "&ipnUrl=" + ipnUrl
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&partnerCode=" + partnerCode
                + "&redirectUrl=" + returnUrl
                + "&requestId=" + requestId
                + "&requestType=" + requestType;

        String signature = CryptoUtils.hmacSHA256(secretKey, rawSignature);

        // 1. Thử gọi MoMo Create Order API nếu cấu hình endpoint hợp lệ
        String paymentUrl = null;
        String qrCodeUrl = null;

        try {
            Map<String, Object> requestBody = new java.util.LinkedHashMap<>();
            requestBody.put("partnerCode", partnerCode);
            requestBody.put("partnerName", "SIMPLAIN STORE");
            requestBody.put("storeId", "SIMPLAIN_01");
            requestBody.put("requestId", requestId);
            requestBody.put("amount", Long.parseLong(amount));
            requestBody.put("orderId", orderId);
            requestBody.put("orderInfo", orderInfo);
            requestBody.put("redirectUrl", returnUrl);
            requestBody.put("ipnUrl", ipnUrl);
            requestBody.put("lang", "vi");
            requestBody.put("extraData", extraData);
            requestBody.put("requestType", requestType);
            requestBody.put("signature", signature);

            String jsonPayload = objectMapper.writeValueAsString(requestBody);

            java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                    .connectTimeout(java.time.Duration.ofSeconds(8))
                    .build();

            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .timeout(java.time.Duration.ofSeconds(8))
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            java.net.http.HttpResponse<String> response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
            log.info("MoMo Create Order API status: {}, body: {}", response.statusCode(), response.body());

            if (response.statusCode() == 200) {
                JsonNode resJson = objectMapper.readTree(response.body());
                if (resJson.has("resultCode") && resJson.get("resultCode").asInt() == 0) {
                    if (resJson.has("payUrl") && !resJson.get("payUrl").asText().isBlank()) {
                        paymentUrl = resJson.get("payUrl").asText();
                    }
                    if (resJson.has("qrCodeUrl") && !resJson.get("qrCodeUrl").asText().isBlank()) {
                        qrCodeUrl = resJson.get("qrCodeUrl").asText();
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Không thể gọi MoMo API Sandbox trực tiếp ({}), sử dụng MoMo Gateway giả lập nội bộ.", e.getMessage());
        }

        // 2. Fallback an toàn: Sử dụng trang MoMo Gateway của hệ thống để không bao giờ bị lỗi 404/405
        if (paymentUrl == null || paymentUrl.isBlank()) {
            paymentUrl = "/thanh-toan/momo-gateway?orderId=" + orderId
                    + "&amount=" + amount
                    + "&maDonHang=" + donHang.getMaDonHang()
                    + "&returnUrl=" + URLEncoderWrapper(returnUrl);
        }

        // 3. Đảm bảo qrCodeUrl luôn là đường dẫn ảnh hợp lệ cho thẻ <img>
        if (qrCodeUrl != null && !qrCodeUrl.isBlank()) {
            String trimmedQr = qrCodeUrl.trim();
            if (!trimmedQr.startsWith("http://") && !trimmedQr.startsWith("https://") && !trimmedQr.startsWith("data:image/")) {
                qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&ecc=H&data=" + URLEncoderWrapper(trimmedQr);
            }
        }
        if (qrCodeUrl == null || qrCodeUrl.isBlank()) {
            qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&ecc=H&data="
                    + URLEncoderWrapper("MOMO|DH=" + donHang.getMaDonHang() + "|AMOUNT=" + amount);
        }

        log.info("Generate MoMo URL thành công cho đơn [{}], OrderId: {}, PaymentUrl: {}",
                donHang.getMaDonHang(), orderId, paymentUrl);

        String sandboxGatewayUrl = "/thanh-toan/momo-gateway?orderId=" + URLEncoderWrapper(orderId)
                + "&amount=" + amount
                + "&maDonHang=" + URLEncoderWrapper(donHang.getMaDonHang())
                + "&returnUrl=" + URLEncoderWrapper(returnUrl);

        return PaymentUrlResponse.builder()
                .paymentUrl(paymentUrl)
                .qrCodeUrl(qrCodeUrl)
                .maDonHang(donHang.getMaDonHang())
                .maGiaoDichNoiBo(maGiaoDichNoiBo)
                .soTien(soTien)
                .tenPhuongThuc("Ví điện tử MoMo")
                .maPhuongThuc("MOMO_WALLET")
                .loaiCong("MOMO")
                .noiDungChuyenKhoan("MOMO DH " + donHang.getMaDonHang())
                .tenDonViThuHuong("SIMPLAIN MOMO")
                .sandboxGatewayUrl(sandboxGatewayUrl)
                .thoiGianHetHanPhut(15)
                .build();
    }

    /**
     * Tạo Return URL có chữ ký HMAC-SHA256 hợp lệ phục vụ luồng Sandbox nội bộ.
     */
    public String taoUrlReturnHopLe(DonHang donHang, String orderId, PhuongThucThanhToan pttt, String returnBaseUrl, boolean thanhCong) {
        String partnerCode = MOMO_DEFAULT_PARTNER_CODE;
        String accessKey = MOMO_DEFAULT_ACCESS_KEY;
        String secretKey = MOMO_DEFAULT_SECRET_KEY;
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("partner_code") && !json.get("partner_code").asText().isBlank()) partnerCode = json.get("partner_code").asText().trim();
                if (json.has("access_key") && !json.get("access_key").asText().isBlank()) accessKey = json.get("access_key").asText().trim();
                if (json.has("secret_key") && !json.get("secret_key").asText().isBlank()) secretKey = json.get("secret_key").asText().trim();
                else if (json.has("secretKey") && !json.get("secretKey").asText().isBlank()) secretKey = json.get("secretKey").asText().trim();
            } catch (Exception ignored) {
            }
        }
        String amount = String.valueOf((donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO).longValue());
        String extraData = "";
        String resultCode = thanhCong ? "0" : "1006";
        String message = thanhCong ? "Successful." : "Giao dich bi huy boi nguoi dung.";
        String orderInfo = "Thanh toan don hang #" + donHang.getMaDonHang() + " qua Vi MoMo";
        String orderType = "momo_wallet";
        String payType = "qr";
        String requestId = "REQ_" + System.currentTimeMillis();
        String responseTime = String.valueOf(System.currentTimeMillis());
        String transId = String.valueOf(System.currentTimeMillis() % 1000000000L);

        String rawSignature = "accessKey=" + accessKey
                + "&amount=" + amount
                + "&extraData=" + extraData
                + "&message=" + message
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&orderType=" + orderType
                + "&partnerCode=" + partnerCode
                + "&payType=" + payType
                + "&requestId=" + requestId
                + "&responseTime=" + responseTime
                + "&resultCode=" + resultCode
                + "&transId=" + transId;
        String signature = CryptoUtils.hmacSHA256(secretKey, rawSignature);

        return returnBaseUrl
                + "?accessKey=" + URLEncoderWrapper(accessKey)
                + "&amount=" + amount
                + "&extraData=" + URLEncoderWrapper(extraData)
                + "&message=" + URLEncoderWrapper(message)
                + "&orderId=" + URLEncoderWrapper(orderId)
                + "&maDonHang=" + URLEncoderWrapper(donHang.getMaDonHang())
                + "&orderInfo=" + URLEncoderWrapper(orderInfo)
                + "&orderType=" + orderType
                + "&partnerCode=" + URLEncoderWrapper(partnerCode)
                + "&payType=" + payType
                + "&requestId=" + URLEncoderWrapper(requestId)
                + "&responseTime=" + responseTime
                + "&resultCode=" + resultCode
                + "&transId=" + transId
                + "&signature=" + signature;
    }

    /**
     * Xác thực chữ ký số webhook IPN / Return URL từ MoMo (US20 - Tiêu chí 2).
     */
    public boolean xacThucChuKy(Map<String, String> params, String secretKey) {
        return xacThucChuKy(params, secretKey, null);
    }

    /**
     * Xác thực chữ ký số webhook IPN / Return URL từ MoMo.
     * MoMo Sandbox/Production thực tế không gửi {@code accessKey} về Return URL nên fallback về cấu hình cổng.
     */
    public boolean xacThucChuKy(Map<String, String> params, String secretKey, String configuredAccessKey) {
        if (params == null || params.isEmpty()) {
            return false;
        }

        String signature = params.get("signature");
        if (signature == null || signature.isBlank()) {
            return false;
        }

        String secret = (secretKey != null && !secretKey.isBlank()) ? secretKey : MOMO_DEFAULT_SECRET_KEY;

        String paramAccessKey = params.get("accessKey");
        String accessKey = (paramAccessKey != null && !paramAccessKey.isBlank())
                ? paramAccessKey
                : ((configuredAccessKey != null && !configuredAccessKey.isBlank()) ? configuredAccessKey : "");
        String amount = params.getOrDefault("amount", "");
        String extraData = params.getOrDefault("extraData", "");
        String message = params.getOrDefault("message", "");
        String orderId = params.getOrDefault("orderId", "");
        String orderInfo = params.getOrDefault("orderInfo", "");
        String orderType = params.getOrDefault("orderType", "");
        String partnerCode = params.getOrDefault("partnerCode", "");
        String payType = params.getOrDefault("payType", "");
        String requestId = params.getOrDefault("requestId", "");
        String responseTime = params.getOrDefault("responseTime", "");
        String resultCode = params.getOrDefault("resultCode", "");
        String transId = params.getOrDefault("transId", "");

        String rawSignature = "accessKey=" + accessKey
                + "&amount=" + amount
                + "&extraData=" + extraData
                + "&message=" + message
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&orderType=" + orderType
                + "&partnerCode=" + partnerCode
                + "&payType=" + payType
                + "&requestId=" + requestId
                + "&responseTime=" + responseTime
                + "&resultCode=" + resultCode
                + "&transId=" + transId;

        String calculated = CryptoUtils.hmacSHA256(secret, rawSignature);
        return calculated.equalsIgnoreCase(signature);
    }

    private String URLEncoderWrapper(String val) {
        try {
            return java.net.URLEncoder.encode(val, java.nio.charset.StandardCharsets.UTF_8.toString());
        } catch (Exception e) {
            return val;
        }
    }
}
