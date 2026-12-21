package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.PaymentUrlResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.DonHangQuaHanThanhToanScheduler;
import vn.fpoly.simplain.service.GiaoDichThanhToanService;
import vn.fpoly.simplain.service.payment.VNPayService;
import vn.fpoly.simplain.service.payment.ZaloPayService;
import vn.fpoly.simplain.util.CryptoUtils;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tự động Tích hợp Cổng thanh toán VNPay/MoMo (US20).
 * - Tiêu chí 1: Generate URL quét QR.
 * - Tiêu chí 2: Xử lý IPN Webhook trả về từ ngân hàng.
 * - Tiêu chí 3: Lưu giao_dich_thanh_toan.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Tích hợp Cổng thanh toán (US20)")
class PaymentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VNPayService vnPayService;

    @Autowired
    private ZaloPayService zaloPayService;

    @Autowired
    private GiaoDichThanhToanService giaoDichThanhToanService;

    @Autowired
    private GiaoDichThanhToanRepository giaoDichThanhToanRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private PhuongThucThanhToanRepository phuongThucThanhToanRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private DonHangQuaHanThanhToanScheduler donHangQuaHanThanhToanScheduler;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;

    private DonHang donHangTest;
    private PhuongThucThanhToan ptttVnpay;

    @BeforeEach
    void setUp() {
        // Cổng VNPay Test
        ptttVnpay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("VNPAY_QR")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("VNPAY_QR")
                        .tenPhuongThuc("Cổng thanh toán VNPay")
                        .laTrucTuyen(true)
                        .kichHoat(true)
                        .cauHinh("{\"tmn_code\":\"SIMPLAIN01\",\"hash_secret\":\"RAI9EFCJ891283JKSDH21\"}")
                        .build()));

        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());

        // Đơn hàng test
        String maDon = "DH_TEST_US20_" + System.currentTimeMillis();
        donHangTest = donHangRepository.save(DonHang.builder()
                .maDonHang(maDon)
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVnpay)
                .tongTienHang(new BigDecimal("350000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("350000"))
                .tenNguoiNhan("Trần Thanh Toán")
                .soDienThoaiNhan("0912345678")
                .diaChiGiaoHang("123 Phố Cầu Giấy, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("TC1 - Generate URL thanh toán VNPay chứa chữ ký HMAC-SHA512 và mã QR (AC 1)")
    void testGenerateUrlVNPayVaQr() {
        String maGiaoDichNoiBo = "TXN_TEST_" + System.currentTimeMillis();
        String returnUrl = "http://localhost:8080/thanh-toan/vnpay-return";

        PaymentUrlResponse response = vnPayService.taoUrlThanhToan(
                donHangTest, maGiaoDichNoiBo, "127.0.0.1", returnUrl, ptttVnpay
        );

        assertNotNull(response);
        assertNotNull(response.getPaymentUrl());
        assertTrue(response.getPaymentUrl().contains("vnp_SecureHash="));
        assertTrue(response.getPaymentUrl().contains("vnp_TmnCode="));
        assertTrue(response.getPaymentUrl().contains("vnp_Amount=35000000")); // Số tiền nhân 100
        assertNotNull(response.getQrCodeUrl());
        assertEquals("VNPAY_QR", response.getMaPhuongThuc());
    }

    @Test
    @DisplayName("TC2 - Xử lý Webhook IPN VNPay thành công và cập nhật giao_dich_thanh_toan (AC 2 & 3)")
    void testXuLyIpnVNPayThanhCong() throws Exception {
        // Khởi tạo giao dịch
        GiaoDichThanhToan gd = giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttVnpay);
        String txnRef = gd.getMaGiaoDichNoiBo();
        String hashSecret = "RAI9EFCJ891283JKSDH21";

        // Chuẩn bị các tham số giả lập từ VNPay
        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Amount", "35000000");
        vnpParams.put("vnp_BankCode", "NCB");
        vnpParams.put("vnp_CardType", "ATM");
        vnpParams.put("vnp_Command", "pay");
        vnpParams.put("vnp_OrderInfo", "Thanh toan don hang #" + donHangTest.getMaDonHang());
        vnpParams.put("vnp_PayDate", "20261025120000");
        vnpParams.put("vnp_ResponseCode", "00"); // Thành công
        vnpParams.put("vnp_TmnCode", "SIMPLAIN01");
        vnpParams.put("vnp_TransactionNo", "14567890");
        vnpParams.put("vnp_TransactionStatus", "00");
        vnpParams.put("vnp_TxnRef", txnRef);
        vnpParams.put("vnp_Version", "2.1.0");

        // Tính toán chữ ký hợp lệ
        StringBuilder hashData = new StringBuilder();
        hashData.append("vnp_Amount=").append(vnpParams.get("vnp_Amount"))
                .append("&vnp_BankCode=").append(vnpParams.get("vnp_BankCode"))
                .append("&vnp_CardType=").append(vnpParams.get("vnp_CardType"))
                .append("&vnp_Command=").append(vnpParams.get("vnp_Command"))
                .append("&vnp_OrderInfo=").append(URLEncoder.encode(vnpParams.get("vnp_OrderInfo"), StandardCharsets.US_ASCII.toString()))
                .append("&vnp_PayDate=").append(vnpParams.get("vnp_PayDate"))
                .append("&vnp_ResponseCode=").append(vnpParams.get("vnp_ResponseCode"))
                .append("&vnp_TmnCode=").append(vnpParams.get("vnp_TmnCode"))
                .append("&vnp_TransactionNo=").append(vnpParams.get("vnp_TransactionNo"))
                .append("&vnp_TransactionStatus=").append(vnpParams.get("vnp_TransactionStatus"))
                .append("&vnp_TxnRef=").append(vnpParams.get("vnp_TxnRef"))
                .append("&vnp_Version=").append(vnpParams.get("vnp_Version"));

        String secureHash = CryptoUtils.hmacSHA512(hashSecret, hashData.toString());

        // Gọi Endpoint IPN Webhook
        mockMvc.perform(get("/api/payment/vnpay-ipn")
                        .param("vnp_Amount", vnpParams.get("vnp_Amount"))
                        .param("vnp_BankCode", vnpParams.get("vnp_BankCode"))
                        .param("vnp_CardType", vnpParams.get("vnp_CardType"))
                        .param("vnp_Command", vnpParams.get("vnp_Command"))
                        .param("vnp_OrderInfo", vnpParams.get("vnp_OrderInfo"))
                        .param("vnp_PayDate", vnpParams.get("vnp_PayDate"))
                        .param("vnp_ResponseCode", vnpParams.get("vnp_ResponseCode"))
                        .param("vnp_TmnCode", vnpParams.get("vnp_TmnCode"))
                        .param("vnp_TransactionNo", vnpParams.get("vnp_TransactionNo"))
                        .param("vnp_TransactionStatus", vnpParams.get("vnp_TransactionStatus"))
                        .param("vnp_TxnRef", vnpParams.get("vnp_TxnRef"))
                        .param("vnp_Version", vnpParams.get("vnp_Version"))
                        .param("vnp_SecureHash", secureHash))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00"))
                .andExpect(jsonPath("$.Message").value("Confirm Success"));

        // Kiểm tra cơ sở dữ liệu giao_dich_thanh_toan
        GiaoDichThanhToan updatedGd = giaoDichThanhToanRepository.findByMaGiaoDichNoiBo(txnRef).orElseThrow();
        assertEquals("THANH_CONG", updatedGd.getTrangThai());
        assertEquals("14567890", updatedGd.getMaGiaoDichCong());

        // Kiểm tra đơn hàng được cập nhật sang DANG_XU_LY
        DonHang updatedDh = donHangRepository.findById(donHangTest.getId()).orElseThrow();
        assertEquals("DANG_XU_LY", updatedDh.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("TC3 - Webhook IPN phát hiện chữ ký Checksum sai lệch (AC 2)")
    void testXuLyIpnVNPaySaiChecksum() throws Exception {
        GiaoDichThanhToan gd = giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttVnpay);

        mockMvc.perform(get("/api/payment/vnpay-ipn")
                        .param("vnp_TxnRef", gd.getMaGiaoDichNoiBo())
                        .param("vnp_Amount", "35000000")
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_SecureHash", "INVALID_HASH_123456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("97"))
                .andExpect(jsonPath("$.Message").value("Invalid Checksum"));
    }

    @Test
    @DisplayName("TC4 - Chặn giả lập thanh toán công khai (403) và chặn Return MoMo/ZaloPay không chữ ký")
    void testChanGiaLapVaReturnKhongChuKy() throws Exception {
        // 1. Endpoint giả lập bị khóa mặc định (403)
        mockMvc.perform(post("/thanh-toan/gia-lap-thanh-cong/" + donHangTest.getMaDonHang())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        // 2. MoMo return không có chữ ký bị từ chối, đơn vẫn chưa thanh toán
        mockMvc.perform(get("/thanh-toan/momo-return")
                        .param("orderId", donHangTest.getMaDonHang())
                        .param("maDonHang", donHangTest.getMaDonHang())
                        .param("resultCode", "0")
                        .param("amount", "350000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/thanh-toan/that-bai/" + donHangTest.getMaDonHang() + "*"));

        // 3. ZaloPay return không có checksum bị từ chối
        mockMvc.perform(get("/thanh-toan/zalopay-return")
                        .param("apptransid", "261202_123456")
                        .param("maDonHang", donHangTest.getMaDonHang())
                        .param("status", "1")
                        .param("amount", "350000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/thanh-toan/that-bai/" + donHangTest.getMaDonHang() + "*"));

        DonHang dhSau = donHangRepository.findById(donHangTest.getId()).orElseThrow();
        assertFalse(dhSau.isDaThanhToan(), "Đơn hàng không được chuyển sang Đã thanh toán nếu thiếu chữ ký hợp lệ");
    }

    @Test
    @DisplayName("TC6 - VNPay Return dùng vnp_TxnRef (TXN_...) phải chuyển hướng về đúng mã đơn hàng thật")
    void testVNPayReturnChuyenHuongDungMaDonHangThat() throws Exception {
        GiaoDichThanhToan gd = giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttVnpay);
        String txnRef = gd.getMaGiaoDichNoiBo();
        String hashSecret = "RAI9EFCJ891283JKSDH21";

        String orderInfo = "Thanh toan don hang #" + donHangTest.getMaDonHang();
        String hashData = "vnp_Amount=35000000"
                + "&vnp_OrderInfo=" + URLEncoder.encode(orderInfo, StandardCharsets.US_ASCII)
                + "&vnp_ResponseCode=00"
                + "&vnp_TmnCode=SIMPLAIN01"
                + "&vnp_TransactionNo=99887766"
                + "&vnp_TxnRef=" + txnRef;
        String secureHash = CryptoUtils.hmacSHA512(hashSecret, hashData);

        mockMvc.perform(get("/thanh-toan/vnpay-return")
                        .param("vnp_Amount", "35000000")
                        .param("vnp_OrderInfo", orderInfo)
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_TmnCode", "SIMPLAIN01")
                        .param("vnp_TransactionNo", "99887766")
                        .param("vnp_TxnRef", txnRef)
                        .param("vnp_SecureHash", secureHash))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/thanh-cong/" + donHangTest.getMaDonHang()));

        assertTrue(donHangRepository.findById(donHangTest.getId()).orElseThrow().isDaThanhToan());
    }

    @Test
    @DisplayName("TC7 - Webhook IPN ZaloPay (/api/payment/zalopay-ipn) xác thực MAC key2, kiểm tra số tiền và xác nhận đơn")
    void testXuLyIpnZaloPayThanhCongVaSaiMac() throws Exception {
        PhuongThucThanhToan ptttZalo = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("ZALOPAY")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("ZALOPAY")
                        .tenPhuongThuc("Ví ZaloPay")
                        .loaiCong("ZALOPAY")
                        .laTrucTuyen(true)
                        .kichHoat(true)
                        .cauHinh("{\"app_id\":\"2553\",\"key1\":\"PcY4iZIKFCIdgZvA6ueMcMHHUbRLYjPL\",\"key2\":\"CUSTOM_ZALO_KEY2_TEST\"}")
                        .build()));
        String key2 = "CUSTOM_ZALO_KEY2_TEST";
        if (ptttZalo.getCauHinh() != null && ptttZalo.getCauHinh().contains("key2")) {
            com.fasterxml.jackson.databind.JsonNode n = new com.fasterxml.jackson.databind.ObjectMapper().readTree(ptttZalo.getCauHinh());
            if (n.has("key2") && !n.get("key2").asText().isBlank()) {
                key2 = n.get("key2").asText().trim();
            }
        } else {
            key2 = vn.fpoly.simplain.service.payment.ZaloPayService.ZALOPAY_DEFAULT_KEY2;
        }
        donHangTest.setPhuongThucThanhToan(ptttZalo);
        donHangRepository.save(donHangTest);

        GiaoDichThanhToan gd = giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttZalo);
        String appTransId = "261202_" + (System.currentTimeMillis() % 1000000);
        gd.setMaGiaoDichCong(appTransId);
        giaoDichThanhToanRepository.save(gd);

        String dataJson = "{\"app_trans_id\":\"" + appTransId + "\",\"zp_trans_id\":\"ZP999111\",\"amount\":350000,\"embed_data\":\"{\\\"maDonHang\\\":\\\"" + donHangTest.getMaDonHang() + "\\\"}\"}";
        String validMac = CryptoUtils.hmacSHA256(key2, dataJson);

        // 1. Sai MAC -> return_code = -1
        mockMvc.perform(post("/api/payment/zalopay-ipn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("data", dataJson, "mac", "WRONG_MAC"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.return_code").value(-1));

        // 2. Đúng MAC & đúng số tiền -> return_code = 1 và đơn hàng chuyển sang DA_THANH_TOAN
        mockMvc.perform(post("/api/payment/zalopay-ipn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("data", dataJson, "mac", validMac))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.return_code").value(1));

        DonHang updated = donHangRepository.findById(donHangTest.getId()).orElseThrow();
        assertTrue(updated.isDaThanhToan());
        assertEquals("DANG_XU_LY", updated.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("TC8 - Webhook IPN MoMo xác thực bằng secret_key trong DB và chặn khi sai số tiền")
    void testXuLyIpnMoMoCheckSecretKeyVaSoTien() throws Exception {
        String dbSecret = "DB_MOMO_SECRET_KEY_2026";
        PhuongThucThanhToan ptttMomo = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("MOMO_TEST_IPN")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("MOMO_TEST_IPN")
                        .tenPhuongThuc("Ví MoMo Test")
                        .loaiCong("MOMO")
                        .laTrucTuyen(true)
                        .kichHoat(true)
                        .cauHinh("{\"partner_code\":\"MOMO\",\"access_key\":\"ACCESS\",\"secret_key\":\"" + dbSecret + "\"}")
                        .build()));
        donHangTest.setPhuongThucThanhToan(ptttMomo);
        donHangRepository.save(donHangTest);

        GiaoDichThanhToan gd = giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttMomo);
        String orderId = gd.getMaGiaoDichNoiBo();

        // Ký bằng secret_key trong DB nhưng cố tình sai số tiền (1000 thay vì 350000) -> phải bị từ chối (400)
        String rawWrongAmt = "accessKey=ACCESS&amount=1000&extraData=&message=Success&orderId=" + orderId
                + "&orderInfo=Test&orderType=momo_wallet&partnerCode=MOMO&payType=qr&requestId=" + orderId
                + "&responseTime=1700000000&resultCode=0&transId=MOMO123";
        String sigWrongAmt = CryptoUtils.hmacSHA256(dbSecret, rawWrongAmt);

        mockMvc.perform(post("/api/payment/momo-ipn")
                        .param("accessKey", "ACCESS").param("amount", "1000").param("extraData", "")
                        .param("message", "Success").param("orderId", orderId).param("orderInfo", "Test")
                        .param("orderType", "momo_wallet").param("partnerCode", "MOMO").param("payType", "qr")
                        .param("requestId", orderId).param("responseTime", "1700000000").param("resultCode", "0")
                        .param("transId", "MOMO123").param("signature", sigWrongAmt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid amount"));

        // Đúng secret_key DB + đúng số tiền 350000 -> thành công (204)
        String rawOk = "accessKey=ACCESS&amount=350000&extraData=&message=Success&orderId=" + orderId
                + "&orderInfo=Test&orderType=momo_wallet&partnerCode=MOMO&payType=qr&requestId=" + orderId
                + "&responseTime=1700000000&resultCode=0&transId=MOMO123";
        String sigOk = CryptoUtils.hmacSHA256(dbSecret, rawOk);

        mockMvc.perform(post("/api/payment/momo-ipn")
                        .param("accessKey", "ACCESS").param("amount", "350000").param("extraData", "")
                        .param("message", "Success").param("orderId", orderId).param("orderInfo", "Test")
                        .param("orderType", "momo_wallet").param("partnerCode", "MOMO").param("payType", "qr")
                        .param("requestId", orderId).param("responseTime", "1700000000").param("resultCode", "0")
                        .param("transId", "MOMO123").param("signature", sigOk))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(204));

        assertTrue(donHangRepository.findById(donHangTest.getId()).orElseThrow().isDaThanhToan());
    }

    @Test
    @DisplayName("TC5 - Admin xem danh sách lịch sử giao dịch thanh toán (AC 3)")
    void testAdminXemLichSuGiaoDich() throws Exception {
        giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttVnpay);

        mockMvc.perform(get("/admin/giao-dich-thanh-toan/hien-thi"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/giao-dich-thanh-toan/hien-thi"))
                .andExpect(model().attributeExists("trangGiaoDich"))
                .andExpect(model().attributeExists("tongSo"))
                .andExpect(model().attributeExists("dsPhuongThuc"));
    }

    @Test
    @DisplayName("TC9 - Trang QR, 3 cổng VNPay/MoMo/ZaloPay Sandbox cho chủ đơn, đổi cổng và chặn truy cập trái phép")
    void testTrangQrChuyenNghiepVaDoiCongVaChanSandbox() throws Exception {
        KhachHang chuDon = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-PAY-OWN-" + System.nanoTime())
                .hoTen("Chủ Đơn Thanh Toán")
                .email("pay.owner." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("094" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());
        KhachHang khachLa = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-PAY-STR-" + System.nanoTime())
                .hoTen("Khách Lạ Thanh Toán")
                .email("pay.stranger." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("093" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());
        donHangTest.setKhachHang(chuDon);
        donHangTest = donHangRepository.save(donHangTest);

        PhuongThucThanhToan ptttMomo = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("MOMO_WALLET")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("MOMO_WALLET")
                        .tenPhuongThuc("Ví điện tử MoMo")
                        .loaiCong("MOMO")
                        .laTrucTuyen(true)
                        .kichHoat(true)
                        .build()));
        PhuongThucThanhToan ptttZalo = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("ZALOPAY")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("ZALOPAY")
                        .tenPhuongThuc("Ví điện tử ZaloPay")
                        .loaiCong("ZALOPAY")
                        .laTrucTuyen(true)
                        .kichHoat(true)
                        .build()));
        ptttMomo.setKichHoat(true);
        ptttMomo.setLaTrucTuyen(true);
        ptttMomo = phuongThucThanhToanRepository.save(ptttMomo);
        ptttZalo.setKichHoat(true);
        ptttZalo.setLaTrucTuyen(true);
        ptttZalo = phuongThucThanhToanRepository.save(ptttZalo);

        // 1. Trang QR ban đầu hiển thị VNPay và liên kết mở cổng sandbox cho chủ đơn
        mockMvc.perform(get("/thanh-toan/qr/" + donHangTest.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thanh-toan-qr"))
                .andExpect(model().attributeExists("paymentInfo", "dsCongTrucTuyen"))
                .andExpect(content().string(containsString("VNPay")))
                .andExpect(content().string(containsString("/thanh-toan/vnpay-gateway")))
                .andExpect(content().string(containsString(donHangTest.getMaDonHang())));

        mockMvc.perform(get("/thanh-toan/vnpay-gateway")
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("maDonHang", donHangTest.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/vnpay-gateway"));

        // 2. Đổi từ VNPay sang MoMo và mở momo-gateway thành công
        mockMvc.perform(post("/thanh-toan/doi-cong/" + donHangTest.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("phuongThucThanhToanId", String.valueOf(ptttMomo.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/qr/" + donHangTest.getMaDonHang()));

        DonHang dhSauDoiMomo = donHangRepository.findById(donHangTest.getId()).orElseThrow();
        assertEquals(ptttMomo.getId(), dhSauDoiMomo.getPhuongThucThanhToan().getId());

        mockMvc.perform(get("/thanh-toan/momo-gateway")
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("maDonHang", donHangTest.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/momo-gateway"));

        // 3. Đổi tiếp sang ZaloPay và mở zalopay-gateway thành công
        mockMvc.perform(post("/thanh-toan/doi-cong/" + donHangTest.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("phuongThucThanhToanId", String.valueOf(ptttZalo.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/qr/" + donHangTest.getMaDonHang()));

        mockMvc.perform(get("/thanh-toan/qr/" + donHangTest.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ZaloPay")))
                .andExpect(content().string(org.hamcrest.Matchers.anyOf(
                        containsString("zalopay.vn"),
                        containsString("/thanh-toan/zalopay-gateway"))));

        mockMvc.perform(get("/thanh-toan/zalopay-gateway")
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("maDonHang", donHangTest.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/zalopay-gateway"));

        // 4. Khách lạ không phải chủ đơn bị chặn mở gateway (redirect /gio-hang) và trả 403 khi POST sandbox-xac-nhan
        mockMvc.perform(get("/thanh-toan/momo-gateway")
                        .sessionAttr("khachHangHienTai", khachLa)
                        .param("maDonHang", donHangTest.getMaDonHang()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/gio-hang"));

        mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", khachLa)
                        .param("cong", "ZALOPAY")
                        .param("maDonHang", donHangTest.getMaDonHang())
                        .param("thanhCong", "true"))
                .andExpect(status().isForbidden());

        // 5. Chủ đơn xác nhận qua sandbox-xac-nhan -> sinh Return URL có chữ ký hợp lệ và cập nhật đơn Đã thanh toán
        var resZalo = mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("cong", "ZALOPAY")
                        .param("maDonHang", donHangTest.getMaDonHang())
                        .param("thanhCong", "true"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String signedReturn = resZalo.getResponse().getRedirectedUrl();
        assertNotNull(signedReturn);
        String relativeReturn = signedReturn.replaceFirst("^https?://[^/]+", "");

        mockMvc.perform(get(relativeReturn))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/thanh-cong/" + donHangTest.getMaDonHang()));

        assertTrue(donHangRepository.findById(donHangTest.getId()).orElseThrow().isDaThanhToan());
    }

    @Test
    @DisplayName("TC10 - Tự hủy đơn thanh toán trước quá 5 phút, hoàn kho & đồng bộ giao dịch; giữ đơn còn hạn và đơn COD")
    void testTuDongHuyDonThanhToanTruocQua15PhutVaChanAdminXacNhan() throws Exception {
        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());
        PhuongThucThanhToan ptttCod = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("COD")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("COD")
                        .tenPhuongThuc("Thanh toán khi nhận hàng (COD)")
                        .loaiCong("COD")
                        .laTrucTuyen(false)
                        .kichHoat(true)
                        .build()));

        BienTheSanPham bienThe = bienTheSanPhamRepository.findAll().stream()
                .filter(b -> b.getSoLuong() != null && b.getSoLuong() >= 2)
                .findFirst()
                .orElseThrow();
        int tonKhoBanDau = bienThe.getSoLuong();

        // 1. Đơn VNPay quá 6 phút chưa thanh toán -> PHẢI tự động hủy & hoàn kho
        DonHang donQuaHan = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_EXPIRED_" + System.nanoTime())
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVnpay)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("350000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("350000"))
                .tenNguoiNhan("Khách Quá Hạn")
                .soDienThoaiNhan("0911223344")
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(6))
                .build());
        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donQuaHan.getId())
                .maBienTheId(bienThe.getId())
                .maSku(bienThe.getMaSku())
                .tenSanPham("Sản phẩm test hoàn kho")
                .soLuong(2)
                .donGia(new BigDecimal("175000"))
                .thanhTien(new BigDecimal("350000"))
                .trangThaiItem("BINH_THUONG")
                .build());
        GiaoDichThanhToan gdQuaHan = giaoDichThanhToanService.khoiTaoGiaoDich(donQuaHan, ptttVnpay);

        // 2. Đơn VNPay mới đặt 2 phút -> KHÔNG bị tự hủy, nhưng Admin vẫn bị chặn không cho xác nhận
        DonHang donConHan = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_FRESH_" + System.nanoTime())
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVnpay)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("350000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("350000"))
                .tenNguoiNhan("Khách Mới Đặt")
                .soDienThoaiNhan("0911223355")
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(2))
                .build());

        // 3. Đơn COD đặt 20 phút trước -> KHÔNG bị tự hủy
        DonHang donCodCu = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_COD_OLD_" + System.nanoTime())
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttCod)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("350000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("350000"))
                .tenNguoiNhan("Khách COD")
                .soDienThoaiNhan("0911223366")
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(20))
                .build());

        // Admin thử xác nhận đơn VNPay mới đặt chưa thanh toán -> bị chặn HTTP 400
        mockMvc.perform(post("/admin/don-hang/api/cap-nhat-trang-thai/" + donConHan.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maTrangThai\":\"DANG_XU_LY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Chạy scheduler quét đơn quá hạn 5 phút
        donHangQuaHanThanhToanScheduler.quetVaHuyDonQuaHan();

        DonHang donQuaHanSau = donHangRepository.findById(donQuaHan.getId()).orElseThrow();
        assertEquals("DA_HUY", donQuaHanSau.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(tonKhoBanDau + 2, bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong());
        assertEquals("DA_HUY", giaoDichThanhToanRepository.findById(gdQuaHan.getId()).orElseThrow().getTrangThai());
        assertTrue(lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(donQuaHan.getId())
                .stream().anyMatch(ls -> ls.getGhiChu() != null && ls.getGhiChu().contains("5 phút")));

        assertEquals("CHO_XAC_NHAN", donHangRepository.findById(donConHan.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());
        assertEquals("CHO_XAC_NHAN", donHangRepository.findById(donCodCu.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());

        // Khôi phục lại tồn kho về giá trị ban đầu sau test
        bienThe.setSoLuong(tonKhoBanDau);
        bienTheSanPhamRepository.save(bienThe);
    }

    @Test
    @DisplayName("TC11 - Mở màn hình QR của đơn online quá 5 phút tự động hủy realtime và chuyển sang trang thất bại")
    void testMoQrDonQuaHan15PhutTuDongHuyRealtime() throws Exception {
        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());
        KhachHang chuDon = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-EXP-" + System.nanoTime())
                .hoTen("Chủ Đơn Hết Hạn")
                .email("expired." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("092" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());
        DonHang donQuaHan = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_QR_EXP_" + System.nanoTime())
                .khachHang(chuDon)
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVnpay)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("200000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("200000"))
                .tenNguoiNhan("Khách Hết Hạn QR")
                .soDienThoaiNhan(chuDon.getSoDienThoai())
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(6))
                .build());

        mockMvc.perform(get("/thanh-toan/qr/" + donQuaHan.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/thanh-toan/that-bai/" + donQuaHan.getMaDonHang() + "*"));

        assertEquals("DA_HUY", donHangRepository.findById(donQuaHan.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("TC11b - Chuyển khoản QR muộn sau 5 phút bị từ chối; quá hạn 2 lần tự động khóa tài khoản khách hàng")
    void testChuyenKhoanMuonSau5PhutBiTuChoiVaKhoaTaiKhoanSau2Lan() throws Exception {
        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());
        PhuongThucThanhToan ptttVietQr = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("CHUYEN_KHOAN")
                .orElseGet(() -> phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("QR_PAY").orElseThrow());
        KhachHang kh = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-LOCK2-" + System.nanoTime())
                .hoTen("Khách Quá Hạn 2 Lần")
                .email("lock2." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("093" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());

        // Lần 1 quá hạn: hủy đơn, từ chối webhook chuyển khoản muộn, tài khoản VẪN mở
        DonHang d1 = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_LATE1_" + System.nanoTime())
                .khachHang(kh).trangThaiDonHang(ttCho).phuongThucThanhToan(ptttVietQr)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN).loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("200000")).phiVanChuyen(BigDecimal.ZERO).tongThanhToan(new BigDecimal("200000"))
                .tenNguoiNhan(kh.getHoTen()).soDienThoaiNhan(kh.getSoDienThoai()).diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(6)).build());

        Map<String, Object> kqMuon = giaoDichThanhToanService.xuLyWebhookSePay(
                "Apikey SIMPLAIN_SEPAY_2026",
                Map.of(
                        "transferType", "in",
                        "content", "Thanh toan " + d1.getMaDonHang(),
                        "transferAmount", 200000,
                        "referenceCode", "REF_LATE_" + System.nanoTime()));
        assertTrue(String.valueOf(kqMuon.get("message")).contains("5 phút"), "Phải từ chối chuyển khoản muộn: " + kqMuon);
        assertFalse(donHangRepository.findById(d1.getId()).orElseThrow().isDaThanhToan());

        donHangQuaHanThanhToanScheduler.quetVaHuyDonQuaHan();
        assertEquals("DA_HUY", donHangRepository.findById(d1.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());
        assertEquals(1, khachHangRepository.findById(kh.getId()).orElseThrow().getTrangThai(), "Lần 1 quá hạn chưa khóa tài khoản");

        // Lần 2 quá hạn: hủy đơn VÀ tự động khóa tài khoản (trangThai = 0)
        DonHang d2 = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_LATE2_" + System.nanoTime())
                .khachHang(kh).trangThaiDonHang(ttCho).phuongThucThanhToan(ptttVietQr)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN).loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("200000")).phiVanChuyen(BigDecimal.ZERO).tongThanhToan(new BigDecimal("200000"))
                .tenNguoiNhan(kh.getHoTen()).soDienThoaiNhan(kh.getSoDienThoai()).diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(6)).build());

        donHangQuaHanThanhToanScheduler.quetVaHuyDonQuaHan();
        assertEquals("DA_HUY", donHangRepository.findById(d2.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());
        assertEquals(0, khachHangRepository.findById(kh.getId()).orElseThrow().getTrangThai(), "Lần 2 quá hạn phải tự khóa tài khoản");
        assertTrue(lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(d2.getId())
                .stream().anyMatch(ls -> ls.getGhiChu() != null && ls.getGhiChu().contains("khóa tài khoản")));
    }

    @Test
    @DisplayName("TC12 - SePay Webhook (/api/payment/sepay-webhook) chặn sai API Key và tự xác nhận đơn khi đủ tiền")
    void testXuLyWebhookSePay() throws Exception {
        PhuongThucThanhToan ptttVietQr = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("CHUYEN_KHOAN")
                .orElseGet(() -> phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("QR_PAY").orElseThrow());
        donHangTest.setPhuongThucThanhToan(ptttVietQr);
        donHangRepository.save(donHangTest);
        giaoDichThanhToanService.khoiTaoGiaoDich(donHangTest, ptttVietQr);

        String payload = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of(
                "id", 987654,
                "gateway", "MBBank",
                "transferType", "in",
                "transferAmount", 350000,
                "content", "NGUYEN HA DUC TRI transfers " + donHangTest.getMaDonHang(),
                "referenceCode", "FT_SEPAY_TEST_01"
        ));

        // 1. Sai API Key -> 401
        mockMvc.perform(post("/api/payment/sepay-webhook")
                        .header("Authorization", "Apikey SAI_KEY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        assertFalse(donHangRepository.findById(donHangTest.getId()).orElseThrow().isDaThanhToan());

        // Cùng nội dung nhưng thiếu tiền hoặc trỏ vào đơn COD thì không được ghi nhận.
        String auth = "Apikey SIMPLAIN_SEPAY_2026";
        Map<String, Object> thu = new java.util.HashMap<>(Map.of("transferType", "in", "transferAmount", 349999,
                "content", donHangTest.getMaDonHang(), "referenceCode", "FT_SEPAY_TEST_01"));
        giaoDichThanhToanService.xuLyWebhookSePay(auth, thu);
        assertFalse(donHangTest.isDaThanhToan());
        donHangTest.setPhuongThucThanhToan(phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("COD").orElseThrow());
        donHangRepository.saveAndFlush(donHangTest);
        thu.put("transferAmount", 350000);
        giaoDichThanhToanService.xuLyWebhookSePay(auth, thu);
        assertFalse(donHangTest.isDaThanhToan());
        donHangTest.setPhuongThucThanhToan(ptttVietQr);
        donHangRepository.saveAndFlush(donHangTest);

        // 2. Đúng API Key & đủ tiền -> 200 và đơn tự chuyển sang DA_THANH_TOAN (DANG_XU_LY)
        mockMvc.perform(post("/api/payment/sepay-webhook")
                        .header("Authorization", "Apikey SIMPLAIN_SEPAY_2026")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.maDonHang").value(donHangTest.getMaDonHang()));

        DonHang updated = donHangRepository.findById(donHangTest.getId()).orElseThrow();
        assertTrue(updated.isDaThanhToan());
        assertEquals("DANG_XU_LY", updated.getTrangThaiDonHang().getMaTrangThai());

        // 3. Nội dung chuyển khoản thực tế MBBank/MoMo bọc dấu '-' quanh mã đơn số DH... vẫn khớp đúng đơn
        String maDonSo = "DH" + System.currentTimeMillis();
        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());
        DonHang donSo = donHangRepository.save(DonHang.builder()
                .maDonHang(maDonSo)
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVietQr)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("395000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("395000"))
                .tenNguoiNhan("Khách SePay MB")
                .soDienThoaiNhan("0912345678")
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());
        giaoDichThanhToanService.khoiTaoGiaoDich(donSo, ptttVietQr);

        thu.put("content", maDonSo);
        thu.put("transferAmount", 395000);
        giaoDichThanhToanService.xuLyWebhookSePay(auth, thu);
        assertFalse(donSo.isDaThanhToan(), "Không được dùng cùng một giao dịch để thu cho hai đơn");

        String mbPayload = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of(
                "id", 106446072,
                "gateway", "MBBank",
                "transferType", "in",
                "transferAmount", 395000,
                "content", "161245572005-" + maDonSo + "-CHUYEN TIEN-OQCH000QRZ1N-MOMO161245572005MOMO",
                "referenceCode", "FT26344626700479"
        ));

        mockMvc.perform(post("/api/payment/sepay-webhook")
                        .header("Authorization", "Apikey SIMPLAIN_SEPAY_2026")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mbPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.maDonHang").value(maDonSo));

        assertTrue(donHangRepository.findById(donSo.getId()).orElseThrow().isDaThanhToan());
    }

    @Test
    @DisplayName("TC13 - Giả lập chuyển khoản VietQR qua /thanh-toan/sandbox-xac-nhan chỉ cho phép đúng chủ đơn")
    void testGiaLapChuyenKhoanVietQrQuaSandbox() throws Exception {
        PhuongThucThanhToan ptttVietQr = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("CHUYEN_KHOAN")
                .orElse(ptttVnpay);
        TrangThaiDonHang ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());

        KhachHang chuDon = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-VQR-OWNER-" + System.nanoTime())
                .hoTen("Chủ Đơn VietQR")
                .email("vqr.owner." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("093" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());
        KhachHang khachLa = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-VQR-STRANGER-" + System.nanoTime())
                .hoTen("Khách Lạ VietQR")
                .email("vqr.stranger." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("094" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .build());

        DonHang donVietQr = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_VQR_" + System.nanoTime())
                .khachHang(chuDon)
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(ptttVietQr)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("280000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("280000"))
                .tenNguoiNhan("Chủ Đơn VietQR")
                .soDienThoaiNhan(chuDon.getSoDienThoai())
                .diaChiGiaoHang("Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());
        giaoDichThanhToanService.khoiTaoGiaoDich(donVietQr, ptttVietQr);

        // 1. Màn hình QR chỉ hiển thị nút "Giả lập chuyển khoản thành công", không lặp nút cổng Sandbox phụ
        mockMvc.perform(get("/thanh-toan/qr/" + donVietQr.getMaDonHang())
                        .sessionAttr("khachHangHienTai", chuDon))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Giả lập chuyển khoản thành công")))
                .andExpect(content().string(not(containsString("Thanh toán qua cổng QR Pay"))));

        // 2. Khách lạ không phải chủ đơn -> bị chặn 403
        mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", khachLa)
                        .param("cong", "VIETQR")
                        .param("maDonHang", donVietQr.getMaDonHang())
                        .param("thanhCong", "true"))
                .andExpect(status().isForbidden());
        assertFalse(donHangRepository.findById(donVietQr.getId()).orElseThrow().isDaThanhToan());

        // 3. Chủ đơn xác nhận -> sinh URL /thanh-toan/qrpay-return có chữ ký hợp lệ và chuyển sang đã thanh toán
        var resVqr = mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", chuDon)
                        .param("cong", "VIETQR")
                        .param("maDonHang", donVietQr.getMaDonHang())
                        .param("thanhCong", "true"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String signedReturn = resVqr.getResponse().getRedirectedUrl();
        assertNotNull(signedReturn);
        assertTrue(signedReturn.contains("/thanh-toan/qrpay-return"));

        mockMvc.perform(get(signedReturn.replaceFirst("^https?://[^/]+", ""))
                        .sessionAttr("khachHangHienTai", chuDon))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/thanh-cong/" + donVietQr.getMaDonHang()));

        assertTrue(donHangRepository.findById(donVietQr.getId()).orElseThrow().isDaThanhToan());
    }

    @Test
    @DisplayName("ZaloPay Query Sync: Bỏ qua an toàn khi appTransId rỗng hoặc đơn không dùng ZaloPay / đã thanh toán")
    void testZaloPayQuerySync_BoQuaAnToan() {
        assertTrue(zaloPayService.truyVanTrangThaiGiaoDich("", null).isEmpty());
        assertFalse(giaoDichThanhToanService.dongBoTrangThaiZaloPayNeuCan(null));
        assertFalse(giaoDichThanhToanService.dongBoTrangThaiZaloPayNeuCan(donHangTest.getId()));
    }
}
