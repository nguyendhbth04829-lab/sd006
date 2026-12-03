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
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.QuenMatKhauOtp;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.entity.VaiTroQuyenHan;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.QuenMatKhauOtpRepository;
import vn.fpoly.simplain.repository.VaiTroQuyenHanRepository;
import vn.fpoly.simplain.repository.VaiTroRepository;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử hồi quy bảo mật, đăng nhập, phân quyền RBAC và OTP Quên mật khẩu (US1.01 - US1.05).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "simplain.admin.yeu-cau-dang-nhap=true")
@DisplayName("Hồi quy Bảo mật, Đăng nhập & Phân quyền (Mod 1)")
class BaoMatDangNhapPhanQuyenRegressionTest {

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
    private QuenMatKhauOtpRepository quenMatKhauOtpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEST_ROLE_CODE = "SEC_MOD1_ROLE_TEST";
    private static final String TEST_NV_USERNAME = "sec_mod1_nv_test";
    private static final String TEST_NV_EMAIL = "sec.mod1.nv@simplain.vn";
    private static final String TEST_KH_EMAIL = "sec.mod1.kh." + (System.currentTimeMillis() % 100000) + "@gmail.com";
    private static final String TEST_KH_SDT = "097" + String.format("%07d", System.currentTimeMillis() % 10000000L);

    private VaiTro vaiTroTest;
    private NhanVien nhanVienTest;
    private KhachHang khachHangTest;

    @BeforeEach
    void setUp() {
        donDep();

        vaiTroTest = vaiTroRepository.save(VaiTro.builder()
                .maVaiTro(TEST_ROLE_CODE)
                .tenVaiTro("Vai trò Test Mod 1")
                .trangThai(1)
                .build());

        vaiTroQuyenHanRepository.save(VaiTroQuyenHan.builder()
                .maVaiTroId(vaiTroTest.getId())
                .maQuyen("DASHBOARD")
                .build());

        nhanVienTest = nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_SEC_M1")
                .hoTen("Nhân Viên Bảo Mật")
                .tenDangNhap(TEST_NV_USERNAME)
                .email(TEST_NV_EMAIL)
                .matKhauHash(passwordEncoder.encode("OldPass@123"))
                .vaiTro(vaiTroTest)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        khachHangTest = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH_SEC_" + (System.currentTimeMillis() % 100000))
                .hoTen("Khách Hàng Bảo Mật")
                .email(TEST_KH_EMAIL)
                .soDienThoai(TEST_KH_SDT)
                .matKhauHash(passwordEncoder.encode("KhachPass@123"))
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
    }

    @AfterEach
    void tearDown() {
        donDep();
    }

