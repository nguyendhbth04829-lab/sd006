package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.AfterEach;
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
import vn.fpoly.simplain.service.GiaoDichThanhToanService;
import vn.fpoly.simplain.service.payment.ShopeePayService;
import vn.fpoly.simplain.util.EmvQrUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tích hợp cho luồng thanh toán QR Pay (VietinBank / VietQR),
 * Ví ShopeePay (kiểu napthe.vn), liên kết Admin Cổng thanh toán, Khách hàng và POS.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Tích hợp QR Pay & ShopeePay")
class QrPayAndShopeePayIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PhuongThucThanhToanRepository phuongThucThanhToanRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private GiaoDichThanhToanRepository giaoDichThanhToanRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private GiaoDichThanhToanService giaoDichThanhToanService;

    @Autowired
    private ShopeePayService shopeePayService;

    private KhachHang khachHangTest;
    private TrangThaiDonHang ttCho;
    private final List<Long> createdOrderIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        ttCho = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());

        khachHangTest = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-QRSP-" + System.nanoTime())
                .hoTen("Khách Test QRPay ShopeePay")
                .email("qrsp." + System.nanoTime() + "@simplain.vn")
                .soDienThoai("098" + String.format("%07d", Math.abs(System.nanoTime() % 10000000)))
                .matKhauHash("secret")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
    }

    @AfterEach
    void tearDown() {
        for (Long dhId : createdOrderIds) {
            try {
                List<GiaoDichThanhToan> gdList = giaoDichThanhToanRepository.findByDonHangIdOrderByIdDesc(dhId);
                giaoDichThanhToanRepository.deleteAll(gdList);
                donHangRepository.deleteById(dhId);
            } catch (Exception ignored) {
            }
        }
        createdOrderIds.clear();
        if (khachHangTest != null && khachHangTest.getId() != null) {
            try {
                khachHangRepository.deleteById(khachHangTest.getId());
            } catch (Exception ignored) {
            }
        }
    }

    private DonHang taoDonHangTest(PhuongThucThanhToan pttt) {
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_QRSP_" + System.nanoTime())
                .khachHang(khachHangTest)
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(pttt)
                .tongTienHang(new BigDecimal("250000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("250000"))
                .tenNguoiNhan(khachHangTest.getHoTen())
                .soDienThoaiNhan(khachHangTest.getSoDienThoai())
                .diaChiGiaoHang("100 Phố Huế, Hai Bà Trưng, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());
        createdOrderIds.add(dh.getId());
        return dh;
    }

    @Test
    @DisplayName("TC1 - Seeder khởi tạo QR_PAY (VietinBank) & SHOPEEPAY đang bật cùng COD và TIEN_MAT")
    void testSeederGatewaysInitializedAndActive() {
        PhuongThucThanhToan qrPay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("QR_PAY").orElse(null);
        PhuongThucThanhToan shopeePay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("SHOPEEPAY").orElse(null);
        PhuongThucThanhToan cod = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("COD").orElse(null);
        PhuongThucThanhToan tienMat = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("TIEN_MAT").orElse(null);

        assertNotNull(qrPay, "Phải có cổng QR_PAY trong DB");
        assertEquals("VIETQR", qrPay.getLoaiCong());
        assertTrue(qrPay.getCauHinh().contains("106886470388"));
        assertTrue(qrPay.getCauHinh().contains("DO HUU BAO NGUYEN"));

        assertNotNull(shopeePay, "Phải có cổng SHOPEEPAY trong DB");
        assertEquals("SHOPEEPAY", shopeePay.getLoaiCong());

        if (cod != null) {
            assertTrue(Boolean.TRUE.equals(cod.getKichHoat()));
        }
        if (tienMat != null) {
            assertTrue(Boolean.TRUE.equals(tienMat.getKichHoat()));
        }
    }

    @Test
    @DisplayName("TC2 - Luồng QR Pay hoàn chỉnh: QR VietinBank -> Gateway Sandbox -> Signed Return -> Đã thanh toán")
    void testQrPayFullSandboxFlow() throws Exception {
        PhuongThucThanhToan qrPay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("QR_PAY").orElseThrow();
        DonHang dh = taoDonHangTest(qrPay);

        mockMvc.perform(get("/thanh-toan/qr/" + dh.getMaDonHang())
                        .sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thanh-toan-qr"))
                .andExpect(content().string(containsString("970415-106886470388")))
                .andExpect(content().string(containsString("DO HUU BAO NGUYEN")));

        mockMvc.perform(get("/thanh-toan/qrpay-gateway")
                        .param("maDonHang", dh.getMaDonHang())
                        .sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/qrpay-gateway"))
                .andExpect(content().string(containsString("106886470388")));

        GiaoDichThanhToan gdCho = giaoDichThanhToanRepository.findTopByDonHangIdOrderByIdDesc(dh.getId()).orElseThrow();

        String redirectUrl = mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", khachHangTest)
                        .param("cong", "VIETQR")
                        .param("maDonHang", dh.getMaDonHang())
                        .param("maGiaoDich", gdCho.getMaGiaoDichNoiBo())
                        .param("thanhCong", "true"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        assertNotNull(redirectUrl);
        assertTrue(redirectUrl.contains("/thanh-toan/qrpay-return"));

        mockMvc.perform(get(redirectUrl).sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/thanh-cong/" + dh.getMaDonHang()));

        DonHang dhAfter = donHangRepository.findById(dh.getId()).orElseThrow();
        assertTrue(dhAfter.isDaThanhToan());
        GiaoDichThanhToan gdAfter = giaoDichThanhToanRepository.findTopByDonHangIdOrderByIdDesc(dh.getId()).orElseThrow();
        assertEquals(GiaoDichThanhToanService.TRANG_THAI_THANH_CONG, gdAfter.getTrangThai());
    }

    @Test
    @DisplayName("TC3 - Luồng ShopeePay hoàn chỉnh + Chặn IPN sai chữ ký (errcode=403)")
    void testShopeePayFullSandboxFlowAndInvalidIpnRejected() throws Exception {
        PhuongThucThanhToan shopeePay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("SHOPEEPAY").orElseThrow();
        DonHang dh = taoDonHangTest(shopeePay);

        mockMvc.perform(get("/thanh-toan/qr/" + dh.getMaDonHang())
                        .sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thanh-toan-qr"))
                .andExpect(content().string(containsString("ShopeePay")));

        mockMvc.perform(get("/thanh-toan/shopeepay-gateway")
                        .param("maDonHang", dh.getMaDonHang())
                        .sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/shopeepay-gateway"))
                .andExpect(content().string(containsString("Ví ShopeePay")));

        GiaoDichThanhToan gdCho = giaoDichThanhToanRepository.findTopByDonHangIdOrderByIdDesc(dh.getId()).orElseThrow();

        // IPN sai chữ ký phải bị từ chối với errcode=403
        mockMvc.perform(post("/api/payment/shopeepay-ipn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + gdCho.getMaGiaoDichNoiBo() + "\",\"maDonHang\":\"" + dh.getMaDonHang()
                                + "\",\"amount\":\"250000\",\"resultCode\":\"0\",\"signature\":\"BAD_SIG\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errcode", is(403)));

        // Thực hiện xác nhận qua ShopeePay Sandbox
        String redirectUrl = mockMvc.perform(post("/thanh-toan/sandbox-xac-nhan")
                        .sessionAttr("khachHangHienTai", khachHangTest)
                        .param("cong", "SHOPEEPAY")
                        .param("maDonHang", dh.getMaDonHang())
                        .param("maGiaoDich", gdCho.getMaGiaoDichNoiBo())
                        .param("thanhCong", "true"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        assertNotNull(redirectUrl);
        assertTrue(redirectUrl.contains("/thanh-toan/shopeepay-return"));

        mockMvc.perform(get(redirectUrl).sessionAttr("khachHangHienTai", khachHangTest))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan/thanh-cong/" + dh.getMaDonHang()));

        DonHang dhAfter = donHangRepository.findById(dh.getId()).orElseThrow();
        assertTrue(dhAfter.isDaThanhToan());
        GiaoDichThanhToan gdAfter = giaoDichThanhToanRepository.findTopByDonHangIdOrderByIdDesc(dh.getId()).orElseThrow();
        assertEquals(GiaoDichThanhToanService.TRANG_THAI_THANH_CONG, gdAfter.getTrangThai());
    }

    @Test
    @DisplayName("TC4 - Admin Quản lý Khách hàng API trả về cổng thanh toán và lịch sử giao dịch của khách")
    void testAdminCustomerApiIncludesPaymentMethodsAndTransactions() throws Exception {
        PhuongThucThanhToan shopeePay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("SHOPEEPAY").orElseThrow();
        DonHang dh = taoDonHangTest(shopeePay);
        giaoDichThanhToanService.khoiTaoGiaoDich(dh, shopeePay);

        mockMvc.perform(get("/admin/khach-hang/api/" + khachHangTest.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSachDonHang[0].maDonHang", is(dh.getMaDonHang())))
                .andExpect(jsonPath("$.danhSachDonHang[0].tenPhuongThuc", containsString("ShopeePay")))
                .andExpect(jsonPath("$.danhSachDonHang[0].daThanhToan", is(false)))
                .andExpect(jsonPath("$.danhSachGiaoDich[0].maDonHang", is(dh.getMaDonHang())))
                .andExpect(jsonPath("$.danhSachGiaoDich[0].tenPhuongThuc", containsString("ShopeePay")));
    }

    @Test
    @DisplayName("TC5 - Màn hình POS hiển thị nút QR Pay và ShopeePay đồng bộ từ Admin DB")
    void testPosDisplaysQrPayAndShopeePayFromDb() throws Exception {
        PhuongThucThanhToan qrPay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("QR_PAY").orElseThrow();
        PhuongThucThanhToan shopeePay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("SHOPEEPAY").orElseThrow();
        qrPay.setKichHoat(true);
        shopeePay.setKichHoat(true);
        phuongThucThanhToanRepository.saveAndFlush(qrPay);
        phuongThucThanhToanRepository.saveAndFlush(shopeePay);

        mockMvc.perform(get("/admin/ban-hang-tai-quay"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/ban-hang-tai-quay/index"))
                .andExpect(model().attribute("ptttQrPayId", is(qrPay.getId())))
                .andExpect(model().attribute("ptttShopeePayId", is(shopeePay.getId())))
                .andExpect(model().attribute("posQrAccountNo", is("106886470388")))
                .andExpect(model().attribute("posQrAccountName", is("DO HUU BAO NGUYEN")))
                .andExpect(model().attribute("posShopeeMerchantName", is("DO HUU BAO NGUYEN")))
                .andExpect(model().attribute("posShopeeQrRaw", is(ShopeePayService.SHOPEEPAY_DEFAULT_QR_RAW)))
                .andExpect(content().string(containsString("btnPtttQrPay")))
                .andExpect(content().string(containsString("btnPtttShopeePay")));
    }

    @Test
    @DisplayName("TC6 - Sinh mã EMVCo QR ShopeePay động chuẩn CRC16-CCITT quét được thật trên app")
    void testShopeePayDynamicEmvCoQrValidChecksumAndAmount() {
        String baseQr = ShopeePayService.SHOPEEPAY_DEFAULT_QR_RAW;
        String baseBody = baseQr.substring(0, baseQr.length() - 4);
        assertEquals("AA81", EmvQrUtils.crc16CcittFalse(baseBody));

        String dynamicQr = EmvQrUtils.taoChuoiEmvQrDong(baseQr, 250000L, "DH 12345");
        assertTrue(dynamicQr.startsWith("000201010212"));
        assertTrue(dynamicQr.contains("SPAY126245928556540"));
        assertTrue(dynamicQr.contains("5406250000"));
        assertTrue(dynamicQr.contains("62120808DH 12345"));
        String expectedCrc = EmvQrUtils.crc16CcittFalse(dynamicQr.substring(0, dynamicQr.length() - 4));
        assertTrue(dynamicQr.endsWith("6304" + expectedCrc));

        PhuongThucThanhToan shopeePay = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("SHOPEEPAY").orElseThrow();
        DonHang dh = taoDonHangTest(shopeePay);
        PaymentUrlResponse res = shopeePayService.taoUrlThanhToan(
                dh, "TXN_SP_" + System.currentTimeMillis(), "127.0.0.1", "http://localhost:8080/thanh-toan/shopeepay-return", shopeePay);
        assertTrue(res.getQrCodeUrl().contains("SPAY126245928556540"));
        assertTrue(res.getQrCodeUrl().contains("5406250000"));
        assertFalse(res.getQrCodeUrl().contains("SHOPEEPAY%7CCLIENT"));
        assertEquals("DO HUU BAO NGUYEN", res.getTenDonViThuHuong());
    }
}
