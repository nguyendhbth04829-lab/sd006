package vn.fpoly.simplain.chatbot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử đơn vị hành vi RAG/lọc dữ liệu của ChatbotGroundingService cho các ca ranh giới:
 * chào hỏi không nhầm "áo", lọc giới tính Nam/Nữ, cảnh báo khi thiếu màu Đỏ, size số 28-44,
 * so sánh 2 sản phẩm không lẫn danh mục khác, và parse giá thập phân 1.5tr.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Kiểm thử độ chính xác lọc sản phẩm & ngữ cảnh Chatbot")
class ChatbotGroundingServiceTest {

    @Mock private SanPhamRepository sanPhamRepository;
    @Mock private SanPhamService sanPhamService;
    @Mock private DanhMucRepository danhMucRepository;
    @Mock private FlashSaleService flashSaleService;
    @Mock private GoiComboService goiComboService;
    @Mock private MaGiamGiaRepository maGiamGiaRepository;
    @Mock private PhiVanChuyenService phiVanChuyenService;
    @Mock private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Mock private HangThanhVienRepository hangThanhVienRepository;
    @Mock private LoyaltyHoiVienService loyaltyHoiVienService;
    @Mock private DonHangRepository donHangRepository;
    @Mock private DonHangService donHangService;

    private ChatbotGroundingService groundingService;
    private List<DanhMuc> categories;
    private List<SanPham> catalogProducts;

    @BeforeEach
    void setUp() {
        groundingService = new ChatbotGroundingService(
                sanPhamRepository, sanPhamService, danhMucRepository,
                flashSaleService, goiComboService, maGiamGiaRepository,
                phiVanChuyenService, phuongThucThanhToanRepository,
                hangThanhVienRepository, loyaltyHoiVienService,
                donHangRepository, donHangService
        );

        DanhMuc dmAo = DanhMuc.builder().id(1L).tenDanhMuc("Áo").duongDanSlug("ao").kichHoat(true).build();
        DanhMuc dmAoThun = DanhMuc.builder().id(2L).maDanhMucCha(1L).tenDanhMuc("Áo thun").duongDanSlug("ao-thun").kichHoat(true).build();
        DanhMuc dmAoKhoac = DanhMuc.builder().id(3L).maDanhMucCha(1L).tenDanhMuc("Áo khoác").duongDanSlug("ao-khoac").kichHoat(true).build();
        DanhMuc dmQuan = DanhMuc.builder().id(4L).tenDanhMuc("Quần").duongDanSlug("quan").kichHoat(true).build();
        DanhMuc dmQuanJean = DanhMuc.builder().id(5L).maDanhMucCha(4L).tenDanhMuc("Quần jean").duongDanSlug("quan-jean").kichHoat(true).build();
        DanhMuc dmNu = DanhMuc.builder().id(6L).tenDanhMuc("Trang phục nữ").duongDanSlug("trang-phuc-nu").kichHoat(true).build();
        DanhMuc dmChanVay = DanhMuc.builder().id(7L).maDanhMucCha(6L).tenDanhMuc("Chân váy").duongDanSlug("chan-vay").kichHoat(true).build();
        DanhMuc dmGiay = DanhMuc.builder().id(8L).tenDanhMuc("Giày dép").duongDanSlug("giay-dep").kichHoat(true).build();
        DanhMuc dmSneaker = DanhMuc.builder().id(9L).maDanhMucCha(8L).tenDanhMuc("Sneaker").duongDanSlug("sneaker").kichHoat(true).build();

        categories = List.of(dmAo, dmAoThun, dmAoKhoac, dmQuan, dmQuanJean, dmNu, dmChanVay, dmGiay, dmSneaker);

        SanPham aoThunNam = buildProduct(101L, 2L, "Áo thun", "Áo thun dài tay nam cổ tròn giữ form", "ao-thun-nam", "NAM", "250000",
                List.of(variant(1L, "Trắng", "M", 15), variant(2L, "Xanh Navy", "L", 10)));
        SanPham quanJeanNam = buildProduct(102L, 5L, "Quần jean", "Quần jean nam slimfit", "quan-jean-nam", "NAM", "490000",
                List.of(variant(3L, "Xanh Đậm", "30", 12)));
        SanPham quanJeanNu = buildProduct(103L, 5L, "Quần jean", "Quần Jeans nữ ôm sát", "quan-jeans-nu", "NU", "460000",
                List.of(variant(4L, "Xanh", "30", 20)));
        SanPham botCaoGot = buildProduct(104L, 8L, "Giày dép", "Bốt cao gót 5,5cm", "bot-cao-got", "NU", "620000",
                List.of(variant(5L, "Đen", "41", 8)));
        SanPham sneaker = buildProduct(105L, 9L, "Sneaker", "Giày Sneaker cổ thấp", "giay-sneaker", "UNISEX", "790000",
                List.of(variant(6L, "Trắng", "41", 9)));
        SanPham aoKhoacDaiHan = buildProduct(106L, 3L, "Áo khoác", "Áo khoác đại hàn chống gió", "ao-khoac-dai-han", "UNISEX", "1200000",
                List.of(variant(7L, "Đen", "L", 6)));
        SanPham aoKhoacLongCuu = buildProduct(107L, 3L, "Áo khoác", "Áo khoác lông cừu ấm áp", "ao-khoac-long-cuu", "UNISEX", "890000",
                List.of(variant(8L, "Be", "L", 7)));
        SanPham chanVay = buildProduct(108L, 7L, "Chân váy", "Chân váy xếp ly dáng dài", "chan-vay-xep-ly", "NU", "350000",
                List.of(variant(9L, "Đen", "M", 10)));

        catalogProducts = List.of(aoThunNam, quanJeanNam, quanJeanNu, botCaoGot, sneaker, aoKhoacDaiHan, aoKhoacLongCuu, chanVay);
    }

