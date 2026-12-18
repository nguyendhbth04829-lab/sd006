package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Dữ liệu yêu cầu gửi câu hỏi tới Chatbot tư vấn cửa hàng Simplain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Yêu cầu hỏi trợ lý ảo cửa hàng Simplain")
public class ChatbotChatRequest {

    @Schema(description = "Câu hỏi của khách hàng", example = "Tìm áo polo nam dưới 350k còn size L")
    @NotBlank(message = "Vui lòng nhập nội dung câu hỏi cho trợ lý Simplain!")
    @Size(max = 500, message = "Câu hỏi tối đa 500 ký tự.")
    private String message;

    @Schema(description = "Đường dẫn trang khách hàng đang xem", example = "/cua-hang/san-pham/12")
    @Size(max = 200, message = "Đường dẫn trang tối đa 200 ký tự.")
    private String pageUrl;

    @Schema(description = "ID sản phẩm đang xem (nếu đang mở trang chi tiết sản phẩm)", example = "12")
    private Long productId;

    @Schema(description = "Mã đơn hàng cần tra cứu (tùy chọn)", example = "DH1700000001")
    @Size(max = 50, message = "Mã đơn hàng không hợp lệ.")
    private String orderCode;

    @Schema(description = "Số điện thoại đặt hàng để xác minh khi khách chưa đăng nhập", example = "0987654321")
    @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự.")
    private String phoneNumber;

    @Schema(description = "Tối đa 6 lượt trao đổi gần nhất trong phiên")
    @Size(max = 6, message = "Chỉ giữ tối đa 6 tin nhắn lịch sử gần nhất.")
    private List<@Valid ChatbotHistoryMessage> history;
}
