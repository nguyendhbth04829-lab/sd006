package vn.fpoly.simplain.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Cấu hình tự động khởi tạo và đồng bộ Danh mục chuẩn (8 Cha, 32 Con),
 * Sản phẩm đầy đủ cho cả 32 danh mục, Hình ảnh biến thể theo màu và Video quảng cáo.
 */
@Slf4j
@Component
@Order(100)
@RequiredArgsConstructor
public class CatalogAndCarrierDataConfig implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;
    private final vn.fpoly.simplain.service.PhiVanChuyenService phiVanChuyenService;

    private record DanhMucConInfo(String ten, String slug) {}

    private record DanhMucChaInfo(String ten, String slug, int thuTu, List<DanhMucConInfo> danhMucCon) {}

    private record BienTheMau(String sizeCode, String mauHex, String mauTen, int soLuong) {}

    private record SpMau(String maSp, String tenSp, String slug, String slugDm, String chatLieu, String formDang,
                         String sizeHd, String moTa, long giaBan, String imgUrl, List<String> extraImgs,
                         List<BienTheMau> bienTheList) {}

    // Ánh xạ ảnh theo (danh mục con, tông màu chuẩn) cho cả sản phẩm mới và đồng bộ biến thể hiện tại
    private static final Map<String, Map<String, String>> MAP_ANH_DANH_MUC_MAU = taoMapAnhDanhMucMau();
    private static final Map<String, String> MAP_ANH_MAC_DINH = taoMapAnhMacDinh();

    @Override
    public void run(String... args) throws Exception {
        try {
            log.info("Bắt đầu đồng bộ danh mục chuẩn 8 Cha, 32 Con, sản phẩm, ảnh biến thể & video quảng cáo...");

            try {
                khoiTaoTrangThaiDonHang();
            } catch (Exception ex) {
                log.warn("Cảnh báo khởi tạo trạng thái đơn hàng: {}", ex.getMessage());
            }

            try {
                khoiTaoThuocTinhKichThuocVaMauSac();
            } catch (Exception ex) {
                log.warn("Cảnh báo khởi tạo kích thước/màu sắc: {}", ex.getMessage());
            }

            try {
                khoiTaoCayDanhMucChuan();
            } catch (Exception ex) {
                log.error("Lỗi khởi tạo cây danh mục 8x32: {}", ex.getMessage(), ex);
            }

            try {
                khoiTaoSanPhamMauChoCacDanhMuc();
            } catch (Exception ex) {
                log.error("Lỗi khởi tạo sản phẩm mẫu cho 32 danh mục: {}", ex.getMessage(), ex);
            }

            try {
                dongBoAnhVaVideoChoSanPhamHienTai();
            } catch (Exception ex) {
                log.error("Lỗi đồng bộ ảnh biến thể & video quảng cáo cho sản phẩm hiện tại: {}", ex.getMessage(), ex);
            }

            log.info("Hoàn tất đồng bộ danh mục 8 Cha, 32 Con, ảnh biến thể và video quảng cáo!");
        } catch (Exception e) {
            log.error("Lỗi khi đồng bộ danh mục và sản phẩm mẫu: {}", e.getMessage(), e);
        }
    }

    private void khoiTaoTrangThaiDonHang() {
        Integer countThatBai = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM [trang_thai_don_hang] WHERE [ma_trang_thai] = 'GIAO_THAT_BAI'", Integer.class);
        if (countThatBai != null && countThatBai == 0) {
            jdbcTemplate.execute(
                    "INSERT INTO [trang_thai_don_hang] ([ma_trang_thai], [ten_trang_thai], [ma_mau_hex]) " +
                    "VALUES ('GIAO_THAT_BAI', N'Giao thất bại', '#BE123C')");
        }
        jdbcTemplate.update("UPDATE [trang_thai_don_hang] SET [ten_trang_thai] = N'Đã xác nhận' WHERE [ma_trang_thai] = 'DANG_XU_LY' AND [ten_trang_thai] <> N'Đã xác nhận'");
        jdbcTemplate.update("UPDATE [trang_thai_don_hang] SET [ten_trang_thai] = N'Đã nhận hàng' WHERE [ma_trang_thai] = 'HOAN_THANH' AND [ten_trang_thai] <> N'Đã nhận hàng'");

        try {
            jdbcTemplate.update("UPDATE dh SET dh.[trang_thai_thanh_toan] = CASE WHEN tt.[ma_trang_thai] = 'HOAN_THANH' OR dh.[loai_don_hang] = 'TAI_QUAY' " +
                    "OR EXISTS (SELECT 1 FROM [giao_dich_thanh_toan] gd WHERE gd.[ma_don_hang_id] = dh.[id] AND gd.[trang_thai] = 'THANH_CONG') " +
                    "THEN 'DA_THANH_TOAN' ELSE 'CHUA_THANH_TOAN' END " +
                    "FROM [don_hang] dh JOIN [trang_thai_don_hang] tt ON tt.[id] = dh.[ma_trang_thai_id] WHERE dh.[trang_thai_thanh_toan] IS NULL");
        } catch (Exception ex) {
            log.warn("Không cập nhật được trạng thái thanh toán đơn cũ: {}", ex.getMessage());
        }

        try {
            phiVanChuyenService.khoiTaoBangPhiMacDinhNeuTrong();
        } catch (Exception ex) {
            log.warn("Không nạp được bảng phí vận chuyển: {}", ex.getMessage());
        }

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM [trang_thai_don_hang] WHERE [ma_trang_thai] = 'HANG_THAT_LAC'", Integer.class);
        if (count != null && count == 0) {
            jdbcTemplate.execute(
                    "INSERT INTO [trang_thai_don_hang] ([ma_trang_thai], [ten_trang_thai], [ma_mau_hex]) " +
                    "VALUES ('HANG_THAT_LAC', N'Hàng thất lạc', '#DC2626')");
        } else {
            jdbcTemplate.execute(
                    "UPDATE [trang_thai_don_hang] SET [ten_trang_thai] = N'Hàng thất lạc', [ma_mau_hex] = '#DC2626' " +
                    "WHERE [ma_trang_thai] = 'HANG_THAT_LAC'");
        }

        Integer countPartial = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM [trang_thai_don_hang] WHERE [ma_trang_thai] = 'THAT_LAC_MOT_PHAN'", Integer.class);
        if (countPartial != null && countPartial == 0) {
            jdbcTemplate.execute(
                    "INSERT INTO [trang_thai_don_hang] ([ma_trang_thai], [ten_trang_thai], [ma_mau_hex]) " +
                    "VALUES ('THAT_LAC_MOT_PHAN', N'Thất lạc một phần hàng', '#EA580C')");
        } else {
            jdbcTemplate.execute(
                    "UPDATE [trang_thai_don_hang] SET [ten_trang_thai] = N'Thất lạc một phần hàng', [ma_mau_hex] = '#EA580C' " +
                    "WHERE [ma_trang_thai] = 'THAT_LAC_MOT_PHAN'");
        }
    }

    private void khoiTaoThuocTinhKichThuocVaMauSac() {
        String[][] sizes = {
                {"XS", "Size XS"}, {"S", "Size S"}, {"M", "Size M"}, {"L", "Size L"},
                {"XL", "Size XL"}, {"2XL", "Size 2XL"}, {"3XL", "Size 3XL"}, {"Freesize", "Freesize"},
                {"28", "Size 28"}, {"29", "Size 29"}, {"30", "Size 30"}, {"31", "Size 31"},
                {"32", "Size 32"}, {"33", "Size 33"}, {"34", "Size 34"},
                {"35", "Size 35"}, {"36", "Size 36"}, {"37", "Size 37"}, {"38", "Size 38"},
                {"39", "Size 39"}, {"40", "Size 40"}, {"41", "Size 41"}, {"42", "Size 42"},
                {"43", "Size 43"}, {"44", "Size 44"},
                {"TIEU-CHUAN", "Tiêu chuẩn"}, {"MINI", "Mini"}, {"MEDIUM", "Medium"}, {"LARGE", "Large"},
                {"MAT-38MM", "Mặt 38mm"}, {"MAT-40MM", "Mặt 40mm"}, {"MAT-42MM", "Mặt 42mm"},
                {"NI-16", "Ni 16"}, {"NI-17", "Ni 17"}, {"NI-18", "Ni 18"},
                {"DAI-115CM", "Dài 115cm"}, {"DAI-120CM", "Dài 120cm"}, {"DAI-125CM", "Dài 125cm"}
        };
        for (String[] s : sizes) {
            try {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [kich_thuoc] WHERE [ma_kich_thuoc] = ? OR [ten_kich_thuoc] = ?",
                        Integer.class, s[0], s[1]);
                if (count != null && count == 0) {
                    jdbcTemplate.update(
                            "INSERT INTO [kich_thuoc] ([ma_kich_thuoc], [ten_kich_thuoc], [kich_hoat]) VALUES (?, ?, 1)",
                            s[0], s[1]);
                }
            } catch (Exception ex) {
                log.warn("Bỏ qua kích thước [{}]: {}", s[0], ex.getMessage());
            }
        }

        Object[][] colors = {
                {"#000000", "Đen"},
                {"#FFFFFF", "Trắng"},
                {"#1E3A8A", "Xanh Navy"},
                {"#64748B", "Xám Tiêu"},
                {"#8B4513", "Nâu Da Bò"},
                {"#C0C0C0", "Bạc Sang Trọng"},
                {"#FFD700", "Vàng Ánh Kim"},
                {"#F472B6", "Hồng Pastel"},
                {"#D2B48C", "Be Vintage"},
                {"#047857", "Xanh Rêu"},
                {"#B91C1C", "Đỏ Đô"}
        };
        for (Object[] c : colors) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [mau_sac] WHERE [ma_mau] = ? OR [ten_mau] = ?", Integer.class, c[0], c[1]);
            if (count != null && count == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [mau_sac] ([ma_mau], [ten_mau]) VALUES (?, ?)", c[0], c[1]);
            }
        }

        String[][] dsChatLieu = {
                {"Cotton Compact 100%", "Sợi bông chải kỹ mềm mịn, thấm hút mồ hôi tối ưu"},
                {"Cotton Pima cao cấp", "Bông Pima dệt thoi mịn màng chống bai giãn xù lông"},
                {"Vải Oxford dệt thoi", "Chất liệu sơ mi đứng form, bền màu, thoáng mát"},
                {"Vải đũi tự nhiên", "Mát nhẹ, thấm hút mồ hôi, thân thiện môi trường"},
                {"Dạ Tweed sang trọng", "Vải dạ dệt dày dặn giữ nhiệt tốt, phong cách quý phái"},
                {"Denim 12oz dệt thoi", "Vải jean cotton dệt chéo đứng dáng, bền bỉ"},
                {"Denim co giãn Spandex", "Jean pha sợi co giãn thoải mái khi vận động"},
                {"Kaki cotton twill", "Kaki dày dặn, không bai xù, chuẩn form công sở"},
                {"Tuyết mưa cao cấp", "Vải may quần tây co giãn nhẹ, không nhăn nhàu"},
                {"Tơ sống óng ánh", "Vải tơ mềm mại bắt sáng cao cấp cho đầm váy nữ"},
                {"Voan hoa chiffon", "Vải voan mỏng nhẹ bay bổng, nữ tính duyên dáng"},
                {"Lụa Satin cao cấp", "Bề mặt bóng mịn, mềm mát, tôn nét sang trọng"},
                {"Nỉ da cá chân cua 380gsm", "Nỉ bông dệt dày dặn, giữ ấm tối ưu cho mùa đông"},
                {"Thun thể thao Spandex", "Co giãn 4 chiều, khô nhanh, chuyên dụng tập luyện"},
                {"Da bò hạt Epsom", "Da thuộc cao cấp dập vân chống trầy xước nước"},
                {"Da Mastrotto Ý", "Da bò nhập khẩu Ý mềm mịn tự nhiên bền đẹp"},
                {"Vải Canvas chống nước", "Vải bố dệt sợi mật độ cao phủ PU chống thấm"},
                {"Bạc Ý 925 xi bạch kim", "Bạc chuẩn 92.5% sáng bóng, chống xỉn màu oxy hóa"},
                {"Titanium mạ PVD siêu bền", "Hợp kim titan siêu nhẹ chống ăn mòn, mạ chân không"},
                {"Thép không gỉ 316L", "Thép chuyên dụng đồng hồ cao cấp chống rỉ sét"},
                {"Da bò sáp nguyên tấm", "Da bò mộc dẻo dai, càng dùng càng bóng đẹp"},
                {"Vải Flyknit thoáng khí", "Sợi dệt nguyên khối co giãn ôm chân êm ái"},
                {"Da Nappa cao cấp", "Da cừu hoặc bê thuộc mềm mịn, ôm chân"},
                {"Cao su lưu hóa chống trơn", "Đế giày đúc cao su nguyên khối bám đường vượt trội"},
                {"Len Cashmere cao cấp", "Sợi len dệt siêu mịn màng, ấm áp êm ái cho mùa đông"}
        };
        for (String[] cl : dsChatLieu) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [chat_lieu] WHERE [ten_chat_lieu] = ?", Integer.class, cl[0]);
            if (count != null && count == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [chat_lieu] ([ten_chat_lieu], [mo_ta], [kich_hoat]) VALUES (?, ?, 1)", cl[0], cl[1]);
            }
        }

        String[][] dsFormDang = {
                {"Regular Fit", "Dáng suông tiêu chuẩn vừa vặn thoải mái"},
                {"Slim Fit", "Dáng ôm nhẹ tôn đường nét cơ thể"},
                {"Oversize", "Dáng rộng phóng khoáng trẻ trung"},
                {"Boxy Streetwear", "Thân áo hộp rộng ngắn phong cách đường phố"},
                {"Loose Fit", "Dáng rộng rãi tạo cảm giác thoải mái tối đa"},
                {"Ống suông (Straight Leg)", "Quần ống đứng thẳng từ đùi xuống gấu"},
                {"Ống côn (Tapered)", "Quần thon dần về cổ chân hiện đại"},
                {"Ống rộng (Wide Leg)", "Quần ống suông rộng cá tính che khuyết điểm"},
                {"Slim Crop", "Quần ống ôm nhẹ trên mắt cá chân tôn chiều cao"},
                {"Xòe chữ A (A-Line)", "Đầm váy chiết eo xòe rộng nhẹ nhàng"},
                {"Ôm body quyến rũ", "Thiết kế ôm sát tôn trọn 3 vòng gợi cảm"},
                {"Xếp ly thanh lịch", "Chi tiết ly dập tinh tế sang trọng"},
                {"Streetwear Boxy", "Set đồ / Hoodie dáng rộng vuông vắn"},
                {"Athletic Slim", "Form đồ tập thể thao ôm nhẹ vận động linh hoạt"},
                {"Túi bao tử (Chest Bag)", "Đeo chéo trước ngực năng động"},
                {"Balo nắp cuộn (Roll-top)", "Thiết kế cuộn nắp chống tràn nước thời trang"},
                {"Ví gập đôi Bifold", "Ví tiền gập đôi kinh điển nhỏ gọn"},
                {"Mặt tròn cổ điển", "Thiết kế mặt đồng hồ tròn thanh lịch"},
                {"Dây xích Cuban cá tính", "Kiểu dáng mắt xích đan cài mạnh mẽ"},
                {"Mũ lưỡi trai (Cap)", "Mũ kết che nắng thể thao hiện đại"},
                {"Mũ Bucket vành tròn", "Mũ xô vành tròn phong cách dạo phố"},
                {"Low-Top cổ thấp", "Giày thể thao sneaker cổ thấp linh hoạt"},
                {"High-Top cổ cao", "Giày sneaker cổ cao bảo vệ cổ chân cá tính"},
                {"Derby công sở", "Giày tây cột dây thanh lịch chuyên nghiệp"},
                {"Loafer xỏ tiện lợi", "Giày mọi không dây tiện dụng sang trọng"}
        };
        for (String[] fd : dsFormDang) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [form_dang] WHERE [ten_form_dang] = ?", Integer.class, fd[0]);
            if (count != null && count == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [form_dang] ([ten_form_dang], [mo_ta], [kich_hoat]) VALUES (?, ?, 1)", fd[0], fd[1]);
            }
        }
    }

    private void khoiTaoCayDanhMucChuan() {
        List<DanhMucChaInfo> cayDanhMuc = List.of(
                new DanhMucChaInfo("Áo", "ao", 1, List.of(
                        new DanhMucConInfo("Áo thun", "ao-thun"),
                        new DanhMucConInfo("Áo polo", "ao-polo"),
                        new DanhMucConInfo("Áo sơ mi", "ao-so-mi"),
                        new DanhMucConInfo("Áo khoác", "ao-khoac")
                )),
                new DanhMucChaInfo("Quần", "quan", 2, List.of(
                        new DanhMucConInfo("Quần jean", "quan-jean"),
                        new DanhMucConInfo("Quần kaki", "quan-kaki"),
                        new DanhMucConInfo("Quần tây", "quan-tay"),
                        new DanhMucConInfo("Quần short", "quan-short")
                )),
                new DanhMucChaInfo("Trang phục nữ", "trang-phuc-nu", 3, List.of(
                        new DanhMucConInfo("Váy", "vay"),
                        new DanhMucConInfo("Đầm", "dam"),
                        new DanhMucConInfo("Chân váy", "chan-vay"),
                        new DanhMucConInfo("Áo kiểu", "ao-kieu")
                )),
                new DanhMucChaInfo("Trang phục khác", "trang-phuc-khac", 4, List.of(
                        new DanhMucConInfo("Đồ bộ", "do-bo"),
                        new DanhMucConInfo("Hoodie", "hoodie"),
                        new DanhMucConInfo("Sweater", "sweater"),
                        new DanhMucConInfo("Đồ thể thao", "do-the-thao")
                )),
                new DanhMucChaInfo("Túi và ví", "tui-va-vi", 5, List.of(
                        new DanhMucConInfo("Túi đeo chéo", "tui-deo-cheo"),
                        new DanhMucConInfo("Balo", "balo"),
                        new DanhMucConInfo("Ví", "vi"),
                        new DanhMucConInfo("Túi xách", "tui-xach")
                )),
                new DanhMucChaInfo("Trang sức", "trang-suc", 6, List.of(
                        new DanhMucConInfo("Đồng hồ", "dong-ho"),
                        new DanhMucConInfo("Vòng tay", "vong-tay"),
                        new DanhMucConInfo("Dây chuyền", "day-chuyen"),
                        new DanhMucConInfo("Nhẫn", "nhan")
                )),
                new DanhMucChaInfo("Phụ kiện cá nhân", "phu-kien-ca-nhan", 7, List.of(
                        new DanhMucConInfo("Mũ", "mu"),
                        new DanhMucConInfo("Thắt lưng", "that-lung"),
                        new DanhMucConInfo("Kính mắt", "kinh-mat"),
                        new DanhMucConInfo("Khăn choàng", "khan-choang")
                )),
                new DanhMucChaInfo("Giày dép", "giay-dep", 8, List.of(
                        new DanhMucConInfo("Sneaker", "sneaker"),
                        new DanhMucConInfo("Sandal", "sandal"),
                        new DanhMucConInfo("Dép", "dep"),
                        new DanhMucConInfo("Giày da", "giay-da")
                ))
        );

        Set<String> slugChuan = new HashSet<>();
        for (DanhMucChaInfo cha : cayDanhMuc) {
            slugChuan.add(cha.slug());
            Long chaId = layHoacTaoDanhMuc(cha.ten(), cha.slug(), null, cha.thuTu());
            int thuTuCon = 1;
            for (DanhMucConInfo con : cha.danhMucCon()) {
                slugChuan.add(con.slug());
                layHoacTaoDanhMuc(con.ten(), con.slug(), chaId, thuTuCon++);
            }
        }

        // Di chuyển sản phẩm hợp lệ từ danh mục cũ về 32 danh mục con chuẩn
        try {
            chuyenSanPhamTheoMa(List.of("SP-POLO-EXCOOL-01", "SP-POLO-CAFE-03", "SP-POLO-OVR-05", "SP-NAM-POLO-01"), "ao-polo");
            chuyenSanPhamTheoMa(List.of("SP-TSHIRT-COMPACT-02"), "ao-thun");
            chuyenSanPhamTheoMa(List.of("SP-SOMI-OXFORD-01"), "ao-so-mi");
            chuyenSanPhamTheoMa(List.of("SP-KHOAC-BOMBER-02", "SP-NAM-KHOAC-03", "SP-SIMPLAIN-442"), "ao-khoac");

            chuyenSanPhamTheoMa(List.of("SP-JEAN-SLIM-03", "SP-NAM-JEAN-02", "SP-SIMPLAIN-747"), "quan-jean");
            chuyenSanPhamTheoMa(List.of("SP-KAKI-CHINO-04"), "quan-kaki");
            chuyenSanPhamTheoMa(List.of("SP-TAY-AU-05", "SP-NU-QUANTAY-07"), "quan-tay");

            chuyenSanPhamTheoMa(List.of("SP-VAY-TWEED-07"), "vay");
            chuyenSanPhamTheoMa(List.of("SP-CHANVAY-TENNIS-08", "SP-NU-CHANVAY-05"), "chan-vay");
            chuyenSanPhamTheoMa(List.of("SP-DAM-MAXI-06", "SP-NU-DAMMAXI-06"), "dam");
            chuyenSanPhamTheoMa(List.of("SP-AOKIEU-TIEUTHU-09", "SP-NU-AOKIEU-04"), "ao-kieu");

            chuyenSanPhamTheoMa(List.of("SP-HOODIE-UNISEX-10"), "hoodie");
            chuyenSanPhamTheoMa(List.of("SP-SWEATER-LEN-11"), "sweater");
            chuyenSanPhamTheoMa(List.of("SP-THETHAO-SET-12", "SP-SIMPLAIN-465"), "do-the-thao");

            chuyenSanPhamTheoMa(List.of("SP-TUI-CHEO-14"), "tui-deo-cheo");
            chuyenSanPhamTheoMa(List.of("SP-BALO-LAPTOP-13", "SP-BALO-LAPTOP-12"), "balo");
            chuyenSanPhamTheoMa(List.of("SP-VI-DABO-15", "SP-VI-DABO-13"), "vi");
            chuyenSanPhamTheoMa(List.of("SP-TUI-XACH-11"), "tui-xach");

            chuyenSanPhamTheoMa(List.of("SP-DONGHO-NAM-16", "SP-PK-DONGHO-14"), "dong-ho");
            chuyenSanPhamTheoMa(List.of("SP-VONGTAY-BAC-17", "SP-PK-TRANGSUC-18"), "vong-tay");

            chuyenSanPhamTheoMa(List.of("SP-MU-LUOITRAI-18", "SP-PK-MUNON-16"), "mu");
            chuyenSanPhamTheoMa(List.of("SP-THAT-LUNG-19", "SP-PK-THAT-LUNG-17"), "that-lung");
            chuyenSanPhamTheoMa(List.of("SP-PK-KINHMAT-15"), "kinh-mat");
            chuyenSanPhamTheoMa(List.of("SP-PK-KHANCHOANG-19"), "khan-choang");

            chuyenSanPhamTheoMa(List.of("SP-SNEAKER-FLY-20", "SP-GIAY-SNEAKER-08"), "sneaker");
            chuyenSanPhamTheoMa(List.of("SP-GIAY-SANDAL-09"), "sandal");
            chuyenSanPhamTheoMa(List.of("SP-GIAY-DEP-10", "SP-SIMPLAIN-952"), "dep");
            chuyenSanPhamTheoMa(List.of("SP-GIAYDA-OXFORD-21"), "giay-da");

            // Map các sản phẩm còn sót theo slug danh mục cũ (nếu còn)
            // Danh mục cũ gom nhiều loại: chia theo từ khóa trong tên sản phẩm (thứ tự từ khóa quan trọng,
            // vd. "Quần Short Jean" phải vào quần short chứ không vào quần jean), phần còn lại vào danh mục mặc định.
            chuyenTheoTuKhoaTen("ao-nam", new String[][]{{"polo", "ao-polo"}, {"sơ mi", "ao-so-mi"},
                    {"khoác", "ao-khoac"}, {"thun", "ao-thun"}}, "ao-thun");
            chuyenTheoSlugCu("ao-polo-nam", "ao-polo");
            chuyenTheoSlugCu("ao-thun-nam", "ao-thun");
            chuyenTheoSlugCu("ao-khoac-nam", "ao-khoac");
            chuyenTheoTuKhoaTen("quan-nam", new String[][]{{"short", "quan-short"}, {"kaki", "quan-kaki"},
                    {"tây", "quan-tay"}, {"jean", "quan-jean"}}, "quan-jean");
            chuyenTheoSlugCu("quan-short-nam", "quan-short");
            chuyenTheoSlugCu("ao-nu", "ao-kieu");
            chuyenTheoTuKhoaTen("vay-nu", new String[][]{{"chân váy", "chan-vay"}}, "vay");
            // Seed cây cũ từng dồn vòng tay, dây chuyền, nhẫn vào "trang-suc" (nay là danh mục cha)
            chuyenTheoTuKhoaTen("trang-suc", new String[][]{{"vòng tay", "vong-tay"}, {"dây chuyền", "day-chuyen"},
                    {"nhẫn", "nhan"}}, null);
            chuyenTheoSlugCu("dam-nu", "dam");
            chuyenTheoSlugCu("quan-nu", "quan-tay");
            chuyenTheoSlugCu("vi-bop", "vi");
            chuyenTheoSlugCu("mu-non", "mu");
            chuyenTheoSlugCu("kinh", "kinh-mat");
            chuyenTheoSlugCu("tat", "do-the-thao");

            // Ẩn các danh mục cũ/rác không nằm trong 8 cha & 32 con (không xóa bản ghi, không sửa tên ao-nam)
            String[] cuSlugs = {
                    "nguyen1", "333", "tat", "thoi-trang-nam", "thoi-trang-nu", "vi-va-balo", "phu-kien",
                    "ao-nam", "quan-nam", "ao-khoac-nam", "ao-nu", "vay-nu", "dam-nu", "quan-nu",
                    "ao-polo-nam", "ao-thun-nam", "quan-short-nam", "vi-bop", "mu-non", "kinh"
            };
            for (String cu : cuSlugs) {
                jdbcTemplate.update("UPDATE [danh_muc] SET [kich_hoat] = 0 WHERE [duong_dan_slug] = ?", cu);
            }

            // Ẩn sản phẩm test rác không phải thời trang
            jdbcTemplate.update(
                    "UPDATE [san_pham] SET [kich_hoat] = 0 WHERE [ma_san_pham] IN ('SP-SIMPLAIN-478', 'SP-SIMPLAIN-268', 'SP-SIMPLAIN-899')");
        } catch (Exception ex) {
            log.warn("Lỗi đồng bộ chuyển sản phẩm sang cây 8x32: {}", ex.getMessage());
        }
    }

    private void chuyenSanPhamTheoMa(List<String> maSpList, String targetSlug) {
        Long targetDmId = layIdDanhMucTheoSlug(targetSlug);
        if (targetDmId == null || maSpList.isEmpty()) return;
        for (String ma : maSpList) {
            jdbcTemplate.update("UPDATE [san_pham] SET [ma_danh_muc_id] = ? WHERE [ma_san_pham] = ?", targetDmId, ma);
        }
    }

    private void chuyenTheoSlugCu(String oldSlug, String newSlug) {
        Long oldId = layIdDanhMucTheoSlug(oldSlug);
        Long newId = layIdDanhMucTheoSlug(newSlug);
        if (oldId != null && newId != null && !oldId.equals(newId)) {
            jdbcTemplate.update("UPDATE [san_pham] SET [ma_danh_muc_id] = ? WHERE [ma_danh_muc_id] = ?", newId, oldId);
        }
    }

    private void chuyenTheoTuKhoaTen(String oldSlug, String[][] tuKhoaVaSlugMoi, String slugMacDinh) {
        Long oldId = layIdDanhMucTheoSlug(oldSlug);
        if (oldId == null) return;
        for (String[] quyTac : tuKhoaVaSlugMoi) {
            Long newId = layIdDanhMucTheoSlug(quyTac[1]);
            if (newId != null && !newId.equals(oldId)) {
                jdbcTemplate.update(
                        "UPDATE [san_pham] SET [ma_danh_muc_id] = ? WHERE [ma_danh_muc_id] = ? AND LOWER([ten_san_pham]) LIKE ?",
                        newId, oldId, "%" + quyTac[0] + "%");
            }
        }
        if (slugMacDinh != null) {
            chuyenTheoSlugCu(oldSlug, slugMacDinh);
        }
    }

    private Long layMotId(String sql, Object... args) {
        try {
            List<Long> ids = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getLong(1), args);
            return ids.isEmpty() ? null : ids.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    private Long layIdDanhMucTheoSlug(String slug) {
        try {
            return jdbcTemplate.queryForObject("SELECT TOP 1 [id] FROM [danh_muc] WHERE [duong_dan_slug] = ?", Long.class, slug);
        } catch (Exception e) {
            return null;
        }
    }

    private Long layIdChatLieuTheoTen(String tenChatLieu) {
        if (tenChatLieu == null || tenChatLieu.isBlank()) return null;
        try {
            return jdbcTemplate.queryForObject("SELECT TOP 1 [id] FROM [chat_lieu] WHERE [ten_chat_lieu] = ?", Long.class, tenChatLieu);
        } catch (Exception e) {
            return null;
        }
    }

    private Long layIdFormDangTheoTen(String tenFormDang) {
        if (tenFormDang == null || tenFormDang.isBlank()) return null;
        try {
            return jdbcTemplate.queryForObject("SELECT TOP 1 [id] FROM [form_dang] WHERE [ten_form_dang] = ?", Long.class, tenFormDang);
        } catch (Exception e) {
            return null;
        }
    }

    private Long layHoacTaoDanhMuc(String ten, String slug, Long maCha, int thuTu) {
        try {
            List<Long> ids = jdbcTemplate.query(
                    "SELECT [id] FROM [danh_muc] WHERE [duong_dan_slug] = ?", (rs, rowNum) -> rs.getLong("id"), slug);
            if (!ids.isEmpty()) {
                Long id = ids.get(0);
                // Bảo toàn ten_danh_muc và kich_hoat hiện có (Admin có thể ẩn danh mục rỗng như Trang sức/Kính mắt),
                // chỉ đồng bộ cha/thứ tự; kich_hoat = 1 chỉ đặt khi tạo mới danh mục
                if (maCha == null) {
                    jdbcTemplate.update(
                            "UPDATE [danh_muc] SET [ma_danh_muc_cha] = NULL, [thu_tu_hien_thi] = ? WHERE [id] = ?",
                            thuTu, id);
                } else {
                    jdbcTemplate.update(
                            "UPDATE [danh_muc] SET [ma_danh_muc_cha] = ?, [thu_tu_hien_thi] = ? WHERE [id] = ?",
                            maCha, thuTu, id);
                }
                return id;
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

    private void khoiTaoSanPhamMauChoCacDanhMuc() {
        // Chỉ sinh bộ sản phẩm mẫu khi DB chưa có sản phẩm nào (DB demo đã nạp bộ SP-TL-* thì bỏ qua)
        Integer tongSanPham = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [san_pham]", Integer.class);
        if (tongSanPham != null && tongSanPham > 0) {
            log.info("Bỏ qua khởi tạo sản phẩm mẫu: bảng san_pham đã có {} sản phẩm", tongSanPham);
            return;
        }
        List<SpMau> listSp = List.of(
                // 1. ÁO (ao-thun, ao-polo, ao-so-mi, ao-khoac)
                new SpMau("SP-AOTHUN-BASIC-01", "Áo Thun Unisex Cotton Compact 240gsm Co Giãn 4 Chiều", "ao-thun-unisex-cotton-compact-240gsm", "ao-thun",
                        "Cotton Compact 100%", "Regular Fit",
                        "Size M: 55-64kg | Size L: 65-74kg | Size XL: 75-84kg",
                        "Áo thun dệt từ sợi bông Compact 240gsm đứng form, không bai dão cổ áo sau nhiều lần giặt. Bề mặt vải mịn mát, thấm hút mồ hôi nhanh.",
                        199000, "/uploads/san-pham-mau/ao-thun-nam-trang-cotton.jpg",
                        List.of("/uploads/san-pham-mau/ao-thun-den-basic.jpg", "/uploads/san-pham-mau/ao-thun-xam-tieu.jpg"),
                        List.of(
                                new BienTheMau("M", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("L", "#FFFFFF", "Trắng", 45),
                                new BienTheMau("M", "#000000", "Đen", 45),
                                new BienTheMau("L", "#000000", "Đen", 40),
                                new BienTheMau("XL", "#64748B", "Xám Tiêu", 35),
                                new BienTheMau("L", "#047857", "Xanh Rêu", 30)
                        )),
                new SpMau("SP-AOTHUN-GRAPHIC-02", "Áo Thun Streetwear Boxy In Nhiệt Simplain Studio", "ao-thun-streetwear-boxy-simplain-studio", "ao-thun",
                        "Cotton Compact 100%", "Boxy Streetwear",
                        "Size M: 1m65-1m72 | Size L: 1m72-1m78 | Size XL: 1m78-1m85",
                        "Form áo Boxy thân rộng cá tính kết hợp mực in nổi sắc nét bền màu, dễ phối cùng quần jean hoặc quần short.",
                        239000, "/uploads/san-pham-mau/ao-thun-nam-in-hoa-tiet.jpg",
                        List.of("/uploads/san-pham-mau/ao-thun-nam-den-705.jpg", "/uploads/san-pham-mau/ao-thun-xanh-navy.jpg"),
                        List.of(
                                new BienTheMau("M", "#000000", "Đen", 35),
                                new BienTheMau("L", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("XL", "#FFFFFF", "Trắng", 30)
                        )),

                new SpMau("SP-NAM-POLO-01", "Áo Thun Polo Nam Pique Cotton Kháng Khuẩn Simplain", "ao-thun-polo-nam-pique-cotton", "ao-polo",
                        "Cotton Pima cao cấp", "Regular Fit",
                        "Size S: 50 - 58kg | Size M: 59 - 66kg | Size L: 67 - 74kg | Size XL: 75 - 82kg",
                        "Áo polo nam chất liệu Cotton Pima dệt cá sấu thoáng mát, co giãn nhẹ và thấm hút mồ hôi tối ưu.",
                        289000, "/uploads/san-pham-mau/ao-polo-trang-pique.jpg",
                        List.of("/uploads/san-pham-mau/ao-polo-den-pique.jpg", "/uploads/san-pham-mau/ao-polo-xanh-navy.jpg"),
                        List.of(
                                new BienTheMau("M", "#000000", "Đen", 50),
                                new BienTheMau("L", "#000000", "Đen", 50),
                                new BienTheMau("L", "#FFFFFF", "Trắng", 50),
                                new BienTheMau("XL", "#1E3A8A", "Xanh Navy", 50)
                        )),

                new SpMau("SP-SOMI-LINEN-02", "Áo Sơ Mi Đũi Cổ Tàu Thoáng Mát Phong Cách Tối Giản", "ao-so-mi-dui-co-tau-toi-gian", "ao-so-mi",
                        "Vải đũi tự nhiên", "Regular Fit",
                        "Size M: 58-66kg | Size L: 67-75kg | Size XL: 76-84kg",
                        "Chất liệu vải đũi tự nhiên thoáng khí vượt trội, thiết kế cổ tàu gọn gàng lịch sự cho cả đi làm và du lịch.",
                        329000, "/uploads/san-pham-mau/ao-so-mi-cong-so-xanh.jpg",
                        List.of("/uploads/san-pham-mau/ao-so-mi-oxford.jpg", "/uploads/san-pham-mau/ao-so-mi-den.jpg"),
                        List.of(
                                new BienTheMau("M", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("L", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("XL", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-SOMI-DENIM-03", "Áo Sơ Mi Denim Wash Nhẹ Tay Dài Nam Tính", "ao-so-mi-denim-wash-nhe-tay-dai", "ao-so-mi",
                        "Denim 12oz dệt thoi", "Slim Fit",
                        "Size M: 58-66kg | Size L: 67-75kg | Size XL: 76-84kg",
                        "Áo sơ mi denim dệt chéo bền bỉ, cúc bấm kim loại chắc chắn, mặc đơn hay khoác ngoài áo thun đều nổi bật.",
                        379000, "/uploads/san-pham-mau/ao-so-mi-denim.jpg",
                        List.of("/uploads/san-pham-mau/ao-so-mi-cong-so-xanh.jpg"),
                        List.of(
                                new BienTheMau("M", "#1E3A8A", "Xanh Navy", 30),
                                new BienTheMau("L", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("L", "#000000", "Đen", 25)
                        )),

                new SpMau("SP-NAM-KHOAC-03", "Áo Khoác Gió Bomber 2 Lớp Chống Nước Cản Gió Simplain", "ao-khoac-gio-bomber-nam-2-lop", "ao-khoac",
                        "Vải Oxford dệt thoi", "Boxy Streetwear",
                        "Size M: 58-65kg | Size L: 66-74kg | Size XL: 75-84kg",
                        "Áo khoác gió bomber 2 lớp chống thấm nước và chắn gió hiệu quả, túi khóa kéo an toàn.",
                        450000, "/uploads/san-pham-mau/ao-khoac-bomber.jpg",
                        List.of("/uploads/san-pham-mau/ao-khoac-xam.jpg", "/uploads/san-pham-mau/ao-khoac-xanh-navy.jpg"),
                        List.of(
                                new BienTheMau("M", "#000000", "Đen", 30),
                                new BienTheMau("L", "#000000", "Đen", 40),
                                new BienTheMau("XL", "#64748B", "Xám Tiêu", 30)
                        )),
                new SpMau("SP-KHOAC-BIKER-04", "Áo Khoác Da Biker Cổ Bẻ Phong Cách Phố Thị", "ao-khoac-da-biker-co-be-pho-thi", "ao-khoac",
                        "Da Nappa cao cấp", "Slim Fit",
                        "Size M: 58-66kg | Size L: 67-75kg | Size XL: 76-84kg",
                        "Thiết kế biker da cổ điển với khóa kéo hợp kim sáng bóng và lót lụa êm ái bên trong.",
                        690000, "/uploads/san-pham-mau/ao-khoac-da-biker.jpg",
                        List.of("/uploads/san-pham-mau/ao-khoac-bomber.jpg"),
                        List.of(
                                new BienTheMau("M", "#000000", "Đen", 25),
                                new BienTheMau("L", "#000000", "Đen", 30),
                                new BienTheMau("L", "#1E3A8A", "Xanh Navy", 20)
                        )),

                // 2. QUẦN (quan-jean, quan-kaki, quan-tay, quan-short)
                new SpMau("SP-NAM-JEAN-02", "Quần Jean Nam Slimfit Denim 12.5oz Co Giãn Cao Cấp", "quan-jean-nam-slimfit-denim-12oz", "quan-jean",
                        "Denim co giãn Spandex", "Slim Fit",
                        "Size 29: Bụng 75-77cm | Size 30: 78-80cm | Size 31: 81-83cm | Size 32: 84-86cm",
                        "Quần jean ống côn ôm nhẹ tôn dáng, sợi Spandex co giãn 4 chiều thoải mái cả ngày.",
                        420000, "/uploads/san-pham-mau/quan-jean-slim.jpg",
                        List.of("/uploads/san-pham-mau/quan-jean-den.jpg", "/uploads/san-pham-mau/quan-jean-rach.jpg"),
                        List.of(
                                new BienTheMau("29", "#1E3A8A", "Xanh Navy", 40),
                                new BienTheMau("30", "#1E3A8A", "Xanh Navy", 45),
                                new BienTheMau("31", "#1E3A8A", "Xanh Navy", 45),
                                new BienTheMau("32", "#000000", "Đen", 35)
                        )),
                new SpMau("SP-QUANKAKI-SLIM-02", "Quần Kaki Nam Slimfit Cotton Twill Không Nhăn", "quan-kaki-nam-slimfit-cotton-twill", "quan-kaki",
                        "Kaki cotton twill", "Slim Fit",
                        "Size 29: 56-62kg | Size 30: 63-68kg | Size 31: 69-74kg | Size 32: 75-80kg",
                        "Vải Kaki dệt dày dặn, chống nhăn và giữ màu tốt, phù hợp mặc công sở lẫn dạo phố.",
                        360000, "/uploads/san-pham-mau/quan-kaki-be.jpg",
                        List.of("/uploads/san-pham-mau/quan-kaki-den-slim.jpg", "/uploads/san-pham-mau/quan-kaki-xanh-reu.jpg"),
                        List.of(
                                new BienTheMau("29", "#D2B48C", "Be Vintage", 35),
                                new BienTheMau("30", "#000000", "Đen", 40),
                                new BienTheMau("31", "#047857", "Xanh Rêu", 30)
                        )),
                new SpMau("SP-QUANTAY-CARO-02", "Quần Tây Công Sở Kẻ Caro Nhẹ Dáng Tapered Hiện Đại", "quan-tay-cong-so-ke-caro-tapered", "quan-tay",
                        "Tuyết mưa cao cấp", "Ống côn (Tapered)",
                        "Size 29 | Size 30 | Size 31 | Size 32",
                        "Quần tây vải tuyết mưa co giãn nhẹ, họa tiết kẻ tinh tế không nhăn nhàu khi ngồi làm việc lâu.",
                        390000, "/uploads/san-pham-mau/quan-tay-ke-caro.jpg",
                        List.of("/uploads/san-pham-mau/quan-tay-xanh-dam.jpg", "/uploads/san-pham-mau/quan-tay-den.jpg"),
                        List.of(
                                new BienTheMau("29", "#64748B", "Xám Tiêu", 30),
                                new BienTheMau("30", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("31", "#000000", "Đen", 35)
                        )),
                new SpMau("SP-QUANSHORT-JEAN-01", "Quần Short Jean Nam Wash Bụi Đường Phố", "quan-short-jean-nam-wash-bui", "quan-short",
                        "Denim co giãn Spandex", "Regular Fit",
                        "Size 29 | Size 30 | Size 31 | Size 32",
                        "Quần short denim trẻ trung thoáng mát, độ dài trên gối năng động cho mùa hè.",
                        275000, "/uploads/san-pham-mau/quan-short-jean.jpg",
                        List.of("/uploads/san-pham-mau/quan-short-den.jpg"),
                        List.of(
                                new BienTheMau("29", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("30", "#1E3A8A", "Xanh Navy", 40),
                                new BienTheMau("31", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-QUANSHORT-KAKI-02", "Quần Short Kaki Chino Co Giãn Thoáng Mát Simplain", "quan-short-kaki-chino-co-gian", "quan-short",
                        "Kaki cotton twill", "Regular Fit",
                        "Size M: 55-64kg | Size L: 65-73kg | Size XL: 74-82kg",
                        "Quần short kaki mềm nhẹ với túi chéo tiện dụng, phối hợp hoàn hảo cùng áo thun hoặc polo.",
                        245000, "/uploads/san-pham-mau/quan-short-kaki-do.jpg",
                        List.of("/uploads/san-pham-mau/quan-short-be.jpg", "/uploads/san-pham-mau/quan-short-den.jpg"),
                        List.of(
                                new BienTheMau("M", "#B91C1C", "Đỏ Đô", 30),
                                new BienTheMau("L", "#D2B48C", "Be Vintage", 35),
                                new BienTheMau("XL", "#000000", "Đen", 35)
                        )),

                // 3. TRANG PHỤC NỮ (vay, dam, chan-vay, ao-kieu)
                new SpMau("SP-NU-VAY-PASTEL-02", "Váy Babydoll Tay Bồng Tơ Óng Ánh Nữ Tính", "vay-babydoll-tay-bong-to-ong-anh", "vay",
                        "Tơ sống óng ánh", "Xòe chữ A (A-Line)",
                        "Size S: 43-49kg | Size M: 50-56kg | Size L: 57-63kg",
                        "Váy dáng chữ A nhẹ nhàng che khuyết điểm vòng 2, chất tơ mềm bắt sáng tự nhiên.",
                        410000, "/uploads/san-pham-mau/vay-trang-tweed.jpg",
                        List.of("/uploads/san-pham-mau/vay-hong-pastel.jpg", "/uploads/san-pham-mau/vay-den.jpg"),
                        List.of(
                                new BienTheMau("S", "#FFFFFF", "Trắng", 30),
                                new BienTheMau("M", "#F472B6", "Hồng Pastel", 35),
                                new BienTheMau("L", "#000000", "Đen", 25)
                        )),
                new SpMau("SP-NU-DAMMAXI-06", "Đầm Maxi Dáng Xòe Voan Hoa Chiffon 2 Lớp Duyên Dáng", "dam-maxi-dang-xoe-voan-hoa-chiffon", "dam",
                        "Voan hoa chiffon", "Xòe chữ A (A-Line)",
                        "Size S: 42-49kg | Size M: 50-56kg | Size L: 57-64kg",
                        "Đầm voan hoa 2 lớp thướt tha kèm lót lụa êm mát kín đáo, tôn nét dịu dàng.",
                        480000, "/uploads/san-pham-mau/dam-maxi-hong.jpg",
                        List.of("/uploads/san-pham-mau/dam-trang.jpg", "/uploads/san-pham-mau/dam-den.jpg"),
                        List.of(
                                new BienTheMau("S", "#F472B6", "Hồng Pastel", 30),
                                new BienTheMau("M", "#FFFFFF", "Trắng", 35),
                                new BienTheMau("L", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-NU-CHANVAY-05", "Chân Váy Chữ A Xếp Ly Kaki Hàn Quốc Tôn Dáng", "chan-vay-chu-a-xep-ly-kaki-nu", "chan-vay",
                        "Kaki cotton twill", "Xếp ly thanh lịch",
                        "Size S: Eo 64-67cm | Size M: 68-71cm | Size L: 72-76cm",
                        "Chân váy xếp ly cạp cao kèm quần bảo hộ kín đáo, giữ nếp ly sắc nét sau khi giặt.",
                        240000, "/uploads/san-pham-mau/chan-vay-xoe-den.jpg",
                        List.of("/uploads/san-pham-mau/chan-vay-lua-be.jpg", "/uploads/san-pham-mau/chan-vay-trang.jpg"),
                        List.of(
                                new BienTheMau("S", "#FFFFFF", "Trắng", 35),
                                new BienTheMau("M", "#D2B48C", "Be Vintage", 35),
                                new BienTheMau("M", "#000000", "Đen", 40)
                        )),
                new SpMau("SP-NU-AOKIEU-04", "Áo Kiểu Nữ Cổ Vuông Tay Phồng Lụa Satin Cao Cấp", "ao-kieu-nu-co-vuong-tay-phong", "ao-kieu",
                        "Lụa Satin cao cấp", "Regular Fit",
                        "Size S: 43-49kg | Size M: 50-56kg | Size L: 57-63kg",
                        "Áo kiểu nữ cổ vuông thanh lịch phối tay bồng tiểu thư, vải lụa mềm mượt sang trọng.",
                        260000, "/uploads/san-pham-mau/ao-kieu-no-co.jpg",
                        List.of("/uploads/san-pham-mau/ao-kieu-hoa-nhi.jpg", "/uploads/san-pham-mau/ao-kieu-hong.jpg"),
                        List.of(
                                new BienTheMau("S", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("M", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("M", "#F472B6", "Hồng Pastel", 40)
                        )),

                // 4. TRANG PHỤC KHÁC (do-bo, hoodie, sweater, do-the-thao)
                new SpMau("SP-DOBO-JOGGER-01", "Set Đồ Bộ Thể Thao Áo Khoác & Quần Jogger Nỉ Mềm", "set-do-bo-jogger-ni-mem", "do-bo",
                        "Nỉ da cá chân cua 380gsm", "Regular Fit",
                        "Size M: 54-63kg | Size L: 64-73kg | Size XL: 74-83kg",
                        "Set đồ bộ đồng màu tinh tế, quần jogger bo gấu gọn gàng mặc ở nhà hay dạo phố đều lịch sự.",
                        440000, "/uploads/san-pham-mau/do-bo-jogger.jpg",
                        List.of("/uploads/san-pham-mau/do-bo-den.jpg", "/uploads/san-pham-mau/do-bo-be.jpg"),
                        List.of(
                                new BienTheMau("M", "#64748B", "Xám Tiêu", 35),
                                new BienTheMau("L", "#000000", "Đen", 35),
                                new BienTheMau("XL", "#D2B48C", "Be Vintage", 25)
                        )),
                new SpMau("SP-DOBO-JUMPSUIT-02", "Đồ Bộ Jumpsuit Lửng Thanh Lịch Vải Đũi Mát Mẻ", "do-bo-jumpsuit-lung-vai-dui", "do-bo",
                        "Vải đũi tự nhiên", "Loose Fit",
                        "Size S: 44-50kg | Size M: 51-57kg | Size L: 58-64kg",
                        "Thiết kế đồ bộ liền thân kèm đai thắt eo tôn dáng, chất đũi nhẹ mát cho ngày nắng.",
                        380000, "/uploads/san-pham-mau/do-bo-jumpsuit.jpg",
                        List.of("/uploads/san-pham-mau/do-bo-be.jpg"),
                        List.of(
                                new BienTheMau("S", "#D2B48C", "Be Vintage", 30),
                                new BienTheMau("M", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-HOODIE-BOXY-02", "Áo Hoodie Zip Nỉ Chân Cua 380gsm Unisex Form Boxy", "ao-hoodie-zip-ni-chan-cua-380gsm", "hoodie",
                        "Nỉ da cá chân cua 380gsm", "Streetwear Boxy",
                        "Size M | Size L | Size XL",
                        "Hoodie dày dặn với mũ 2 lớp đứng form, khóa kéo mượt và bo tay co giãn giữ ấm tốt.",
                        429000, "/uploads/san-pham-mau/hoodie-xam-unisex.jpg",
                        List.of("/uploads/san-pham-mau/hoodie-den.jpg", "/uploads/san-pham-mau/hoodie-xanh-navy.jpg"),
                        List.of(
                                new BienTheMau("M", "#64748B", "Xám Tiêu", 35),
                                new BienTheMau("L", "#000000", "Đen", 40),
                                new BienTheMau("XL", "#1E3A8A", "Xanh Navy", 30),
                                new BienTheMau("L", "#FFFFFF", "Trắng", 25)
                        )),
                new SpMau("SP-SWEATER-LEN-02", "Áo Sweater Cổ Tròn Dệt Kim Phong Cách Hàn Quốc", "ao-sweater-co-tron-det-kim-han-quoc", "sweater",
                        "Len Cashmere cao cấp", "Oversize",
                        "Size M | Size L | Size XL",
                        "Sợi len pha cotton mềm mại không gây ngứa, dệt khít giữ ấm nhẹ nhàng cho thời tiết thu đông.",
                        365000, "/uploads/san-pham-mau/sweater-xanh-navy.jpg",
                        List.of("/uploads/san-pham-mau/sweater-be.jpg", "/uploads/san-pham-mau/sweater-den.jpg"),
                        List.of(
                                new BienTheMau("M", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("L", "#D2B48C", "Be Vintage", 35),
                                new BienTheMau("XL", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-THETHAO-DRYFIT-02", "Bộ Quần Áo Tập Gym & Chạy Bộ Dry-Fit Thoáng Khí", "bo-quan-ao-tap-gym-chay-bo-dryfit", "do-the-thao",
                        "Thun thể thao Spandex", "Athletic Slim",
                        "Size M | Size L | Size XL",
                        "Công nghệ dệt sợi rỗng thoát mồ hôi tức thì, co giãn 4 chiều theo từng nhịp vận động.",
                        349000, "/uploads/san-pham-mau/do-the-thao-den.jpg",
                        List.of("/uploads/san-pham-mau/do-the-thao-xanh-navy.jpg", "/uploads/san-pham-mau/do-the-thao-xam.jpg"),
                        List.of(
                                new BienTheMau("M", "#000000", "Đen", 40),
                                new BienTheMau("L", "#1E3A8A", "Xanh Navy", 35),
                                new BienTheMau("XL", "#64748B", "Xám Tiêu", 30)
                        )),

                // 5. TÚI VÀ VÍ (tui-deo-cheo, balo, vi, tui-xach)
                new SpMau("SP-TUI-DEOCHEO-02", "Túi Đeo Chéo Da PU Chống Xước Khóa Nam Châm Tiện Lợi", "tui-deo-cheo-da-pu-khoa-nam-cham", "tui-deo-cheo",
                        "Da bò hạt Epsom", "Túi bao tử (Chest Bag)",
                        "Kích thước 25cm x 16cm x 7cm (Đựng vừa iPad Mini, ví và điện thoại)",
                        "Thiết kế nhỏ gọn ôm người, nhiều ngăn zip bảo mật cho các chuyến đi chơi hàng ngày.",
                        340000, "/uploads/san-pham-mau/tui-deo-cheo-den.jpg",
                        List.of("/uploads/san-pham-mau/tui-deo-cheo-nau.jpg", "/uploads/san-pham-mau/tui-deo-cheo-xam.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 40),
                                new BienTheMau("Freesize", "#8B4513", "Nâu Da Bò", 35),
                                new BienTheMau("Freesize", "#64748B", "Xám Tiêu", 30)
                        )),
                new SpMau("SP-BALO-LAPTOP-12", "Balo Laptop Công Sở Kháng Nước Đa Năng Simplain 20L", "balo-laptop-cong-so-khang-nuoc-simplain", "balo",
                        "Vải Canvas chống nước", "Balo nắp cuộn (Roll-top)",
                        "Form chuẩn 20L: 43cm x 30cm x 14cm (Đựng laptop 15.6 inch)",
                        "Balo công sở vải Canvas phủ PU chống thấm nước, đệm lưng tổ ong thoáng khí thoát nhiệt.",
                        420000, "/uploads/san-pham-mau/balo-laptop-den.jpg",
                        List.of("/uploads/san-pham-mau/balo-xam.jpg", "/uploads/san-pham-mau/balo-xanh-navy.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 50),
                                new BienTheMau("Freesize", "#64748B", "Xám Tiêu", 40),
                                new BienTheMau("Freesize", "#1E3A8A", "Xanh Navy", 30)
                        )),
                new SpMau("SP-VI-DABO-13", "Ví Nam Da Bò Sáp Bifold Khâu Tay Thủ Công Cao Cấp", "vi-nam-da-bo-sap-bifold-khau-tay", "vi",
                        "Da bò sáp nguyên tấm", "Ví gập đôi Bifold",
                        "11.5cm x 9.5cm (2 ngăn tiền chính, 8 ngăn thẻ)",
                        "Ví da bò sáp nguyên tấm khâu thủ công tỉ mỉ, càng dùng bề mặt da càng bóng đẹp.",
                        290000, "/uploads/san-pham-mau/vi-da-nau.jpg",
                        List.of("/uploads/san-pham-mau/vi-da-gap-doi.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#8B4513", "Nâu Da Bò", 40),
                                new BienTheMau("Freesize", "#000000", "Đen", 40)
                        )),
                new SpMau("SP-TUI-XACH-11", "Túi Xách Da Bò Epsom Nữ Khóa Gập Thanh Lịch Simplain", "tui-xach-da-bo-epsom-nu-thanh-lich", "tui-xach",
                        "Da bò hạt Epsom", "Túi bao tử (Chest Bag)",
                        "24cm x 8cm x 16cm (Dây đeo điều chỉnh linh hoạt)",
                        "Túi xách da Epsom chống xước và kháng nước, khóa xoay mạ ánh kim sang trọng.",
                        520000, "/uploads/san-pham-mau/tui-xach-da-den.jpg",
                        List.of("/uploads/san-pham-mau/tui-xach-nau.jpg", "/uploads/san-pham-mau/tui-xach-be.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 30),
                                new BienTheMau("Freesize", "#8B4513", "Nâu Da Bò", 30),
                                new BienTheMau("Freesize", "#D2B48C", "Be Vintage", 25)
                        )),
                new SpMau("SP-TUI-XACH-TOTE-12", "Túi Xách Tote Công Sở Form Đứng Chứa Laptop 14 inch", "tui-xach-tote-cong-so-form-dung", "tui-xach",
                        "Da Mastrotto Ý", "Regular Fit",
                        "34cm x 12cm x 26cm (Có khóa kéo miệng túi bảo mật)",
                        "Túi tote thanh lịch đựng vừa laptop và tài liệu A4, đường may viền sơn tỉ mỉ chắc chắn.",
                        590000, "/uploads/san-pham-mau/tui-xach-nau.jpg",
                        List.of("/uploads/san-pham-mau/tui-xach-da-den.jpg", "/uploads/san-pham-mau/tui-xach-be.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#8B4513", "Nâu Da Bò", 25),
                                new BienTheMau("Freesize", "#000000", "Đen", 30)
                        )),

                // 6. TRANG SỨC (dong-ho, vong-tay, day-chuyen, nhan)
                new SpMau("SP-PK-DONGHO-14", "Đồng Hồ Nam Dây Thép Không Gỉ Mặt Kính Sapphire Simplain Classic", "dong-ho-nam-thep-khong-gi-mat-sapphire", "dong-ho",
                        "Thép không gỉ 316L", "Mặt tròn cổ điển",
                        "Mặt 40mm | Kính Sapphire chống xước | Chống nước 5ATM",
                        "Bộ máy Quartz Nhật chuẩn xác, vỏ và dây thép không gỉ 316L bền đẹp theo thời gian.",
                        890000, "/uploads/san-pham-mau/dong-ho-bac-classic.jpg",
                        List.of("/uploads/san-pham-mau/dong-ho-den.jpg", "/uploads/san-pham-mau/dong-ho-vang.jpg"),
                        List.of(
                                new BienTheMau("MAT-40MM", "#C0C0C0", "Bạc Sang Trọng", 30),
                                new BienTheMau("MAT-40MM", "#000000", "Đen", 25),
                                new BienTheMau("MAT-38MM", "#FFD700", "Vàng Ánh Kim", 20)
                        )),
                new SpMau("SP-DONGHO-MINIMAL-02", "Đồng Hồ Unisex Dây Kim Loại Lưới Siêu Mỏng Thanh Lịch", "dong-ho-unisex-day-luoi-sieu-mong", "dong-ho",
                        "Thép không gỉ 316L", "Mặt tròn cổ điển",
                        "Mặt 38mm | Độ dày 6.8mm | Khóa gài tự điều chỉnh",
                        "Thiết kế mặt tối giản thanh thoát với dây lưới ôm sát cổ tay, dễ phối đồ công sở.",
                        750000, "/uploads/san-pham-mau/dong-ho-vang.jpg",
                        List.of("/uploads/san-pham-mau/dong-ho-bac-classic.jpg"),
                        List.of(
                                new BienTheMau("MAT-38MM", "#FFD700", "Vàng Ánh Kim", 25),
                                new BienTheMau("MAT-38MM", "#C0C0C0", "Bạc Sang Trọng", 30)
                        )),
                new SpMau("SP-PK-TRANGSUC-18", "Vòng Tay Bạc Ý 925 Xi Bạch Kim Mắt Xích Cuban Nam Nữ", "vong-tay-bac-y-925-cuban-chain", "vong-tay",
                        "Bạc Ý 925 xi bạch kim", "Dây xích Cuban cá tính",
                        "Dài 18cm + 3cm mở rộng | Bản dày 5mm",
                        "Lắc tay bạc 92.5% phủ Rhodium sáng bóng chống ố xỉn và an toàn cho da nhạy cảm.",
                        390000, "/uploads/san-pham-mau/vong-tay-da-lap-lanh.jpg",
                        List.of("/uploads/san-pham-mau/vong-tay-vang-hong.jpg", "/uploads/san-pham-mau/vong-tay-bac.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#C0C0C0", "Bạc Sang Trọng", 40),
                                new BienTheMau("Freesize", "#FFD700", "Vàng Ánh Kim", 30)
                        )),
                new SpMau("SP-DAYCHUYEN-01", "Dây Chuyền Bạc 925 Mặt Đá Thiên Nhiên Tinh Tế", "day-chuyen-bac-925-mat-da-tinh-te", "day-chuyen",
                        "Bạc Ý 925 xi bạch kim", "Regular Fit",
                        "Chiều dài dây 45cm + 5cm tăng đơ điều chỉnh",
                        "Mặt đá cắt giác bắt sáng nhẹ nhàng trên nền dây bạc mảnh, tôn nét thanh lịch ở phần cổ.",
                        350000, "/uploads/san-pham-mau/day-chuyen-mat-da.jpg",
                        List.of("/uploads/san-pham-mau/day-chuyen-ngoc-trai.jpg", "/uploads/san-pham-mau/day-chuyen-vang.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#C0C0C0", "Bạc Sang Trọng", 35),
                                new BienTheMau("Freesize", "#FFFFFF", "Trắng", 30),
                                new BienTheMau("Freesize", "#FFD700", "Vàng Ánh Kim", 25)
                        )),
                new SpMau("SP-DAYCHUYEN-NGOC-02", "Dây Chuyền Ngọc Trai Nhân Tạo Phối Xích Vàng Cổ Điển", "day-chuyen-ngoc-trai-phoi-xich-vang", "day-chuyen",
                        "Bạc Ý 925 xi bạch kim", "Mặt tròn cổ điển",
                        "Chiều dài 42cm ôm nhẹ xương quai xanh",
                        "Sự kết hợp hài hòa giữa hạt ngọc trai sáng bóng và mắt xích mảnh mạ vàng ánh kim.",
                        380000, "/uploads/san-pham-mau/day-chuyen-ngoc-trai.jpg",
                        List.of("/uploads/san-pham-mau/day-chuyen-vang.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#FFFFFF", "Trắng", 30),
                                new BienTheMau("Freesize", "#FFD700", "Vàng Ánh Kim", 25)
                        )),
                new SpMau("SP-NHAN-BAC-01", "Nhẫn Bạc Ý 925 Đính Đá Zirconia Sáng Bóng", "nhan-bac-y-925-dinh-da-zirconia", "nhan",
                        "Bạc Ý 925 xi bạch kim", "Regular Fit",
                        "Ni 16 (Chu vi 5.1cm) | Ni 17 (5.4cm) | Ni 18 (5.7cm)",
                        "Nhẫn bạc chế tác thủ công đính đá Zirconia lấp lánh, giữ độ sáng bền bỉ.",
                        280000, "/uploads/san-pham-mau/nhan-bac-dinh-da.jpg",
                        List.of("/uploads/san-pham-mau/nhan-da-hong.jpg", "/uploads/san-pham-mau/nhan-vang.jpg"),
                        List.of(
                                new BienTheMau("NI-16", "#C0C0C0", "Bạc Sang Trọng", 30),
                                new BienTheMau("NI-17", "#F472B6", "Hồng Pastel", 30),
                                new BienTheMau("NI-18", "#FFD700", "Vàng Ánh Kim", 25)
                        )),
                new SpMau("SP-NHAN-TITAN-02", "Nhẫn Nam Nữ Titanium Mạ PVD Bản Trơn Tối Giản", "nhan-titanium-ma-pvd-ban-tron", "nhan",
                        "Titanium mạ PVD siêu bền", "Regular Fit",
                        "Ni 16 | Ni 17 | Ni 18",
                        "Thiết kế nhẫn cặp tối giản chống xước, không gỉ sét khi tiếp xúc nước hằng ngày.",
                        220000, "/uploads/san-pham-mau/nhan-vang.jpg",
                        List.of("/uploads/san-pham-mau/nhan-bac-dinh-da.jpg"),
                        List.of(
                                new BienTheMau("NI-17", "#FFD700", "Vàng Ánh Kim", 35),
                                new BienTheMau("NI-18", "#C0C0C0", "Bạc Sang Trọng", 35)
                        )),

                // 7. PHỤ KIỆN CÁ NHÂN (mu, that-lung, kinh-mat, khan-choang)
                new SpMau("SP-PK-MUNON-16", "Mũ Lưỡi Trai Classic Simplain Thêu Nổi 100% Cotton", "mu-luoi-trai-classic-simplain-cotton", "mu",
                        "Cotton Compact 100%", "Mũ lưỡi trai (Cap)",
                        "Freesize: Vòng đầu 55 - 60cm (Khóa điều chỉnh sau)",
                        "Nón lưỡi trai form 6 múi cứng cáp, thêu logo nổi 3D tinh xảo, thấm hút mồ hôi tốt.",
                        150000, "/uploads/san-pham-mau/mu-luoi-trai-trang.jpg",
                        List.of("/uploads/san-pham-mau/mu-den.jpg", "/uploads/san-pham-mau/mu-luoi-trai-xam.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 60),
                                new BienTheMau("Freesize", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("Freesize", "#D2B48C", "Be Vintage", 30),
                                new BienTheMau("Freesize", "#64748B", "Xám Tiêu", 35)
                        )),
                new SpMau("SP-PK-THAT-LUNG-17", "Thắt Lưng Nam Da Bò Sáp Khóa Kim Loại Tự Động Cao Cấp", "that-lung-nam-da-bo-khoa-tu-dong-cao-cap", "that-lung",
                        "Da bò sáp nguyên tấm", "Regular Fit",
                        "Bản rộng 3.5cm x Dài 120cm (Dễ điều chỉnh)",
                        "Dây nịt da bò 2 lớp dẻo dai nguyên tấm kết hợp khóa ray tự động hợp kim sang trọng.",
                        290000, "/uploads/san-pham-mau/that-lung-da-den.jpg",
                        List.of("/uploads/san-pham-mau/that-lung-nau.jpg"),
                        List.of(
                                new BienTheMau("DAI-120CM", "#000000", "Đen", 50),
                                new BienTheMau("DAI-120CM", "#8B4513", "Nâu Da Bò", 40)
                        )),
                new SpMau("SP-PK-KINHMAT-15", "Kính Mát Unisex Gọng Titanium Phân Cực Polarized Chống UV400", "kinh-mat-unisex-gong-titanium-polarized", "kinh-mat",
                        "Titanium mạ PVD siêu bền", "Mặt tròn cổ điển",
                        "Tròng 54mm | Cầu 18mm | Càng 142mm (Siêu nhẹ 18g)",
                        "Tròng phân cực Polarized chống tia UV400 và chống chói lóa, gọng Titanium đàn hồi nhẹ.",
                        350000, "/uploads/san-pham-mau/kinh-mat-wayfarer.jpg",
                        List.of("/uploads/san-pham-mau/kinh-mat-gong-tron.jpg", "/uploads/san-pham-mau/kinh-mat-bac.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 50),
                                new BienTheMau("Freesize", "#C0C0C0", "Bạc Sang Trọng", 30)
                        )),
                new SpMau("SP-KINH-TRON-02", "Kính Mát Gọng Tròn Vintage Tròng Chống Chói Ánh Sáng Xanh", "kinh-mat-gong-tron-vintage-uv400", "kinh-mat",
                        "Titanium mạ PVD siêu bền", "Mặt tròn cổ điển",
                        "Freesize: Phù hợp hầu hết khuôn mặt nam & nữ",
                        "Gọng tròn cổ điển thanh mảnh, đệm mũi êm ái đeo lâu không bị hằn.",
                        310000, "/uploads/san-pham-mau/kinh-mat-gong-tron.jpg",
                        List.of("/uploads/san-pham-mau/kinh-mat-bac.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#000000", "Đen", 35),
                                new BienTheMau("Freesize", "#C0C0C0", "Bạc Sang Trọng", 30)
                        )),
                new SpMau("SP-PK-KHANCHOANG-19", "Khăn Choàng Cổ Len Cashmere Giữ Ấm Mùa Đông Cao Cấp", "khan-choang-co-len-cashmere-cao-cap", "khan-choang",
                        "Len Cashmere cao cấp", "Regular Fit",
                        "Dài 200cm x Rộng 70cm (Khối lượng 260g)",
                        "Khăn dệt len Cashmere mềm mại như nhung không gây dặm ngứa, giữ nhiệt tối ưu mùa đông.",
                        310000, "/uploads/san-pham-mau/khan-choang-be.jpg",
                        List.of("/uploads/san-pham-mau/khan-choang-xam.jpg", "/uploads/san-pham-mau/khan-choang-nau.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#D2B48C", "Be Vintage", 35),
                                new BienTheMau("Freesize", "#64748B", "Xám Tiêu", 35),
                                new BienTheMau("Freesize", "#8B4513", "Nâu Da Bò", 25)
                        )),
                new SpMau("SP-KHANCHOANG-KE-02", "Khăn Choàng Dạ Bản Rộng Phối Tua Rua Cổ Điển", "khan-choang-da-ban-rong-tua-rua", "khan-choang",
                        "Len Cashmere cao cấp", "Oversize",
                        "Dài 190cm x Rộng 65cm",
                        "Phối đồ ấm áp cùng áo khoác dạ hoặc sweater, sắc màu trung tính sang trọng.",
                        280000, "/uploads/san-pham-mau/khan-choang-xam.jpg",
                        List.of("/uploads/san-pham-mau/khan-choang-be.jpg"),
                        List.of(
                                new BienTheMau("Freesize", "#64748B", "Xám Tiêu", 30),
                                new BienTheMau("Freesize", "#D2B48C", "Be Vintage", 30)
                        )),

                // 8. GIÀY DÉP (sneaker, sandal, dep, giay-da)
                new SpMau("SP-GIAY-SNEAKER-08", "Giày Sneaker Thể Thao Đệm Khí Êm Chân Simplain Runner", "giay-sneaker-the-thao-dem-khi-simplain", "sneaker",
                        "Vải Flyknit thoáng khí", "Low-Top cổ thấp",
                        "Size 39 | Size 40 | Size 41 | Size 42",
                        "Thân dệt Flyknit thoáng khí ôm chân, đế đệm trợ lực êm ái chống trơn trượt.",
                        590000, "/uploads/san-pham-mau/sneaker-trang-runner.jpg",
                        List.of("/uploads/san-pham-mau/sneaker-den.jpg", "/uploads/san-pham-mau/sneaker-xam.jpg"),
                        List.of(
                                new BienTheMau("40", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("41", "#FFFFFF", "Trắng", 50),
                                new BienTheMau("42", "#000000", "Đen", 40),
                                new BienTheMau("41", "#64748B", "Xám Tiêu", 30)
                        )),
                new SpMau("SP-GIAY-SANDAL-09", "Giày Sandal Nam Nữ Quai Dù Đế Bánh Mì Siêu Êm", "giay-sandal-nam-nu-quai-du-de-banh-mi", "sandal",
                        "Cao su lưu hóa chống trơn", "Low-Top cổ thấp",
                        "Size 38 | Size 39 | Size 40 | Size 41",
                        "Sandal quai hậu bản dù khóa dán linh hoạt, đế cao su non nhẹ êm và chống trượt đi mưa.",
                        320000, "/uploads/san-pham-mau/sandal-quai-du-den.jpg",
                        List.of("/uploads/san-pham-mau/sandal-be.jpg"),
                        List.of(
                                new BienTheMau("39", "#000000", "Đen", 30),
                                new BienTheMau("40", "#000000", "Đen", 40),
                                new BienTheMau("41", "#D2B48C", "Be Vintage", 30)
                        )),
                new SpMau("SP-SANDAL-DA-02", "Sandal Quai Chéo Da Mềm Thoáng Chân Mùa Hè", "sandal-quai-cheo-da-mem-mua-he", "sandal",
                        "Da Nappa cao cấp", "Loafer xỏ tiện lợi",
                        "Size 38 | Size 39 | Size 40 | Size 41",
                        "Quai da mềm không gây đau mu bàn chân, lót đế êm ái dễ đi lại cả ngày.",
                        360000, "/uploads/san-pham-mau/sandal-be.jpg",
                        List.of("/uploads/san-pham-mau/sandal-quai-du-den.jpg"),
                        List.of(
                                new BienTheMau("38", "#D2B48C", "Be Vintage", 25),
                                new BienTheMau("39", "#000000", "Đen", 30)
                        )),
                new SpMau("SP-GIAY-DEP-10", "Dép Quai Ngang Đúc Nguyên Khối Chống Trơn Trượt Simplain", "dep-quai-ngang-duc-nguyen-khoi", "dep",
                        "Cao su lưu hóa chống trơn", "Loafer xỏ tiện lợi",
                        "Size 39 | Size 40 | Size 41 | Size 42",
                        "Dép đúc nguyên khối siêu nhẹ chống nước 100%, đế rãnh ma sát chống trượt an toàn.",
                        150000, "/uploads/san-pham-mau/dep-quai-ngang-den.jpg",
                        List.of("/uploads/san-pham-mau/dep-trang.jpg", "/uploads/san-pham-mau/dep-be.jpg"),
                        List.of(
                                new BienTheMau("40", "#000000", "Đen", 50),
                                new BienTheMau("41", "#000000", "Đen", 50),
                                new BienTheMau("41", "#FFFFFF", "Trắng", 40),
                                new BienTheMau("40", "#D2B48C", "Be Vintage", 35)
                        )),
                new SpMau("SP-GIAYDA-LOAFER-02", "Giày Da Nam Loafer Xỏ Tiện Lợi Da Bò Ý Mềm Mại", "giay-da-nam-loafer-da-bo-y-mem-mai", "giay-da",
                        "Da Mastrotto Ý", "Loafer xỏ tiện lợi",
                        "Size 39 | Size 40 | Size 41 | Size 42",
                        "Giày mọi không dây sang trọng bằng da bò Ý nguyên tấm, đế phíp khâu tay chắc chắn.",
                        790000, "/uploads/san-pham-mau/giay-da-oxford-den.jpg",
                        List.of("/uploads/san-pham-mau/giay-da-nau.jpg"),
                        List.of(
                                new BienTheMau("40", "#000000", "Đen", 25),
                                new BienTheMau("41", "#8B4513", "Nâu Da Bò", 30),
                                new BienTheMau("42", "#000000", "Đen", 25)
                        ))
        );

        for (SpMau sp : listSp) {
            try {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [san_pham] WHERE [ma_san_pham] = ?", Integer.class, sp.maSp());

                Long spId;
                Long dmId = layIdDanhMucTheoSlug(sp.slugDm());
                if (dmId == null) {
                    log.warn("Chưa tìm thấy danh mục con có slug={}", sp.slugDm());
                    continue;
                }

                Long chatLieuId = layIdChatLieuTheoTen(sp.chatLieu());
                Long formDangId = layIdFormDangTheoTen(sp.formDang());
                String promoVideo = "/uploads/videos-quang-cao/promo-" + sp.slugDm() + ".webm";

                if (count != null && count > 0) {
                    spId = jdbcTemplate.queryForObject(
                            "SELECT TOP 1 [id] FROM [san_pham] WHERE [ma_san_pham] = ?", Long.class, sp.maSp());
                    if (spId != null) {
                        if (chatLieuId != null) {
                            jdbcTemplate.update(
                                    "UPDATE [san_pham] SET [ma_chat_lieu_id] = ? WHERE [id] = ? AND [ma_chat_lieu_id] IS NULL",
                                    chatLieuId, spId);
                        }
                        if (formDangId != null) {
                            jdbcTemplate.update(
                                    "UPDATE [san_pham] SET [ma_form_dang_id] = ? WHERE [id] = ? AND [ma_form_dang_id] IS NULL",
                                    formDangId, spId);
                        }
                    }
                } else {
                    jdbcTemplate.update(
                            "INSERT INTO [san_pham] ([ma_danh_muc_id], [ma_san_pham], [ten_san_pham], [duong_dan_slug], " +
                            "[ma_chat_lieu_id], [ma_form_dang_id], [chat_lieu], [form_dang], [huong_dan_chon_size], [mo_ta_chi_tiet], [gia_co_ban], [video_url], [noi_bat], [kich_hoat], [ngay_tao]) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 1, GETDATE())",
                            dmId, sp.maSp(), sp.tenSp(), sp.slug(), chatLieuId, formDangId, sp.chatLieu(), sp.formDang(),
                            sp.sizeHd(), sp.moTa(), sp.giaBan(), promoVideo);

                    spId = jdbcTemplate.queryForObject(
                            "SELECT TOP 1 [id] FROM [san_pham] WHERE [ma_san_pham] = ?", Long.class, sp.maSp());
                }

                if (spId == null) continue;

                // Ảnh đại diện chính sản phẩm
                Integer countImg = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_san_pham_id] = ? AND [ma_bien_the_id] IS NULL AND [la_anh_dai_dien] = 1",
                        Integer.class, spId);
                if (countImg == null || countImg == 0) {
                    jdbcTemplate.update(
                            "INSERT INTO [hinh_anh] ([ma_san_pham_id], [duong_dan_anh], [la_anh_dai_dien], [thu_tu]) VALUES (?, ?, 1, 1)",
                            spId, sp.imgUrl());
                }

                // Ảnh phụ sản phẩm (nếu chưa có ảnh phụ)
                if (sp.extraImgs() != null && !sp.extraImgs().isEmpty()) {
                    Integer countExtra = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_san_pham_id] = ? AND [ma_bien_the_id] IS NULL AND [la_anh_dai_dien] = 0",
                            Integer.class, spId);
                    if (countExtra == null || countExtra == 0) {
                        int order = 2;
                        for (String extraUrl : sp.extraImgs()) {
                            jdbcTemplate.update(
                                    "INSERT INTO [hinh_anh] ([ma_san_pham_id], [duong_dan_anh], [la_anh_dai_dien], [thu_tu]) VALUES (?, ?, 0, ?)",
                                    spId, extraUrl, order++);
                        }
                    }
                }

                // Chèn biến thể & ảnh biến thể đúng màu
                for (BienTheMau bt : sp.bienTheList()) {
                    Long mauId = layMotId(
                            "SELECT TOP 1 [id] FROM [mau_sac] WHERE [ma_mau] = ? OR [ten_mau] = ?", bt.mauHex(), bt.mauTen());
                    if (mauId == null) {
                        mauId = layMotId("SELECT TOP 1 [id] FROM [mau_sac] ORDER BY [id] ASC");
                    }
                    Long sizeId = layMotId(
                            "SELECT TOP 1 [id] FROM [kich_thuoc] WHERE [ma_kich_thuoc] = ?", bt.sizeCode());
                    if (sizeId == null) {
                        sizeId = layMotId("SELECT TOP 1 [id] FROM [kich_thuoc] ORDER BY [id] ASC");
                    }

                    String skuCode = sp.maSp() + "-" + bt.sizeCode() + "-" + vietTatMau(bt.mauTen());
                    Integer countSku = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM [bien_the_san_pham] WHERE [ma_sku] = ?", Integer.class, skuCode);

                    Long btId;
                    if (countSku == null || countSku == 0) {
                        String barcode = "BC-" + Math.abs(skuCode.hashCode() % 100000000);
                        long giaGoc = (long) (sp.giaBan() * 0.6);
                        jdbcTemplate.update(
                                "INSERT INTO [bien_the_san_pham] ([ma_san_pham_id], [ma_mau_sac_id], [ma_kich_thuoc_id], " +
                                "[ma_sku], [ma_vach_barcode], [so_luong], [gia_ban], [gia_goc], [kich_hoat]) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)",
                                spId, mauId, sizeId, skuCode, barcode, bt.soLuong(), sp.giaBan(), giaGoc);
                        btId = jdbcTemplate.queryForObject(
                                "SELECT TOP 1 [id] FROM [bien_the_san_pham] WHERE [ma_sku] = ?", Long.class, skuCode);
                    } else {
                        btId = jdbcTemplate.queryForObject(
                                "SELECT TOP 1 [id] FROM [bien_the_san_pham] WHERE [ma_sku] = ?", Long.class, skuCode);
                    }

                    if (btId != null) {
                        Integer countBtImg = jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_bien_the_id] = ?", Integer.class, btId);
                        if (countBtImg == null || countBtImg == 0) {
                            String anhMau = timAnhPhuHop(sp.slugDm(), bt.mauTen(), sp.imgUrl());
                            jdbcTemplate.update(
                                    "INSERT INTO [hinh_anh] ([ma_san_pham_id], [ma_bien_the_id], [duong_dan_anh], [la_anh_dai_dien], [thu_tu]) " +
                                    "VALUES (?, ?, ?, 1, 1)",
                                    spId, btId, anhMau);
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Lỗi khi tạo/cập nhật sản phẩm mẫu [{}]: {}", sp.maSp(), ex.getMessage());
            }
        }

        try {
            jdbcTemplate.update(
                    "UPDATE sp SET sp.[ma_chat_lieu_id] = cl.[id] " +
                    "FROM [san_pham] sp JOIN [chat_lieu] cl ON cl.[ten_chat_lieu] = sp.[chat_lieu] " +
                    "WHERE sp.[ma_chat_lieu_id] IS NULL");
            jdbcTemplate.update(
                    "UPDATE sp SET sp.[ma_form_dang_id] = fd.[id] " +
                    "FROM [san_pham] sp JOIN [form_dang] fd ON fd.[ten_form_dang] = sp.[form_dang] " +
                    "WHERE sp.[ma_form_dang_id] IS NULL");
        } catch (Exception ex) {
            log.warn("Không backfill được ma_chat_lieu_id/ma_form_dang_id: {}", ex.getMessage());
        }

        try {
            jdbcTemplate.update("UPDATE [san_pham] SET [huong_dan_chon_size] = N'Size tiêu chuẩn theo form dáng Châu Á (Xem chi tiết từng biến thể size)' WHERE [huong_dan_chon_size] IS NULL OR LTRIM(RTRIM([huong_dan_chon_size])) = ''");
        } catch (Exception ignored) {}
    }

    /**
     * Đồng bộ ảnh đại diện, ảnh biến thể theo đúng màu, bổ sung biến thể thiếu và gắn video quảng cáo MP4/WebM chuẩn
     * cho toàn bộ sản phẩm đang kích hoạt (khắc phục link 404, thumb/sku cũ hỏng, video bing.com/tiktok.com).
     */
    private void dongBoAnhVaVideoChoSanPhamHienTai() {
        List<Map<String, Object>> dsSp = jdbcTemplate.queryForList(
                "SELECT sp.[id], sp.[ma_san_pham], sp.[ten_san_pham], sp.[gia_co_ban], sp.[video_url], dm.[duong_dan_slug] AS dm_slug " +
                "FROM [san_pham] sp LEFT JOIN [danh_muc] dm ON dm.[id] = sp.[ma_danh_muc_id] " +
                "WHERE sp.[kich_hoat] = 1");

        for (Map<String, Object> spRow : dsSp) {
            Long spId = ((Number) spRow.get("id")).longValue();
            String maSp = (String) spRow.get("ma_san_pham");
            String tenSp = (String) spRow.get("ten_san_pham");
            String dmSlug = (String) spRow.get("dm_slug");
            // Bộ SP demo SP-TL-* đã đủ biến thể, ảnh đúng màu trong /images/san-pham-demo/ và không dùng video /uploads
            if (maSp != null && maSp.startsWith("SP-TL-")) continue;
            long giaBan = spRow.get("gia_co_ban") instanceof Number n ? Math.max(50000L, n.longValue()) : 299000L;

            String anhMacDinhSp = layAnhMacDinhTheoDanhMuc(dmSlug);
            String videoMacDinhSp = layVideoQuangCaoTheoDanhMuc(dmSlug);

            // 1. Bổ sung biến thể nếu sản phẩm đang bật mà chưa có biến thể nào
            Integer countBt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [bien_the_san_pham] WHERE [ma_san_pham_id] = ? AND [kich_hoat] = 1",
                    Integer.class, spId);
            if (countBt == null || countBt == 0) {
                taoBienTheMacDinhChoSanPham(spId, maSp, dmSlug, giaBan);
            }

            // 2. Sửa các bản ghi ảnh sản phẩm/biến thể trỏ file /uploads/... bị mất hoặc link lỗi
            List<Map<String, Object>> dsAnh = jdbcTemplate.queryForList(
                    "SELECT ha.[id], ha.[ma_bien_the_id], ha.[duong_dan_anh], ha.[la_anh_dai_dien], ms.[ten_mau] " +
                    "FROM [hinh_anh] ha " +
                    "LEFT JOIN [bien_the_san_pham] bt ON bt.[id] = ha.[ma_bien_the_id] " +
                    "LEFT JOIN [mau_sac] ms ON ms.[id] = bt.[ma_mau_sac_id] " +
                    "WHERE ha.[ma_san_pham_id] = ?",
                    spId);
            for (Map<String, Object> ha : dsAnh) {
                Long haId = ((Number) ha.get("id")).longValue();
                String duongDan = (String) ha.get("duong_dan_anh");
                String tenMau = (String) ha.get("ten_mau");
                if (!duongDanHopLeVaTonTai(duongDan)) {
                    String anhThayThe = timAnhPhuHop(dmSlug, tenMau, anhMacDinhSp);
                    jdbcTemplate.update("UPDATE [hinh_anh] SET [duong_dan_anh] = ? WHERE [id] = ?", anhThayThe, haId);
                }
            }

            // 3. Đảm bảo có ảnh đại diện cấp sản phẩm (ma_bien_the_id IS NULL AND la_anh_dai_dien = 1)
            Integer countCover = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_san_pham_id] = ? AND [ma_bien_the_id] IS NULL AND [la_anh_dai_dien] = 1",
                    Integer.class, spId);
            if (countCover == null || countCover == 0) {
                jdbcTemplate.update(
                        "INSERT INTO [hinh_anh] ([ma_san_pham_id], [duong_dan_anh], [la_anh_dai_dien], [thu_tu]) VALUES (?, ?, 1, 1)",
                        spId, anhMacDinhSp);
            }

            // 4. Đảm bảo MỌI biến thể đang bật đều có ảnh đúng màu sắc
            List<Map<String, Object>> btList = jdbcTemplate.queryForList(
                    "SELECT bt.[id], ms.[ten_mau] FROM [bien_the_san_pham] bt " +
                    "LEFT JOIN [mau_sac] ms ON ms.[id] = bt.[ma_mau_sac_id] " +
                    "WHERE bt.[ma_san_pham_id] = ? AND bt.[kich_hoat] = 1",
                    spId);
            for (Map<String, Object> btRow : btList) {
                Long btId = ((Number) btRow.get("id")).longValue();
                String tenMau = (String) btRow.get("ten_mau");
                Integer hasBtImg = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [hinh_anh] WHERE [ma_bien_the_id] = ?", Integer.class, btId);
                if (hasBtImg == null || hasBtImg == 0) {
                    String anhMau = timAnhPhuHop(dmSlug, tenMau, anhMacDinhSp);
                    jdbcTemplate.update(
                            "INSERT INTO [hinh_anh] ([ma_san_pham_id], [ma_bien_the_id], [duong_dan_anh], [la_anh_dai_dien], [thu_tu]) " +
                            "VALUES (?, ?, ?, 1, 1)",
                            spId, btId, anhMau);
                }
            }

            // 5. Đồng bộ Video quảng cáo trong [video_san_pham] và [san_pham].[video_url]
            List<Map<String, Object>> vidRows = jdbcTemplate.queryForList(
                    "SELECT [id], [video_url], [kich_hoat] FROM [video_san_pham] WHERE [ma_san_pham_id] = ?", spId);
            String tieuDeVideo = catChuoi("Video quảng cáo " + (tenSp != null ? tenSp : "Simplain"), 250);
            String moTaVideo = catChuoi("Trình diễn cận cảnh chất liệu, form dáng và biến thể màu sắc của " + (tenSp != null ? tenSp : "sản phẩm") + ".", 490);

            if (vidRows.isEmpty()) {
                jdbcTemplate.update(
                        "INSERT INTO [video_san_pham] ([ma_san_pham_id], [tieu_de], [video_url], [mo_ta], [kich_hoat], [ngay_tao]) " +
                        "VALUES (?, ?, ?, ?, 1, GETDATE())",
                        spId, tieuDeVideo, videoMacDinhSp, moTaVideo);
                jdbcTemplate.update("UPDATE [san_pham] SET [video_url] = ? WHERE [id] = ?", videoMacDinhSp, spId);
            } else {
                Map<String, Object> vid = vidRows.get(0);
                Long vidId = ((Number) vid.get("id")).longValue();
                String curUrl = (String) vid.get("video_url");
                boolean kichHoat = vid.get("kich_hoat") instanceof Boolean b ? b : (vid.get("kich_hoat") instanceof Number n && n.intValue() != 0);

                if (!videoUrlHopLe(curUrl)) {
                    jdbcTemplate.update(
                            "UPDATE [video_san_pham] SET [tieu_de] = ?, [video_url] = ?, [mo_ta] = ?, [kich_hoat] = 1, [ngay_cap_nhat] = GETDATE() WHERE [id] = ?",
                            tieuDeVideo, videoMacDinhSp, moTaVideo, vidId);
                    jdbcTemplate.update("UPDATE [san_pham] SET [video_url] = ? WHERE [id] = ?", videoMacDinhSp, spId);
                } else {
                    String expectedSpVideo = kichHoat ? curUrl : null;
                    String curSpVideo = (String) spRow.get("video_url");
                    if (!Objects.equals(expectedSpVideo, curSpVideo)) {
                        jdbcTemplate.update("UPDATE [san_pham] SET [video_url] = ? WHERE [id] = ?", expectedSpVideo, spId);
                    }
                }
            }
        }
    }

    private void taoBienTheMacDinhChoSanPham(Long spId, String maSp, String dmSlug, long giaBan) {
        String[] sizeCodes = ("quan-jean".equals(dmSlug) || "quan-kaki".equals(dmSlug) || "quan-tay".equals(dmSlug))
                ? new String[]{"29", "30", "31"}
                : new String[]{"M", "L"};
        String[][] mauPairs = {{"#1E3A8A", "Xanh Navy"}, {"#000000", "Đen"}};
        String baseCode = (maSp != null && !maSp.isBlank()) ? maSp : ("SP-" + spId);
        for (String[] mau : mauPairs) {
            Long mauId = layMotId(
                    "SELECT TOP 1 [id] FROM [mau_sac] WHERE [ma_mau] = ? OR [ten_mau] = ?", mau[0], mau[1]);
            for (String sCode : sizeCodes) {
                Long sizeId = layMotId(
                        "SELECT TOP 1 [id] FROM [kich_thuoc] WHERE [ma_kich_thuoc] = ?", sCode);
                if (mauId == null || sizeId == null) continue;
                String sku = baseCode + "-" + sCode + "-" + vietTatMau(mau[1]);
                Integer exists = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [bien_the_san_pham] WHERE [ma_sku] = ?", Integer.class, sku);
                if (exists == null || exists == 0) {
                    jdbcTemplate.update(
                            "INSERT INTO [bien_the_san_pham] ([ma_san_pham_id], [ma_mau_sac_id], [ma_kich_thuoc_id], " +
                            "[ma_sku], [ma_vach_barcode], [so_luong], [gia_ban], [gia_goc], [kich_hoat]) " +
                            "VALUES (?, ?, ?, ?, ?, 25, ?, ?, 1)",
                            spId, mauId, sizeId, sku, "BC-" + Math.abs(sku.hashCode() % 100000000), giaBan, (long) (giaBan * 0.6));
                }
            }
        }
    }

    private boolean duongDanHopLeVaTonTai(String url) {
        if (url == null || url.isBlank()) return false;
        String u = url.trim();
        if (u.startsWith("/uploads/")) {
            Path p = Paths.get("uploads", u.substring("/uploads/".length()));
            try {
                return Files.exists(p) && Files.isRegularFile(p) && Files.size(p) > 1000;
            } catch (Exception e) {
                return false;
            }
        }
        if (u.startsWith("/images/")) {
            // Ảnh tĩnh đóng gói trong classpath (src/main/resources/static/images/...), ví dụ /images/san-pham-demo/*.webp
            try {
                ClassPathResource res = new ClassPathResource("static" + u);
                if (res.exists()) return true;
            } catch (Exception ignored) {
            }
            return Files.isRegularFile(Paths.get("src", "main", "resources", "static", u.substring(1)));
        }
        return u.startsWith("http://") || u.startsWith("https://");
    }

    private boolean videoUrlHopLe(String url) {
        if (url == null || url.isBlank()) return false;
        String lower = url.trim().toLowerCase(Locale.ROOT);
        if (lower.contains("bing.com/videos") || lower.contains("tiktok.com")) {
            return false;
        }
        if (url.trim().startsWith("/uploads/")) {
            Path p = Paths.get("uploads", url.trim().substring("/uploads/".length()));
            try {
                return Files.exists(p) && Files.isRegularFile(p) && Files.size(p) > 5000;
            } catch (Exception e) {
                return false;
            }
        }
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private String layAnhMacDinhTheoDanhMuc(String dmSlug) {
        if (dmSlug != null && MAP_ANH_MAC_DINH.containsKey(dmSlug)) {
            return MAP_ANH_MAC_DINH.get(dmSlug);
        }
        return "/uploads/san-pham-mau/ao-polo-trang-pique.jpg";
    }

    private String layVideoQuangCaoTheoDanhMuc(String dmSlug) {
        String slug = (dmSlug != null && !dmSlug.isBlank()) ? dmSlug.trim() : "ao-polo";
        String candidate = "/uploads/videos-quang-cao/promo-" + slug + ".webm";
        Path p = Paths.get("uploads", "videos-quang-cao", "promo-" + slug + ".webm");
        if (Files.exists(p)) {
            return candidate;
        }
        return "/uploads/videos-quang-cao/promo-ao-polo.webm";
    }

    private String timAnhPhuHop(String dmSlug, String tenMau, String fallback) {
        if (dmSlug != null && tenMau != null) {
            Map<String, String> byColor = MAP_ANH_DANH_MUC_MAU.get(dmSlug);
            if (byColor != null) {
                String key = chuanHoaKeyMau(tenMau);
                if (byColor.containsKey(key)) {
                    return byColor.get(key);
                }
            }
        }
        return fallback != null ? fallback : layAnhMacDinhTheoDanhMuc(dmSlug);
    }

    private static String chuanHoaKeyMau(String tenMau) {
        if (tenMau == null) return "den";
        String s = tenMau.toLowerCase(Locale.ROOT);
        if (s.contains("trắng") || s.contains("trang")) return "trang";
        if (s.contains("navy") || s.contains("xanh đậm") || s.contains("xanh duong") || s.contains("xanh biển")) return "xanh-navy";
        if (s.contains("rêu") || s.contains("reu") || s.contains("xanh lá") || s.contains("bạc hà")) return "xanh-reu";
        if (s.contains("xám") || s.contains("xam") || s.contains("ghi")) return "xam";
        if (s.contains("nâu") || s.contains("nau")) return "nau";
        if (s.contains("be") || s.contains("kem")) return "be";
        if (s.contains("hồng") || s.contains("hong") || s.contains("pastel")) return "hong";
        if (s.contains("bạc") || s.contains("bac")) return "bac";
        if (s.contains("vàng") || s.contains("vang")) return "vang";
        if (s.contains("đỏ") || s.contains("do") || s.contains("cam")) return "do";
        return "den";
    }

    private static String vietTatMau(String mauTen) {
        if (mauTen == null) return "VAR";
        return switch (chuanHoaKeyMau(mauTen)) {
            case "den" -> "BLK";
            case "trang" -> "WHT";
            case "xanh-navy" -> "NVY";
            case "xanh-reu" -> "GRN";
            case "xam" -> "GRY";
            case "nau" -> "BRN";
            case "be" -> "BEG";
            case "hong" -> "PNK";
            case "bac" -> "SLV";
            case "vang" -> "GLD";
            case "do" -> "RED";
            default -> "VAR";
        };
    }

    private static String catChuoi(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }

    private static Map<String, String> taoMapAnhMacDinh() {
        Map<String, String> m = new HashMap<>();
        m.put("ao-thun", "/uploads/san-pham-mau/ao-thun-nam-trang-cotton.jpg");
        m.put("ao-polo", "/uploads/san-pham-mau/ao-polo-trang-pique.jpg");
        m.put("ao-so-mi", "/uploads/san-pham-mau/ao-so-mi-oxford.jpg");
        m.put("ao-khoac", "/uploads/san-pham-mau/ao-khoac-bomber.jpg");
        m.put("quan-jean", "/uploads/san-pham-mau/quan-jean-slim.jpg");
        m.put("quan-kaki", "/uploads/san-pham-mau/quan-kaki-be.jpg");
        m.put("quan-tay", "/uploads/san-pham-mau/quan-tay-xanh-dam.jpg");
        m.put("quan-short", "/uploads/san-pham-mau/quan-short-jean.jpg");
        m.put("vay", "/uploads/san-pham-mau/vay-trang-tweed.jpg");
        m.put("dam", "/uploads/san-pham-mau/dam-maxi-hong.jpg");
        m.put("chan-vay", "/uploads/san-pham-mau/chan-vay-xoe-den.jpg");
        m.put("ao-kieu", "/uploads/san-pham-mau/ao-kieu-no-co.jpg");
        m.put("do-bo", "/uploads/san-pham-mau/do-bo-jogger.jpg");
        m.put("hoodie", "/uploads/san-pham-mau/hoodie-xam-unisex.jpg");
        m.put("sweater", "/uploads/san-pham-mau/sweater-xanh-navy.jpg");
        m.put("do-the-thao", "/uploads/san-pham-mau/do-the-thao-den.jpg");
        m.put("tui-deo-cheo", "/uploads/san-pham-mau/tui-deo-cheo-den.jpg");
        m.put("balo", "/uploads/san-pham-mau/balo-laptop-den.jpg");
        m.put("vi", "/uploads/san-pham-mau/vi-da-nau.jpg");
        m.put("tui-xach", "/uploads/san-pham-mau/tui-xach-da-den.jpg");
        m.put("dong-ho", "/uploads/san-pham-mau/dong-ho-bac-classic.jpg");
        m.put("vong-tay", "/uploads/san-pham-mau/vong-tay-da-lap-lanh.jpg");
        m.put("day-chuyen", "/uploads/san-pham-mau/day-chuyen-mat-da.jpg");
        m.put("nhan", "/uploads/san-pham-mau/nhan-bac-dinh-da.jpg");
        m.put("mu", "/uploads/san-pham-mau/mu-luoi-trai-trang.jpg");
        m.put("that-lung", "/uploads/san-pham-mau/that-lung-da-den.jpg");
        m.put("kinh-mat", "/uploads/san-pham-mau/kinh-mat-wayfarer.jpg");
        m.put("khan-choang", "/uploads/san-pham-mau/khan-choang-be.jpg");
        m.put("sneaker", "/uploads/san-pham-mau/sneaker-trang-runner.jpg");
        m.put("sandal", "/uploads/san-pham-mau/sandal-quai-du-den.jpg");
        m.put("dep", "/uploads/san-pham-mau/dep-quai-ngang-den.jpg");
        m.put("giay-da", "/uploads/san-pham-mau/giay-da-oxford-den.jpg");
        return m;
    }

    private static Map<String, Map<String, String>> taoMapAnhDanhMucMau() {
        Map<String, Map<String, String>> map = new HashMap<>();
        map.put("ao-thun", Map.of(
                "den", "/uploads/san-pham-mau/ao-thun-den-basic.jpg",
                "trang", "/uploads/san-pham-mau/ao-thun-nam-trang-cotton.jpg",
                "xam", "/uploads/san-pham-mau/ao-thun-xam-tieu.jpg",
                "xanh-reu", "/uploads/san-pham-mau/ao-thun-xanh-reu.jpg",
                "xanh-navy", "/uploads/san-pham-mau/ao-thun-xanh-navy.jpg"
        ));
        map.put("ao-polo", Map.of(
                "den", "/uploads/san-pham-mau/ao-polo-den-pique.jpg",
                "trang", "/uploads/san-pham-mau/ao-polo-trang-pique.jpg",
                "xanh-navy", "/uploads/san-pham-mau/ao-polo-xanh-navy.jpg",
                "xanh-reu", "/uploads/san-pham-mau/ao-polo-xanh-la.jpg",
                "xam", "/uploads/san-pham-mau/ao-polo-pique-nhieu-mau.jpg",
                "do", "/uploads/san-pham-mau/ao-polo-do-do.jpg"
        ));
        map.put("ao-so-mi", Map.of(
                "trang", "/uploads/san-pham-mau/ao-so-mi-oxford.jpg",
                "xanh-navy", "/uploads/san-pham-mau/ao-so-mi-cong-so-xanh.jpg",
                "den", "/uploads/san-pham-mau/ao-so-mi-den.jpg"
        ));
        map.put("ao-khoac", Map.of(
                "den", "/uploads/san-pham-mau/ao-khoac-bomber.jpg",
                "trang", "/uploads/san-pham-mau/ao-khoac-long-trang.jpg",
                "xam", "/uploads/san-pham-mau/ao-khoac-xam.jpg",
                "xanh-navy", "/uploads/san-pham-mau/ao-khoac-xanh-navy.jpg"
        ));
        map.put("quan-jean", Map.of(
                "xanh-navy", "/uploads/san-pham-mau/quan-jean-slim.jpg",
                "den", "/uploads/san-pham-mau/quan-jean-den.jpg"
        ));
        map.put("quan-kaki", Map.of(
                "be", "/uploads/san-pham-mau/quan-kaki-be.jpg",
                "den", "/uploads/san-pham-mau/quan-kaki-den-slim.jpg",
                "xanh-reu", "/uploads/san-pham-mau/quan-kaki-xanh-reu.jpg"
        ));
        map.put("quan-tay", Map.of(
                "xanh-navy", "/uploads/san-pham-mau/quan-tay-xanh-dam.jpg",
                "den", "/uploads/san-pham-mau/quan-tay-den.jpg",
                "xam", "/uploads/san-pham-mau/quan-tay-ke-caro.jpg",
                "be", "/uploads/san-pham-mau/quan-tay-be.jpg"
        ));
        map.put("quan-short", Map.of(
                "xanh-navy", "/uploads/san-pham-mau/quan-short-jean.jpg",
                "den", "/uploads/san-pham-mau/quan-short-den.jpg",
                "be", "/uploads/san-pham-mau/quan-short-be.jpg",
                "do", "/uploads/san-pham-mau/quan-short-kaki-do.jpg"
        ));
        map.put("vay", Map.of(
                "trang", "/uploads/san-pham-mau/vay-trang-tweed.jpg",
                "hong", "/uploads/san-pham-mau/vay-hong-pastel.jpg",
                "den", "/uploads/san-pham-mau/vay-den.jpg"
        ));
        map.put("dam", Map.of(
                "hong", "/uploads/san-pham-mau/dam-maxi-hong.jpg",
                "trang", "/uploads/san-pham-mau/dam-trang.jpg",
                "den", "/uploads/san-pham-mau/dam-den.jpg"
        ));
        map.put("chan-vay", Map.of(
                "den", "/uploads/san-pham-mau/chan-vay-xoe-den.jpg",
                "be", "/uploads/san-pham-mau/chan-vay-lua-be.jpg",
                "trang", "/uploads/san-pham-mau/chan-vay-trang.jpg"
        ));
        map.put("ao-kieu", Map.of(
                "trang", "/uploads/san-pham-mau/ao-kieu-no-co.jpg",
                "hong", "/uploads/san-pham-mau/ao-kieu-hong.jpg"
        ));
        map.put("do-bo", Map.of(
                "xam", "/uploads/san-pham-mau/do-bo-jogger.jpg",
                "den", "/uploads/san-pham-mau/do-bo-den.jpg",
                "be", "/uploads/san-pham-mau/do-bo-be.jpg"
        ));
        map.put("hoodie", Map.of(
                "xam", "/uploads/san-pham-mau/hoodie-xam-unisex.jpg",
                "den", "/uploads/san-pham-mau/hoodie-den.jpg",
                "trang", "/uploads/san-pham-mau/hoodie-trang.jpg",
                "xanh-navy", "/uploads/san-pham-mau/hoodie-xanh-navy.jpg"
        ));
        map.put("sweater", Map.of(
                "xanh-navy", "/uploads/san-pham-mau/sweater-xanh-navy.jpg",
                "be", "/uploads/san-pham-mau/sweater-be.jpg",
                "den", "/uploads/san-pham-mau/sweater-den.jpg",
                "xam", "/uploads/san-pham-mau/sweater-xam.jpg"
        ));
        map.put("do-the-thao", Map.of(
                "den", "/uploads/san-pham-mau/do-the-thao-den.jpg",
                "xanh-navy", "/uploads/san-pham-mau/do-the-thao-xanh-navy.jpg",
                "xam", "/uploads/san-pham-mau/do-the-thao-xam.jpg",
                "trang", "/uploads/san-pham-mau/tat-the-thao-trang.jpg"
        ));
        map.put("tui-deo-cheo", Map.of(
                "den", "/uploads/san-pham-mau/tui-deo-cheo-den.jpg",
                "nau", "/uploads/san-pham-mau/tui-deo-cheo-nau.jpg",
                "xam", "/uploads/san-pham-mau/tui-deo-cheo-xam.jpg"
        ));
        map.put("balo", Map.of(
                "den", "/uploads/san-pham-mau/balo-laptop-den.jpg",
                "xam", "/uploads/san-pham-mau/balo-xam.jpg",
                "xanh-navy", "/uploads/san-pham-mau/balo-xanh-navy.jpg"
        ));
        map.put("vi", Map.of(
                "nau", "/uploads/san-pham-mau/vi-da-nau.jpg",
                "den", "/uploads/san-pham-mau/vi-da-gap-doi.jpg"
        ));
        map.put("tui-xach", Map.of(
                "den", "/uploads/san-pham-mau/tui-xach-da-den.jpg",
                "nau", "/uploads/san-pham-mau/tui-xach-nau.jpg",
                "be", "/uploads/san-pham-mau/tui-xach-be.jpg"
        ));
        map.put("dong-ho", Map.of(
                "bac", "/uploads/san-pham-mau/dong-ho-bac-classic.jpg",
                "den", "/uploads/san-pham-mau/dong-ho-den.jpg",
                "vang", "/uploads/san-pham-mau/dong-ho-vang.jpg"
        ));
        map.put("vong-tay", Map.of(
                "bac", "/uploads/san-pham-mau/vong-tay-bac.jpg",
                "vang", "/uploads/san-pham-mau/vong-tay-vang-hong.jpg",
                "hong", "/uploads/san-pham-mau/vong-tay-da-lap-lanh.jpg"
        ));
        map.put("day-chuyen", Map.of(
                "bac", "/uploads/san-pham-mau/day-chuyen-mat-da.jpg",
                "trang", "/uploads/san-pham-mau/day-chuyen-ngoc-trai.jpg",
                "vang", "/uploads/san-pham-mau/day-chuyen-vang.jpg"
        ));
        map.put("nhan", Map.of(
                "bac", "/uploads/san-pham-mau/nhan-bac-dinh-da.jpg",
                "hong", "/uploads/san-pham-mau/nhan-da-hong.jpg",
                "vang", "/uploads/san-pham-mau/nhan-vang.jpg"
        ));
        map.put("mu", Map.of(
                "trang", "/uploads/san-pham-mau/mu-luoi-trai-trang.jpg",
                "xam", "/uploads/san-pham-mau/mu-luoi-trai-xam.jpg",
                "den", "/uploads/san-pham-mau/mu-den.jpg",
                "be", "/uploads/san-pham-mau/mu-be.jpg"
        ));
        map.put("that-lung", Map.of(
                "den", "/uploads/san-pham-mau/that-lung-da-den.jpg",
                "nau", "/uploads/san-pham-mau/that-lung-nau.jpg"
        ));
        map.put("kinh-mat", Map.of(
                "den", "/uploads/san-pham-mau/kinh-mat-wayfarer.jpg",
                "bac", "/uploads/san-pham-mau/kinh-mat-bac.jpg"
        ));
        map.put("khan-choang", Map.of(
                "be", "/uploads/san-pham-mau/khan-choang-be.jpg",
                "xam", "/uploads/san-pham-mau/khan-choang-xam.jpg",
                "nau", "/uploads/san-pham-mau/khan-choang-nau.jpg"
        ));
        map.put("sneaker", Map.of(
                "trang", "/uploads/san-pham-mau/sneaker-trang-runner.jpg",
                "den", "/uploads/san-pham-mau/sneaker-den.jpg",
                "xam", "/uploads/san-pham-mau/sneaker-xam.jpg"
        ));
        map.put("sandal", Map.of(
                "den", "/uploads/san-pham-mau/sandal-quai-du-den.jpg",
                "be", "/uploads/san-pham-mau/sandal-be.jpg"
        ));
        map.put("dep", Map.of(
                "den", "/uploads/san-pham-mau/dep-quai-ngang-den.jpg",
                "trang", "/uploads/san-pham-mau/dep-trang.jpg",
                "be", "/uploads/san-pham-mau/dep-be.jpg"
        ));
        map.put("giay-da", Map.of(
                "den", "/uploads/san-pham-mau/giay-da-oxford-den.jpg",
                "nau", "/uploads/san-pham-mau/giay-da-nau.jpg"
        ));
        return map;
    }
}
