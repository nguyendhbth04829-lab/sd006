package vn.fpoly.simplain.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.PaymentUrlResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.payment.MoMoService;
import vn.fpoly.simplain.service.payment.ShopeePayService;
import vn.fpoly.simplain.service.payment.VNPayService;
import vn.fpoly.simplain.service.payment.ZaloPayService;
import vn.fpoly.simplain.util.CryptoUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Dịch vụ xử lý Giao dịch thanh toán & Tích hợp Cổng thanh toán (US20).
 * - Tiêu chí 1: Generate URL quét QR (VNPay / MoMo).
 * - Tiêu chí 2: Xử lý IPN Webhook trả về từ ngân hàng (Xác thực chữ ký, Idempotent).
 * - Tiêu chí 3: Lưu giao_dich_thanh_toan.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GiaoDichThanhToanService {

    public static final String TRANG_THAI_CHO = "CHO_THANH_TOAN";
    public static final String TRANG_THAI_THANH_CONG = "THANH_CONG";
    public static final String TRANG_THAI_THAT_BAI = "THAT_BAI";
    public static final String TRANG_THAI_DA_HUY = "DA_HUY";

    private final GiaoDichThanhToanRepository giaoDichRepository;
    private final DonHangRepository donHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final VNPayService vnPayService;
    private final MoMoService moMoService;
    private final ZaloPayService zaloPayService;
    private final ShopeePayService shopeePayService;
    private final LoyaltyHoiVienService loyaltyHoiVienService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private void khoaDonHang(DonHang dh) {
        if (entityManager != null && dh != null && entityManager.contains(dh)) {
            entityManager.flush();
            entityManager.refresh(dh, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
    }

    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Value("${simplain.sepay.api-key:SIMPLAIN_SEPAY_2026}")
    private String sepayApiKey;

    /**
     * Tạo hoặc lấy giao dịch thanh toán khởi tạo cho đơn hàng (US20 - Tiêu chí 3).
     */
    @Transactional
    public GiaoDichThanhToan khoiTaoGiaoDich(DonHang donHang, PhuongThucThanhToan pttt) {
        if (donHang == null || pttt == null) {
            throw new IllegalArgumentException("Đơn hàng hoặc phương thức thanh toán không hợp lệ!");
        }

        // Kiểm tra xem đã có giao dịch đang chờ cho đơn hàng này chưa
        Optional<GiaoDichThanhToan> existing = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId());
        if (existing.isPresent() && TRANG_THAI_CHO.equals(existing.get().getTrangThai())) {
            return existing.get();
        }

        String maGiaoDichNoiBo = "TXN_" + donHang.getMaDonHang() + "_" + (System.currentTimeMillis() % 100000);

        GiaoDichThanhToan giaoDich = GiaoDichThanhToan.builder()
                .donHang(donHang)
                .phuongThucThanhToan(pttt)
                .maGiaoDichNoiBo(maGiaoDichNoiBo)
                .soTien(donHang.getTongThanhToan())
                .trangThai(TRANG_THAI_CHO)
                .ngayTao(LocalDateTime.now())
                .build();

        return giaoDichRepository.save(giaoDich);
    }

    /**
     * Sinh URL Thanh toán và mã QR tương ứng theo phương thức khách hàng chọn (US20 - Tiêu chí 1).
     */
    @Transactional
    public PaymentUrlResponse taoUrlThanhToanVaQr(DonHang donHang, HttpServletRequest request) {
        PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan();
        if (pttt == null && donHang.getId() != null) {
            // Đọc lại từ database nếu entity chưa nạp
            DonHang dhDb = donHangRepository.findById(donHang.getId()).orElse(null);
            if (dhDb != null) pttt = dhDb.getPhuongThucThanhToan();
        }

        if (pttt == null) {
            pttt = phuongThucThanhToanRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("Hệ thống chưa cấu hình phương thức thanh toán!"));
        }

        GiaoDichThanhToan giaoDich = khoiTaoGiaoDich(donHang, pttt);

        // Lấy Base URL của ứng dụng
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();
        String baseUrl = scheme + "://" + serverName + (serverPort == 80 || serverPort == 443 ? "" : ":" + serverPort);

        String ipAddress = layIpClient(request);
        String maPt = pttt.getMaPhuongThuc() != null ? pttt.getMaPhuongThuc().toUpperCase() : "";

        if (maPt.contains("VNPAY") || "VNPAY".equalsIgnoreCase(pttt.getLoaiCong())) {
            String returnUrl = baseUrl + "/thanh-toan/vnpay-return";
            return vnPayService.taoUrlThanhToan(donHang, giaoDich.getMaGiaoDichNoiBo(), ipAddress, returnUrl, pttt);
        } else if (maPt.contains("MOMO") || "MOMO".equalsIgnoreCase(pttt.getLoaiCong())) {
            String returnUrl = baseUrl + "/thanh-toan/momo-return";
            return moMoService.taoUrlThanhToan(donHang, giaoDich.getMaGiaoDichNoiBo(), ipAddress, returnUrl, pttt);
        } else if (maPt.contains("ZALO") || "ZALOPAY".equalsIgnoreCase(pttt.getLoaiCong())) {
            String returnUrl = baseUrl + "/thanh-toan/zalopay-return";
            PaymentUrlResponse zaloRes = zaloPayService.taoUrlThanhToan(donHang, giaoDich.getMaGiaoDichNoiBo(), ipAddress, returnUrl, pttt);
            if (zaloRes.getMaGiaoDichCong() != null && !zaloRes.getMaGiaoDichCong().isBlank()) {
                giaoDich.setMaGiaoDichCong(zaloRes.getMaGiaoDichCong());
                giaoDichRepository.save(giaoDich);
            }
            return zaloRes;
        } else if (maPt.contains("SHOPEE") || "SHOPEEPAY".equalsIgnoreCase(pttt.getLoaiCong())) {
            String returnUrl = baseUrl + "/thanh-toan/shopeepay-return";
            return shopeePayService.taoUrlThanhToan(donHang, giaoDich.getMaGiaoDichNoiBo(), ipAddress, returnUrl, pttt);
        } else {
            // Chuyển khoản VietQR / QR Pay (mặc định VietinBank)
            String bankBin = "970415";
            String bankName = "VietinBank";
            String bankAccount = "106886470388";
            String accountName = "DO HUU BAO NGUYEN";
            String branch = "CN TP HA NOI - HOI SO";
            String transferSyntax = "DH " + donHang.getMaDonHang();
            String backupQrUrl = "/uploads/qr-vietinbank-shop.jpg";

            if (pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
                try {
                    com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                    if (json.has("maNganHang") && !json.get("maNganHang").asText().isBlank()) {
                        bankBin = json.get("maNganHang").asText().trim();
                    }
                    if (json.has("tenNganHang") && !json.get("tenNganHang").asText().isBlank()) {
                        bankName = json.get("tenNganHang").asText().trim();
                    }
                    if (json.has("soTaiKhoan") && !json.get("soTaiKhoan").asText().isBlank()) {
                        bankAccount = json.get("soTaiKhoan").asText().trim();
                    }
                    if (json.has("tenChuTaiKhoan") && !json.get("tenChuTaiKhoan").asText().isBlank()) {
                        accountName = json.get("tenChuTaiKhoan").asText().trim();
                    }
                    if (json.has("chiNhanh") && !json.get("chiNhanh").asText().isBlank()) {
                        branch = json.get("chiNhanh").asText().trim();
                    }
                    if (json.has("cuPhapChuyenKhoan") && !json.get("cuPhapChuyenKhoan").asText().isBlank()) {
                        transferSyntax = json.get("cuPhapChuyenKhoan").asText().replace("{maDonHang}", donHang.getMaDonHang()).trim();
                    }
                    if (json.has("qrCodeUrl") && !json.get("qrCodeUrl").asText().isBlank()) {
                        backupQrUrl = json.get("qrCodeUrl").asText().trim();
                    }
                } catch (Exception e) {
                    log.warn("Không thể giải mã cấu hình VietQR từ database: {}", e.getMessage());
                }
            }

            String encodedAccountName = java.net.URLEncoder.encode(accountName, java.nio.charset.StandardCharsets.UTF_8);
            String encodedSyntax = java.net.URLEncoder.encode(transferSyntax, java.nio.charset.StandardCharsets.UTF_8);

            long amountVal = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
            String qrUrl = "https://img.vietqr.io/image/" + bankBin + "-" + bankAccount + "-qr_only.png"
                    + "?amount=" + amountVal
                    + "&addInfo=" + encodedSyntax
                    + "&accountName=" + encodedAccountName;

            String sandboxGatewayUrl = "/thanh-toan/qrpay-gateway?txnRef="
                    + java.net.URLEncoder.encode(giaoDich.getMaGiaoDichNoiBo(), java.nio.charset.StandardCharsets.UTF_8)
                    + "&amount=" + amountVal
                    + "&maDonHang=" + java.net.URLEncoder.encode(donHang.getMaDonHang(), java.nio.charset.StandardCharsets.UTF_8);

            return PaymentUrlResponse.builder()
                    .paymentUrl(sandboxGatewayUrl)
                    .qrCodeUrl(qrUrl)
                    .maDonHang(donHang.getMaDonHang())
                    .maGiaoDichNoiBo(giaoDich.getMaGiaoDichNoiBo())
                    .soTien(donHang.getTongThanhToan())
                    .tenPhuongThuc(pttt.getTenPhuongThuc())
                    .maPhuongThuc(pttt.getMaPhuongThuc())
                    .loaiCong("VIETQR")
                    .noiDungChuyenKhoan(transferSyntax)
                    .tenDonViThuHuong(accountName)
                    .sandboxGatewayUrl(sandboxGatewayUrl)
                    .maNganHang(bankBin)
                    .tenNganHang(bankName)
                    .soTaiKhoan(bankAccount)
                    .chiNhanh(branch)
                    .anhQrDuPhong(backupQrUrl)
                    .thoiGianHetHanPhut(15)
                    .build();
        }
    }

    /**
     * Đổi sang cổng thanh toán trực tuyến khác cho đơn hàng chưa thanh toán (VD: từ VNPay sang MoMo hoặc ZaloPay).
     */
    @Transactional
    public PhuongThucThanhToan doiCongThanhToan(DonHang donHang, Long phuongThucMoiId) {
        khoaDonHang(donHang);
        if (!donHangCoTheXacNhanThanhToan(donHang)) {
            throw new IllegalStateException("Đơn hàng đã thanh toán hoặc không còn ở trạng thái cho phép đổi cổng!");
        }
        PhuongThucThanhToan ptttMoi = phuongThucThanhToanRepository.findById(phuongThucMoiId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phương thức thanh toán đã chọn!"));

        String maMoi = ptttMoi.getMaPhuongThuc() != null ? ptttMoi.getMaPhuongThuc().toUpperCase() : "";
        boolean laCongOnlineHopLe = Boolean.TRUE.equals(ptttMoi.getKichHoat())
                && Boolean.TRUE.equals(ptttMoi.getLaTrucTuyen())
                && !"COD".equals(maMoi) && !"TIEN_MAT".equals(maMoi) && !"TAI_QUAY".equals(maMoi);
        if (!laCongOnlineHopLe) {
            throw new IllegalArgumentException("Phương thức thanh toán này hiện không hỗ trợ thanh toán trực tuyến hoặc đang tạm tắt!");
        }

        PhuongThucThanhToan ptttCu = donHang.getPhuongThucThanhToan();
        if (ptttCu == null || !ptttCu.getId().equals(ptttMoi.getId())) {
            giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).ifPresent(gd -> {
                if (TRANG_THAI_CHO.equals(gd.getTrangThai())) {
                    gd.setTrangThai(TRANG_THAI_DA_HUY);
                    giaoDichRepository.save(gd);
                }
            });
            donHang.setPhuongThucThanhToan(ptttMoi);
            donHangRepository.save(donHang);
        }
        return ptttMoi;
    }

    /**
     * Tạo Return URL có chữ ký số hợp lệ cho luồng xác nhận cổng Sandbox nội bộ (chỉ dùng khi bật simulation).
     */
    @Transactional(readOnly = true)
    public String taoUrlReturnSandboxHopLe(String cong, String maDonHang, String maGiaoDich, String baseUrl, boolean thanhCong) {
        DonHang donHang = donHangRepository.findByMaDonHang(maDonHang)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng #" + maDonHang));
        PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan();
        String congChuan = cong != null ? cong.trim().toUpperCase() : "";

        if ("VNPAY".equals(congChuan)) {
            String txnRef = (maGiaoDich != null && !maGiaoDich.isBlank())
                    ? maGiaoDich
                    : giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                            .map(GiaoDichThanhToan::getMaGiaoDichNoiBo)
                            .orElse(donHang.getMaDonHang());
            return vnPayService.taoUrlReturnHopLe(donHang, txnRef, pttt, baseUrl + "/thanh-toan/vnpay-return", thanhCong);
        } else if ("MOMO".equals(congChuan)) {
            String orderId = (maGiaoDich != null && !maGiaoDich.isBlank())
                    ? maGiaoDich
                    : giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                            .map(GiaoDichThanhToan::getMaGiaoDichNoiBo)
                            .orElse(donHang.getMaDonHang());
            return moMoService.taoUrlReturnHopLe(donHang, orderId, pttt, baseUrl + "/thanh-toan/momo-return", thanhCong);
        } else if ("ZALOPAY".equals(congChuan)) {
            String appTransId = (maGiaoDich != null && !maGiaoDich.isBlank())
                    ? maGiaoDich
                    : giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                            .map(GiaoDichThanhToan::getMaGiaoDichCong)
                            .orElse(donHang.getMaDonHang());
            return zaloPayService.taoUrlReturnHopLe(donHang, appTransId, pttt, baseUrl + "/thanh-toan/zalopay-return", thanhCong);
        } else if ("SHOPEEPAY".equals(congChuan)) {
            String orderId = (maGiaoDich != null && !maGiaoDich.isBlank())
                    ? maGiaoDich
                    : giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                            .map(GiaoDichThanhToan::getMaGiaoDichNoiBo)
                            .orElse(donHang.getMaDonHang());
            return shopeePayService.taoUrlReturnHopLe(donHang, orderId, pttt, baseUrl + "/thanh-toan/shopeepay-return", thanhCong);
        } else if (!congChuan.isEmpty()) {
            String txnRef = (maGiaoDich != null && !maGiaoDich.isBlank())
                    ? maGiaoDich
                    : giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                            .map(GiaoDichThanhToan::getMaGiaoDichNoiBo)
                            .orElse(donHang.getMaDonHang());
            String amount = String.valueOf((donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO).longValue());
            String transId = "QRPAY_" + (System.currentTimeMillis() % 1000000000L);
            String resultCode = thanhCong ? "0" : "1006";
            String responseTime = String.valueOf(System.currentTimeMillis());
            String rawData = txnRef + "|" + donHang.getMaDonHang() + "|" + amount + "|" + transId + "|" + resultCode + "|" + responseTime;
            String signature = CryptoUtils.hmacSHA256(layQrPaySecret(), rawData);
            String message = thanhCong ? "Xác nhận chuyển khoản QR Pay thành công." : "Khách hàng đã hủy giao dịch QR Pay.";
            return baseUrl + "/thanh-toan/qrpay-return"
                    + "?txnRef=" + java.net.URLEncoder.encode(txnRef, java.nio.charset.StandardCharsets.UTF_8)
                    + "&maDonHang=" + java.net.URLEncoder.encode(donHang.getMaDonHang(), java.nio.charset.StandardCharsets.UTF_8)
                    + "&amount=" + amount
                    + "&transId=" + java.net.URLEncoder.encode(transId, java.nio.charset.StandardCharsets.UTF_8)
                    + "&resultCode=" + resultCode
                    + "&message=" + java.net.URLEncoder.encode(message, java.nio.charset.StandardCharsets.UTF_8)
                    + "&responseTime=" + responseTime
                    + "&signature=" + signature;
        }
        throw new IllegalArgumentException("Cổng thanh toán không hợp lệ: " + cong);
    }

    /**
     * Xử lý IPN Webhook trả về từ VNPay (US20 - Tiêu chí 2).
     * Đảm bảo Idempotent, xác thực HMAC-SHA512 checksum và cập nhật giao_dich_thanh_toan.
     */
    @Transactional
    public Map<String, String> xuLyIpnVNPay(Map<String, String> vnpParams) {
        Map<String, String> response = new HashMap<>();

        // 1. Kiểm tra tham số cơ bản
        String vnpTxnRef = vnpParams.get("vnp_TxnRef");
        String vnpAmountStr = vnpParams.get("vnp_Amount");
        String vnpResponseCode = vnpParams.get("vnp_ResponseCode");
        String vnpTransactionNo = vnpParams.get("vnp_TransactionNo");

        if (vnpTxnRef == null || vnpAmountStr == null || vnpResponseCode == null) {
            response.put("RspCode", "99");
            response.put("Message", "Dữ liệu webhook thiếu tham số bắt buộc");
            return response;
        }

        // 2. Tìm giao dịch hoặc đơn hàng tương ứng
        GiaoDichThanhToan giaoDich = giaoDichRepository.findByMaGiaoDichNoiBo(vnpTxnRef)
                .orElse(null);

        DonHang donHang = null;
        if (giaoDich != null) {
            donHang = giaoDich.getDonHang();
        } else {
            // Thử tìm theo mã đơn hàng
            donHang = donHangRepository.findByMaDonHang(vnpTxnRef).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }

        if (donHang == null) {
            response.put("RspCode", "01");
            response.put("Message", "Order not found");
            log.warn("VNPay IPN: Không tìm thấy đơn hàng với vnp_TxnRef: {}", vnpTxnRef);
            return response;
        }

        // 3. Xác thực chữ ký số Checksum HMAC-SHA512
        PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan();
        String hashSecret = layHashSecretVNPay(pttt);

        boolean signatureValid = vnPayService.xacThucChuKy(vnpParams, hashSecret);
        if (!signatureValid) {
            response.put("RspCode", "97");
            response.put("Message", "Invalid Checksum");
            log.error("VNPay IPN: Sai chữ ký bảo mật cho đơn: {}", vnpTxnRef);
            return response;
        }

        // 4. Kiểm tra số tiền thanh toán (VNPay nhân 100)
        long vnpAmount = Long.parseLong(vnpAmountStr);
        BigDecimal amountInVnd = new BigDecimal(vnpAmount).divide(new BigDecimal(100));
        if (donHang.getTongThanhToan().compareTo(amountInVnd) != 0) {
            response.put("RspCode", "04");
            response.put("Message", "Invalid Amount");
            log.warn("VNPay IPN: Số tiền không khớp! Đơn: {}, VNPay: {}", donHang.getTongThanhToan(), amountInVnd);
            return response;
        }

        khoaDonHang(donHang);

        // 5. Kiểm tra Idempotent: Nếu đơn hàng đã hoàn thành hoặc đang xử lý, không lặp lại
        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai())) {
            response.put("RspCode", "02");
            response.put("Message", "Order already confirmed");
            return response;
        }

        // 6. Cập nhật giao_dich_thanh_toan (Tiêu chí 3)
        boolean isSuccess = "00".equals(vnpResponseCode);
        if (isSuccess && !donHangCoTheXacNhanThanhToan(donHang)) {
            response.put("RspCode", "02");
            response.put("Message", "Order state does not allow payment confirmation");
            return response;
        }

        if (giaoDich == null) {
            giaoDich = GiaoDichThanhToan.builder()
                    .donHang(donHang)
                    .phuongThucThanhToan(pttt != null ? pttt : phuongThucThanhToanRepository.findAll().get(0))
                    .maGiaoDichNoiBo(vnpTxnRef)
                    .soTien(amountInVnd)
                    .ngayTao(LocalDateTime.now())
                    .build();
        }

        giaoDich.setMaGiaoDichCong(vnpTransactionNo);
        giaoDich.setTrangThai(isSuccess ? TRANG_THAI_THANH_CONG : TRANG_THAI_THAT_BAI);
        try {
            giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(vnpParams));
        } catch (Exception e) {
            giaoDich.setDuLieuPhanHoi(vnpParams.toString());
        }
        giaoDichRepository.save(giaoDich);

        // 7. Cập nhật trạng thái đơn hàng nếu thanh toán thành công (có bảo vệ máy trạng thái)
        if (isSuccess && donHangCoTheXacNhanThanhToan(donHang)) {
            TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                    .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
            if (ttDangXuLy != null) {
                donHang.setTrangThaiDonHang(ttDangXuLy);
                donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
                donHang.setNgayThanhToan(LocalDateTime.now());
                donHangRepository.save(donHang);
            }
            log.info("VNPay IPN: Xác nhận thanh toán thành công đơn hàng #{}, Số tiền: {}đ",
                    donHang.getMaDonHang(), amountInVnd);
        } else if (!isSuccess) {
            log.warn("VNPay IPN: Thanh toán thất bại cho đơn #{}, Mã lỗi: {}",
                    donHang.getMaDonHang(), vnpResponseCode);
        }

        response.put("RspCode", "00");
        response.put("Message", "Confirm Success");
        return response;
    }

    /**
     * Truy xuất mã đơn hàng thật từ mã giao dịch nội bộ (TXN_...), mã giao dịch cổng (app_trans_id) hoặc mã đơn hàng.
     */
    @Transactional(readOnly = true)
    public String timMaDonHangTuMaGiaoDich(String maGiaoDichHoacDonHang) {
        if (maGiaoDichHoacDonHang == null || maGiaoDichHoacDonHang.isBlank()) {
            return null;
        }
        String key = maGiaoDichHoacDonHang.trim();
        Optional<GiaoDichThanhToan> gdNoiBo = giaoDichRepository.findByMaGiaoDichNoiBo(key);
        if (gdNoiBo.isPresent() && gdNoiBo.get().getDonHang() != null) {
            return gdNoiBo.get().getDonHang().getMaDonHang();
        }
        Optional<GiaoDichThanhToan> gdCong = giaoDichRepository.findByMaGiaoDichCong(key);
        if (gdCong.isPresent() && gdCong.get().getDonHang() != null) {
            return gdCong.get().getDonHang().getMaDonHang();
        }
        Optional<DonHang> dhDirect = donHangRepository.findByMaDonHang(key);
        if (dhDirect.isPresent()) {
            return dhDirect.get().getMaDonHang();
        }
        // Fallback tách định dạng TXN_{maDonHang}_{timestamp}
        if (key.startsWith("TXN_") && key.lastIndexOf('_') > 4) {
            String extracted = key.substring(4, key.lastIndexOf('_'));
            Optional<DonHang> dhExtracted = donHangRepository.findByMaDonHang(extracted);
            if (dhExtracted.isPresent()) {
                return dhExtracted.get().getMaDonHang();
            }
        }
        return null;
    }

    /**
     * Xử lý Return URL khi người dùng thanh toán trên VNPay và được điều hướng về web (US20 - Tiêu chí 2).
     */
    @Transactional
    public boolean xuLyReturnVNPay(Map<String, String> vnpParams) {
        String vnpTxnRef = vnpParams.get("vnp_TxnRef");
        String vnpResponseCode = vnpParams.get("vnp_ResponseCode");
        String vnpTransactionNo = vnpParams.get("vnp_TransactionNo");
        String vnpAmountStr = vnpParams.get("vnp_Amount");

        if (vnpTxnRef == null || vnpResponseCode == null) {
            return false;
        }

        // Tìm giao dịch
        GiaoDichThanhToan giaoDich = giaoDichRepository.findByMaGiaoDichNoiBo(vnpTxnRef).orElse(null);
        DonHang donHang = null;
        if (giaoDich != null) {
            donHang = giaoDich.getDonHang();
        } else {
            donHang = donHangRepository.findByMaDonHang(vnpTxnRef).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }

        if (donHang == null) {
            return false;
        }

        String hashSecret = layHashSecretVNPay(donHang.getPhuongThucThanhToan());
        boolean signatureValid = vnPayService.xacThucChuKy(vnpParams, hashSecret);

        if (!signatureValid) {
            log.error("VNPay Return: Chữ ký không hợp lệ cho đơn #{}", donHang.getMaDonHang());
            return false;
        }

        // Kiểm tra số tiền khớp với đơn hàng (VNPay nhân 100)
        if (vnpAmountStr == null || vnpAmountStr.isBlank()) {
            log.warn("VNPay Return: Thiếu vnp_Amount cho đơn #{}", donHang.getMaDonHang());
            return false;
        }
        try {
            long vnpAmount = Long.parseLong(vnpAmountStr);
            BigDecimal amountInVnd = BigDecimal.valueOf(vnpAmount).divide(new BigDecimal(100));
            if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(amountInVnd) != 0) {
                log.warn("VNPay Return: Số tiền không khớp cho đơn #{}! Đơn: {}, VNPay: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), amountInVnd);
                return false;
            }
        } catch (NumberFormatException ex) {
            log.warn("VNPay Return: vnp_Amount không hợp lệ ({}) cho đơn #{}", vnpAmountStr, donHang.getMaDonHang());
            return false;
        }

        khoaDonHang(donHang);

        boolean isSuccess = "00".equals(vnpResponseCode);

        // Idempotent: nếu giao dịch đã xác nhận thành công trước đó (IPN đã chạy), không ghi đè trạng thái đơn
        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai()) && donHang.isDaThanhToan()) {
            return isSuccess;
        }

        // Không cho phép replay Return URL lên đơn đã hủy/hoàn thành/đổi trả
        if (isSuccess && !donHangCoTheXacNhanThanhToan(donHang)) {
            log.warn("VNPay Return: Bỏ qua cập nhật vì đơn #{} không còn ở trạng thái chờ thanh toán", donHang.getMaDonHang());
            return false;
        }

        // Lưu / Cập nhật giao dịch
        if (giaoDich != null) {
            giaoDich.setMaGiaoDichCong(vnpTransactionNo);
            giaoDich.setTrangThai(isSuccess ? TRANG_THAI_THANH_CONG : TRANG_THAI_THAT_BAI);
            try {
                giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(vnpParams));
            } catch (Exception ignored) {
            }
            giaoDichRepository.save(giaoDich);
        }

        // Cập nhật đơn hàng
        if (isSuccess) {
            TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                    .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
            if (ttDangXuLy != null) {
                donHang.setTrangThaiDonHang(ttDangXuLy);
                donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
                donHang.setNgayThanhToan(LocalDateTime.now());
                donHangRepository.save(donHang);
            }
        }

        return isSuccess;
    }

    /**
     * Xử lý IPN Webhook trả về từ MoMo (US20 - Tiêu chí 2).
     */
    @Transactional
    public Map<String, Object> xuLyIpnMoMo(Map<String, String> momoParams) {
        Map<String, Object> response = new HashMap<>();

        String orderId = momoParams.get("orderId");
        String resultCode = momoParams.get("resultCode");
        String transId = momoParams.get("transId");
        String amountStr = momoParams.get("amount");

        if (orderId == null || resultCode == null) {
            response.put("status", 400);
            response.put("message", "Missing required parameters");
            return response;
        }

        GiaoDichThanhToan giaoDich = giaoDichRepository.findByMaGiaoDichNoiBo(orderId).orElse(null);
        DonHang donHang = null;
        if (giaoDich != null) {
            donHang = giaoDich.getDonHang();
        } else {
            donHang = donHangRepository.findByMaDonHang(orderId).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }

        if (donHang == null) {
            response.put("status", 404);
            response.put("message", "Order not found");
            return response;
        }

        // Xác thực chữ ký MoMo bằng secret_key và access_key cấu hình trong DB (fallback mặc định nếu chưa cấu hình)
        String secretKey = laySecretKeyMoMo(donHang.getPhuongThucThanhToan());
        String accessKey = layAccessKeyMoMo(donHang.getPhuongThucThanhToan());
        boolean valid = moMoService.xacThucChuKy(momoParams, secretKey, accessKey);
        if (!valid) {
            response.put("status", 400);
            response.put("message", "Invalid signature");
            return response;
        }

        // Đối chiếu số tiền thanh toán với tổng thanh toán đơn hàng
        if (amountStr == null || amountStr.isBlank()) {
            response.put("status", 400);
            response.put("message", "Missing amount");
            return response;
        }
        try {
            BigDecimal momoAmount = new BigDecimal(amountStr.trim());
            if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(momoAmount) != 0) {
                log.warn("MoMo IPN: Số tiền không khớp cho đơn #{}! Đơn: {}, MoMo: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), momoAmount);
                response.put("status", 400);
                response.put("message", "Invalid amount");
                return response;
            }
        } catch (NumberFormatException ex) {
            response.put("status", 400);
            response.put("message", "Invalid amount format");
            return response;
        }

        khoaDonHang(donHang);

        // Idempotent
        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai())) {
            response.put("status", 200);
            response.put("message", "Order already processed");
            return response;
        }

        boolean isSuccess = "0".equals(resultCode);

        if (isSuccess && !donHangCoTheXacNhanThanhToan(donHang)) {
            response.put("status", 409);
            response.put("message", "Order state does not allow payment confirmation");
            return response;
        }

        if (giaoDich != null) {
            giaoDich.setMaGiaoDichCong(transId);
            giaoDich.setTrangThai(isSuccess ? TRANG_THAI_THANH_CONG : TRANG_THAI_THAT_BAI);
            try {
                giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(momoParams));
            } catch (Exception ignored) {
            }
            giaoDichRepository.save(giaoDich);
        }

        if (isSuccess) {
            TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                    .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
            if (ttDangXuLy != null) {
                donHang.setTrangThaiDonHang(ttDangXuLy);
                donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
                donHang.setNgayThanhToan(LocalDateTime.now());
                donHangRepository.save(donHang);
            }
        }

        response.put("status", 204);
        response.put("message", "Received");
        return response;
    }

    /**
     * Xử lý Return URL từ MoMo: Bắt buộc xác thực chữ ký HMAC-SHA256 và đối chiếu số tiền.
     */
    @Transactional
    public boolean xuLyReturnMoMo(Map<String, String> momoParams) {
        if (momoParams == null || momoParams.isEmpty()) {
            return false;
        }
        String resultCode = momoParams.get("resultCode");
        if (!"0".equals(resultCode)) {
            return false;
        }
        Map<String, Object> ipnResult = xuLyIpnMoMo(momoParams);
        Object statusObj = ipnResult.get("status");
        return Integer.valueOf(204).equals(statusObj) || Integer.valueOf(200).equals(statusObj);
    }

    /**
     * Xử lý Webhook IPN ZaloPay v2 (POST JSON: { "data": "{...}", "mac": "...", "type": 1 }).
     */
    @Transactional
    public Map<String, Object> xuLyIpnZaloPay(Map<String, Object> payload) {
        Map<String, Object> response = new HashMap<>();
        if (payload == null || payload.get("data") == null || payload.get("mac") == null) {
            response.put("return_code", -1);
            response.put("return_message", "Missing data or mac");
            return response;
        }

        String dataStr = String.valueOf(payload.get("data"));
        String reqMac = String.valueOf(payload.get("mac"));

        try {
            com.fasterxml.jackson.databind.JsonNode dataJson = objectMapper.readTree(dataStr);
            String appTransId = dataJson.has("app_trans_id") ? dataJson.get("app_trans_id").asText() : null;
            String zpTransId = dataJson.has("zp_trans_id") ? dataJson.get("zp_trans_id").asText() : null;
            BigDecimal amount = dataJson.has("amount") ? new BigDecimal(dataJson.get("amount").asText()) : null;

            String maDonHangFromEmbed = null;
            if (dataJson.has("embed_data") && !dataJson.get("embed_data").asText().isBlank()) {
                try {
                    com.fasterxml.jackson.databind.JsonNode embed = objectMapper.readTree(dataJson.get("embed_data").asText());
                    if (embed.has("maDonHang")) {
                        maDonHangFromEmbed = embed.get("maDonHang").asText();
                    }
                } catch (Exception ignored) {
                }
            }

            GiaoDichThanhToan giaoDich = null;
            if (appTransId != null && !appTransId.isBlank()) {
                giaoDich = giaoDichRepository.findByMaGiaoDichCong(appTransId)
                        .orElseGet(() -> giaoDichRepository.findByMaGiaoDichNoiBo(appTransId).orElse(null));
            }
            DonHang donHang = (giaoDich != null) ? giaoDich.getDonHang() : null;
            if (donHang == null && maDonHangFromEmbed != null && !maDonHangFromEmbed.isBlank()) {
                donHang = donHangRepository.findByMaDonHang(maDonHangFromEmbed).orElse(null);
                if (donHang != null) {
                    giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
                }
            }

            if (donHang == null) {
                response.put("return_code", 2);
                response.put("return_message", "Order not found");
                return response;
            }

            // Xác thực MAC ZaloPay bằng key2 cấu hình trong DB
            String key2 = layKey2ZaloPay(donHang.getPhuongThucThanhToan());
            if (!zaloPayService.xacThucChuKy(dataStr, reqMac, key2)) {
                log.error("ZaloPay IPN: Sai chữ ký MAC cho đơn #{}", donHang.getMaDonHang());
                response.put("return_code", -1);
                response.put("return_message", "mac not equal");
                return response;
            }

            // Đối chiếu số tiền
            if (amount == null || donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(amount) != 0) {
                log.warn("ZaloPay IPN: Số tiền không khớp cho đơn #{}! Đơn: {}, ZaloPay: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), amount);
                response.put("return_code", 2);
                response.put("return_message", "Invalid amount");
                return response;
            }

            khoaDonHang(donHang);

            // Idempotent
            if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai())) {
                response.put("return_code", 1);
                response.put("return_message", "Order already processed");
                return response;
            }

            if (!donHangCoTheXacNhanThanhToan(donHang)) {
                response.put("return_code", 2);
                response.put("return_message", "Order state does not allow payment confirmation");
                return response;
            }

            if (giaoDich != null) {
                giaoDich.setMaGiaoDichCong(zpTransId != null && !zpTransId.isBlank() ? zpTransId : appTransId);
                giaoDich.setTrangThai(TRANG_THAI_THANH_CONG);
                giaoDich.setDuLieuPhanHoi(dataStr);
                giaoDichRepository.save(giaoDich);
            }

            TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                    .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
            if (ttDangXuLy != null) {
                donHang.setTrangThaiDonHang(ttDangXuLy);
                donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
                donHang.setNgayThanhToan(LocalDateTime.now());
                donHangRepository.save(donHang);
            }

            log.info("ZaloPay IPN: Xác nhận thanh toán thành công đơn #{}, Số tiền: {}đ", donHang.getMaDonHang(), amount);
            response.put("return_code", 1);
            response.put("return_message", "success");
            return response;
        } catch (Exception e) {
            log.error("ZaloPay IPN lỗi xử lý: {}", e.getMessage());
            response.put("return_code", 0);
            response.put("return_message", e.getMessage());
            return response;
        }
    }

    /**
     * Xử lý Return URL từ ZaloPay v2: Bắt buộc xác thực checksum HMAC-SHA256 bằng key2 và đối chiếu số tiền.
     */
    @Transactional
    public boolean xuLyReturnZaloPay(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        if (!"1".equals(params.get("status"))) {
            return false;
        }
        String appTransId = params.get("apptransid");
        String maDonHangParam = params.get("maDonHang");
        String amountStr = params.get("amount");

        GiaoDichThanhToan giaoDich = null;
        if (appTransId != null && !appTransId.isBlank()) {
            giaoDich = giaoDichRepository.findByMaGiaoDichCong(appTransId)
                    .orElseGet(() -> giaoDichRepository.findByMaGiaoDichNoiBo(appTransId).orElse(null));
        }
        DonHang donHang = (giaoDich != null) ? giaoDich.getDonHang() : null;
        if (donHang == null && maDonHangParam != null && !maDonHangParam.isBlank()) {
            donHang = donHangRepository.findByMaDonHang(maDonHangParam).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }
        if (donHang == null) {
            return false;
        }

        String key2 = layKey2ZaloPay(donHang.getPhuongThucThanhToan());
        if (!zaloPayService.xacThucReturnChecksum(params, key2)) {
            log.error("ZaloPay Return: Checksum không hợp lệ cho đơn #{}", donHang.getMaDonHang());
            return false;
        }

        if (amountStr == null || amountStr.isBlank()) {
            return false;
        }
        try {
            BigDecimal zaloAmount = new BigDecimal(amountStr.trim());
            if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(zaloAmount) != 0) {
                log.warn("ZaloPay Return: Số tiền không khớp cho đơn #{}! Đơn: {}, ZaloPay: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), zaloAmount);
                return false;
            }
        } catch (NumberFormatException ex) {
            return false;
        }

        khoaDonHang(donHang);

        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai()) && donHang.isDaThanhToan()) {
            return true;
        }
        if (!donHangCoTheXacNhanThanhToan(donHang)) {
            return false;
        }

        if (giaoDich != null) {
            giaoDich.setMaGiaoDichCong(appTransId);
            giaoDich.setTrangThai(TRANG_THAI_THANH_CONG);
            try {
                giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(params));
            } catch (Exception ignored) {
            }
            giaoDichRepository.save(giaoDich);
        }

        TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
        if (ttDangXuLy != null) {
            donHang.setTrangThaiDonHang(ttDangXuLy);
            donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
            donHang.setNgayThanhToan(LocalDateTime.now());
            donHangRepository.save(donHang);
        }

        return true;
    }

    /**
     * Chủ động đồng bộ trạng thái thanh toán từ ZaloPay API {@code v2/query} khi chạy localhost (không có webhook IPN).
     */
    @Transactional
    public boolean dongBoTrangThaiZaloPayNeuCan(Long donHangId) {
        if (donHangId == null) {
            return false;
        }
        DonHang donHang = donHangRepository.findById(donHangId).orElse(null);
        if (donHang == null || donHang.isDaThanhToan() || !donHangCoTheXacNhanThanhToan(donHang)) {
            return false;
        }
        PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan();
        if (pttt == null) {
            return false;
        }
        String maCong = pttt.getMaPhuongThuc() != null ? pttt.getMaPhuongThuc().toUpperCase(java.util.Locale.ROOT) : "";
        String loaiCong = pttt.getLoaiCong() != null ? pttt.getLoaiCong().toUpperCase(java.util.Locale.ROOT) : "";
        if (!"ZALOPAY".equals(loaiCong) && !maCong.contains("ZALOPAY")) {
            return false;
        }

        GiaoDichThanhToan giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHangId).orElse(null);
        if (giaoDich == null || !TRANG_THAI_CHO.equals(giaoDich.getTrangThai())) {
            return false;
        }
        String appTransId = giaoDich.getMaGiaoDichCong();
        if (appTransId == null || appTransId.isBlank()) {
            return false;
        }

        com.fasterxml.jackson.databind.JsonNode res = zaloPayService.truyVanTrangThaiGiaoDich(appTransId, pttt).orElse(null);
        if (res == null || res.path("return_code").asInt(-1) != 1) {
            return false;
        }

        BigDecimal tongThu = BigDecimal.valueOf(res.path("amount").asLong(0) + res.path("discount_amount").asLong(0));
        if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(tongThu) != 0) {
            log.warn("ZaloPay Query Sync: Số tiền không khớp cho đơn #{}! Đơn: {}, ZaloPay: {}",
                    donHang.getMaDonHang(), donHang.getTongThanhToan(), tongThu);
            return false;
        }

        khoaDonHang(donHang);
        if (donHang.isDaThanhToan()) {
            return true;
        }
        if (!donHangCoTheXacNhanThanhToan(donHang)) {
            return false;
        }

        long zpTransId = res.path("zp_trans_id").asLong(0);
        giaoDich.setMaGiaoDichCong(zpTransId > 0 ? String.valueOf(zpTransId) : appTransId);
        giaoDich.setTrangThai(TRANG_THAI_THANH_CONG);
        giaoDich.setDuLieuPhanHoi(res.toString());
        giaoDichRepository.save(giaoDich);

        xacNhanDonHangDaThanhToan(donHang);

        log.info("ZaloPay Query Sync: Xác nhận thanh toán thành công đơn #{}, Số tiền: {}đ",
                donHang.getMaDonHang(), tongThu);
        return true;
    }

    /**
     * Xử lý Webhook IPN từ Ví ShopeePay.
     */
    @Transactional
    public Map<String, Object> xuLyIpnShopeePay(Map<String, String> params) {
        Map<String, Object> response = new HashMap<>();
        if (params == null || params.isEmpty()) {
            response.put("errcode", 400);
            response.put("message", "Missing parameters");
            return response;
        }

        String orderId = params.get("orderId");
        String maDonHangParam = params.get("maDonHang");
        String resultCode = params.get("resultCode");
        String transId = params.get("transId");
        String amountStr = params.get("amount");

        if (orderId == null || resultCode == null) {
            response.put("errcode", 400);
            response.put("message", "Missing required parameters");
            return response;
        }

        GiaoDichThanhToan giaoDich = giaoDichRepository.findByMaGiaoDichNoiBo(orderId).orElse(null);
        DonHang donHang = (giaoDich != null) ? giaoDich.getDonHang() : null;
        if (donHang == null && maDonHangParam != null && !maDonHangParam.isBlank()) {
            donHang = donHangRepository.findByMaDonHang(maDonHangParam).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }
        if (donHang == null) {
            response.put("errcode", 404);
            response.put("message", "Order not found");
            return response;
        }

        String secretKey = laySecretKeyShopeePay(donHang.getPhuongThucThanhToan());
        if (!shopeePayService.xacThucChuKy(params, secretKey)) {
            log.error("ShopeePay IPN: Sai chữ ký HMAC-SHA256 cho đơn #{}", donHang.getMaDonHang());
            response.put("errcode", 403);
            response.put("message", "Invalid signature");
            return response;
        }

        if (amountStr == null || amountStr.isBlank()) {
            response.put("errcode", 400);
            response.put("message", "Missing amount");
            return response;
        }
        try {
            BigDecimal spAmount = new BigDecimal(amountStr.trim());
            if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(spAmount) != 0) {
                log.warn("ShopeePay IPN: Số tiền không khớp cho đơn #{}! Đơn: {}, ShopeePay: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), spAmount);
                response.put("errcode", 400);
                response.put("message", "Invalid amount");
                return response;
            }
        } catch (NumberFormatException ex) {
            response.put("errcode", 400);
            response.put("message", "Invalid amount format");
            return response;
        }

        khoaDonHang(donHang);

        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai()) && donHang.isDaThanhToan()) {
            response.put("errcode", 0);
            response.put("message", "Order already processed");
            return response;
        }

        boolean isSuccess = "0".equals(resultCode);
        if (isSuccess && !donHangCoTheXacNhanThanhToan(donHang)) {
            response.put("errcode", 409);
            response.put("message", "Order state does not allow payment confirmation");
            return response;
        }

        if (giaoDich != null) {
            giaoDich.setMaGiaoDichCong(transId);
            giaoDich.setTrangThai(isSuccess ? TRANG_THAI_THANH_CONG : TRANG_THAI_THAT_BAI);
            try {
                giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(params));
            } catch (Exception ignored) {
            }
            giaoDichRepository.save(giaoDich);
        }

        if (isSuccess) {
            xacNhanDonHangDaThanhToan(donHang);
            log.info("ShopeePay IPN: Xác nhận thanh toán thành công đơn #{}, số tiền {}đ",
                    donHang.getMaDonHang(), donHang.getTongThanhToan());
        }

        response.put("errcode", 0);
        response.put("message", "Success");
        return response;
    }

    /**
     * Xử lý Return URL từ Ví ShopeePay: Xác thực chữ ký HMAC-SHA256 và đối chiếu số tiền.
     */
    @Transactional
    public boolean xuLyReturnShopeePay(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        String resultCode = params.get("resultCode");
        if (!"0".equals(resultCode)) {
            return false;
        }
        Map<String, Object> ipnResult = xuLyIpnShopeePay(params);
        return Integer.valueOf(0).equals(ipnResult.get("errcode"));
    }

    /**
     * Xử lý Return URL từ cổng QR Pay (VietQR Sandbox nội bộ): Xác thực chữ ký HMAC-SHA256 và số tiền.
     */
    @Transactional
    public boolean xuLyReturnQrPay(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        String txnRef = params.get("txnRef");
        String maDonHangParam = params.get("maDonHang");
        String amountStr = params.get("amount");
        String transId = params.get("transId");
        String resultCode = params.get("resultCode");
        String responseTime = params.get("responseTime");
        String signature = params.get("signature");

        if (txnRef == null || resultCode == null || signature == null || signature.isBlank()) {
            return false;
        }

        GiaoDichThanhToan giaoDich = giaoDichRepository.findByMaGiaoDichNoiBo(txnRef).orElse(null);
        DonHang donHang = (giaoDich != null) ? giaoDich.getDonHang() : null;
        if (donHang == null && maDonHangParam != null && !maDonHangParam.isBlank()) {
            donHang = donHangRepository.findByMaDonHang(maDonHangParam).orElse(null);
            if (donHang != null) {
                giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId()).orElse(null);
            }
        }
        if (donHang == null) {
            return false;
        }

        String rawData = txnRef + "|" + donHang.getMaDonHang() + "|" + (amountStr != null ? amountStr : "")
                + "|" + (transId != null ? transId : "") + "|" + resultCode + "|" + (responseTime != null ? responseTime : "");
        String expectedSig = CryptoUtils.hmacSHA256(layQrPaySecret(), rawData);
        if (!expectedSig.equalsIgnoreCase(signature)) {
            log.error("QR Pay Return: Chữ ký không hợp lệ cho đơn #{}", donHang.getMaDonHang());
            return false;
        }

        if (amountStr == null || amountStr.isBlank()) {
            return false;
        }
        try {
            BigDecimal qrAmount = new BigDecimal(amountStr.trim());
            if (donHang.getTongThanhToan() == null || donHang.getTongThanhToan().compareTo(qrAmount) != 0) {
                log.warn("QR Pay Return: Số tiền không khớp cho đơn #{}! Đơn: {}, QR Pay: {}",
                        donHang.getMaDonHang(), donHang.getTongThanhToan(), qrAmount);
                return false;
            }
        } catch (NumberFormatException ex) {
            return false;
        }

        khoaDonHang(donHang);

        boolean isSuccess = "0".equals(resultCode);
        if (giaoDich != null && TRANG_THAI_THANH_CONG.equals(giaoDich.getTrangThai()) && donHang.isDaThanhToan()) {
            return isSuccess;
        }
        if (isSuccess && !donHangCoTheXacNhanThanhToan(donHang)) {
            return false;
        }

        if (giaoDich != null) {
            giaoDich.setMaGiaoDichCong(transId != null && !transId.isBlank() ? transId : "QRPAY_" + System.currentTimeMillis());
            giaoDich.setTrangThai(isSuccess ? TRANG_THAI_THANH_CONG : TRANG_THAI_THAT_BAI);
            try {
                giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(params));
            } catch (Exception ignored) {
            }
            giaoDichRepository.save(giaoDich);
        }

        if (isSuccess) {
            xacNhanDonHangDaThanhToan(donHang);
            log.info("QR Pay Return: Xác nhận thanh toán thành công đơn #{}, số tiền {}đ",
                    donHang.getMaDonHang(), donHang.getTongThanhToan());
        }
        return isSuccess;
    }

    /**
     * Giả lập Quét QR Thanh toán Thành công (Chỉ dùng trong môi trường kiểm thử/sandbox khi được bật cấu hình) (US20).
     */
    @Transactional
    public GiaoDichThanhToan giaLapThanhToanThanhCong(String maDonHang) {
        DonHang donHang = donHangRepository.findByMaDonHang(maDonHang)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng #" + maDonHang));
        khoaDonHang(donHang);

        if (!donHangCoTheXacNhanThanhToan(donHang)) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " không còn ở trạng thái chờ thanh toán!");
        }

        GiaoDichThanhToan giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHang.getId())
                .orElseGet(() -> {
                    PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan() != null
                            ? donHang.getPhuongThucThanhToan()
                            : phuongThucThanhToanRepository.findAll().get(0);
                    return khoiTaoGiaoDich(donHang, pttt);
                });

        giaoDich.setTrangThai(TRANG_THAI_THANH_CONG);
        giaoDich.setMaGiaoDichCong("SIM_TEST_" + System.currentTimeMillis());
        giaoDich.setDuLieuPhanHoi("{\"simulated\": true, \"message\": \"Giả lập thanh toán QR thành công qua Sandbox\", \"time\": \"" + LocalDateTime.now() + "\"}");
        GiaoDichThanhToan savedGiaoDich = giaoDichRepository.save(giaoDich);

        // Chuyển trạng thái đơn hàng sang ĐANG_XU_LY (Đã thanh toán)
        TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
        if (ttDangXuLy != null) {
            donHang.setTrangThaiDonHang(ttDangXuLy);
            donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
            donHang.setNgayThanhToan(LocalDateTime.now());
            donHangRepository.save(donHang);
        }

        log.info("Giả lập thanh toán thành công cho đơn hàng #{}", maDonHang);
        return savedGiaoDich;
    }

    /**
     * Lấy danh sách phân trang lịch sử giao dịch thanh toán cho Admin (US20 - Tiêu chí 3).
     */
    @Transactional(readOnly = true)
    public Page<GiaoDichThanhToan> layDanhSachPhanTrang(
            String tuKhoa, String trangThai, Long maPhuongThucId, Pageable pageable) {
        String kw = (tuKhoa != null && !tuKhoa.trim().isEmpty()) ? tuKhoa.trim() : null;
        String st = (trangThai != null && !trangThai.trim().isEmpty()) ? trangThai.trim() : null;
        return giaoDichRepository.timKiemPhanTrang(kw, st, maPhuongThucId, pageable);
    }

    /**
     * Lấy chi tiết một giao dịch thanh toán theo ID.
     */
    @Transactional(readOnly = true)
    public GiaoDichThanhToan layChiTiet(Long id) {
        return giaoDichRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy giao dịch thanh toán ID: " + id));
    }

    /**
     * Kiểm tra trạng thái giao dịch thanh toán mới nhất của đơn hàng.
     */
    @Transactional(readOnly = true)
    public String kiemTraTrangThaiDonHang(String maDonHang) {
        return giaoDichRepository.findTopByDonHangMaDonHangOrderByIdDesc(maDonHang)
                .map(GiaoDichThanhToan::getTrangThai)
                .orElse(TRANG_THAI_CHO);
    }

    /**
     * Xử lý Webhook biến động số dư từ SePay cho luồng Chuyển khoản VietQR.
     */
    @Transactional
    public Map<String, Object> xuLyWebhookSePay(String authorization, Map<String, Object> payload) {
        Map<String, Object> resp = new HashMap<>();
        String expectedKey = sepayApiKey != null ? sepayApiKey.trim() : "";
        if (!expectedKey.isEmpty()) {
            String auth = authorization != null ? authorization.trim() : "";
            String token = "";
            if (auth.regionMatches(true, 0, "Apikey ", 0, 7)) {
                token = auth.substring(7).trim();
            } else if (auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
                token = auth.substring(7).trim();
            }
            if (!expectedKey.equals(token)) {
                throw new SecurityException("API Key SePay không hợp lệ!");
            }
        }

        if (payload == null || !"in".equalsIgnoreCase(String.valueOf(payload.get("transferType")))) {
            resp.put("success", true);
            resp.put("message", "Bỏ qua giao dịch không phải tiền vào");
            return resp;
        }

        String noiDung = payload.get("content") != null ? payload.get("content").toString() : "";
        if (noiDung.isBlank() && payload.get("code") != null) {
            noiDung = payload.get("code").toString();
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(DH[0-9]+|DH[0-9A-Z_]{2,})", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(noiDung);
        DonHang donHang = null;
        String maDonHang = null;
        while (matcher.find()) {
            String candidate = matcher.group(1).toUpperCase();
            Optional<DonHang> opt = donHangRepository.findByMaDonHang(candidate);
            if (opt.isPresent()) {
                donHang = opt.get();
                maDonHang = donHang.getMaDonHang();
                break;
            }
        }
        if (donHang == null) {
            resp.put("success", true);
            resp.put("message", "Không tìm thấy đơn hàng phù hợp trong nội dung chuyển khoản");
            return resp;
        }
        khoaDonHang(donHang);
        if (donHang.isDaThanhToan()) {
            resp.put("success", true);
            resp.put("maDonHang", maDonHang);
            resp.put("message", "Đơn hàng đã thanh toán trước đó");
            return resp;
        }
        if (!donHangCoTheXacNhanThanhToan(donHang)) {
            log.warn("SePay Webhook: Từ chối xác nhận đơn #{} (số tiền={}, mã tham chiếu={}) do đã hết hạn thanh toán ({} phút) hoặc không còn chờ thanh toán.",
                    maDonHang, payload.get("transferAmount"), payload.get("referenceCode"),
                    QuanLyVanDonService.THOI_HAN_THANH_TOAN_TRUOC_PHUT);
            resp.put("success", true);
            resp.put("maDonHang", maDonHang);
            resp.put("message", "Đơn hàng đã hết hạn thanh toán (quá " + QuanLyVanDonService.THOI_HAN_THANH_TOAN_TRUOC_PHUT + " phút) hoặc đã hủy, không thể xác nhận đơn");
            return resp;
        }

        BigDecimal transferAmount = BigDecimal.ZERO;
        Object amtObj = payload.get("transferAmount");
        if (amtObj != null) {
            try {
                transferAmount = new BigDecimal(amtObj.toString().trim());
            } catch (NumberFormatException ignored) {
            }
        }
        BigDecimal canThanhToan = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO;
        if (canThanhToan.signum() <= 0 || transferAmount.compareTo(canThanhToan) < 0) {
            log.warn("SePay Webhook: Số tiền chuyển khoản chưa đủ cho đơn #{}! Nhận: {}, Cần: {}",
                    maDonHang, transferAmount, canThanhToan);
            resp.put("success", true);
            resp.put("maDonHang", maDonHang);
            resp.put("message", "Số tiền chuyển khoản chưa đủ");
            return resp;
        }

        PhuongThucThanhToan pttt = donHang.getPhuongThucThanhToan();
        if (pttt == null || !("CHUYEN_KHOAN".equalsIgnoreCase(pttt.getMaPhuongThuc())
                || "VIETQR".equalsIgnoreCase(pttt.getMaPhuongThuc()) || "QR_PAY".equalsIgnoreCase(pttt.getMaPhuongThuc())
                || "VIETQR".equalsIgnoreCase(pttt.getLoaiCong()))) {
            resp.put("success", true);
            resp.put("message", "Đơn hàng không dùng phương thức chuyển khoản VietQR");
            return resp;
        }
        String maCong = java.util.Objects.toString(payload.get("referenceCode"), "").trim();
        if (maCong.isEmpty()) {
            String maSePay = java.util.Objects.toString(payload.get("id"), "").trim();
            if (!maSePay.isEmpty()) maCong = "SEPAY_" + maSePay;
        }
        if (maCong.isEmpty() || giaoDichRepository.existsByMaGiaoDichCongAndTrangThai(maCong, TRANG_THAI_THANH_CONG)) {
            resp.put("success", true);
            resp.put("message", "Thiếu mã tham chiếu hoặc giao dịch đã được ghi nhận");
            return resp;
        }
        final DonHang donHangTarget = donHang;
        final String maDonTarget = maDonHang;
        final PhuongThucThanhToan ptttDung = pttt;
        final BigDecimal soTienNhan = transferAmount;

        GiaoDichThanhToan giaoDich = giaoDichRepository.findTopByDonHangIdOrderByIdDesc(donHangTarget.getId())
                .filter(gd -> gd.getPhuongThucThanhToan() != null
                        && ptttDung.getId().equals(gd.getPhuongThucThanhToan().getId())
                        && TRANG_THAI_CHO.equals(gd.getTrangThai()))
                .orElseGet(() -> GiaoDichThanhToan.builder()
                        .donHang(donHangTarget)
                        .phuongThucThanhToan(ptttDung)
                        .maGiaoDichNoiBo("SEPAY_" + maDonTarget + "_" + System.currentTimeMillis())
                        .soTien(soTienNhan)
                        .ngayTao(LocalDateTime.now())
                        .build());

        giaoDich.setMaGiaoDichCong(maCong);
        giaoDich.setSoTien(transferAmount);
        giaoDich.setTrangThai(TRANG_THAI_THANH_CONG);
        try {
            giaoDich.setDuLieuPhanHoi(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            giaoDich.setDuLieuPhanHoi(payload.toString());
        }
        giaoDichRepository.save(giaoDich);

        if (donHangCoTheXacNhanThanhToan(donHang)) {
            TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                    .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
            if (ttDangXuLy != null) {
                donHang.setTrangThaiDonHang(ttDangXuLy);
                donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
                donHang.setNgayThanhToan(LocalDateTime.now());
                donHangRepository.save(donHang);
            }
            log.info("SePay Webhook: Xác nhận thanh toán thành công đơn #{}, số tiền {}đ", maDonHang, transferAmount);
        }

        resp.put("success", true);
        resp.put("maDonHang", maDonHang);
        resp.put("message", "Xác nhận thanh toán SePay thành công");
        return resp;
    }

    // ===================================
    // HÀM TIỆN ÍCH HỖ TRỢ NỘI BỘ
    // ===================================

    private boolean donHangCoTheXacNhanThanhToan(DonHang donHang) {
        if (donHang == null || donHang.isDaThanhToan()) {
            return false;
        }
        String maTt = (donHang.getTrangThaiDonHang() != null && donHang.getTrangThaiDonHang().getMaTrangThai() != null)
                ? donHang.getTrangThaiDonHang().getMaTrangThai().toUpperCase()
                : "";
        if (!("CHO_XAC_NHAN".equals(maTt) || "DANG_XU_LY".equals(maTt) || maTt.isBlank())) {
            return false;
        }
        if ("CHO_XAC_NHAN".equals(maTt) && donHang.getPhuongThucThanhToan() != null && donHang.getNgayTao() != null) {
            PhuongThucThanhToan pt = donHang.getPhuongThucThanhToan();
            String maPt = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().trim().toUpperCase() : "";
            String loaiCong = pt.getLoaiCong() != null ? pt.getLoaiCong().trim().toUpperCase() : "";
            boolean laTrucTuyen = Boolean.TRUE.equals(pt.getLaTrucTuyen())
                    || "VNPAY".equals(loaiCong) || "MOMO".equals(loaiCong)
                    || "ZALOPAY".equals(loaiCong) || "VIETQR".equals(loaiCong)
                    || "SHOPEEPAY".equals(loaiCong) || "QR_PAY".equals(loaiCong);
            if (laTrucTuyen && !"COD".equals(maPt) && !"TIEN_MAT".equals(maPt) && !"TAI_QUAY".equals(maPt)) {
                if (!donHang.getNgayTao().plusMinutes(QuanLyVanDonService.THOI_HAN_THANH_TOAN_TRUOC_PHUT).isAfter(LocalDateTime.now())) {
                    return false;
                }
            }
        }
        return true;
    }

    private void xacNhanDonHangDaThanhToan(DonHang donHang) {
        TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY")
                .orElseGet(() -> trangThaiDonHangRepository.findById(2L).orElse(null));
        if (ttDangXuLy != null) {
            donHang.setTrangThaiDonHang(ttDangXuLy);
            donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
            donHang.setNgayThanhToan(LocalDateTime.now());
            donHangRepository.save(donHang);
        }
    }

    private String laySecretKeyShopeePay(PhuongThucThanhToan pttt) {
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("secret_key") && !json.get("secret_key").asText().isBlank()) {
                    return json.get("secret_key").asText().trim();
                } else if (json.has("secretKey") && !json.get("secretKey").asText().isBlank()) {
                    return json.get("secretKey").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }
        return ShopeePayService.SHOPEEPAY_DEFAULT_SECRET_KEY;
    }

    private String layQrPaySecret() {
        return (sepayApiKey != null && !sepayApiKey.isBlank()) ? sepayApiKey.trim() : "SIMPLAIN_QRPAY_SECRET_2026";
    }

    private String laySecretKeyMoMo(PhuongThucThanhToan pttt) {
        return layCauHinhMoMo(pttt, MoMoService.MOMO_DEFAULT_SECRET_KEY, "secret_key", "secretKey");
    }

    private String layAccessKeyMoMo(PhuongThucThanhToan pttt) {
        return layCauHinhMoMo(pttt, MoMoService.MOMO_DEFAULT_ACCESS_KEY, "access_key", "accessKey");
    }

    private String layCauHinhMoMo(PhuongThucThanhToan pttt, String macDinh, String... keys) {
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                for (String key : keys) {
                    if (json.has(key) && !json.get(key).asText().isBlank()) {
                        return json.get(key).asText().trim();
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return macDinh;
    }

    private String layKey2ZaloPay(PhuongThucThanhToan pttt) {
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("key2") && !json.get("key2").asText().isBlank()) {
                    return json.get("key2").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }
        return ZaloPayService.ZALOPAY_DEFAULT_KEY2;
    }

    private String layHashSecretVNPay(PhuongThucThanhToan pttt) {
        if (pttt != null && pttt.getCauHinh() != null && !pttt.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(pttt.getCauHinh());
                if (json.has("hash_secret") && !json.get("hash_secret").asText().isBlank()) {
                    return json.get("hash_secret").asText().trim();
                } else if (json.has("vnp_HashSecret")) {
                    return json.get("vnp_HashSecret").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }
        return VNPayService.VNP_DEFAULT_HASH_SECRET;
    }

    private String layIpClient(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return (ip != null && !ip.isBlank() && !"0:0:0:0:0:0:0:1".equals(ip)) ? ip : "127.0.0.1";
    }
}
