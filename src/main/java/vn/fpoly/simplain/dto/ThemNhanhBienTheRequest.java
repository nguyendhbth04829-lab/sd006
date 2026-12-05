package vn.fpoly.simplain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO nhận dữ liệu thêm nhanh ma trận nhiều biến thể 1 lần SIMPLAIN Matrix.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ThemNhanhBienTheRequest {

    private Long maSanPhamId;

    private String hinhAnhChungUrl;

    @Valid
    @NotEmpty(message = "Danh sách biến thể không được để trống!")
    @JsonAlias({"danhSachBienThe", "items", "bienTheList"})
    private List<BienTheHangLoatItemRequest> danhSachBienThe;
}
