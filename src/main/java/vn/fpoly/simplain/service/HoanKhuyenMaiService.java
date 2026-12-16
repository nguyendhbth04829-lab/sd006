package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.ChiTietDonHang;
import vn.fpoly.simplain.entity.ChiTietFlashSale;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.repository.ChiTietFlashSaleRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Hoàn lại khuyến mãi của một đơn khi đơn bị hủy hoặc giao thất bại (US5.02 / US5.03 - Tiêu chí 3):
 * - Lượt dùng Voucher (số lượng đã dùng, ngân sách, voucher trong ví khách).
 * - Suất Flash Sale đã bán của từng món mua giá Flash Sale.
 *
 * Gọi đúng MỘT lần cho mỗi đơn, ngay lúc đơn chuyển sang Đã hủy / Giao thất bại
 * (luồng trạng thái đã chặn chuyển lại từ hai trạng thái kết thúc này nên không bị hoàn trùng).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HoanKhuyenMaiService {

    private final VoucherKhachHangService voucherKhachHangService;
    private final ChiTietFlashSaleRepository chiTietFlashSaleRepository;

    @Transactional(rollbackFor = Exception.class)
    public void hoanVoucherVaSuatFlashSale(DonHang donHang, List<ChiTietDonHang> danhSachChiTiet) {
        if (donHang == null) return;
        hoanVoucher(donHang);
        hoanSuatFlashSale(donHang, danhSachChiTiet);
    }

    /**
     * Lúc đặt hàng, lượt voucher chỉ được ghi nhận khi đơn có mã giảm giá và số tiền giảm > 0
     * (DonHangService.taoDonHangTuGioHang, bước 9) nên khi hoàn cũng xét đúng điều kiện đó.
     */
    private void hoanVoucher(DonHang donHang) {
        Long voucherId = donHang.getMaGiamGiaId();
        BigDecimal tienGiam = donHang.getTienGiamGia();
        if (voucherId == null || tienGiam == null || tienGiam.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Long khachHangId = donHang.getKhachHang() != null ? donHang.getKhachHang().getId() : null;
        voucherKhachHangService.hoanLuotSuDungVoucher(voucherId, khachHangId, tienGiam);
        log.info("Đã hoàn lượt voucher ID [{}] của đơn #{}", voucherId, donHang.getMaDonHang());
    }

    /**
     * Món Flash Sale là món lẻ (không thuộc combo) có đơn giá đúng bằng giá Flash Sale của một đợt
     * đang diễn ra lúc đặt đơn. Món bị thất lạc (MAT_HANG) vẫn được trả suất vì đơn không còn giữ suất đó.
     */
    private void hoanSuatFlashSale(DonHang donHang, List<ChiTietDonHang> danhSachChiTiet) {
        if (danhSachChiTiet == null || danhSachChiTiet.isEmpty()) return;
        LocalDateTime thoiDiemDat = donHang.getNgayTao() != null ? donHang.getNgayTao() : LocalDateTime.now();

        for (ChiTietDonHang item : danhSachChiTiet) {
            boolean laMonCombo = (item.getNhomComboToken() != null && !item.getNhomComboToken().isBlank())
                    || item.getMaComboId() != null;
            if (laMonCombo || item.getMaBienTheId() == null || item.getDonGia() == null
                    || item.getSoLuong() == null || item.getSoLuong() <= 0) {
                continue;
            }

            List<ChiTietFlashSale> dsSuat = chiTietFlashSaleRepository.timSuatFlashSaleCuaDonHang(
                    item.getMaBienTheId(), item.getDonGia(), thoiDiemDat);
            if (dsSuat.isEmpty()) {
                continue; // Món mua giá thường
            }

            ChiTietFlashSale daTru = null;
            for (ChiTietFlashSale suat : dsSuat) {
                if (chiTietFlashSaleRepository.hoanSuatFlashSaleAtomic(suat.getId(), item.getSoLuong()) > 0) {
                    daTru = suat;
                    break;
                }
            }
            if (daTru == null) {
                ChiTietFlashSale fallback = dsSuat.stream()
                        .filter(c -> c.getSoLuongDaBan() != null && c.getSoLuongDaBan() > 0)
                        .findFirst()
                        .orElse(dsSuat.get(0));
                chiTietFlashSaleRepository.datSuatFlashSaleDaBanVeKhong(fallback.getId(), item.getSoLuong());
                daTru = fallback;
            }
            log.info("Đã trả {} suất Flash Sale (chi_tiet_flash_sale ID [{}]) của đơn #{}",
                    item.getSoLuong(), daTru.getId(), donHang.getMaDonHang());
        }
    }
}