    private void donDep() {
        for (String mail : new String[]{TEST_KH_EMAIL, TEST_NV_EMAIL}) {
            try {
                quenMatKhauOtpRepository.deleteAll(quenMatKhauOtpRepository.findByEmailAndDaSuDungFalse(mail));
                quenMatKhauOtpRepository.findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(mail, "KHACH_HANG")
                        .ifPresent(quenMatKhauOtpRepository::delete);
                quenMatKhauOtpRepository.findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(mail, "NHAN_VIEN")
                        .ifPresent(quenMatKhauOtpRepository::delete);
            } catch (Exception ignored) {
            }
        }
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
    @DisplayName("1. Chặn người lạ gọi POST /admin/api/tai-khoan/cap-nhat & bắt buộc đúng mật khẩu cũ (US1.05)")
    void chanChiemQuyenAdmin_VaYeuCauMatKhauCu() throws Exception {
        String attackerBody = """
                {
                    "hoTen": "Hacker Admin",
                    "matKhauMoi": "Hacked123@",
                    "xacNhanMatKhau": "Hacked123@"
                }
                """;

        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attackerBody))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().doesNotExist(NhanVienController.COOKIE_ADMIN_TOKEN))
                .andExpect(jsonPath("$.thanhCong").value(false));

        MvcResult loginRes = dangNhapAdmin(TEST_NV_USERNAME, "OldPass@123");
        Cookie nvCookie = loginRes.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(nvCookie);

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
    @DisplayName("2. Nhập sai OTP quá 5 lần khóa mã OTP (US1.03) & Quên mật khẩu Nhân viên CMS qua OTP (US1.05)")
    void otpNhapSaiQua5Lan_VaQuenMatKhauNhanVien() throws Exception {
        mockMvc.perform(post("/khach-hang/quen-mat-khau/gui-otp")
                        .param("email", TEST_KH_EMAIL))
                .andExpect(status().is3xxRedirection());

        QuenMatKhauOtp otp = quenMatKhauOtpRepository
                .findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(TEST_KH_EMAIL, "KHACH_HANG")
                .orElseThrow();
        String saiOtp = "000000".equals(otp.getMaOtp()) ? "111111" : "000000";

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

        mockMvc.perform(post("/khach-hang/quen-mat-khau/dat-lai")
                        .param("email", TEST_KH_EMAIL)
                        .param("maOtp", otp.getMaOtp())
                        .param("matKhauMoi", "NewPass@2026")
                        .param("xacNhanMatKhauMoi", "NewPass@2026"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("thongBaoLoi"));

        KhachHang kh = khachHangRepository.findById(khachHangTest.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("KhachPass@123", kh.getMatKhauHash()));

        // Quên mật khẩu CMS cho Nhân viên
        mockMvc.perform(post("/admin/quen-mat-khau/gui-otp")
                        .param("email", TEST_NV_EMAIL))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/quen-mat-khau?buoc=2&email=*"));

        QuenMatKhauOtp otpNv = quenMatKhauOtpRepository
                .findTopByEmailAndLoaiNguoiDungAndDaSuDungFalseOrderByThoiGianTaoDesc(TEST_NV_EMAIL, "NHAN_VIEN")
                .orElseThrow();

        mockMvc.perform(post("/admin/quen-mat-khau/dat-lai")
                        .param("email", TEST_NV_EMAIL)
                        .param("maOtp", otpNv.getMaOtp())
                        .param("matKhauMoi", "ResetCms@999")
                        .param("xacNhanMatKhauMoi", "ResetCms@999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap"));

        NhanVien nvSauReset = nhanVienRepository.findById(nhanVienTest.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("ResetCms@999", nvSauReset.getMatKhauHash()));
    }

    @Test
    @DisplayName("3. Chặn URL không có quyền, khóa tài khoản/vai trò có hiệu lực ngay & bảo vệ redirect (US1.02, US1.04)")
    void chanUrlKhongCoQuyen_KhoaTaiKhoanVaRedirectAnToan() throws Exception {
        MvcResult loginRes = dangNhapAdmin(TEST_NV_USERNAME, "OldPass@123");
        Cookie nvCookie = loginRes.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        MockHttpSession nvSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(nvCookie);
        assertNotNull(nvSession);

        // Nhân viên chỉ có quyền DASHBOARD -> truy cập URL yêu cầu SAN_PHAM phải bị chặn và điều hướng về dashboard
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(nvCookie).session(nvSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/dashboard?tuChoiQuyen=*"));

        // Khóa vai trò trong DB khi nhân viên vẫn giữ session & cookie -> bị đá về /admin/dang-nhap
        vaiTroTest.setTrangThai(0);
        vaiTroRepository.save(vaiTroTest);
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(nvCookie).session(nvSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap"));

        // Mở lại vai trò nhưng khóa tài khoản nhân viên -> request API quản trị trả 401 ngay lập tức
        vaiTroTest.setTrangThai(1);
        vaiTroRepository.save(vaiTroTest);
        nhanVienTest.setTrangThai(0);
        nhanVienRepository.save(nhanVienTest);
        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .cookie(nvCookie)
                        .session(nvSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hoTen\":\"Blocked\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.thanhCong").value(false));

        // Khách đăng nhập với ?redirect=/thanh-toan quay đúng về /thanh-toan, chặn open redirect ngoài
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
    }
}
