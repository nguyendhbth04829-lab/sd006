package vn.fpoly.simplain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Nhật ký lịch sử xử lý phiếu Đổi/Trả (RMA Timeline).
 * Lưu lại toàn bộ các bước thay đổi trạng thái và ghi chú mà không ghi đè dữ liệu bước trước.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lich_su_doi_tra")
public class LichSuDoiTra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ma_yeu_cau_doi_tra_id", nullable = false)
    private Long maYeuCauDoiTraId;

    @Column(name = "trang_thai_cu", length = 50)
    private String trangThaiCu;

    @Column(name = "trang_thai_moi", length = 50)
    private String trangThaiMoi;

    @Nationalized
    @Column(name = "hanh_dong", length = 120, columnDefinition = "nvarchar(120)")
    private String hanhDong;

    @Nationalized
    @Column(name = "ghi_chu", length = 1000, columnDefinition = "nvarchar(1000)")
    private String ghiChu;

    @Nationalized
    @Column(name = "nguoi_thuc_hien", length = 150, columnDefinition = "nvarchar(150)")
    private String nguoiThucHien;

    @Column(name = "vai_tro_nguoi_thuc_hien", length = 30)
    private String vaiTroNguoiThucHien; // KHACH_HANG, ADMIN, HE_THONG

    @Column(name = "thoi_gian")
    private LocalDateTime thoiGian;

    @PrePersist
    protected void onCreate() {
        if (this.thoiGian == null) {
            this.thoiGian = LocalDateTime.now();
        }
    }
}
