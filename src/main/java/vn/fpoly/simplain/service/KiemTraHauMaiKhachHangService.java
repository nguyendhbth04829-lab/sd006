package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.YeuCauDoiTraRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Kiểm tra quyền lợi hậu mãi còn hiệu lực của khách hàng (đơn đang giao/xử lý,
 * đơn vừa hoàn thành trong hạn đổi trả 7 ngày, phiếu đổi trả đang mở, đơn chờ hoàn tiền).
 * Khi tài khoản bị tạm khóa (trangThai = 0) nhưng vẫn còn quyền hậu mãi, hệ thống cho phép
 * đăng nhập ở "Chế độ Hạn chế hậu mãi" để khách theo dõi đơn và xử lý đổi/trả, thay vì khóa mù thông tin.
 */
@Service
@RequiredArgsConstructor
public class KiemTraHauMaiKhachHangService {

    public static final int SO_NGAY_HAN_DOI_TRA = DoiTraService.SO_NGAY_DOI_HANG;
    public static final List<String> TRANG_THAI_RMA_DANG_MO = List.of("CHO_XU_LY", "DA_TIEP_NHAN", "DANG_XU_LY", "DANG_GIAO_MOI");

    private final DonHangRepository donHangRepository;
    private final YeuCauDoiTraRepository yeuCauDoiTraRepository;

    public record ThongTinHauMai(
            long soDonDangXuLy,
            long soDonTrongHanDoiTra,
            long soPhieuDoiTraDangMo,
            long soDonChoHoanTien) {

        public boolean coQuyenHauMai() {
            return soDonDangXuLy > 0
                    || soDonTrongHanDoiTra > 0
                    || soPhieuDoiTraDangMo > 0
                    || soDonChoHoanTien > 0;
        }

        public String moTaNgan() {
            List<String> parts = new ArrayList<>();
            if (soDonDangXuLy > 0) {
                parts.add(soDonDangXuLy + " đơn đang xử lý/giao");
            }
            if (soDonTrongHanDoiTra > 0) {
                parts.add(soDonTrongHanDoiTra + " đơn trong hạn đổi/trả");
            }
            if (soPhieuDoiTraDangMo > 0) {
                parts.add(soPhieuDoiTraDangMo + " phiếu đổi/trả đang xử lý");
            }
            if (soDonChoHoanTien > 0) {
                parts.add(soDonChoHoanTien + " đơn chờ hoàn tiền");
            }
            return parts.isEmpty() ? "không còn đơn hàng cần hậu mãi" : String.join(", ", parts);
        }
    }

    @Transactional(readOnly = true)
    public ThongTinHauMai thongKeHauMai(KhachHang kh) {
        if (kh == null || kh.getId() == null) {
            return new ThongTinHauMai(0, 0, 0, 0);
        }
        Long khId = kh.getId();
        String sdt = (kh.getSoDienThoai() != null && !kh.getSoDienThoai().isBlank())
                ? kh.getSoDienThoai().trim()
                : null;
        LocalDateTime mocHanDoiTra = LocalDateTime.now().minusDays(SO_NGAY_HAN_DOI_TRA);

        long dangXuLy = donHangRepository.demDonHangDangXuLyCuaKhachHang(khId, sdt);
        long trongHanDoiTra = donHangRepository.demDonHangHoanThanhTrongHanDoiTra(khId, sdt, mocHanDoiTra);
        long rmaDangMo = yeuCauDoiTraRepository.countByMaKhachHangIdAndTrangThaiIn(khId, TRANG_THAI_RMA_DANG_MO);
        long choHoanTien = donHangRepository.demDonHangChoHoanTienCuaKhachHang(khId, sdt);

        return new ThongTinHauMai(dangXuLy, trongHanDoiTra, rmaDangMo, choHoanTien);
    }

    @Transactional(readOnly = true)
    public boolean coQuyenHauMaiKhiBiKhoa(KhachHang kh) {
        return thongKeHauMai(kh).coQuyenHauMai();
    }

    public boolean laDuongDanDuocPhepKhiHanChe(String uri) {
        if (uri == null || uri.isBlank()) {
            return false;
        }
        int qIdx = uri.indexOf('?');
        String path = qIdx >= 0 ? uri.substring(0, qIdx) : uri;
        return "/khach-hang/don-hang".equals(path)
                || path.startsWith("/khach-hang/don-hang/")
                || "/khach-hang/doi-tra".equals(path)
                || path.startsWith("/khach-hang/doi-tra/");
    }
}