    private void stubCatalog() {
        when(danhMucRepository.findAll()).thenReturn(categories);
        when(flashSaleService.layMapFlashSaleHienTaiTheoBienTheId()).thenReturn(Map.of());
        when(sanPhamRepository.timSanPhamTrangChuConHang(any(Pageable.class)))
                .thenReturn(new PageImpl<>(catalogProducts));
    }

    @Test
    @DisplayName("\"Xin chào\" nhận đúng intent GREETING và không gọi DB tải danh sách sản phẩm")
    void xinChao_KhongNhanNhamProductSearch() {
        ChatbotChatRequest req = ChatbotChatRequest.builder().message("Xin chào").build();
        ChatbotGroundingResult res = groundingService.buildContext(req, null);

        assertEquals(ChatbotIntent.GREETING, res.getIntent());
        assertTrue(res.getProducts().isEmpty());
        verifyNoInteractions(sanPhamRepository);
    }

    @Test
    @DisplayName("\"Tìm áo thun nam màu đỏ\": giữ từ khóa nam/đỏ, cảnh báo thiếu màu đỏ và cấp đủ màu còn hàng vào prompt")
    void timAoThunNamMauDo_CanhBaoThieuMauDoVaNganBiaMau() {
        stubCatalog();
        ChatbotChatRequest req = ChatbotChatRequest.builder().message("Tìm áo thun nam màu đỏ").build();
        ChatbotGroundingResult res = groundingService.buildContext(req, null);

        assertEquals(ChatbotIntent.PRODUCT_SEARCH, res.getIntent());
        assertEquals(1, res.getProducts().size());
        assertEquals(101L, res.getProducts().get(0).getId());
        assertTrue(res.getGroundedFacts().contains("LƯU Ý MÀU SẮC QUAN TRỌNG"));
        assertTrue(res.getGroundedFacts().contains("Trắng, Xanh Navy"));
        assertTrue(res.getGroundedFacts().contains("M, L"));
    }

    @Test
    @DisplayName("\"Tìm quần jean nam size 30\": hỗ trợ size số 30 và loại trừ Quần Jeans nữ")
    void timQuanJeanNamSize30_LoaiTruDoNu() {
        stubCatalog();
        ChatbotChatRequest req = ChatbotChatRequest.builder().message("Tìm quần jean nam size 30").build();
        ChatbotGroundingResult res = groundingService.buildContext(req, null);

        assertEquals(1, res.getProducts().size());
        assertEquals(102L, res.getProducts().get(0).getId());
        assertTrue(res.getProducts().get(0).getAvailableSizes().contains("30"));
    }

