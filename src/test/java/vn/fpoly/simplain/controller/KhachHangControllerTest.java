package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.KhachHangRepository;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử Web MVC xác thực Khách hàng (US1.01, US1.02).
 * Chạy bằng lệnh: .\mvnw.cmd -Dtest=KhachHangControllerTest test
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Kiểm thử Web MVC Xác thực Khách hàng (US1.01, US1.02)")
class KhachHangControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        donDep();
    }

    @AfterEach
    void tearDown() {
        donDep();
    }

    private void donDep() {
        xoaTheoEmail("test.khachhang@gmail.com");
        xoaTheoEmail("hoangminh.test@gmail.com");
        xoaTheoEmail("phamd.test@gmail.com");
        xoaTheoEmail("redirect.test@gmail.com");
        xoaTheoEmail("openredirect.test@gmail.com");
        xoaTheoEmail("locked.test@gmail.com");
        xoaTheoSdt("0987111222");
        xoaTheoSdt("0988777666");
        xoaTheoSdt("0977888999");
        xoaTheoSdt("0966111222");
        xoaTheoSdt("0966222333");
        xoaTheoSdt("0966333444");
    }

    private void xoaTheoEmail(String email) {
        khachHangRepository.findByEmail(email).ifPresent(khachHangRepository::delete);
    }

    private void xoaTheoSdt(String sdt) {
        khachHangRepository.findBySoDienThoai(sdt).ifPresent(khachHangRepository::delete);
    }

    @Test
    @DisplayName("Hiển thị màn hình đăng nhập và đăng ký thành công")
    void hienThiManHinh_ThanhCong() throws Exception {
        mockMvc.perform(get("/khach-hang/dang-nhap"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-nhap"));

        mockMvc.perform(get("/khach-hang/dang-ky"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-ky"));
    }

    @Test
    @DisplayName("US1.01 - Đăng ký tài khoản thành công, cấp Cookie JWT và chuyển hướng")
    void dangKy_ThanhCong() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Nguyễn Văn An")
                        .param("email", "test.khachhang@gmail.com")
                        .param("soDienThoai", "0987111222")
                        .param("matKhau", "MatKhau123@")
                        .param("xacNhanMatKhau", "MatKhau123@")
                        .param("gioiTinh", "Nam")
                        .param("ngaySinh", "2000-01-15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));
    }

    @Test
    @DisplayName("US1.01 - Đăng ký kèm redirect nội bộ hợp lệ quay đúng về trang trước")
    void dangKy_CoRedirectAnToan_QuayVeTrangTruoc() throws Exception {
        mockMvc.perform(get("/khach-hang/dang-ky").param("redirect", "/cua-hang/san-pham/1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("redirectUrl", "/cua-hang/san-pham/1"));

        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Trần Redirect")
                        .param("email", "redirect.test@gmail.com")
                        .param("soDienThoai", "0966111222")
                        .param("matKhau", "MatKhau123@")
                        .param("xacNhanMatKhau", "MatKhau123@")
                        .param("redirect", "/cua-hang/san-pham/1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cua-hang/san-pham/1"))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));
    }

    @Test
    @DisplayName("US1.01 - Đăng ký chặn open redirect ra domain ngoài")
    void dangKy_ChongOpenRedirect() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Trần An Toàn")
                        .param("email", "openredirect.test@gmail.com")
                        .param("soDienThoai", "0966222333")
                        .param("matKhau", "MatKhau123@")
                        .param("xacNhanMatKhau", "MatKhau123@")
                        .param("redirect", "https://evil.example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));
    }

    @Test
    @DisplayName("US1.01 - Validate form đăng ký khi thiếu trường, bỏ trống hoặc không khớp xác nhận mật khẩu")
    void dangKy_ValidateForm_Loi() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "")
                        .param("email", "test.blank@gmail.com")
                        .param("soDienThoai", "12345")
                        .param("matKhau", "123")
                        .param("xacNhanMatKhau", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-ky"))
                .andExpect(model().attributeHasFieldErrors("dangKyRequest", "hoTen", "soDienThoai", "matKhau", "xacNhanMatKhau"));

        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Nguyễn Văn An")
                        .param("email", "test.khachhang@gmail.com")
                        .param("soDienThoai", "0987111222")
                        .param("matKhau", "MatKhau123@")
                        .param("xacNhanMatKhau", "KhacMatKhau999@"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-ky"))
                .andExpect(model().attributeHasFieldErrors("dangKyRequest", "xacNhanMatKhau"));
    }

    @Test
    @DisplayName("US1.02 - Đăng nhập thành công bằng Email và SĐT")
    void dangNhap_ThanhCong() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Hoàng Minh")
                        .param("email", "hoangminh.test@gmail.com")
                        .param("soDienThoai", "0988777666")
                        .param("matKhau", "SecretPass123")
                        .param("xacNhanMatKhau", "SecretPass123"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "hoangminh.test@gmail.com")
                        .param("matKhau", "SecretPass123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "0988777666")
                        .param("matKhau", "SecretPass123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));
    }

    @Test
    @DisplayName("US1.02 - Đăng nhập thất bại báo lỗi chung không lộ trường sai; tài khoản bị khóa bị chặn")
    void dangNhap_SaiThongTinVaBiKhoa_Loi() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Phạm D")
                        .param("email", "phamd.test@gmail.com")
                        .param("soDienThoai", "0977888999")
                        .param("matKhau", "DungMatKhau123")
                        .param("xacNhanMatKhau", "DungMatKhau123"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "phamd.test@gmail.com")
                        .param("matKhau", "SaiMatKhau123"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-nhap"))
                .andExpect(model().attribute("loiDangNhap", "Tài khoản hoặc mật khẩu không chính xác"));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "khongtontai999@gmail.com")
                        .param("matKhau", "DungMatKhau123"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-nhap"))
                .andExpect(model().attribute("loiDangNhap", "Tài khoản hoặc mật khẩu không chính xác"));

        khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH_LOCK_TEST")
                .hoTen("Khách Bị Khóa")
                .email("locked.test@gmail.com")
                .soDienThoai("0966333444")
                .matKhauHash(passwordEncoder.encode("SecretPass123"))
                .trangThai(0)
                .ngayTao(LocalDateTime.now())
                .build());

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "locked.test@gmail.com")
                        .param("matKhau", "SecretPass123"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-nhap"))
                .andExpect(model().attribute("loiDangNhap", containsString("tạm khóa")));
    }

    @Test
    @DisplayName("US1.02 - Đăng xuất xóa Cookie jwt_token và chuyển hướng về đăng nhập")
    void dangXuat_ThanhCong() throws Exception {
        mockMvc.perform(get("/khach-hang/dang-xuat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/dang-nhap?dangXuat=true"))
                .andExpect(cookie().maxAge(KhachHangController.COOKIE_TOKEN, 0));
    }
}
