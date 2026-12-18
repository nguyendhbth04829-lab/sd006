package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.dto.ValidateVoucherResultDto;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.GoiComboService;
import vn.fpoly.simplain.service.VoucherKhachHangService;
import vn.fpoly.simplain.util.JwtUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "simplain.admin.yeu-cau-dang-nhap=true")
@DisplayName("Kiểm thử tích hợp 6 yêu cầu nghiệp vụ & phân quyền trang hệ thống")
class YeuCauNghiepVuVaPhanQuyenTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private vn.fpoly.simplain.service.GiaoCaService giaoCaService;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private GoiComboRepository goiComboRepository;
    @Autowired private SanPhamTrongComboRepository sanPhamTrongComboRepository;
    @Autowired private GoiComboService goiComboService;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private VoucherSoHuuRepository voucherSoHuuRepository;
    @Autowired private VoucherKhachHangService voucherKhachHangService;
    @Autowired private KhachHangRepository khachHangRepository;
    @Autowired private HoaDonChoRepository hoaDonChoRepository;
    @Autowired private ChiTietHoaDonChoRepository chiTietHoaDonChoRepository;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private NhanVienRepository nhanVienRepository;
    @Autowired private VaiTroRepository vaiTroRepository;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private String suffix;
    private DanhMuc dmTest;
    private SanPham spTest1;
    private SanPham spTest2;
    private GoiCombo comboTest;
    private VaiTro roleStaffTest;
    private NhanVien nvStaffTest;
    private KhachHang khTest;
    private Cookie adminCookie;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        MvcResult loginRes = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", "superadmin")
                        .param("matKhau", "hashed_pass_123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        adminCookie = loginRes.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(adminCookie);
    }

    @AfterEach
    void tearDown() {
        try {
            if (comboTest != null && comboTest.getId() != null) {
                sanPhamTrongComboRepository.deleteAll(sanPhamTrongComboRepository.findByMaComboId(comboTest.getId()));
                goiComboRepository.findById(comboTest.getId()).ifPresent(goiComboRepository::delete);
            }
            if (spTest1 != null && spTest1.getId() != null) {
                sanPhamRepository.findById(spTest1.getId()).ifPresent(sanPhamRepository::delete);
            }
            if (spTest2 != null && spTest2.getId() != null) {
                sanPhamRepository.findById(spTest2.getId()).ifPresent(sanPhamRepository::delete);
            }
            if (dmTest != null && dmTest.getId() != null) {
                danhMucRepository.findById(dmTest.getId()).ifPresent(danhMucRepository::delete);
            }
            maGiamGiaRepository.findByMaCodeIgnoreCase("SHIPTEST-" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            maGiamGiaRepository.findByMaCodeIgnoreCase("ORDERTEST-" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            maGiamGiaRepository.findByMaCodeIgnoreCase("USED_WAL_" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            maGiamGiaRepository.findByMaCodeIgnoreCase("EXP_WAL_" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            maGiamGiaRepository.findByMaCodeIgnoreCase("MIN_WAL_" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            maGiamGiaRepository.findByMaCodeIgnoreCase("OK_WAL_" + suffix).ifPresent(v -> {
                voucherSoHuuRepository.deleteAll(voucherSoHuuRepository.findAll().stream()
                        .filter(s -> v.getId().equals(s.getMaGiamGiaId())).toList());
                maGiamGiaRepository.delete(v);
            });
            if (khTest != null && khTest.getId() != null) {
                khachHangRepository.findById(khTest.getId()).ifPresent(khachHangRepository::delete);
            }
            if (nvStaffTest != null && nvStaffTest.getId() != null) {
                nhanVienRepository.findById(nvStaffTest.getId()).ifPresent(nhanVienRepository::delete);
            }
            if (roleStaffTest != null && roleStaffTest.getId() != null) {
                vaiTroQuyenHanRepository.deleteAll(vaiTroQuyenHanRepository.findByMaVaiTroId(roleStaffTest.getId()));
                vaiTroRepository.findById(roleStaffTest.getId()).ifPresent(vaiTroRepository::delete);
            }
            chiTietHoaDonChoRepository.deleteAll();
            hoaDonChoRepository.deleteAll();
        } catch (Exception ignored) {
        }
    }

    @Test
    @DisplayName("1. Ngừng kinh doanh sản phẩm tự động đóng gói Combo chứa sản phẩm và chặn mở lại combo")
    void yeuCau1_NgungBanSanPham_TuDongDongCombo() throws Exception {
        dmTest = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM Combo AutoClose " + suffix)
                .duongDanSlug("dm-autoclose-" + suffix.toLowerCase())
                .thuTuHienThi(900)
                .kichHoat(true)
                .build());

        spTest1 = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maDanhMucId(dmTest.getId())
                .maSanPham("SP-AC1-" + suffix)
                .tenSanPham("Sản phẩm AC1 " + suffix)
                .duongDanSlug("sp-ac1-" + suffix.toLowerCase())
                .chatLieu("Cotton").formDang("Regular")
                .moTaChiTiet("Mô tả chi tiết sản phẩm test auto close combo")
                .giaCoBan(new BigDecimal("200000"))
                .kichHoat(true)
                .build());

        spTest2 = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maDanhMucId(dmTest.getId())
                .maSanPham("SP-AC2-" + suffix)
                .tenSanPham("Sản phẩm AC2 " + suffix)
                .duongDanSlug("sp-ac2-" + suffix.toLowerCase())
                .chatLieu("Cotton").formDang("Regular")
                .moTaChiTiet("Mô tả chi tiết sản phẩm test auto close combo 2")
                .giaCoBan(new BigDecimal("220000"))
                .kichHoat(true)
                .build());

        comboTest = goiComboRepository.saveAndFlush(GoiCombo.builder()
                .maCombo("CB-AC-" + suffix)
                .tenCombo("Combo Auto Close " + suffix)
                .duongDanSlug("combo-ac-" + suffix.toLowerCase())
                .giaCombo(new BigDecimal("350000"))
                .soMonQuyDinh(2)
                .kichHoat(true)
                .build());

        sanPhamTrongComboRepository.saveAndFlush(new SanPhamTrongCombo(comboTest.getId(), spTest1.getId()));
        sanPhamTrongComboRepository.saveAndFlush(new SanPhamTrongCombo(comboTest.getId(), spTest2.getId()));

        // Chuyển spTest1 sang NGỪNG KINH DOANH -> comboTest phải tự động tắt kichHoat = false
        mockMvc.perform(get("/admin/san-pham/doi-trang-thai")
                        .cookie(adminCookie)
                        .param("id", String.valueOf(spTest1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("tự động đóng 1 gói combo")));

        SanPham spSau = sanPhamRepository.findById(spTest1.getId()).orElseThrow();
        assertFalse(spSau.getKichHoat());

        GoiCombo comboSau = goiComboRepository.findById(comboTest.getId()).orElseThrow();
        assertFalse(comboSau.getKichHoat(), "Combo chứa sản phẩm ngừng bán phải tự động đóng");

        // Mở lại combo trong khi spTest1 vẫn ngừng bán -> bị chặn
        assertThrows(IllegalArgumentException.class, () -> goiComboService.toggleKichHoat(comboTest.getId()));
    }

    @Test
    @DisplayName("2. Admin tạo Voucher Freeship (trừ phí ship) vs Voucher giảm tiền đơn hàng rõ ràng")
    void yeuCau2_TaoVoucherFreeshipVaDonHang() throws Exception {
        LocalDateTime now = LocalDateTime.now();

        mockMvc.perform(get("/admin/voucher/api/sinh-ma")
                        .cookie(adminCookie)
                        .param("doiTuongApDung", "VAN_CHUYEN")
                        .param("loaiGiamGia", "FIXED_AMOUNT")
                        .param("giaTriGiam", "30000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maCode", containsString("FREESHIP30K-")));

        String shipCode = "SHIPTEST-" + suffix;
        mockMvc.perform(post("/admin/voucher/tao-moi")
                        .cookie(adminCookie)
                        .param("maCode", shipCode)
                        .param("tenVoucher", "Ưu đãi giao nhanh 25K phí vận chuyển")
                        .param("doiTuongApDung", "VAN_CHUYEN")
                        .param("loaiGiamGia", "FIXED_AMOUNT")
                        .param("giaTriGiam", "25000")
                        .param("giaTriDonToiThieu", "100000")
                        .param("tongSoLuong", "100")
                        .param("gioiHanMoiUser", "1")
                        .param("ngayBatDau", now.minusDays(1).format(ISO_FMT))
                        .param("ngayKetThuc", now.plusDays(10).format(ISO_FMT))
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/voucher/hien-thi"));

        MaGiamGia shipVoucher = maGiamGiaRepository.findByMaCodeIgnoreCase(shipCode).orElseThrow();
        assertTrue(shipVoucher.isVoucherVanChuyen());

        ValidateVoucherResultDto kqShip = voucherKhachHangService.kiemTraVoucherOnline(
                shipCode, new BigDecimal("200000"), 1L, true, new BigDecimal("20000"));
        assertTrue(kqShip.isHopLe());
        assertTrue(kqShip.isVoucherVanChuyen());
        assertEquals(0, new BigDecimal("20000").compareTo(kqShip.getTienGiam()));
        assertEquals(0, new BigDecimal("200000").compareTo(kqShip.getTongThanhToanMoi()));

        String orderCode = "ORDERTEST-" + suffix;
        mockMvc.perform(post("/admin/voucher/tao-moi")
                        .cookie(adminCookie)
                        .param("maCode", orderCode)
                        .param("tenVoucher", "Giảm 40K đơn từ 200K")
                        .param("doiTuongApDung", "TIEN_HANG")
                        .param("loaiGiamGia", "FIXED_AMOUNT")
                        .param("giaTriGiam", "40000")
                        .param("giaTriDonToiThieu", "200000")
                        .param("tongSoLuong", "100")
                        .param("gioiHanMoiUser", "1")
                        .param("ngayBatDau", now.minusDays(1).format(ISO_FMT))
                        .param("ngayKetThuc", now.plusDays(10).format(ISO_FMT))
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection());

        MaGiamGia orderVoucher = maGiamGiaRepository.findByMaCodeIgnoreCase(orderCode).orElseThrow();
        assertFalse(orderVoucher.isVoucherVanChuyen());
    }

    @Test
    @DisplayName("3. Sau khi đăng nhập Admin/CMS, hóa đơn chờ POS cũ bị xóa trống hoàn toàn")
    void yeuCau3_DangNhapXoaHetHoaDonChoCu() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeFalse(giaoCaService.coCaDangMo(),
                "Simpl6 đang có ca DANG_MO thật: đăng nhập không xóa hóa đơn chờ (luật giao ca), bỏ qua test này.");
        HoaDonCho hdcCu = hoaDonChoRepository.saveAndFlush(HoaDonCho.builder()
                .maHoaDon("HDC-CU-" + suffix)
                .tenKhachHang("Khách cũ còn tồn đọng")
                .trangThai("CHO_THANH_TOAN")
                .ngayTao(LocalDateTime.now().minusHours(3))
                .build());

        BienTheSanPham bt = bienTheSanPhamRepository.findAll().stream().findFirst().orElse(null);
        if (bt != null) {
            chiTietHoaDonChoRepository.saveAndFlush(ChiTietHoaDonCho.builder()
                    .maHoaDonChoId(hdcCu.getId())
                    .maBienTheId(bt.getId())
                    .soLuong(2)
                    .donGia(new BigDecimal("150000"))
                    .thanhTien(new BigDecimal("300000"))
                    .build());
        }

        assertTrue(hoaDonChoRepository.count() > 0);

        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", "superadmin")
                        .param("matKhau", "hashed_pass_123"))
                .andExpect(status().is3xxRedirection());

        assertEquals(0, chiTietHoaDonChoRepository.count(), "Chi tiết hóa đơn chờ cũ phải bị xóa sạch khi đăng nhập");
        assertEquals(0, hoaDonChoRepository.count(), "Hóa đơn chờ cũ phải bị xóa sạch khi đăng nhập");
    }

    @Test
    @DisplayName("4. Ví voucher khách hàng ẩn toàn bộ mã đã dùng hoặc không đủ điều kiện áp dụng")
    void yeuCau4_ViVoucherAnMaDaDungVaKhongDuDieuKien() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        khTest = khachHangRepository.saveAndFlush(KhachHang.builder()
                .maKhachHang("KH-WAL-" + suffix)
                .hoTen("Khách Ví " + suffix)
                .email("khwal." + suffix.toLowerCase() + "@test.vn")
                .soDienThoai("096" + String.format("%07d", Math.abs(suffix.hashCode()) % 10000000))
                .trangThai(1)
                .ngayTao(now)
                .build());
        Cookie khCookie = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khTest));

        MaGiamGia vUsed = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("USED_WAL_" + suffix).tenVoucher("Đã dùng 20K").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("20000")).giaTriDonToiThieu(BigDecimal.ZERO)
                .tongSoLuong(50).soLuongDaDung(1).gioiHanMoiUser(1)
                .ngayBatDau(now.minusDays(2)).ngayKetThuc(now.plusDays(10)).kichHoat(true).build());
        MaGiamGia vExp = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("EXP_WAL_" + suffix).tenVoucher("Hết hạn 20K").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("20000")).giaTriDonToiThieu(BigDecimal.ZERO)
                .tongSoLuong(50).soLuongDaDung(0).gioiHanMoiUser(1)
                .ngayBatDau(now.minusDays(5)).ngayKetThuc(now.minusHours(1)).kichHoat(true).build());
        MaGiamGia vMinHigh = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("MIN_WAL_" + suffix).tenVoucher("Giảm 50K đơn từ 500K").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("50000")).giaTriDonToiThieu(new BigDecimal("500000"))
                .tongSoLuong(50).soLuongDaDung(0).gioiHanMoiUser(1)
                .ngayBatDau(now.minusDays(2)).ngayKetThuc(now.plusDays(10)).kichHoat(true).build());
        MaGiamGia vOk = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("OK_WAL_" + suffix).tenVoucher("Giảm 15K đơn từ 100K").loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("15000")).giaTriDonToiThieu(new BigDecimal("100000"))
                .tongSoLuong(50).soLuongDaDung(0).gioiHanMoiUser(1)
                .ngayBatDau(now.minusDays(2)).ngayKetThuc(now.plusDays(10)).kichHoat(true).build());

        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder().maKhachHangId(khTest.getId()).maGiamGiaId(vUsed.getId()).daSuDung(true).ngayNhan(now).ngaySuDung(now).build());
        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder().maKhachHangId(khTest.getId()).maGiamGiaId(vExp.getId()).daSuDung(false).ngayNhan(now).build());
        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder().maKhachHangId(khTest.getId()).maGiamGiaId(vMinHigh.getId()).daSuDung(false).ngayNhan(now).build());
        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder().maKhachHangId(khTest.getId()).maGiamGiaId(vOk.getId()).daSuDung(false).ngayNhan(now).build());

        // Mở trang Ví voucher: không còn tab DA_DUNG / HET_HAN và mã đã dùng / hết hạn không xuất hiện
        mockMvc.perform(get("/khach-hang/voucher").cookie(khCookie).param("tab", "vi-cua-toi"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("tongVoucherKhaDung", 2L))
                .andExpect(content().string(containsString(vOk.getMaCode())));

        // API lọc theo giá trị đơn hàng 200k: ẩn luôn vMinHigh (yêu cầu 500k), chỉ còn duy nhất vOk
        mockMvc.perform(get("/khach-hang/api/voucher/vi-voucher")
                        .cookie(khCookie)
                        .param("tongTienHang", "200000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].maCode").value(vOk.getMaCode()));
    }

    @Test
    @DisplayName("5. Trang chi tiết sản phẩm cho phép nhấn vào ảnh để mở hộp xem ảnh phóng to (Lightbox)")
    void yeuCau5_ChiTietSanPhamCoLightboxXemAnh() throws Exception {
        SanPham spActive = sanPhamRepository.findAll().stream()
                .filter(s -> Boolean.TRUE.equals(s.getKichHoat()))
                .findFirst().orElse(null);
        if (spActive == null) return;

        mockMvc.perform(get("/cua-hang/san-pham/" + spActive.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"modalLightboxAnh\"")))
                .andExpect(content().string(containsString("onclick=\"moLightboxAnhSanPham()\"")));
    }

    @Test
    @DisplayName("6. Phân quyền đủ từng trang cho vai trò nhân viên & chặn phân quyền ADMIN / vai trò khách")
    void yeuCau6_PhanQuyenDuTungTrang_ChiChoNhanVien() throws Exception {
        // Tạo vai trò nhân viên chỉ có quyền 2 trang cụ thể: VOUCHER và SAN_PHAM
        mockMvc.perform(post("/admin/vai-tro/them")
                        .cookie(adminCookie)
                        .param("maVaiTro", "NV_CUSTOM_" + suffix)
                        .param("tenVaiTro", "Nhân viên tùy chỉnh " + suffix)
                        .param("trangThai", "1")
                        .param("danhSachQuyen", "VOUCHER", "SAN_PHAM"))
                .andExpect(status().is3xxRedirection());

        roleStaffTest = vaiTroRepository.findByMaVaiTro("NV_CUSTOM_" + suffix).orElseThrow();
        nvStaffTest = nhanVienRepository.saveAndFlush(NhanVien.builder()
                .maNhanVien("NVC_" + suffix)
                .hoTen("Nhân Viên Custom " + suffix)
                .tenDangNhap("nv_custom_" + suffix.toLowerCase())
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .vaiTro(roleStaffTest)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        MvcResult staffLogin = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", nvStaffTest.getTenDangNhap())
                        .param("matKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie staffCookie = staffLogin.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(staffCookie);

        // Trang được cấp (VOUCHER, SAN_PHAM) -> 200 OK
        mockMvc.perform(get("/admin/voucher/hien-thi").cookie(staffCookie)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(staffCookie)).andExpect(status().isOk());

        // Trang cùng nhóm cũ nhưng KHÔNG được cấp (COMBO, FLASH_SALE, NHAP_HANG, DANH_MUC) -> BỊ CHẶN
        mockMvc.perform(get("/admin/combo/hien-thi").cookie(staffCookie))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/admin/nhap-hang/hien-thi").cookie(staffCookie))
                .andExpect(status().is3xxRedirection());

        // Bảo vệ ADMIN: không cho phép sửa bớt quyền của ADMIN
        VaiTro roleAdmin = vaiTroRepository.findByMaVaiTro("ADMIN").orElseThrow();
        mockMvc.perform(post("/admin/vai-tro/sua/" + roleAdmin.getId())
                        .cookie(adminCookie)
                        .param("id", String.valueOf(roleAdmin.getId()))
                        .param("maVaiTro", "ADMIN")
                        .param("tenVaiTro", roleAdmin.getTenVaiTro())
                        .param("trangThai", "1")
                        .param("danhSachQuyen", "VOUCHER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoLoi", containsString("ADMIN")));

        // Chặn tạo vai trò khách hàng trong màn hình phân quyền nhân viên
        mockMvc.perform(post("/admin/vai-tro/them")
                        .cookie(adminCookie)
                        .param("maVaiTro", "KHACH_HANG")
                        .param("tenVaiTro", "Khách hàng")
                        .param("trangThai", "1")
                        .param("danhSachQuyen", "VOUCHER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoLoi", containsString("Nhân viên")));

        // Chặn sửa / cấp quyền cho vai trò KHACH_HANG nếu tồn tại trong DB
        vaiTroRepository.findByMaVaiTro("KHACH_HANG").ifPresent(vtKh -> {
            try {
                mockMvc.perform(post("/admin/vai-tro/sua/" + vtKh.getId())
                                .cookie(adminCookie)
                                .param("id", String.valueOf(vtKh.getId()))
                                .param("maVaiTro", "KHACH_HANG")
                                .param("tenVaiTro", vtKh.getTenVaiTro())
                                .param("trangThai", "1")
                                .param("danhSachQuyen", "VOUCHER"))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(flash().attribute("thongBaoLoi", containsString("Nhân viên")));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }
}
