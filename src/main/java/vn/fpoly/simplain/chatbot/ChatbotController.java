package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import vn.fpoly.simplain.controller.KhachHangController;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.service.KhachHangService;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST Controller phục vụ khung Chatbot tư vấn khách hàng trên Storefront Simplain.
 */
@Tag(name = "Trợ lý ảo Storefront", description = "API Chatbot tư vấn sản phẩm, chọn size, chính sách và tra cứu đơn hàng")
@RestController
@RequestMapping("/api/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;
    private final KhachHangService khachHangService;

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
    public ResponseEntity<ChatbotChatResponse> askChatbot(@Valid @RequestBody ChatbotChatRequest request,
                                                          HttpServletRequest httpRequest) {
        ThongTinKhachHangResponse kh = resolveCustomer(httpRequest);
        return ResponseEntity.ok(chatbotService.chat(request, kh));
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
