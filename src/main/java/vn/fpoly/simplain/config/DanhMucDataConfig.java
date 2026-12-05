package vn.fpoly.simplain.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cấu hình tự động khởi tạo và đồng bộ cây Danh mục chuẩn (5 Danh mục Cha, 19 Danh mục Con)
 * phục vụ hiển thị phân loại thời trang trên cửa hàng và trang quản trị (US06 / US38).
 */
@Slf4j
@Component
@Order(100)
@RequiredArgsConstructor
public class DanhMucDataConfig implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        try {
            khoiTaoCayDanhMucChuan();
            khoiTaoThuocTinhCoBanNeuTrong();
        } catch (Exception ex) {
            log.error("Lỗi khi khởi tạo cây danh mục chuẩn: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Khởi tạo dữ liệu chuẩn cho Chất liệu và Form dáng nếu bảng đang trống (TK2.17).
     * Chỉ nạp khi bảng chưa có bản ghi nào để không bao giờ ghi đè chỉnh sửa của Admin khi restart.
     */
    public void khoiTaoThuocTinhCoBanNeuTrong() {
        List<String[]> dsChatLieu = List.of(
                new String[]{"Cotton Compact 100%", "Sợi bông chải kỹ mềm mịn, thấm hút mồ hôi tối ưu"},
                new String[]{"Cotton Pima cao cấp", "Bông Pima dệt thoi mịn màng chống bai giãn xù lông"},
                new String[]{"Vải Oxford dệt thoi", "Chất liệu sơ mi đứng form, bền màu, thoáng mát"},
                new String[]{"Vải đũi tự nhiên", "Mát nhẹ, thấm hút mồ hôi, thân thiện môi trường"},
                new String[]{"Dạ Tweed sang trọng", "Vải dạ dệt dày dặn giữ nhiệt tốt, phong cách quý phái"},
                new String[]{"Denim 12oz dệt thoi", "Vải jean cotton dệt chéo đứng dáng, bền bỉ"},
                new String[]{"Denim co giãn Spandex", "Jean pha sợi co giãn thoải mái khi vận động"},
                new String[]{"Kaki cotton twill", "Kaki dày dặn, không bai xù, chuẩn form công sở"},
                new String[]{"Tuyết mưa cao cấp", "Vải may quần tây co giãn nhẹ, không nhăn nhàu"},
                new String[]{"Tơ sống óng ánh", "Vải tơ mềm mại bắt sáng cao cấp cho đầm váy nữ"},
                new String[]{"Voan hoa chiffon", "Vải voan mỏng nhẹ bay bổng, nữ tính duyên dáng"},
                new String[]{"Lụa Satin cao cấp", "Bề mặt bóng mịn, mềm mát, tôn nét sang trọng"},
                new String[]{"Nỉ da cá chân cua 380gsm", "Nỉ bông dệt dày dặn, giữ ấm tối ưu cho mùa đông"},
                new String[]{"Thun thể thao Spandex", "Co giãn 4 chiều, khô nhanh, chuyên dụng tập luyện"},
                new String[]{"Da bò hạt Epsom", "Da thuộc cao cấp dập vân chống trầy xước nước"},
                new String[]{"Da Mastrotto Ý", "Da bò nhập khẩu Ý mềm mịn tự nhiên bền đẹp"},
                new String[]{"Vải Canvas chống nước", "Vải bố dệt sợi mật độ cao phủ PU chống thấm"},
                new String[]{"Bạc Ý 925 xi bạch kim", "Bạc chuẩn 92.5% sáng bóng, chống xỉn màu oxy hóa"},
                new String[]{"Titanium mạ PVD siêu bền", "Hợp kim titan siêu nhẹ chống ăn mòn, mạ chân không"},
                new String[]{"Thép không gỉ 316L", "Thép chuyên dụng đồng hồ cao cấp chống rỉ sét"},
                new String[]{"Da bò sáp nguyên tấm", "Da bò mộc dẻo dai, càng dùng càng bóng đẹp"},
                new String[]{"Vải Flyknit thoáng khí", "Sợi dệt nguyên khối co giãn ôm chân êm ái"},
                new String[]{"Da Nappa cao cấp", "Da cừu hoặc bê thuộc mềm mịn, ôm chân"},
                new String[]{"Cao su lưu hóa chống trơn", "Đế giày đúc cao su nguyên khối bám đường vượt trội"},
                new String[]{"Len Cashmere cao cấp", "Sợi len dệt siêu mịn màng, ấm áp êm ái cho mùa đông"}
        );
        napDuLieuMacDinhNeuTrong("chat_lieu", "ten_chat_lieu",
                "INSERT INTO [chat_lieu] ([ten_chat_lieu], [mo_ta], [kich_hoat]) VALUES (?, ?, 1)", dsChatLieu);

        List<String[]> dsFormDang = List.of(
                new String[]{"Regular Fit", "Dáng suông tiêu chuẩn vừa vặn thoải mái"},
                new String[]{"Slim Fit", "Dáng ôm nhẹ tôn đường nét cơ thể"},
                new String[]{"Oversize", "Dáng rộng phóng khoáng trẻ trung"},
                new String[]{"Boxy Streetwear", "Thân áo hộp rộng ngắn phong cách đường phố"},
                new String[]{"Loose Fit", "Dáng rộng rãi tạo cảm giác thoải mái tối đa"},
                new String[]{"Ống suông (Straight Leg)", "Quần ống đứng thẳng từ đùi xuống gấu"},
                new String[]{"Ống côn (Tapered)", "Quần thon dần về cổ chân hiện đại"},
                new String[]{"Ống rộng (Wide Leg)", "Quần ống suông rộng cá tính che khuyết điểm"},
                new String[]{"Slim Crop", "Quần ống ôm nhẹ trên mắt cá chân tôn chiều cao"},
                new String[]{"Xòe chữ A (A-Line)", "Đầm váy chiết eo xòe rộng nhẹ nhàng"},
                new String[]{"Ôm body quyến rũ", "Thiết kế ôm sát tôn trọn 3 vòng gợi cảm"},
                new String[]{"Xếp ly thanh lịch", "Chi tiết ly dập tinh tế sang trọng"},
                new String[]{"Streetwear Boxy", "Set đồ / Hoodie dáng rộng vuông vắn"},
                new String[]{"Athletic Slim", "Form đồ tập thể thao ôm nhẹ vận động linh hoạt"},
                new String[]{"Túi bao tử (Chest Bag)", "Đeo chéo trước ngực năng động"},
                new String[]{"Balo nắp cuộn (Roll-top)", "Thiết kế cuộn nắp chống tràn nước thời trang"},
                new String[]{"Ví gập đôi Bifold", "Ví tiền gập đôi kinh điển nhỏ gọn"},
                new String[]{"Mặt tròn cổ điển", "Thiết kế mặt đồng hồ tròn thanh lịch"},
                new String[]{"Dây xích Cuban cá tính", "Kiểu dáng mắt xích đan cài mạnh mẽ"},
                new String[]{"Mũ lưỡi trai (Cap)", "Mũ kết che nắng thể thao hiện đại"},
                new String[]{"Mũ Bucket vành tròn", "Mũ xô vành tròn phong cách dạo phố"},
                new String[]{"Low-Top cổ thấp", "Giày thể thao sneaker cổ thấp linh hoạt"},
                new String[]{"High-Top cổ cao", "Giày sneaker cổ cao bảo vệ cổ chân cá tính"},
                new String[]{"Derby công sở", "Giày tây cột dây thanh lịch chuyên nghiệp"},
                new String[]{"Loafer xỏ tiện lợi", "Giày mọi không dây tiện dụng sang trọng"}
        );
        napDuLieuMacDinhNeuTrong("form_dang", "ten_form_dang",
                "INSERT INTO [form_dang] ([ten_form_dang], [mo_ta], [kich_hoat]) VALUES (?, ?, 1)", dsFormDang);
    }

    private void napDuLieuMacDinhNeuTrong(String tenBang, String tenCotKiemTra, String sqlInsert, List<String[]> rows) {
        if (!coCot(tenBang, tenCotKiemTra) || demSoDong(tenBang) > 0) {
            return;
        }
        for (String[] row : rows) {
            jdbcTemplate.update(sqlInsert, row[0], row[1]);
        }
    }

    private long demSoDong(String tenBang) {
        try {
            Long cnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [" + tenBang + "]", Long.class);
            return cnt != null ? cnt : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /**
     * Tạo hoặc chuẩn hóa 5 Danh mục Cha và 19 Danh mục Con trong bảng [danh_muc],
     * đồng thời đồng bộ tham chiếu cũ trên [san_pham] nếu bảng sản phẩm đã tồn tại.
     */
    public void khoiTaoCayDanhMucChuan() {
        record DanhMucConInfo(String ten, String slug) {}
        record DanhMucChaInfo(String ten, String slug, int thuTu, List<DanhMucConInfo> danhMucCon) {}

        List<DanhMucChaInfo> cayDanhMuc = List.of(
                new DanhMucChaInfo("Thời trang nam", "thoi-trang-nam", 1, List.of(
                        new DanhMucConInfo("Áo", "ao-nam"),
                        new DanhMucConInfo("Quần", "quan-nam"),
                        new DanhMucConInfo("Áo khoác", "ao-khoac-nam")
                )),
                new DanhMucChaInfo("Thời trang nữ", "thoi-trang-nu", 2, List.of(
                        new DanhMucConInfo("Áo", "ao-nu"),
                        new DanhMucConInfo("Váy", "vay-nu"),
                        new DanhMucConInfo("Đầm", "dam-nu"),
                        new DanhMucConInfo("Quần", "quan-nu")
                )),
                new DanhMucChaInfo("Giày dép", "giay-dep", 3, List.of(
                        new DanhMucConInfo("Sneaker", "sneaker"),
                        new DanhMucConInfo("Sandal", "sandal"),
                        new DanhMucConInfo("Dép", "dep")
                )),
                new DanhMucChaInfo("Ví và balo", "vi-va-balo", 4, List.of(
                        new DanhMucConInfo("Túi xách", "tui-xach"),
                        new DanhMucConInfo("Balo", "balo"),
                        new DanhMucConInfo("Ví", "vi")
                )),
                new DanhMucChaInfo("Phụ kiện", "phu-kien", 5, List.of(
                        new DanhMucConInfo("Đồng hồ", "dong-ho"),
                        new DanhMucConInfo("Kính", "kinh"),
                        new DanhMucConInfo("Mũ", "mu"),
                        new DanhMucConInfo("Thắt lưng", "that-lung"),
                        new DanhMucConInfo("Trang sức", "trang-suc"),
                        new DanhMucConInfo("Khăn choàng", "khan-choang")
                ))
        );

        for (DanhMucChaInfo cha : cayDanhMuc) {
            Long chaId = layHoacTaoDanhMuc(cha.ten(), cha.slug(), null, cha.thuTu());
            int thuTuCon = 1;
            for (DanhMucConInfo con : cha.danhMucCon()) {
                layHoacTaoDanhMuc(con.ten(), con.slug(), chaId, thuTuCon++);
            }
        }

        if (coCot("san_pham", "ma_danh_muc_id")) {
            dongBoSanPhamTuSlugCu();
        }
    }

    private void dongBoSanPhamTuSlugCu() {
        List<String[]> quyTacChuyen = List.of(
                new String[]{"ao-nam", "'ao', 'ao-polo', 'ao-thun', 'ao-so-mi', 'ao-polo-nam', 'ao-thun-nam'"},
                new String[]{"quan-nam", "'quan', 'quan-jean', 'quan-kaki', 'quan-tay', 'quan-short', 'quan-short-nam'"},
                new String[]{"ao-khoac-nam", "'ao-khoac'"},
                new String[]{"ao-nu", "'ao-kieu'"},
                new String[]{"vay-nu", "'chan-vay', 'vay'"},
                new String[]{"dam-nu", "'dam'"},
                new String[]{"vi", "'vi-bop'"},
                new String[]{"mu", "'mu-non'"},
                new String[]{"kinh", "'kinh-mat'"},
                new String[]{"trang-suc", "'vong-tay', 'day-chuyen', 'nhan'"}
        );
        try {
            for (String[] rule : quyTacChuyen) {
                Long dichId = layIdDanhMucTheoSlug(rule[0]);
                if (dichId != null) {
                    jdbcTemplate.update(
                            "UPDATE [san_pham] SET [ma_danh_muc_id] = ? WHERE [ma_danh_muc_id] IN (SELECT [id] FROM [danh_muc] WHERE [duong_dan_slug] IN (" + rule[1] + "))",
                            dichId);
                }
            }
        } catch (Exception ex) {
            log.warn("Không đồng bộ được sản phẩm sang danh mục mới: {}", ex.getMessage());
        }
    }

    private Long layIdDanhMucTheoSlug(String slug) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT TOP 1 [id] FROM [danh_muc] WHERE [duong_dan_slug] = ?", Long.class, slug);
        } catch (Exception e) {
            return null;
        }
    }

    private Long layHoacTaoDanhMuc(String ten, String slug, Long maCha, int thuTu) {
        try {
            List<Long> ids = jdbcTemplate.query(
                    "SELECT [id] FROM [danh_muc] WHERE [duong_dan_slug] = ?",
                    (rs, rowNum) -> rs.getLong("id"), slug);
            if (!ids.isEmpty()) {
                // Giữ nguyên dữ liệu Admin đã chỉnh sửa khi khởi động lại server (TK2.17)
                return ids.get(0);
            }

            jdbcTemplate.update(
                    "INSERT INTO [danh_muc] ([ma_danh_muc_cha], [ten_danh_muc], [duong_dan_slug], [thu_tu_hien_thi], [kich_hoat]) " +
                    "VALUES (?, ?, ?, ?, 1)",
                    maCha, ten, slug, thuTu);

            return jdbcTemplate.queryForObject(
                    "SELECT TOP 1 [id] FROM [danh_muc] WHERE [duong_dan_slug] = ?", Long.class, slug);
        } catch (Exception e) {
            log.warn("Lỗi tạo/lấy danh mục slug={}: {}", slug, e.getMessage());
            return null;
        }
    }

    private boolean coCot(String tenBang, String tenCot) {
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE LOWER(TABLE_NAME) = LOWER(?) AND LOWER(COLUMN_NAME) = LOWER(?)",
                    Long.class, tenBang, tenCot);
            return cnt != null && cnt > 0;
        } catch (Exception ignored) {
            return false;
        }
    }
}
