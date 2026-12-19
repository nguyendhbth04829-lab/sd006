package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Nút điều hướng nhanh dẫn khách tới đúng màn hình chức năng của Simplain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Liên kết điều hướng tới chức năng cửa hàng")
public class ChatbotActionLink {

    @Schema(description = "Nhãn hiển thị trên nút", example = "Xem trang Mã giảm giá")
    private String label;

    @Schema(description = "Đường dẫn nội bộ an toàn", example = "/khach-hang/voucher")
    private String url;
}