    @Test
    @DisplayName("\"Giày sneaker size 41\": trả đúng Sneaker, không lẫn Bốt cao gót nữ")
    void timGiaySneakerSize41_KhongLanBotCaoGot() {
        stubCatalog();
        ChatbotChatRequest req = ChatbotChatRequest.builder().message("Giày sneaker size 41").build();
        ChatbotGroundingResult res = groundingService.buildContext(req, null);

        assertEquals(1, res.getProducts().size());
        assertEquals(105L, res.getProducts().get(0).getId());
    }

    @Test
    @DisplayName("\"So sánh áo khoác đại hàn và áo khoác lông cừu\": chỉ trả 2 áo khoác, không nhét Chân váy")
    void soSanhHaiAoKhoac_KhongLanChanVay() {
        stubCatalog();
        ChatbotChatRequest req = ChatbotChatRequest.builder()
                .message("So sánh áo khoác đại hàn và áo khoác lông cừu")
                .build();
        ChatbotGroundingResult res = groundingService.buildContext(req, null);

        assertEquals(2, res.getProducts().size());
        List<Long> ids = res.getProducts().stream().map(ChatbotProductCard::getId).toList();
        assertTrue(ids.contains(106L));
        assertTrue(ids.contains(107L));
        assertFalse(ids.contains(108L));
    }

    @Test
    @DisplayName("Chuyển đổi đúng giá thập phân 1.5tr, 1,25 triệu và 350.000đ")
    void parsePriceValue_ChuanXacSoThapPhanVaNgan() {
        assertEquals(0, new BigDecimal("1500000").compareTo(ChatbotGroundingService.parsePriceValue("1.5", "tr")));
        assertEquals(0, new BigDecimal("1250000").compareTo(ChatbotGroundingService.parsePriceValue("1,25", "trieu")));
        assertEquals(0, new BigDecimal("350000").compareTo(ChatbotGroundingService.parsePriceValue("350", "k")));
        assertEquals(0, new BigDecimal("350000").compareTo(ChatbotGroundingService.parsePriceValue("350.000", "d")));
        assertEquals("30", ChatbotGroundingService.extractRequestedSize("quan jean nam size 30"));
        assertEquals("41", ChatbotGroundingService.extractRequestedSize("giay sneaker 41"));
    }

    @Test
    @DisplayName("Lọc giới tính đọc cột gioi_tinh: hỏi giày nam không lọt Bốt cao gót (NU) dù tên không ghi \"nữ\"")
    void timGiayNam_DungCotGioiTinh_KhongLotDoNu() {
        stubCatalog();
        ChatbotGroundingResult res = groundingService.buildContext(
                ChatbotChatRequest.builder().message("Tìm giày nam size 41").build(), null);

        List<Long> ids = res.getProducts().stream().map(ChatbotProductCard::getId).toList();
        assertEquals(List.of(105L), ids, "Chỉ nhận NAM hoặc UNISEX");
        assertTrue(res.getActionLinks().stream().anyMatch(l -> l.getUrl().contains("gioiTinh=NAM")),
                "Link Xem thêm phải kèm gioiTinh=NAM");
    }

    @Test
    @DisplayName("Hỏi đồ nữ chỉ nhận NU hoặc UNISEX, cấm tuyệt đối NAM, link kèm gioiTinh=NU")
    void timQuanJeanNu_ChiNhanNuHoacUnisex() {
        stubCatalog();
        ChatbotGroundingResult res = groundingService.buildContext(
                ChatbotChatRequest.builder().message("Tìm quần jean nữ").build(), null);

        List<Long> ids = res.getProducts().stream().map(ChatbotProductCard::getId).toList();
        assertEquals(List.of(103L), ids);
        assertTrue(res.getActionLinks().stream().anyMatch(l -> l.getUrl().equals("/cua-hang?tuKhoa=jean&gioiTinh=NU")),
                "Link phải khớp bộ lọc /cua-hang: " + res.getActionLinks());
        assertEquals("khoác", ChatbotGroundingService.rawPhraseFor("áo khoác dưới 1.5tr", "khoac"));
        assertEquals("sơ mi", ChatbotGroundingService.rawPhraseFor("tìm áo sơ mi nam", "so mi"));
    }

