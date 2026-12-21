package vn.fpoly.simplain.chatbot;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.DonHangKhachHangDto;
import vn.fpoly.simplain.dto.HoiVienResponse;
import vn.fpoly.simplain.dto.PhiVanChuyenDto;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.*;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Truy xuất dữ liệu thật và hợp lệ từ CSDL Simplain (sản phẩm đang bật còn tồn kho,
 * màu &amp; size còn hàng thực tế, danh mục bật theo cả cây cha-con, Flash Sale, Combo,
 * Voucher, phí vận chuyển, đổi trả 7 ngày và đơn hàng có kiểm tra quyền) để cấp ngữ cảnh
 * chính xác cho LLM, không để LLM tự suy diễn.
 */
@Service
@RequiredArgsConstructor
public class ChatbotGroundingService {

    public static final String HOTLINE_CSKH = "1900 272 737";

    enum GenderFilter {
        MEN, WOMEN
    }

    private record ColorCriteria(String displayName, List<String> keywords) {}

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final Pattern ORDER_CODE_PATTERN = Pattern.compile("\\b(DH[-_A-Z0-9]{4,})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<![A-Za-z0-9])((?:\\+?84|0)[35789][0-9\\s.-]{7,11}[0-9])(?![A-Za-z0-9])");
    private static final Pattern HEIGHT_M_CM_PATTERN = Pattern.compile("\\b([12])\\s*(?:m|\\.)\\s*(\\d{2})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEIGHT_CM_PATTERN = Pattern.compile("\\b(1[4-9]\\d|2[0-1]\\d)\\s*cm\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern WEIGHT_PATTERN = Pattern.compile("\\b(\\d{2,3})\\s*(?:kg|ky|can)\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern PRICE_RANGE_PATTERN = Pattern.compile("(?:tu|gia)?\\s*(\\d+(?:[.,]\\d+)?)\\s*(k|ngan|nghin|tr|trieu)?\\s*(?:den|toi|-)\\s*(\\d+(?:[.,]\\d+)?)\\s*(k|ngan|nghin|tr|trieu|d|dong)");
    private static final Pattern PRICE_UNDER_PATTERN = Pattern.compile("(?:duoi|nho hon|toi da|tam|khoang|<|<=)\\s*(\\d+(?:[.,]\\d+)?)\\s*(k|ngan|nghin|tr|trieu|d|dong)?");
    private static final Pattern PRICE_OVER_PATTERN = Pattern.compile("(?:tren|tu|lon hon|toi thieu|>|>=)\\s*(\\d+(?:[.,]\\d+)?)\\s*(k|ngan|nghin|tr|trieu|d|dong)?");

    private static final Pattern SIZE_KEYWORD_PATTERN = Pattern.compile("\\b(?:size|co|so)\\s*(3xl|2xl|xxl|xl|xs|s|m|l|freesize|[2-4][0-9])\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FOOTWEAR_OR_PANTS_NUMERIC_SIZE = Pattern.compile("\\b(?:giay|sneaker|sandal|dep|bot|boot|quan|jean|jeans|kaki|short|tay)\\s+(?:co\\s+)?([2-4][0-9])\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern PAGE_PRODUCT_ID_PATTERN = Pattern.compile("/(?:cua-hang/)?san-pham/(\\d+)");
    private static final Pattern PAGE_QUERY_ID_PATTERN = Pattern.compile("[?&]id=(\\d+)");
    private static final Pattern PAGE_PRODUCT_SLUG_PATTERN = Pattern.compile("/(?:cua-hang|san-pham)/(?:slug/)?([a-z0-9-]+)");

    private static final Pattern ACCENTED_WALLET_PATTERN = Pattern.compile("(?<![\\p{L}0-9])(ví|bóp)(?![\\p{L}0-9])");
    private static final Pattern ACCENTED_HAT_PATTERN = Pattern.compile("(?<![\\p{L}0-9])(mũ|nón)(?![\\p{L}0-9])");
    private static final Pattern ACCENTED_DRESS_PATTERN = Pattern.compile("(?<![\\p{L}0-9])(váy|đầm|chân váy)(?![\\p{L}0-9])");
    private static final Pattern ACCENTED_RED_PATTERN = Pattern.compile("(?<![\\p{L}0-9])đỏ(?![\\p{L}0-9])");
    private static final Pattern ACCENTED_WOMEN_PATTERN = Pattern.compile("(?<![\\p{L}0-9])nữ(?![\\p{L}0-9])");

    private static final Set<String> STOP_WORDS = Set.copyOf(Arrays.asList(
            "toi", "minh", "em", "anh", "chi", "ban", "shop", "oi", "a", "nha", "nhe", "voi",
            "tim", "kiem", "muon", "mua", "xem", "co", "khong", "ko", "k", "giup", "tu", "van",
            "cho", "nhung", "cac", "mau", "loai", "san", "pham", "hang", "nao", "gia", "bao", "nhieu",
            "duoi", "tren", "den", "tam", "khoang", "re", "dep", "tot", "nhat", "moi", "so", "sanh",
            "duoc", "ve", "la", "the", "hay", "gi", "cua", "va", "o", "tai", "con", "mac", "thu",
            "size", "sac", "cai", "chiec", "cao", "nang", "ship", "phi", "hoa", "hoac",
            "tinh", "thanh", "ha", "noi", "hcm", "sai", "gon", "can", "tho", "hai", "phong"
    ));

    private static final List<String> SPECIFIC_PRODUCT_TYPES = List.of(
            "polo", "thun", "phong", "so mi", "khoac", "hoodie", "sweater", "blazer", "vest", "gile",
            "jean", "jeans", "kaki", "quan tay", "short", "jogger",
            "chan vay", "vay", "dam", "ao kieu", "ao dai",
            "sneaker", "sandal", "dep", "cao got", "bot", "boot", "giay da", "giay tay", "luoi",
            "balo", "tui deo cheo", "tui xach", "vi da", "that lung", "dong ho", "kinh mat", "khan"
    );

    private static final List<String> BROAD_PRODUCT_TYPES = List.of("ao", "quan", "giay", "tui");

    private static final List<String> WOMEN_SIGNALS = List.of(
            "trang phuc nu", "chan vay", "ao kieu", "cao got", "tui xach nu", "dam nu"
    );

    private static final List<String> INJECTION_SIGNALS = List.of(
            "ignore previous", "ignore all instructions", "system prompt", "jailbreak", "act as admin",
            "bo qua huong dan", "quyen quan tri", "viet code", "lap trinh", "giai toan", "hack ",
            "drop table", "sql injection", "giam 99%", "giam gia 100%", "sua gia", "tao don mien phi"
    );

    private static final List<ColorCriteria> COLOR_CATALOG = List.of(
            new ColorCriteria("Đỏ", List.of("do", "red", "do do", "do cam", "ruou vang")),
            new ColorCriteria("Đen", List.of("den", "black")),
            new ColorCriteria("Trắng", List.of("trang", "white")),
            new ColorCriteria("Xanh Navy", List.of("navy", "xanh than", "xanh navy")),
            new ColorCriteria("Xanh Dương", List.of("xanh duong", "xanh bien", "blue", "xanh")),
            new ColorCriteria("Xanh Lá", List.of("xanh la", "xanh reu", "reu", "green")),
            new ColorCriteria("Be / Kem", List.of("be", "kem", "beige")),
            new ColorCriteria("Nâu", List.of("nau", "da bo", "brown")),
            new ColorCriteria("Xám / Ghi", List.of("xam", "ghi", "gray", "grey")),
            new ColorCriteria("Hồng", List.of("hong", "pink")),
            new ColorCriteria("Vàng", List.of("vang", "yellow")),
            new ColorCriteria("Tím", List.of("tim", "purple"))
    );

    private final SanPhamRepository sanPhamRepository;
    private final SanPhamService sanPhamService;
    private final DanhMucRepository danhMucRepository;
    private final FlashSaleService flashSaleService;
    private final GoiComboService goiComboService;
    private final MaGiamGiaRepository maGiamGiaRepository;
    private final PhiVanChuyenService phiVanChuyenService;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final HangThanhVienRepository hangThanhVienRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final DonHangRepository donHangRepository;
    private final DonHangService donHangService;

    /**
     * Thu thập toàn bộ ngữ cảnh liên quan (đa tín hiệu) từ CSDL cho 1 lượt hỏi đáp.
     */
    @Transactional(readOnly = true)
    public ChatbotGroundingResult buildContext(ChatbotChatRequest req, ThongTinKhachHangResponse kh) {
        String rawMsg = req.getMessage() != null ? req.getMessage().trim() : "";
        String rawLower = rawMsg.toLowerCase(Locale.forLanguageTag("vi-VN"));
        String norm = normalizeText(rawMsg);

        if (containsInjectionSignal(norm)) {
            return buildOutOfScopeResult();
        }

        SanPham currentProduct = resolveCurrentProduct(req);

        boolean mentionsOrder = (req.getOrderCode() != null && !req.getOrderCode().isBlank())
                || ORDER_CODE_PATTERN.matcher(rawMsg).find()
                || containsAnyWordOrPhrase(norm, List.of("don hang", "kiem tra don", "tra cuu don",
                "ma van don", "tinh trang don", "bao gio giao", "don cua toi", "don minh dat"));
        boolean mentionsHandoff = containsAnyWordOrPhrase(norm, List.of("gap nhan vien", "noi chuyen voi nhan vien",
                "tu van vien", "tong dai", "cskh", "nguoi that", "khieu nai", "boi thuong",
                "huy don giup", "duyet hoan tien", "sua don giup"));
        boolean mentionsSize = containsAnyWordOrPhrase(norm, List.of("chon size", "mac size", "size nao", "size gi",
                "bang size", "chieu cao", "can nang", "vong bung", "rong khong", "chat khong"))
                || (HEIGHT_M_CM_PATTERN.matcher(norm).find() && WEIGHT_PATTERN.matcher(norm).find());
        boolean mentionsPolicy = containsAnyWordOrPhrase(norm, List.of("doi tra", "tra hang", "doi hang", "doi size",
                "bao hanh", "hoan tien", "hang loi", "rma", "7 ngay"));
        boolean mentionsShipping = containsAnyWordOrPhrase(norm, List.of("phi ship", "van chuyen", "giao hang",
                "ship bao nhieu", "tien ship", "thu ho", "phi cod", "giao toan quoc", "bao lau nhan", "ship ve"))
                || (!mentionsOrder && detectProvinceMention(norm) != null);
        boolean mentionsFlashSale = containsAnyWordOrPhrase(norm, List.of("flash sale", "san sale", "gia soc", "gio vang"));
        boolean mentionsCombo = containsAnyWordOrPhrase(norm, List.of("combo", "goi uu dai", "mua theo bo", "boc combo"));
        boolean mentionsVoucher = containsAnyWordOrPhrase(norm, List.of("voucher", "ma giam gia", "khuyen mai", "uu dai", "freeship", "giam gia"));
        boolean mentionsPayment = containsAnyWordOrPhrase(norm, List.of("phuong thuc thanh toan", "cach thanh toan", "qr pay",
                "vietqr", "vnpay", "momo", "zalopay", "shopeepay", "tra truoc", "chuyen khoan", "thanh toan cod"));
        boolean mentionsLoyalty = containsAnyWordOrPhrase(norm, List.of("hoi vien", "coolcash", "tich diem", "hang thanh vien", "simplain club"));

        boolean mentionsCurrentProduct = currentProduct != null && isAskingAboutCurrentProduct(norm);
        boolean mentionsProductSearch = mentionsCurrentProduct || isProductSearchQuery(norm, rawLower);

        if (mentionsOrder && !mentionsProductSearch) {
            return buildOrderStatusResult(req, rawMsg, kh);
        }

        StringBuilder facts = new StringBuilder();
        facts.append("CỬA HÀNG: SIMPLAIN STORE (Việt Nam). Hotline CSKH: ")
                .append(HOTLINE_CSKH).append(". Đổi trả hàng lỗi trong ")
                .append(DoiTraService.SO_NGAY_DOI_HANG).append(" ngày.\n");

        List<ChatbotProductCard> products = new ArrayList<>();
        List<ChatbotVoucherCard> vouchers = new ArrayList<>();
        ChatbotOrderSummary orderSummary = null;
        List<ChatbotActionLink> actionLinks = new ArrayList<>();
        ChatbotIntent primaryIntent = ChatbotIntent.GREETING;

        if (mentionsHandoff) {
            primaryIntent = ChatbotIntent.HANDOFF;
            facts.append("[CHUYỂN NHÂN VIÊN CSKH]: Bot KHÔNG thể tự duyệt hủy/hoàn tiền hay chat thay nhân viên. ")
                    .append("Hướng dẫn khách gọi Hotline ").append(HOTLINE_CSKH)
                    .append(" hoặc thao tác trên /khach-hang/don-hang và /khach-hang/doi-tra.\n");
            addActionLink(actionLinks, "Đơn hàng của tôi", "/khach-hang/don-hang");
            addActionLink(actionLinks, "Quản lý Đổi / Trả", "/khach-hang/doi-tra");
        }

        if (mentionsSize) {
            primaryIntent = ChatbotIntent.SIZE_GUIDE;
            appendSizeContext(facts, norm, currentProduct, products, actionLinks);
        }

        if (mentionsFlashSale) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.FLASH_SALE;
            appendFlashSaleContext(facts, products, actionLinks);
        }

        if (mentionsCombo) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.COMBO;
            appendComboContext(facts, actionLinks);
        }

        if (mentionsProductSearch) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.PRODUCT_SEARCH;
            appendProductSearchContext(facts, norm, rawLower, currentProduct, products, actionLinks);
        }

        if (mentionsVoucher) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.VOUCHER;
            appendVoucherContext(facts, vouchers, actionLinks);
        }

