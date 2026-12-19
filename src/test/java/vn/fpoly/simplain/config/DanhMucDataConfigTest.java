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
 * Kiểm thử DanhMucDataConfig trên cây danh mục hiện hành (8 Cha - 32 Con của CatalogAndCarrierDataConfig):
 * seed cây cũ 5 Cha - 19 Con không được tạo lại danh mục cũ đã dọn và không ghi đè chỉnh sửa của Admin.
 */
@SpringBootTest
@Transactional
@DisplayName("Kiểm thử khởi tạo cây Danh mục trên cây chuẩn hiện hành")
class DanhMucDataConfigTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DanhMucDataConfig danhMucDataConfig;

    private static final List<String> CHA_HIEN_HANH = List.of(
            "ao", "quan", "trang-phuc-nu", "trang-phuc-khac", "tui-va-vi", "trang-suc", "phu-kien-ca-nhan", "giay-dep");

    private static final List<String> SLUG_CHA_CU = List.of(
            "thoi-trang-nam", "thoi-trang-nu", "vi-va-balo", "phu-kien");

    private int demSlug(String slug) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ?", Integer.class, slug);
        return count != null ? count : 0;
    }

    @Test
    @DisplayName("Chạy lại seed trên cây hiện hành: giữ đủ 8 danh mục cha, không tạo lại cây cũ 5x19")
    void khoiTaoCayDanhMucChuan_GiuCayHienHanh_KhongTaoLaiCayCu() {
        Integer tongTruoc = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [danh_muc]", Integer.class);

        assertDoesNotThrow(() -> danhMucDataConfig.khoiTaoCayDanhMucChuan());

        for (String slug : CHA_HIEN_HANH) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [danh_muc] WHERE [duong_dan_slug] = ? AND [ma_danh_muc_cha] IS NULL",
                    Integer.class, slug);
            assertTrue(count != null && count > 0, "Thiếu danh mục cha hiện hành: " + slug);
        }
        for (String slug : SLUG_CHA_CU) {
            assertEquals(0, demSlug(slug), "Không được tạo lại danh mục cha cũ: " + slug);
        }
        assertEquals(0, demSlug("ao-nam"), "Không được tạo lại danh mục con cũ ao-nam");
        assertEquals(tongTruoc, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [danh_muc]", Integer.class),
                "Seed cây cũ không được thêm danh mục nào khi cây hiện hành đã có");
    }

    @Test
    @DisplayName("TK2.17 - Khởi động lại seed không ghi đè tên danh mục Admin đã sửa")
    void khoiTaoLai_KhongGhiDeDuLieuAdminDaSua() {
        danhMucDataConfig.khoiTaoCayDanhMucChuan();
        String tenGoc = jdbcTemplate.queryForObject(
                "SELECT TOP 1 [ten_danh_muc] FROM [danh_muc] WHERE [duong_dan_slug] = 'ao-polo'", String.class);
        String tenAdminSua = "Áo Polo Tùy Chỉnh Admin";
        try {
            jdbcTemplate.update("UPDATE [danh_muc] SET [ten_danh_muc] = ? WHERE [duong_dan_slug] = 'ao-polo'", tenAdminSua);

            danhMucDataConfig.khoiTaoCayDanhMucChuan();

            String tenSauRestart = jdbcTemplate.queryForObject(
                    "SELECT TOP 1 [ten_danh_muc] FROM [danh_muc] WHERE [duong_dan_slug] = 'ao-polo'", String.class);
            assertEquals(tenAdminSua, tenSauRestart, "Không được ghi đè tên danh mục Admin đã chỉnh sửa");
        } finally {
            jdbcTemplate.update("UPDATE [danh_muc] SET [ten_danh_muc] = ? WHERE [duong_dan_slug] = 'ao-polo'", tenGoc);
        }

        danhMucDataConfig.khoiTaoThuocTinhCoBanNeuTrong();
        Integer soChatLieu = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [chat_lieu]", Integer.class);
        Integer soFormDang = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [form_dang]", Integer.class);
        assertNotNull(soChatLieu);
        assertNotNull(soFormDang);
        assertTrue(soChatLieu > 0 && soFormDang > 0, "Chất liệu và Form dáng chuẩn phải được khởi tạo khi trống");
    }
}
