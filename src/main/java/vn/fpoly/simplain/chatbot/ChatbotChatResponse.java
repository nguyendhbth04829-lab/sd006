package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Kết quả phản hồi trả về cho giao diện Chatbot Storefront.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Phản hồi của trợ lý ảo cửa hàng Simplain")
public class ChatbotChatResponse {

    @Schema(description = "Nội dung câu trả lời bằng tiếng Việt")
    private String reply;

    @Schema(description = "Ý định câu hỏi đã phân loại", example = "PRODUCT_SEARCH")
    private String intent;

    @Schema(description = "Nguồn tạo câu trả lời", example = "AI + Dữ liệu Simplain")
    private String poweredBy;

    @Schema(description = "Tên model LLM đã dùng (hoặc internal-grounded khi dự phòng nội bộ)", example = "kilo-auto/free")
    private String modelUsed;

    @Schema(description = "Danh sách sản phẩm thật gợi ý từ CSDL")
    private List<ChatbotProductCard> products;

    @Schema(description = "Danh sách mã giảm giá công khai còn hiệu lực")
    private List<ChatbotVoucherCard> vouchers;

    @Schema(description = "Thông tin đơn hàng vừa tra cứu (nếu hợp lệ)")
    private ChatbotOrderSummary orderSummary;

    @Schema(description = "Gợi ý câu hỏi tiếp theo dạng bấm nhanh")
    private List<String> quickReplies;

    @Schema(description = "Các nút lối tắt tới trang chức năng thật")
    private List<ChatbotActionLink> actionLinks;

    @Schema(description = "Gợi ý chuyển sang nhân viên CSKH/Hotline khi câu hỏi ngoài phạm vi")
    private boolean handoffRecommended;

    @Schema(description = "Số tổng đài chăm sóc khách hàng Simplain", example = "1900 272 737")
    private String hotline;
}
