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
 * Phiếu thu/chi tiền mặt ngoài đơn trong lúc ca đang mở [phieu_thu_chi_ca]
 * (bổ sung tiền lẻ, chi lặt vặt, rút tiền nộp giữa ca). Không sửa, không xóa.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "phieu_thu_chi_ca")
public class PhieuThuChiCa {

    public static final String THU = "THU";
    public static final String CHI = "CHI";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ma_phieu", length = 30, nullable = false, unique = true, updatable = false)
    private String maPhieu;

    @Column(name = "ma_ca_lam_viec_id", nullable = false, updatable = false)
    private Long maCaLamViecId;

    @Column(name = "loai", length = 10, nullable = false, updatable = false)
    private String loai;

    @Column(name = "so_tien", precision = 18, scale = 2, nullable = false, updatable = false)
    private BigDecimal soTien;

    @Nationalized
    @Column(name = "ly_do", length = 255, nullable = false, columnDefinition = "nvarchar(255)", updatable = false)
    private String lyDo;

    @Column(name = "ma_nhan_vien_tao_id", nullable = false, updatable = false)
    private Long maNhanVienTaoId;

    @Column(name = "ngay_tao", nullable = false, updatable = false)
    private LocalDateTime ngayTao;

    @PrePersist
    protected void onCreate() {
        if (this.ngayTao == null) {
            this.ngayTao = LocalDateTime.now();
        }
    }
}
