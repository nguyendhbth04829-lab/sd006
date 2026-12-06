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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.entity.DiaChi;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.DiaChiRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Autowired
    private DiaChiRepository diaChiRepository;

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
        xoaTheoEmail("vuve.test@gmail.com");
        xoaTheoEmail("us12.user1@gmail.com");
        xoaTheoEmail("us12.user2@gmail.com");
        xoaTheoEmail("us12.capnhat@gmail.com");
        xoaTheoEmail("us13.user@gmail.com");
        xoaTheoSdt("0987111222");
        xoaTheoSdt("0988777666");
        xoaTheoSdt("0977888999");
        xoaTheoSdt("0966111222");
        xoaTheoSdt("0966222333");
        xoaTheoSdt("0966333444");
        xoaTheoSdt("0966555444");
        xoaTheoSdt("0912111222");
        xoaTheoSdt("0912333444");
        xoaTheoSdt("0912555666");
        xoaTheoSdt("0913999888");
    }

    private void xoaTheoEmail(String email) {
        khachHangRepository.findByEmail(email).ifPresent(kh -> {
            diaChiRepository.deleteAll(diaChiRepository.findByMaKhachHangIdOrderByLaMacDinhDescIdDesc(kh.getId()));
            khachHangRepository.delete(kh);
        });
    }

    private void xoaTheoSdt(String sdt) {
        khachHangRepository.findBySoDienThoai(sdt).ifPresent(kh -> {
            diaChiRepository.deleteAll(diaChiRepository.findByMaKhachHangIdOrderByLaMacDinhDescIdDesc(kh.getId()));
            khachHangRepository.delete(kh);
        });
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

    @Test
    @DisplayName("US3.01: Xem trang thông tin cá nhân khi đã/chưa đăng nhập")
    void xemThongTin_CoVaKhongCookie() throws Exception {
        mockMvc.perform(get("/khach-hang/thong-tin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/dang-nhap"));

        MvcResult res = mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Vũ Văn E")
                        .param("email", "vuve.test@gmail.com")
                        .param("soDienThoai", "0966555444")
                        .param("matKhau", "Pass123456")
                        .param("xacNhanMatKhau", "Pass123456"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Cookie jwtCookie = res.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);
        assertNotNull(jwtCookie);

        mockMvc.perform(get("/khach-hang/thong-tin").cookie(jwtCookie))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thong-tin"))
                .andExpect(model().attributeExists("thongTin"))
                .andExpect(model().attribute("jwtToken", notNullValue()));
    }

    @Test
    @DisplayName("US3.01: Cập nhật thông tin cá nhân thành công và báo lỗi khi trùng email")
    void us301_CapNhatThongTin_VaTrungEmail() throws Exception {
        MvcResult res1 = mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Người Dùng 1")
                        .param("email", "us12.user1@gmail.com")
                        .param("soDienThoai", "0912111222")
                        .param("matKhau", "Pass123@")
                        .param("xacNhanMatKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie jwt1 = res1.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);

        MvcResult res2 = mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Người Dùng 2")
                        .param("email", "us12.user2@gmail.com")
                        .param("soDienThoai", "0912555666")
                        .param("matKhau", "Pass123@")
                        .param("xacNhanMatKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie jwt2 = res2.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);

        mockMvc.perform(post("/khach-hang/cap-nhat-thong-tin")
                        .cookie(jwt2)
                        .param("hoTen", "Người Dùng 2")
                        .param("email", "us12.user1@gmail.com")
                        .param("soDienThoai", "0912555666"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thong-tin"))
                .andExpect(model().attribute("loiCapNhat", containsString("đã được sử dụng")));

        mockMvc.perform(post("/khach-hang/cap-nhat-thong-tin")
                        .cookie(jwt1)
                        .param("hoTen", "Khách Hàng Đã Cập Nhật")
                        .param("email", "us12.capnhat@gmail.com")
                        .param("soDienThoai", "0912333444")
                        .param("gioiTinh", "Nam")
                        .param("ngaySinh", "1998-05-20"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("Cập nhật thông tin cá nhân thành công")))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));
    }

    @Test
    @DisplayName("US3.01: Đổi mật khẩu thành công, đăng nhập lại và kiểm tra lỗi sai MK/xác nhận")
    void us301_DoiMatKhau_ThanhCongVaKiemTraLoi() throws Exception {
        MvcResult res = mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Đổi Mật Khẩu User")
                        .param("email", "us12.user1@gmail.com")
                        .param("soDienThoai", "0912111222")
                        .param("matKhau", "MatKhauCu123@")
                        .param("xacNhanMatKhau", "MatKhauCu123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie jwtCookie = res.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);

        mockMvc.perform(post("/khach-hang/doi-mat-khau")
                        .cookie(jwtCookie)
                        .param("matKhauHienTai", "SaiMatKhau999@")
                        .param("matKhauMoi", "MatKhauMoi456@")
                        .param("xacNhanMatKhauMoi", "MatKhauMoi456@"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thong-tin"))
                .andExpect(model().attribute("loiDoiMatKhau", containsString("không chính xác")));

        mockMvc.perform(post("/khach-hang/doi-mat-khau")
                        .cookie(jwtCookie)
                        .param("matKhauHienTai", "MatKhauCu123@")
                        .param("matKhauMoi", "MatKhauMoi456@")
                        .param("xacNhanMatKhauMoi", "MatKhauKhac789@"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thong-tin"))
                .andExpect(model().attributeHasFieldErrors("doiMatKhauRequest", "xacNhanMatKhauMoi"));

        mockMvc.perform(post("/khach-hang/doi-mat-khau")
                        .cookie(jwtCookie)
                        .param("matKhauHienTai", "MatKhauCu123@")
                        .param("matKhauMoi", "MatKhauMoi456@")
                        .param("xacNhanMatKhauMoi", "MatKhauMoi456@"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"))
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("Đổi mật khẩu tài khoản thành công")))
                .andExpect(cookie().exists(KhachHangController.COOKIE_TOKEN));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", "us12.user1@gmail.com")
                        .param("matKhau", "MatKhauMoi456@"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin"));
    }

    @Test
    @DisplayName("US3.02: Sổ địa chỉ - thêm, sửa, đặt mặc định và xóa chuyển mặc định")
    void us302_QuanLySoDiaChi_DayDuLuong() throws Exception {
        mockMvc.perform(get("/khach-hang/so-dia-chi"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/dang-nhap"));

        MvcResult res = mockMvc.perform(post("/khach-hang/dang-ky")
                        .param("hoTen", "Khách Hàng Địa Chỉ")
                        .param("email", "us13.user@gmail.com")
                        .param("soDienThoai", "0913999888")
                        .param("matKhau", "Pass123@")
                        .param("xacNhanMatKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie jwtCookie = res.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);

        mockMvc.perform(get("/khach-hang/so-dia-chi").cookie(jwtCookie))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/thong-tin"))
                .andExpect(model().attribute("tabActive", "so-dia-chi"))
                .andExpect(model().attributeExists("danhSachDiaChi"));

        mockMvc.perform(post("/khach-hang/dia-chi/them")
                        .cookie(jwtCookie)
                        .param("tenNguoiNhan", "Địa Chỉ Một")
                        .param("soDienThoai", "0988777666")
                        .param("tinhThanh", "Thành phố Hà Nội")
                        .param("quanHuyen", "Quận Cầu Giấy")
                        .param("phuongXa", "Phường Dịch Vọng Hậu")
                        .param("diaChiChiTiet", "Số 123 Duy Tân")
                        .param("laMacDinh", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin?tab=so-dia-chi"));

        var kh = khachHangRepository.findByEmail("us13.user@gmail.com").orElseThrow();
        DiaChi dc1 = diaChiRepository.findByMaKhachHangIdOrderByLaMacDinhDescIdDesc(kh.getId()).get(0);
        assertTrue(dc1.getLaMacDinh());

        mockMvc.perform(get("/khach-hang/dia-chi/api/" + dc1.getId()).cookie(jwtCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(dc1.getId().intValue())))
                .andExpect(jsonPath("$.tenNguoiNhan", is("Địa Chỉ Một")));

        mockMvc.perform(post("/khach-hang/dia-chi/sua")
                        .cookie(jwtCookie)
                        .param("id", dc1.getId().toString())
                        .param("tenNguoiNhan", "Địa Chỉ Một Sửa")
                        .param("soDienThoai", "0977888999")
                        .param("tinhThanh", "Thành phố Hồ Chí Minh")
                        .param("quanHuyen", "Quận 1")
                        .param("phuongXa", "Phường Bến Nghé")
                        .param("diaChiChiTiet", "Số 99 Lê Duẩn")
                        .param("laMacDinh", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/thong-tin?tab=so-dia-chi"));

        mockMvc.perform(post("/khach-hang/dia-chi/them")
                        .cookie(jwtCookie)
                        .param("tenNguoiNhan", "Địa Chỉ Hai")
                        .param("soDienThoai", "0988777666")
                        .param("tinhThanh", "Thành phố Đà Nẵng")
                        .param("quanHuyen", "Quận Hải Châu")
                        .param("phuongXa", "Phường Hải Châu I")
                        .param("diaChiChiTiet", "Nhà số 2")
                        .param("laMacDinh", "false"))
                .andExpect(status().is3xxRedirection());

        List<DiaChi> ds = diaChiRepository.findByMaKhachHangIdOrderByLaMacDinhDescIdDesc(kh.getId());
        assertEquals(2, ds.size());
        DiaChi dc2 = ds.stream().filter(d -> d.getTenNguoiNhan().equals("Địa Chỉ Hai")).findFirst().orElseThrow();

        mockMvc.perform(get("/khach-hang/dia-chi/dat-mac-dinh/" + dc2.getId()).cookie(jwtCookie))
                .andExpect(status().is3xxRedirection());
        assertTrue(diaChiRepository.findById(dc2.getId()).orElseThrow().getLaMacDinh());
        assertFalse(diaChiRepository.findById(dc1.getId()).orElseThrow().getLaMacDinh());

        mockMvc.perform(get("/khach-hang/dia-chi/xoa/" + dc2.getId()).cookie(jwtCookie))
                .andExpect(status().is3xxRedirection());
        assertFalse(diaChiRepository.existsById(dc2.getId()));
        assertTrue(diaChiRepository.findById(dc1.getId()).orElseThrow().getLaMacDinh());
    }
}
