package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.config.CatalogAndCarrierDataConfig;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.repository.VaiTroRepository;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử hồi quy Nhóm 10:
 * - Seeder khởi động lại server không ghi đè chỉnh sửa sản phẩm/danh mục mẫu và backfill chất liệu/form dáng.
 * - Không tạo HttpSession / rò rỉ ;jsessionid=... trên trang storefront & redirect.
 * - StoreHeaderModelAttributes nạp header cho form POST HTML và bỏ qua request AJAX/JSON.
 * - Footer dẫn tới /khach-hang/hoi-vien, không dùng ảnh 404 mặc định cũ, tên vai trò ADMIN chuẩn "Quản trị viên".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Hồi quy Nhóm 10: Khởi động lại server, ảnh 404 & giao diện dùng chung")
class KhoiDongLaiAnhVaGiaoDienChungRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CatalogAndCarrierDataConfig catalogAndCarrierDataConfig;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Test
    @DisplayName("1. Seeder không ghi đè chỉnh sửa sản phẩm/danh mục khi restart và giữ nguyên chất liệu/form dáng đã gán")
    void catalogSeeder_KhongGhiDeChinhSuaAdmin_VaDienChatLieuFormDang() throws Exception {
        // Một sản phẩm thật SP-TL-* thuộc danh mục đang bật "ao-polo" (bộ dữ liệu hiện hành của Simpl6)
        Map<String, Object> spGoc = jdbcTemplate.queryForMap(
                "SELECT TOP 1 sp.[id], sp.[ten_san_pham], sp.[gia_co_ban], sp.[ma_chat_lieu_id], sp.[ma_form_dang_id] " +
                "FROM [san_pham] sp JOIN [danh_muc] dm ON dm.[id] = sp.[ma_danh_muc_id] " +
                "WHERE sp.[ma_san_pham] LIKE 'SP-TL-%' AND dm.[duong_dan_slug] = 'ao-polo' AND dm.[kich_hoat] = 1 " +
                "AND sp.[ma_chat_lieu_id] IS NOT NULL AND sp.[ma_form_dang_id] IS NOT NULL ORDER BY sp.[ma_san_pham]");
        Map<String, Object> dmGoc = jdbcTemplate.queryForMap(
                "SELECT TOP 1 [id], [ten_danh_muc] FROM [danh_muc] WHERE [duong_dan_slug] = 'ao-polo' AND [kich_hoat] = 1");

        Long spId = ((Number) spGoc.get("id")).longValue();
        String tenSpGoc = (String) spGoc.get("ten_san_pham");
        BigDecimal giaSpGoc = (BigDecimal) spGoc.get("gia_co_ban");
        Long clIdGoc = spGoc.get("ma_chat_lieu_id") != null ? ((Number) spGoc.get("ma_chat_lieu_id")).longValue() : null;
        Long fdIdGoc = spGoc.get("ma_form_dang_id") != null ? ((Number) spGoc.get("ma_form_dang_id")).longValue() : null;

        Long dmId = ((Number) dmGoc.get("id")).longValue();
        String tenDmGoc = (String) dmGoc.get("ten_danh_muc");

        try {
            jdbcTemplate.update(
                    "UPDATE [san_pham] SET [ten_san_pham] = N'Áo Polo Admin Đã Đổi Tên', [gia_co_ban] = 333000 WHERE [id] = ?",
                    spId);
            jdbcTemplate.update(
                    "UPDATE [danh_muc] SET [ten_danh_muc] = N'Áo Nam Tùy Chỉnh' WHERE [id] = ?",
                    dmId);

            catalogAndCarrierDataConfig.run();

            Map<String, Object> spSau = jdbcTemplate.queryForMap(
                    "SELECT [ten_san_pham], [gia_co_ban], [ma_chat_lieu_id], [ma_form_dang_id] FROM [san_pham] WHERE [id] = ?",
                    spId);
            String tenDmSau = jdbcTemplate.queryForObject(
                    "SELECT [ten_danh_muc] FROM [danh_muc] WHERE [id] = ?",
                    String.class, dmId);

            assertEquals("Áo Polo Admin Đã Đổi Tên", spSau.get("ten_san_pham"));
            assertEquals(0, new BigDecimal("333000").compareTo((BigDecimal) spSau.get("gia_co_ban")));
            assertEquals("Áo Nam Tùy Chỉnh", tenDmSau);
            // DB đã có bộ SP-TL-* nên seeder bỏ qua phần sản phẩm mẫu (kể cả backfill theo tên):
            // chất liệu / form dáng Admin đã gán phải được giữ nguyên, không bị xóa hay đổi.
            assertNotNull(spSau.get("ma_chat_lieu_id"), "Không được xóa ma_chat_lieu_id của sản phẩm");
            assertNotNull(spSau.get("ma_form_dang_id"), "Không được xóa ma_form_dang_id của sản phẩm");
            assertEquals(clIdGoc, ((Number) spSau.get("ma_chat_lieu_id")).longValue(), "Không được đổi chất liệu Admin đã gán");
            assertEquals(fdIdGoc, ((Number) spSau.get("ma_form_dang_id")).longValue(), "Không được đổi form dáng Admin đã gán");
        } finally {
            jdbcTemplate.update(
                    "UPDATE [san_pham] SET [ten_san_pham] = ?, [gia_co_ban] = ? WHERE [id] = ?",
                    tenSpGoc, giaSpGoc, spId);
            jdbcTemplate.update(
                    "UPDATE [danh_muc] SET [ten_danh_muc] = ? WHERE [id] = ?",
                    tenDmGoc, dmId);
        }
    }

    @Test
    @DisplayName("2. Trang Storefront không ép tạo HttpSession và redirect không rò rỉ ;jsessionid=")
    void trangCuaHang_KhongTaoSession_VaRedirectKhongCoJsessionId() throws Exception {
        MvcResult cuaHangResult = mockMvc.perform(get("/cua-hang").header("Accept", "text/html"))
                .andExpect(status().isOk())
                .andReturn();
        assertNull(cuaHangResult.getRequest().getSession(false),
                "GET /cua-hang không được tự tạo HttpSession khi khách chưa đăng nhập");

        MvcResult hoiVienRedirect = mockMvc.perform(get("/khach-hang/hoi-vien"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String redirectedUrl = hoiVienRedirect.getResponse().getRedirectedUrl();
        assertNotNull(redirectedUrl);
        assertFalse(redirectedUrl.contains(";jsessionid="),
                "URL chuyển hướng không được chứa ;jsessionid=");
        assertTrue(redirectedUrl.startsWith("/khach-hang/dang-nhap"));
    }

    @Test
    @DisplayName("3. StoreHeaderModelAttributes nạp header khi POST form HTML báo lỗi và bỏ qua AJAX/JSON")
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
    @DisplayName("4. Footer trỏ tới /khach-hang/hoi-vien, không dùng ảnh placeholder/default 404 và vai trò ADMIN đúng tên")
    void storefrontVaGioHang_LinkHoiVienDung_VaKhongConAnh404() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/khach-hang/hoi-vien\"")))
                .andExpect(content().string(containsString("Hội viên Simplain Club")))
                .andExpect(content().string(not(containsString("/images/default-product.png"))))
                .andExpect(content().string(not(containsString("/images/placeholder.jpg"))));

        mockMvc.perform(get("/cua-hang"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/khach-hang/hoi-vien\"")))
                .andExpect(content().string(containsString("Hội viên Simplain Club")));

        mockMvc.perform(get("/gio-hang"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/images/default-product.png"))))
                .andExpect(content().string(not(containsString("/images/placeholder.jpg"))));

        VaiTro admin = vaiTroRepository.findByMaVaiTro("ADMIN").orElseThrow();
        assertEquals("Quản trị viên", admin.getTenVaiTro());
    }
}
