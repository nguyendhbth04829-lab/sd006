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
    @Autowired private HoaDonChoRepository hoaDonChoRepository;
    @Autowired private ChiTietHoaDonChoRepository chiTietHoaDonChoRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private BienTheSanPham bienThe;
    private PhuongThucThanhToan tienMat;
    private KhachHang khachHang;

    // Thu ngân test có quyền BAN_HANG_POS để qua kiểm tra phân quyền API thanh toán
    @Autowired private VaiTroRepository vaiTroRepositoryPos;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepositoryPos;
    @Autowired private NhanVienRepository nhanVienRepositoryPos;
    private org.springframework.mock.web.MockHttpSession sessionCa;

    private static org.springframework.mock.web.MockHttpSession taoSessionPos(
            VaiTroRepository vaiTroRepo, VaiTroQuyenHanRepository quyenRepo, NhanVienRepository nvRepo) {
        String h = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        VaiTro vt = vaiTroRepo.saveAndFlush(VaiTro.builder()
                .maVaiTro("VT_TEST_POS_" + h)
                .tenVaiTro("Thu ngân test POS " + h)
                .trangThai(1)
                .build());
        quyenRepo.saveAndFlush(VaiTroQuyenHan.builder()
                .maVaiTroId(vt.getId())
                .maQuyen("BAN_HANG_POS")
                .build());
        NhanVien nv = nvRepo.saveAndFlush(NhanVien.builder()
                .maNhanVien("NV-TEST-POS-" + h)
                .hoTen("Nhân viên test POS " + h)
                .tenDangNhap("nv_test_pos_" + h.toLowerCase())
                .matKhauHash("khong-dung-de-dang-nhap")
                .email("nv_test_pos_" + h.toLowerCase() + "@test.simplain.vn")
                .vaiTro(vt)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
        org.springframework.mock.web.MockHttpSession s = new org.springframework.mock.web.MockHttpSession();
        vn.fpoly.simplain.dto.XacThucNhanVienResponse xt = new vn.fpoly.simplain.dto.XacThucNhanVienResponse();
        xt.setId(nv.getId());
        xt.setMaNhanVien(nv.getMaNhanVien());
        xt.setHoTen(nv.getHoTen());
        xt.setTenDangNhap(nv.getTenDangNhap());
        xt.setMaVaiTro(vt.getMaVaiTro());
        s.setAttribute("nhanVienHienTai", xt);
        return s;
    }

    @BeforeEach
    void setUp() {
        sessionCa = taoSessionPos(vaiTroRepositoryPos, vaiTroQuyenHanRepositoryPos, nhanVienRepositoryPos);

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
    @DisplayName("Đơn POS chỉ nhận tại quầy: từ chối GIAO_HANG (400) và đã gỡ API tính phí vận chuyển")
    void donPosGiaoHangChiCoHaiTrangThai() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu")
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("chỉ hỗ trợ nhận hàng trực tiếp tại quầy")));

        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/phi-van-chuyen").param("tinhThanh", "Đà Nẵng"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    @Test
    @DisplayName("Đơn POS gửi GIAO_HANG thiếu địa chỉ cũng bị từ chối vì POS không giao hàng")
    void donPosGiaoHangThieuDiaChi() throws Exception {
        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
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
    @DisplayName("Mã freeship tại quầy luôn bị từ chối kể cả khi client gửi GIAO_HANG")
    void voucherFreeshipKhiGiaoHang() throws Exception {
        MaGiamGia lon = taoVoucherFreeship("50000");
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
                        .param("maVoucher", lon.getMaCode()).param("tongTienHang", "250000")
                        .param("khachHangId", String.valueOf(khachHang.getId()))
                        .param("hinhThucNhanHang", "GIAO_HANG").param("tinhThanh", "Đà Nẵng"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hopLe").value(false))
                .andExpect(jsonPath("$.tienGiam").value(0));

        Long hdcId = taoHoaDonCoHang(1);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .hinhThucNhanHang("GIAO_HANG").tinhThanh("Đà Nẵng")
                                .diaChiGiaoHang("12 Bạch Đằng, Hải Châu").maVoucher(lon.getMaCode())
                                .tienKhachDua(new BigDecimal("300000")).build())))
                .andExpect(status().isBadRequest());
        assertEquals(0, maGiamGiaRepository.findById(lon.getId()).orElseThrow().getSoLuongDaDung());
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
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

    // ===== Chống thu lệch tiền khi giá / mức giảm voucher đổi lúc thu ngân bấm thanh toán =====

    private MaGiamGia taoVoucherCoDinhPos(String giaTriGiam) {
        return maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("POSHT" + (System.nanoTime() % 100000000L))
                .tenVoucher("Giảm cố định kiểm thử").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal(giaTriGiam))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());
    }

    @Test
    @DisplayName("POS: admin đổi giá bán sau khi thêm vào hóa đơn chờ -> tongTienHangHienThi lệch bị chặn 400, không tạo đơn, giữ hóa đơn chờ")
    void thanhToan_tongTienHangHienThiLech_biChan() throws Exception {
        Long hdcId = taoHoaDonCoHang(2); // thu ngân thấy 2 x 250.000 = 500.000đ
        bienThe.setGiaBan(new BigDecimal("260000"));
        bienTheSanPhamRepository.saveAndFlush(bienThe);
        long soDonTruoc = donHangRepository.count();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .tongTienHangHienThi(new BigDecimal("500000"))
                                .tienGiamGiaHienThi(BigDecimal.ZERO)
                                .tienKhachDua(new BigDecimal("600000")).build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString(
                        "Tổng tiền hàng vừa được cập nhật từ 500.000 đ sang 520.000 đ")));

        assertEquals(soDonTruoc, donHangRepository.count(), "Không được tạo đơn");
        assertTrue(hoaDonChoRepository.findById(hdcId).isPresent(), "Hóa đơn chờ phải giữ nguyên");
        assertEquals(1, chiTietHoaDonChoRepository.findByMaHoaDonChoIdOrderByIdAsc(hdcId).size());
    }

    @Test
    @DisplayName("POS: voucher còn hiệu lực nhưng admin đổi mức giảm -> tienGiamGiaHienThi lệch bị chặn 400, không tạo đơn, không ghi lượt voucher")
    void thanhToan_tienGiamGiaHienThiLech_biChan() throws Exception {
        MaGiamGia v = taoVoucherCoDinhPos("20000");
        Long hdcId = taoHoaDonCoHang(2);
        v.setGiaTriGiam(new BigDecimal("30000"));
        maGiamGiaRepository.saveAndFlush(v);
        long soDonTruoc = donHangRepository.count();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .maVoucher(v.getMaCode())
                                .tongTienHangHienThi(new BigDecimal("500000"))
                                .tienGiamGiaHienThi(new BigDecimal("20000"))
                                .tienKhachDua(new BigDecimal("500000")).build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString(
                        "Mức giảm voucher vừa được cập nhật từ 20.000 đ sang 30.000 đ")));

        assertEquals(soDonTruoc, donHangRepository.count(), "Không được tạo đơn");
        assertTrue(hoaDonChoRepository.findById(hdcId).isPresent(), "Hóa đơn chờ phải giữ nguyên");
        assertEquals(0, maGiamGiaRepository.findById(v.getId()).orElseThrow().getSoLuongDaDung(), "Không ghi nhận lượt voucher");
    }

    @Test
    @DisplayName("POS: tongTienHangHienThi và tienGiamGiaHienThi khớp -> thanh toán thành công")
    void thanhToan_soHienThiKhop_thanhCong() throws Exception {
        MaGiamGia v = taoVoucherCoDinhPos("20000");
        Long hdcId = taoHoaDonCoHang(2);
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId).maPhuongThucId(tienMat.getId())
                                .maKhachHangId(khachHang.getId())
                                .maVoucher(v.getMaCode())
                                .tongTienHangHienThi(new BigDecimal("500000"))
                                .tienGiamGiaHienThi(new BigDecimal("20000"))
                                .tienKhachDua(new BigDecimal("480000")).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tongThanhToan").value(480000.0));
    }
}
