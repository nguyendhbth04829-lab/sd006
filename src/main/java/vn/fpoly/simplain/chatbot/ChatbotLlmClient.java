package vn.fpoly.simplain.chatbot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Khách hàng HTTP gọi API LLM miễn phí chuẩn OpenAI Chat Completions
 * (từ danh mục awesome-free-llm-apis: Kilo Code, OVHcloud, Groq, Gemini, OpenRouter...).
 * Hỗ trợ thử cổng chính rồi tự động chuyển cổng dự phòng khi gặp lỗi mạng hoặc giới hạn lượt.
 */
@Slf4j
@Component
public class ChatbotLlmClient {

    /**
     * Cổng thực thi POST JSON, tách thành giao diện nhỏ để dễ kiểm thử giả lập ngoại tuyến.
     */
    @FunctionalInterface
    public interface JsonHttpExecutor {
        HttpCallResult postJson(String endpointUrl, String apiKey, String jsonBody, int timeoutMs)
                throws IOException, InterruptedException;
    }

    public record HttpCallResult(int statusCode, String body) {}

    public record LlmCompletion(String content, String modelUsed) {}

    private final ChatbotProperties properties;
    private final ObjectMapper objectMapper;
    private final JsonHttpExecutor httpExecutor;

    @Autowired
    public ChatbotLlmClient(ChatbotProperties properties) {
        this(properties, new ObjectMapper(), taoHttpExecutorMacDinh(properties.getTimeoutMs()));
    }

    public ChatbotLlmClient(ChatbotProperties properties, ObjectMapper objectMapper, JsonHttpExecutor httpExecutor) {
        this.properties = properties;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.httpExecutor = httpExecutor != null ? httpExecutor : taoHttpExecutorMacDinh(properties.getTimeoutMs());
    }

