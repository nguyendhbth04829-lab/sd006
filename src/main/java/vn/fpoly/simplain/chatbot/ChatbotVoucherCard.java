package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thông tin một mã giảm giá công khai đang còn hiệu lực trong hệ thống.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thẻ mã giảm giá đang mở phát hành")
public class ChatbotVoucherCard {

    @Schema(description = "Mã code voucher", example = "SIMPLAIN20")
    private String code;

    @Schema(description = "Tên chương trình ưu đãi", example = "Giảm 20% mừng thành viên mới")
    private String title;

    @Schema(description = "Điều kiện áp dụng", example = "Giảm 20% (tối đa 50.000 đ) cho đơn từ 200.000 đ")
    private String conditionText;

    @Schema(description = "Thời hạn kết thúc", example = "23:59 31/12/2026")
    private String expiryText;

    @Schema(description = "Là mã giảm phí vận chuyển hay giảm tiền hàng", example = "false")
    private boolean shippingVoucher;
}
