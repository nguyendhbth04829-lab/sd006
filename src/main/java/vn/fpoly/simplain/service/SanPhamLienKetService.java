package vn.fpoly.simplain.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SanPhamLienKetService {

    private final JdbcTemplate jdbcTemplate;

    public SanPhamLienKetService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long demTheoChatLieuId(Long id) {
        return demTheoCot("ma_chat_lieu_id", id);
    }

    public long demTheoFormDangId(Long id) {
        return demTheoCot("ma_form_dang_id", id);
    }

    private long demTheoCot(String cot, Long id) {
        Long soCot = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE LOWER(TABLE_NAME) = LOWER(?) AND LOWER(COLUMN_NAME) = LOWER(?)",
                Long.class, "san_pham", cot);
        if (soCot == null || soCot == 0) {
            return 0;
        }
        Long soSanPham = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM san_pham WHERE " + cot + " = ?",
                Long.class, id);
        return soSanPham != null ? soSanPham : 0;
    }
}
