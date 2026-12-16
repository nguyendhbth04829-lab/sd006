package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "simplain.admin.yeu-cau-dang-nhap=true")
@DisplayName("Hồi quy Nhóm 9: Bảo mật, Đăng nhập & Phân quyền")
class BaoMatDangNhapPhanQuyenRegressionTest {

    /** Không gửi email OTP thật tới các địa chỉ test khi chạy test. */
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private org.springframework.mail.javamail.JavaMailSender mailSender;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private QuenMatKhauOtpRepository quenMatKhauOtpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEST_ROLE_CODE = "SEC9_ROLE_TEST";
    private static final String TEST_NV_USERNAME = "sec9_nv_test";
    private static final String TEST_KH_EMAIL = "sec9.khachhang." + (System.currentTimeMillis() % 100000) + "@gmail.com";
    private static final String TEST_KH_SDT = "097" + String.format("%07d", System.currentTimeMillis() % 10000000L);
    private static final String TEST_MA_DON = "DH-SEC9-" + (System.currentTimeMillis() % 100000);

    private VaiTro vaiTroTest;
    private NhanVien nhanVienTest;
    private KhachHang khachHangTest;
    private DonHang donHangTest;

    @BeforeEach
    void setUp() {
        donDep();

        vaiTroTest = vaiTroRepository.save(VaiTro.builder()
                .maVaiTro(TEST_ROLE_CODE)
                .tenVaiTro("Vai trò Test Bảo Mật 9")
                .trangThai(1)
                .build());

        vaiTroQuyenHanRepository.save(VaiTroQuyenHan.builder()
                .maVaiTroId(vaiTroTest.getId())
                .maQuyen("DASHBOARD")
                .build());
        vaiTroQuyenHanRepository.save(VaiTroQuyenHan.builder()
                .maVaiTroId(vaiTroTest.getId())
                .maQuyen("SAN_PHAM")
                .build());

        nhanVienTest = nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_SEC9_01")
                .hoTen("Nhân Viên Bảo Mật")
                .tenDangNhap(TEST_NV_USERNAME)
                .email("sec9.nv@simplain.vn")
                .matKhauHash(passwordEncoder.encode("OldPass@123"))
                .vaiTro(vaiTroTest)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        khachHangTest = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH_SEC9_" + (System.currentTimeMillis() % 100000))
                .hoTen("Khách Hàng Bảo Mật")
                .email(TEST_KH_EMAIL)
                .soDienThoai(TEST_KH_SDT)
                .matKhauHash(passwordEncoder.encode("KhachPass@123"))
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        TrangThaiDonHang ttChoXacNhan = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("CHO_XAC_NHAN")
                        .tenTrangThai("Chờ xác nhận")
                        .build()));

        donHangTest = donHangRepository.save(DonHang.builder()
                .maDonHang(TEST_MA_DON)
                .khachHang(khachHangTest)
                .trangThaiDonHang(ttChoXacNhan)
                .loaiDonHang("ONLINE")
                .tenNguoiNhan(khachHangTest.getHoTen())
                .soDienThoaiNhan(TEST_KH_SDT)
                .diaChiGiaoHang("Hà Nội")
                .tongTienHang(new BigDecimal("300000"))
                .tongThanhToan(new BigDecimal("300000"))
                .ngayTao(LocalDateTime.now())
                .build());
    }

    @AfterEach
    void tearDown() {
        donDep();
    }

    private void donDep() {
        try {
            quenMatKhauOtpRepository.deleteAll(quenMatKhauOtpRepository.findByEmailAndDaSuDungFalse(TEST_KH_EMAIL));
            quenMatKhauOtpRepository.findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(TEST_KH_EMAIL, "KHACH_HANG")
                    .ifPresent(quenMatKhauOtpRepository::delete);
        } catch (Exception ignored) {}
        donHangRepository.findByMaDonHang(TEST_MA_DON).ifPresent(donHangRepository::delete);
        khachHangRepository.findByEmail(TEST_KH_EMAIL).ifPresent(khachHangRepository::delete);
        khachHangRepository.findBySoDienThoai(TEST_KH_SDT).ifPresent(khachHangRepository::delete);
        nhanVienRepository.findByTenDangNhap(TEST_NV_USERNAME).ifPresent(nhanVienRepository::delete);
        vaiTroRepository.findByMaVaiTro(TEST_ROLE_CODE).ifPresent(vt -> {
            vaiTroQuyenHanRepository.deleteByMaVaiTroId(vt.getId());
            vaiTroRepository.delete(vt);
        });
    }

    private MvcResult dangNhapAdmin(String username, String password) throws Exception {
        return mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", username)
                        .param("matKhau", password))
                .andExpect(status().is3xxRedirection())
                .andReturn();
    }

    @Test
    @DisplayName("1. Chặn người lạ gọi POST /admin/api/tai-khoan/cap-nhat & bắt buộc đúng mật khẩu cũ khi đổi mật khẩu")
    void chanChiemQuyenAdmin_VaYeuCauMatKhauCu() throws Exception {
        String attackerBody = """
                {
                    "hoTen": "Hacker Admin",
                    "matKhauMoi": "Hacked123@",
                    "xacNhanMatKhau": "Hacked123@"
                }
                """;

        // Người lạ chưa đăng nhập bị chặn 401 và không được cấp cookie
        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attackerBody))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().doesNotExist(NhanVienController.COOKIE_ADMIN_TOKEN))
                .andExpect(jsonPath("$.thanhCong").value(false));

        // Đăng nhập nhân viên test thành công
        MvcResult loginRes = dangNhapAdmin(TEST_NV_USERNAME, "OldPass@123");
        Cookie nvCookie = loginRes.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(nvCookie);

        // Thiếu hoặc sai mật khẩu hiện tại -> bị từ chối 400
        String wrongOldPassBody = """
                {
                    "hoTen": "Nhân Viên Bảo Mật",
                    "matKhauHienTai": "WrongPass",
                    "matKhauMoi": "NewPass@456",
                    "xacNhanMatKhau": "NewPass@456"
                }
                """;
        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .cookie(nvCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongOldPassBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.thanhCong").value(false))
                .andExpect(jsonPath("$.thongBao", containsString("Mật khẩu hiện tại")));

        // Đúng mật khẩu hiện tại -> đổi thành công 200
        String validChangeBody = """
                {
                    "hoTen": "Nhân Viên Đã Đổi Tên",
                    "matKhauHienTai": "OldPass@123",
                    "matKhauMoi": "NewPass@456",
                    "xacNhanMatKhau": "NewPass@456"
                }
                """;
        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .cookie(nvCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validChangeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true));

        NhanVien sauCapNhat = nhanVienRepository.findById(nhanVienTest.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("NewPass@456", sauCapNhat.getMatKhauHash()));
    }

    @Test
    @DisplayName("2. Bảo vệ /api/don-hang/** khỏi người lạ / thiếu quyền & không lộ matKhauHash")
    void baoVeApiDonHang_VaAnMatKhauHash() throws Exception {
        // Người lạ gọi các endpoint /api/don-hang/** đều bị 401
        mockMvc.perform(post("/api/don-hang/tao-moi")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/don-hang/" + donHangTest.getId() + "/trang-thai")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maTrangThaiMoi\":\"DANG_XU_LY\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/don-hang/" + TEST_MA_DON))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/don-hang/" + donHangTest.getId() + "/hoan-thanh-va-tich-diem"))
                .andExpect(status().isUnauthorized());

        // Nhân viên không có quyền DON_HANG bị 403
        MvcResult nvLogin = dangNhapAdmin(TEST_NV_USERNAME, "OldPass@123");
        Cookie nvCookie = nvLogin.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(nvCookie);

        mockMvc.perform(get("/api/don-hang/" + TEST_MA_DON).cookie(nvCookie))
                .andExpect(status().isForbidden());

        // Admin đăng nhập gọi GET /api/don-hang/{maDonHang} thành công và JSON không chứa matKhauHash
        MvcResult adminLogin = dangNhapAdmin("superadmin", "hashed_pass_123");
        Cookie adminCookie = adminLogin.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(adminCookie);

        String body = mockMvc.perform(get("/api/don-hang/" + TEST_MA_DON).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.donHang.khachHang.matKhauHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("matKhauHash"));
    }

    @Test
    @DisplayName("3. Nhập sai OTP quá 5 lần không bị rollback và khóa vĩnh viễn mã OTP")
    void otpNhapSaiQua5Lan_KhongRollbackVaBiKhoa() throws Exception {
        mockMvc.perform(post("/khach-hang/quen-mat-khau/gui-otp")
                        .param("email", TEST_KH_EMAIL))
                .andExpect(status().is3xxRedirection());

        QuenMatKhauOtp otp = quenMatKhauOtpRepository
                .findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(TEST_KH_EMAIL, "KHACH_HANG")
                .orElseThrow();
        String saiOtp = "000000".equals(otp.getMaOtp()) ? "111111" : "000000";

        // 5 lần nhập sai liên tiếp
        for (int lan = 1; lan <= 5; lan++) {
            mockMvc.perform(post("/khach-hang/quen-mat-khau/dat-lai")
                            .param("email", TEST_KH_EMAIL)
                            .param("maOtp", saiOtp)
                            .param("matKhauMoi", "NewPass@2026")
                            .param("xacNhanMatKhauMoi", "NewPass@2026"))
                    .andExpect(status().isOk())
                    .andExpect(view().name("khach-hang/quen-mat-khau"));
        }

        QuenMatKhauOtp otpSau5Lan = quenMatKhauOtpRepository.findById(otp.getId()).orElseThrow();
        assertEquals(5, otpSau5Lan.getSoLanSai());
        assertTrue(Boolean.TRUE.equals(otpSau5Lan.getDaSuDung()));

        // Lần 6 dù nhập ĐÚNG OTP vẫn không thể đặt lại mật khẩu
        mockMvc.perform(post("/khach-hang/quen-mat-khau/dat-lai")
                        .param("email", TEST_KH_EMAIL)
                        .param("maOtp", otp.getMaOtp())
                        .param("matKhauMoi", "NewPass@2026")
                        .param("xacNhanMatKhauMoi", "NewPass@2026"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("thongBaoLoi"));

        KhachHang kh = khachHangRepository.findById(khachHangTest.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("KhachPass@123", kh.getMatKhauHash()));
    }

    @Test
    @DisplayName("4. Khóa tài khoản / gỡ quyền trong DB có hiệu lực ngay với phiên đang đăng nhập; Redirect & Vai trò ADMIN")
    void khoaTaiKhoan_ThuHoiQuyen_RedirectVaBaoVeAdminRole() throws Exception {
        // 4a. Nhân viên đang có cả session lẫn cookie hợp lệ -> truy cập được Sản phẩm
        MvcResult loginRes = dangNhapAdmin(TEST_NV_USERNAME, "OldPass@123");
        Cookie nvCookie = loginRes.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        MockHttpSession nvSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(nvCookie);
        assertNotNull(nvSession);

        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(nvCookie).session(nvSession))
                .andExpect(status().isOk());

        // Gỡ quyền SAN_PHAM trong DB khi nhân viên vẫn giữ cookie/session cũ -> bị chặn ngay ở request tiếp theo
        List<VaiTroQuyenHan> quyenList = vaiTroQuyenHanRepository.findByMaVaiTroId(vaiTroTest.getId());
        for (VaiTroQuyenHan q : quyenList) {
            if ("SAN_PHAM".equals(q.getMaQuyen())) {
                vaiTroQuyenHanRepository.delete(q);
            }
        }
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(nvCookie).session(nvSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/dashboard?tuChoiQuyen=*"));

        // Khóa tài khoản nhân viên trong DB -> request tiếp theo với session + cookie cũ bị đá về /admin/dang-nhap
        nhanVienTest.setTrangThai(0);
        nhanVienRepository.save(nhanVienTest);
        mockMvc.perform(get("/admin/dashboard").cookie(nvCookie).session(nvSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap"));

        // 4b. Khách đăng nhập với ?redirect=/thanh-toan quay đúng về /thanh-toan, chặn open redirect, hiển thị flash message
        mockMvc.perform(get("/khach-hang/dang-nhap?redirect=/thanh-toan")
                        .flashAttr("thongBaoThanhCong", "Đặt lại mật khẩu thành công!"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("redirectUrl", "/thanh-toan"))
                .andExpect(content().string(containsString("Đặt lại mật khẩu thành công!")));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", TEST_KH_EMAIL)
                        .param("matKhau", "KhachPass@123")
                        .param("redirect", "/thanh-toan"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/thanh-toan"));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", TEST_KH_EMAIL)
                        .param("matKhau", "KhachPass@123")
                        .param("redirect", "https://evil.example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"));

        // 4c. Bỏ tích toàn bộ checkbox quyền trên /admin/vai-tro/sua/{id} sẽ gỡ sạch quyền cũ
        MvcResult adminLogin = dangNhapAdmin("superadmin", "hashed_pass_123");
        Cookie adminCookie = adminLogin.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(adminCookie);

        mockMvc.perform(post("/admin/vai-tro/sua/" + vaiTroTest.getId())
                        .cookie(adminCookie)
                        .param("id", String.valueOf(vaiTroTest.getId()))
                        .param("maVaiTro", TEST_ROLE_CODE)
                        .param("tenVaiTro", "Vai trò Đã Gỡ Hết Quyền")
                        .param("trangThai", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vai-tro/hien-thi"));

        assertTrue(vaiTroQuyenHanRepository.findByMaVaiTroId(vaiTroTest.getId()).isEmpty());

        // Cố tình tắt hoạt động vai trò ADMIN phải bị chặn
        VaiTro roleAdmin = vaiTroRepository.findByMaVaiTro("ADMIN").orElseThrow();
        mockMvc.perform(get("/admin/vai-tro/doi-trang-thai/" + roleAdmin.getId()).cookie(adminCookie))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoLoi", containsString("ADMIN")));

        VaiTro roleAdminSau = vaiTroRepository.findById(roleAdmin.getId()).orElseThrow();
        assertEquals(1, roleAdminSau.getTrangThai());
    }
}
