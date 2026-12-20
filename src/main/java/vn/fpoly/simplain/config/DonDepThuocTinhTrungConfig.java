package vn.fpoly.simplain.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Dọn dữ liệu thuộc tính bị trùng / lỗi phông, chạy mỗi lần khởi động và an toàn khi chạy lại (idempotent).
 * 1. Xóa màu sắc trùng TÊN với một màu khác mà KHÔNG gắn biến thể nào (giữ nguyên màu đang có biến thể).
 * 2. Sửa mã kích thước bị lỗi phông ('?') về mã ASCII chuẩn, chỉ khi mã đích chưa tồn tại.
 */
@Slf4j
@Configuration
public class DonDepThuocTinhTrungConfig {

    private static final String[][] MA_KICH_THUOC_CHUAN = {
            {"Tiêu chuẩn", "TIEU-CHUAN"},
            {"Mặt 38mm", "MAT-38MM"},
            {"Mặt 40mm", "MAT-40MM"},
            {"Mặt 42mm", "MAT-42MM"}
    };

    @Bean
    public CommandLineRunner donDepThuocTinhTrung(JdbcTemplate jdbcTemplate) {
        return args -> {
            try {
                int soMauXoa = jdbcTemplate.update(
                        "DELETE m FROM [mau_sac] m " +
                        "WHERE NOT EXISTS (SELECT 1 FROM [bien_the_san_pham] b WHERE b.[ma_mau_sac_id] = m.[id]) " +
                        "AND EXISTS (SELECT 1 FROM [mau_sac] k WHERE k.[ten_mau] = m.[ten_mau] AND k.[id] <> m.[id] " +
                        "            AND EXISTS (SELECT 1 FROM [bien_the_san_pham] b2 WHERE b2.[ma_mau_sac_id] = k.[id]))");
                if (soMauXoa > 0) log.info("Đã xóa {} màu sắc trùng tên không gắn biến thể.", soMauXoa);
            } catch (Exception e) {
                log.warn("Bỏ qua dọn màu sắc trùng: {}", e.getMessage());
            }
            for (String[] k : MA_KICH_THUOC_CHUAN) {
                try {
                    jdbcTemplate.update(
                            "UPDATE [kich_thuoc] SET [ma_kich_thuoc] = ? " +
                            "WHERE [ten_kich_thuoc] = ? AND CHARINDEX(CHAR(63), [ma_kich_thuoc]) > 0 " +
                            "AND NOT EXISTS (SELECT 1 FROM [kich_thuoc] x WHERE x.[ma_kich_thuoc] = ?)",
                            k[1], k[0], k[1]);
                } catch (Exception e) {
                    log.warn("Bỏ qua sửa mã kích thước [{}]: {}", k[0], e.getMessage());
                }
            }
        };
    }
}
