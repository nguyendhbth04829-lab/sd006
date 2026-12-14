package vn.fpoly.simplain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.Nationalized;

/**
 * Thực thể Chi tiết sản phẩm đổi/trả [chi_tiet_san_pham_doi_tra] (US24).
 * Lưu thông tin từng món hàng được chọn đổi/trả trong đơn cũ, tình trạng lỗi và SKU mới (nếu đổi hàng).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "chi_tiet_san_pham_doi_tra")
public class ChiTietSanPhamDoiTra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ma_yeu_cau_doi_tra_id", nullable = false)
    private Long maYeuCauDoiTraId;

    @Column(name = "ma_chi_tiet_don_hang_id", nullable = false)
    private Long maChiTietDonHangId;

    @Column(name = "so_luong_tra", nullable = false)
    private Integer soLuongTra;

    /**
     * SKU/Biến thể mới muốn đổi sang (nếu hình thức là DOI_HANG).
     * Nullable nếu là trả hàng hoàn tiền (TRA_HANG_HOAN_TIEN).
     */
    @Column(name = "ma_bien_the_moi_id")
    private Long maBienTheMoiId;

    @Nationalized
    @Column(name = "tinh_trang_san_pham", length = 255, columnDefinition = "nvarchar(255)")
    private String tinhTrangSanPham;

    @Column(name = "loai_yeu_cau_item", length = 50)
    private String loaiYeuCauItem; // "DOI_HANG" hoặc "HOAN_TIEN"

    /**
     * Kết quả kiểm định riêng của món này khi hàng về kho (US5.06):
     * CON_DUNG_DUOC (cộng lại tồn kho) hoặc PHE_PHAM_HONG (không cộng kho, ghi hao hụt). Null khi chưa kiểm định.
     */
    @Column(name = "ket_qua_kiem_dinh", length = 30)
    private String ketQuaKiemDinh;

    /** Ghi chú kiểm định riêng của món (tình trạng lỗi, vết bẩn...). */
    @Nationalized
    @Column(name = "ghi_chu_kiem_dinh", length = 255, columnDefinition = "nvarchar(255)")
    private String ghiChuKiemDinh;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_yeu_cau_doi_tra_id", insertable = false, updatable = false)
    private YeuCauDoiTra yeuCauDoiTra;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ma_chi_tiet_don_hang_id", insertable = false, updatable = false)
    private ChiTietDonHang chiTietDonHang;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ma_bien_the_moi_id", insertable = false, updatable = false)
    private BienTheSanPham bienTheMoi;
}
