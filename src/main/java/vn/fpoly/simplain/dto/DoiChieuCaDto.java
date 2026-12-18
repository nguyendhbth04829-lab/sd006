package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Bảng đối chiếu ca ĐÃ ĐÓNG (đọc từ snapshot). Chỉ trả sau khi đóng ca thành công hoặc khi xem ca DA_DONG.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoiChieuCaDto {
    private Long id;
    private String maCa;
    private String trangThai;
    private String tenChuCa;
    private LocalDateTime thoiGianMo;
    private LocalDateTime thoiGianDong;
    private String tenNguoiDong;
    private boolean laDongHo;
    private String lyDoDongHo;
    private boolean daDongTruocDo;

    private BigDecimal tienDauCa;
    private BigDecimal tienCaTruocDeLai;
    private String ghiChuMoCa;
    private Map<Long, Integer> chiTietMenhGia;
    private BigDecimal tienMatThucDem;
    private BigDecimal tienMatDemLanDau;
    private Integer soLanNopDem;
    private BigDecimal tongTienMatDon;
    private BigDecimal tongPhieuThu;
    private BigDecimal tongPhieuChi;
    private BigDecimal tienMatKyVong;
    private BigDecimal chenhLech;
    private String lyDoChenhLech;
    private BigDecimal tienDeLaiKet;
    private BigDecimal tienNopQuy;
    private Integer soDonPos;
    private BigDecimal dtTienMat;
    private BigDecimal dtQrChuyenKhoan;
    private BigDecimal dtShopeepay;
    private BigDecimal dtKhac;
    private BigDecimal tongDoanhThuPos;
}
