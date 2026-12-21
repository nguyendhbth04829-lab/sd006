package vn.fpoly.simplain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.fpoly.simplain.entity.YeuCauDoiTra;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO chi tiết phiếu Yêu cầu Đổi/Trả (RMA) phục vụ xem trạng thái và tiến trình (US24).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thông tin chi tiết yêu cầu RMA đổi/trả online (US24)")
public class YeuCauDoiTraDetailDto {

    private YeuCauDoiTra yeuCauDoiTra;
    private vn.fpoly.simplain.entity.DonHang donHang;
    private String tenTrangThaiTiengViet;
    private String badgeClass;
    private String tenNganHang;
    private String soTaiKhoan;
    private String tenChuTaiKhoan;
    private String maBinNganHang;
    private String vietQrHoanTienUrl;
    private String vietQrChuyenHoanUrl;
    private String noiDungChuyenKhoanHoan;
    private boolean coTheKhachHuy;
    private boolean quaHanGuiHang;
    private int tongSoLuongTra;
    private BigDecimal tongTienUocTinh;
    private BigDecimal soTienHoanDuKienNeuChuyenHoan;
    @Builder.Default
    private List<ChiTietSanPhamDoiTraDto> danhSachSanPhamDoiTra = new ArrayList<>();
    @Builder.Default
    private List<LichSuDoiTraItemDto> danhSachLichSu = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LichSuDoiTraItemDto {
        private String hanhDong;
        private String ghiChu;
        private String nguoiThucHien;
        private LocalDateTime thoiGian;
    }

    /**
     * Danh sách các URL hình ảnh minh chứng để hiển thị gallery trên giao diện
     */
    public List<String> getDanhSachHinhAnh() {
        if (yeuCauDoiTra != null) {
            return yeuCauDoiTra.getDanhSachHinhAnh();
        }
        return new ArrayList<>();
    }

    /**
     * Danh sách tất cả URL ảnh biên lai chuyển tiền hoàn đã gửi khách (không bị ghi đè khi hoàn bổ sung).
     */
    public List<String> getDanhSachHinhAnhBill() {
        if (yeuCauDoiTra != null) {
            return yeuCauDoiTra.getDanhSachHinhAnhBill();
        }
        return new ArrayList<>();
    }

    /**
     * Kiểm tra xem phiếu RMA có chứa sản phẩm mua từ Flash Sale hay không
     */
    public boolean isCoSanPhamFlashSale() {
        return danhSachSanPhamDoiTra != null
                && danhSachSanPhamDoiTra.stream().anyMatch(ChiTietSanPhamDoiTraDto::isLaSanPhamFlashSale);
    }
}
