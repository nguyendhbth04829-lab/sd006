package vn.fpoly.simplain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.fpoly.simplain.config.CatalogAndCarrierDataConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DanhMucVaSanPhamChuyenNghiepTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CatalogAndCarrierDataConfig catalogAndCarrierDataConfig;

    @Test
    @DisplayName("Kiểm tra khởi tạo 8 Danh mục Cha, 32 Danh mục Con, đủ sản phẩm, ảnh biến thể & video quảng cáo")
    void testCayDanhMucChuan() throws Exception {
        assertDoesNotThrow(() -> catalogAndCarrierDataConfig.run());

        // 1. Kiểm tra 8 Danh mục Cha đang bật
        List<String> chaSlugs = List.of(
                "ao", "quan", "trang-phuc-nu", "trang-phuc-khac",
                "tui-va-vi", "trang-suc", "phu-kien-ca-nhan", "giay-dep"
        );
        for (String slug : chaSlugs) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [ma_danh_muc_cha] IS NULL AND [kich_hoat] = 1",
                    Integer.class, slug);
            assertNotNull(count);
            assertTrue(count > 0, "Thiếu danh mục cha đang bật: " + slug);
        }

        // 2. Kiểm tra 32 Danh mục Con đang bật và mỗi danh mục có sản phẩm + biến thể còn hàng
        List<String> conSlugs = List.of(
                "ao-thun", "ao-polo", "ao-so-mi", "ao-khoac",
                "quan-jean", "quan-kaki", "quan-tay", "quan-short",
                "vay", "dam", "chan-vay", "ao-kieu",
                "do-bo", "hoodie", "sweater", "do-the-thao",
                "tui-deo-cheo", "balo", "vi", "tui-xach",
                "dong-ho", "vong-tay", "day-chuyen", "nhan",
                "mu", "that-lung", "kinh-mat", "khan-choang",
                "sneaker", "sandal", "dep", "giay-da"
        );
        assertEquals(32, conSlugs.size(), "Tổng số danh mục con chuẩn phải là 32");

        for (String slug : conSlugs) {
            Long dmId = jdbcTemplate.queryForObject(
                    "SELECT TOP 1 [id] FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [ma_danh_muc_cha] IS NOT NULL AND [kich_hoat] = 1",
                    Long.class, slug);
            assertNotNull(dmId, "Thiếu danh mục con đang bật: " + slug);

            Integer soSpCoBienThe = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [san_pham] sp WHERE sp.[ma_danh_muc_id] = ? AND sp.[kich_hoat] = 1 " +
                    "AND EXISTS (SELECT 1 FROM [bien_the_san_pham] bt WHERE bt.[ma_san_pham_id] = sp.[id] AND bt.[kich_hoat] = 1 AND bt.[so_luong] > 0)",
                    Integer.class, dmId);
            assertNotNull(soSpCoBienThe);
            assertTrue(soSpCoBienThe >= 1, "Danh mục con [" + slug + "] chưa có sản phẩm còn hàng!");
        }

        // 3. Kiểm tra 100% sản phẩm đang bán có đầy đủ ảnh đại diện, ảnh cho từng biến thể và video quảng cáo hợp lệ
        List<Map<String, Object>> activeProducts = jdbcTemplate.queryForList(
                "SELECT [id], [ma_san_pham], [video_url] FROM [san_pham] WHERE [kich_hoat] = 1");
        assertFalse(activeProducts.isEmpty());

        for (Map<String, Object> sp : activeProducts) {
            Long spId = ((Number) sp.get("id")).longValue();
            String maSp = (String) sp.get("ma_san_pham");

            Integer soAnhDaiDien = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_san_pham_id] = ? AND [ma_bien_the_id] IS NULL AND [la_anh_dai_dien] = 1",
                    Integer.class, spId);
            assertTrue(soAnhDaiDien != null && soAnhDaiDien > 0, "Sản phẩm " + maSp + " thiếu ảnh đại diện!");

            Integer soBtThieuAnh = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [bien_the_san_pham] bt WHERE bt.[ma_san_pham_id] = ? AND bt.[kich_hoat] = 1 " +
                    "AND NOT EXISTS (SELECT 1 FROM [hinh_anh] ha WHERE ha.[ma_bien_the_id] = bt.[id])",
                    Integer.class, spId);
            assertEquals(0, soBtThieuAnh, "Sản phẩm " + maSp + " còn biến thể chưa gắn ảnh!");

            List<Map<String, Object>> vids = jdbcTemplate.queryForList(
                    "SELECT [video_url], [kich_hoat] FROM [video_san_pham] WHERE [ma_san_pham_id] = ?", spId);
            assertFalse(vids.isEmpty(), "Sản phẩm " + maSp + " chưa có video quảng cáo trong video_san_pham!");
            String vUrl = (String) vids.get(0).get("video_url");
            assertNotNull(vUrl);
            assertFalse(vUrl.contains("bing.com") || vUrl.contains("tiktok.com"), "Video của " + maSp + " vẫn là link hỏng: " + vUrl);
            if (vUrl.startsWith("/uploads/")) {
                Path p = Paths.get("uploads", vUrl.substring("/uploads/".length()));
                assertTrue(Files.exists(p) && Files.size(p) > 10000, "Tệp video không tồn tại hoặc quá nhỏ: " + p);
            }
        }
    }
}
