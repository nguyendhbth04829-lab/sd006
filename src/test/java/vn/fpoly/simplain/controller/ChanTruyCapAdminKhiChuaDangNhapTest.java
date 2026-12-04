package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm tra trang quản trị /admin/** bị chặn khi chưa đăng nhập
 * (bật cờ simplain.admin.yeu-cau-dang-nhap như môi trường chạy thật).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "simplain.admin.yeu-cau-dang-nhap=true")
@DisplayName("Chặn truy cập trang quản trị khi chưa đăng nhập")
class ChanTruyCapAdminKhiChuaDangNhapTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("1. Chưa đăng nhập vào /admin/dashboard bị chuyển về trang đăng nhập")
    void chuaDangNhap_ChuyenVeDangNhap() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap"));

        mockMvc.perform(get("/admin/san-pham/hien-thi"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dang-nhap"));
    }

    @Test
    @DisplayName("2. Request AJAX khi chưa đăng nhập nhận HTTP 401 JSON")
    void chuaDangNhap_Ajax_Tra401() throws Exception {
        mockMvc.perform(get("/admin/don-hang/hien-thi").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("chưa đăng nhập")));
    }

    @Test
    @DisplayName("3. Trang đăng nhập vẫn mở được khi chưa đăng nhập")
    void trangDangNhap_KhongBiChan() throws Exception {
        mockMvc.perform(get("/admin/dang-nhap"))
                .andExpect(status().isOk());
    }
}
