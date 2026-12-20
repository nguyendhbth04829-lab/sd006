package vn.fpoly.simplain.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Quy tắc tiền chẵn của Simplain: mọi khoản giảm phát sinh do tính phần trăm được làm tròn về bội số 1.000đ
 * ngay tại nguồn (HALF_UP trên tiền giảm: phần lẻ từ 500đ làm tròn lên, có lợi cho khách),
 * TRƯỚC khi chặn trần (giảm tối đa, tiền hàng, phí ship, ngân sách). Giá bán, phí ship, giảm cố định đã là bội số 1.000đ,
 * nên tổng thanh toán luôn chẵn 1.000đ.
 */
public final class LamTronTien {

    public static final BigDecimal MOT_NGHIN = BigDecimal.valueOf(1000);

    private LamTronTien() {
    }

    /** Làm tròn HALF_UP về bội số 1.000đ (vd 29.850 -> 30.000; 10.499 -> 10.000; 10.500 -> 11.000). */
    public static BigDecimal lamTronNghin(BigDecimal soTien) {
        if (soTien == null) {
            return BigDecimal.ZERO;
        }
        return soTien.divide(MOT_NGHIN, 0, RoundingMode.HALF_UP).multiply(MOT_NGHIN);
    }

    /** Làm tròn XUỐNG về bội số 1.000đ (dùng cho điểm CoolCash: không bao giờ dùng quá số dư). */
    public static BigDecimal lamTronXuongNghin(BigDecimal soTien) {
        if (soTien == null) {
            return BigDecimal.ZERO;
        }
        return soTien.divide(MOT_NGHIN, 0, RoundingMode.DOWN).multiply(MOT_NGHIN);
    }

    /** true nếu số tiền chia hết cho 1.000đ. */
    public static boolean laBoiSoNghin(BigDecimal soTien) {
        return soTien == null || soTien.remainder(MOT_NGHIN).compareTo(BigDecimal.ZERO) == 0;
    }
}
