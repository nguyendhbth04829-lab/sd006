package vn.fpoly.simplain.chatbot;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Kết quả tổng hợp dữ liệu thật từ CSDL trước khi đưa cho LLM sinh câu trả lời.
 */
@Value
@Builder
public class ChatbotGroundingResult {

    ChatbotIntent intent;

    /** Dữ liệu thật đã kiểm chứng từ CSDL để nạp vào prompt hệ thống cho LLM. */
    String groundedFacts;

    List<ChatbotProductCard> products;
    List<ChatbotVoucherCard> vouchers;
    ChatbotOrderSummary orderSummary;
    List<String> quickReplies;
    List<ChatbotActionLink> actionLinks;
    boolean handoffRecommended;
}
