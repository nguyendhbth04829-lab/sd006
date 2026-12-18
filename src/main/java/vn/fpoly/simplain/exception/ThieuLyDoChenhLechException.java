package vn.fpoly.simplain.exception;

import org.springframework.http.HttpStatus;

/**
 * Số đếm lệch hệ thống mà chưa nhập lý do. Transaction đóng ca KHÔNG rollback khi ném lỗi này
 * (noRollbackFor) để giữ lại 2 cột chống dò số so_lan_nop_dem và tien_mat_dem_lan_dau.
 * Thông báo không bao giờ chứa số tiền.
 */
public class ThieuLyDoChenhLechException extends GiaoCaException {

    public ThieuLyDoChenhLechException() {
        super(HttpStatus.BAD_REQUEST, "THIEU_LY_DO_CHENH_LECH",
                "Số tiền đếm chưa khớp với hệ thống. Đếm lại hoặc nhập lý do chênh lệch để đóng ca.");
    }
}
