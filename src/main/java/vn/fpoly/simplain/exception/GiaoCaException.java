package vn.fpoly.simplain.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Lỗi nghiệp vụ của module Giao ca, mang theo HTTP status và mã lỗi để controller trả đúng định dạng.
 */
@Getter
public class GiaoCaException extends RuntimeException {

    private final HttpStatus status;
    private final String maLoi;
    /** Dữ liệu kèm theo (ví dụ danh sách mã hóa đơn chờ còn hàng), có thể null. */
    private final transient List<?> duLieu;

    public GiaoCaException(HttpStatus status, String maLoi, String message) {
        this(status, maLoi, message, null);
    }

    public GiaoCaException(HttpStatus status, String maLoi, String message, List<?> duLieu) {
        super(message);
        this.status = status;
        this.maLoi = maLoi;
        this.duLieu = duLieu;
    }
}
