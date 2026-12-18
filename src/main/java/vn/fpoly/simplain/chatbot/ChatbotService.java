package vn.fpoly.simplain.chatbot;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;

import java.util.Collections;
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

        if (completion.isPresent()) {
            String cleanReply = sanitizeReply(completion.get().content());
            if (!cleanReply.isBlank()) {
                reply = cleanReply;
                poweredBy = "AI + Dữ liệu Simplain (" + completion.get().modelUsed() + ")";
                modelUsed = completion.get().modelUsed();
            } else {
                reply = unavailableMessage();
                poweredBy = "Kết nối LLM tạm gián đoạn";
                modelUsed = "unavailable";
            }
        } else {
            reply = unavailableMessage();
            poweredBy = "Kết nối LLM tạm gián đoạn";
            modelUsed = "unavailable";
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

    private static String sanitizeReply(String text) {
        if (text == null) {
            return "";
        }
        String clean = text.replaceAll("<[^>]*>", "").trim();
        if (clean.length() > 1400) {
            clean = clean.substring(0, 1400).trim() + "...";
        }
        return clean;
    }
}
