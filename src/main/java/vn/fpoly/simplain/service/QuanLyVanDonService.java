package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.LichSuTrangThaiDonHangResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dịch vụ Quản lý Trạng thái Vận đơn & Ghi log Lịch sử thay đổi (US22 - Mod 5 - Hưng).
 * - Tiêu chí 1: Cập nhật trạng thái đơn hàng (Chờ duyệt, Đang xử lý, Đang giao, Hoàn thành, Đã hủy) & Mã vận đơn.
 * - Tiêu chí 2: Ghi log [lich_su_trang_thai_don_hang] kèm thông tin người thao tác, thời gian, lý do.
 * - Nghiệp vụ tích hợp: Tích điểm Loyalty khi Hoàn thành (US16), Hoàn trả tồn kho khi Hủy đơn (US21).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuanLyVanDonService {

    public static final long THOI_HAN_THANH_TOAN_TRUOC_PHUT = 5L;
    public static final int SO_LAN_QUA_HAN_KHOA_TAI_KHOAN = 2;
    public static final String GHI_CHU_TU_DONG_HUY_QUA_HAN =
            "Hệ thống tự động hủy đơn do quá " + THOI_HAN_THANH_TOAN_TRUOC_PHUT + " phút chưa thanh toán trực tuyến.";

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final DonHangRepository donHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final NhanVienRepository nhanVienRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final YeuCauDoiTraRepository yeuCauDoiTraRepository;
    private final VoucherKhachHangService voucherKhachHangService;
    private final ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    private final FlashSaleService flashSaleService;
    private final GiaoDichThanhToanRepository giaoDichThanhToanRepository;
    private final HoanKhuyenMaiService hoanKhuyenMaiService;
    private final KhachHangRepository khachHangRepository;

    /**
     * Cập nhật trạng thái đơn hàng và mã vận đơn (US22 - Tiêu chí 1 & 2).
     *
     * @param donHangId ID của đơn hàng cần cập nhật
     * @param req Dữ liệu cập nhật (mã trạng thái, mã vận đơn, ghi chú)
     * @param nguoiThucHien Nhân viên thực hiện thao tác (nếu có)
     * @return Đơn hàng sau khi đã cập nhật
     */
    @Transactional(rollbackFor = Exception.class)
    public DonHang capNhatTrangThaiVanDon(Long donHangId, CapNhatTrangThaiVanDonRequest req, NhanVien nguoiThucHien) {
        if (donHangId == null) {
            throw new IllegalArgumentException("ID đơn hàng không được để trống!");
        }
        if (req == null || req.getMaTrangThai() == null || req.getMaTrangThai().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn trạng thái mới cho đơn hàng!");
        }
        // Hủy / Giao thất bại bắt buộc có lý do (ghi vào lịch sử đơn để đối soát)
        if (laHuyHoacGiaoThatBai(req.getMaTrangThai()) && (req.getGhiChu() == null || req.getGhiChu().isBlank())) {
            throw new IllegalArgumentException("Vui lòng chọn hoặc nhập lý do " + ("GIAO_THAT_BAI".equalsIgnoreCase(req.getMaTrangThai().trim())
                    ? "giao thất bại!" : "hủy đơn!"));
        }

        DonHang donHang = donHangRepository.findById(donHangId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + donHangId));
        // Khóa dòng đơn hàng: 2 thao tác đổi trạng thái song song không cùng hoàn kho / trừ tiền 2 lần
        if (entityManager != null && entityManager.contains(donHang)) {
            entityManager.flush(); // ghi các thay đổi đang chờ trước, refresh không được làm mất chúng
            entityManager.refresh(donHang, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }

        String maTrangThaiMoi = req.getMaTrangThai().trim();
        TrangThaiDonHang ttMoi = trangThaiDonHangRepository.findByMaTrangThai(maTrangThaiMoi)
                .orElseThrow(() -> new IllegalArgumentException("Mã trạng thái [" + maTrangThaiMoi + "] không hợp lệ!"));

        String oldMaTrangThai = (donHang.getTrangThaiDonHang() != null)
                ? donHang.getTrangThaiDonHang().getMaTrangThai()
                : "";
        String oldTenTrangThai = (donHang.getTrangThaiDonHang() != null)
                ? donHang.getTrangThaiDonHang().getTenTrangThai()
                : "Chưa rõ";

        // 1. Chặn thay đổi trạng thái khi đơn hàng đang trong tiến trình Đổi/Trả hoặc đã kết thúc Đổi/Trả
        boolean dangCoRma = yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(
                donHangId, List.of("CHO_XU_LY", "DA_TIEP_NHAN", "DANG_XU_LY", "DANG_GIAO_MOI"));
        if (dangCoRma || "DANG_DOI_TRA".equalsIgnoreCase(oldMaTrangThai)) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang()
                    + " đang trong tiến trình Đổi / Trả (RMA). Trạng thái đơn hàng được bảo vệ nghiêm ngặt và chỉ được cập nhật tự động thông qua màn hình Xét duyệt Đổi/Trả (US25)!");
        }
        if ("DA_TRA_HANG".equalsIgnoreCase(oldMaTrangThai)) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang()
                    + " đã hoàn tất quy trình Trả hàng & Hoàn tiền. Trạng thái kết thúc, không thể thay đổi!");
        }
        if ("DA_DOI_HANG".equalsIgnoreCase(oldMaTrangThai)) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang()
                    + " đã hoàn tất quy trình Đổi hàng mới. Trạng thái kết thúc, không được phép thay đổi!");
        }

        // Chặn chọn thủ công các trạng thái Đổi/Trả từ dropdown cập nhật vận đơn thông thường
        if ("DANG_DOI_TRA".equalsIgnoreCase(maTrangThaiMoi)
                || "DA_TRA_HANG".equalsIgnoreCase(maTrangThaiMoi)
                || "DA_DOI_HANG".equalsIgnoreCase(maTrangThaiMoi)) {
            throw new IllegalStateException("Trạng thái [" + ttMoi.getTenTrangThai()
                    + "] là trạng thái nghiệp vụ Đổi/Trả (RMA). Chỉ được hệ thống cập nhật tự động khi khách gửi yêu cầu hoặc CSKH xét duyệt!");
        }

        // 2. Validate quy trình chuyển đổi trạng thái (đơn tại quầy chỉ có Giao hàng -> Đã nhận;
        //    đơn online trả trước phải được xác nhận thanh toán rồi mới được xác nhận đơn)
        kiemTraChuyenDoiTrangThaiHopLe(donHang, oldMaTrangThai, maTrangThaiMoi);

        // 2.1. Đơn COD chưa trừ kho lúc đặt -> chỉ trừ kho nguyên tử khi chuyển từ CHO_XAC_NHAN sang DANG_XU_LY.
        //      Đơn trả trước đã giữ kho lúc đặt nên không trừ lần 2.
        if ("CHO_XAC_NHAN".equalsIgnoreCase(oldMaTrangThai)
                && "DANG_XU_LY".equalsIgnoreCase(maTrangThaiMoi)
                && !laDonThanhToanTruoc(donHang)) {
            List<ChiTietDonHang> itemsCanTru = chiTietDonHangRepository.findByMaDonHangId(donHang.getId());
            // Kiểm tra trước toàn bộ dòng để nếu dòng sau thiếu hàng thì không trừ dở dang dòng đầu
            for (ChiTietDonHang item : itemsCanTru) {
                if (item.getMaBienTheId() == null || item.getSoLuong() == null || item.getSoLuong() <= 0) {
                    continue;
                }
                BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId())
                        .orElseThrow(() -> new IllegalArgumentException("Biến thể sản phẩm ID " + item.getMaBienTheId() + " không tồn tại!"));
                if (Boolean.FALSE.equals(bt.getKichHoat())) {
                    throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] hiện đang tạm ngừng kinh doanh!");
                }
                int tonHienCo = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                if (tonHienCo < item.getSoLuong()) {
                    throw new vn.fpoly.simplain.exception.KhongDuTonKhoException(
                            bt.getId(), bt.getMaSku(), item.getSoLuong(), tonHienCo);
                }
            }
            for (ChiTietDonHang item : itemsCanTru) {
                if (item.getMaBienTheId() == null || item.getSoLuong() == null || item.getSoLuong() <= 0) {
                    continue;
                }
                int rowsUpdated = bienTheSanPhamRepository.truTonKhoAtomic(item.getMaBienTheId(), item.getSoLuong());
                if (rowsUpdated != 1) {
                    BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElse(null);
                    if (bt == null) {
                        throw new IllegalArgumentException("Biến thể sản phẩm ID " + item.getMaBienTheId() + " không tồn tại!");
                    }
                    if (Boolean.FALSE.equals(bt.getKichHoat())) {
                        throw new IllegalArgumentException("Mã SPCT [" + bt.getMaSku() + "] hiện đang tạm ngừng kinh doanh!");
                    }
                    throw new vn.fpoly.simplain.exception.KhongDuTonKhoException(
                            bt.getId(), bt.getMaSku(), item.getSoLuong(), bt.getSoLuong() != null ? bt.getSoLuong() : 0);
                }
            }
            // truTonKhoAtomic dùng clearAutomatically=true nên nạp lại entity trước khi gán trạng thái mới
            if (!itemsCanTru.isEmpty()) {
                donHang = donHangRepository.findById(donHangId)
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + donHangId));
                ttMoi = trangThaiDonHangRepository.findByMaTrangThai(maTrangThaiMoi)
                        .orElseThrow(() -> new IllegalArgumentException("Mã trạng thái [" + maTrangThaiMoi + "] không hợp lệ!"));
            }
        }

        // 2. Cập nhật Mã Vận Đơn (nếu có truyền vào, không bắt buộc, không tự sinh mã bên thứ 3)
        if (req.getMaVanDon() != null && !req.getMaVanDon().isBlank()) {
            donHang.setMaVanDon(req.getMaVanDon().trim());
        }
        if (req.getDonViVanChuyen() != null && !req.getDonViVanChuyen().isBlank()) {
            donHang.setDonViVanChuyen(req.getDonViVanChuyen().trim());
        }

        // 3. Cập nhật Trạng thái đơn hàng
        donHang.setTrangThaiDonHang(ttMoi);

        // 3.1. Giao thành công / khách đã nhận: tiền đã thu đủ (COD thu khi giao, POS thu tại quầy)
        if ("HOAN_THANH".equalsIgnoreCase(maTrangThaiMoi) && !donHang.isDaThanhToan()) {
            donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
            donHang.setNgayThanhToan(LocalDateTime.now());
        }

        // 4. Nghiệp vụ chuyển tiếp:
        // A. Chuyển sang HOÀN THÀNH -> Tích lũy điểm Loyalty Coolcash (US16)
        if ("HOAN_THANH".equalsIgnoreCase(maTrangThaiMoi) && !"HOAN_THANH".equalsIgnoreCase(oldMaTrangThai)) {
            try {
                loyaltyHoiVienService.xuLyTichDiemVaThangHang(donHang.getId());
                log.info("US22 -> US16: Đã tích điểm Loyalty thành công cho đơn #{}", donHang.getMaDonHang());
            } catch (Exception ex) {
                log.warn("US22: Lỗi tích điểm Loyalty cho đơn #{}: {}", donHang.getMaDonHang(), ex.getMessage());
            }
        }

        // B. XỬ LÝ HÀNG THẤT LẠC / MẤT TRÊN ĐƯỜNG GIAO (CHỌN TỪNG SẢN PHẨM HOẶC TOÀN ĐƠN)
        List<ChiTietDonHang> allItems = chiTietDonHangRepository.findByMaDonHangId(donHang.getId());
        // Đơn cũ chưa lưu số đã chuyển. Chốt phần đã hoàn trước khi báo mất thêm hay hủy nốt.
        if ("DA_HOAN_TIEN".equals(donHang.getTrangThaiHoanTien()) && donHang.getTienDaHoanVanDon() == null) {
            donHang.setTienDaHoanVanDon(tinhSoTienCanHoan(donHang, allItems, oldMaTrangThai));
        }
        List<Long> matIdsRaw = req.getChiTietBiMatIds() != null ? req.getChiTietBiMatIds() : Collections.emptyList();

        // Nghiệp vụ Combo đóng gói chung: Nếu có bất kỳ sản phẩm nào trong combo bị mất,
        // toàn bộ các sản phẩm thành phần trong cùng gói combo đó phải được đóng gói chung và tính mất cả gói!
        Set<String> tokensComboBiMat = new HashSet<>();
        Set<Long> comboIdsBiMat = new HashSet<>();
        for (ChiTietDonHang item : allItems) {
            if (matIdsRaw.contains(item.getId())) {
                if (item.getNhomComboToken() != null && !item.getNhomComboToken().isBlank()) {
                    tokensComboBiMat.add(item.getNhomComboToken().trim());
                } else if (item.getMaComboId() != null) {
                    comboIdsBiMat.add(item.getMaComboId());
                }
            }
        }

        Set<Long> matIds = new HashSet<>(matIdsRaw);
        for (ChiTietDonHang item : allItems) {
            if ((item.getNhomComboToken() != null && !item.getNhomComboToken().isBlank() && tokensComboBiMat.contains(item.getNhomComboToken().trim()))
                    || (item.getMaComboId() != null && comboIdsBiMat.contains(item.getMaComboId()))) {
                matIds.add(item.getId());
            }
        }

        boolean coChonMatTheoItem = !matIds.isEmpty();
        boolean laHangBiThatLac = !"HOAN_THANH".equalsIgnoreCase(maTrangThaiMoi)
                && !"DA_HUY".equalsIgnoreCase(maTrangThaiMoi)
                && !"GIAO_THAT_BAI".equalsIgnoreCase(maTrangThaiMoi)
                && (Boolean.TRUE.equals(req.getHangBiThatLac()) ||
                    "HANG_THAT_LAC".equalsIgnoreCase(maTrangThaiMoi) ||
                    "THAT_LAC_MOT_PHAN".equalsIgnoreCase(maTrangThaiMoi) ||
                    coChonMatTheoItem);

        // Chặn vượt rào máy trạng thái: Đơn hàng ở CHO_XAC_NHAN chưa xác nhận/chưa xuất kho không thể báo thất lạc khi giao
        if (laHangBiThatLac && "CHO_XAC_NHAN".equalsIgnoreCase(oldMaTrangThai)) {
            throw new IllegalStateException("Đơn hàng đang ở trạng thái [Chờ xác nhận], chưa xuất kho nên không thể chuyển sang trạng thái thất lạc!");
        }

        List<ChiTietDonHang> danhSachBiMat = new ArrayList<>();
        List<ChiTietDonHang> danhSachConLai = new ArrayList<>();
        BigDecimal tienMatHang = BigDecimal.ZERO;
        // Số tiền thực hoàn / thực trừ khỏi số khách phải trả (đã tính voucher, CoolCash), dùng cho ghi chú và lịch sử
        BigDecimal soTienHoan = BigDecimal.ZERO;

        // Các món mất trong LẦN cập nhật này (món đã báo mất ở lần trước không trừ tiền thêm lần nữa)
        List<ChiTietDonHang> danhSachMatLanNay = new ArrayList<>();
        boolean daKetThucTruocDo = "DA_HUY".equalsIgnoreCase(oldMaTrangThai)
                || "GIAO_THAT_BAI".equalsIgnoreCase(oldMaTrangThai)
                || "HANG_THAT_LAC".equalsIgnoreCase(oldMaTrangThai)
                || "DA_TRA_HANG".equalsIgnoreCase(oldMaTrangThai);

        if (laHangBiThatLac) {
            if (!allItems.stream().map(ChiTietDonHang::getId).toList().containsAll(matIds)) {
                throw new IllegalArgumentException("Dòng hàng báo mất không thuộc đơn hàng.");
            }
            for (ChiTietDonHang item : allItems) {
                if (!"MAT_HANG".equalsIgnoreCase(item.getTrangThaiItem())
                        && (!coChonMatTheoItem || matIds.contains(item.getId()))) {
                    danhSachMatLanNay.add(item);
                }
                boolean daMatTuTruoc = "MAT_HANG".equalsIgnoreCase(item.getTrangThaiItem());
                if (coChonMatTheoItem) {
                    if (matIds.contains(item.getId()) || daMatTuTruoc) {
                        if (!daMatTuTruoc) {
                            item.setTrangThaiItem("MAT_HANG");
                            item.setNgayBaoMat(LocalDateTime.now());
                            boolean laCombo = (item.getNhomComboToken() != null && !item.getNhomComboToken().isBlank()) || item.getMaComboId() != null;
                            item.setGhiChuItem(laCombo ? "Đóng gói chung theo gói Combo - Mất toàn bộ combo" : "Bị mất/thất lạc trên đường giao");
                        }
                        danhSachBiMat.add(item);
                    } else {
                        // Sản phẩm còn lại giữ nguyên!
                        if (item.getTrangThaiItem() == null) {
                            item.setTrangThaiItem("BINH_THUONG");
                        }
                        danhSachConLai.add(item);
                    }
                } else {
                    // Không chọn cụ thể -> Mặc định toàn bộ sản phẩm trong đơn bị mất
                    if (!daMatTuTruoc) {
                        item.setTrangThaiItem("MAT_HANG");
                        item.setNgayBaoMat(LocalDateTime.now());
                        item.setGhiChuItem("Toàn bộ kiện hàng bị mất trên đường giao");
                    }
                    danhSachBiMat.add(item);
                }
                chiTietDonHangRepository.save(item);
            }

            // Tính toán lại tiền hàng & tổng thanh toán một cách xác định (idempotent) từ toàn bộ allItems -> không bị trừ lặp nếu cập nhật nhiều lần!
            BigDecimal tongTienTatCaItems = allItems.stream()
                    .map(i -> i.getThanhTien() != null ? i.getThanhTien() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            tienMatHang = danhSachBiMat.stream()
                    .map(i -> i.getThanhTien() != null ? i.getThanhTien() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // Các khoản cố định của hóa đơn (phí vận chuyển đã gồm phí thu hộ COD nếu có)
            BigDecimal phiShip = (donHang.getPhiVanChuyen() != null) ? donHang.getPhiVanChuyen() : BigDecimal.ZERO;
            BigDecimal giamGia = (donHang.getTienGiamGia() != null) ? donHang.getTienGiamGia() : BigDecimal.ZERO;
            BigDecimal coolcash = (donHang.getTienCoolcashDung() != null) ? donHang.getTienCoolcashDung() : BigDecimal.ZERO;
            // Tổng khách phải trả ban đầu, tính lại từ toàn bộ dòng hóa đơn (idempotent, không phụ thuộc lần cập nhật trước)
            BigDecimal tongThanhToanGoc = tongTienTatCaItems.add(phiShip).subtract(giamGia).subtract(coolcash).max(BigDecimal.ZERO);

            if (allItems.isEmpty()) {
                // Hóa đơn cũ chỉ có tổng, thiếu chi tiết để phân bổ mất một phần.
                if (!"HANG_THAT_LAC".equalsIgnoreCase(maTrangThaiMoi)) {
                    throw new IllegalArgumentException("Không có dòng hàng để đối soát thất lạc một phần.");
                }
                soTienHoan = tinhSoTienCanHoan(donHang, allItems, maTrangThaiMoi);
            } else if (danhSachBiMat.size() >= allItems.size()) {
                // Toàn bộ sản phẩm đều mất -> Đơn hàng chuyển sang HANG_THAT_LAC
                TrangThaiDonHang ttMat = trangThaiDonHangRepository.findByMaTrangThai("HANG_THAT_LAC").orElse(ttMoi);
                donHang.setTrangThaiDonHang(ttMat);
                ttMoi = ttMat;

                // Mất toàn bộ: GIỮ NGUYÊN hóa đơn gốc (không ghi đè về 0 để còn dấu số khách đã trả).
                // Nếu trước đó đã thất lạc một phần (tổng bị trừ), khôi phục lại đúng hóa đơn gốc tính từ các dòng.
                // Đơn HANG_THAT_LAC không được tính doanh thu (doanh thu chỉ lấy HOAN_THANH / DA_DOI_HANG).
                donHang.setTongTienHang(tongTienTatCaItems);
                donHang.setTongThanhToan(tongThanhToanGoc);
                soTienHoan = tinhSoTienCanHoan(donHang, allItems, "HANG_THAT_LAC");

                if (!daKetThucTruocDo) {
                    Long khIdMat = (donHang.getKhachHang() != null) ? donHang.getKhachHang().getId() : null;
                    // Hoàn điểm Coolcash đã dùng cho khách hàng nếu đơn mất toàn bộ hàng
                    if (khIdMat != null && donHang.getTienCoolcashDung() != null
                            && donHang.getTienCoolcashDung().compareTo(BigDecimal.ZERO) > 0) {
                        loyaltyHoiVienService.hoanDiemKhiHuyDon(
                                khIdMat, donHang.getId(), donHang.getMaDonHang(), donHang.getTienCoolcashDung());
                    }
                    // Hoàn lại lượt sử dụng Voucher, ví voucher & suất Flash Sale khi đơn thất lạc toàn bộ
                    if (hoanKhuyenMaiService != null) {
                        hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(donHang, allItems);
                    } else if (donHang.getMaGiamGiaId() != null && voucherKhachHangService != null) {
                        voucherKhachHangService.hoanLuotSuDungVoucherKhiHuyDon(
                                donHang.getMaGiamGiaId(), khIdMat, donHang.getTienGiamGia());
                    }
                }
            } else if (!danhSachBiMat.isEmpty()) {
                // Chỉ một số sản phẩm bị mất -> Đơn hàng chuyển sang THAT_LAC_MOT_PHAN (các món còn lại giữ nguyên)
                TrangThaiDonHang ttMatMotPhan = trangThaiDonHangRepository.findByMaTrangThai("THAT_LAC_MOT_PHAN").orElse(ttMoi);
                donHang.setTrangThaiDonHang(ttMatMotPhan);
                ttMoi = ttMatMotPhan;

                // Tính lại từ tổng gốc trừ tổng các món bị mất (không cộng dồn trừ 2 lần!)
                BigDecimal tienHangConLai = tongTienTatCaItems.subtract(tienMatHang).max(BigDecimal.ZERO);
                BigDecimal thanhToanMoi = tienHangConLai.add(phiShip).subtract(giamGia).subtract(coolcash).max(BigDecimal.ZERO);

                donHang.setTongTienHang(tienHangConLai);
                donHang.setTongThanhToan(thanhToanMoi);
                // Số hoàn = phần chênh của tổng thanh toán, luôn <= số khách đã trả
                soTienHoan = tinhSoTienCanHoan(donHang, allItems, "THAT_LAC_MOT_PHAN");
            }

            // TỒN KHO CỦA CÁC SẢN PHẨM BỊ MẤT: TUYỆT ĐỐI KHÔNG ĐƯỢC CỘNG LẠI!
            log.warn("US22: Đơn hàng #{} có {}/{} sản phẩm bị mất trên đường giao. TỒN KHO CÁC MÓN MẤT KHÔNG ĐƯỢC CỘNG LẠI! Tổng giá trị hàng mất: {} đ.",
                    donHang.getMaDonHang(), danhSachBiMat.size(), allItems.size(), tienMatHang);

            if (donHang.isDaThanhToan()) {
                soTienHoan = capNhatKhoanChoHoan(donHang, soTienHoan,
                        danhSachBiMat.size() == allItems.size() ? "Thất lạc toàn bộ" : "Thất lạc một phần");
            }
        } else if (("DA_HUY".equalsIgnoreCase(maTrangThaiMoi) || "GIAO_THAT_BAI".equalsIgnoreCase(maTrangThaiMoi))
                && !daKetThucTruocDo) {
            // Hủy đơn thông thường (khách hủy, hết hàng) hoặc giao thất bại (hàng hoàn về kho):
            // Hoàn kho cho TẤT CẢ sản phẩm BINH_THUONG (gồm sản phẩm lẻ & toàn bộ thành phần gói Combo, không hoàn cho sản phẩm MAT_HANG)
            boolean huyDoThatLac = Boolean.TRUE.equals(req.getHangBiThatLac());
            // Admin bỏ tích "Hoàn hàng về kho" (hàng hỏng / rách / không bán lại được): không cộng tồn kho,
            // các bước hoàn CoolCash, voucher, suất Flash Sale, hủy giao dịch chờ, hoàn tiền bên dưới vẫn chạy như thường.
            // Đơn COD hủy khi đang ở CHO_XAC_NHAN chưa từng trừ kho nên tuyệt đối không hoàn kho.
            boolean daTruKho = !("CHO_XAC_NHAN".equalsIgnoreCase(oldMaTrangThai) && !laDonThanhToanTruoc(donHang));
            boolean hoanKho = !Boolean.FALSE.equals(req.getHoanKho()) && daTruKho;
            for (ChiTietDonHang item : allItems) {
                if (hoanKho && !huyDoThatLac && !"MAT_HANG".equalsIgnoreCase(item.getTrangThaiItem()) &&
                        item.getMaBienTheId() != null && item.getSoLuong() != null && item.getSoLuong() > 0) {
                    bienTheSanPhamRepository.hoanTonKhoAtomic(item.getMaBienTheId(), item.getSoLuong());
                    log.info("US22 -> US21: Đã hoàn trả {} sản phẩm Mã SPCT: {} vào kho do hủy/giao thất bại đơn #{}",
                            item.getSoLuong(), item.getMaSku(), donHang.getMaDonHang());
                }
            }
            // Hoàn CoolCash khách đã dùng khi hủy hoặc giao thất bại (hàm hoàn điểm tự chặn hoàn trùng cho cùng 1 đơn)
            if (donHang.getKhachHang() != null
                    && donHang.getTienCoolcashDung() != null && donHang.getTienCoolcashDung().compareTo(BigDecimal.ZERO) > 0) {
                loyaltyHoiVienService.hoanDiemKhiHuyDon(donHang.getKhachHang().getId(), donHang.getId(),
                        donHang.getMaDonHang(), donHang.getTienCoolcashDung());
            }

            if (donHang.isDaThanhToan()) {
                capNhatKhoanChoHoan(donHang, tinhSoTienCanHoan(donHang, allItems, maTrangThaiMoi),
                        "GIAO_THAT_BAI".equalsIgnoreCase(maTrangThaiMoi) ? "Giao hàng thất bại" : "Đơn hàng bị hủy");
            }

            // Đồng bộ hủy các giao dịch thanh toán đang chờ (CHO) khi hủy hoặc giao thất bại mà khách chưa thanh toán
            if (!donHang.isDaThanhToan() && giaoDichThanhToanRepository != null) {
                List<GiaoDichThanhToan> dsGiaoDich = giaoDichThanhToanRepository.findByDonHangIdOrderByIdDesc(donHang.getId());
                for (GiaoDichThanhToan gd : dsGiaoDich) {
                    if (GiaoDichThanhToanService.TRANG_THAI_CHO.equalsIgnoreCase(gd.getTrangThai())) {
                        gd.setTrangThai(GiaoDichThanhToanService.TRANG_THAI_DA_HUY);
                        giaoDichThanhToanRepository.save(gd);
                    }
                }
            }
            // Hoàn lượt Voucher và suất Flash Sale khi hủy hoặc giao thất bại (US5.02 - Tiêu chí 3)
            if (hoanKhuyenMaiService != null) {
                hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(donHang, allItems);
            }
        }

        donHang.setNgayCapNhat(LocalDateTime.now());
        DonHang donHangSaved = donHangRepository.saveAndFlush(donHang);

        // 5. Tiêu chí 2: Ghi log [lich_su_trang_thai_don_hang]
        NhanVien actor = nguoiThucHien;
        if (actor == null && req.getNguoiThucHienId() != null) {
            actor = nhanVienRepository.findById(req.getNguoiThucHienId()).orElse(null);
        }

        StringBuilder ghiChuBuilder = new StringBuilder();
        if (laHangBiThatLac) {
            String maBienBan = "KN-THAT-LAC-" + donHangSaved.getMaDonHang();
            if (!danhSachBiMat.isEmpty() && danhSachBiMat.size() < allItems.size()) {
                String tenCacMonMat = danhSachBiMat.stream()
                        .map(i -> DonHangService.lamSachTenSanPhamChoKhach(i.getTenSanPham()) + (i.getSoLuong() != null && i.getSoLuong() > 1 ? " (x" + i.getSoLuong() + ")" : ""))
                        .collect(Collectors.joining(", "));
                String tenCacMonGiu = danhSachConLai.stream()
                        .map(i -> DonHangService.lamSachTenSanPhamChoKhach(i.getTenSanPham()) + (i.getSoLuong() != null && i.getSoLuong() > 1 ? " (x" + i.getSoLuong() + ")" : ""))
                        .collect(Collectors.joining(", "));

                ghiChuBuilder.append("[THẤT LẠC MỘT PHẦN] Đã trừ ")
                        .append(soTienHoan.stripTrailingZeros().toPlainString())
                        .append(" đ khỏi số khách phải trả (đã tính voucher, CoolCash). Đơn hàng có ")
                        .append(danhSachBiMat.size()).append("/").append(allItems.size()).append(" sản phẩm bị mất");
                if (!tokensComboBiMat.isEmpty() || !comboIdsBiMat.isEmpty()) {
                    ghiChuBuilder.append(" (Bao gồm ").append(tokensComboBiMat.size() + comboIdsBiMat.size())
                            .append(" gói Combo đóng gói chung bị mất trọn bộ)");
                }
                ghiChuBuilder.append(": [")
                        .append(tenCacMonMat).append("]. ")
                        .append("Các sản phẩm còn lại GIỮ NGUYÊN: [").append(tenCacMonGiu).append("]. ")
                        .append("Tồn kho sản phẩm bị mất TUYỆT ĐỐI KHÔNG CỘNG LẠI.");
            } else {
                ghiChuBuilder.append("[HÀNG THẤT LẠC / MẤT KHI GIAO] ")
                        .append("Kiện hàng bị mất toàn bộ. Hóa đơn gốc giữ nguyên, khách không phải trả; ")
                        .append(donHangSaved.isDaThanhToan()
                                ? "số tiền hoàn cho khách: " + soTienHoan.stripTrailingZeros().toPlainString() + " đ. "
                                : "đơn chưa thanh toán nên không phát sinh hoàn tiền. ")
                        .append("Ghi nhận biên bản thất thoát kho, TỒN KHO KHÔNG ĐƯỢC CỘNG LẠI.");
            }
            if (req.getGhiChu() != null && !req.getGhiChu().isBlank()) {
                ghiChuBuilder.append(" | Ghi chú thêm: ").append(req.getGhiChu().trim());
            }
        } else if (req.getGhiChu() != null && !req.getGhiChu().isBlank()) {
            ghiChuBuilder.append(req.getGhiChu().trim());
            if (laHuyHoacGiaoThatBai(maTrangThaiMoi) && !daKetThucTruocDo) {
                ghiChuBuilder.append(Boolean.FALSE.equals(req.getHoanKho())
                        ? " [Không hoàn kho - hàng hỏng/không đạt]"
                        : " [Đã hoàn kho]");
            }
        } else {
            if ("THAT_LAC_MOT_PHAN".equalsIgnoreCase(oldMaTrangThai) && "HOAN_THANH".equalsIgnoreCase(maTrangThaiMoi)) {
                ghiChuBuilder.append("Đã giao hàng thành công các sản phẩm còn lại cho khách hàng. Đơn hàng hoàn thành.");
            } else {
                ghiChuBuilder.append("Cập nhật trạng thái từ [")
                        .append(oldTenTrangThai)
                        .append("] sang [")
                        .append(ttMoi.getTenTrangThai())
                        .append("]");
            }
        }

        LichSuTrangThaiDonHang logRecord = LichSuTrangThaiDonHang.builder()
                .donHang(donHangSaved)
                .trangThaiMoi(ttMoi)
                .nguoiThucHien(actor)
                .ghiChu(ghiChuBuilder.toString())
                .ngayChuyen(LocalDateTime.now())
                .build();

        lichSuTrangThaiDonHangRepository.saveAndFlush(logRecord);


        DonHang ketQua = donHangRepository.findById(donHangSaved.getId()).orElse(donHangSaved);
        log.info("US22: Đã cập nhật trạng thái đơn hàng #{} sang [{}], ghi log lịch sử thành công!",
                ketQua.getMaDonHang(), ttMoi.getTenTrangThai());

        return ketQua;
    }

    /**
     * Xác nhận đơn hàng đã được thanh toán (nhân viên kiểm tra tiền đã về: chuyển khoản, COD đã đối soát).
     * Không đổi trạng thái giao hàng, chỉ ghi nhận trạng thái thanh toán và lưu lịch sử.
     */
    @Transactional(rollbackFor = Exception.class)
    public DonHang xacNhanThanhToan(Long donHangId, NhanVien nguoiThucHien) {
        DonHang donHang = donHangRepository.findById(donHangId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + donHangId));
        if (entityManager != null && entityManager.contains(donHang)) {
            entityManager.flush();
            entityManager.refresh(donHang, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
        if (donHang.isDaThanhToan()) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang() + " đã được xác nhận thanh toán trước đó!");
        }
        String maTt = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : "";
        if ("DA_HUY".equalsIgnoreCase(maTt) || "GIAO_THAT_BAI".equalsIgnoreCase(maTt)
                || "HANG_THAT_LAC".equalsIgnoreCase(maTt) || "DA_TRA_HANG".equalsIgnoreCase(maTt)
                || "DA_DOI_HANG".equalsIgnoreCase(maTt) || "DANG_DOI_TRA".equalsIgnoreCase(maTt)) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang() + " đã kết thúc ("
                    + donHang.getTrangThaiDonHang().getTenTrangThai() + "), không thể xác nhận thanh toán!");
        }
        if (daQuaHanThanhToanTruoc(donHang)) {
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang()
                    + " đã quá thời hạn " + THOI_HAN_THANH_TOAN_TRUOC_PHUT + " phút thanh toán trực tuyến và sẽ bị tự động hủy, không thể xác nhận thanh toán!");
        }
        String tenPt = donHang.getPhuongThucThanhToan() != null ? donHang.getPhuongThucThanhToan().getTenPhuongThuc() : "Chưa rõ";
        if (laCongThanhToanTuDong(donHang)) {
            boolean coGiaoDichThanhCong = giaoDichThanhToanRepository.findByDonHangIdOrderByIdDesc(donHang.getId())
                    .stream()
                    .anyMatch(gd -> GiaoDichThanhToanService.TRANG_THAI_THANH_CONG.equalsIgnoreCase(gd.getTrangThai())
                            && gd.getSoTien() != null && gd.getSoTien().compareTo(donHang.getTongThanhToan()) == 0
                            && gd.getPhuongThucThanhToan() != null && gd.getPhuongThucThanhToan().getId()
                                    .equals(donHang.getPhuongThucThanhToan().getId()));
            if (!coGiaoDichThanhCong) {
                throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang() + " sử dụng cổng thanh toán tự động ("
                        + tenPt + "). Hệ thống chỉ xác nhận đã thanh toán khi cổng thanh toán phản hồi giao dịch thành công!");
            }
        }

        donHang.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        donHang.setNgayThanhToan(LocalDateTime.now());
        donHang.setNgayCapNhat(LocalDateTime.now());
        DonHang saved = donHangRepository.save(donHang);

        lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                .donHang(saved)
                .trangThaiMoi(saved.getTrangThaiDonHang())
                .nguoiThucHien(nguoiThucHien)
                .ghiChu("Xác nhận đã nhận thanh toán " + String.format("%,d", saved.getTongThanhToan().longValue())
                        + " đ (" + tenPt + ")")
                .ngayChuyen(LocalDateTime.now())
                .build());
        return saved;
    }

    /**
     * Số tiền phải hoàn cho khách đã thanh toán trước, tính từ các dòng hóa đơn (dùng chung cho ghi chú hoàn tiền
     * và màn quản lý đơn). Khách đã trả = max(tổng thành tiền mọi dòng + phí vận chuyển (đã gồm COD) - voucher - CoolCash, 0).
     * - Đơn kết thúc không giao được (DA_HUY, GIAO_THAT_BAI, HANG_THAT_LAC): hoàn toàn bộ số đã trả.
     * - Thất lạc một phần: hoàn phần chênh giữa số đã trả và số phải trả cho các món còn lại.
     * Kết quả luôn nằm trong [0, số đã trả]; CoolCash hoàn bằng điểm nên không nằm trong số tiền này.
     */
    static boolean laHuyHoacGiaoThatBai(String maTrangThai) {
        return maTrangThai != null && ("DA_HUY".equalsIgnoreCase(maTrangThai.trim()) || "GIAO_THAT_BAI".equalsIgnoreCase(maTrangThai.trim()));
    }

    private static BigDecimal capNhatKhoanChoHoan(DonHang dh, BigDecimal tongPhaiHoan, String lyDo) {
        BigDecimal conLai = truTienDaHoan(dh, tongPhaiHoan);
        if (conLai.signum() > 0) {
            // Biên lai lần trước đã ghi vào lịch sử, không được dùng lại cho lần tiếp theo.
            if ("DA_HOAN_TIEN".equals(dh.getTrangThaiHoanTien())) {
                dh.setAnhBillHoanTien(null);
                dh.setNgayHoanTien(null);
                dh.setMaGiaoDichHoanTien(null);
            }
            dh.setTrangThaiHoanTien("CHO_HOAN_TIEN");
            dh.setGhiChuHoanTien(lyDo + ". Cần hoàn " + conLai.stripTrailingZeros().toPlainString() + " đ.");
        }
        return conLai;
    }

    private static BigDecimal truTienDaHoan(DonHang dh, BigDecimal tongPhaiHoan) {
        BigDecimal daHoan = dh.getTienDaHoanVanDon() == null ? BigDecimal.ZERO : dh.getTienDaHoanVanDon();
        return tongPhaiHoan.subtract(daHoan.max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
    }

    /** Dùng chung khi hiện biểu mẫu, nhận tài khoản, tạo QR và xác nhận chi tiền. */
    public static BigDecimal tienChoHoanVanDon(DonHang dh, List<ChiTietDonHang> items) {
        if (!dh.isDaThanhToan() || !"CHO_HOAN_TIEN".equals(dh.getTrangThaiHoanTien())
                || dh.getNgayHoanTien() != null
                || (dh.getAnhBillHoanTien() != null && !dh.getAnhBillHoanTien().isBlank())
                || (dh.getMaGiaoDichHoanTien() != null && !dh.getMaGiaoDichHoanTien().isBlank())) {
            return BigDecimal.ZERO;
        }
        String ma = dh.getTrangThaiDonHang() == null ? null : dh.getTrangThaiDonHang().getMaTrangThai();
        // Sau khi giao các món còn lại, chỉ phần mất trước đó mới có thể còn chờ hoàn.
        if (!laHuyHoacGiaoThatBai(ma) && !"HANG_THAT_LAC".equals(ma)
                && items.stream().noneMatch(ct -> "MAT_HANG".equals(ct.getTrangThaiItem()))) {
            return BigDecimal.ZERO;
        }
        return truTienDaHoan(dh, tinhSoTienCanHoan(dh, items, ma));
    }

    public static BigDecimal tinhSoTienCanHoan(DonHang dh, List<ChiTietDonHang> items, String maTrangThai) {
        if (dh == null || items == null) return BigDecimal.ZERO;
        BigDecimal tongHang = BigDecimal.ZERO;
        BigDecimal hangConLai = BigDecimal.ZERO;
        for (ChiTietDonHang ct : items) {
            BigDecimal tt = ct.getThanhTien() != null ? ct.getThanhTien() : BigDecimal.ZERO;
            tongHang = tongHang.add(tt);
            if (!"MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())) hangConLai = hangConLai.add(tt);
        }
        BigDecimal coDinh = (dh.getPhiVanChuyen() != null ? dh.getPhiVanChuyen() : BigDecimal.ZERO)
                .subtract(dh.getTienGiamGia() != null ? dh.getTienGiamGia() : BigDecimal.ZERO)
                .subtract(dh.getTienCoolcashDung() != null ? dh.getTienCoolcashDung() : BigDecimal.ZERO);
        if (items.isEmpty()) {
            boolean hoanHet = laHuyHoacGiaoThatBai(maTrangThai) || "HANG_THAT_LAC".equals(maTrangThai);
            return hoanHet && dh.getTongThanhToan() != null ? dh.getTongThanhToan().max(BigDecimal.ZERO) : BigDecimal.ZERO;
        }
        BigDecimal daTra = tongHang.add(coDinh).max(BigDecimal.ZERO);
        if (hangConLai.compareTo(tongHang) == 0 && dh.getTongThanhToan() != null) {
            daTra = daTra.min(dh.getTongThanhToan().max(BigDecimal.ZERO));
        }
        String ma = maTrangThai != null ? maTrangThai.trim().toUpperCase() : "";
        if ("DA_HUY".equals(ma) || "GIAO_THAT_BAI".equals(ma) || "HANG_THAT_LAC".equals(ma)) {
            return daTra;
        }
        BigDecimal phaiTraConLai = hangConLai.add(coDinh).max(BigDecimal.ZERO);
        return daTra.subtract(phaiTraConLai).max(BigDecimal.ZERO).min(daTra);
    }

    /**
     * Tự động hủy đơn thanh toán trước nếu đã quá 5 phút mà khách chưa thanh toán.
     * Nếu tài khoản khách có từ 2 đơn quá hạn không thanh toán trở lên thì tự động khóa tài khoản (trangThai = 0).
     *
     * @return true nếu đơn vừa được tự động hủy trong lần kiểm tra này
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean huyDonThanhToanTruocQuaHanNeuCan(Long donHangId) {
        if (donHangId == null) {
            return false;
        }
        DonHang donHang = donHangRepository.findById(donHangId).orElse(null);
        if (donHang == null) {
            return false;
        }
        if (entityManager != null && entityManager.contains(donHang)) {
            entityManager.flush();
            entityManager.refresh(donHang, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
        if (!daQuaHanThanhToanTruoc(donHang)) {
            return false;
        }
        CapNhatTrangThaiVanDonRequest req = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("DA_HUY")
                .ghiChu(GHI_CHU_TU_DONG_HUY_QUA_HAN)
                .build();
        DonHang donDaHuy = capNhatTrangThaiVanDon(donHangId, req, null);
        log.info("Đã tự động hủy đơn thanh toán trước quá hạn {} phút: #{}",
                THOI_HAN_THANH_TOAN_TRUOC_PHUT, donDaHuy.getMaDonHang());

        if (donDaHuy.getKhachHang() != null && donDaHuy.getKhachHang().getId() != null) {
            Long khId = donDaHuy.getKhachHang().getId();
            long soLanQuaHan = donHangRepository.demSoDonQuaHanChuaThanhToanCuaKhachHang(
                    khId, "%chưa thanh toán trực tuyến%");
            if (soLanQuaHan >= SO_LAN_QUA_HAN_KHOA_TAI_KHOAN) {
                KhachHang kh = khachHangRepository.findById(khId).orElse(null);
                if (kh != null && (kh.getTrangThai() == null || kh.getTrangThai() != 0)) {
                    kh.setTrangThai(0);
                    khachHangRepository.save(kh);
                    lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                            .donHang(donDaHuy)
                            .trangThaiMoi(donDaHuy.getTrangThaiDonHang())
                            .nguoiThucHien(null)
                            .ghiChu("Hệ thống tự động khóa tài khoản khách hàng do quá hạn thanh toán trực tuyến "
                                    + soLanQuaHan + " lần.")
                            .ngayChuyen(LocalDateTime.now())
                            .build());
                    log.warn("Đã tự động khóa tài khoản khách hàng #{} (ID={}) do quá hạn thanh toán trực tuyến {} lần.",
                            kh.getMaKhachHang(), khId, soLanQuaHan);
                }
            }
        }
        return true;
    }

    public boolean laDonThanhToanTruoc(DonHang donHang) {
        if (donHang == null || "TAI_QUAY".equalsIgnoreCase(donHang.getLoaiDonHang())) {
            return false;
        }
        return laPhuongThucThanhToanTruoc(donHang.getPhuongThucThanhToan());
    }

    public static boolean laPhuongThucThanhToanTruoc(PhuongThucThanhToan pt) {
        if (pt == null) {
            return false;
        }
        String maPt = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().trim().toUpperCase() : "";
        String loaiCong = pt.getLoaiCong() != null ? pt.getLoaiCong().trim().toUpperCase() : "";
        if ("COD".equals(maPt) || "TIEN_MAT".equals(maPt) || "TAI_QUAY".equals(maPt) || "COD".equals(loaiCong)) {
            return false;
        }
        return Boolean.TRUE.equals(pt.getLaTrucTuyen())
                || "VNPAY".equals(loaiCong) || "MOMO".equals(loaiCong)
                || "ZALOPAY".equals(loaiCong) || "VIETQR".equals(loaiCong)
                || "SHOPEEPAY".equals(loaiCong) || "QR_PAY".equals(loaiCong)
                || maPt.contains("VNPAY") || maPt.contains("MOMO")
                || maPt.contains("ZALO") || maPt.contains("VIETQR")
                || maPt.contains("SHOPEE") || maPt.contains("QR_PAY");
    }

    public boolean laCongThanhToanTuDong(DonHang donHang) {
        if (!laDonThanhToanTruoc(donHang) || donHang.getPhuongThucThanhToan() == null) {
            return false;
        }
        PhuongThucThanhToan pt = donHang.getPhuongThucThanhToan();
        String maPt = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().trim().toUpperCase() : "";
        String loaiCong = pt.getLoaiCong() != null ? pt.getLoaiCong().trim().toUpperCase() : "";
        return "VNPAY".equals(loaiCong) || "MOMO".equals(loaiCong) || "ZALOPAY".equals(loaiCong)
                || "SHOPEEPAY".equals(loaiCong)
                || maPt.contains("VNPAY") || maPt.contains("MOMO") || maPt.contains("ZALO") || maPt.contains("SHOPEE");
    }

    public boolean daQuaHanThanhToanTruoc(DonHang donHang) {
        if (!laDonThanhToanTruoc(donHang) || donHang.isDaThanhToan()) {
            return false;
        }
        String maTt = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : "";
        if (!"CHO_XAC_NHAN".equalsIgnoreCase(maTt)) {
            return false;
        }
        LocalDateTime ngayTao = donHang.getNgayTao();
        if (ngayTao == null) {
            return false;
        }
        return !ngayTao.plusMinutes(THOI_HAN_THANH_TOAN_TRUOC_PHUT).isAfter(LocalDateTime.now());
    }

    public long tinhSoGiayConLaiThanhToan(DonHang donHang) {
        if (donHang == null || donHang.getNgayTao() == null) {
            return THOI_HAN_THANH_TOAN_TRUOC_PHUT * 60L;
        }
        LocalDateTime hanChot = donHang.getNgayTao().plusMinutes(THOI_HAN_THANH_TOAN_TRUOC_PHUT);
        return Math.max(0L, Duration.between(LocalDateTime.now(), hanChot).getSeconds());
    }

    /**
     * Ghi nhận mốc lịch sử khởi tạo khi đơn hàng được tạo mới lần đầu (US22 & US21).
     */
    @Transactional
    public void ghiLogLichSuKhoiTao(DonHang donHang, String ghiChu) {
        if (donHang == null || donHang.getId() == null) return;

        TrangThaiDonHang tt = donHang.getTrangThaiDonHang();
        if (tt == null) {
            tt = trangThaiDonHangRepository.findById(1L).orElse(null);
        }

        String note = (ghiChu != null && !ghiChu.isBlank())
                ? ghiChu
                : "Khởi tạo đơn hàng từ Checkout Storefront";

        LichSuTrangThaiDonHang logRecord = LichSuTrangThaiDonHang.builder()
                .donHang(donHang)
                .trangThaiMoi(tt)
                .nguoiThucHien(null)
                .ghiChu(note)
                .ngayChuyen(donHang.getNgayTao() != null ? donHang.getNgayTao() : LocalDateTime.now())
                .build();

        lichSuTrangThaiDonHangRepository.save(logRecord);
    }

    /**
     * Lấy toàn bộ lịch sử trạng thái theo trình tự thời gian (Tracking Timeline) (US22).
     */
    @Transactional(readOnly = true)
    public List<LichSuTrangThaiDonHangResponse> layLichSuDonHang(Long donHangId) {
        if (donHangId == null) {
            return Collections.emptyList();
        }

        List<LichSuTrangThaiDonHang> ds = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(donHangId);

        return ds.stream().map(item -> {
            String tenNguoiThucHien = "Hệ thống";
            String maNv = "SYSTEM";
            Long nvId = null;

            if (item.getNguoiThucHien() != null) {
                tenNguoiThucHien = item.getNguoiThucHien().getHoTen();
                maNv = item.getNguoiThucHien().getMaNhanVien();
                nvId = item.getNguoiThucHien().getId();
            }

            String formattedTime = (item.getNgayChuyen() != null)
                    ? item.getNgayChuyen().format(DATE_FORMATTER)
                    : "";

            return LichSuTrangThaiDonHangResponse.builder()
                    .id(item.getId())
                    .donHangId(item.getDonHang().getId())
                    .maDonHang(item.getDonHang().getMaDonHang())
                    .maTrangThai(item.getTrangThaiMoi().getMaTrangThai())
                    .tenTrangThai(item.getTrangThaiMoi().getTenTrangThai())
                    .maMauHex(item.getTrangThaiMoi().getMaMauHex())
                    .nguoiThucHienId(nvId)
                    .tenNguoiThucHien(tenNguoiThucHien)
                    .maNhanVien(maNv)
                    .ghiChu(item.getGhiChu())
                    .ngayChuyen(item.getNgayChuyen())
                    .formattedNgayChuyen(formattedTime)
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * Validate luồng chuyển đổi trạng thái đơn hàng theo quy trình chuẩn của sàn TMĐT (Shopee workflow).
     * Ngăn chặn việc thay đổi trạng thái tùy ý, nhảy cóc hoặc đảo ngược bất hợp lý.
     *
     * @param oldStatus Trạng thái hiện tại của đơn hàng
     * @param newStatus Trạng thái mới muốn chuyển sang
     */
    public void kiemTraChuyenDoiTrangThaiHopLe(DonHang donHang, String oldStatus, String newStatus) {
        // Đơn bán tại quầy (POS) chỉ có 2 trạng thái: Giao hàng (DANG_GIAO) và Đã nhận (HOAN_THANH)
        if (donHang != null && "TAI_QUAY".equalsIgnoreCase(donHang.getLoaiDonHang())) {
            if (!"DANG_GIAO".equalsIgnoreCase(oldStatus) || !"HOAN_THANH".equalsIgnoreCase(newStatus)) {
                throw new IllegalStateException("Đơn bán tại quầy chỉ có 2 trạng thái [Giao hàng] và [Đã nhận]."
                        + " Chỉ được chuyển đơn đang [Giao hàng] sang [Đã nhận]!");
            }
            return;
        }

        // Không cho phép nhảy cóc từ Chờ xác nhận sang Đang giao hàng ngay khi khách vừa đặt đơn
        if ("CHO_XAC_NHAN".equalsIgnoreCase(oldStatus) && "DANG_GIAO".equalsIgnoreCase(newStatus)) {
            throw new IllegalStateException("Không được chuyển trực tiếp sang [Đang giao hàng] ngay khi khách vừa đặt đơn! Vui lòng chuyển sang [Đã xác nhận] trước rồi mới tiến hành giao hàng.");
        }

        // Đơn thanh toán trước chưa thanh toán: Admin tuyệt đối không được xác nhận hoặc chuyển sang các bước xử lý/giao/hoàn thành
        if (donHang != null && laDonThanhToanTruoc(donHang) && !donHang.isDaThanhToan()
                && !"DA_HUY".equalsIgnoreCase(newStatus)
                && !oldStatus.equalsIgnoreCase(newStatus)) {
            if (daQuaHanThanhToanTruoc(donHang)) {
                throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang()
                        + " thanh toán trước đã quá " + THOI_HAN_THANH_TOAN_TRUOC_PHUT + " phút chưa thanh toán và sẽ bị tự động hủy. Admin không được xác nhận đơn này!");
            }
            String tenPt = donHang.getPhuongThucThanhToan() != null
                    ? donHang.getPhuongThucThanhToan().getTenPhuongThuc()
                    : "Trực tuyến";
            throw new IllegalStateException("Đơn hàng #" + donHang.getMaDonHang() + " là đơn thanh toán trước ("
                    + tenPt
                    + ") nhưng khách hàng CHƯA thanh toán. Admin không được phép xác nhận hoặc xử lý đơn này trước khi khách hoàn tất thanh toán!");
        }

        kiemTraChuyenDoiTrangThaiHopLe(oldStatus, newStatus);
    }

    public void kiemTraChuyenDoiTrangThaiHopLe(String oldStatus, String newStatus) {
        if (oldStatus == null || oldStatus.isBlank()) return;

        // Nếu giữ nguyên trạng thái (ví dụ cập nhật lại mã vận đơn hoặc ghi chú tiến trình)
        if (oldStatus.equalsIgnoreCase(newStatus)) {
            if ("HOAN_THANH".equalsIgnoreCase(oldStatus)) {
                throw new IllegalStateException("Đơn hàng đã [Hoàn thành], quy trình xử lý đã kết thúc và không thể thay đổi trạng thái!");
            }
            if ("DA_HUY".equalsIgnoreCase(oldStatus)) {
                throw new IllegalStateException("Đơn hàng đã [Hủy], quy trình đã kết thúc và không thể thay đổi trạng thái!");
            }
            if ("GIAO_THAT_BAI".equalsIgnoreCase(oldStatus)) {
                throw new IllegalStateException("Đơn hàng đã [Giao thất bại], hàng đã hoàn về kho. Quy trình đã kết thúc!");
            }
            return;
        }

        switch (oldStatus.toUpperCase()) {
            case "CHO_XAC_NHAN":
                // Từ Chờ xác nhận: Bắt buộc xác nhận đơn (DANG_XU_LY) trước khi giao hàng, hoặc hủy đơn (DA_HUY).
                if ("DANG_GIAO".equalsIgnoreCase(newStatus)) {
                    throw new IllegalStateException("Không được chuyển trực tiếp sang [Đang giao hàng] ngay khi khách vừa đặt đơn! Vui lòng chuyển sang [Đã xác nhận] trước rồi mới tiến hành giao hàng.");
                }
                if (!"DANG_XU_LY".equalsIgnoreCase(newStatus)
                        && !"DA_HUY".equalsIgnoreCase(newStatus)) {
                    throw new IllegalStateException("Đơn hàng đang ở trạng thái [Chờ xác nhận], chỉ có thể chuyển sang [Đã xác nhận] hoặc [Đã hủy]!");
                }
                break;

            case "DANG_XU_LY":
                // Từ Đang xử lý: Chỉ được sang Đang giao, Đã hủy, hoặc Hàng thất lạc (mất toàn bộ/mất một phần)
                if (!"DANG_GIAO".equalsIgnoreCase(newStatus) && !"DA_HUY".equalsIgnoreCase(newStatus)
                        && !"HANG_THAT_LAC".equalsIgnoreCase(newStatus) && !"THAT_LAC_MOT_PHAN".equalsIgnoreCase(newStatus)) {
                    if ("CHO_XAC_NHAN".equalsIgnoreCase(newStatus)) {
                        throw new IllegalStateException("Đơn hàng đã tiếp nhận xử lý trong kho, không thể lùi lại trạng thái [Chờ xác nhận]!");
                    } else if ("HOAN_THANH".equalsIgnoreCase(newStatus)) {
                        throw new IllegalStateException("Đơn hàng đang xử lý trong kho, chưa xuất kho giao hàng nên không thể chuyển sang [Hoàn thành]!");
                    } else {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Đang xử lý] sang [" + newStatus + "] không hợp lệ theo quy trình chuẩn!");
                    }
                }
                break;

            case "DANG_GIAO":
                // Từ Đang giao: Giao thành công, Giao thất bại (khách không nhận / bom hàng), Đã hủy, hoặc Hàng thất lạc
                if (!"HOAN_THANH".equalsIgnoreCase(newStatus)
                        && !"GIAO_THAT_BAI".equalsIgnoreCase(newStatus)
                        && !"DA_HUY".equalsIgnoreCase(newStatus)
                        && !"HANG_THAT_LAC".equalsIgnoreCase(newStatus)
                        && !"THAT_LAC_MOT_PHAN".equalsIgnoreCase(newStatus)) {
                    if ("CHO_XAC_NHAN".equalsIgnoreCase(newStatus) || "DANG_XU_LY".equalsIgnoreCase(newStatus)) {
                        throw new IllegalStateException("Hàng đã xuất kho và đang trên đường giao, không thể quay ngược lại [Chờ xác nhận] hoặc [Đang xử lý]!");
                    } else {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Đang giao hàng] sang [" + newStatus + "] không hợp lệ theo quy trình chuẩn!");
                    }
                }
                break;

            case "THAT_LAC_MOT_PHAN":
                // Từ Thất lạc một phần: Có thể sang Hoàn thành (khách nhận các món còn lại), Đã hủy, hoặc Hàng thất lạc (mất nốt)
                if (!"HOAN_THANH".equalsIgnoreCase(newStatus)
                        && !"DA_HUY".equalsIgnoreCase(newStatus)
                        && !"HANG_THAT_LAC".equalsIgnoreCase(newStatus)
                        && !"THAT_LAC_MOT_PHAN".equalsIgnoreCase(newStatus)) {
                    throw new IllegalStateException("Đơn hàng đang ở trạng thái [Thất lạc một phần], chỉ có thể chuyển sang [Hoàn thành], [Đã hủy], hoặc cập nhật danh sách mất!");
                }
                break;

            case "GIAO_THAT_BAI":
                throw new IllegalStateException("Đơn hàng đã [Giao thất bại] và hàng đã hoàn về kho. Trạng thái kết thúc, không thể thay đổi!");

            case "HANG_THAT_LAC":
                throw new IllegalStateException("Đơn hàng đã xác nhận thất lạc / mất hàng trên đường giao bởi bên thứ 3. Trạng thái kết thúc, không thể thay đổi!");

            case "HOAN_THANH":
                // Trạng thái kết thúc: Khóa hoàn toàn
                throw new IllegalStateException("Đơn hàng đã ở trạng thái kết thúc [Hoàn thành], khách đã nhận hàng và đã tích điểm loyalty. Không được phép thay đổi trạng thái!");

            case "DA_HUY":
                // Trạng thái kết thúc: Khóa hoàn toàn
                throw new IllegalStateException("Đơn hàng đã ở trạng thái kết thúc [Đã hủy] và đã hoàn trả tồn kho. Không thể thay đổi trạng thái!");

            case "DANG_DOI_TRA":
                throw new IllegalStateException("Đơn hàng đang ở trạng thái [Đang đổi / trả] do có yêu cầu RMA. Chỉ được cập nhật trạng thái thông qua xét duyệt Đổi/Trả!");

            case "DA_TRA_HANG":
                throw new IllegalStateException("Đơn hàng đã ở trạng thái kết thúc [Đã trả hàng / Hoàn tiền]. Không thể thay đổi trạng thái!");

            case "DA_DOI_HANG":
                throw new IllegalStateException("Đơn hàng đã ở trạng thái kết thúc [Đã đổi hàng]. Không thể thay đổi trạng thái!");

            default:
                break;
        }
    }

    /**
     * Lấy danh sách các mã trạng thái hợp lệ tiếp theo theo quy trình Shopee.
     */
    public List<String> layDanhSachMaTrangThaiHopLeTiepTheo(String currentStatus) {
        if (currentStatus == null || currentStatus.isBlank()) {
            return List.of("CHO_XAC_NHAN", "DANG_XU_LY", "DANG_GIAO", "HOAN_THANH", "DA_HUY");
        }

        switch (currentStatus.toUpperCase()) {
            case "CHO_XAC_NHAN":
                return List.of("DANG_XU_LY", "DA_HUY");
            case "DANG_XU_LY":
                return List.of("DANG_GIAO", "DA_HUY", "HANG_THAT_LAC", "THAT_LAC_MOT_PHAN", "DANG_XU_LY");
            case "DANG_GIAO":
                return List.of("HOAN_THANH", "GIAO_THAT_BAI", "DA_HUY", "HANG_THAT_LAC", "THAT_LAC_MOT_PHAN", "DANG_GIAO");
            case "THAT_LAC_MOT_PHAN":
                return List.of("HOAN_THANH", "DA_HUY", "HANG_THAT_LAC");
            case "HOAN_THANH":
            case "DA_HUY":
            case "GIAO_THAT_BAI":
            case "HANG_THAT_LAC":
            case "DANG_DOI_TRA":
            case "DA_TRA_HANG":
            case "DA_DOI_HANG":
            default:
                return Collections.emptyList();
        }
    }
}
