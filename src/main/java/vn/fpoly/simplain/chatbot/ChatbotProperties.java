package vn.fpoly.simplain.chatbot;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cấu hình kết nối LLM chuẩn OpenAI Chat Completions cho Chatbot cửa hàng.
 * Mặc định sử dụng các nhà cung cấp miễn phí vĩnh viễn từ awesome-free-llm-apis
 * (không cần thẻ tín dụng hay đăng ký API key ban đầu) và có dự phòng tự động.
 */
@Data
@Component
@ConfigurationProperties(prefix = "simplain.chatbot.llm")
public class ChatbotProperties {

    /** Bật/tắt gọi LLM từ xa (bật mặc định để luôn gọi API LLM thật với 3 tầng dự phòng). */
    private boolean enabled = true;

    /** Base URL chuẩn OpenAI-compatible của nhà cung cấp chính (mặc định: Kilo Code Free Gateway). */
    private String baseUrl = "https://api.kilo.ai/api/gateway";

    /** API key tùy chọn (để trống với gateway miễn phí ẩn danh; điền key khi dùng Groq/Gemini/OpenRouter). */
    private String apiKey = "";

    /** Tên model của nhà cung cấp chính (nhanh, ổn định, không tốn quota reasoning). */
    private String model = "nvidia/nemotron-3.5-lightning:free";

    /** Base URL nhà cung cấp dự phòng 1 (mặc định: Kilo Code Free router dự phòng). */
    private String fallbackBaseUrl = "https://api.kilo.ai/api/gateway";

    /** API key dự phòng 1 (tùy chọn). */
    private String fallbackApiKey = "";

    /** Tên model dự phòng 1. */
    private String fallbackModel = "kilo-auto/free";

    /** Base URL nhà cung cấp dự phòng 2 khác hạ tầng (OVHcloud AI Endpoints). */
    private String secondaryFallbackBaseUrl = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1";

    /** API key dự phòng 2 (tùy chọn). */
    private String secondaryFallbackApiKey = "";

    /** Tên model dự phòng 2. */
    private String secondaryFallbackModel = "gpt-oss-120b";

    /** Thời gian chờ tối đa (ms) cho mỗi lần gọi API LLM (đủ nhanh khi chuyển dự phòng). */
    private int timeoutMs = 7000;

    /** Số token sinh tối đa cho một lượt phản hồi (đủ cho cả model có reasoning lẫn nội dung trả lời). */
    private int maxTokens = 1500;

    /** Nhiệt độ sinh văn bản (thấp để hạn chế suy diễn sai dữ liệu cửa hàng). */
    private double temperature = 0.2;
}
