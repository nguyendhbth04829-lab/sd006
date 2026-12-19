package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thẻ sản phẩm thật trích xuất từ CSDL Simplain để hiển thị trong khung chat.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thông tin tóm tắt một sản phẩm đang mở bán của Simplain")
public class ChatbotProductCard {

    @Schema(description = "ID sản phẩm", example = "15")
    private Long id;

    @Schema(description = "Tên sản phẩm", example = "Áo Polo Unisex Cotton Compact")
    private String name;

    @Schema(description = "Tên danh mục", example = "Áo polo")
    private String categoryName;

    @Schema(description = "Khoảng giá hiển thị", example = "299.000 ₫")
    private String priceText;

    @Schema(description = "Giá Flash Sale đang chạy (nếu có)", example = "199.000 ₫")
    private String flashSalePriceText;

    @Schema(description = "Trạng thái còn hàng", example = "true")
    private boolean inStock;

    @Schema(description = "Tổng tồn kho hiện có", example = "24")
    private int stockQuantity;

    @Schema(description = "Đường dẫn tới trang chi tiết sản phẩm", example = "/cua-hang/san-pham/15")
    private String url;

    @Schema(description = "Đường dẫn ảnh đại diện", example = "/uploads/san-pham-mau/ao-polo-trang-pique.jpg")
    private String imageUrl;

    @Schema(description = "Chất liệu sản phẩm", example = "Cotton Pima cao cấp")
    private String material;

    @Schema(description = "Form dáng sản phẩm", example = "Regular Fit")
    private String fit;

    @Schema(description = "Các màu sắc hiện còn tồn kho", example = "[\"Trắng\", \"Xanh Navy\"]")
    private java.util.List<String> availableColors;

    @Schema(description = "Các kích thước hiện còn tồn kho", example = "[\"M\", \"L\"]")
    private java.util.List<String> availableSizes;
}
