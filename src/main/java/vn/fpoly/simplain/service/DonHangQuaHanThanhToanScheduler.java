package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;

/**
 * Định kỳ quét và tự động hủy các đơn thanh toán trực tuyến quá
 * {@link QuanLyVanDonService#THOI_HAN_THANH_TOAN_TRUOC_PHUT} phút chưa trả tiền
 * (hoàn tồn kho, suất Flash Sale, voucher, Coolcash; hủy giao dịch cổng thanh toán đang chờ).
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class DonHangQuaHanThanhToanScheduler {

    private final QuanLyVanDonService quanLyVanDonService;

    /**
     * Chạy mỗi phút một lần. Lỗi ở một đơn không làm dừng việc hủy các đơn còn lại.
     *
     * @return số đơn vừa bị hủy
     */
    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public int quetVaHuyDonQuaHan() {
        List<Long> ids = quanLyVanDonService.layIdDonQuaHanThanhToan();
        int soDonDaHuy = 0;
        for (Long id : ids) {
            try {
                if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(id)) {
                    soDonDaHuy++;
                }
            } catch (Exception e) {
                log.warn("Không tự hủy được đơn quá hạn thanh toán ID={}: {}", id, e.getMessage());
            }
        }
        if (soDonDaHuy > 0) {
            log.info("Đã tự động hủy {} đơn quá hạn thanh toán trực tuyến", soDonDaHuy);
        }
        return soDonDaHuy;
    }
}
