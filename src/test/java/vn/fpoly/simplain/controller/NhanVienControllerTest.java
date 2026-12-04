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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.VaiTroRepository;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử Web MVC xác thực Nhân viên CMS và cập nhật hồ sơ cá nhân (US1.04, US1.05).
 * Chạy bằng lệnh: .\mvnw.cmd -Dtest=NhanVienControllerTest test
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Kiểm thử Web MVC Xác thực Nhân viên CMS (US1.04, US1.05)")
class NhanVienControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEST_USER_ADMIN = "test_admin_ut";
    private static final String TEST_USER_NV = "test_nv_ut";
    private static final String TEST_USER_LOCKED = "test_staff_locked";
    private static final String TEST_USER_ROLE_LOCKED = "test_staff_role_locked";
    private static final String TEST_ROLE_LOCKED = "ROLE_LOCKED_TEST";

    @BeforeEach
    void setUp() {
        donDep();
        VaiTro adminRole = vaiTroRepository.findByMaVaiTro("ADMIN")
                .orElseGet(() -> vaiTroRepository.save(VaiTro.builder()
                        .maVaiTro("ADMIN")
                        .tenVaiTro("Quản trị viên")
                        .trangThai(1)
                        .build()));
        VaiTro nvRole = vaiTroRepository.findByMaVaiTro("NHAN_VIEN")
                .orElseGet(() -> vaiTroRepository.save(VaiTro.builder()
                        .maVaiTro("NHAN_VIEN")
                        .tenVaiTro("Nhân viên")
                        .trangThai(1)
                        .build()));

        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_UT_01")
                .hoTen("Admin Kiểm Thử")
                .tenDangNhap(TEST_USER_ADMIN)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .soDienThoai("0901999888")
                .email("admin_ut@simplainstore.vn")
                .vaiTro(adminRole)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_UT_02")
                .hoTen("Nhân Viên Kiểm Thử")
                .tenDangNhap(TEST_USER_NV)
                .matKhauHash(passwordEncoder.encode("Pass456@"))
                .soDienThoai("0901999887")
                .email("nv_ut@simplainstore.vn")
                .vaiTro(nvRole)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
    }

    @AfterEach
    void tearDown() {
        donDep();
    }

    private void donDep() {
        nhanVienRepository.findByTenDangNhap(TEST_USER_ADMIN).ifPresent(nhanVienRepository::delete);
        nhanVienRepository.findByTenDangNhap(TEST_USER_NV).ifPresent(nhanVienRepository::delete);
        nhanVienRepository.findByTenDangNhap(TEST_USER_LOCKED).ifPresent(nhanVienRepository::delete);
        nhanVienRepository.findByTenDangNhap(TEST_USER_ROLE_LOCKED).ifPresent(nhanVienRepository::delete);
        vaiTroRepository.findByMaVaiTro(TEST_ROLE_LOCKED).ifPresent(vaiTroRepository::delete);
    }

    @Test
    @DisplayName("US1.04 - Đăng nhập Web CMS thành công với vai trò ADMIN")
    void dangNhapCms_ThanhCong_RoleAdmin() throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_ADMIN)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"))
                .andExpect(cookie().exists(NhanVienController.COOKIE_ADMIN_TOKEN))
                .andReturn();

        assertNotNull(res.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN));
    }

    @Test
    @DisplayName("US1.04 - Đăng nhập Web CMS thành công với vai trò NHAN_VIEN")
    void dangNhapCms_ThanhCong_RoleNhanVien() throws Exception {
        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_NV)
                        .param("matKhau", "Pass456@"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"))
                .andExpect(cookie().exists(NhanVienController.COOKIE_ADMIN_TOKEN));
    }

    @Test
    @DisplayName("US1.04 - Từ chối đăng nhập khi tài khoản nhân viên hoặc vai trò bị khóa")
    void dangNhapCms_TuChoiKhiBiKhoa() throws Exception {
        VaiTro vaiTroAdmin = vaiTroRepository.findByMaVaiTro("ADMIN").orElseThrow();

        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_TEST_LOCK")
                .hoTen("Nhân Viên Bị Khóa")
                .tenDangNhap(TEST_USER_LOCKED)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .vaiTro(vaiTroAdmin)
                .trangThai(0)
                .ngayTao(LocalDateTime.now())
                .build());

        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_LOCKED)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dang-nhap"))
                .andExpect(model().attribute("loiKhoaTaiKhoan", containsString("bị khóa")));

        VaiTro vaiTroKhoa = vaiTroRepository.save(VaiTro.builder()
                .maVaiTro(TEST_ROLE_LOCKED)
                .tenVaiTro("Vai trò bị khóa")
                .trangThai(0)
                .build());

        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_TEST_ROLE_LOCK")
                .hoTen("Nhân Viên Vai Trò Bị Khóa")
                .tenDangNhap(TEST_USER_ROLE_LOCKED)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .vaiTro(vaiTroKhoa)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_ROLE_LOCKED)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dang-nhap"))
                .andExpect(model().attribute("loiKhoaTaiKhoan", containsString("vô hiệu hóa")));
    }

    @Test
    @DisplayName("Đăng nhập thất bại khi sai mật khẩu - Hiển thị thông báo lỗi chung")
    void dangNhapCms_SaiMatKhau_Loi() throws Exception {
        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_ADMIN)
                        .param("matKhau", "SaiMatKhauHoanToan"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dang-nhap"))
                .andExpect(model().attribute("loiDangNhap", containsString("không chính xác")));
    }

    @Test
    @DisplayName("Đăng xuất CMS: Xóa Cookie jwt_admin_token và chuyển hướng về màn hình đăng nhập")
    void dangXuatCms_ThanhCong_XoaCookieVaChuyenHuong() throws Exception {
        mockMvc.perform(get("/admin/dang-xuat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap?dangXuat=true"))
                .andExpect(cookie().maxAge(NhanVienController.COOKIE_ADMIN_TOKEN, 0));
    }

    @Test
    @DisplayName("US1.05 - API cập nhật thông tin hồ sơ cá nhân thành công")
    void capNhatThongTinCaNhanAjax_ThanhCong() throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_ADMIN)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Cookie adminCookie = res.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(adminCookie);

        String jsonBody = """
                {
                    "hoTen": "Admin Kiểm Thử Mới",
                    "soDienThoai": "0901999888",
                    "email": "admin_ut@simplainstore.vn"
                }
                """;

        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.hoTen").value("Admin Kiểm Thử Mới"))
                .andExpect(jsonPath("$.soDienThoai").value("0901999888"));
    }

    @Test
    @DisplayName("US1.05 - API cập nhật hồ sơ báo lỗi khi mật khẩu mới và xác nhận không khớp")
    void capNhatThongTinCaNhanAjax_LoiMatKhauKhongKhop() throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", TEST_USER_ADMIN)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Cookie adminCookie = res.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(adminCookie);

        String jsonBody = """
                {
                    "hoTen": "Admin Kiểm Thử",
                    "matKhauHienTai": "Pass123@",
                    "matKhauMoi": "NewPass123",
                    "xacNhanMatKhau": "KhacPass456"
                }
                """;

        mockMvc.perform(post("/admin/api/tai-khoan/cap-nhat")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.thanhCong").value(false))
                .andExpect(jsonPath("$.thongBao", containsString("không trùng khớp")));
    }
}