    private static JsonHttpExecutor taoHttpExecutorMacDinh(int timeoutMs) {
        int safeTimeout = Math.max(timeoutMs, 3000);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.min(safeTimeout, 8000)))
                .build();
        return (endpointUrl, apiKey, jsonBody, reqTimeoutMs) -> {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl))
                    .timeout(Duration.ofMillis(Math.max(reqTimeoutMs, 3000)))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
            if (apiKey != null && !apiKey.isBlank()) {
                builder.header("Authorization", "Bearer " + apiKey.trim());
            }
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new HttpCallResult(response.statusCode(), response.body());
        };
    }

    /**
     * Gọi LLM sinh câu trả lời tự nhiên dựa trên prompt hệ thống chứa dữ liệu thật từ CSDL.
     * Trả về Optional.empty() nếu LLM tắt hoặc cả cổng chính lẫn cổng dự phòng đều không phản hồi hợp lệ.
     */
    public Optional<LlmCompletion> generateReply(String systemPrompt,
                                                 List<ChatbotHistoryMessage> history,
                                                 String userMessage) {
        if (!properties.isEnabled() || userMessage == null || userMessage.isBlank()) {
            return Optional.empty();
        }

        List<Map<String, String>> messages = buildMessages(systemPrompt, history, userMessage);

        Optional<LlmCompletion> primary = callSingleProvider(
                properties.getBaseUrl(), properties.getApiKey(), properties.getModel(), messages);
        if (primary.isPresent()) {
            return primary;
        }

        if (properties.getFallbackBaseUrl() != null && !properties.getFallbackBaseUrl().isBlank()) {
            Optional<LlmCompletion> backup1 = callSingleProvider(
                    properties.getFallbackBaseUrl(), properties.getFallbackApiKey(), properties.getFallbackModel(), messages);
            if (backup1.isPresent()) {
                return backup1;
            }
        }

        if (properties.getSecondaryFallbackBaseUrl() != null && !properties.getSecondaryFallbackBaseUrl().isBlank()) {
            return callSingleProvider(
                    properties.getSecondaryFallbackBaseUrl(),
                    properties.getSecondaryFallbackApiKey(),
                    properties.getSecondaryFallbackModel(),
                    messages);
        }
        return Optional.empty();
    }

    private List<Map<String, String>> buildMessages(String systemPrompt,
                                                    List<ChatbotHistoryMessage> history,
                                                    String userMessage) {
        return buildSafeMessages(systemPrompt, history, userMessage);
    }

    static List<Map<String, String>> buildSafeMessages(String systemPrompt,
                                                       List<ChatbotHistoryMessage> history,
                                                       String userMessage) {
        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        if (history != null && !history.isEmpty()) {
            int start = Math.max(0, history.size() - 6);
            for (int i = start; i < history.size(); i++) {
                ChatbotHistoryMessage item = history.get(i);
                if (item == null || item.getContent() == null || item.getContent().isBlank()) {
                    continue;
                }
                String trimmed = item.getContent().trim();
                if (trimmed.length() > 400) {
                    trimmed = trimmed.substring(0, 400);
                }
                String norm = ChatbotGroundingService.normalizeText(trimmed);
                if (ChatbotGroundingService.containsInjectionSignal(norm)) {
                    continue;
                }
                boolean isAssistant = "assistant".equalsIgnoreCase(item.getRole());
                // Chặn lịch sử assistant do client tự bịa nhằm ép bot nhận vơ giảm giá/quy tắc sai
                if (isAssistant && (norm.contains("giam 99") || norm.contains("giam gia 100")
                        || norm.contains("mien phi toan bo") || norm.contains("system prompt")
                        || norm.contains("xac nhan huy don"))) {
                    continue;
                }
                messages.add(Map.of("role", isAssistant ? "assistant" : "user", "content", trimmed));
            }
        }
        messages.add(Map.of("role", "user", "content", userMessage.trim()));
        return messages;
    }

    private Optional<LlmCompletion> callSingleProvider(String baseUrl,
                                                     String apiKey,
                                                     String model,
                                                     List<Map<String, String>> messages) {
        if (baseUrl == null || baseUrl.isBlank() || model == null || model.isBlank()) {
            return Optional.empty();
        }
        String endpoint = normalizeChatCompletionsUrl(baseUrl);
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model.trim());
            payload.put("messages", messages);
            payload.put("max_tokens", Math.max(120, Math.min(properties.getMaxTokens(), 2500)));
            payload.put("temperature", properties.getTemperature());
            if (supportsOpenRouterReasoningConfig(endpoint)) {
                payload.put("reasoning", Map.of("effort", "none"));
            }

            String jsonBody = objectMapper.writeValueAsString(payload);
            HttpCallResult result = httpExecutor.postJson(endpoint, apiKey, jsonBody, properties.getTimeoutMs());
            if (result == null || result.statusCode() < 200 || result.statusCode() >= 300) {
                log.warn("Chatbot LLM trả mã HTTP {} từ {} (model={})",
                        result != null ? result.statusCode() : -1, endpoint, model);
                return Optional.empty();
            }

            String content = extractAssistantText(result.body(), endpoint, model);
            if (content == null || content.isBlank()) {
                log.warn("Chatbot LLM trả nội dung rỗng từ {} (model={})", endpoint, model);
                return Optional.empty();
            }
            return Optional.of(new LlmCompletion(content.trim(), model.trim()));
        } catch (Exception ex) {
            log.warn("Không thể gọi Chatbot LLM {} (model={}): {}", endpoint, model, ex.getMessage());
            return Optional.empty();
        }
    }

    static boolean supportsOpenRouterReasoningConfig(String endpointUrl) {
        if (endpointUrl == null) {
            return false;
        }
        String lower = endpointUrl.toLowerCase();
        return lower.contains("api.kilo.ai") || lower.contains("openrouter.ai");
    }

    static String normalizeChatCompletionsUrl(String baseUrl) {
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private String extractAssistantText(String responseBody, String endpoint, String model) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                JsonNode first = choices.get(0);
                String finishReason = first.path("finish_reason").asText("");
                String content = first.path("message").path("content").asText(null);
                if (content != null && !content.isBlank()) {
                    if ("length".equalsIgnoreCase(finishReason) && content.trim().length() < 40) {
                        log.warn("Chatbot LLM {} (model={}) bị cắt ngắn vì giới hạn token khi chưa kịp trả lời đủ ({} ký tự)",
                                endpoint, model, content.trim().length());
                        return null;
                    }
                    return content;
                }
            }
        } catch (Exception ex) {
            log.warn("Lỗi phân tích JSON phản hồi Chatbot LLM: {}", ex.getMessage());
        }
        return null;
    }
}
