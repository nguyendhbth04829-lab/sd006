package vn.fpoly.simplain.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Module Giao ca: bổ sung các ràng buộc mà ddl-auto=update không tự tạo được
 * (filtered unique index 1 ca DANG_MO, FK cho cột Long, CHECK). Mọi câu lệnh idempotent,
 * cùng nội dung phần LÊN của migration_giao_ca.sql. Lỗi chỉ ghi log, không làm sập ứng dụng.
 */
@Slf4j
@Component
@Order(5)
@RequiredArgsConstructor
public class GiaoCaDataConfig implements CommandLineRunner {

    private static final String SET_OPTIONS = "SET QUOTED_IDENTIFIER ON; SET ANSI_NULLS ON; ";

    private final JdbcTemplate jdbcTemplate;

    static final List<String> CAU_LENH = List.of(
            // 1 ca DANG_MO toàn cửa hàng (I1 ở tầng DB)
            "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_ca_lam_viec_dang_mo' AND object_id = OBJECT_ID('ca_lam_viec')) "
                    + "CREATE UNIQUE NONCLUSTERED INDEX UX_ca_lam_viec_dang_mo ON ca_lam_viec(trang_thai) WHERE trang_thai = 'DANG_MO'",
            "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_ca_lam_viec_nv_mo' AND object_id = OBJECT_ID('ca_lam_viec')) "
                    + "CREATE NONCLUSTERED INDEX IX_ca_lam_viec_nv_mo ON ca_lam_viec(ma_nhan_vien_mo_id, thoi_gian_mo)",
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_trang_thai') "
                    + "ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_trang_thai CHECK (trang_thai IN ('DANG_MO','DA_DONG'))",
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_tien_dau_ca') "
                    + "ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_tien_dau_ca CHECK (tien_dau_ca >= 0)",
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_ca_lam_viec_de_lai_ket') "
                    + "ALTER TABLE ca_lam_viec ADD CONSTRAINT CK_ca_lam_viec_de_lai_ket CHECK (tien_de_lai_ket IS NULL OR (tien_de_lai_ket >= 0 AND tien_de_lai_ket <= tien_mat_thuc_dem))",
            "IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_ca_lam_viec_nv_mo') "
                    + "ALTER TABLE ca_lam_viec ADD CONSTRAINT FK_ca_lam_viec_nv_mo FOREIGN KEY (ma_nhan_vien_mo_id) REFERENCES nhan_vien(id)",
            "IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_ca_lam_viec_nv_dong') "
                    + "ALTER TABLE ca_lam_viec ADD CONSTRAINT FK_ca_lam_viec_nv_dong FOREIGN KEY (ma_nhan_vien_dong_id) REFERENCES nhan_vien(id)",
            // Phiếu thu/chi
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_phieu_thu_chi_ca_loai') "
                    + "ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT CK_phieu_thu_chi_ca_loai CHECK (loai IN ('THU','CHI'))",
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_phieu_thu_chi_ca_so_tien') "
                    + "ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT CK_phieu_thu_chi_ca_so_tien CHECK (so_tien > 0)",
            "IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_phieu_thu_chi_ca_ca') "
                    + "ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT FK_phieu_thu_chi_ca_ca FOREIGN KEY (ma_ca_lam_viec_id) REFERENCES ca_lam_viec(id)",
            "IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_phieu_thu_chi_ca_nv') "
                    + "ALTER TABLE phieu_thu_chi_ca ADD CONSTRAINT FK_phieu_thu_chi_ca_nv FOREIGN KEY (ma_nhan_vien_tao_id) REFERENCES nhan_vien(id)",
            "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_phieu_thu_chi_ca_ca' AND object_id = OBJECT_ID('phieu_thu_chi_ca')) "
                    + "CREATE NONCLUSTERED INDEX IX_phieu_thu_chi_ca_ca ON phieu_thu_chi_ca(ma_ca_lam_viec_id)",
            // Cột don_hang.ma_ca_lam_viec_id
            "IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_don_hang_ca_lam_viec') "
                    + "ALTER TABLE don_hang ADD CONSTRAINT FK_don_hang_ca_lam_viec FOREIGN KEY (ma_ca_lam_viec_id) REFERENCES ca_lam_viec(id)",
            "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_don_hang_ma_ca_lam_viec_id' AND object_id = OBJECT_ID('don_hang')) "
                    + "CREATE NONCLUSTERED INDEX IX_don_hang_ma_ca_lam_viec_id ON don_hang(ma_ca_lam_viec_id)",
            "IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_don_hang_ca_chi_pos') "
                    + "ALTER TABLE don_hang ADD CONSTRAINT CK_don_hang_ca_chi_pos CHECK (ma_ca_lam_viec_id IS NULL OR loai_don_hang = 'TAI_QUAY')"
    );

    @Override
    public void run(String... args) {
        int loi = 0;
        for (String sql : CAU_LENH) {
            try {
                jdbcTemplate.execute(SET_OPTIONS + sql);
            } catch (Exception ex) {
                loi++;
                log.error("Giao ca: không tạo được ràng buộc [{}]: {}", sql.substring(0, Math.min(120, sql.length())), ex.getMessage());
            }
        }
        if (loi == 0) {
            log.info("Giao ca: đã kiểm tra/tạo đủ index, FK, CHECK cho ca_lam_viec, phieu_thu_chi_ca, don_hang.ma_ca_lam_viec_id");
        }
    }
}
