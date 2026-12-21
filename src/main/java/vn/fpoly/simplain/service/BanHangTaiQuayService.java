package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.exception.KhongDuTonKhoException;
import vn.fpoly.simplain.exception.TrungSoDienThoaiException;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ xử lý nghiệp vụ Bán hàng trực tiếp tại quầy (POS) cho SIMPLAIN STORE.
 * Hỗ trợ:
 * 1. Quản lý đa Tab Hóa đơn chờ (Multi-tab POS bills).
 * 2. Tìm kiếm biến thể SKU qua Tên, Mã SKU hoặc Máy quét mã vạch Barcode.
 * 3. Kiểm tra tồn kho thời gian thực & Trừ kho nguyên tử (Atomic decrement).
 * 4. Tìm kiếm / Thêm nhanh thông tin khách hàng tại quầy.
 * 5. Thanh toán trực tiếp tại quầy (Tiền mặt / Chuyển khoản QR), tự động hoàn thành đơn,
 *    ghi log trạng thái, giao dịch thanh toán và tích điểm Loyalty hội viên.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BanHangTaiQuayService {

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private final HoaDonChoRepository hoaDonChoRepository;
    private final ChiTietHoaDonChoRepository chiTietHoaDonChoRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final SanPhamRepository sanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final KhachHangRepository khachHangRepository;
    private final NhanVienRepository nhanVienRepository;
    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final GiaoDichThanhToanRepository giaoDichThanhToanRepository;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final DanhMucRepository danhMucRepository;
    private final VoucherKhachHangService voucherKhachHangService;
    private final PhiVanChuyenService phiVanChuyenService;

    private static final Set<String> MA_QR_CHUYEN_KHOAN_POS = Set.of("QR_PAY", "CHUYEN_KHOAN", "CHUYEN_KHOAN_QR", "VIETQR");

    private static boolean laPhuongThucHopLePos(PhuongThucThanhToan pttt) {
        if (pttt == null || !Boolean.TRUE.equals(pttt.getKichHoat())) {
            return false;
        }
        String ma = pttt.getMaPhuongThuc() != null ? pttt.getMaPhuongThuc().trim().toUpperCase(Locale.ROOT) : "";
        String cong = pttt.getLoaiCong() != null ? pttt.getLoaiCong().trim().toUpperCase(Locale.ROOT) : "";
        return "TIEN_MAT".equals(ma)
                || MA_QR_CHUYEN_KHOAN_POS.contains(ma) || "VIETQR".equals(cong)
                || "SHOPEEPAY".equals(ma) || "SHOPEEPAY".equals(cong);
    }

    public static final String NHAN_TAI_QUAY = "NHAN_TAI_QUAY";
    public static final String GIAO_HANG = "GIAO_HANG";
    /**
     * Hóa đơn chờ có mã bắt đầu bằng tiền tố này đã trừ kho ngay khi thêm hàng vào giỏ.
     * Hóa đơn chờ cũ (mã HDC-...) tạo trước khi đổi cách trừ kho chưa giữ kho: được chuyển đổi
     * (trừ kho cho hàng đang trong giỏ) ở lần dùng đầu tiên. Không cần thêm cột CSDL.
     */
    public static final String TIEN_TO_GIU_KHO = "HDQ-";

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /**
     * Lấy danh sách tất cả các Tab Hóa đơn chờ đang mở tại quầy.
     * Nếu chưa có tab nào, tự động tạo mới Hóa đơn chờ số 1 để thu ngân sử dụng ngay.
     */
    @Transactional
    public List<PosHoaDonChoDto> layDanhSachHoaDonCho() {
        List<HoaDonCho> dsHoaDon = hoaDonChoRepository.findByTrangThaiOrderByNgayTaoAsc("CHO_THANH_TOAN");
        if (dsHoaDon.isEmpty()) {
            HoaDonCho hdcMoi = taoHoaDonChoEntity(null);
            dsHoaDon = List.of(hdcMoi);
        }

        List<PosHoaDonChoDto> result = new ArrayList<>();
        for (HoaDonCho hdc : dsHoaDon) {
            HoaDonCho daChuyen = damBaoDaGiuKho(hdc, false);
            result.add(chuyenDoiSangDto(daChuyen));
        }
        return result;
    }

    /**
     * Tạo thêm 1 Tab Hóa đơn chờ mới tại quầy.
     */
    @Transactional
    public PosHoaDonChoDto taoHoaDonChoMoi(NhanVien nhanVien) {
        long soTabHienTai = hoaDonChoRepository.countByTrangThai("CHO_THANH_TOAN");
        if (soTabHienTai >= 15) {
            throw new IllegalStateException("Đã đạt giới hạn tối đa 15 hóa đơn chờ cùng lúc! Vui lòng thanh toán hoặc hủy bớt hóa đơn chờ.");
        }
        HoaDonCho hdc = taoHoaDonChoEntity(nhanVien);
        return chuyenDoiSangDto(hdc);
    }

    /**
     * Đóng / Hủy một tab hóa đơn chờ.
     */
    @Transactional
    public List<PosHoaDonChoDto> dongHoaDonCho(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID hóa đơn chờ không được để trống!");
        }
        HoaDonCho hdc = hoaDonChoRepository.findById(id).orElse(null);
        if (hdc != null) {
            // Hàng trong giỏ đã trừ kho lúc thêm vào: hủy hóa đơn chờ thì trả lại kho
            if (daGiuKho(hdc)) {
                hoanKhoChoHoaDonCho(hdc.getId());
            }
            chiTietHoaDonChoRepository.deleteByMaHoaDonChoId(hdc.getId());
            hoaDonChoRepository.deleteById(hdc.getId());
            log.info("POS: Đã đóng hóa đơn chờ #{} và hoàn lại tồn kho", hdc.getMaHoaDon());
        }
        return layDanhSachHoaDonCho();
    }

    /**
     * Xóa sạch toàn bộ dữ liệu hóa đơn chờ cũ tại quầy (dùng khi nhân sự đăng nhập phiên mới).
     */
    @Transactional
    public void xoaTatCaHoaDonCho() {
        // Trả lại kho cho toàn bộ hàng đang nằm trong các giỏ chờ trước khi xóa
        Set<Long> dsHdcDaGiuKho = hoaDonChoRepository.findAll().stream()
                .filter(BanHangTaiQuayService::daGiuKho)
                .map(HoaDonCho::getId)
                .collect(Collectors.toSet());
        for (ChiTietHoaDonCho ct : chiTietHoaDonChoRepository.findAll()) {
            if (!dsHdcDaGiuKho.contains(ct.getMaHoaDonChoId())) continue;
            if (ct.getMaBienTheId() != null && ct.getSoLuong() != null && ct.getSoLuong() > 0) {
                bienTheSanPhamRepository.hoanTonKhoAtomic(ct.getMaBienTheId(), ct.getSoLuong());
            }
        }
        chiTietHoaDonChoRepository.deleteAllInBatch();
        hoaDonChoRepository.deleteAllInBatch();
        log.info("POS: Đã xóa sạch toàn bộ dữ liệu hóa đơn chờ cũ sau khi đăng nhập.");
    }

    /**
     * Thêm biến thể sản phẩm vào một tab hóa đơn chờ (hoặc quét mã vạch).
     */
    @Transactional
    public PosHoaDonChoDto themMatHangVaoHoaDonCho(PosThemMatHangRequest req) {
        if (req == null || req.getMaHoaDonChoId() == null || req.getMaBienTheId() == null) {
            throw new IllegalArgumentException("Dữ liệu thêm mặt hàng không hợp lệ!");
        }

        HoaDonCho hdc = hoaDonChoRepository.findById(req.getMaHoaDonChoId())
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn chờ không tồn tại trên hệ thống!"));

        if (!"CHO_THANH_TOAN".equals(hdc.getTrangThai())) {
            throw new IllegalStateException("Hóa đơn này không còn ở trạng thái chờ thanh toán!");
        }
        hdc = damBaoDaGiuKho(hdc, false);

        BienTheSanPham bt = bienTheSanPhamRepository.findById(req.getMaBienTheId())
                .orElseThrow(() -> new IllegalArgumentException("Biến thể sản phẩm không tồn tại!"));

        if (!Boolean.TRUE.equals(bt.getKichHoat())) {
            throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] đang tạm ngưng kinh doanh!");
        }
        if (bt.getMaSanPhamId() != null) {
            SanPham spCheck = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
            if (spCheck != null && Boolean.FALSE.equals(spCheck.getKichHoat())) {
                throw new IllegalArgumentException("Sản phẩm [" + spCheck.getTenSanPham() + "] đang tạm ngưng kinh doanh!");
            }
        }

        // Tồn kho (so_luong) là số còn lại SAU KHI đã trừ hàng nằm trong các giỏ chờ tại quầy
        int tonKho = (bt.getSoLuong() != null) ? bt.getSoLuong() : 0;
        int soLuongThem = (req.getSoLuong() != null && req.getSoLuong() > 0) ? req.getSoLuong() : 1;

        if (tonKho <= 0) {
            throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] đã hết hàng trong kho!");
        }
        if (soLuongThem > tonKho) {
            throw new IllegalArgumentException("Không thể thêm! Số lượng yêu cầu " + soLuongThem +
                    " vượt quá tồn kho hiện có (" + tonKho + ").");
        }

        BigDecimal donGiaHienTai = (bt.getGiaBan() != null) ? bt.getGiaBan() : BigDecimal.ZERO;
        Long bienTheId = bt.getId();
        String maSku = bt.getMaSku();

        // Bán tại quầy: trừ kho ngay khi thêm vào giỏ (nguyên tử, chống 2 quầy cùng lấy món cuối)
        truKhoGioTaiQuay(bienTheId, maSku, soLuongThem);

        // Kiểm tra xem mặt hàng đã có sẵn trong tab hóa đơn chờ này chưa
        Optional<ChiTietHoaDonCho> optExisting = chiTietHoaDonChoRepository
                .findByMaHoaDonChoIdAndMaBienTheId(hdc.getId(), bienTheId);

        if (optExisting.isPresent()) {
            ChiTietHoaDonCho existing = optExisting.get();
            int soLuongMoi = existing.getSoLuong() + soLuongThem;
            existing.setSoLuong(soLuongMoi);
            existing.setDonGia(donGiaHienTai);
            existing.setThanhTien(donGiaHienTai.multiply(BigDecimal.valueOf(soLuongMoi)));
            chiTietHoaDonChoRepository.save(existing);
        } else {
            ChiTietHoaDonCho chiTietMoi = ChiTietHoaDonCho.builder()
                    .maHoaDonChoId(hdc.getId())
                    .maBienTheId(bienTheId)
                    .soLuong(soLuongThem)
                    .donGia(donGiaHienTai)
                    .thanhTien(donGiaHienTai.multiply(BigDecimal.valueOf(soLuongThem)))
                    .build();
            chiTietHoaDonChoRepository.save(chiTietMoi);
        }

        return chuyenDoiSangDto(hoaDonChoRepository.findById(hdc.getId()).orElseThrow());
    }

    /**
     * Cập nhật số lượng mặt hàng trong tab hóa đơn chờ (nút + / - hoặc gõ số lượng).
     */
    @Transactional
    public PosHoaDonChoDto capNhatSoLuong(PosCapNhatSoLuongRequest req) {
        if (req == null || req.getMaChiTietId() == null || req.getSoLuong() == null) {
            throw new IllegalArgumentException("Thông tin cập nhật số lượng không hợp lệ!");
        }

        ChiTietHoaDonCho chiTiet = chiTietHoaDonChoRepository.findById(req.getMaChiTietId())
                .orElseThrow(() -> new IllegalArgumentException("Dòng mặt hàng không tồn tại!"));

        Long hdcId = chiTiet.getMaHoaDonChoId();
        HoaDonCho hdc = hoaDonChoRepository.findById(hdcId)
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn chờ không tồn tại!"));
        if (!"CHO_THANH_TOAN".equals(hdc.getTrangThai())) {
            throw new IllegalStateException("Hóa đơn này không còn ở trạng thái chờ thanh toán!");
        }
        if (!daGiuKho(hdc)) {
            damBaoDaGiuKho(hdc, false);
            chiTiet = chiTietHoaDonChoRepository.findById(req.getMaChiTietId())
                    .orElseThrow(() -> new IllegalArgumentException("Mặt hàng đã hết trong kho và được bỏ khỏi hóa đơn chờ!"));
        }

        int soLuongCu = chiTiet.getSoLuong() != null ? chiTiet.getSoLuong() : 0;
        if (req.getSoLuong() <= 0) {
            // Bỏ khỏi giỏ: trả lại kho phần đã giữ
            if (soLuongCu > 0) {
                bienTheSanPhamRepository.hoanTonKhoAtomic(chiTiet.getMaBienTheId(), soLuongCu);
            }
            chiTietHoaDonChoRepository.deleteById(chiTiet.getId());
        } else {
            BienTheSanPham bt = bienTheSanPhamRepository.findById(chiTiet.getMaBienTheId())
                    .orElseThrow(() -> new IllegalArgumentException("Biến thể sản phẩm không tồn tại!"));
            if (!Boolean.TRUE.equals(bt.getKichHoat())) {
                throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] đang tạm ngưng kinh doanh!");
            }
            if (bt.getMaSanPhamId() != null) {
                SanPham spCheck = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
                if (spCheck != null && Boolean.FALSE.equals(spCheck.getKichHoat())) {
                    throw new IllegalArgumentException("Sản phẩm [" + spCheck.getTenSanPham() + "] đang tạm ngưng kinh doanh!");
                }
            }
            int tonKho = (bt.getSoLuong() != null) ? bt.getSoLuong() : 0;
            // Kho đã trừ sẵn phần trong giỏ, nên tối đa = số đang giữ + số còn trong kho
            int toiDa = soLuongCu + tonKho;
            if (req.getSoLuong() > toiDa) {
                throw new IllegalArgumentException("Không đủ hàng! Mã SPCT [" + bt.getMaSku() + "] chỉ đặt được tối đa " + toiDa + " cái.");
            }
            BigDecimal donGiaHienTai = (bt.getGiaBan() != null) ? bt.getGiaBan() : BigDecimal.ZERO;
            int chenhLech = req.getSoLuong() - soLuongCu;
            if (chenhLech > 0) {
                truKhoGioTaiQuay(bt.getId(), bt.getMaSku(), chenhLech);
            } else if (chenhLech < 0) {
                bienTheSanPhamRepository.hoanTonKhoAtomic(bt.getId(), -chenhLech);
            }
            chiTiet.setSoLuong(req.getSoLuong());
            chiTiet.setDonGia(donGiaHienTai);
            chiTiet.setThanhTien(donGiaHienTai.multiply(BigDecimal.valueOf(req.getSoLuong())));
            chiTietHoaDonChoRepository.save(chiTiet);
        }

        return chuyenDoiSangDto(hoaDonChoRepository.findById(hdcId).orElseThrow());
    }

    /**
     * Xóa mặt hàng khỏi tab hóa đơn chờ.
     */
    @Transactional
    public PosHoaDonChoDto xoaMatHang(Long chiTietId) {
        if (chiTietId == null) {
            throw new IllegalArgumentException("ID mặt hàng không được để trống!");
        }
        ChiTietHoaDonCho chiTiet = chiTietHoaDonChoRepository.findById(chiTietId)
                .orElseThrow(() -> new IllegalArgumentException("Dòng mặt hàng không tồn tại!"));
        Long hdcId = chiTiet.getMaHoaDonChoId();
        HoaDonCho hdc = hoaDonChoRepository.findById(hdcId)
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn chờ không tồn tại!"));
        if (!"CHO_THANH_TOAN".equals(hdc.getTrangThai())) {
            throw new IllegalStateException("Hóa đơn này không còn ở trạng thái chờ thanh toán!");
        }
        // Bỏ khỏi giỏ: trả lại kho phần đã giữ (hóa đơn chờ cũ chưa giữ kho thì chỉ xóa dòng)
        if (daGiuKho(hdc) && chiTiet.getSoLuong() != null && chiTiet.getSoLuong() > 0) {
            bienTheSanPhamRepository.hoanTonKhoAtomic(chiTiet.getMaBienTheId(), chiTiet.getSoLuong());
        }
        chiTietHoaDonChoRepository.deleteById(chiTiet.getId());

        return chuyenDoiSangDto(hoaDonChoRepository.findById(hdcId).orElseThrow());
    }

    /**
     * Gán / Cập nhật khách hàng vào Hóa đơn chờ.
     */
    @Transactional
    public PosHoaDonChoDto capNhatKhachHangChoHoaDon(Long hoaDonChoId, Long khachHangId, String ten, String sdt) {
        HoaDonCho hdc = hoaDonChoRepository.findById(hoaDonChoId)
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn chờ không tồn tại!"));

        if (khachHangId != null) {
            KhachHang kh = khachHangRepository.findById(khachHangId).orElse(null);
            if (kh != null) {
                hdc.setKhachHang(kh);
                hdc.setTenKhachHang(kh.getHoTen());
                hdc.setSoDienThoaiKhach(kh.getSoDienThoai());
            }
        } else {
            hdc.setKhachHang(null);
            hdc.setTenKhachHang((ten != null && !ten.isBlank()) ? ten.trim() : "Khách lẻ tại quầy");
            hdc.setSoDienThoaiKhach((sdt != null && !sdt.isBlank()) ? sdt.trim() : "");
        }

        hoaDonChoRepository.save(hdc);
        return chuyenDoiSangDto(hdc);
    }

    /**
     * Tìm kiếm biến thể sản phẩm cho POS (trả về toàn bộ biến thể đang mở bán của shop, không giới hạn 30 bản ghi).
     */
    @Transactional(readOnly = true)
    public List<PosItemDto> timKiemBienTheChoPos(String tuKhoa) {
        return timKiemBienTheChoPos(tuKhoa, null);
    }

    /**
     * Tìm kiếm toàn bộ biến thể sản phẩm cho POS có hỗ trợ lọc theo Danh mục (cả danh mục cha và mọi cấp con)
     * và tìm theo tên sản phẩm, mã sản phẩm, SKU, mã vạch Barcode, màu sắc, kích thước.
     */
    @Transactional(readOnly = true)
    public List<PosItemDto> timKiemBienTheChoPos(String tuKhoa, Long maDanhMucId) {
        return timKiemBienTheChoPos(tuKhoa, maDanhMucId, null, null, null);
    }

    /**
     * Tìm kiếm toàn bộ biến thể sản phẩm cho POS có hỗ trợ lọc theo Danh mục (cha/con), Màu sắc, Kích thước, Tồn kho
     * và tìm theo tên sản phẩm, mã sản phẩm, SKU, mã vạch Barcode, màu sắc, kích thước (hỗ trợ tiếng Việt không dấu).
     */
    @Transactional(readOnly = true)
    public List<PosItemDto> timKiemBienTheChoPos(String tuKhoa,
                                                 Long maDanhMucId,
                                                 Long maMauSacId,
                                                 Long maKichThuocId,
                                                 String tonKho) {
        String kw = (tuKhoa != null) ? tuKhoa.trim() : "";
        String kwNorm = chuanHoaTimKiemPos(kw);
        String tonKhoFilter = (tonKho != null) ? tonKho.trim().toUpperCase(Locale.ROOT) : "TAT_CA";

        // Nạp bản đồ tra cứu 1 lần để tránh N+1 và lọc nhanh trên toàn bộ biến thể của shop
        Map<Long, SanPham> mapSp = sanPhamRepository.findAll().stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));
        Map<Long, MauSac> mapMs = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKt = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));

        // 1. Tập ID danh mục cần lọc (bao gồm danh mục đang chọn + toàn bộ danh mục con nhiều cấp)
        Set<Long> dsDmId = null;
        if (maDanhMucId != null) {
            dsDmId = new HashSet<>();
            dsDmId.add(maDanhMucId);
            List<DanhMuc> tatCaDm = danhMucRepository.findAll();
            boolean themMoi = true;
            while (themMoi) {
                themMoi = false;
                for (DanhMuc dm : tatCaDm) {
                    if (dm.getId() != null && dm.getMaDanhMucCha() != null
                            && dsDmId.contains(dm.getMaDanhMucCha())
                            && dsDmId.add(dm.getId())) {
                        themMoi = true;
                    }
                }
            }
        }

        // 2. Nếu quét Barcode / nhập chính xác mã SKU khi không lọc danh mục/màu/size/tồn -> trả về ngay biến thể khớp
        boolean coFilterPhu = maDanhMucId != null || maMauSacId != null || maKichThuocId != null
                || (tonKho != null && !tonKho.isBlank() && !"TAT_CA".equalsIgnoreCase(tonKho));
        if (!kw.isEmpty() && !coFilterPhu) {
            Optional<BienTheSanPham> optBarcode = bienTheSanPhamRepository.findByMaVachBarcodeIgnoreCase(kw);
            if (optBarcode.isPresent() && !Boolean.FALSE.equals(optBarcode.get().getKichHoat())) {
                SanPham sp = mapSp.get(optBarcode.get().getMaSanPhamId());
                if (sp != null && !Boolean.FALSE.equals(sp.getKichHoat())) {
                    return mapSangPosItemDtoList(List.of(optBarcode.get()), mapSp, mapMs, mapKt);
                }
            }
            Optional<BienTheSanPham> optSku = bienTheSanPhamRepository.findByMaSkuIgnoreCase(kw);
            if (optSku.isPresent() && !Boolean.FALSE.equals(optSku.get().getKichHoat())) {
                SanPham sp = mapSp.get(optSku.get().getMaSanPhamId());
                if (sp != null && !Boolean.FALSE.equals(sp.getKichHoat())) {
                    return mapSangPosItemDtoList(List.of(optSku.get()), mapSp, mapMs, mapKt);
                }
            }
        }

        // 3. Lấy TOÀN BỘ biến thể đang mở bán của shop, lọc danh mục, màu sắc, kích thước, tồn kho & từ khóa
        final Set<Long> dmFilter = dsDmId;
        List<BienTheSanPham> dsLoc = bienTheSanPhamRepository
                .findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"))
                .stream()
                .filter(bt -> !Boolean.FALSE.equals(bt.getKichHoat()))
                .filter(bt -> {
                    SanPham sp = mapSp.get(bt.getMaSanPhamId());
                    if (sp == null || Boolean.FALSE.equals(sp.getKichHoat())) {
                        return false;
                    }
                    if (dmFilter != null) {
                        if (sp.getMaDanhMucId() == null || !dmFilter.contains(sp.getMaDanhMucId())) {
                            return false;
                        }
                    }
                    if (maMauSacId != null && !Objects.equals(bt.getMaMauSacId(), maMauSacId)) {
                        return false;
                    }
                    if (maKichThuocId != null && !Objects.equals(bt.getMaKichThuocId(), maKichThuocId)) {
                        return false;
                    }
                    int ton = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                    switch (tonKhoFilter) {
                        case "CON_HANG":
                            if (ton <= 0) return false;
                            break;
                        case "SAP_HET":
                            if (ton <= 0 || ton > 10) return false;
                            break;
                        case "HET_HANG":
                            if (ton > 0) return false;
                            break;
                        default:
                            break;
                    }
                    if (kwNorm.isEmpty()) {
                        return true;
                    }
                    MauSac ms = mapMs.get(bt.getMaMauSacId());
                    KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
                    StringBuilder sb = new StringBuilder();
                    if (bt.getMaSku() != null) sb.append(bt.getMaSku()).append(' ');
                    if (bt.getMaVachBarcode() != null) sb.append(bt.getMaVachBarcode()).append(' ');
                    if (sp.getTenSanPham() != null) sb.append(sp.getTenSanPham()).append(' ');
                    if (sp.getMaSanPham() != null) sb.append(sp.getMaSanPham()).append(' ');
                    if (ms != null && ms.getTenMau() != null) sb.append(ms.getTenMau()).append(' ');
                    if (kt != null && kt.getMaKichThuoc() != null) sb.append(kt.getMaKichThuoc()).append(' ');
                    if (kt != null && kt.getTenKichThuoc() != null) sb.append(kt.getTenKichThuoc()).append(' ');
                    return chuanHoaTimKiemPos(sb.toString()).contains(kwNorm);
                })
                .sorted((a, b) -> {
                    boolean conA = a.getSoLuong() != null && a.getSoLuong() > 0;
                    boolean conB = b.getSoLuong() != null && b.getSoLuong() > 0;
                    if (conA != conB) return conA ? -1 : 1;
                    SanPham spA = mapSp.get(a.getMaSanPhamId());
                    SanPham spB = mapSp.get(b.getMaSanPhamId());
                    String tenA = (spA != null && spA.getTenSanPham() != null) ? spA.getTenSanPham() : "";
                    String tenB = (spB != null && spB.getTenSanPham() != null) ? spB.getTenSanPham() : "";
                    int cmp = tenA.compareToIgnoreCase(tenB);
                    if (cmp != 0) return cmp;
                    return Long.compare(b.getId() != null ? b.getId() : 0L, a.getId() != null ? a.getId() : 0L);
                })
                .toList();

        return mapSangPosItemDtoList(dsLoc, mapSp, mapMs, mapKt);
    }

    private String chuanHoaTimKiemPos(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    /**
     * Tìm kiếm khách hàng theo Tên, SĐT hoặc Mã KH.
     * Hỗ trợ tìm kiếm thông minh: Tự động chuẩn hóa số điện thoại loại bỏ ký tự rác (dấu cách, dấu chấm, dấu gạch ngang).
     */
    @Transactional(readOnly = true)
    public List<KhachHang> timKiemKhachHangChoPos(String tuKhoa) {
        String kw = (tuKhoa != null) ? tuKhoa.trim() : "";
        String sdtDigits = kw.replaceAll("[^0-9]", "");
        if (sdtDigits.startsWith("84") && sdtDigits.length() >= 10) {
            sdtDigits = "0" + sdtDigits.substring(2);
        }
        return khachHangRepository.timKiemKhachHangChoPos(kw, sdtDigits, PageRequest.of(0, 15));
    }

    /**
     * Tạo nhanh khách hàng mới ngay tại quầy thu ngân.
     * - Tự động chuẩn hóa số điện thoại (chỉ lưu số, đồng bộ đầu số 0...).
     * - Kiểm tra định dạng số điện thoại chuẩn di động Việt Nam.
     * - Kiểm tra trùng lặp số điện thoại: Không cho phép tạo mới nếu số đã có trong hệ thống,
     *   báo lỗi rõ ràng kèm thông tin khách hàng đang sở hữu để hỗ trợ thu ngân chọn ngay.
     * - Tự động tạo hồ sơ hội viên Loyalty để tích điểm ngay lần mua đầu.
     */
    @Transactional
    public KhachHang taoKhachHangNhanh(PosTaoKhachHangNhanhRequest req) {
        if (req == null || req.getHoTen() == null || req.getHoTen().isBlank()) {
            throw new IllegalArgumentException("Họ và tên khách hàng không được để trống!");
        }
        if (req.getSoDienThoai() == null || req.getSoDienThoai().isBlank()) {
            throw new IllegalArgumentException("Số điện thoại khách hàng không được để trống!");
        }

        String hoTenChuan = req.getHoTen().trim();
        String sdtRaw = req.getSoDienThoai().trim();
        String sdtChuan = sdtRaw.replaceAll("[^0-9]", "");
        if (sdtChuan.startsWith("84") && sdtChuan.length() >= 10) {
            sdtChuan = "0" + sdtChuan.substring(2);
        }
        if (sdtChuan.isBlank()) {
            sdtChuan = sdtRaw;
        }

        // 1. Kiểm tra định dạng số điện thoại di động Việt Nam (10 số, đầu 03, 05, 07, 08, 09)
        if (!sdtChuan.matches("^0[35789][0-9]{8}$")) {
            throw new IllegalArgumentException("Số điện thoại '" + sdtRaw + "' không đúng định dạng (phải gồm 10 chữ số, bắt đầu bằng 03, 05, 07, 08, 09; ví dụ: 0912345678, 0388888888)!");
        }

        // 2. Kiểm tra trùng lặp số điện thoại trong hệ thống
        Optional<KhachHang> existing = khachHangRepository.findBySoDienThoai(sdtChuan);
        if (existing.isEmpty() && !sdtRaw.equals(sdtChuan)) {
            existing = khachHangRepository.findBySoDienThoai(sdtRaw);
        }

        if (existing.isPresent()) {
            throw new TrungSoDienThoaiException(sdtChuan, existing.get());
        }

        // 3. Kiểm tra email nếu có nhập
        String emailChuan = null;
        if (req.getEmail() != null && !req.getEmail().isBlank()) {
            String emailTrim = req.getEmail().trim().toLowerCase();
            if (!emailTrim.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                throw new IllegalArgumentException("Địa chỉ email không đúng định dạng (VD: example@gmail.com)!");
            }
            if (khachHangRepository.existsByEmail(emailTrim)) {
                throw new IllegalArgumentException("Địa chỉ email '" + emailTrim + "' đã tồn tại trong hệ thống!");
            }
            emailChuan = emailTrim;
        } else {
            emailChuan = sdtChuan + "@pos.simplain.vn";
        }

        String maKh = "KH" + System.currentTimeMillis();
        KhachHang kh = KhachHang.builder()
                .maKhachHang(maKh)
                .hoTen(hoTenChuan)
                .soDienThoai(sdtChuan)
                .email(emailChuan)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build();

        KhachHang khMoi = khachHangRepository.save(kh);
        loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khMoi.getId());
        return khMoi;
    }

    /** Định dạng tiền kiểu Việt Nam cho thông báo lỗi (vd 1.250.000). */
    private static String dinhDangTienVnd(BigDecimal soTien) {
        return String.format(java.util.Locale.US, "%,.0f", soTien != null ? soTien : BigDecimal.ZERO).replace(',', '.');
    }

    /**
     * Thanh toán Hóa đơn bán hàng tại quầy (POS):
     * 1. Trừ tồn kho thật nguyên tử (Atomic decrement).
     * 2. Insert don_hang (loai_don_hang = 'TAI_QUAY', trang_thai = 'HOAN_THANH').
     * 3. Insert chi_tiet_don_hang.
     * 4. Ghi log lịch sử trạng thái (lich_su_trang_thai_don_hang).
     * 5. Ghi log giao dịch thanh toán (giao_dich_thanh_toan).
     * 6. Tự động tích điểm Loyalty nếu khách có tài khoản hội viên.
     * 7. Xóa hoặc kết thúc hóa đơn chờ.
     */
    @Transactional(rollbackFor = Exception.class)
    public PosThanhToanResponse thanhToan(PosThanhToanRequest req, NhanVien nhanVienThuNgan) {
        if (req == null || req.getMaHoaDonChoId() == null) {
            throw new IllegalArgumentException("Thông tin thanh toán không hợp lệ!");
        }

        HoaDonCho hdc = hoaDonChoRepository.findById(req.getMaHoaDonChoId())
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn chờ không tồn tại!"));
        // Khóa dòng hóa đơn chờ (UPDLOCK) tới hết transaction: bấm "Thanh toán" 2 lần thì lần sau phải chờ
        // lần đầu xong, lúc đó hóa đơn chờ đã bị xóa -> báo lỗi thay vì trừ kho và tạo đơn lần 2.
        if (entityManager != null) {
            List<?> conTonTai = entityManager.createNativeQuery(
                            "SELECT id FROM hoa_don_cho WITH (UPDLOCK, ROWLOCK) WHERE id = ?1")
                    .setParameter(1, hdc.getId())
                    .getResultList();
            if (conTonTai.isEmpty()) {
                throw new IllegalArgumentException("Hóa đơn chờ đã được thanh toán hoặc không còn tồn tại!");
            }
        }

        List<ChiTietHoaDonCho> dsChiTiet = chiTietHoaDonChoRepository.findByMaHoaDonChoIdOrderByIdAsc(hdc.getId());
        if (dsChiTiet.isEmpty()) {
            throw new IllegalArgumentException("Hóa đơn chưa có bất kỳ mặt hàng nào, không thể thanh toán!");
        }
        // Hóa đơn chờ cũ chưa giữ kho: trừ kho ngay bây giờ (thiếu hàng thì báo lỗi như trước)
        if (!daGiuKho(hdc)) {
            hdc = damBaoDaGiuKho(hdc, true);
        }

        // 1. Kiểm tra Phương thức thanh toán
        if (req.getMaPhuongThucId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn phương thức thanh toán hợp lệ!");
        }
        PhuongThucThanhToan pttt = phuongThucThanhToanRepository.findById(req.getMaPhuongThucId())
                .orElseThrow(() -> new IllegalArgumentException("Phương thức thanh toán được chọn không tồn tại!"));
        // Chỉ nhận phương thức dùng được tại quầy (tiền mặt, QR/chuyển khoản, ShopeePay) và đang bật
        if (!laPhuongThucHopLePos(pttt)) {
            throw new IllegalArgumentException(
                    "Phương thức thanh toán [" + pttt.getTenPhuongThuc() + "] không dùng được tại quầy. Chọn Tiền mặt, QR chuyển khoản hoặc ShopeePay.");
        }

        Map<Long, SanPham> mapSp = sanPhamRepository.findAll().stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));
        Map<Long, BienTheSanPham> mapBt = new HashMap<>();

        // 2. Kiểm tra trạng thái mở bán, giá hiện tại & tồn kho trước khi trừ
        for (ChiTietHoaDonCho item : dsChiTiet) {
            BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId())
                    .orElseThrow(() -> new IllegalArgumentException("Biến thể ID " + item.getMaBienTheId() + " không tồn tại!"));

            if (!Boolean.TRUE.equals(bt.getKichHoat())) {
                throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] đã ngừng kinh doanh, vui lòng xóa khỏi hóa đơn chờ!");
            }
            SanPham sp = bt.getMaSanPhamId() != null ? mapSp.get(bt.getMaSanPhamId()) : null;
            if (sp != null && Boolean.FALSE.equals(sp.getKichHoat())) {
                throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] đã ngừng kinh doanh, vui lòng xóa khỏi hóa đơn chờ!");
            }

            mapBt.put(bt.getId(), bt);
        }

        // 3. Tồn kho đã được trừ ngay lúc thêm hàng vào giỏ tại quầy, thanh toán không trừ lần nữa.

        // 4. Tính toán tiền hoàn toàn theo giá bán hiện hành trên máy chủ (không dùng giá cũ lưu tạm trong hóa đơn chờ)
        BigDecimal tongTienHang = BigDecimal.ZERO;
        for (ChiTietHoaDonCho item : dsChiTiet) {
            BienTheSanPham bt = mapBt.get(item.getMaBienTheId());
            BigDecimal donGiaHienTai = (bt != null && bt.getGiaBan() != null) ? bt.getGiaBan() : BigDecimal.ZERO;
            BigDecimal thanhTienHienTai = donGiaHienTai.multiply(BigDecimal.valueOf(item.getSoLuong()));
            tongTienHang = tongTienHang.add(thanhTienHienTai);
        }
        // Giá bán / Flash Sale vừa đổi sau khi thu ngân mở hóa đơn: chặn, không chốt theo số khác số trên màn hình
        if (req.getTongTienHangHienThi() != null && tongTienHang.compareTo(req.getTongTienHangHienThi()) != 0) {
            throw new IllegalArgumentException("Tổng tiền hàng vừa được cập nhật từ " + dinhDangTienVnd(req.getTongTienHangHienThi())
                    + " đ sang " + dinhDangTienVnd(tongTienHang) + " đ, vui lòng kiểm tra lại hóa đơn trước khi thanh toán!");
        }

        // Không tin tưởng số tiền giảm giá gửi tùy ý từ trình duyệt khi không có voucher hợp lệ
        BigDecimal tienGiamGia = BigDecimal.ZERO;

        BigDecimal tienCoolcashDung = (req.getTienCoolcashDung() != null && req.getTienCoolcashDung().compareTo(BigDecimal.ZERO) > 0)
                ? req.getTienCoolcashDung()
                : BigDecimal.ZERO;

        // 5. Khách hàng & Tự động lưu khách hàng mới nếu có nhập SĐT
        KhachHang khachHang = null;
        if (req.getMaKhachHangId() != null) {
            khachHang = khachHangRepository.findById(req.getMaKhachHangId()).orElse(null);
        } else if (hdc.getKhachHang() != null) {
            khachHang = hdc.getKhachHang();
        } else if (req.getSoDienThoaiKhach() != null && !req.getSoDienThoaiKhach().isBlank() && !"0000000000".equals(req.getSoDienThoaiKhach().trim())) {
            // Khách có cung cấp SĐT: Tìm xem đã có tài khoản chưa, nếu chưa có thì TỰ ĐỘNG LƯU KHÁCH HÀNG MỚI!
            String sdtRaw = req.getSoDienThoaiKhach().trim();
            String sdtChuan = sdtRaw.replaceAll("[^0-9]", "");
            if (sdtChuan.startsWith("84") && sdtChuan.length() >= 10) {
                sdtChuan = "0" + sdtChuan.substring(2);
            }
            if (sdtChuan.isBlank()) {
                sdtChuan = sdtRaw;
            }
            final String sdtFinal = sdtChuan;
            khachHang = khachHangRepository.findBySoDienThoai(sdtFinal).orElseGet(() -> {
                String tenKh = (req.getTenKhachHang() != null && !req.getTenKhachHang().isBlank()) ? req.getTenKhachHang().trim() : "Khách hàng " + sdtFinal;
                KhachHang moi = KhachHang.builder()
                        .maKhachHang("KH" + System.currentTimeMillis())
                        .hoTen(tenKh)
                        .soDienThoai(sdtFinal)
                        .email(sdtFinal + "@pos.simplain.vn")
                        .trangThai(1)
                        .ngayTao(LocalDateTime.now())
                        .build();
                KhachHang khSaved = khachHangRepository.save(moi);
                loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khSaved.getId());
                log.info("POS: Đã tự động tạo hồ sơ khách hàng mới #{} ({}) tại quầy", khSaved.getId(), khSaved.getHoTen());
                return khSaved;
            });
        }

        // Kiểm tra sử dụng điểm tích lũy Coolcash giảm giá
        if (tienCoolcashDung.compareTo(BigDecimal.ZERO) > 0) {
            if (!vn.fpoly.simplain.util.LamTronTien.laBoiSoNghin(tienCoolcashDung)) {
                throw new IllegalArgumentException("Điểm CoolCash sử dụng tại quầy phải là bội số 1.000đ.");
            }
            if (khachHang == null || khachHang.getId() == null) {
                throw new IllegalArgumentException("Khách vãng lai không có tài khoản tích điểm! Vui lòng chọn hoặc nhập SĐT khách hàng để sử dụng điểm giảm giá.");
            }
            HoSoHoiVien hoSoHienTai = loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khachHang.getId());
            BigDecimal soDuHienCo = (hoSoHienTai.getSoDuCoolcash() != null) ? hoSoHienTai.getSoDuCoolcash() : BigDecimal.ZERO;
            if (tienCoolcashDung.compareTo(soDuHienCo) > 0) {
                throw new IllegalArgumentException("Số điểm giảm giá yêu cầu (" + tienCoolcashDung + " đ) vượt quá số dư điểm hiện có (" + soDuHienCo + " đ) của khách hàng!");
            }
        }

        // Hình thức nhận hàng: POS chỉ hỗ trợ bán và nhận hàng trực tiếp tại quầy
        if (GIAO_HANG.equalsIgnoreCase(req.getHinhThucNhanHang())) {
            throw new IllegalArgumentException("Bán hàng tại quầy (POS) chỉ hỗ trợ nhận hàng trực tiếp tại quầy, không hỗ trợ giao hàng.");
        }
        boolean laGiaoHang = false;
        BigDecimal phiVanChuyen = BigDecimal.ZERO;
        String diaChiGiao = "Mua và nhận hàng trực tiếp tại quầy SIMPLAIN STORE";

        // Voucher tại quầy: máy chủ kiểm tra và tự tính tiền giảm (không tin số giảm gửi từ trình duyệt)
        Long maGiamGiaId = null;
        boolean laVoucherVanChuyen = false;
        String maVoucherApDung = null;
        if (req.getMaVoucher() != null && !req.getMaVoucher().isBlank()) {
            // Mã miễn phí vận chuyển chỉ hợp lệ với đơn Giao hàng có phí ship và chỉ giảm tối đa bằng phí ship
            ValidateVoucherResultDto kq = voucherKhachHangService.kiemTraVoucherTaiQuay(
                    req.getMaVoucher(), tongTienHang, khachHang != null ? khachHang.getId() : null, laGiaoHang, phiVanChuyen);
            if (!kq.isHopLe()) {
                throw new IllegalArgumentException(kq.getThongBao());
            }
            tienGiamGia = kq.getTienGiam();
            maGiamGiaId = kq.getVoucherId();
            maVoucherApDung = kq.getMaCode();
            laVoucherVanChuyen = kq.isVoucherVanChuyen();
        }
        if (maGiamGiaId == null) {
            // Số giảm tay gửi lên (không có voucher) phải chẵn 1.000đ; máy chủ vẫn không tự áp số giảm tùy ý từ trình duyệt
            BigDecimal giamTayYeuCau = req.getTienGiamGia() != null ? req.getTienGiamGia() : BigDecimal.ZERO;
            if (giamTayYeuCau.compareTo(BigDecimal.ZERO) > 0 && !vn.fpoly.simplain.util.LamTronTien.laBoiSoNghin(giamTayYeuCau)) {
                throw new IllegalArgumentException("Giảm giá tay tại quầy phải là bội số 1.000đ.");
            }
            // Giảm giá tay tại quầy (không có voucher): tối đa 50% tiền hàng, tránh xuất hóa đơn 0đ tùy ý
            BigDecimal tranGiamTay = tongTienHang.multiply(new BigDecimal("0.5")).setScale(0, java.math.RoundingMode.DOWN);
            if (tienGiamGia.compareTo(tranGiamTay) > 0) {
                throw new IllegalArgumentException("Giảm giá tay tại quầy tối đa 50% tiền hàng ("
                        + tranGiamTay.toPlainString() + " đ). Muốn giảm nhiều hơn vui lòng dùng voucher.");
            }
        }
        // Phần giảm trừ vào tiền hàng (mã freeship chỉ trừ vào phí ship, không trừ tiền hàng)
        BigDecimal giamTrenTienHang = laVoucherVanChuyen ? BigDecimal.ZERO : tienGiamGia;
        if (!laVoucherVanChuyen && tienGiamGia.compareTo(tongTienHang) > 0) {
            tienGiamGia = tongTienHang;
            giamTrenTienHang = tienGiamGia;
        }
        // Mức giảm voucher vừa đổi (voucher vẫn còn hiệu lực) so với số thu ngân đang thấy
        if (req.getTienGiamGiaHienThi() != null && tienGiamGia.compareTo(req.getTienGiamGiaHienThi()) != 0) {
            throw new IllegalArgumentException("Mức giảm voucher vừa được cập nhật từ " + dinhDangTienVnd(req.getTienGiamGiaHienThi())
                    + " đ sang " + dinhDangTienVnd(tienGiamGia) + " đ, vui lòng kiểm tra lại hóa đơn trước khi thanh toán!");
        }
        if (tienCoolcashDung.compareTo(tongTienHang.subtract(giamTrenTienHang)) > 0) {
            tienCoolcashDung = tongTienHang.subtract(giamTrenTienHang).max(BigDecimal.ZERO);
        }

        BigDecimal tongThanhToan = tongTienHang.subtract(tienGiamGia).subtract(tienCoolcashDung).add(phiVanChuyen);
        if (tongThanhToan.compareTo(BigDecimal.ZERO) < 0) {
            tongThanhToan = BigDecimal.ZERO;
        }

        BigDecimal tienKhachDua = (req.getTienKhachDua() != null) ? req.getTienKhachDua() : BigDecimal.ZERO;

        // Nếu là tiền mặt thì kiểm tra tiền khách đưa
        if ("TIEN_MAT".equalsIgnoreCase(pttt.getMaPhuongThuc())) {
            if (tienKhachDua.compareTo(tongThanhToan) < 0) {
                throw new IllegalArgumentException("Tiền khách đưa (" + tienKhachDua + " đ) chưa đủ để thanh toán tổng tiền (" + tongThanhToan + " đ)!");
            }
        } else {
            // Thanh toán chuyển khoản / QR / ví: tiền khách đưa luôn đúng bằng tổng thanh toán, không tin số client gửi
            // (tránh còn sót số tiền khách đưa cũ khi đổi từ tiền mặt sang QR làm sai đối chiếu ca)
            tienKhachDua = tongThanhToan;
        }

        BigDecimal tienThuaTraKhach = tienKhachDua.subtract(tongThanhToan);
        if (tienThuaTraKhach.compareTo(BigDecimal.ZERO) < 0) {
            tienThuaTraKhach = BigDecimal.ZERO;
        }

        String tenNguoiNhan = (req.getTenKhachHang() != null && !req.getTenKhachHang().isBlank())
                ? req.getTenKhachHang().trim()
                : ((khachHang != null) ? khachHang.getHoTen() : "Khách lẻ tại quầy");

        String sdtNhan = (req.getSoDienThoaiKhach() != null && !req.getSoDienThoaiKhach().isBlank())
                ? req.getSoDienThoaiKhach().trim()
                : ((khachHang != null && khachHang.getSoDienThoai() != null) ? khachHang.getSoDienThoai() : "0000000000");

        // 6. Đơn tại quầy chỉ có 2 trạng thái: Đã nhận (HOAN_THANH) hoặc Giao hàng (DANG_GIAO)
        String maTrangThaiPos = laGiaoHang ? "DANG_GIAO" : "HOAN_THANH";
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai(maTrangThaiPos)
                .orElseThrow(() -> new IllegalStateException("Hệ thống chưa thiết lập trạng thái " + maTrangThaiPos + "!"));

        String maDonHang = "DH-POS-" + System.currentTimeMillis();

        DonHang donHang = DonHang.builder()
                .maDonHang(maDonHang)
                .loaiDonHang("TAI_QUAY")
                .khachHang(khachHang)
                .trangThaiDonHang(ttHoanThanh)
                .phuongThucThanhToan(pttt)
                .nhanVien(nhanVienThuNgan)
                .tongTienHang(tongTienHang)
                .tienGiamGia(tienGiamGia)
                .tienCoolcashDung(tienCoolcashDung)
                .maGiamGiaId(maGiamGiaId)
                .phiVanChuyen(phiVanChuyen)
                .phiThuHoCod(BigDecimal.ZERO)
                .tongThanhToan(tongThanhToan)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .ngayThanhToan(LocalDateTime.now())
                .tienKhachDua(tienKhachDua)
                .tienThuaTraKhach(tienThuaTraKhach)
                .tenNguoiNhan(tenNguoiNhan)
                .soDienThoaiNhan(sdtNhan)
                .diaChiGiaoHang(diaChiGiao)
                .ghiChu(req.getGhiChu() != null ? req.getGhiChu().trim() : "Bán hàng tại quầy")
                .ngayTao(LocalDateTime.now())
                .build();

        DonHang donHangSaved = donHangRepository.save(donHang);

        // 7. Insert chi_tiet_don_hang theo giá bán hiện hành của biến thể
        List<PosItemDto> dsMatHangResponse = new ArrayList<>();

        for (ChiTietHoaDonCho item : dsChiTiet) {
            BienTheSanPham bt = mapBt.getOrDefault(item.getMaBienTheId(),
                    bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElseThrow());
            SanPham sp = mapSp.get(bt.getMaSanPhamId());
            String tenSp = (sp != null) ? sp.getTenSanPham() : "Sản phẩm " + bt.getMaSku();
            // Chụp màu / size vào hóa đơn ("Tên (Màu / Size)") giống đơn online, để hóa đơn không đổi khi sửa biến thể sau này
            String tenMauSnap = bt.getMaMauSacId() != null
                    ? mauSacRepository.findById(bt.getMaMauSacId()).map(MauSac::getTenMau).orElse(null) : null;
            String tenSizeSnap = bt.getMaKichThuocId() != null
                    ? kichThuocRepository.findById(bt.getMaKichThuocId()).map(KichThuoc::getTenKichThuoc).orElse(null) : null;
            String tenSpHoaDon = (tenMauSnap != null && !tenMauSnap.isBlank() && tenSizeSnap != null && !tenSizeSnap.isBlank())
                    ? tenSp + " (" + tenMauSnap.trim() + " / " + tenSizeSnap.trim() + ")"
                    : tenSp;
            BigDecimal donGiaThuc = (bt.getGiaBan() != null) ? bt.getGiaBan() : BigDecimal.ZERO;
            BigDecimal thanhTienThuc = donGiaThuc.multiply(BigDecimal.valueOf(item.getSoLuong()));

            ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                    .maDonHangId(donHangSaved.getId())
                    .maBienTheId(bt.getId())
                    .tenSanPham(tenSpHoaDon)
                    .maSku(bt.getMaSku())
                    .donGia(donGiaThuc)
                    .giaGoc(bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO)
                    .soLuong(item.getSoLuong())
                    .thanhTien(thanhTienThuc)
                    .build();
            chiTietDonHangRepository.save(chiTiet);

            dsMatHangResponse.add(PosItemDto.builder()
                    .id(item.getId())
                    .maBienTheId(bt.getId())
                    .maSku(bt.getMaSku())
                    .maVachBarcode(bt.getMaVachBarcode())
                    .tenSanPham(tenSp)
                    .donGia(donGiaThuc)
                    .soLuong(item.getSoLuong())
                    .thanhTien(thanhTienThuc)
                    .build());
        }

        // 8. Ghi log lịch sử trạng thái đơn hàng (US22)
        try {
            LichSuTrangThaiDonHang logStatus = LichSuTrangThaiDonHang.builder()
                    .donHang(donHangSaved)
                    .trangThaiMoi(ttHoanThanh)
                    .nguoiThucHien(nhanVienThuNgan)
                    .ghiChu(laGiaoHang
                            ? "Bán tại quầy, đã thanh toán (" + pttt.getTenPhuongThuc() + "), cửa hàng giao đến: " + diaChiGiao
                            : "Bán hàng và thanh toán trực tiếp tại quầy thu ngân (" + pttt.getTenPhuongThuc() + "), khách đã nhận hàng")
                    .ngayChuyen(donHangSaved.getNgayTao())
                    .build();
            lichSuTrangThaiDonHangRepository.save(logStatus);
        } catch (Exception ex) {
            log.warn("Không thể ghi log lịch sử đơn hàng POS: {}", ex.getMessage());
        }

        // 9. Ghi log giao dịch thanh toán thành công (US20)
        try {
            String maTxn = "TXN-POS-" + System.currentTimeMillis();
            String maPt = pttt.getMaPhuongThuc() != null ? pttt.getMaPhuongThuc().toUpperCase() : "";
            String loaiCong = pttt.getLoaiCong() != null ? pttt.getLoaiCong().toUpperCase() : "";
            String maCongPos;
            if (maPt.contains("SHOPEE") || "SHOPEEPAY".equals(loaiCong)) {
                maCongPos = "POS-SHOPEEPAY-" + (System.currentTimeMillis() % 1000000L);
            } else if (maPt.contains("QR") || "VIETQR".equals(loaiCong) || maPt.contains("CHUYEN_KHOAN")) {
                maCongPos = "POS-QRPAY-" + (System.currentTimeMillis() % 1000000L);
            } else {
                maCongPos = "POS-CASH-" + (System.currentTimeMillis() % 1000000L);
            }
            GiaoDichThanhToan txn = GiaoDichThanhToan.builder()
                    .donHang(donHangSaved)
                    .phuongThucThanhToan(pttt)
                    .maGiaoDichNoiBo(maTxn)
                    .maGiaoDichCong(maCongPos)
                    .soTien(donHangSaved.getTongThanhToan())
                    .trangThai("THANH_CONG")
                    .duLieuPhanHoi("Thanh toán thành công tại quầy thu ngân qua cổng " + pttt.getTenPhuongThuc())
                    .ngayTao(donHangSaved.getNgayTao())
                    .build();
            giaoDichThanhToanRepository.save(txn);
        } catch (Exception ex) {
            log.warn("Không thể ghi giao dịch thanh toán POS: {}", ex.getMessage());
        }

        // 9.5. Ghi nhận lượt dùng voucher
        if (maGiamGiaId != null && tienGiamGia.compareTo(BigDecimal.ZERO) > 0) {
            voucherKhachHangService.ghiNhanSuDungVoucher(maGiamGiaId, khachHang != null ? khachHang.getId() : null, tienGiamGia);
        }

        // 10. Trừ điểm đã dùng & Tích lũy điểm Loyalty mới cho hội viên
        BigDecimal soDuCoolcashConLai = BigDecimal.ZERO;
        String tenHangThanhVien = "Khách lẻ";

        if (khachHang != null && khachHang.getId() != null) {
            // Trừ điểm nếu khách có áp dụng giảm giá bằng điểm Coolcash (không nuốt lỗi để rollback an toàn nếu thất bại)
            if (tienCoolcashDung.compareTo(BigDecimal.ZERO) > 0) {
                loyaltyHoiVienService.truDiemThanhToan(khachHang.getId(), donHangSaved.getId(), donHangSaved.getMaDonHang(), tienCoolcashDung);
                log.info("POS: Đã trừ {} điểm Coolcash của khách hàng #{}", tienCoolcashDung, khachHang.getId());
            }

            // Tích lũy điểm mới và tự động nâng hạng (đơn giao hàng sẽ tích khi chuyển sang Đã nhận)
            if (!laGiaoHang) {
                try {
                    HoSoHoiVien hoSoSau = loyaltyHoiVienService.xuLyTichDiemVaThangHang(donHangSaved.getId());
                    if (hoSoSau != null) {
                        soDuCoolcashConLai = (hoSoSau.getSoDuCoolcash() != null) ? hoSoSau.getSoDuCoolcash() : BigDecimal.ZERO;
                    }
                    log.info("POS: Đã tích điểm Loyalty tự động cho khách hàng #{}, số dư mới: {} đ", khachHang.getId(), soDuCoolcashConLai);
                } catch (Exception ex) {
                    log.warn("POS: Lỗi tích điểm Loyalty: {}", ex.getMessage());
                }
            }

            // Luôn lấy thông tin hạng hội viên & số dư điểm còn lại để hiển thị chính xác trên hóa đơn (kể cả đơn giao hàng)
            try {
                HoiVienResponse hoiVienInfo = loyaltyHoiVienService.layThongTinHoiVien(khachHang.getId());
                if (hoiVienInfo != null) {
                    if (hoiVienInfo.getTenHang() != null && !hoiVienInfo.getTenHang().isBlank()) {
                        tenHangThanhVien = hoiVienInfo.getTenHang();
                    }
                    if (hoiVienInfo.getSoDuCoolcash() != null) {
                        soDuCoolcashConLai = hoiVienInfo.getSoDuCoolcash();
                    }
                }
            } catch (Exception ex) {
                log.warn("POS: Không lấy được thông tin hạng hội viên cho khách hàng #{}: {}", khachHang.getId(), ex.getMessage());
            }
        }

        // 11. Xóa hóa đơn chờ đã thanh toán xong
        chiTietHoaDonChoRepository.deleteByMaHoaDonChoId(hdc.getId());
        hoaDonChoRepository.delete(hdc);

        log.info("POS: Thanh toán thành công đơn hàng tại quầy #{}, Tổng tiền: {} đ, Tiền khách đưa: {} đ, Tiền thối: {} đ",
                donHangSaved.getMaDonHang(), donHangSaved.getTongThanhToan(), donHangSaved.getTienKhachDua(), donHangSaved.getTienThuaTraKhach());

        return PosThanhToanResponse.builder()
                .success(true)
                .message("Thanh toán đơn hàng tại quầy thành công!")
                .donHangId(donHangSaved.getId())
                .maDonHang(donHangSaved.getMaDonHang())
                .loaiDonHang(donHangSaved.getLoaiDonHang())
                .tenKhachHang(donHangSaved.getTenNguoiNhan())
                .soDienThoaiKhach(donHangSaved.getSoDienThoaiNhan())
                .tenNhanVien(nhanVienThuNgan != null ? nhanVienThuNgan.getHoTen() : "Thu ngân SIMPLAIN")
                .tenPhuongThucThanhToan(pttt.getTenPhuongThuc())
                .tongTienHang(donHangSaved.getTongTienHang())
                .tienGiamGia(donHangSaved.getTienGiamGia())
                .tienCoolcashDung(donHangSaved.getTienCoolcashDung())
                .phiVanChuyen(donHangSaved.getPhiVanChuyen())
                .maVoucher(maVoucherApDung)
                .hinhThucNhanHang(laGiaoHang ? GIAO_HANG : NHAN_TAI_QUAY)
                .diaChiGiaoHang(donHangSaved.getDiaChiGiaoHang())
                .tenTrangThai(laGiaoHang ? "Giao hàng" : "Đã nhận")
                .tongThanhToan(donHangSaved.getTongThanhToan())
                .tienKhachDua(donHangSaved.getTienKhachDua())
                .tienThuaTraKhach(donHangSaved.getTienThuaTraKhach())
                .soDuCoolcashConLai(soDuCoolcashConLai)
                .tenHangThanhVien(tenHangThanhVien)
                .ngayTao(donHangSaved.getNgayTao())
                .formattedNgayTao(donHangSaved.getNgayTao().format(DATE_FORMATTER))
                .danhSachMatHang(dsMatHangResponse)
                .build();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    /** Trừ kho nguyên tử cho hàng vừa thêm vào giỏ tại quầy; hết hàng thì báo lỗi rõ ràng. */
    private void truKhoGioTaiQuay(Long bienTheId, String maSku, int soLuong) {
        int rows = bienTheSanPhamRepository.truTonKhoAtomic(bienTheId, soLuong);
        if (rows != 1) {
            Integer conLai = bienTheSanPhamRepository.findById(bienTheId).map(BienTheSanPham::getSoLuong).orElse(0);
            throw new IllegalArgumentException("Không đủ hàng! Mã SPCT [" + maSku + "] trong kho chỉ còn "
                    + (conLai != null ? conLai : 0) + " cái.");
        }
    }

    static boolean daGiuKho(HoaDonCho hdc) {
        return hdc != null && hdc.getMaHoaDon() != null && hdc.getMaHoaDon().startsWith(TIEN_TO_GIU_KHO);
    }

    /**
     * Chuyển hóa đơn chờ cũ (chưa giữ kho) sang cách mới: trừ kho cho hàng đang nằm trong giỏ rồi đổi mã sang HDQ-.
     * nghiemNgat = true (lúc thanh toán): thiếu hàng thì báo lỗi.
     * nghiemNgat = false (lúc mở/sửa giỏ): thiếu hàng thì giảm về số còn trong kho, hết hẳn thì bỏ dòng.
     */
    private HoaDonCho damBaoDaGiuKho(HoaDonCho hdc, boolean nghiemNgat) {
        if (hdc == null || daGiuKho(hdc)) {
            return hdc;
        }
        Long hdcId = hdc.getId();
        String maCu = hdc.getMaHoaDon() != null ? hdc.getMaHoaDon() : "";
        for (ChiTietHoaDonCho ct : chiTietHoaDonChoRepository.findByMaHoaDonChoIdOrderByIdAsc(hdcId)) {
            int can = ct.getSoLuong() != null ? ct.getSoLuong() : 0;
            if (ct.getMaBienTheId() == null || can <= 0) {
                chiTietHoaDonChoRepository.deleteById(ct.getId());
                continue;
            }
            if (bienTheSanPhamRepository.truTonKhoAtomic(ct.getMaBienTheId(), can) == 1) {
                continue;
            }
            BienTheSanPham bt = bienTheSanPhamRepository.findById(ct.getMaBienTheId()).orElse(null);
            int conLai = (bt != null && bt.getSoLuong() != null) ? Math.max(0, bt.getSoLuong()) : 0;
            if (nghiemNgat) {
                throw new KhongDuTonKhoException(ct.getMaBienTheId(), bt != null ? bt.getMaSku() : "", can, conLai);
            }
            if (conLai > 0 && bienTheSanPhamRepository.truTonKhoAtomic(ct.getMaBienTheId(), conLai) == 1) {
                ChiTietHoaDonCho dong = chiTietHoaDonChoRepository.findById(ct.getId()).orElseThrow();
                dong.setSoLuong(conLai);
                BigDecimal donGia = dong.getDonGia() != null ? dong.getDonGia() : BigDecimal.ZERO;
                dong.setThanhTien(donGia.multiply(BigDecimal.valueOf(conLai)));
                chiTietHoaDonChoRepository.save(dong);
            } else {
                chiTietHoaDonChoRepository.deleteById(ct.getId());
            }
        }
        String duoi = maCu.startsWith("HDC-") ? maCu.substring(4) : maCu;
        String maMoi = TIEN_TO_GIU_KHO + duoi;
        if (maMoi.length() > 50) maMoi = maMoi.substring(0, 50);
        if (hoaDonChoRepository.findByMaHoaDon(maMoi).isPresent()) {
            maMoi = TIEN_TO_GIU_KHO + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        HoaDonCho moi = hoaDonChoRepository.findById(hdcId).orElseThrow();
        moi.setMaHoaDon(maMoi);
        HoaDonCho daLuu = hoaDonChoRepository.save(moi);
        log.info("POS: Chuyển hóa đơn chờ cũ {} sang giữ kho, mã mới {}", maCu, maMoi);
        return daLuu;
    }

    /** Trả lại kho toàn bộ hàng trong một hóa đơn chờ (khi hủy/đóng hóa đơn chờ). */
    private void hoanKhoChoHoaDonCho(Long hoaDonChoId) {
        for (ChiTietHoaDonCho ct : chiTietHoaDonChoRepository.findByMaHoaDonChoIdOrderByIdAsc(hoaDonChoId)) {
            if (ct.getMaBienTheId() != null && ct.getSoLuong() != null && ct.getSoLuong() > 0) {
                bienTheSanPhamRepository.hoanTonKhoAtomic(ct.getMaBienTheId(), ct.getSoLuong());
            }
        }
    }

    private HoaDonCho taoHoaDonChoEntity(NhanVien nhanVien) {
        String maHdc;
        int attempt = 0;
        do {
            long soThuTu = (System.currentTimeMillis() + attempt) % 100000;
            String hauTo = (attempt == 0) ? "" : ("-" + attempt);
            maHdc = TIEN_TO_GIU_KHO + String.format("%05d", soThuTu) + hauTo;
            attempt++;
        } while (hoaDonChoRepository.findByMaHoaDon(maHdc).isPresent() && attempt < 20);
        if (hoaDonChoRepository.findByMaHoaDon(maHdc).isPresent()) {
            maHdc = TIEN_TO_GIU_KHO + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        }
        HoaDonCho hdc = HoaDonCho.builder()
                .maHoaDon(maHdc)
                .nhanVien(nhanVien)
                .tenKhachHang("Khách lẻ tại quầy")
                .trangThai("CHO_THANH_TOAN")
                .ngayTao(LocalDateTime.now())
                .build();
        return hoaDonChoRepository.save(hdc);
    }

    private PosHoaDonChoDto chuyenDoiSangDto(HoaDonCho hdc) {
        List<ChiTietHoaDonCho> dsChiTiet = chiTietHoaDonChoRepository.findByMaHoaDonChoIdOrderByIdAsc(hdc.getId());

        List<PosItemDto> dsItems = new ArrayList<>();
        BigDecimal tongTien = BigDecimal.ZERO;
        int tongSoLuong = 0;

        Map<Long, SanPham> mapSp = sanPhamRepository.findAll().stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));
        Map<Long, MauSac> mapMs = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKt = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));

        for (ChiTietHoaDonCho it : dsChiTiet) {
            BienTheSanPham bt = bienTheSanPhamRepository.findById(it.getMaBienTheId()).orElse(null);
            if (bt == null) continue;

            SanPham sp = mapSp.get(bt.getMaSanPhamId());
            MauSac ms = mapMs.get(bt.getMaMauSacId());
            KichThuoc kt = mapKt.get(bt.getMaKichThuocId());

            List<HinhAnh> dsAnh = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt.getId());
            String anhUrl = (!dsAnh.isEmpty()) ? dsAnh.get(0).getDuongDanAnh() : null;
            if (anhUrl == null || anhUrl.isBlank()) {
                if (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank()) {
                    anhUrl = bt.getAnhDaiDienUrl();
                } else if (sp != null && sp.getAnhDaiDienUrl() != null && !sp.getAnhDaiDienUrl().isBlank()) {
                    anhUrl = sp.getAnhDaiDienUrl();
                }
            }

            BigDecimal donGiaHienTai = (bt.getGiaBan() != null)
                    ? bt.getGiaBan()
                    : (it.getDonGia() != null ? it.getDonGia() : BigDecimal.ZERO);
            BigDecimal thanhTienHienTai = donGiaHienTai.multiply(BigDecimal.valueOf(it.getSoLuong()));

            dsItems.add(PosItemDto.builder()
                    .id(it.getId())
                    .maBienTheId(bt.getId())
                    .maSku(bt.getMaSku())
                    .maVachBarcode(bt.getMaVachBarcode())
                    .tenSanPham(sp != null ? sp.getTenSanPham() : "Sản phẩm")
                    .tenMauSac(ms != null ? ms.getTenMau() : "")
                    .maMauHex(ms != null ? ms.getMaMau() : "#000000")
                    .tenKichThuoc(kt != null ? kt.getMaKichThuoc() : "")
                    .donGia(donGiaHienTai)
                    .soLuong(it.getSoLuong())
                    .tonKhoHienTai(bt.getSoLuong())
                    .thanhTien(thanhTienHienTai)
                    .anhDaiDienUrl(anhUrl)
                    .build());

            tongTien = tongTien.add(thanhTienHienTai);
            tongSoLuong += it.getSoLuong();
        }

        return PosHoaDonChoDto.builder()
                .id(hdc.getId())
                .maHoaDon(hdc.getMaHoaDon())
                .maKhachHangId(hdc.getKhachHang() != null ? hdc.getKhachHang().getId() : null)
                .tenKhachHang(hdc.getTenKhachHang())
                .soDienThoaiKhach(hdc.getSoDienThoaiKhach())
                .maNhanVienId(hdc.getNhanVien() != null ? hdc.getNhanVien().getId() : null)
                .tenNhanVien(hdc.getNhanVien() != null ? hdc.getNhanVien().getHoTen() : "Thu ngân")
                .ghiChu(hdc.getGhiChu())
                .trangThai(hdc.getTrangThai())
                .ngayTao(hdc.getNgayTao())
                .tongTienHang(tongTien)
                .tongSoLuong(tongSoLuong)
                .danhSachMatHang(dsItems)
                .build();
    }

    private List<PosItemDto> mapSangPosItemDtoList(List<BienTheSanPham> dsBienThe,
                                                   Map<Long, SanPham> mapSp,
                                                   Map<Long, MauSac> mapMs,
                                                   Map<Long, KichThuoc> mapKt) {
        if (dsBienThe == null || dsBienThe.isEmpty()) {
            return Collections.emptyList();
        }

        // Nạp ảnh đại diện của biến thể và sản phẩm trong 1 truy vấn duy nhất (tránh N+1 khi trả về toàn bộ kho)
        List<HinhAnh> tatCaAnh = hinhAnhRepository.findAll();
        tatCaAnh.sort((a, b) -> {
            int ddCmp = Boolean.compare(Boolean.TRUE.equals(b.getLaAnhDaiDien()), Boolean.TRUE.equals(a.getLaAnhDaiDien()));
            if (ddCmp != 0) return ddCmp;
            int ttA = a.getThuTu() != null ? a.getThuTu() : Integer.MAX_VALUE;
            int ttB = b.getThuTu() != null ? b.getThuTu() : Integer.MAX_VALUE;
            int ttCmp = Integer.compare(ttA, ttB);
            if (ttCmp != 0) return ttCmp;
            return Long.compare(a.getId() != null ? a.getId() : 0L, b.getId() != null ? b.getId() : 0L);
        });

        Map<Long, String> mapAnhTheoBienThe = new HashMap<>();
        Map<Long, String> mapAnhTheoSanPham = new HashMap<>();
        for (HinhAnh ha : tatCaAnh) {
            if (ha.getDuongDanAnh() == null || ha.getDuongDanAnh().isBlank()) continue;
            if (ha.getMaBienTheId() != null) {
                mapAnhTheoBienThe.putIfAbsent(ha.getMaBienTheId(), ha.getDuongDanAnh());
            }
            if (ha.getMaSanPhamId() != null) {
                mapAnhTheoSanPham.putIfAbsent(ha.getMaSanPhamId(), ha.getDuongDanAnh());
            }
        }

        Map<Long, String> mapTenDanhMuc = danhMucRepository.findAll().stream()
                .filter(dm -> dm.getId() != null)
                .collect(Collectors.toMap(DanhMuc::getId, dm -> dm.getTenDanhMuc() != null ? dm.getTenDanhMuc() : "", (a, b) -> a));

        List<PosItemDto> result = new ArrayList<>(dsBienThe.size());
        for (BienTheSanPham bt : dsBienThe) {
            SanPham sp = mapSp.get(bt.getMaSanPhamId());
            MauSac ms = mapMs.get(bt.getMaMauSacId());
            KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
            String tenDm = (sp != null && sp.getMaDanhMucId() != null)
                    ? mapTenDanhMuc.getOrDefault(sp.getMaDanhMucId(), "")
                    : "";

            String anhUrl = mapAnhTheoBienThe.get(bt.getId());
            if (anhUrl == null || anhUrl.isBlank()) {
                if (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank()) {
                    anhUrl = bt.getAnhDaiDienUrl();
                } else if (bt.getMaSanPhamId() != null && mapAnhTheoSanPham.containsKey(bt.getMaSanPhamId())) {
                    anhUrl = mapAnhTheoSanPham.get(bt.getMaSanPhamId());
                } else if (sp != null && sp.getAnhDaiDienUrl() != null && !sp.getAnhDaiDienUrl().isBlank()) {
                    anhUrl = sp.getAnhDaiDienUrl();
                }
            }

            result.add(PosItemDto.builder()
                    .maBienTheId(bt.getId())
                    .maSanPhamId(bt.getMaSanPhamId())
                    .maSanPham(sp != null ? sp.getMaSanPham() : "")
                    .tenDanhMuc(tenDm)
                    .maMauSacId(bt.getMaMauSacId())
                    .maKichThuocId(bt.getMaKichThuocId())
                    .maSku(bt.getMaSku())
                    .maVachBarcode(bt.getMaVachBarcode())
                    .tenSanPham(sp != null ? sp.getTenSanPham() : "Sản phẩm")
                    .tenMauSac(ms != null ? ms.getTenMau() : "")
                    .maMauHex(ms != null ? ms.getMaMau() : "#000000")
                    .tenKichThuoc(kt != null ? kt.getMaKichThuoc() : "")
                    .donGia(bt.getGiaBan())
                    .tonKhoHienTai(bt.getSoLuong())
                    .anhDaiDienUrl(anhUrl)
                    .build());
        }
        return result;
    }
}
