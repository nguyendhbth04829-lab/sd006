package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import vn.fpoly.simplain.controller.KhachHangController;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.service.KhachHangService;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST Controller phục vụ khung Chatbot tư vấn khách hàng trên Storefront Simplain.
 */
@Tag(name = "Trợ lý ảo Storefront", description = "API Chatbot tư vấn sản phẩm, chọn size, chính sách và tra cứu đơn hàng")
@RestController
@RequestMapping("/api/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private static final int MAX_REQUESTS_PER_MINUTE = 25;
    private static final long RATE_WINDOW_MS = 60_000L;

    private final ChatbotService chatbotService;
    private final KhachHangService khachHangService;
    private final Map<String, Deque<Long>> rateBuckets = new ConcurrentHashMap<>();

    /**
     * Lấy lời chào và bộ nút gợi ý câu hỏi ban đầu khi mở khung chat.
     */
    @Operation(summary = "Lấy lời chào và gợi ý câu hỏi ban đầu")
    @GetMapping("/goi-y")
    public ResponseEntity<ChatbotChatResponse> getSuggestions(HttpServletRequest request) {
        ThongTinKhachHangResponse kh = resolveCustomer(request);
        return ResponseEntity.ok(chatbotService.getInitialSuggestions(kh));
    }

    /**
     * Tiếp nhận câu hỏi từ khách hàng, kết hợp dữ liệu thật CSDL và LLM miễn phí để phản hồi.
     */
    @Operation(summary = "Gửi câu hỏi tới trợ lý cửa hàng Simplain")
    @PostMapping("/hoi")
    public ResponseEntity<?> askChatbot(@Valid @RequestBody ChatbotChatRequest request,
                                        HttpServletRequest httpRequest) {
        String clientKey = resolveClientIp(httpRequest);
        if (!allowRequest(clientKey, System.currentTimeMillis())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("thanhCong", false);
            body.put("thongBao", "Bạn đang gửi yêu cầu quá nhanh. Vui lòng đợi ít giây rồi thử lại.");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
        }
        ThongTinKhachHangResponse kh = resolveCustomer(httpRequest);
        return ResponseEntity.ok(chatbotService.chat(request, kh));
    }

    boolean allowRequest(String clientKey, long nowMs) {
        if (rateBuckets.size() > 1000) {
            rateBuckets.entrySet().removeIf(e -> e.getValue().isEmpty());
        }
        Deque<Long> bucket = rateBuckets.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && nowMs - bucket.peekFirst() > RATE_WINDOW_MS) {
                bucket.pollFirst();
            }
            if (bucket.size() >= MAX_REQUESTS_PER_MINUTE) {
                return false;
            }
            bucket.addLast(nowMs);
            return true;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String addr = request.getRemoteAddr();
        return (addr != null && !addr.isBlank()) ? addr : "unknown";
    }

    /**
     * Xử lý lỗi validate đầu vào trả về HTTP 400 JSON tiếng Việt rõ ràng.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        FieldError first = ex.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String message = first != null ? first.getDefaultMessage() : "Dữ liệu gửi lên không hợp lệ.";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("thanhCong", false);
        body.put("thongBao", message);
        return ResponseEntity.badRequest().body(body);
    }

    private ThongTinKhachHangResponse resolveCustomer(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (KhachHangController.COOKIE_TOKEN.equals(cookie.getName())
                    && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                try {
                    return khachHangService.layThongTinTuTokenChoHauMai(cookie.getValue());
                } catch (Exception ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
