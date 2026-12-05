package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.repository.VaiTroRepository;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử hồi quy giao diện dùng chung & storefront Đợt 3:
 * - Không tạo HttpSession trên trang cửa hàng khi khách chưa đăng nhập.
 * - StoreHeaderModelAttributes nạp header cho form POST HTML và bỏ qua request AJAX/JSON.
 * - Footer dẫn tới /khach-hang/hoi-vien, không dùng ảnh 404 mặc định cũ, tên vai trò ADMIN chuẩn "Quản trị viên".
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Hồi quy Nhóm 10: Giao diện dùng chung & storefront")
class KhoiDongLaiAnhVaGiaoDienChungRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Test
    @DisplayName("1. Trang Cửa hàng không ép tạo HttpSession khi khách chưa đăng nhập")
    void trangCuaHang_KhongTaoSession() throws Exception {
        MvcResult cuaHangResult = mockMvc.perform(get("/cua-hang").header("Accept", "text/html"))
                .andExpect(status().isOk())
                .andReturn();
        assertNull(cuaHangResult.getRequest().getSession(false),
                "GET /cua-hang không được tự tạo HttpSession khi khách chưa đăng nhập");
    }

    @Test
    @DisplayName("2. StoreHeaderModelAttributes nạp header khi POST form HTML báo lỗi và bỏ qua AJAX/JSON")
    void storeHeaderModelAttributes_NapHeaderKhiPostHtml_VaBoQuaAjaxJson() throws Exception {
        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .header("Accept", "text/html")
                        .param("taiKhoan", "")
                        .param("matKhau", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/dang-nhap"))
                .andExpect(model().attribute("headerCayDanhMuc", not(empty())));

        mockMvc.perform(get("/cua-hang")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("headerCayDanhMuc", empty()));

        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .header("Accept", "application/json")
                        .param("taiKhoan", "")
                        .param("matKhau", ""))
                .andExpect(status().isOk())
                .andExpect(model().attribute("headerCayDanhMuc", empty()));
    }

    @Test
    @DisplayName("3. Footer trỏ tới /khach-hang/hoi-vien, không dùng ảnh 404 mặc định và vai trò ADMIN đúng tên")
    void cuaHang_LinkHoiVienDung_VaKhongConAnh404() throws Exception {
        mockMvc.perform(get("/cua-hang"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/khach-hang/hoi-vien\"")))
                .andExpect(content().string(containsString("Hội viên Simplain Club")))
                .andExpect(content().string(not(containsString("/images/default-product.png"))))
                .andExpect(content().string(not(containsString("/images/placeholder.jpg"))));

        VaiTro admin = vaiTroRepository.findByMaVaiTro("ADMIN").orElseThrow();
        assertEquals("Quản trị viên", admin.getTenVaiTro());
    }
}
