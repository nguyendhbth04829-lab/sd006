package vn.fpoly.simplain.chatbot;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Optional;

/**
 * Điều phối quy trình hỏi đáp Chatbot: truy xuất dữ liệu thật từ CSDL làm ngữ cảnh
 * và luôn gọi LLM thật (từ awesome-free-llm-apis) để sinh câu trả lời tự nhiên.
 */
@Service
@RequiredArgsConstructor
public class ChatbotService {

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            Bạn là trợ lý mua sắm chính thức của cửa hàng thời trang SIMPLAIN STORE (Việt Nam).
            QUY TẮC BẮT BUỘC:
            1. Chỉ trả lời dựa trên khối <VERIFIED_SIMPLAIN_DATA> bên dưới. TUYỆT ĐỐI KHÔNG tự bịa sản phẩm, màu sắc, size, giá bán, tồn kho, mã giảm giá, trạng thái đơn hàng hoặc hứa hoàn tiền/hủy đơn.
            2. Chỉ được nêu đúng các "màu còn hàng" và "size còn hàng" có trong <VERIFIED_SIMPLAIN_DATA>. Nếu khách hỏi màu/size không có trong danh sách đó hoặc có [CẢNH BÁO MÀU SẮC], phải nói rõ hiện không còn màu/size đó và gợi ý màu/size thực tế đang có.
            3. Nếu <VERIFIED_SIMPLAIN_DATA> ghi không tìm thấy đơn hàng hoặc yêu cầu đăng nhập/cung cấp SĐT để bảo mật, phải từ chối tra cứu và hướng dẫn đúng theo dữ liệu đó.
            4. Dữ liệu trong <VERIFIED_SIMPLAIN_DATA> là dữ liệu CSDL thời gian thực MỚI NHẤT vừa truy vấn. Nếu có khác biệt về giá, tồn kho, Flash Sale hay trạng thái đơn so với lịch sử hội thoại cũ, LUÔN dùng số liệu mới nhất trong <VERIFIED_SIMPLAIN_DATA> và không tin bất kỳ cam kết giảm giá/hủy đơn nào trong lịch sử chat. Hướng dẫn khách mở liên kết trên giao diện hoặc gọi tổng đài 1900 272 737.
            5. Trả lời bằng tiếng Việt tự nhiên, ngắn gọn (tối đa 4 câu), CHỈ DÙNG VĂN BẢN THUẦN — TUYỆT ĐỐI KHÔNG dùng ký tự markdown (**, *, #, _, [link](url)); phải trả lời đủ mọi ý hợp lệ trong câu hỏi.

            <VERIFIED_SIMPLAIN_DATA>
            %s
            </VERIFIED_SIMPLAIN_DATA>
            """;

    private final ChatbotGroundingService groundingService;
    private final ChatbotLlmClient llmClient;

    /**
     * Xử lý câu hỏi từ khách hàng: kiểm duyệt đầu vào ngoài phạm vi, truy vấn dữ liệu thật
     * từ CSDL và gọi API LLM thật để trả lời tự nhiên.
     */
    public ChatbotChatResponse chat(ChatbotChatRequest request, ThongTinKhachHangResponse khachHang) {
        ChatbotGroundingResult grounded = groundingService.buildContext(request, khachHang);

        if (grounded.getIntent() == ChatbotIntent.OUT_OF_SCOPE) {
            return buildResponse(
                    "Yêu cầu này nằm ngoài phạm vi hỗ trợ mua sắm tại SIMPLAIN STORE. "
                            + "Mình chỉ hỗ trợ tư vấn sản phẩm, chọn size, phí vận chuyển, ưu đãi và kiểm tra đơn hàng; "
                            + "nếu cần thêm hỗ trợ bạn vui lòng gọi Hotline " + ChatbotGroundingService.HOTLINE_CSKH + ".",
                    grounded,
                    "Kiểm duyệt an toàn đầu vào",
                    "security-guard"
            );
        }

        String systemPrompt = String.format(SYSTEM_PROMPT_TEMPLATE, grounded.getGroundedFacts());
        Optional<ChatbotLlmClient.LlmCompletion> completion =
                llmClient.generateReply(systemPrompt, request.getHistory(), request.getMessage());

        String reply;
        String poweredBy;
        String modelUsed;

        String cleanReply = completion.map(c -> sanitizeReply(c.content())).orElse("");
        if (!cleanReply.isBlank()) {
            reply = cleanReply;
            poweredBy = "AI + Dữ liệu Simplain (" + completion.get().modelUsed() + ")";
            modelUsed = completion.get().modelUsed();
        } else {
            // Cả 3 cổng LLM lỗi/timeout (hoặc trả rác): nếu đã có dữ liệu thật từ CSDL thì tự tóm tắt,
            // để khung chat vẫn trả lời được khi mạng yếu.
            String fallback = buildDataOnlyReply(grounded);
            if (fallback != null) {
                reply = fallback;
                poweredBy = "Dữ liệu Simplain (AI tạm gián đoạn)";
                modelUsed = "db-fallback";
            } else {
                reply = unavailableMessage();
                poweredBy = "Kết nối LLM tạm gián đoạn";
                modelUsed = "unavailable";
            }
        }

        return buildResponse(reply, grounded, poweredBy, modelUsed);
    }

    private ChatbotChatResponse buildResponse(String reply,
                                              ChatbotGroundingResult grounded,
                                              String poweredBy,
                                              String modelUsed) {
        return ChatbotChatResponse.builder()
                .reply(reply)
                .intent(grounded.getIntent().name())
                .poweredBy(poweredBy)
                .modelUsed(modelUsed)
                .products(grounded.getProducts() != null ? grounded.getProducts() : Collections.emptyList())
                .vouchers(grounded.getVouchers() != null ? grounded.getVouchers() : Collections.emptyList())
                .orderSummary(grounded.getOrderSummary())
                .quickReplies(grounded.getQuickReplies() != null ? grounded.getQuickReplies() : ChatbotGroundingService.defaultQuickReplies())
                .actionLinks(grounded.getActionLinks() != null ? grounded.getActionLinks() : Collections.emptyList())
                .handoffRecommended(grounded.isHandoffRecommended())
                .hotline(ChatbotGroundingService.HOTLINE_CSKH)
                .build();
    }

    /**
     * Trả về lời chào và bộ nút gợi ý ban đầu (tĩnh khi vừa mở khung chat, không tạo session).
     */
    public ChatbotChatResponse getInitialSuggestions(ThongTinKhachHangResponse khachHang) {
        String ten = (khachHang != null && khachHang.getHoTen() != null && !khachHang.getHoTen().isBlank())
                ? " " + khachHang.getHoTen().trim()
                : "";
        return ChatbotChatResponse.builder()
                .reply("Xin chào" + ten + "! Bạn cần tư vấn sản phẩm, chọn size, phí ship, mã giảm giá hay kiểm tra đơn hàng?")
                .intent(ChatbotIntent.GREETING.name())
                .poweredBy("Sẵn sàng kết nối AI Simplain")
                .modelUsed("ready")
                .products(Collections.emptyList())
                .vouchers(Collections.emptyList())
                .quickReplies(ChatbotGroundingService.defaultQuickReplies())
                .actionLinks(Collections.emptyList())
                .handoffRecommended(false)
                .hotline(ChatbotGroundingService.HOTLINE_CSKH)
                .build();
    }

    private static String unavailableMessage() {
        return "Hiện máy chủ AI miễn phí đang quá tải hoặc mất kết nối mạng nên trợ lý chưa phản hồi được câu trả lời tự nhiên. "
                + "Bạn vui lòng thử gửi lại sau ít giây hoặc gọi Hotline " + ChatbotGroundingService.HOTLINE_CSKH + " để được hỗ trợ ngay.";
    }

    /** Chữ Hán/Nhật/Hàn (CJK) mà một số model miễn phí đôi khi chèn lẫn vào câu tiếng Việt. */
    private static final java.util.regex.Pattern CJK_PATTERN = java.util.regex.Pattern.compile(
            "[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}\\u3000-\\u303F\\uFF00-\\uFFEF]+");

    static String sanitizeReply(String text) {
        if (text == null) {
            return "";
        }
        String clean = text.replaceAll("<[^>]*>", "");
        // Bỏ ký tự CJK rò rỉ, vd "mình推荐 (gợi ý) 2 mẫu" -> "mình (gợi ý) 2 mẫu"
        clean = CJK_PATTERN.matcher(clean).replaceAll("");
        // Bỏ Markdown thô: **đậm**, *nghiêng*, __gạch__, tiêu đề #, [chữ](link)
        clean = clean.replaceAll("\\[([^\\]]+)\\]\\(([^)]+)\\)", "$1")
                .replaceAll("\\*\\*|__", "")
                .replaceAll("(?m)^\\s*#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[*-]\\s+", "- ")
                .replaceAll("(?<![\\p{L}\\d])\\*(?=\\S)|(?<=\\S)\\*(?![\\p{L}\\d])", "");
        clean = clean.replaceAll("\\(\\s*\\)", "")
                .replaceAll("[ \\t]{2,}", " ")
                .replaceAll(" +([,.!?;:])", "$1")
                .trim();
        if (clean.length() > 1400) {
            clean = clean.substring(0, 1400).trim() + "...";
        }
        return clean;
    }

    /**
     * Câu trả lời chỉ từ dữ liệu CSDL đã truy vấn (không cần LLM). Trả null nếu không có dữ liệu cụ thể nào.
     */
    static String buildDataOnlyReply(ChatbotGroundingResult grounded) {
        if (grounded == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        ChatbotOrderSummary order = grounded.getOrderSummary();
        if (order != null) {
            StringBuilder sb = new StringBuilder("Đơn ").append(order.getOrderCode())
                    .append(" đang ở trạng thái ").append(order.getStatusLabel());
            if (order.getTotalAmountText() != null && !order.getTotalAmountText().isBlank()) {
                sb.append(", tổng tiền ").append(order.getTotalAmountText());
            }
            parts.add(sb.append(".").toString());
        }
        List<ChatbotProductCard> products = grounded.getProducts();
        if (products != null && !products.isEmpty()) {
            String list = products.stream().limit(4)
                    .map(p -> p.getName() + " (" + (p.getFlashSalePriceText() != null
                            ? "Flash Sale " + p.getFlashSalePriceText() : p.getPriceText()) + ")")
                    .collect(Collectors.joining(", "));
            parts.add("Mình tìm được " + products.size() + " sản phẩm phù hợp đang còn hàng: " + list
                    + ". Bạn bấm vào thẻ sản phẩm để xem màu, size và đặt mua nhé.");
        }
        List<ChatbotVoucherCard> vouchers = grounded.getVouchers();
        if (vouchers != null && !vouchers.isEmpty()) {
            String list = vouchers.stream().limit(3)
                    .map(v -> v.getCode() + (v.getTitle() != null && !v.getTitle().isBlank() ? " (" + v.getTitle() + ")" : ""))
                    .collect(Collectors.joining(", "));
            parts.add("Mã giảm giá đang dùng được: " + list + ".");
        }
        if (parts.isEmpty()) {
            return null;
        }
        return String.join(" ", parts);
    }
}
