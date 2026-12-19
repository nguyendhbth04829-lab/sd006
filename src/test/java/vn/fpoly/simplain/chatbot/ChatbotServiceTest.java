package vn.fpoly.simplain.chatbot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử ngoại tuyến ChatbotService: lọc chữ CJK/Markdown khỏi câu trả lời LLM
 * và câu trả lời dự phòng đọc thẳng dữ liệu CSDL khi cả 3 cổng LLM đều lỗi.
 */
@DisplayName("ChatbotService: làm sạch câu trả lời & dự phòng khi LLM lỗi")
class ChatbotServiceTest {

    @Test
    @DisplayName("Loại bỏ chữ Hán rò rỉ và Markdown thô")
    void sanitizeReply_BoChuHanVaMarkdown() {
        String clean = ChatbotService.sanitizeReply("Dạ, mình推荐 (gợi ý) 2 mẫu **Áo polo** giá [280.000đ](/cua-hang/san-pham/1).");
        assertFalse(clean.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN), clean);
        assertFalse(clean.contains("**"));
        assertFalse(clean.contains("]("));
        assertTrue(clean.contains("mình (gợi ý) 2 mẫu Áo polo giá 280.000đ"), clean);
    }

    @Test
    @DisplayName("Cả 3 cổng LLM lỗi nhưng đã có sản phẩm thật -> tóm tắt từ CSDL, giữ thẻ sản phẩm")
    void chat_LlmLoi_TraTomTatTuCsdl() {
        ChatbotGroundingService grounding = mock(ChatbotGroundingService.class);
        ChatbotLlmClient llm = mock(ChatbotLlmClient.class);
        ChatbotProductCard card = ChatbotProductCard.builder().id(1L).name("Áo khoác gió").priceText("449.000 ₫")
                .url("/cua-hang/san-pham/1").build();
        when(grounding.buildContext(any(), any())).thenReturn(ChatbotGroundingResult.builder()
                .intent(ChatbotIntent.PRODUCT_SEARCH).groundedFacts("facts").products(List.of(card)).build());
        when(llm.generateReply(anyString(), any(), anyString())).thenReturn(Optional.empty());

        ChatbotChatResponse res = new ChatbotService(grounding, llm)
                .chat(ChatbotChatRequest.builder().message("Áo khoác dưới 1.5tr").build(), null);

        assertEquals("db-fallback", res.getModelUsed());
        assertTrue(res.getReply().contains("Áo khoác gió"));
        assertTrue(res.getReply().contains("449.000"));
        assertFalse(res.getReply().contains("quá tải"));
        assertEquals(1, res.getProducts().size());
    }

    @Test
    @DisplayName("LLM lỗi và không có dữ liệu cụ thể -> báo tạm gián đoạn")
    void chat_LlmLoi_KhongCoDuLieu_BaoGianDoan() {
        ChatbotGroundingService grounding = mock(ChatbotGroundingService.class);
        ChatbotLlmClient llm = mock(ChatbotLlmClient.class);
        when(grounding.buildContext(any(), any())).thenReturn(ChatbotGroundingResult.builder()
                .intent(ChatbotIntent.GREETING).groundedFacts("facts").build());
        when(llm.generateReply(anyString(), any(), anyString())).thenReturn(Optional.empty());

        ChatbotChatResponse res = new ChatbotService(grounding, llm)
                .chat(ChatbotChatRequest.builder().message("Chào shop").build(), null);
        assertEquals("unavailable", res.getModelUsed());
    }
}
