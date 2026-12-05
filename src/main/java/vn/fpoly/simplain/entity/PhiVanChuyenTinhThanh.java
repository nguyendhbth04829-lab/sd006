package vn.fpoly.simplain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;

/**
 * Bảng phí vận chuyển theo tỉnh/thành [phi_van_chuyen_tinh_thanh].
 * Cửa hàng đặt tại Hà Nội nên phí chia theo vùng: nội thành Hà Nội, miền Bắc, miền Trung, miền Nam.
 * Phí giao hàng = phi_giao_hang; nếu khách chọn COD thì cộng thêm phi_thu_ho_cod.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "phi_van_chuyen_tinh_thanh")
public class PhiVanChuyenTinhThanh {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Nationalized
    @Column(name = "tinh_thanh", length = 100, nullable = false, unique = true, columnDefinition = "nvarchar(100)")
    private String tinhThanh;

    /** NOI_THANH, MIEN_BAC, MIEN_TRUNG, MIEN_NAM */
    @Column(name = "vung", length = 20, nullable = false)
    private String vung;

    @Column(name = "phi_giao_hang", precision = 18, scale = 2, nullable = false)
    private BigDecimal phiGiaoHang;

    @Column(name = "phi_thu_ho_cod", precision = 18, scale = 2, nullable = false)
    private BigDecimal phiThuHoCod;

    @Nationalized
    @Column(name = "thoi_gian_du_kien", length = 50, columnDefinition = "nvarchar(50)")
    private String thoiGianDuKien;
}
