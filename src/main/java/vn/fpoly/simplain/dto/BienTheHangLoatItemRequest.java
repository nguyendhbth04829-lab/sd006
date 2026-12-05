package vn.fpoly.simplain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO đại diện cho một dòng biến thể trong Ma trận phân loại hàng loạt SIMPLAIN Matrix.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BienTheHangLoatItemRequest {

    private Long maSanPhamId;
    private String maSanPham;
    private String tenSanPham;

    @NotNull(message = "Màu sắc không được để trống!")
    private Long maMauSacId;

    private String tenMau;
    private String maHex;

    @NotNull(message = "Kích thước (Size) không được để trống!")
    private Long maKichThuocId;

    private String maKichThuoc;
    private String tenKichThuoc;

    private String maSku;

    @JsonAlias({"maVach", "barcode", "ma_vach", "maVachBarcode"})
    private String maVachBarcode;

    @NotNull(message = "Giá bán không được để trống!")
    @DecimalMin(value = "0.0", message = "Giá bán không được âm")
    private BigDecimal giaBan;

    private BigDecimal giaGoc;

    @NotNull(message = "Số lượng tồn kho không được để trống!")
    @Min(value = 0, message = "Số lượng tồn kho không được âm")
    @JsonAlias({"soLuongTon", "so_luong", "soLuong", "tonKho"})
    private Integer soLuong;

    private String hinhAnhUrl;

    @Builder.Default
    private Boolean kichHoat = true;

    public void setMaVach(String maVach) {
        if (this.maVachBarcode == null || this.maVachBarcode.isBlank()) {
            this.maVachBarcode = maVach;
        }
    }

    public void setSoLuongTon(Integer soLuongTon) {
        if (this.soLuong == null) {
            this.soLuong = soLuongTon;
        }
    }
}
