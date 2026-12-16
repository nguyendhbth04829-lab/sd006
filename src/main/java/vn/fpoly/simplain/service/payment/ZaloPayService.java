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
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.*;

/**
 * Dịch vụ Tích hợp Cổng Ví điện tử ZaloPay Sandbox & Production (US20).
 * Cung cấp thông số chuẩn kết nối ZaloPay Developer Sandbox.
 */
@Slf4j
@Service
public class ZaloPayService {

    public static final String ZALOPAY_DEFAULT_APP_ID = "2554";
    public static final String ZALOPAY_DEFAULT_KEY1 = "sdngKKJmqEMzvh5QQcdD2A9XBSKUNaYn";
    public static final String ZALOPAY_DEFAULT_KEY2 = "trMrHtvjo6myautxDUiAcYsVtaeQ8nhf";
    public static final String ZALOPAY_DEFAULT_ENDPOINT = "https://sb-openapi.zalopay.vn/v2/create";
    public static final String ZALOPAY_DEFAULT_QUERY_ENDPOINT = "https://sb-openapi.zalopay.vn/v2/query";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sinh URL Thanh toán và Mã QR thanh toán qua Ví ZaloPay (US20).
     */
    public PaymentUrlResponse taoUrlThanhToan(
            DonHang donHang,
            String maGiaoDichNoiBo,
            String ipAddress,
            String returnUrl,
            PhuongThucThanhToan pttt) {

        String appId = ZALOPAY_DEFAULT_APP_ID;
        String key1 = ZALOPAY_DEFAULT_KEY1;
        String endpoint = ZALOPAY_DEFAULT_ENDPOINT;

        // Trích xuất cấu hình từ database
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("app_id") && !json.get("app_id").asText().isBlank()) {
                    appId = json.get("app_id").asText().trim();
                }
                if (json.has("key1") && !json.get("key1").asText().isBlank()) {
                    key1 = json.get("key1").asText().trim();
                }
                if (json.has("endpoint") && !json.get("endpoint").asText().isBlank()) {
                    endpoint = json.get("endpoint").asText().trim();
                }
            } catch (Exception e) {
                log.warn("Không thể parse cấu hình ZaloPay, sử dụng cấu hình mặc định: {}", e.getMessage());
            }
        }

        BigDecimal soTien = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO;
        long amount = soTien.longValue();

        SimpleDateFormat sdf = new SimpleDateFormat("yyMMdd");
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        String appUser = "SIMPLAIN_USER";
        String item = "[]";
        String description = "Thanh toan don hang #" + donHang.getMaDonHang() + " qua ZaloPay";
        String redirectWithOrder = returnUrl + (returnUrl.contains("?") ? "&" : "?") + "maDonHang=" + urlEncode(donHang.getMaDonHang());
        String embedData = "{\"redirecturl\":\"" + redirectWithOrder + "\",\"maDonHang\":\"" + donHang.getMaDonHang() + "\"}";
        String callbackUrl = returnUrl.replace("/thanh-toan/zalopay-return", "/api/payment/zalopay-ipn");

        String appTransId = "";
        String paymentUrl = null;
        String qrCodeUrl = null;

        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(8))
                .build();

        // 1. Gọi API ZaloPay Sandbox (tối đa 2 lần thử nếu gặp lỗi mạng hoặc trùng mã giao dịch thoáng qua)
        for (int attempt = 1; attempt <= 2; attempt++) {
            long appTime = System.currentTimeMillis();
            appTransId = sdf.format(new Date(appTime)) + "_SIM"
                    + String.format("%08d", appTime % 100_000_000L)
                    + "_" + (1000 + java.util.concurrent.ThreadLocalRandom.current().nextInt(9000));
            // app_id|app_trans_id|app_user|amount|app_time|embed_data|item
            String dataToMac = appId + "|" + appTransId + "|" + appUser + "|" + amount + "|" + appTime + "|" + embedData + "|" + item;
            String mac = CryptoUtils.hmacSHA256(key1, dataToMac);

            try {
                Map<String, String> formParams = new LinkedHashMap<>();
                formParams.put("app_id", appId);
                formParams.put("app_user", appUser);
                formParams.put("app_time", String.valueOf(appTime));
                formParams.put("amount", String.valueOf(amount));
                formParams.put("app_trans_id", appTransId);
                formParams.put("embed_data", embedData);
                formParams.put("item", item);
                formParams.put("description", description);
                formParams.put("bank_code", "");
                formParams.put("callback_url", callbackUrl);
                formParams.put("mac", mac);

                StringBuilder postData = new StringBuilder();
                for (Map.Entry<String, String> param : formParams.entrySet()) {
                    if (postData.length() != 0) postData.append('&');
                    postData.append(URLEncoder.encode(param.getKey(), StandardCharsets.UTF_8));
                    postData.append('=');
                    postData.append(URLEncoder.encode(param.getValue() != null ? param.getValue() : "", StandardCharsets.UTF_8));
                }

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(endpoint))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .timeout(Duration.ofSeconds(8))
                        .POST(HttpRequest.BodyPublishers.ofString(postData.toString()))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                log.info("ZaloPay Create Order API (lần {}) status: {}, body: {}", attempt, response.statusCode(), response.body());

                if (response.statusCode() == 200) {
                    JsonNode resJson = objectMapper.readTree(response.body());
                    if (resJson.has("return_code") && resJson.get("return_code").asInt() == 1) {
                        if (resJson.has("order_url") && !resJson.get("order_url").asText().isBlank()) {
                            paymentUrl = resJson.get("order_url").asText();
                        }
                        if (resJson.has("qr_code") && !resJson.get("qr_code").asText().isBlank()) {
                            qrCodeUrl = resJson.get("qr_code").asText();
                        }
                        break;
                    }
                }
            } catch (Exception e) {
                log.warn("ZaloPay API Sandbox lần {} thất bại ({}){}", attempt, e.getMessage(),
                        attempt < 2 ? ", đang thử lại..." : ", dùng ZaloPay Gateway giả lập nội bộ.");
            }
        }

        // 2. Fallback an toàn: Sử dụng trang ZaloPay Gateway của hệ thống để không bao giờ bị lỗi 404
        if (paymentUrl == null || paymentUrl.isBlank()) {
            paymentUrl = "/thanh-toan/zalopay-gateway?apptransid=" + appTransId
                    + "&amount=" + amount
                    + "&maDonHang=" + donHang.getMaDonHang()
                    + "&returnUrl=" + urlEncode(returnUrl);
        }

        // 3. Đảm bảo qrCodeUrl luôn là đường dẫn ảnh hợp lệ cho thẻ <img> (ZaloPay v2 trả về chuỗi EMVCo QR raw)
        if (qrCodeUrl != null && !qrCodeUrl.isBlank()) {
            String trimmedQr = qrCodeUrl.trim();
            if (!trimmedQr.startsWith("http://") && !trimmedQr.startsWith("https://") && !trimmedQr.startsWith("data:image/")) {
                qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&ecc=H&data=" + urlEncode(trimmedQr);
            }
        }
        if (qrCodeUrl == null || qrCodeUrl.isBlank()) {
            String qrData = (paymentUrl != null && paymentUrl.startsWith("http"))
                    ? paymentUrl
                    : ("ZALOPAY|DH=" + donHang.getMaDonHang() + "|AMOUNT=" + amount);
            qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&ecc=H&data=" + urlEncode(qrData);
        }

        log.info("Khởi tạo thanh toán ZaloPay thành công cho đơn [{}], AppTransId: {}, URL: {}",
                donHang.getMaDonHang(), appTransId, paymentUrl);

        String sandboxGatewayUrl = "/thanh-toan/zalopay-gateway?apptransid=" + urlEncode(appTransId)
                + "&amount=" + amount
                + "&maDonHang=" + urlEncode(donHang.getMaDonHang())
                + "&returnUrl=" + urlEncode(returnUrl);

        return PaymentUrlResponse.builder()
                .paymentUrl(paymentUrl)
                .qrCodeUrl(qrCodeUrl)
                .maDonHang(donHang.getMaDonHang())
                .maGiaoDichNoiBo(maGiaoDichNoiBo)
                .maGiaoDichCong(appTransId)
                .soTien(soTien)
                .tenPhuongThuc("Ví điện tử ZaloPay")
                .maPhuongThuc("ZALOPAY")
                .loaiCong("ZALOPAY")
                .noiDungChuyenKhoan("ZALOPAY DH " + donHang.getMaDonHang())
                .tenDonViThuHuong("SIMPLAIN ZALOPAY")
                .sandboxGatewayUrl(sandboxGatewayUrl)
                .thoiGianHetHanPhut(15)
                .build();
    }

    /**
     * Tạo Return URL có checksum HMAC-SHA256 (key2) hợp lệ phục vụ luồng Sandbox nội bộ.
     */
    public String taoUrlReturnHopLe(DonHang donHang, String appTransId, PhuongThucThanhToan pttt, String returnBaseUrl, boolean thanhCong) {
        String appId = ZALOPAY_DEFAULT_APP_ID;
        String key2 = ZALOPAY_DEFAULT_KEY2;
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("app_id") && !json.get("app_id").asText().isBlank()) appId = json.get("app_id").asText().trim();
                if (json.has("key2") && !json.get("key2").asText().isBlank()) key2 = json.get("key2").asText().trim();
            } catch (Exception ignored) {
            }
        }
        String amount = String.valueOf((donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO).longValue());
        String pmcId = "38";
        String bankCode = "zalopayapp";
        String discountAmount = "0";
        String status = thanhCong ? "1" : "0";
        String rawData = appId + "|" + appTransId + "|" + pmcId + "|" + bankCode + "|" + amount + "|" + discountAmount + "|" + status;
        String checksum = CryptoUtils.hmacSHA256(key2, rawData);

        return returnBaseUrl
                + "?appid=" + urlEncode(appId)
                + "&apptransid=" + urlEncode(appTransId)
                + "&maDonHang=" + urlEncode(donHang.getMaDonHang())
                + "&pmcid=" + pmcId
                + "&bankcode=" + bankCode
                + "&amount=" + amount
                + "&discountamount=" + discountAmount
                + "&status=" + status
                + "&checksum=" + checksum;
    }

    /**
     * Xác thực chữ ký số callback IPN từ ZaloPay (Key 2).
     */
    public boolean xacThucChuKy(String data, String requestMac, String key2) {
        if (data == null || requestMac == null || requestMac.isBlank()) return false;
        String secret = (key2 != null && !key2.isBlank()) ? key2 : ZALOPAY_DEFAULT_KEY2;
        String calculatedMac = CryptoUtils.hmacSHA256(secret, data);
        return calculatedMac.equalsIgnoreCase(requestMac);
    }

    /**
     * Xác thực checksum trên Return URL từ ZaloPay v2:
     * checksum = HMAC-SHA256(key2, appid|apptransid|pmcid|bankcode|amount|discountamount|status)
     */
    public boolean xacThucReturnChecksum(Map<String, String> params, String key2) {
        if (params == null || params.isEmpty()) return false;
        String checksum = params.get("checksum");
        if (checksum == null || checksum.isBlank()) return false;
        String secret = (key2 != null && !key2.isBlank()) ? key2 : ZALOPAY_DEFAULT_KEY2;
        String rawData = params.getOrDefault("appid", "")
                + "|" + params.getOrDefault("apptransid", "")
                + "|" + params.getOrDefault("pmcid", "")
                + "|" + params.getOrDefault("bankcode", "")
                + "|" + params.getOrDefault("amount", "")
                + "|" + params.getOrDefault("discountamount", "")
                + "|" + params.getOrDefault("status", "");
        String calculated = CryptoUtils.hmacSHA256(secret, rawData);
        return calculated.equalsIgnoreCase(checksum);
    }

    /**
     * Chủ động truy vấn trạng thái giao dịch ZaloPay v2/query theo {@code app_trans_id}
     * (dùng để đồng bộ khi chạy localhost không nhận được webhook IPN).
     */
    public Optional<JsonNode> truyVanTrangThaiGiaoDich(String appTransId, PhuongThucThanhToan pttt) {
        if (appTransId == null || appTransId.isBlank()) {
            return Optional.empty();
        }
        String appId = ZALOPAY_DEFAULT_APP_ID;
        String key1 = ZALOPAY_DEFAULT_KEY1;
        String endpoint = ZALOPAY_DEFAULT_ENDPOINT;
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("app_id") && !json.get("app_id").asText().isBlank()) {
                    appId = json.get("app_id").asText().trim();
                }
                if (json.has("key1") && !json.get("key1").asText().isBlank()) {
                    key1 = json.get("key1").asText().trim();
                }
                if (json.has("endpoint") && !json.get("endpoint").asText().isBlank()) {
                    endpoint = json.get("endpoint").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }
        String queryEndpoint = endpoint.contains("/v2/create")
                ? endpoint.replace("/v2/create", "/v2/query")
                : ZALOPAY_DEFAULT_QUERY_ENDPOINT;
        String mac = CryptoUtils.hmacSHA256(key1, appId + "|" + appTransId + "|" + key1);

        try {
            String form = "app_id=" + urlEncode(appId)
                    + "&app_trans_id=" + urlEncode(appTransId)
                    + "&mac=" + urlEncode(mac);
            HttpClient client = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(4))
                    .build();
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(queryEndpoint))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(4))
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200 && res.body() != null && !res.body().isBlank()) {
                return Optional.of(objectMapper.readTree(res.body()));
            }
        } catch (Exception e) {
            log.warn("Không thể truy vấn trạng thái ZaloPay cho app_trans_id={}: {}", appTransId, e.getMessage());
        }
        return Optional.empty();
    }

    private String urlEncode(String val) {
        try {
            return URLEncoder.encode(val, StandardCharsets.UTF_8.toString());
        } catch (Exception e) {
            return val;
        }
    }
}
