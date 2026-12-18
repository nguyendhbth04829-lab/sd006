package vn.fpoly.simplain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Ca làm việc tại quầy [ca_lam_viec] (module Giao ca).
 * Cả cửa hàng tối đa 1 ca DANG_MO (filtered unique index UX_ca_lam_viec_dang_mo).
 * Các cột chốt ca chỉ được ghi 1 lần lúc đóng (snapshot), báo cáo ca đã đóng đọc từ đây.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ca_lam_viec")
public class CaLamViec {

    public static final String DANG_MO = "DANG_MO";
    public static final String DA_DONG = "DA_DONG";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ma_ca", length = 30, nullable = false, unique = true)
    private String maCa;

    @Column(name = "trang_thai", length = 20, nullable = false)
    private String trangThai;

    @Column(name = "ma_nhan_vien_mo_id", nullable = false, updatable = false)
    private Long maNhanVienMoId;

    @Column(name = "thoi_gian_mo", nullable = false, updatable = false)
    private LocalDateTime thoiGianMo;

    @Column(name = "tien_dau_ca", precision = 18, scale = 2, nullable = false, updatable = false)
    private BigDecimal tienDauCa;

    @Column(name = "tien_ca_truoc_de_lai", precision = 18, scale = 2, updatable = false)
    private BigDecimal tienCaTruocDeLai;

    @Nationalized
    @Column(name = "ghi_chu_mo_ca", length = 500, columnDefinition = "nvarchar(500)", updatable = false)
    private String ghiChuMoCa;

    // ================= SNAPSHOT LÚC ĐÓNG CA =================
    @Column(name = "thoi_gian_dong")
    private LocalDateTime thoiGianDong;

    @Column(name = "ma_nhan_vien_dong_id")
    private Long maNhanVienDongId;

    @Builder.Default
    @Column(name = "la_dong_ho", nullable = false)
    private Boolean laDongHo = false;

    @Nationalized
    @Column(name = "ly_do_dong_ho", length = 500, columnDefinition = "nvarchar(500)")
    private String lyDoDongHo;

    @Nationalized
    @Column(name = "chi_tiet_menh_gia", length = 1000, columnDefinition = "nvarchar(1000)")
    private String chiTietMenhGia;

    @Column(name = "tien_mat_thuc_dem", precision = 18, scale = 2)
    private BigDecimal tienMatThucDem;

    /** Số đếm của lần nộp đầu tiên (chống dò số bằng cách nộp nhiều lần). */
    @Column(name = "tien_mat_dem_lan_dau", precision = 18, scale = 2)
    private BigDecimal tienMatDemLanDau;

    /** Số lần nộp số đếm bị từ chối vì lệch mà thiếu lý do. */
    @Builder.Default
    @Column(name = "so_lan_nop_dem", nullable = false)
    private Integer soLanNopDem = 0;

    @Column(name = "tong_tien_mat_don", precision = 18, scale = 2)
    private BigDecimal tongTienMatDon;

    @Column(name = "tong_phieu_thu", precision = 18, scale = 2)
    private BigDecimal tongPhieuThu;

    @Column(name = "tong_phieu_chi", precision = 18, scale = 2)
    private BigDecimal tongPhieuChi;

    @Column(name = "tien_mat_ky_vong", precision = 18, scale = 2)
    private BigDecimal tienMatKyVong;

    @Column(name = "chenh_lech", precision = 18, scale = 2)
    private BigDecimal chenhLech;

    @Nationalized
    @Column(name = "ly_do_chenh_lech", length = 500, columnDefinition = "nvarchar(500)")
    private String lyDoChenhLech;

    @Column(name = "tien_de_lai_ket", precision = 18, scale = 2)
    private BigDecimal tienDeLaiKet;

    @Column(name = "tien_nop_quy", precision = 18, scale = 2)
    private BigDecimal tienNopQuy;

    @Column(name = "so_don_pos")
    private Integer soDonPos;

    @Column(name = "dt_tien_mat", precision = 18, scale = 2)
    private BigDecimal dtTienMat;

    @Column(name = "dt_qr_chuyen_khoan", precision = 18, scale = 2)
    private BigDecimal dtQrChuyenKhoan;

    @Column(name = "dt_shopeepay", precision = 18, scale = 2)
    private BigDecimal dtShopeepay;

    @Column(name = "dt_khac", precision = 18, scale = 2)
    private BigDecimal dtKhac;

    @Column(name = "tong_doanh_thu_pos", precision = 18, scale = 2)
    private BigDecimal tongDoanhThuPos;

    public boolean isDangMo() {
        return DANG_MO.equals(trangThai);
    }
}
