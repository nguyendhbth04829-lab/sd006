package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatTonKhoDto;
import vn.fpoly.simplain.dto.ChiTietDonHangItemRequest;
import vn.fpoly.simplain.dto.TaoDonHangMod4Request;
import vn.fpoly.simplain.dto.TaoDonHangResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.exception.KhongDuTonKhoException;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service Tạo mới Đơn hàng và Trừ tồn kho trong kho thật (US21 - Mod 5 / Đơn hàng - Hưng).
 * - Tiêu chí 1: Nhận Data từ Dev 4 (Mod 4 - Checkout/Cart) để Insert don_hang & chi_tiet_don_hang.
 * - Tiêu chí 2: Giảm so_luong trong kho thật nguyên tử (Concurrency-safe / Chống Over-selling).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaoDonHangService {

    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final KhachHangRepository khachHangRepository;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final SanPhamRepository sanPhamRepository;

    /**
     * Tạo mới đơn hàng và trừ tồn kho trong kho thật theo giao dịch an toàn (US21).
     * Toàn bộ thao tác chạy trong một Transaction duy nhất; nếu kho không đủ hàng sẽ Rollback ngay lập tức.
     *
     * @param request Dữ liệu đơn hàng nhận từ Mod 4
     * @return Thông tin đơn hàng vừa tạo kèm lịch sử trừ tồn kho
     */
    @Transactional(rollbackFor = Exception.class)
    public TaoDonHangResponse taoDonHangVaTruTonKho(TaoDonHangMod4Request request) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu đặt hàng không được để trống!");
        }

        if (request.getDanhSachChiTiet() == null || request.getDanhSachChiTiet().isEmpty()) {
            throw new IllegalArgumentException("Đơn hàng phải có ít nhất 1 mặt hàng chi tiết!");
        }

        // 0. Chốt tiền của hóa đơn trước khi ghi: mọi số phải khớp nhau đến từng đồng
        kiemTraTienHoaDon(request);

        // 1. Kiểm tra Phương thức thanh toán (US18)
        PhuongThucThanhToan pttt = phuongThucThanhToanRepository.findById(request.getMaPhuongThucId())
                .orElseThrow(() -> new IllegalArgumentException("Phương thức thanh toán ID: " + request.getMaPhuongThucId() + " không tồn tại!"));

        if (!Boolean.TRUE.equals(pttt.getKichHoat())) {
            throw new IllegalArgumentException("Phương thức thanh toán [" + pttt.getTenPhuongThuc() + "] hiện đang bị tắt!");
        }

        // 2. Kiểm tra Khách hàng (nếu có tài khoản)
        KhachHang khachHang = null;
        if (request.getMaKhachHangId() != null) {
            khachHang = khachHangRepository.findById(request.getMaKhachHangId()).orElse(null);
            if (khachHang != null && (khachHang.getTrangThai() == null || khachHang.getTrangThai() != 1)) {
                throw new IllegalStateException("Tài khoản của bạn hiện đang bị khóa, không thể đặt đơn hàng mới!");
            }
        }

        // 3. Tiêu chí 2: Kiểm tra trạng thái hoạt động & tồn kho trước của tất cả các biến thể
        for (ChiTietDonHangItemRequest item : request.getDanhSachChiTiet()) {
            BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId())
                    .orElseThrow(() -> new IllegalArgumentException("Biến thể sản phẩm ID " + item.getMaBienTheId() + " không tồn tại!"));

            if (bt.getKichHoat() != null && !bt.getKichHoat()) {
                throw new IllegalArgumentException("Biến thể sản phẩm [" + bt.getMaSku() + "] hiện đang tạm ngừng kinh doanh!");
            }
            if (bt.getMaSanPhamId() != null) {
                SanPham sp = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
                if (sp != null && sp.getKichHoat() != null && !sp.getKichHoat()) {
                    throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] hiện đang tạm ngừng kinh doanh!");
                }
            }

            int tonKhoHienCo = (bt.getSoLuong() != null) ? bt.getSoLuong() : 0;
            if (tonKhoHienCo < item.getSoLuong()) {
                log.warn("Không đủ hàng trong kho! Mã SPCT: {}, Yêu cầu: {}, Hiện có: {}", bt.getMaSku(), item.getSoLuong(), tonKhoHienCo);
                throw new KhongDuTonKhoException(bt.getId(), bt.getMaSku(), item.getSoLuong(), tonKhoHienCo);
            }
        }

        // 4. Đơn trả trước (chuyển khoản/ví) trừ kho giữ chỗ ngay (tự hoàn nếu quá 5 phút chưa trả);
        //    đơn COD ở CHO_XAC_NHAN chỉ kiểm tra đủ hàng ở bước 3, chờ Admin xác nhận mới trừ kho.
        String maTrangThai = (request.getMaTrangThai() != null && !request.getMaTrangThai().isBlank())
                ? request.getMaTrangThai()
                : "CHO_XAC_NHAN";
        boolean truKhoNgay = QuanLyVanDonService.laPhuongThucThanhToanTruoc(pttt)
                || !"CHO_XAC_NHAN".equalsIgnoreCase(maTrangThai);

        List<CapNhatTonKhoDto> danhSachTonKhoCapNhat = new ArrayList<>();
        int tongSoLuongSanPham = 0;

        for (ChiTietDonHangItemRequest item : request.getDanhSachChiTiet()) {
            if (truKhoNgay) {
                int rowsUpdated = bienTheSanPhamRepository.truTonKhoAtomic(item.getMaBienTheId(), item.getSoLuong());
                if (rowsUpdated != 1) {
                    // Nếu không cập nhật được (do xung đột đa luồng: bị khóa kinh doanh hoặc hết hàng ngay thời điểm trừ)
                    BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElseThrow();
                    if (Boolean.FALSE.equals(bt.getKichHoat())) {
                        throw new IllegalArgumentException("Biến thể sản phẩm [" + bt.getMaSku() + "] hiện đang tạm ngừng kinh doanh!");
                    }
                    if (bt.getMaSanPhamId() != null) {
                        SanPham sp = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
                        if (sp != null && Boolean.FALSE.equals(sp.getKichHoat())) {
                            throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] hiện đang tạm ngừng kinh doanh!");
                        }
                    }
                    throw new KhongDuTonKhoException(bt.getId(), bt.getMaSku(), item.getSoLuong(), bt.getSoLuong());
                }

                // Đọc lại số lượng tồn kho mới sau khi trừ thành công
                BienTheSanPham btSauTru = bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElseThrow();
                danhSachTonKhoCapNhat.add(CapNhatTonKhoDto.builder()
                        .maBienTheId(btSauTru.getId())
                        .maSku(btSauTru.getMaSku())
                        .soLuongDaTru(item.getSoLuong())
                        .soLuongConLai(btSauTru.getSoLuong())
                        .build());
            }

            tongSoLuongSanPham += item.getSoLuong();
        }

        // 5. Tiêu chí 1: Sinh mã đơn hàng và Insert don_hang
        String maDonHang = "DH" + System.currentTimeMillis() + (int) (Math.random() * 900 + 100);

        TrangThaiDonHang trangThai = trangThaiDonHangRepository.findByMaTrangThai(maTrangThai)
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow(
                        () -> new IllegalStateException("Hệ thống chưa thiết lập danh mục trạng thái đơn hàng!")));

        DonHang donHang = DonHang.builder()
                .maDonHang(maDonHang)
                .loaiDonHang("ONLINE")
                .khachHang(khachHang)
                .trangThaiDonHang(trangThai)
                .phuongThucThanhToan(pttt)
                .maGiamGiaId(request.getMaGiamGiaId())
                .tongTienHang(request.getTongTienHang())
                .tienGiamGia(request.getTienGiamGia() != null ? request.getTienGiamGia() : java.math.BigDecimal.ZERO)
                .tienCoolcashDung(request.getTienCoolcashDung() != null ? request.getTienCoolcashDung() : java.math.BigDecimal.ZERO)
                .phiVanChuyen(request.getPhiVanChuyen() != null ? request.getPhiVanChuyen() : java.math.BigDecimal.ZERO)
                .phiThuHoCod(request.getPhiThuHoCod() != null ? request.getPhiThuHoCod() : java.math.BigDecimal.ZERO)
                .tongThanhToan(request.getTongThanhToan())
                .tenNguoiNhan(request.getTenNguoiNhan().trim())
                .soDienThoaiNhan(request.getSoDienThoaiNhan().trim())
                .diaChiGiaoHang(request.getDiaChiGiaoHang().trim())
                .ghiChu(request.getGhiChu() != null ? request.getGhiChu().trim() : null)
                .ngayTao(LocalDateTime.now())
                .build();

        DonHang donHangSaved = donHangRepository.save(donHang);

        // 6. Tiêu chí 1: Insert chi_tiet_don_hang
        for (ChiTietDonHangItemRequest item : request.getDanhSachChiTiet()) {
            BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElseThrow();

            String tenSp = (item.getTenSanPham() != null && !item.getTenSanPham().isBlank())
                    ? item.getTenSanPham().trim()
                    : (bt.getTenSanPham() != null ? bt.getTenSanPham() : "Sản phẩm Mã SPCT: " + bt.getMaSku());

            String maSku = (item.getMaSku() != null && !item.getMaSku().isBlank())
                    ? item.getMaSku().trim()
                    : bt.getMaSku();

            ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                    .maDonHangId(donHangSaved.getId())
                    .maBienTheId(bt.getId())
                    .maComboId(item.getMaComboId())
                    .nhomComboToken(item.getNhomComboToken())
                    .tenSanPham(tenSp)
                    .maSku(maSku)
                    .donGia(item.getDonGia())
                    .giaGoc(bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO)
                    .soLuong(item.getSoLuong())
                    .thanhTien(item.getThanhTien())
                    .build();

            chiTietDonHangRepository.save(chiTiet);
        }

        // 7. Ghi nhận log lịch sử khởi tạo đơn hàng (US22)
        try {
            LichSuTrangThaiDonHang logKhoiTao = LichSuTrangThaiDonHang.builder()
                    .donHang(donHangSaved)
                    .trangThaiMoi(trangThai)
                    .nguoiThucHien(null)
                    .ghiChu("Khởi tạo đơn hàng từ Checkout Storefront")
                    .ngayChuyen(donHangSaved.getNgayTao() != null ? donHangSaved.getNgayTao() : LocalDateTime.now())
                    .build();
            lichSuTrangThaiDonHangRepository.save(logKhoiTao);
        } catch (Exception ex) {
            log.warn("Không thể ghi log lịch sử đơn hàng #{}: {}", donHangSaved.getMaDonHang(), ex.getMessage());
        }

        log.info("US21: Tạo mới thành công đơn hàng #{}, Tổng tiền: {}đ, {}",
                donHangSaved.getMaDonHang(), donHangSaved.getTongThanhToan(),
                truKhoNgay ? ("Đã trừ kho cho " + danhSachTonKhoCapNhat.size() + " mặt hàng") : "Đơn COD chờ xác nhận chưa trừ kho");

        return TaoDonHangResponse.builder()
                .success(true)
                .message(truKhoNgay ? "Tạo mới đơn hàng và trừ tồn kho thành công!" : "Tạo mới đơn hàng COD thành công (tồn kho sẽ trừ khi xác nhận đơn)!")
                .donHangId(donHangSaved.getId())
                .maDonHang(donHangSaved.getMaDonHang())
                .tongThanhToan(donHangSaved.getTongThanhToan())
                .trangThai(trangThai.getTenTrangThai())
                .ngayTao(donHangSaved.getNgayTao())
                .tongSoLuongSanPham(tongSoLuongSanPham)
                .danhSachTonKhoCapNhat(danhSachTonKhoCapNhat)
                .build();
    }

    /**
     * Bất biến tiền của một hóa đơn online (dùng chung cho checkout web và API nội bộ):
     * - Mọi khoản không âm; thanh_tien = don_gia x so_luong cho từng dòng (dòng thành phần combo là 0 x n).
     * - tong_tien_hang = tổng thanh_tien các dòng.
     * - phi_van_chuyen đã gồm phí thu hộ COD, nên phi_thu_ho_cod <= phi_van_chuyen.
     * - tong_thanh_toan = max(tong_tien_hang - tien_giam_gia - tien_coolcash_dung + phi_van_chuyen, 0).
     * Sai lệch dù 1 đồng cũng từ chối, không tự làm tròn hay sửa số.
     */
    static void kiemTraTienHoaDon(TaoDonHangMod4Request request) {
        BigDecimal tongDong = BigDecimal.ZERO;
        for (ChiTietDonHangItemRequest item : request.getDanhSachChiTiet()) {
            if (item.getSoLuong() == null || item.getSoLuong() <= 0) {
                throw new IllegalArgumentException("Số lượng mỗi mặt hàng phải lớn hơn 0!");
            }
            BigDecimal donGia = item.getDonGia();
            BigDecimal thanhTien = item.getThanhTien();
            if (donGia == null || thanhTien == null || donGia.signum() < 0 || thanhTien.signum() < 0) {
                throw new IllegalArgumentException("Đơn giá và thành tiền của mặt hàng không hợp lệ!");
            }
            if (donGia.multiply(BigDecimal.valueOf(item.getSoLuong())).compareTo(thanhTien) != 0) {
                throw new IllegalArgumentException("Thành tiền của mặt hàng không khớp đơn giá x số lượng!");
            }
            tongDong = tongDong.add(thanhTien);
        }
        BigDecimal tongTienHang = request.getTongTienHang();
        if (tongTienHang == null || tongTienHang.compareTo(tongDong) != 0) {
            throw new IllegalArgumentException("Tổng tiền hàng không khớp tổng thành tiền các mặt hàng!");
        }
        BigDecimal giam = request.getTienGiamGia() != null ? request.getTienGiamGia() : BigDecimal.ZERO;
        BigDecimal coolcash = request.getTienCoolcashDung() != null ? request.getTienCoolcashDung() : BigDecimal.ZERO;
        BigDecimal ship = request.getPhiVanChuyen() != null ? request.getPhiVanChuyen() : BigDecimal.ZERO;
        BigDecimal cod = request.getPhiThuHoCod() != null ? request.getPhiThuHoCod() : BigDecimal.ZERO;
        if (giam.signum() < 0 || coolcash.signum() < 0 || ship.signum() < 0 || cod.signum() < 0) {
            throw new IllegalArgumentException("Các khoản giảm giá, điểm và phí không được âm!");
        }
        if (cod.compareTo(ship) > 0) {
            throw new IllegalArgumentException("Phí thu hộ COD phải nằm trong phí vận chuyển!");
        }
        BigDecimal tongDung = tongTienHang.subtract(giam).subtract(coolcash).add(ship).max(BigDecimal.ZERO);
        if (request.getTongThanhToan() == null || request.getTongThanhToan().compareTo(tongDung) != 0) {
            throw new IllegalArgumentException("Tổng thanh toán không khớp: phải là " + tongDung.toPlainString() + " đ!");
        }
    }
}