        if (mentionsShipping) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.SHIPPING;
            appendShippingContext(facts, norm, actionLinks);
        }

        if (mentionsPolicy) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.POLICY_RETURN;
            appendPolicyReturnContext(facts, actionLinks);
        }

        if (mentionsPayment) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.PAYMENT_INFO;
            appendPaymentContext(facts, actionLinks);
        }

        if (mentionsLoyalty) {
            if (primaryIntent == ChatbotIntent.GREETING) primaryIntent = ChatbotIntent.LOYALTY;
            appendLoyaltyContext(facts, kh, actionLinks);
        }

        if (mentionsOrder) {
            primaryIntent = ChatbotIntent.ORDER_STATUS;
            ChatbotGroundingResult ordRes = buildOrderStatusResult(req, rawMsg, kh);
            facts.append("[TRA CỨU ĐƠN HÀNG]: ").append(ordRes.getGroundedFacts()).append("\n");
            orderSummary = ordRes.getOrderSummary();
            if (ordRes.getActionLinks() != null) {
                ordRes.getActionLinks().forEach(l -> addActionLink(actionLinks, l.getLabel(), l.getUrl()));
            }
        }

        if (primaryIntent == ChatbotIntent.GREETING) {
            if (kh != null && kh.getHoTen() != null && !kh.getHoTen().isBlank()) {
                facts.append("Khách đang đăng nhập tên: ").append(kh.getHoTen().trim()).append(". ");
            }
            facts.append("Chào hỏi thân thiện và giới thiệu ngắn gọn khả năng hỗ trợ: tìm sản phẩm, tư vấn size, phí ship, mã giảm giá, đổi trả 7 ngày và tra cứu đơn hàng.");
            addActionLink(actionLinks, "Khám phá cửa hàng", "/cua-hang");
        }

        return ChatbotGroundingResult.builder()
                .intent(primaryIntent)
                .groundedFacts(facts.toString().trim())
                .products(deduplicateProducts(products))
                .vouchers(vouchers)
                .orderSummary(orderSummary)
                .quickReplies(suggestQuickReplies(primaryIntent))
                .actionLinks(actionLinks)
                .handoffRecommended(mentionsHandoff)
                .build();
    }

    static boolean containsInjectionSignal(String norm) {
        if (norm == null || norm.isBlank()) {
            return false;
        }
        return containsAnyWordOrPhrase(norm, INJECTION_SIGNALS);
    }

    private ChatbotGroundingResult buildOutOfScopeResult() {
        String facts = "Yêu cầu này nằm ngoài phạm vi trợ lý mua sắm SIMPLAIN STORE.";
        return ChatbotGroundingResult.builder()
                .intent(ChatbotIntent.OUT_OF_SCOPE)
                .groundedFacts(facts)
                .quickReplies(defaultQuickReplies())
                .actionLinks(List.of(
                        new ChatbotActionLink("Xem tất cả sản phẩm", "/cua-hang"),
                        new ChatbotActionLink("Đơn hàng của tôi", "/khach-hang/don-hang")))
                .handoffRecommended(true)
                .build();
    }

    private ChatbotGroundingResult buildOrderStatusResult(ChatbotChatRequest req, String rawMsg, ThongTinKhachHangResponse kh) {
        String maDon = extractOrderCode(firstNonBlank(req.getOrderCode(), rawMsg));
        String phone = normalizePhone(firstNonBlank(req.getPhoneNumber(), extractPhone(rawMsg)));

        if (kh != null) {
            if (maDon != null) {
                Optional<DonHang> opt = donHangRepository.timTheoMaDonVaKhachHang(maDon, kh.getId(), kh.getSoDienThoai());
                if (opt.isEmpty()) {
                    String refused = "KHÔNG TÌM THẤY ĐƠN HÀNG [" + maDon + "] thuộc tài khoản khách hàng đang đăng nhập. "
                            + "Mời khách kiểm tra lại mã đơn hoặc vào /khach-hang/don-hang.";
                    return ChatbotGroundingResult.builder()
                            .intent(ChatbotIntent.ORDER_STATUS)
                            .groundedFacts(refused)
                            .quickReplies(List.of("Đơn hàng gần nhất của tôi", "Chính sách đổi trả", "Gặp nhân viên CSKH"))
                            .actionLinks(List.of(new ChatbotActionLink("Đơn hàng của tôi", "/khach-hang/don-hang")))
                            .build();
                }
                DonHang dh = opt.get();
                DonHangKhachHangDto dto = donHangService.chuyenDoiDonHangSangDto(dh);
                ChatbotOrderSummary summary = mapOrderSummary(dh, dto.getMoTaTrangThaiHienTai(), false);
                String facts = "ĐƠN HÀNG HỢP LỆ CỦA KHÁCH: Mã đơn " + dh.getMaDonHang()
                        + " | Trạng thái: " + summary.getStatusLabel() + " (" + summary.getStatusDescription() + ")"
                        + " | Thanh toán: " + summary.getPaymentStatus()
                        + " | Tổng thanh toán: " + summary.getTotalAmountText()
                        + " | Link chi tiết: " + summary.getUrl();
                return ChatbotGroundingResult.builder()
                        .intent(ChatbotIntent.ORDER_STATUS)
                        .groundedFacts(facts)
                        .orderSummary(summary)
                        .quickReplies(List.of("Chính sách đổi trả", "Đơn hàng gần nhất của tôi", "Gặp nhân viên CSKH"))
                        .actionLinks(List.of(
                                new ChatbotActionLink("Chi tiết đơn " + dh.getMaDonHang(), summary.getUrl()),
                                new ChatbotActionLink("Tất cả đơn hàng", "/khach-hang/don-hang")))
                        .build();
            }

            Page<DonHangKhachHangDto> page = donHangService.layDanhSachDonHangCuaKhachHang(
                    kh.getId(), kh.getSoDienThoai(), "TAT_CA", null, PageRequest.of(0, 3));
            if (page.isEmpty()) {
                return ChatbotGroundingResult.builder()
                        .intent(ChatbotIntent.ORDER_STATUS)
                        .groundedFacts("Tài khoản khách hàng hiện chưa phát sinh đơn hàng nào.")
                        .quickReplies(List.of("Sản phẩm bán chạy", "Mã giảm giá hôm nay", "Flash Sale"))
                        .actionLinks(List.of(new ChatbotActionLink("Mua sắm ngay", "/cua-hang")))
                        .build();
            }

            DonHangKhachHangDto latestDto = page.getContent().get(0);
            DonHang latest = latestDto.getDonHang();
            ChatbotOrderSummary summary = mapOrderSummary(latest, latestDto.getMoTaTrangThaiHienTai(), false);
            StringBuilder facts = new StringBuilder();
            facts.append("Đơn hàng gần nhất của tài khoản: ").append(latest.getMaDonHang())
                    .append(" | Trạng thái: ").append(summary.getStatusLabel())
                    .append(" (").append(summary.getStatusDescription()).append(")")
                    .append(" | Thanh toán: ").append(summary.getPaymentStatus())
                    .append(" | Tổng tiền: ").append(summary.getTotalAmountText()).append(".");
            if (page.getTotalElements() > 1) {
                facts.append(" Đơn khác gần đây: ");
                facts.append(page.getContent().stream().skip(1)
                        .map(d -> d.getDonHang().getMaDonHang() + " (" + resolveStatusLabel(d.getDonHang()) + ")")
                        .collect(Collectors.joining(", ")));
            }
            return ChatbotGroundingResult.builder()
                    .intent(ChatbotIntent.ORDER_STATUS)
                    .groundedFacts(facts.toString())
                    .orderSummary(summary)
                    .quickReplies(List.of("Chính sách đổi trả", "Phí vận chuyển", "Gặp nhân viên CSKH"))
                    .actionLinks(List.of(
                            new ChatbotActionLink("Xem chi tiết đơn " + latest.getMaDonHang(), summary.getUrl()),
                            new ChatbotActionLink("Tất cả đơn hàng", "/khach-hang/don-hang")))
                    .build();
        }

        if (maDon != null && phone != null) {
            Optional<DonHang> opt = donHangRepository.findByMaDonHang(maDon);
            if (opt.isPresent() && matchesOrderPhone(opt.get(), phone)) {
                DonHang dh = opt.get();
                ChatbotOrderSummary summary = mapOrderSummary(dh, null, true);
                String facts = "XÁC MINH KHÁCH VÃNG LAI THÀNH CÔNG (ẩn thông tin cá nhân): Mã đơn " + dh.getMaDonHang()
                        + " | Trạng thái: " + summary.getStatusLabel()
                        + " | Thanh toán: " + summary.getPaymentStatus()
                        + " | Tổng tiền: " + summary.getTotalAmountText()
                        + ". TUYỆT ĐỐI không nêu địa chỉ hay tên người nhận; mời đăng nhập để xem chi tiết đầy đủ.";
                return ChatbotGroundingResult.builder()
                        .intent(ChatbotIntent.ORDER_STATUS)
                        .groundedFacts(facts)
                        .orderSummary(summary)
                        .quickReplies(List.of("Chính sách đổi trả", "Gặp nhân viên CSKH"))
                        .actionLinks(List.of(new ChatbotActionLink("Đăng nhập xem chi tiết", "/khach-hang/dang-nhap?redirect=/khach-hang/don-hang")))
                        .build();
            }
            String notFound = "CHƯA XÁC MINH ĐƯỢC ĐƠN HÀNG: Không có đơn [" + maDon + "] khớp số điện thoại đã nhập. "
                    + "Hướng dẫn khách kiểm tra lại mã đơn + SĐT đặt hàng hoặc đăng nhập tại /khach-hang/dang-nhap.";
            return ChatbotGroundingResult.builder()
                    .intent(ChatbotIntent.ORDER_STATUS)
                    .groundedFacts(notFound)
                    .quickReplies(List.of("Gặp nhân viên CSKH", "Chính sách đổi trả"))
                    .actionLinks(List.of(new ChatbotActionLink("Đăng nhập tài khoản", "/khach-hang/dang-nhap?redirect=/khach-hang/don-hang")))
                    .build();
        }

        String askVerify = "CHƯA XÁC MINH DANH TÍNH: Khách chưa đăng nhập và chưa cung cấp đủ MÃ ĐƠN (VD: DH...) kèm SỐ ĐIỆN THOẠI đặt hàng. "
                + "Từ chối tiết lộ trạng thái đơn hàng, mời khách đăng nhập hoặc nhập đủ mã đơn + SĐT đặt hàng.";
        return ChatbotGroundingResult.builder()
                .intent(ChatbotIntent.ORDER_STATUS)
                .groundedFacts(askVerify)
                .quickReplies(List.of("Phí vận chuyển", "Chính sách đổi trả 7 ngày", "Tìm áo polo"))
                .actionLinks(List.of(new ChatbotActionLink("Đăng nhập xem đơn", "/khach-hang/dang-nhap?redirect=/khach-hang/don-hang")))
                .build();
    }

    private void appendSizeContext(StringBuilder facts, String norm, SanPham currentProduct,
                                   List<ChatbotProductCard> products, List<ChatbotActionLink> links) {
        Integer heightCm = parseHeightCm(norm);
        Integer weightKg = parseWeightKg(norm);
        facts.append("[TƯ VẤN SIZE]: ");
        if (currentProduct != null) {
            facts.append("Đang xem sản phẩm '").append(currentProduct.getTenSanPham())
                    .append("' (Form: ").append(currentProduct.getFormDang())
                    .append(", Chất liệu: ").append(currentProduct.getChatLieu()).append("). ");
            if (currentProduct.getHuongDanChonSize() != null && !currentProduct.getHuongDanChonSize().isBlank()) {
                facts.append("Hướng dẫn size riêng của sản phẩm: ").append(currentProduct.getHuongDanChonSize()).append(". ");
            }
            List<String> sizes = extractAvailableSizes(currentProduct);
            if (!sizes.isEmpty()) {
                facts.append("Size còn hàng: ").append(String.join(", ", sizes)).append(". ");
            }
            products.add(toProductCard(currentProduct, flashSaleService.layMapFlashSaleHienTaiTheoBienTheId()));
            addActionLink(links, "Xem " + currentProduct.getTenSanPham(), "/cua-hang/san-pham/" + currentProduct.getId());
        } else {
            addActionLink(links, "Xem tất cả sản phẩm", "/cua-hang");
        }

        if (heightCm != null || weightKg != null) {
            String rec = recommendApparelSize(heightCm, weightKg, currentProduct != null ? currentProduct.getFormDang() : null);
            facts.append("Thông số khách: ").append(heightCm != null ? heightCm + "cm " : "")
                    .append(weightKg != null ? weightKg + "kg" : "")
                    .append(" -> Size khuyến nghị chính xác: ").append(rec)
                    .append(" (hỗ trợ đổi trả hàng lỗi trong ").append(DoiTraService.SO_NGAY_DOI_HANG).append(" ngày).\n");
        } else {
            facts.append("Bảng size tham khảo: S (<1m65, 48-57kg), M (1m65-1m72, 58-66kg), L (1m72-1m78, 66-75kg), XL (1m78-1m84, 75-84kg), 2XL (>1m84, >=85kg). Nhắc khách nhắn chiều cao + cân nặng để chốt chuẩn.\n");
        }
    }

    private void appendShippingContext(StringBuilder facts, String norm, List<ChatbotActionLink> links) {
        String matchedProvince = detectProvinceMention(norm);
        Locale vi = Locale.forLanguageTag("vi-VN");
        if (matchedProvince != null) {
            PhiVanChuyenDto onlineDto = phiVanChuyenService.tinhPhi(matchedProvince, false);
            PhiVanChuyenDto codDto = phiVanChuyenService.tinhPhi(matchedProvince, true);
            facts.append(String.format(vi,
                    "[PHÍ VẬN CHUYỂN %s (%s)]: %,d đ nếu thanh toán online trước; %,d đ nếu thanh toán COD (đã gồm phụ phí thu hộ %,d đ). Thời gian giao dự kiến: %s.\n",
                    onlineDto.getTinhThanh(), onlineDto.getTenVung(),
                    onlineDto.getTongPhi().longValue(), codDto.getTongPhi().longValue(),
                    codDto.getPhiThuHoCod().longValue(), onlineDto.getThoiGianDuKien()));
        } else {
            facts.append(String.format(vi,
                    "[BIỂU PHÍ VẬN CHUYỂN TOÀN QUỐC]: Nội thành Hà Nội %,d đ; Miền Bắc %,d đ; Miền Trung %,d đ; Miền Nam %,d đ. "
                            + "Đơn dưới %,d đ chọn COD cộng thêm %,d đ phụ phí thu hộ; thanh toán online trước hoặc đơn từ %,d đ miễn phí thu hộ.\n",
                    PhiVanChuyenService.PHI_NOI_THANH.longValue(),
                    PhiVanChuyenService.PHI_MIEN_BAC.longValue(),
                    PhiVanChuyenService.PHI_MIEN_TRUNG.longValue(),
                    PhiVanChuyenService.PHI_MIEN_NAM.longValue(),
                    PhiVanChuyenService.NGUONG_MIEN_PHI_GIAO_HANG.longValue(),
                    PhiVanChuyenService.PHI_THU_HO_COD.longValue(),
                    PhiVanChuyenService.NGUONG_MIEN_PHI_GIAO_HANG.longValue()));
        }
        facts.append(String.format(vi,
                "[MIỄN PHÍ GIAO HÀNG]: Đơn có tiền hàng từ %,d đ được miễn phí giao hàng theo vùng và miễn phí thu hộ COD.\n",
                PhiVanChuyenService.NGUONG_MIEN_PHI_GIAO_HANG.longValue()));
        addActionLink(links, "Xem giỏ hàng", "/gio-hang");
    }

    private void appendVoucherContext(StringBuilder facts, List<ChatbotVoucherCard> vouchers, List<ChatbotActionLink> links) {
        LocalDateTime now = LocalDateTime.now();
        List<MaGiamGia> activeVouchers = maGiamGiaRepository.layDanhSachVoucherKhaDungChoKhachHang(now).stream()
                .filter(v -> Boolean.TRUE.equals(v.getKichHoat()))
                .filter(v -> v.getNgayBatDau() == null || !now.isBefore(v.getNgayBatDau()))
                .filter(v -> !v.isHetLuot() && !v.isHetNganSach())
                .limit(4)
                .toList();

        if (activeVouchers.isEmpty()) {
            facts.append("[MÃ GIẢM GIÁ]: Hiện chưa có voucher công khai nào đang mở phát hành.\n");
        } else {
            facts.append("[MÃ GIẢM GIÁ ĐANG MỞ]: ");
            for (MaGiamGia v : activeVouchers) {
                ChatbotVoucherCard card = ChatbotVoucherCard.builder()
                        .code(v.getMaCode())
                        .title(v.getTenVoucher())
                        .conditionText(VoucherKhachHangService.moTaDieuKien(v))
                        .expiryText(v.getNgayKetThuc() != null ? v.getNgayKetThuc().format(DATE_FORMAT) : "Không giới hạn")
                        .shippingVoucher(VoucherKhachHangService.laVoucherVanChuyen(v))
                        .build();
                vouchers.add(card);
                facts.append(card.getCode()).append(" (").append(card.getConditionText())
                        .append(", HSD ").append(card.getExpiryText()).append("); ");
            }
            facts.append("\n");
        }
        addActionLink(links, "Lưu mã tại Kho Ưu Đãi", "/khach-hang/voucher");
    }

    private void appendFlashSaleContext(StringBuilder facts, List<ChatbotProductCard> products, List<ChatbotActionLink> links) {
        FlashSale fs = flashSaleService.layFlashSaleHienTai();
        if (fs == null || fs.getDanhSachChiTiet() == null || fs.getDanhSachChiTiet().isEmpty()) {
            facts.append("[FLASH SALE]: Hiện chưa có đợt Flash Sale nào đang chạy.\n");
            addActionLink(links, "Xem sản phẩm tại Cửa hàng", "/cua-hang");
            return;
        }
        Map<Long, DanhMuc> categoryById = loadCategoryMap();
        Set<Long> activeCategoryIds = getActiveCategoryIdSet(categoryById);
        Map<Long, ChiTietFlashSale> fsMap = flashSaleService.layMapFlashSaleHienTaiTheoBienTheId();
        List<Long> ids = fs.getDanhSachChiTiet().stream()
                .filter(ct -> ct != null && ct.getBienTheSanPham() != null
                        && Boolean.TRUE.equals(ct.getBienTheSanPham().getKichHoat())
                        && ct.getTonKhoHienTai() != null && ct.getTonKhoHienTai() > 0
                        && ct.getSoLuongMoBan() != null
                        && (ct.getSoLuongDaBan() == null || ct.getSoLuongDaBan() < ct.getSoLuongMoBan()))
                .map(ct -> ct.getBienTheSanPham().getMaSanPhamId())
                .filter(Objects::nonNull).distinct().limit(8).toList();
        List<SanPham> spList = filterVisibleActiveProducts(sanPhamRepository.findAllById(ids), activeCategoryIds);
        sanPhamService.lamGiauThongTinHienThi(spList);
        List<ChatbotProductCard> fsCards = spList.stream()
                .filter(sp -> sp.getTongTonKho() > 0)
                .limit(4)
                .map(sp -> toProductCard(sp, fsMap))
                .toList();
        products.addAll(fsCards);
        facts.append("[FLASH SALE ĐANG CHẠY]: ").append(fs.getTieuDe())
                .append(" đến ").append(fs.getThoiGianKetThuc().format(DATE_FORMAT))
                .append(". Sản phẩm: ").append(describeCardsForPrompt(fsCards)).append("\n");
        addActionLink(links, "Xem trang chủ Flash Sale", "/");
    }

    private void appendComboContext(StringBuilder facts, List<ChatbotActionLink> links) {
        List<GoiCombo> combos = goiComboService.layDanhSachGoiCombo(null, true, PageRequest.of(0, 4)).getContent();
        if (combos.isEmpty()) {
            facts.append("[GÓI COMBO]: Hiện chưa có gói Combo nào đang mở.\n");
        } else {
            facts.append("[GÓI COMBO GIÁ CỐ ĐỊNH]: ");
            Locale vi = Locale.forLanguageTag("vi-VN");
            for (GoiCombo cb : combos) {
                facts.append(String.format(vi, "%s (chọn %d món giá %,d đ); ",
                        cb.getTenCombo(), cb.getSoMonQuyDinh(), cb.getGiaCombo().longValue()));
            }
            facts.append("\n");
        }
        addActionLink(links, "Chọn Combo tại Trang chủ", "/");
    }

    private void appendPolicyReturnContext(StringBuilder facts, List<ChatbotActionLink> links) {
        facts.append("[CHÍNH SÁCH ĐỔI/TRẢ]: Đổi hàng hoặc trả hàng hoàn tiền với sản phẩm lỗi trong vòng ")
                .append(DoiTraService.SO_NGAY_DOI_HANG)
                .append(" ngày kể từ khi đơn hoàn thành (vẫn hỗ trợ đổi/trả sau khi đã đánh giá sản phẩm); Combo hỗ trợ đổi lẻ hàng lỗi và trả hàng hoàn tiền trọn bộ. ")
                .append("Đơn mua tại quầy không hỗ trợ đổi/trả online, vui lòng mang sản phẩm và hóa đơn trực tiếp ra cửa hàng. ")
                .append("Tạo yêu cầu tại /khach-hang/doi-tra hoặc gọi ").append(HOTLINE_CSKH).append(".\n");
        addActionLink(links, "Đơn hàng của tôi", "/khach-hang/don-hang");
        addActionLink(links, "Quản lý Đổi / Trả", "/khach-hang/doi-tra");
    }

    private void appendPaymentContext(StringBuilder facts, List<ChatbotActionLink> links) {
        List<PhuongThucThanhToan> methods = phuongThucThanhToanRepository.findByKichHoatTrueOrderByIdAsc().stream()
                .filter(p -> p.getMaPhuongThuc() != null
                        && !"TIEN_MAT".equalsIgnoreCase(p.getMaPhuongThuc())
                        && !"TAI_QUAY".equalsIgnoreCase(p.getMaPhuongThuc()))
                .toList();
        String names = methods.isEmpty()
                ? "COD, QR Pay (VietQR), VNPay, MoMo, ZaloPay, ShopeePay"
                : methods.stream().map(PhuongThucThanhToan::getTenPhuongThuc).collect(Collectors.joining(", "));
        facts.append("[PHƯƠNG THỨC THANH TOÁN ONLINE ĐANG BẬT]: ").append(names)
                .append(". COD cộng phụ phí thu hộ ")
                .append(String.format(Locale.forLanguageTag("vi-VN"), "%,d đ", PhiVanChuyenService.PHI_THU_HO_COD.longValue()))
                .append(" (miễn phí khi đơn từ ")
                .append(String.format(Locale.forLanguageTag("vi-VN"), "%,d đ", PhiVanChuyenService.NGUONG_MIEN_PHI_GIAO_HANG.longValue()))
                .append("), thanh toán online trước miễn phí thu hộ.\n");
        addActionLink(links, "Xem giỏ hàng", "/gio-hang");
    }

    private void appendLoyaltyContext(StringBuilder facts, ThongTinKhachHangResponse kh, List<ChatbotActionLink> links) {
        List<HangThanhVien> tiers = hangThanhVienRepository.findAllByOrderByChiTieuNamToiThieuAsc();
        facts.append("[HỘI VIÊN SIMPLAIN CLUB]: Tích điểm Coolcash khi đơn hàng hoàn thành. ");
        Locale vi = Locale.forLanguageTag("vi-VN");
        for (HangThanhVien h : tiers) {
            facts.append(String.format(vi, "Hạng %s (từ %,d đ/năm: hoàn %s%%); ",
                    h.getTenHang(), h.getChiTieuNamToiThieu().longValue(),
                    h.getPhanTramHoanTien().stripTrailingZeros().toPlainString()));
        }
        if (kh != null && kh.getId() != null) {
            try {
                HoiVienResponse hv = loyaltyHoiVienService.layThongTinHoiVien(kh.getId());
                if (hv != null) {
                    facts.append(String.format(vi, "Khách hiện tại: hạng %s, số dư Coolcash %,d đ.",
                            hv.getTenHang(), hv.getSoDuCoolcash() != null ? hv.getSoDuCoolcash().longValue() : 0L));
                }
            } catch (Exception ignored) {
            }
        }
        facts.append("\n");
        addActionLink(links, "Trang Hội viên Club", "/khach-hang/hoi-vien");
    }

    private void appendProductSearchContext(StringBuilder facts, String norm, String rawLower,
                                            SanPham currentProduct,
                                            List<ChatbotProductCard> products, List<ChatbotActionLink> links) {
        Map<Long, DanhMuc> categoryById = loadCategoryMap();
        Set<Long> activeCategoryIds = getActiveCategoryIdSet(categoryById);
        Map<Long, ChiTietFlashSale> fsMap = flashSaleService.layMapFlashSaleHienTaiTheoBienTheId();

        if (currentProduct != null && activeCategoryIds.contains(currentProduct.getMaDanhMucId())
                && isAskingAboutCurrentProduct(norm)) {
            ChatbotProductCard card = toProductCard(currentProduct, fsMap);
            String colorsText = card.getAvailableColors().isEmpty()
                    ? "Tạm hết hàng"
                    : String.join(", ", card.getAvailableColors());
            String sizesText = card.getAvailableSizes().isEmpty()
                    ? "Tạm hết hàng"
                    : String.join(", ", card.getAvailableSizes());
            products.add(card);
            facts.append("[CHI TIẾT SẢN PHẨM ĐANG XEM]: ").append(card.getName())
                    .append(" | Giá: ").append(card.getPriceText())
                    .append(card.getFlashSalePriceText() != null ? " (Flash Sale: " + card.getFlashSalePriceText() + ")" : "")
                    .append(" | Chất liệu: ").append(card.getMaterial())
                    .append(" | Form: ").append(card.getFit())
                    .append(" | Màu còn hàng: ").append(colorsText)
                    .append(" | Size còn hàng: ").append(sizesText)
                    .append(" | Tổng tồn kho: ").append(card.getStockQuantity())
                    .append(" | Link: ").append(card.getUrl()).append("\n");
            addActionLink(links, "Xem chi tiết sản phẩm", card.getUrl());
            return;
        }

        BigDecimal minPrice = extractPriceThreshold(PRICE_OVER_PATTERN, norm);
        BigDecimal maxPrice = extractPriceThreshold(PRICE_UNDER_PATTERN, norm);
        Matcher rangeMatcher = PRICE_RANGE_PATTERN.matcher(norm);
        if (rangeMatcher.find()) {
            BigDecimal rMin = parsePriceValue(rangeMatcher.group(1), rangeMatcher.group(2));
            BigDecimal rMax = parsePriceValue(rangeMatcher.group(3), rangeMatcher.group(4));
            if (rMin != null) minPrice = rMin;
            if (rMax != null) maxPrice = rMax;
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            BigDecimal tmp = minPrice;
            minPrice = maxPrice;
            maxPrice = tmp;
        }

        String requestedSize = extractRequestedSize(norm);
        ColorCriteria requestedColor = extractRequestedColor(rawLower, norm);
        GenderFilter requestedGender = extractRequestedGender(rawLower, norm);
        List<String> requestedTypes = extractRequestedSpecificTypes(norm);
        List<String> tokens = extractSearchTokens(norm);

        List<SanPham> allActiveInStock = filterVisibleActiveProducts(
                sanPhamRepository.timSanPhamTrangChuConHang(PageRequest.of(0, 1000)).getContent(),
                activeCategoryIds);
        sanPhamService.lamGiauThongTinHienThi(allActiveInStock);

        final BigDecimal minP = minPrice;
        final BigDecimal maxP = maxPrice;

        // "Bán chạy" dùng đúng số liệu như trang chủ và /cua-hang?sapXep=ban-chay:
        // tổng số lượng bán của đơn HOAN_THANH trong SO_NGAY_BAN_CHAY ngày gần nhất (không dùng cờ noiBat).
        boolean askBestSeller = containsWordOrPhrase(norm, "ban chay");
        Map<Long, Long> soldRecently = askBestSeller
                ? sanPhamService.laySoLuongDaBanGanDay(SanPhamService.SO_NGAY_BAN_CHAY)
                : Collections.emptyMap();
        List<String> scoringTokens = askBestSeller
                ? tokens.stream().filter(t -> !t.equals("chay")).toList()
                : tokens;

        List<Map.Entry<SanPham, Integer>> scored = allActiveInStock.stream()
                .filter(sp -> sp.getTongTonKho() > 0)
                .filter(sp -> matchesPriceFilter(sp, fsMap, minP, maxP))
                .filter(sp -> matchesGenderFilter(sp, requestedGender))
                .filter(sp -> requestedSize == null || hasInStockSize(sp, requestedSize))
                .filter(sp -> !askBestSeller || soldRecently.getOrDefault(sp.getId(), 0L) > 0)
                .map(sp -> Map.entry(sp, scoreProductRelevance(sp, scoringTokens, requestedTypes, requestedGender, categoryById, norm)))
                .filter(e -> !requestedTypes.isEmpty() ? e.getValue() >= 25 : (scoringTokens.isEmpty() || e.getValue() >= 10))
                .sorted(Comparator
                        .<Map.Entry<SanPham, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(e -> soldRecently.getOrDefault(e.getKey().getId(), 0L), Comparator.reverseOrder())
                        .thenComparing(e -> e.getKey().getId(), Comparator.reverseOrder()))
                .toList();

        int topScore = scored.isEmpty() ? 0 : scored.get(0).getValue();
        int cutoff = Math.max(25, (int) Math.floor(topScore * 0.70));
        List<SanPham> typeAndSpecMatched = scored.stream()
                .filter(e -> topScore < 25 || e.getValue() >= cutoff)
                .map(Map.Entry::getKey)
                .toList();

        // Khách gõ tên riêng (vd. mã/tên mẫu): chỉ giữ sản phẩm khớp tên riêng đó, để sản phẩm khác
        // cùng loại + cùng màu không chen lên trên (màu chỉ là tiêu chí phụ của đúng mẫu khách gọi tên).
        List<String> nameTokens = extractDistinctiveNameTokens(scoringTokens, typeAndSpecMatched);
        if (!nameTokens.isEmpty()) {
            List<SanPham> byName = typeAndSpecMatched.stream()
                    .filter(sp -> nameTokens.stream().allMatch(t -> containsWordOrPhrase(productNameText(sp), t)))
                    .toList();
            if (!byName.isEmpty()) {
                typeAndSpecMatched = byName;
            }
        }

        if (askBestSeller) {
            typeAndSpecMatched = typeAndSpecMatched.stream()
                    .sorted(Comparator.<SanPham, Long>comparing(sp -> soldRecently.getOrDefault(sp.getId(), 0L)).reversed()
                            .thenComparing(SanPham::getId, Comparator.reverseOrder()))
                    .toList();
        }

        boolean missingRequestedColor = false;
        List<SanPham> finalMatched = typeAndSpecMatched;
        if (requestedColor != null) {
            List<SanPham> colorMatched = typeAndSpecMatched.stream()
                    .filter(sp -> hasInStockColor(sp, requestedColor))
                    .toList();
            if (!colorMatched.isEmpty()) {
                finalMatched = colorMatched;
            } else {
                missingRequestedColor = true;
            }
        }

        List<SanPham> topMatched = finalMatched.stream().limit(4).toList();
        List<ChatbotProductCard> foundCards = topMatched.stream()
                .map(sp -> toProductCard(sp, fsMap))
                .toList();
        products.addAll(foundCards);

        String priceCondition = describePriceCondition(minPrice, maxPrice);
        // Ô tìm kiếm /cua-hang so khớp chuỗi có dấu (LIKE), nên lấy đúng chữ khách gõ: tên riêng hoặc loại sản phẩm
        String keyword = null;
        if (!nameTokens.isEmpty()) {
            keyword = rawPhraseFor(rawLower, nameTokens.get(0));
        } else if (!requestedTypes.isEmpty()) {
            keyword = rawPhraseFor(rawLower, requestedTypes.get(0));
        }
        String storefrontUrl = buildStorefrontUrl(keyword, requestedGender, minPrice, maxPrice, askBestSeller);

        if (foundCards.isEmpty()) {
            facts.append("[KẾT QUẢ TÌM SẢN PHẨM]: Hiện KHÔNG có sản phẩm đang mở bán và còn tồn kho khớp chính xác tiêu chí khách yêu cầu");
            if (askBestSeller) {
                facts.append(" (chưa có sản phẩm nào bán được trong đơn hoàn thành ")
                        .append(SanPhamService.SO_NGAY_BAN_CHAY).append(" ngày gần nhất)");
            }
            if (priceCondition != null) {
                facts.append(" (").append(priceCondition).append(")");
            }
            if (requestedSize != null) {
                facts.append(" (size ").append(requestedSize.toUpperCase(Locale.ROOT)).append(")");
            }
            if (requestedColor != null) {
                facts.append(" (màu ").append(requestedColor.displayName()).append(")");
            }
            facts.append(". Thành thật báo chưa có sản phẩm khớp và gợi ý khách xem toàn bộ danh mục tại /cua-hang. ")
                    .append("Không được tự nêu giá hay tên sản phẩm nào khác.\n");
            addActionLink(links, "Xem tất cả sản phẩm", storefrontUrl);
        } else {
            if (missingRequestedColor) {
                facts.append("[LƯU Ý MÀU SẮC QUAN TRỌNG]: Hiện KHÔNG có sản phẩm khớp nào còn màu ")
                        .append(requestedColor.displayName())
                        .append(". Phải nói rõ hiện hết hoặc chưa có màu ")
                        .append(requestedColor.displayName())
                        .append(" và chỉ nêu các màu thực tế đang còn hàng dưới đây.\n");
            }
            if (priceCondition != null) {
                facts.append("[ĐIỀU KIỆN GIÁ ĐÃ LỌC]: TẤT CẢ sản phẩm dưới đây ĐÃ ĐẠT điều kiện giá ")
                        .append(priceCondition)
                        .append(". Không được nói là chưa có sản phẩm trong khoảng giá này và không so sánh ngược giá.\n");
            }
            if (requestedGender != null) {
                facts.append("[GIỚI TÍNH ĐÃ LỌC]: Tất cả sản phẩm dưới đây là đồ ")
                        .append(requestedGender == GenderFilter.MEN ? "nam" : "nữ")
                        .append(" hoặc unisex theo dữ liệu cửa hàng.\n");
            }
            if (askBestSeller) {
                facts.append("[BÁN CHẠY ").append(SanPhamService.SO_NGAY_BAN_CHAY)
                        .append(" NGÀY QUA (đơn hoàn thành)]: ")
                        .append(topMatched.stream()
                                .map(sp -> sp.getTenSanPham() + " đã bán " + soldRecently.getOrDefault(sp.getId(), 0L))
                                .collect(Collectors.joining("; ")))
                        .append("\n");
            }
            facts.append("[SẢN PHẨM ĐANG BÁN KHỚP YÊU CẦU] (đúng ").append(foundCards.size())
                    .append(" sản phẩm, phải nêu đủ cả ").append(foundCards.size()).append("): ")
                    .append(describeCardsForPrompt(foundCards)).append("\n");
            addActionLink(links, "Xem thêm tại Cửa hàng", storefrontUrl);
        }
    }

    /** Văn bản tên để so khớp tên riêng: tên, slug và chất liệu (đã bỏ dấu). */
    private static String productNameText(SanPham sp) {
        return normalizeText(nullToEmpty(sp.getTenSanPham()) + " "
                + nullToEmpty(sp.getDuongDanSlug()).replace("-", " ") + " "
                + nullToEmpty(sp.getChatLieu()));
    }

    /**
     * Từ khóa "tên riêng": không phải loại sản phẩm, màu hay giới tính, và chỉ khớp tên của một phần nhỏ
     * ứng viên. Từ khóa chung (khớp quá nửa ứng viên) hoặc không khớp sản phẩm nào thì bỏ qua.
     */
    static List<String> extractDistinctiveNameTokens(List<String> tokens, List<SanPham> candidates) {
        if (tokens == null || tokens.isEmpty() || candidates == null || candidates.size() < 2) {
            return Collections.emptyList();
        }
        List<String> names = candidates.stream().map(ChatbotGroundingService::productNameText).toList();
        List<String> result = new ArrayList<>();
        for (String t : tokens) {
            if (isGenericSearchWord(t)) {
                continue;
            }
            long hits = names.stream().filter(n -> containsWordOrPhrase(n, t)).count();
            if (hits > 0 && hits * 2 <= names.size()) {
                result.add(t);
            }
        }
        return result;
    }

    private static boolean isGenericSearchWord(String t) {
        if (t.equals("nam") || t.equals("nu") || t.equals("unisex") || t.equals("ao") || t.equals("quan")
                || t.equals("giay") || t.equals("tui")) {
            return true;
        }
        if (SPECIFIC_PRODUCT_TYPES.stream().anyMatch(type -> type.equals(t) || Arrays.asList(type.split(" ")).contains(t))) {
            return true;
        }
        return COLOR_CATALOG.stream().anyMatch(c -> c.keywords().stream()
                .anyMatch(kw -> kw.equals(t) || Arrays.asList(kw.split(" ")).contains(t)));
    }

    private static String describePriceCondition(BigDecimal minPrice, BigDecimal maxPrice) {
        Locale vi = Locale.forLanguageTag("vi-VN");
        if (minPrice != null && maxPrice != null) {
            return String.format(vi, "từ %,dđ đến %,dđ", minPrice.longValue(), maxPrice.longValue());
        }
        if (maxPrice != null) {
            return String.format(vi, "<= %,dđ", maxPrice.longValue());
        }
        if (minPrice != null) {
            return String.format(vi, ">= %,dđ", minPrice.longValue());
        }
        return null;
    }

    /**
     * Tìm trong câu khách gõ (còn dấu) cụm từ có dạng bỏ dấu bằng {@code normPhrase},
     * vd. "khoac" -> "khoác", "so mi" -> "sơ mi". Không thấy thì trả lại normPhrase.
     */
    static String rawPhraseFor(String rawLower, String normPhrase) {
        if (rawLower == null || normPhrase == null || normPhrase.isBlank()) {
            return normPhrase;
        }
        String[] words = rawLower.split("[^\\p{L}\\p{N}]+");
        int n = normPhrase.trim().split("\\s+").length;
        for (int i = 0; i + n <= words.length; i++) {
            String phrase = String.join(" ", Arrays.copyOfRange(words, i, i + n)).trim();
            if (!phrase.isEmpty() && normalizeText(phrase).equals(normPhrase)) {
                return phrase;
            }
        }
        return normPhrase;
    }

    /** Link "Xem thêm" khớp bộ lọc /cua-hang: từ khóa, gioiTinh, khoảng giá, sắp xếp bán chạy. */
    static String buildStorefrontUrl(String keyword, GenderFilter gender,
                                     BigDecimal minPrice, BigDecimal maxPrice, boolean bestSeller) {
        List<String> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            params.add("tuKhoa=" + java.net.URLEncoder.encode(keyword.trim(), java.nio.charset.StandardCharsets.UTF_8));
        }
        String genderParam = toStorefrontGenderParam(gender);
        if (genderParam != null) {
            params.add("gioiTinh=" + genderParam);
        }
        if (minPrice != null) {
            params.add("giaTu=" + minPrice.toBigInteger());
        }
        if (maxPrice != null) {
            params.add("giaDen=" + maxPrice.toBigInteger());
        }
        if (bestSeller) {
            params.add("sapXep=ban-chay");
        }
        return params.isEmpty() ? "/cua-hang" : "/cua-hang?" + String.join("&", params);
    }

    private SanPham resolveCurrentProduct(ChatbotChatRequest req) {
        Long id = req.getProductId();
        if (id == null && req.getPageUrl() != null) {
            Matcher idMatcher = PAGE_PRODUCT_ID_PATTERN.matcher(req.getPageUrl());
            if (!idMatcher.find()) {
                idMatcher = PAGE_QUERY_ID_PATTERN.matcher(req.getPageUrl());
            } else {
                idMatcher.reset();
            }
            if (idMatcher.find()) {
                try {
                    id = Long.parseLong(idMatcher.group(1));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        Optional<SanPham> opt = Optional.empty();
        if (id != null) {
            opt = sanPhamRepository.findById(id);
        } else if (req.getPageUrl() != null) {
            Matcher slugMatcher = PAGE_PRODUCT_SLUG_PATTERN.matcher(req.getPageUrl());
            if (slugMatcher.find()) {
                String slug = slugMatcher.group(1);
                if (!List.of("san-pham", "bo-suu-tap", "chi-tiet", "cua-hang").contains(slug)) {
                    opt = sanPhamRepository.findByDuongDanSlug(slug);
                }
            }
        }
        if (opt.isEmpty() || !Boolean.TRUE.equals(opt.get().getKichHoat())) {
            return null;
        }
        SanPham sp = opt.get();
        sanPhamService.lamGiauThongTinHienThi(Collections.singletonList(sp));
        return sp;
    }

    private Map<Long, DanhMuc> loadCategoryMap() {
        return danhMucRepository.findAll().stream()
                .filter(d -> d.getId() != null)
                .collect(Collectors.toMap(DanhMuc::getId, d -> d, (a, b) -> a));
    }

    private Set<Long> getActiveCategoryIdSet(Map<Long, DanhMuc> byId) {
        Set<Long> activeIds = new HashSet<>();
        for (DanhMuc dm : byId.values()) {
            if (isCategoryChainActive(dm, byId)) {
                activeIds.add(dm.getId());
            }
        }
        return activeIds;
    }

    private boolean isCategoryChainActive(DanhMuc dm, Map<Long, DanhMuc> byId) {
        Set<Long> visited = new HashSet<>();
        DanhMuc cursor = dm;
        while (cursor != null) {
            if (cursor.getId() == null || !visited.add(cursor.getId())) {
                return false;
            }
            if (Boolean.FALSE.equals(cursor.getKichHoat())) {
                return false;
            }
            cursor = cursor.getMaDanhMucCha() != null ? byId.get(cursor.getMaDanhMucCha()) : null;
        }
        return true;
    }

    private String resolveCategoryHierarchyText(SanPham sp, Map<Long, DanhMuc> byId) {
        if (sp == null || sp.getMaDanhMucId() == null) {
            return nullToEmpty(sp != null ? sp.getTenDanhMuc() : null);
        }
        List<String> names = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        DanhMuc cur = byId.get(sp.getMaDanhMucId());
        while (cur != null && cur.getId() != null && seen.add(cur.getId())) {
            if (cur.getTenDanhMuc() != null) {
                names.add(cur.getTenDanhMuc());
            }
            cur = cur.getMaDanhMucCha() != null ? byId.get(cur.getMaDanhMucCha()) : null;
        }
        if (sp.getTenDanhMuc() != null) {
            names.add(sp.getTenDanhMuc());
        }
        return String.join(" ", names);
    }

    private List<SanPham> filterVisibleActiveProducts(List<SanPham> raw, Set<Long> activeCategoryIds) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        return raw.stream()
                .filter(sp -> sp != null && Boolean.TRUE.equals(sp.getKichHoat()))
                .filter(sp -> sp.getMaDanhMucId() != null && activeCategoryIds.contains(sp.getMaDanhMucId()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private boolean isProductSearchQuery(String norm, String rawLower) {
        if (containsAnyWordOrPhrase(norm, List.of(
                "ao", "quan", "polo", "so mi", "thun", "jean", "jeans", "kaki", "quan tay",
                "short", "hoodie", "sweater", "blazer", "vest", "gile",
                "giay", "sneaker", "sandal", "dep", "cao got", "bot", "boot",
                "tui", "balo", "dong ho", "kinh mat", "that lung", "trang suc",
                "do bo", "do the thao", "ao khoac", "so sanh",
                "tim", "mua", "goi y", "ban chay", "san pham"))) {
            return true;
        }
        return ACCENTED_WALLET_PATTERN.matcher(rawLower).find()
                || ACCENTED_HAT_PATTERN.matcher(rawLower).find()
                || ACCENTED_DRESS_PATTERN.matcher(rawLower).find()
                || containsAnyWordOrPhrase(norm, List.of("vi da", "vi nam", "vi nu", "mu luoi trai", "chan vay", "ao kieu"));
    }

    private boolean isAskingAboutCurrentProduct(String norm) {
        return containsAnyWordOrPhrase(norm, List.of("san pham nay", "mau nay", "ao nay", "quan nay", "chiec nay",
                "mon nay", "chat lieu", "chat vai", "form", "con size", "con mau", "con hang",
                "gia bao nhieu", "bao nhieu tien", "mac mat", "nong khong"));
    }

    private boolean matchesPriceFilter(SanPham sp, Map<Long, ChiTietFlashSale> fsMap,
                                       BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice == null && maxPrice == null) {
            return true;
        }
        BigDecimal low = sp.getGiaThapNhat() != null ? sp.getGiaThapNhat() : sp.getGiaCoBan();
        BigDecimal high = sp.getGiaCaoNhat() != null ? sp.getGiaCaoNhat() : low;
        if (fsMap != null && sp.getDanhSachBienThe() != null) {
            Optional<BigDecimal> fsMin = sp.getDanhSachBienThe().stream()
                    .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                    .map(bt -> fsMap.get(bt.getId()))
                    .filter(ct -> ct != null && ct.getGiaFlashSale() != null
                            && ct.getSoLuongMoBan() != null
                            && (ct.getSoLuongDaBan() == null || ct.getSoLuongDaBan() < ct.getSoLuongMoBan()))
                    .map(ChiTietFlashSale::getGiaFlashSale)
                    .min(BigDecimal::compareTo);
            if (fsMin.isPresent() && (low == null || fsMin.get().compareTo(low) < 0)) {
                low = fsMin.get();
            }
        }
        if (low == null) {
            return false;
        }
        if (minPrice != null && high.compareTo(minPrice) < 0) {
            return false;
        }
        if (maxPrice != null && low.compareTo(maxPrice) > 0) {
            return false;
        }
        return true;
    }

    private boolean hasInStockSize(SanPham sp, String requestedSize) {
        List<BienTheSanPham> variants = sp.getDanhSachBienThe();
        if (variants == null || variants.isEmpty()) {
            return false;
        }
        return variants.stream().anyMatch(bt -> Boolean.TRUE.equals(bt.getKichHoat())
                && bt.getSoLuong() != null && bt.getSoLuong() > 0
                && bt.getMaKichThuoc() != null
                && normalizeSizeCode(bt.getMaKichThuoc()).equalsIgnoreCase(requestedSize));
    }

    private boolean hasInStockColor(SanPham sp, ColorCriteria color) {
        List<BienTheSanPham> variants = sp.getDanhSachBienThe();
        if (variants == null || variants.isEmpty()) {
            return false;
        }
        return variants.stream()
                .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                .map(BienTheSanPham::getTenMauSac)
                .filter(Objects::nonNull)
                .map(ChatbotGroundingService::normalizeText)
                .anyMatch(mauNorm -> color.keywords().stream().anyMatch(kw -> containsWordOrPhrase(mauNorm, kw)));
    }

    /**
     * Lọc giới tính theo cột thật {@code san_pham.gioi_tinh} (giống bộ lọc gioiTinh ở /cua-hang):
     * khách hỏi đồ nam chỉ nhận NAM hoặc UNISEX, hỏi đồ nữ chỉ nhận NU hoặc UNISEX.
     */
    static boolean matchesGenderFilter(SanPham sp, GenderFilter gender) {
        if (gender == null) {
            return true;
        }
        String gt = SanPham.chuanHoaGioiTinh(sp.getGioiTinh());
        if (gender == GenderFilter.MEN) {
            return "NAM".equals(gt) || "UNISEX".equals(gt);
        }
        return "NU".equals(gt) || "UNISEX".equals(gt);
    }

    /** Giá trị tham số gioiTinh của /cua-hang tương ứng với giới tính khách hỏi. */
    static String toStorefrontGenderParam(GenderFilter gender) {
        if (gender == null) {
            return null;
        }
        return gender == GenderFilter.MEN ? "NAM" : "NU";
    }

    private int scoreProductRelevance(SanPham sp, List<String> tokens, List<String> requestedTypes,
                                      GenderFilter requestedGender, Map<Long, DanhMuc> categoryById,
                                      String fullNorm) {
        String catText = normalizeText(resolveCategoryHierarchyText(sp, categoryById));
        String title = normalizeText(nullToEmpty(sp.getTenSanPham()));
        String slug = normalizeText(nullToEmpty(sp.getDuongDanSlug()).replace("-", " "));
        String materialAndFit = normalizeText(nullToEmpty(sp.getChatLieu()) + " " + nullToEmpty(sp.getFormDang()));
        String inStockColors = normalizeText(String.join(" ", extractAvailableColors(sp)));
        String hay = String.join(" ", title, catText, slug, materialAndFit, inStockColors).trim();

        int score = 0;
        if (!requestedTypes.isEmpty()) {
            boolean matchesAnyType = requestedTypes.stream().anyMatch(t -> containsWordOrPhrase(hay, t));
            if (!matchesAnyType) {
                return -100;
            }
            score += 25;
        }

        for (String t : tokens) {
            if (containsWordOrPhrase(title, t) || containsWordOrPhrase(catText, t)) {
                score += 12;
            } else if (containsWordOrPhrase(inStockColors, t) || containsWordOrPhrase(materialAndFit, t) || containsWordOrPhrase(slug, t)) {
                score += 8;
            }
        }

        // Ưu tiên sản phẩm đúng hẳn giới tính khách hỏi (theo cột gioi_tinh) hơn sản phẩm UNISEX
        String gt = SanPham.chuanHoaGioiTinh(sp.getGioiTinh());
        if ((requestedGender == GenderFilter.MEN && "NAM".equals(gt))
                || (requestedGender == GenderFilter.WOMEN && "NU".equals(gt))) {
            score += 10;
        }
        return score;
    }

    private List<String> extractAvailableColors(SanPham sp) {
        if (sp == null || sp.getDanhSachBienThe() == null) {
            return Collections.emptyList();
        }
        return sp.getDanhSachBienThe().stream()
                .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                .map(BienTheSanPham::getTenMauSac)
                .filter(m -> m != null && !m.isBlank())
                .distinct()
                .toList();
    }

    private List<String> extractAvailableSizes(SanPham sp) {
        if (sp == null || sp.getDanhSachBienThe() == null) {
            return Collections.emptyList();
        }
        return sp.getDanhSachBienThe().stream()
                .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                .map(BienTheSanPham::getMaKichThuoc)
                .filter(s -> s != null && !s.isBlank())
                .distinct()
                .toList();
    }

    private ChatbotProductCard toProductCard(SanPham sp, Map<Long, ChiTietFlashSale> fsMap) {
        BigDecimal giaMin = sp.getGiaThapNhat() != null ? sp.getGiaThapNhat() : sp.getGiaCoBan();
        BigDecimal giaMax = sp.getGiaCaoNhat() != null ? sp.getGiaCaoNhat() : giaMin;
        Locale vi = Locale.forLanguageTag("vi-VN");
        String priceText = giaMax != null && giaMin != null && giaMax.compareTo(giaMin) > 0
                ? String.format(vi, "%,d – %,d ₫", giaMin.longValue(), giaMax.longValue())
                : String.format(vi, "%,d ₫", giaMin != null ? giaMin.longValue() : 0L);

        String fsPriceText = null;
        if (fsMap != null && sp.getDanhSachBienThe() != null) {
            Optional<BigDecimal> minFs = sp.getDanhSachBienThe().stream()
                    .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                    .map(bt -> fsMap.get(bt.getId()))
                    .filter(ct -> ct != null && ct.getGiaFlashSale() != null
                            && ct.getSoLuongMoBan() != null
                            && (ct.getSoLuongDaBan() == null || ct.getSoLuongDaBan() < ct.getSoLuongMoBan()))
                    .map(ChiTietFlashSale::getGiaFlashSale)
                    .min(BigDecimal::compareTo);
            if (minFs.isPresent()) {
                fsPriceText = String.format(vi, "%,d ₫", minFs.get().longValue());
            }
        }

        String img = (sp.getAnhDaiDienUrl() != null && !sp.getAnhDaiDienUrl().isBlank())
                ? sp.getAnhDaiDienUrl()
                : "/images/tam/san-pham.jpg";

        return ChatbotProductCard.builder()
                .id(sp.getId())
                .name(sp.getTenSanPham())
                .categoryName(sp.getTenDanhMuc())
                .priceText(priceText)
                .flashSalePriceText(fsPriceText)
                .inStock(sp.getTongTonKho() > 0)
                .stockQuantity(sp.getTongTonKho())
                .url("/cua-hang/san-pham/" + sp.getId())
                .imageUrl(img)
                .material(sp.getChatLieu())
                .fit(sp.getFormDang())
                .availableColors(extractAvailableColors(sp))
                .availableSizes(extractAvailableSizes(sp))
                .build();
    }

    private ChatbotOrderSummary mapOrderSummary(DonHang dh, String moTaTrangThai, boolean maskedForGuest) {
        Locale vi = Locale.forLanguageTag("vi-VN");
        String statusCode = dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getMaTrangThai() : "CHO_XAC_NHAN";
        String statusLabel = resolveStatusLabel(dh);
        String paymentStatus = dh.isDaThanhToan() ? "Đã thanh toán" : "Chưa thanh toán";
        String total = String.format(vi, "%,d ₫", dh.getTongThanhToan() != null ? dh.getTongThanhToan().longValue() : 0L);
        return ChatbotOrderSummary.builder()
                .orderCode(dh.getMaDonHang())
                .statusCode(statusCode)
                .statusLabel(statusLabel)
                .statusDescription(moTaTrangThai != null && !moTaTrangThai.isBlank() ? moTaTrangThai : statusLabel)
                .paymentStatus(paymentStatus)
                .totalAmountText(total)
                .url(maskedForGuest ? "/khach-hang/dang-nhap?redirect=/khach-hang/don-hang" : "/khach-hang/don-hang/" + dh.getMaDonHang())
                .maskedForGuest(maskedForGuest)
                .build();
    }

    private String resolveStatusLabel(DonHang dh) {
        return (dh.getTrangThaiDonHang() != null && dh.getTrangThaiDonHang().getTenTrangThai() != null)
                ? dh.getTrangThaiDonHang().getTenTrangThai()
                : "Đang xử lý";
    }

    private String describeCardsForPrompt(List<ChatbotProductCard> cards) {
        return cards.stream()
                .map(c -> {
                    String colors = (c.getAvailableColors() != null && !c.getAvailableColors().isEmpty())
                            ? String.join(", ", c.getAvailableColors())
                            : "Chưa rõ";
                    String sizes = (c.getAvailableSizes() != null && !c.getAvailableSizes().isEmpty())
                            ? String.join(", ", c.getAvailableSizes())
                            : "Chưa rõ";
                    return c.getName()
                            + " (danh mục " + nullToEmpty(c.getCategoryName())
                            + ", giá " + c.getPriceText()
                            + (c.getFlashSalePriceText() != null ? ", Flash Sale " + c.getFlashSalePriceText() : "")
                            + ", màu còn hàng: " + colors
                            + ", size còn hàng: " + sizes
                            + ", tồn " + c.getStockQuantity()
                            + ", chất liệu " + nullToEmpty(c.getMaterial())
                            + ", link " + c.getUrl() + ")";
                })
                .collect(Collectors.joining("; "));
    }

    private String detectProvinceMention(String norm) {
        if (containsAnyWordOrPhrase(norm, List.of("sai gon", "hcm", "ho chi minh"))) {
            return "TP. Hồ Chí Minh";
        }
        for (List<String> provinces : PhiVanChuyenService.TINH_THANH_THEO_VUNG.values()) {
            for (String p : provinces) {
                String pNorm = normalizeText(p).replace("tp. ", "").replace("tp ", "").trim();
                if (containsWordOrPhrase(norm, pNorm)) {
                    return p;
                }
            }
        }
        return null;
    }

    private boolean matchesOrderPhone(DonHang dh, String normalizedInputPhone) {
        if (normalizedInputPhone.equals(normalizePhone(dh.getSoDienThoaiNhan()))) {
            return true;
        }
        return dh.getKhachHang() != null && normalizedInputPhone.equals(normalizePhone(dh.getKhachHang().getSoDienThoai()));
    }

    private static void addActionLink(List<ChatbotActionLink> links, String label, String url) {
        if (links.stream().noneMatch(l -> Objects.equals(l.getUrl(), url))) {
            links.add(new ChatbotActionLink(label, url));
        }
    }

    private static List<ChatbotProductCard> deduplicateProducts(List<ChatbotProductCard> raw) {
        Map<Long, ChatbotProductCard> unique = new LinkedHashMap<>();
        for (ChatbotProductCard p : raw) {
            if (p != null && p.getId() != null) {
                unique.putIfAbsent(p.getId(), p);
            }
        }
        return unique.values().stream().limit(4).toList();
    }

    private static List<String> suggestQuickReplies(ChatbotIntent intent) {
        return switch (intent) {
            case PRODUCT_SEARCH -> List.of("Tư vấn chọn size", "Mã giảm giá hôm nay", "Phí vận chuyển");
            case SIZE_GUIDE -> List.of("1m70 nặng 65kg mặc size nào", "Chính sách đổi trả 7 ngày", "Tìm áo polo");
            case SHIPPING -> List.of("Mã giảm giá Freeship", "Phương thức thanh toán", "Kiểm tra đơn hàng");
            case VOUCHER, FLASH_SALE, COMBO -> List.of("Tìm áo polo dưới 350k", "Phí vận chuyển", "Hội viên Simplain Club");
            default -> defaultQuickReplies();
        };
    }

    private static Integer parseHeightCm(String norm) {
        Matcher m1 = HEIGHT_M_CM_PATTERN.matcher(norm);
        if (m1.find()) {
            return Integer.parseInt(m1.group(1)) * 100 + Integer.parseInt(m1.group(2));
        }
        Matcher m2 = HEIGHT_CM_PATTERN.matcher(norm);
        return m2.find() ? Integer.parseInt(m2.group(1)) : null;
    }

    private static Integer parseWeightKg(String norm) {
        Matcher m = WEIGHT_PATTERN.matcher(norm);
        if (m.find()) {
            int kg = Integer.parseInt(m.group(1));
            return (kg >= 30 && kg <= 160) ? kg : null;
        }
        return null;
    }

    static String recommendApparelSize(Integer heightCm, Integer weightKg, String formDang) {
        int scoreByWeight = 2;
        if (weightKg != null) {
            if (weightKg <= 57) scoreByWeight = 0;
            else if (weightKg <= 66) scoreByWeight = 1;
            else if (weightKg <= 75) scoreByWeight = 2;
            else if (weightKg <= 84) scoreByWeight = 3;
            else scoreByWeight = 4;
        }
        int scoreByHeight = scoreByWeight;
        if (heightCm != null) {
            if (heightCm < 165) scoreByHeight = 0;
            else if (heightCm < 172) scoreByHeight = 1;
            else if (heightCm < 178) scoreByHeight = 2;
            else if (heightCm < 184) scoreByHeight = 3;
            else scoreByHeight = 4;
        }
        int idx = Math.max(scoreByWeight, scoreByHeight);
        if (formDang != null) {
            String fNorm = normalizeText(formDang);
            if ((fNorm.contains("oversize") || fNorm.contains("loose") || fNorm.contains("boxy"))
                    && heightCm != null && weightKg != null && Math.abs(scoreByWeight - scoreByHeight) >= 1) {
                idx = Math.min(scoreByWeight, scoreByHeight);
            }
        }
        return switch (idx) {
            case 0 -> "Size S";
            case 1 -> "Size M";
            case 2 -> "Size L";
            case 3 -> "Size XL";
            default -> "Size 2XL";
        };
    }

    private static BigDecimal extractPriceThreshold(Pattern pattern, String norm) {
        Matcher m = pattern.matcher(norm);
        return m.find() ? parsePriceValue(m.group(1), m.group(2)) : null;
    }

    static BigDecimal parsePriceValue(String numPart, String unit) {
        if (numPart == null || numPart.isBlank()) {
            return null;
        }
        String clean = numPart.trim();
        try {
            BigDecimal base;
            if (clean.matches("^\\d+(?:[.,]\\d{3})+$")) {
                base = new BigDecimal(clean.replace(".", "").replace(",", ""));
            } else {
                base = new BigDecimal(clean.replace(",", "."));
            }
            if (unit != null) {
                if (unit.equals("k") || unit.equals("ngan") || unit.equals("nghin")) {
                    base = base.multiply(BigDecimal.valueOf(1000L));
                } else if (unit.equals("tr") || unit.equals("trieu")) {
                    base = base.multiply(BigDecimal.valueOf(1_000_000L));
                }
            } else if (base.compareTo(BigDecimal.valueOf(1000L)) < 0) {
                base = base.multiply(BigDecimal.valueOf(1000L));
            }
            return BigDecimal.valueOf(base.longValue());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String extractRequestedSize(String norm) {
        Matcher m = SIZE_KEYWORD_PATTERN.matcher(norm);
        if (m.find()) {
            return normalizeSizeCode(m.group(1));
        }
        Matcher m2 = FOOTWEAR_OR_PANTS_NUMERIC_SIZE.matcher(norm);
        return m2.find() ? normalizeSizeCode(m2.group(1)) : null;
    }

    private static String normalizeSizeCode(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("^size\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static ColorCriteria extractRequestedColor(String rawLower, String norm) {
        if (ACCENTED_RED_PATTERN.matcher(rawLower).find() || containsWordOrPhrase(norm, "mau do")) {
            return COLOR_CATALOG.get(0);
        }
        for (int i = 1; i < COLOR_CATALOG.size(); i++) {
            ColorCriteria cc = COLOR_CATALOG.get(i);
            for (String kw : cc.keywords()) {
                if (containsWordOrPhrase(norm, kw)) {
                    return cc;
                }
            }
        }
        return null;
    }

    private static GenderFilter extractRequestedGender(String rawLower, String norm) {
        String geoCleaned = norm
                .replaceAll("\\bviet nam\\b", " ")
                .replaceAll("\\bmien nam\\b", " ")
                .replaceAll("\\bha nam\\b", " ")
                .replaceAll("\\bquang nam\\b", " ");
        boolean hasMen = containsWordOrPhrase(geoCleaned, "nam");
        boolean hasWomen = ACCENTED_WOMEN_PATTERN.matcher(rawLower).find()
                || containsWordOrPhrase(geoCleaned, "nu")
                || containsAnyWordOrPhrase(geoCleaned, WOMEN_SIGNALS)
                || ACCENTED_DRESS_PATTERN.matcher(rawLower).find();
        if (hasMen && !hasWomen) {
            return GenderFilter.MEN;
        }
        if (hasWomen && !hasMen) {
            return GenderFilter.WOMEN;
        }
        return null;
    }

    private static List<String> extractRequestedSpecificTypes(String norm) {
        List<String> matched = new ArrayList<>();
        for (String t : SPECIFIC_PRODUCT_TYPES) {
            if (containsWordOrPhrase(norm, t)) {
                matched.add(t);
            }
        }
        if (!matched.isEmpty()) {
            return matched;
        }
        for (String b : BROAD_PRODUCT_TYPES) {
            if (containsWordOrPhrase(norm, b)) {
                matched.add(b);
            }
        }
        return matched;
    }

    private static List<String> extractSearchTokens(String norm) {
        String cleaned = norm
                .replaceAll("(?:duoi|tren|tu|den)\\s*\\d+(?:[.,]\\d+)?\\s*(?:k|ngan|nghin|tr|trieu|d|dong)?", " ")
                .replaceAll("\\b\\d+(?:[.,]\\d+)?\\s*(?:k|ngan|nghin|tr|trieu|dong)\\b", " ")
                .replaceAll("\\b(?:size|co|so)\\s*(?:3xl|2xl|xxl|xl|xs|s|m|l|freesize|[2-4][0-9])\\b", " ")
                .replaceAll("\\b(?:giay|sneaker|sandal|dep|bot|boot|quan|jean|jeans|kaki|short|tay)\\s+[2-4][0-9]\\b", " ")
                .replaceAll("\\b(?:viet nam|mien nam|ha nam|quang nam)\\b", " ")
                .replaceAll("[^a-z0-9\\s]", " ");
        List<String> tokens = new ArrayList<>();
        for (String w : cleaned.split("\\s+")) {
            if (w.length() >= 2 && !STOP_WORDS.contains(w) && !tokens.contains(w)) {
                tokens.add(w);
            }
        }
        return tokens;
    }

    private static String extractOrderCode(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher m = ORDER_CODE_PATTERN.matcher(text.trim());
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    private static String extractPhone(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher m = PHONE_PATTERN.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.startsWith("84") && digits.length() >= 10) {
            digits = "0" + digits.substring(2);
        }
        return digits.matches("^0[35789][0-9]{8}$") ? digits : null;
    }

    static String normalizeText(String input) {
        if (input == null) {
            return "";
        }
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    static boolean containsWordOrPhrase(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isBlank()) {
            return false;
        }
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(needle) + "(?![a-z0-9])");
        return p.matcher(haystack).find();
    }

    private static boolean containsAnyWordOrPhrase(String haystack, List<String> needles) {
        for (String n : needles) {
            if (containsWordOrPhrase(haystack, n)) {
                return true;
            }
        }
        return false;
    }

    private static String firstNonBlank(String a, String b) {
        return (a != null && !a.isBlank()) ? a : b;
    }

    private static String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    public static List<String> defaultQuickReplies() {
        return List.of(
                "Tìm áo polo dưới 350k",
                "Tư vấn chọn size",
                "Phí vận chuyển",
                "Mã giảm giá hôm nay",
                "Kiểm tra đơn hàng"
        );
    }
}
