package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.fpoly.simplain.repository.DonHangRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tác vụ định kỳ tự động hủy các đơn hàng thanh toán trước quá hạn 5 phút mà khách chưa thanh toán.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DonHangQuaHanThanhToanScheduler {

    private final DonHangRepository donHangRepository;
    private final QuanLyVanDonService quanLyVanDonService;

    /**
     * Quét và tự động hủy các đơn thanh toán trước quá 5 phút chưa thanh toán.
     *
     * @return số lượng đơn hàng đã được hủy thành công trong lượt quét
     */
    public int quetVaHuyDonQuaHan() {
        LocalDateTime mocHetHan = LocalDateTime.now().minusMinutes(QuanLyVanDonService.THOI_HAN_THANH_TOAN_TRUOC_PHUT);
        List<Long> ids = donHangRepository.timIdDonThanhToanTruocQuaHan(mocHetHan);
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int soDonDaHuy = 0;
        for (Long donHangId : ids) {
            try {
                if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHangId)) {
                    soDonDaHuy++;
                }
            } catch (Exception e) {
                log.warn("Không thể tự động hủy đơn quá hạn ID {}: {}", donHangId, e.getMessage());
            }
        }
        if (soDonDaHuy > 0) {
            log.info("Scheduler: Đã tự động hủy {} đơn thanh toán trước quá hạn {} phút.",
                    soDonDaHuy, QuanLyVanDonService.THOI_HAN_THANH_TOAN_TRUOC_PHUT);
        }
        return soDonDaHuy;
    }

    @Scheduled(
            fixedDelayString = "${simplain.don-hang.kiem-tra-qua-han-ms:30000}",
            initialDelayString = "${simplain.don-hang.khoi-tao-qua-han-ms:30000}"
    )
    public void chayLichTuDongHuyDonQuaHan() {
        quetVaHuyDonQuaHan();
    }
}
