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

    /** Danh mục cố ý đang tắt trên Simpl6: cả nhánh Trang sức và Kính mắt (không có sản phẩm đang bán). */
    private static final List<String> DANH_MUC_DANG_TAT = List.of(
            "trang-suc", "dong-ho", "vong-tay", "day-chuyen", "nhan", "kinh-mat");

    @Test
    @DisplayName("Cây 8 Cha - 32 Con: 7 cha + 27 con đang bật có hàng, Trang sức/Kính mắt vẫn tắt, ảnh SP & biến thể tồn tại")
    void testCayDanhMucChuan() throws Exception {
        assertDoesNotThrow(() -> catalogAndCarrierDataConfig.run());

        // 1. 7 Danh mục Cha đang bật (Trang sức đang tắt có chủ đích)
        List<String> chaSlugs = List.of(
                "ao", "quan", "trang-phuc-nu", "trang-phuc-khac",
                "tui-va-vi", "phu-kien-ca-nhan", "giay-dep"
        );
        for (String slug : chaSlugs) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [ma_danh_muc_cha] IS NULL AND [kich_hoat] = 1",
                    Integer.class, slug);
            assertNotNull(count);
            assertTrue(count > 0, "Thiếu danh mục cha đang bật: " + slug);
        }

        // 2. 27 Danh mục Con đang bật, mỗi danh mục có sản phẩm + biến thể còn hàng
        List<String> conSlugs = List.of(
                "ao-thun", "ao-polo", "ao-so-mi", "ao-khoac",
                "quan-jean", "quan-kaki", "quan-tay", "quan-short",
                "vay", "dam", "chan-vay", "ao-kieu",
                "do-bo", "hoodie", "sweater", "do-the-thao",
                "tui-deo-cheo", "balo", "vi", "tui-xach",
                "mu", "that-lung", "khan-choang",
                "sneaker", "sandal", "dep", "giay-da"
        );
        assertEquals(27, conSlugs.size(), "Số danh mục con đang bật có hàng phải là 27");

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

        // 3. Trang sức và Kính mắt vẫn tắt sau khi chạy lại seed
        for (String slug : DANH_MUC_DANG_TAT) {
            Integer dangBat = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [kich_hoat] = 1", Integer.class, slug);
            assertEquals(0, dangBat, "Danh mục " + slug + " phải giữ trạng thái tắt");
        }

        // 4. 100% sản phẩm đang bán có ảnh đại diện, mọi biến thể đang bán có ảnh, và tệp ảnh tồn tại thật
        List<Map<String, Object>> activeProducts = jdbcTemplate.queryForList(
                "SELECT [id], [ma_san_pham] FROM [san_pham] WHERE [kich_hoat] = 1");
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

            List<String> duongDanAnh = jdbcTemplate.queryForList(
                    "SELECT DISTINCT [duong_dan_anh] FROM [hinh_anh] WHERE [ma_san_pham_id] = ?", String.class, spId);
            for (String url : duongDanAnh) {
                assertNotNull(url, "Sản phẩm " + maSp + " có ảnh rỗng");
                Path p = url.startsWith("/uploads/")
                        ? Paths.get("uploads", url.substring("/uploads/".length()))
                        : Paths.get("src/main/resources/static", url.replaceFirst("^/", ""));
                assertTrue(Files.exists(p) && Files.size(p) > 0, "Tệp ảnh của " + maSp + " không tồn tại: " + p);
            }
        }
    }
}
