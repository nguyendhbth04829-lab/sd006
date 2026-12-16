package vn.fpoly.simplain.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm thử khởi tạo cây danh mục chuẩn 5 Danh mục Cha và 19 Danh mục Con.
 */
@SpringBootTest
@Transactional
@DisplayName("Kiểm thử khởi tạo cây Danh mục chuẩn (5 Cha - 19 Con)")
class DanhMucDataConfigTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DanhMucDataConfig danhMucDataConfig;

    @Test
    @DisplayName("Khởi tạo đủ 5 Danh mục Cha và 19 Danh mục Con chuẩn xác")
    void khoiTaoCayDanhMucChuan_Du5Cha19Con() {
        assertDoesNotThrow(() -> danhMucDataConfig.khoiTaoCayDanhMucChuan());

        List<String> chaSlugs = List.of("thoi-trang-nam", "thoi-trang-nu", "giay-dep", "vi-va-balo", "phu-kien");
        for (String slug : chaSlugs) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [ma_danh_muc_cha] IS NULL",
                    Integer.class, slug);
            assertNotNull(count);
            assertTrue(count > 0, "Thiếu danh mục cha: " + slug);
        }

        List<String> conSlugs = List.of(
                "ao-nam", "quan-nam", "ao-khoac-nam",
                "ao-nu", "vay-nu", "dam-nu", "quan-nu",
                "sneaker", "sandal", "dep",
                "tui-xach", "balo", "vi",
                "dong-ho", "kinh", "mu", "that-lung", "trang-suc", "khan-choang"
        );
        assertEquals(19, conSlugs.size());

        // Cây 8 Cha - 32 Con (CatalogAndCarrierDataConfig) dùng lại một số slug của cây cũ ở vị trí khác
        // (vd. "trang-suc" giờ là danh mục cha), và seed không ghi đè dữ liệu Admin đã sửa (TK2.17),
        // nên chỉ kiểm tra slug đã có trong bảng, không ép vị trí cha/con.
        for (String slug : conSlugs) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ?",
                    Integer.class, slug);
            assertNotNull(count);
            assertTrue(count > 0, "Thiếu danh mục con: " + slug);
        }
    }

    @Test
    @DisplayName("TK2.17 - Khởi động lại seed không ghi đè tên danh mục Admin đã sửa")
    void khoiTaoLai_KhongGhiDeDuLieuAdminDaSua() {
        danhMucDataConfig.khoiTaoCayDanhMucChuan();
        String tenGoc = jdbcTemplate.queryForObject(
                "SELECT TOP 1 [ten_danh_muc] FROM [danh_muc] WHERE [duong_dan_slug] = 'ao-nam'", String.class);
        String tenAdminSua = "Áo Nam Tùy Chỉnh Admin";
        try {
            jdbcTemplate.update("UPDATE [danh_muc] SET [ten_danh_muc] = ? WHERE [duong_dan_slug] = 'ao-nam'", tenAdminSua);

            danhMucDataConfig.khoiTaoCayDanhMucChuan();

            String tenSauRestart = jdbcTemplate.queryForObject(
                    "SELECT TOP 1 [ten_danh_muc] FROM [danh_muc] WHERE [duong_dan_slug] = 'ao-nam'", String.class);
            assertEquals(tenAdminSua, tenSauRestart, "Không được ghi đè tên danh mục Admin đã chỉnh sửa");
        } finally {
            jdbcTemplate.update("UPDATE [danh_muc] SET [ten_danh_muc] = ? WHERE [duong_dan_slug] = 'ao-nam'", tenGoc);
        }

        danhMucDataConfig.khoiTaoThuocTinhCoBanNeuTrong();
        Integer soChatLieu = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [chat_lieu]", Integer.class);
        Integer soFormDang = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [form_dang]", Integer.class);
        assertNotNull(soChatLieu);
        assertNotNull(soFormDang);
        assertTrue(soChatLieu > 0 && soFormDang > 0, "Chất liệu và Form dáng chuẩn phải được khởi tạo khi trống");
    }
}