    @Test
    @DisplayName("\"Sản phẩm bán chạy\" xếp theo số bán đơn HOAN_THANH 30 ngày và dẫn sang sapXep=ban-chay")
    void sanPhamBanChay_TheoDonHoanThanh30Ngay() {
        stubCatalog();
        when(sanPhamService.laySoLuongDaBanGanDay(SanPhamService.SO_NGAY_BAN_CHAY))
                .thenReturn(Map.of(107L, 9L, 102L, 25L, 108L, 3L));
        ChatbotGroundingResult res = groundingService.buildContext(
                ChatbotChatRequest.builder().message("Sản phẩm bán chạy").build(), null);

        List<Long> ids = res.getProducts().stream().map(ChatbotProductCard::getId).toList();
        assertEquals(List.of(102L, 107L, 108L), ids, "Chỉ sản phẩm có bán, xếp theo số đã bán giảm dần");
        assertTrue(res.getActionLinks().stream().anyMatch(l -> l.getUrl().equals("/cua-hang?sapXep=ban-chay")));
        assertTrue(res.getGroundedFacts().contains("đã bán 25"));
    }

    @Test
    @DisplayName("Tên riêng không bị sản phẩm khác cùng loại + cùng màu đè; ghi rõ ngưỡng giá đã lọc")
    void tenRiengKhongBiMauDe_VaGhiNguongGia() {
        SanPham polo = buildProduct(201L, 2L, "Áo polo", "Áo polo Chatbot_bot77 cotton", "ao-polo-chatbot-bot77", "UNISEX", "280000",
                List.of(variant(21L, "Đen", "L", 5)));
        SanPham poloZip = buildProduct(202L, 2L, "Áo polo", "Áo polo nam cổ khoá kéo zip", "ao-polo-nam-zip", "NAM", "349000",
                List.of(variant(22L, "Đỏ", "L", 5)));
        when(danhMucRepository.findAll()).thenReturn(categories);
        when(flashSaleService.layMapFlashSaleHienTaiTheoBienTheId()).thenReturn(Map.of());
        when(sanPhamRepository.timSanPhamTrangChuConHang(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(polo, poloZip)));

        ChatbotGroundingResult res = groundingService.buildContext(
                ChatbotChatRequest.builder().message("áo polo Chatbot_bot77 màu đỏ dưới 350k").build(), null);

        assertEquals(List.of(201L), res.getProducts().stream().map(ChatbotProductCard::getId).toList());
        assertTrue(res.getGroundedFacts().contains("LƯU Ý MÀU SẮC QUAN TRỌNG"));
        assertTrue(res.getGroundedFacts().contains("TẤT CẢ sản phẩm dưới đây ĐÃ ĐẠT điều kiện giá <= 350.000đ"));
    }

    private static SanPham buildProduct(Long id, Long dmId, String dmName, String name, String slug,
                                        String gioiTinh, String price, List<BienTheSanPham> variants) {
        int stock = variants.stream().mapToInt(v -> v.getSoLuong() != null ? v.getSoLuong() : 0).sum();
        return SanPham.builder()
                .id(id)
                .maDanhMucId(dmId)
                .tenDanhMuc(dmName)
                .maSanPham("SP-" + id)
                .tenSanPham(name)
                .duongDanSlug(slug)
                .gioiTinh(gioiTinh)
                .chatLieu("Cotton")
                .formDang("Regular Fit")
                .moTaChiTiet("Mô tả sản phẩm " + name)
                .giaCoBan(new BigDecimal(price))
                .giaThapNhat(new BigDecimal(price))
                .giaCaoNhat(new BigDecimal(price))
                .tongTonKho(stock)
                .kichHoat(true)
                .noiBat(false)
                .danhSachBienThe(variants)
                .build();
    }

    private static BienTheSanPham variant(Long id, String color, String size, int qty) {
        return BienTheSanPham.builder()
                .id(id)
                .tenMauSac(color)
                .maKichThuoc(size)
                .soLuong(qty)
                .giaBan(new BigDecimal("250000"))
                .kichHoat(true)
                .build();
    }
}
