package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thông tin tóm tắt trạng thái đơn hàng sau khi đã xác thực quyền sở hữu.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Tóm tắt trạng thái đơn hàng đã xác thực quyền xem")
public class ChatbotOrderSummary {

    @Schema(description = "Mã đơn hàng", example = "DH1700000001")
    private String orderCode;

    @Schema(description = "Mã trạng thái nội bộ", example = "DANG_GIAO")
    private String statusCode;

    @Schema(description = "Tên trạng thái hiển thị", example = "Đang giao hàng")
    private String statusLabel;

    @Schema(description = "Mô tả trạng thái hiện tại", example = "Kiện hàng đang trên đường vận chuyển giao tận nơi đến bạn")
    private String statusDescription;

    @Schema(description = "Trạng thái thanh toán", example = "Đã thanh toán")
    private String paymentStatus;

    @Schema(description = "Tổng tiền thanh toán", example = "349.000 ₫")
    private String totalAmountText;

    @Schema(description = "Đường dẫn xem chi tiết đơn hàng", example = "/khach-hang/don-hang/DH1700000001")
    private String url;

    @Schema(description = "Ẩn thông tin cá nhân nếu trả lời cho khách chưa đăng nhập", example = "false")
    private boolean maskedForGuest;
}
