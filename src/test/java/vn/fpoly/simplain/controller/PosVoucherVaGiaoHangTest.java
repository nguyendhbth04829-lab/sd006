package vn.fpoly.simplain.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.PosThanhToanRequest;
import vn.fpoly.simplain.dto.PosThemMatHangRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử góp ý của giảng viên cho bán hàng tại quầy:
 * - Áp dụng voucher tại quầy (máy chủ tự tính tiền giảm, ghi nhận lượt dùng).
 * - Đơn tại quầy chỉ có 2 trạng thái: Giao hàng -> Đã nhận; đơn giao hàng tính phí theo tỉnh/thành.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Voucher tại quầy và đơn POS giao hàng")
class PosVoucherVaGiaoHangTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Autowired private DonHangRepository donHangRepository;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private KhachHangRepository khachHangRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private BienTheSanPham bienThe;
    private PhuongThucThanhToan tienMat;
    private KhachHang khachHang;

    // Giao ca: thanh toán POS bắt buộc có ca DANG_MO của chính thu ngân
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbcTemplateGiaoCa;
    @Autowired private VaiTroRepository vaiTroRepositoryGiaoCa;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepositoryGiaoCa;
    @Autowired private NhanVienRepository nhanVienRepositoryGiaoCa;
    @Autowired private vn.fpoly.simplain.service.GiaoCaService giaoCaServiceTest;
    private org.springframework.mock.web.MockHttpSession sessionCa;

    @BeforeEach
    void setUp() {
        // Giao ca: tạm đóng ca thật (nếu có) trong transaction test rồi mở ca test cho thu ngân test
        vn.fpoly.simplain.giaoca.GiaoCaTestHelper.tamDongCaThatTrongTransaction(jdbcTemplateGiaoCa);
        NhanVien thuNganTest = vn.fpoly.simplain.giaoca.GiaoCaTestHelper.taoNhanVienPos(
                vaiTroRepositoryGiaoCa, vaiTroQuyenHanRepositoryGiaoCa, nhanVienRepositoryGiaoCa);
        giaoCaServiceTest.moCa(thuNganTest, vn.fpoly.simplain.dto.MoCaRequest.builder()
                .tienDauCa(BigDecimal.ZERO).ghiChu("Ca test tự động").build());
        sessionCa = vn.fpoly.simplain.giaoca.GiaoCaTestHelper.session(thuNganTest);

        tienMat = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("TIEN_MAT")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("TIEN_MAT").tenPhuongThuc("Tiền mặt tại quầy")
                        .laTrucTuyen(false).kichHoat(true).build()));
        bienThe = bienTheSanPhamRepository.findAll().stream().findFirst().orElseThrow();
        bienThe.setSoLuong(50);
        bienThe.setGiaBan(new BigDecimal("250000"));
        bienThe.setKichHoat(true);
        bienTheSanPhamRepository.save(bienThe);

        long ts = System.nanoTime() % 1000000;
        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-POSV-" + ts)
                .hoTen("Khách Test Voucher POS")
                .soDienThoai(String.format("0966%06d", ts))
                .email("kh.posv." + ts + "@simplain.vn")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
    }

    private Long taoHoaDonCoHang(int soLuong) throws Exception {
        String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Long hdcId = objectMapper.readTree(res).get("id").asLong();
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThemMatHangRequest.builder()
                                .maHoaDonChoId(hdcId).maBienTheId(bienThe.getId()).soLuong(soLuong).build())))
                .andExpect(status().isOk());
        return hdcId;
    }

    @Test
    @DisplayName("Voucher tại quầy: máy chủ tính tiền giảm theo voucher, bỏ qua số giảm gửi lên, cộng lượt dùng")
    void apDungVoucherTaiQuay() throws Exception {
        String ma = "POSTEST" + (System.currentTimeMillis() % 100000);
        MaGiamGia v = maGiamGiaRepository.save(MaGiamGia.builder()
                .maCode(ma).tenVoucher("Giảm 10% tối đa 40K").loaiGiamGia("PERCENT")
                .giaTriGiam(new BigDecimal("10")).giamToiDa(new BigDecimal("40000"))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());

        // Kiểm tra trước qua API: 2 x 250k = 500k -> 10% = 50k nhưng tối đa 40k
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", ma).param("tongTienHang", "500000")
                        .param("khachHangId", String.valueOf(khachHang.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hopLe").value(true))
                .andExpect(jsonPath("$.tienGiam").value(40000.0));

        Long hdcId = taoHoaDonCoHang(2);
        String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .maVoucher(ma.toLowerCase())
                                .tienGiamGia(new BigDecimal("999999")) // bị bỏ qua
                                .tienKhachDua(new BigDecimal("500000")).build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(res);
        assertEquals(40000.0, json.get("tienGiamGia").asDouble());
        assertEquals(460000.0, json.get("tongThanhToan").asDouble());
        assertEquals(ma, json.get("maVoucher").asText());

        DonHang dh = donHangRepository.findById(json.get("donHangId").asLong()).orElseThrow();
        assertEquals(v.getId(), dh.getMaGiamGiaId());
        assertEquals("HOAN_THANH", dh.getTrangThaiDonHang().getMaTrangThai());
        assertTrue(dh.isDaThanhToan());
        assertEquals(1, maGiamGiaRepository.findById(v.getId()).orElseThrow().getSoLuongDaDung());
    }

    @Test
    @DisplayName("Voucher không hợp lệ tại quầy: báo lỗi, không tạo đơn")
    void voucherKhongHopLeTaiQuay() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maVoucher("KHONG-TON-TAI-XYZ")
                                .tienKhachDua(new BigDecimal("500000")).build())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    @Test
    @DisplayName("Đơn POS giao hàng: bắt đầu ở Đã xác nhận (DANG_XU_LY) -> Đang giao -> Đã nhận hàng, không nhảy cóc/lùi về Chờ xác nhận")
    void donPosGiaoHangTheoQuyTrinhGiaoNhan() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(res);
        assertEquals(35000.0, json.get("phiVanChuyen").asDouble(), "Miền Trung 35.000 đ, không có phí COD");
        assertEquals(285000.0, json.get("tongThanhToan").asDouble());
        assertEquals("Đã xác nhận", json.get("tenTrangThai").asText());

        Long id = json.get("donHangId").asLong();
        DonHang dh = donHangRepository.findById(id).orElseThrow();
        assertEquals("DANG_XU_LY", dh.getTrangThaiDonHang().getMaTrangThai());
        assertTrue(dh.getDiaChiGiaoHang().endsWith("Đà Nẵng"));

        // Không được nhảy cóc sang Đã nhận hoặc lùi về Chờ xác nhận
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + id).param("maTrangThai", "HOAN_THANH"))
                .andExpect(flash().attributeExists("thongBaoLoi"));
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + id).param("maTrangThai", "CHO_XAC_NHAN"))
                .andExpect(flash().attributeExists("thongBaoLoi"));

        // Đã xác nhận -> Đang giao -> Đã nhận hàng
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + id).param("maTrangThai", "DANG_GIAO"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        assertEquals("DANG_GIAO", donHangRepository.findById(id).orElseThrow().getTrangThaiDonHang().getMaTrangThai());

        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + id).param("maTrangThai", "HOAN_THANH"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        assertEquals("HOAN_THANH", donHangRepository.findById(id).orElseThrow().getTrangThaiDonHang().getMaTrangThai());

        // Đã hoàn thành thì khóa
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + id)
                        .param("maTrangThai", "DA_HUY").param("ghiChu", "Thử hủy đơn đã hoàn thành"))
                .andExpect(flash().attributeExists("thongBaoLoi"));
    }

    @Test
    @DisplayName("Đơn POS giao hàng từ 500.000đ: miễn phí ship (0đ), vẫn bắt đầu ở DANG_XU_LY và giữ địa chỉ giao thật")
    void donPosGiaoHangTren500kMienPhiShipVanLaDonGiao() throws Exception {
        Long hdcId = taoHoaDonCoHang(2); // 2 x 250.000 = 500.000đ
        String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("500000")).build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(res);
        assertEquals(0.0, json.get("phiVanChuyen").asDouble(), "Đơn >= 500.000đ được miễn phí giao hàng");
        assertEquals(500000.0, json.get("tongThanhToan").asDouble());
        Long id = json.get("donHangId").asLong();
        DonHang dh = donHangRepository.findById(id).orElseThrow();
        assertEquals("DANG_XU_LY", dh.getTrangThaiDonHang().getMaTrangThai());
        assertFalse(dh.getDiaChiGiaoHang().startsWith("Mua và nhận hàng trực tiếp"));
    }

    @Test
    @DisplayName("Đơn POS giao hàng khách lẻ (chưa chọn khách hàng): bị chặn 400")
    void donPosGiaoHangKhachLeBiChan() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        String body = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(body.contains("khách hàng") || body.contains("tạo khách nhanh"), "Thông báo lỗi phải yêu cầu chọn/tạo khách: " + body);
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    @Test
    @DisplayName("Đơn POS giao hàng xử lý sự cố: giao thất bại (hoàn kho), thất lạc (không hoàn kho), hủy trước giao (hoàn kho) đều chờ hoàn tiền")
    void donPosGiaoHangXuLySuCoGiaoThatBaiThatLacVaHuy() throws Exception {
        // A. Giao thất bại -> hoàn kho + CHO_HOAN_TIEN
        int tonA = bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong();
        Long hdcA = taoHoaDonCoHang(1);
        String resA = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcA).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Long idA = objectMapper.readTree(resA).get("donHangId").asLong();
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + idA).param("maTrangThai", "DANG_GIAO"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + idA)
                        .param("maTrangThai", "GIAO_THAT_BAI").param("ghiChu", "Khách không nhận hàng"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        DonHang dhA = donHangRepository.findById(idA).orElseThrow();
        assertEquals("GIAO_THAT_BAI", dhA.getTrangThaiDonHang().getMaTrangThai());
        assertEquals("CHO_HOAN_TIEN", dhA.getTrangThaiHoanTien());
        assertEquals(tonA, bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong());

        // B. Thất lạc toàn bộ -> KHÔNG hoàn kho + CHO_HOAN_TIEN
        int tonB = bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong();
        Long hdcB = taoHoaDonCoHang(1);
        String resB = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcB).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Long idB = objectMapper.readTree(resB).get("donHangId").asLong();
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + idB).param("maTrangThai", "DANG_GIAO"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + idB)
                        .param("maTrangThai", "HANG_THAT_LAC").param("hangBiThatLac", "true"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        DonHang dhB = donHangRepository.findById(idB).orElseThrow();
        assertEquals("HANG_THAT_LAC", dhB.getTrangThaiDonHang().getMaTrangThai());
        assertEquals("CHO_HOAN_TIEN", dhB.getTrangThaiHoanTien());
        assertEquals(tonB - 1, bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong());

        // C. Hủy khi đang Đã xác nhận (chưa giao) -> hoàn kho + CHO_HOAN_TIEN
        int tonC = bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong();
        Long hdcC = taoHoaDonCoHang(1);
        String resC = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcC).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Long idC = objectMapper.readTree(resC).get("donHangId").asLong();
        mockMvc.perform(post("/admin/don-hang/cap-nhat-trang-thai/" + idC)
                        .param("maTrangThai", "DA_HUY").param("ghiChu", "Khách đổi ý trước khi giao"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
        DonHang dhC = donHangRepository.findById(idC).orElseThrow();
        assertEquals("DA_HUY", dhC.getTrangThaiDonHang().getMaTrangThai());
        assertEquals("CHO_HOAN_TIEN", dhC.getTrangThaiHoanTien());
        assertEquals(tonC, bienTheSanPhamRepository.findById(bienThe.getId()).orElseThrow().getSoLuong());
    }

    @Test
    @DisplayName("Đơn POS giao hàng thiếu địa chỉ: báo lỗi")
    void donPosGiaoHangThieuDiaChi() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maKhachHangId(khachHang.getId())
                                .maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    private MaGiamGia taoVoucherFreeship(String giaTri) {
        String ma = "FREESHIPT" + (System.nanoTime() % 1000000);
        return maGiamGiaRepository.save(MaGiamGia.builder()
                .maCode(ma).tenVoucher("Miễn phí vận chuyển test").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal(giaTri)).giamToiDa(new BigDecimal(giaTri))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());
    }

    @Test
    @DisplayName("Mã freeship khi Nhận tại quầy: bị từ chối, không trừ vào tiền hàng")
    void voucherFreeshipKhiNhanTaiQuayBiTuChoi() throws Exception {
        MaGiamGia v = taoVoucherFreeship("30000");

        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", v.getMaCode()).param("tongTienHang", "750000")
                        .param("khachHangId", String.valueOf(khachHang.getId()))
                        .param("hinhThucNhanHang", "NHAN_TAI_QUAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hopLe").value(false))
                .andExpect(jsonPath("$.tienGiam").value(0))
                .andExpect(jsonPath("$.thongBao").value(org.hamcrest.Matchers.containsString("chỉ áp dụng cho đơn giao hàng")));

        // Không truyền hình thức nhận (mặc định nhận tại quầy) cũng bị từ chối
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", v.getMaCode()).param("tongTienHang", "750000")
                        .param("khachHangId", String.valueOf(khachHang.getId())))
                .andExpect(jsonPath("$.hopLe").value(false));

        // Thanh toán thẳng (bỏ qua giao diện) cũng bị máy chủ chặn, không tạo đơn
        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .hinhThucNhanHang("NHAN_TAI_QUAY").maVoucher(v.getMaCode())
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest());
        assertEquals(0, maGiamGiaRepository.findById(v.getId()).orElseThrow().getSoLuongDaDung());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    @Test
    @DisplayName("Mã freeship khi Giao hàng: chỉ giảm vào phí ship, tối đa bằng phí ship")
    void voucherFreeshipKhiGiaoHang() throws Exception {
        // Đà Nẵng (miền Trung) phí 35.000 đ; mã 50.000 đ chỉ được giảm 35.000 đ
        MaGiamGia lon = taoVoucherFreeship("50000");
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", lon.getMaCode()).param("tongTienHang", "250000")
                        .param("khachHangId", String.valueOf(khachHang.getId()))
                        .param("hinhThucNhanHang", "GIAO_HANG").param("tinhThanh", "Đà Nẵng"))
                .andExpect(jsonPath("$.hopLe").value(true))
                .andExpect(jsonPath("$.voucherVanChuyen").value(true))
                .andExpect(jsonPath("$.tienGiam").value(35000.0));

        // Giao hàng nhưng chưa chọn tỉnh (chưa có phí ship): chưa áp dụng được
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", lon.getMaCode()).param("tongTienHang", "250000")
                        .param("khachHangId", String.valueOf(khachHang.getId()))
                        .param("hinhThucNhanHang", "GIAO_HANG"))
                .andExpect(jsonPath("$.hopLe").value(false));

        // Thanh toán: 250.000 - 30.000 (freeship) + 35.000 ship = 255.000
        MaGiamGia v = taoVoucherFreeship("30000");
        Long hdcId = taoHoaDonCoHang(1);
        String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu").maVoucher(v.getMaCode())
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(res);
        assertEquals(35000.0, json.get("phiVanChuyen").asDouble());
        assertEquals(30000.0, json.get("tienGiamGia").asDouble());
        assertEquals(255000.0, json.get("tongThanhToan").asDouble());
        assertEquals(1, maGiamGiaRepository.findById(v.getId()).orElseThrow().getSoLuongDaDung());
    }

    @Test
    @DisplayName("Khách vãng lai tại quầy: không cho áp voucher ở cả kiểm tra mã và thanh toán")
    void khachVangLaiKhongDuocApVoucherTaiQuay() throws Exception {
        String ma = "POSGUEST" + (System.nanoTime() % 1000000);
        MaGiamGia v = maGiamGiaRepository.save(MaGiamGia.builder()
                .maCode(ma).tenVoucher("Giảm 10% tối đa 40K").loaiGiamGia("PERCENT")
                .giaTriGiam(new BigDecimal("10")).giamToiDa(new BigDecimal("40000"))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(1)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());

        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", ma).param("tongTienHang", "500000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hopLe").value(false))
                .andExpect(jsonPath("$.tienGiam").value(0))
                .andExpect(jsonPath("$.thongBao").value(org.hamcrest.Matchers.containsString("khách hàng có tài khoản")));

        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maVoucher(ma)
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest());
        assertEquals(0, maGiamGiaRepository.findById(v.getId()).orElseThrow().getSoLuongDaDung());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }
}
