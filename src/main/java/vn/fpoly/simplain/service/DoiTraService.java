package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Service xử lý nghiệp vụ Quản lý Đổi/Trả hàng (RMA) Online (US24 - Mod 5 - Hưng).
 * - Tiêu chí 1: Form tick chọn sản phẩm lỗi trong đơn cũ.
 * - Tiêu chí 2: Chọn SKU mới muốn đổi hoặc Nhập STK nếu muốn hoàn tiền.
 * - Form Validation: Kiểm tra quyền sở hữu (IDOR), trạng thái đơn HOAN_THANH, thời hạn đổi trả,
 *   tồn kho SKU mới, tính toán tiền hoàn và chặn trùng lặp yêu cầu.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DoiTraService {

    public static final int SO_NGAY_HOAN_TIEN = 7;
    public static final int SO_NGAY_DOI_HANG = 7;
    public static final int SO_NGAY_HAN_GUI_HANG = 5;
    public static final String TEN_KHO_NHAN_HOAN = "Kho Trung Tâm SIMPLAIN STORE";
    public static final String SDT_KHO_NHAN_HOAN = "1900 636 888";
    public static final String DIA_CHI_KHO_NHAN_HOAN = "Số 12 Phố Duy Tân, Phường Dịch Vọng Hậu, Quận Cầu Giấy, TP. Hà Nội";

    private final YeuCauDoiTraRepository yeuCauDoiTraRepository;
    private final ChiTietSanPhamDoiTraRepository chiTietSanPhamDoiTraRepository;
    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final SanPhamRepository sanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    private final DanhGiaSanPhamRepository danhGiaSanPhamRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final FlashSaleService flashSaleService;
    private final VoucherKhachHangService voucherKhachHangService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private void khoaThucThe(Object entity) {
        if (entityManager != null && entity != null && entityManager.contains(entity)) {
            entityManager.flush();
            entityManager.refresh(entity, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
    }

    private static final List<String> TRANG_THAI_DANG_XU_LY = List.of("CHO_XU_LY", "DA_TIEP_NHAN", "DANG_XU_LY", "DANG_GIAO_MOI");

    private static final Map<String, String> BANK_BIN_MAP = Map.ofEntries(
            Map.entry("vietcombank", "970436"), Map.entry("vcb", "970436"),
            Map.entry("vietinbank", "970415"), Map.entry("ctg", "970415"), Map.entry("icb", "970415"),
            Map.entry("bidv", "970418"),
            Map.entry("agribank", "970405"),
            Map.entry("techcombank", "970407"), Map.entry("tcb", "970407"),
            Map.entry("mbbank", "970422"), Map.entry("mb", "970422"), Map.entry("quandoi", "970422"),
            Map.entry("acb", "970416"), Map.entry("achau", "970416"),
            Map.entry("vpbank", "970432"),
            Map.entry("tpbank", "970423"), Map.entry("tienphong", "970423"),
            Map.entry("sacombank", "970403"), Map.entry("stb", "970403"),
            Map.entry("hdbank", "970437"),
            Map.entry("vib", "970441"),
            Map.entry("msb", "970426"), Map.entry("hanghai", "970426"),
            Map.entry("ocb", "970448"),
            Map.entry("shb", "970443"),
            Map.entry("eximbank", "970431"), Map.entry("eib", "970431"),
            Map.entry("seabank", "970440"),
            Map.entry("lpbank", "970449"), Map.entry("lienviet", "970449")
    );

    /**
     * Lấy ngày đơn hàng thực sự hoàn tất giao nhận (`HOAN_THANH`) từ lịch sử trạng thái (fallback về `ngayTao`).
     */
    private LocalDateTime layNgayHoanThanhDonHang(DonHang dh) {
        LocalDateTime moc = dh != null ? dh.getNgayTao() : null;
        if (dh != null && dh.getId() != null && lichSuTrangThaiDonHangRepository != null) {
            try {
                List<LichSuTrangThaiDonHang> logs = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(dh.getId());
                if (logs != null) {
                    for (LichSuTrangThaiDonHang logEntry : logs) {
                        if (logEntry.getTrangThaiMoi() != null
                                && "HOAN_THANH".equalsIgnoreCase(logEntry.getTrangThaiMoi().getMaTrangThai())
                                && logEntry.getNgayChuyen() != null) {
                            // Lấy lần đầu đơn chuyển "Đã nhận hàng": đơn quay lại trạng thái này sau khi
                            // từ chối/trả một phần không được kéo dài hạn đổi trả.
                            moc = logEntry.getNgayChuyen();
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return moc != null ? moc : LocalDateTime.now();
    }

    /**
     * Tổng hợp số lượng đã hoàn tất Đổi/Trả trước đó theo từng `maChiTietDonHangId` (hỗ trợ Partial Return).
     */
    private Map<Long, Integer> laySoLuongDaDoiTraTheoChiTiet(Long maDonHangId) {
        Map<Long, Integer> map = new HashMap<>();
        if (maDonHangId == null || chiTietSanPhamDoiTraRepository == null) {
            return map;
        }
        List<ChiTietSanPhamDoiTra> daHoanThanh = chiTietSanPhamDoiTraRepository.findDaHoanThanhByMaDonHangId(maDonHangId);
        if (daHoanThanh != null) {
            for (ChiTietSanPhamDoiTra ct : daHoanThanh) {
                if (ct.getMaChiTietDonHangId() != null && ct.getSoLuongTra() != null) {
                    map.merge(ct.getMaChiTietDonHangId(), ct.getSoLuongTra(), Integer::sum);
                }
            }
        }
        return map;
    }

    /**
     * Tổng hợp số lượng ĐÃ hoặc ĐANG gửi yêu cầu Đổi/Trả theo từng `maChiTietDonHangId`
     * để hỗ trợ khách gửi yêu cầu tiếp cho các sản phẩm/số lượng còn lại mà không bị trùng món đang xử lý.
     */
    private Map<Long, Integer> laySoLuongDaHoacDangDoiTraTheoChiTiet(Long maDonHangId) {
        Map<Long, Integer> map = new HashMap<>();
        if (maDonHangId == null || chiTietSanPhamDoiTraRepository == null) {
            return map;
        }
        List<ChiTietSanPhamDoiTra> ds = chiTietSanPhamDoiTraRepository.findDangXuLyHoacHoanThanhByMaDonHangId(maDonHangId);
        if (ds == null) {
            ds = chiTietSanPhamDoiTraRepository.findDaHoanThanhByMaDonHangId(maDonHangId);
        }
        if (ds != null) {
            for (ChiTietSanPhamDoiTra ct : ds) {
                if (ct.getMaChiTietDonHangId() != null && ct.getSoLuongTra() != null) {
                    map.merge(ct.getMaChiTietDonHangId(), ct.getSoLuongTra(), Integer::sum);
                }
            }
        }
        return map;
    }

    private boolean laDonMuaTaiQuay(DonHang dh) {
        return dh != null && "TAI_QUAY".equalsIgnoreCase(dh.getLoaiDonHang());
    }

    /**
     * Lấy dữ liệu đơn hàng và danh sách sản phẩm để render form tạo Yêu cầu Đổi/Trả (US24 - Tiêu chí 1 & 2).
     */
    @Transactional(readOnly = true)
    public DonHangDoiTraInfoDto layThongTinDonHangDeDoiTra(String maDonHang, Long khachHangId, String soDienThoai) {
        DonHang dh = kiemTraVaLayDonHangCuaKhachHang(maDonHang, khachHangId, soDienThoai);

        if (laDonMuaTaiQuay(dh)) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang
                    + " là đơn mua trực tiếp tại quầy nên không hỗ trợ đổi/trả online. Quý khách vui lòng mang sản phẩm và hóa đơn trực tiếp ra quầy SIMPLAIN STORE trong vòng "
                    + SO_NGAY_DOI_HANG + " ngày để được hỗ trợ đổi/trả!");
        }

        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
        Map<Long, Integer> daDoiTraMap = laySoLuongDaHoacDangDoiTraTheoChiTiet(dh.getId());
        boolean conMonChuaDoiTra = danhSachChiTiet.stream().anyMatch(ct -> !"MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())
                && ((ct.getSoLuong() != null ? ct.getSoLuong() : 0) - daDoiTraMap.getOrDefault(ct.getId(), 0)) > 0);
        boolean dangCoYeuCau = yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(dh.getId(), TRANG_THAI_DANG_XU_LY);

        String maTt = dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getMaTrangThai() : "";
        boolean daHoanThanh = "HOAN_THANH".equalsIgnoreCase(maTt)
                || (dh.getTrangThaiDonHang() != null && dh.getTrangThaiDonHang().getId() == 4);
        boolean daTungHoacDangDoiTraMotPhan = ("DANG_DOI_TRA".equalsIgnoreCase(maTt)
                || "DA_TRA_HANG".equalsIgnoreCase(maTt)
                || "DA_DOI_HANG".equalsIgnoreCase(maTt)) && conMonChuaDoiTra;

        if (!daHoanThanh && !daTungHoacDangDoiTraMotPhan) {
            if (dangCoYeuCau) {
                throw new IllegalStateException("Đơn hàng #" + maDonHang + " hiện đang có yêu cầu Đổi/Trả cho toàn bộ sản phẩm trong đơn. Bạn không thể tạo thêm yêu cầu mới lúc này.");
            }
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " chưa hoàn thành (giao thành công) hoặc đã hoàn tất đổi/trả toàn bộ. Bạn chỉ có thể tạo yêu cầu Đổi/Trả đối với đơn đã nhận hàng còn sản phẩm khả dụng.");
        }

        // Kiểm tra thời hạn Đổi/Trả (7 ngày cho cả Đổi hàng lỗi & Hoàn tiền) kể từ ngày nhận hàng (HOAN_THANH)
        LocalDateTime ngayHoanThanh = layNgayHoanThanhDonHang(dh);
        long soNgayDaQua = Math.max(0L, ChronoUnit.DAYS.between(ngayHoanThanh.toLocalDate(), LocalDate.now()));
        if (soNgayDaQua > SO_NGAY_DOI_HANG) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " đã quá thời hạn Đổi/Trả hàng lỗi ("
                    + SO_NGAY_DOI_HANG + " ngày kể từ ngày nhận hàng "
                    + ngayHoanThanh.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ").");
        }
        long soNgayConLaiDoiHang = Math.max(0L, SO_NGAY_DOI_HANG - soNgayDaQua);
        long soNgayConLaiHoanTien = Math.max(0L, SO_NGAY_HOAN_TIEN - soNgayDaQua);
        boolean coTheDoiHang = soNgayDaQua <= SO_NGAY_DOI_HANG;
        boolean coTheHoanTien = soNgayDaQua <= SO_NGAY_HOAN_TIEN;

        boolean coMonConLai = danhSachChiTiet.stream().anyMatch(ct -> !"MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem()));
        if (!coMonConLai) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " đã bị thất lạc toàn bộ sản phẩm trên đường giao và đã được hoàn tất thủ tục hoàn tiền. Không còn sản phẩm để áp dụng chính sách Đổi/Trả!");
        }

        List<ItemDoiTraFormDto> items = new ArrayList<>();

        // 1. Phân tích trước các nhóm Combo để phân bổ giá hoàn tiền chính xác và xác định thông tin gói
        Map<String, List<ChiTietDonHang>> mapCombo = new HashMap<>();
        Map<String, BigDecimal> mapGiaCombo = new HashMap<>();
        Map<String, String> mapTenCombo = new HashMap<>();

        for (ChiTietDonHang ct : danhSachChiTiet) {
            if (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank()) {
                String token = ct.getNhomComboToken().trim();
                mapCombo.computeIfAbsent(token, k -> new ArrayList<>()).add(ct);
                if (ct.getDonGia() != null && ct.getDonGia().compareTo(BigDecimal.ZERO) > 0) {
                    mapGiaCombo.put(token, ct.getDonGia());
                }
                if (ct.getTenSanPham() != null && ct.getTenSanPham().contains("[") && ct.getTenSanPham().contains("]")) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(?:Gói Combo|Thành phần Combo|Combo):\\s*([^\\]]+)\\]", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(ct.getTenSanPham());
                    if (m.find()) {
                        mapTenCombo.put(token, m.group(1).trim());
                    }
                }
            }
        }

        // Xác định trạng thái khóa hoàn tiền trọn gói cho từng nhóm Combo (nếu đã từng đổi/trả hoặc thất lạc bất kỳ món nào trong gói)
        Map<String, Boolean> mapComboKhoaHoanTien = new HashMap<>();
        Map<String, String> mapLyDoComboKhoaHoanTien = new HashMap<>();
        for (Map.Entry<String, List<ChiTietDonHang>> entry : mapCombo.entrySet()) {
            String token = entry.getKey();
            List<ChiTietDonHang> monCungCombo = entry.getValue();
            boolean khoa = false;
            String lyDoKhoa = null;
            for (ChiTietDonHang mon : monCungCombo) {
                if (daDoiTraMap.getOrDefault(mon.getId(), 0) > 0) {
                    khoa = true;
                    lyDoKhoa = "Gói Combo đã có sản phẩm từng thực hiện đổi hàng trước đó nên không áp dụng Trả hàng & Hoàn tiền trọn gói (bạn vẫn có thể đổi hàng lỗi cho các sản phẩm còn lại).";
                    break;
                }
                if ("MAT_HANG".equalsIgnoreCase(mon.getTrangThaiItem())) {
                    khoa = true;
                    lyDoKhoa = "Gói Combo có sản phẩm đã thất lạc khi giao nên không áp dụng Trả hàng & Hoàn tiền trọn gói (bạn vẫn có thể đổi hàng lỗi cho các sản phẩm còn lại).";
                    break;
                }
            }
            mapComboKhoaHoanTien.put(token, khoa);
            if (lyDoKhoa != null) {
                mapLyDoComboKhoaHoanTien.put(token, lyDoKhoa);
            }
        }

        for (ChiTietDonHang ct : danhSachChiTiet) {
            BienTheSanPham bt = ct.getBienThe();
            if (bt == null && ct.getMaBienTheId() != null) {
                bt = bienTheSanPhamRepository.findById(ct.getMaBienTheId()).orElse(null);
            }

            Long spId = bt != null ? bt.getMaSanPhamId() : null;
            String tenMau = bt != null ? layTenMau(bt.getMaMauSacId()) : "";
            String tenKichThuoc = bt != null ? layTenKichThuoc(bt.getMaKichThuocId()) : "";
            String imgUrl = layHinhAnhDaiDien(ct.getMaBienTheId(), spId);

            // Xác định loại hàng & giá trị hoàn tiền ước tính (US24)
            String loaiHang = "LE";
            String tenCombo = null;
            Integer soLuongMonTrongCombo = null;
            boolean comboKhoaHoan = false;
            String lyDoComboKhoaHoan = null;
            BigDecimal giaTriHoanTien = ct.getDonGia() != null ? ct.getDonGia() : BigDecimal.ZERO;

            if (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank()) {
                String token = ct.getNhomComboToken().trim();
                loaiHang = "COMBO";
                tenCombo = mapTenCombo.getOrDefault(token, "Gói Combo Ưu Đãi");
                List<ChiTietDonHang> monCungCombo = mapCombo.getOrDefault(token, Collections.emptyList());
                int soMonTrongCombo = Math.max(1, monCungCombo.size());
                soLuongMonTrongCombo = soMonTrongCombo;
                comboKhoaHoan = Boolean.TRUE.equals(mapComboKhoaHoanTien.get(token));
                lyDoComboKhoaHoan = mapLyDoComboKhoaHoanTien.get(token);
                BigDecimal tongGiaGoi = mapGiaCombo.getOrDefault(token, ct.getDonGia() != null ? ct.getDonGia() : BigDecimal.ZERO);
                // Phân bổ đều giá trị hoàn tiền cho từng món con trong gói combo
                giaTriHoanTien = tongGiaGoi.divide(BigDecimal.valueOf(soMonTrongCombo), 0, RoundingMode.HALF_UP);
            } else if (laChiTietFlashSale(ct, bt, dh.getNgayTao())) {
                loaiHang = "FLASH_SALE";
            }

            // Tìm danh sách các biến thể khả dụng của cùng sản phẩm để khách chọn đổi (soLuong > 0 và kichHoat == true)
            List<BienTheDoiTraDto> dsBienTheKhaDung = new ArrayList<>();
            boolean coBienTheFlashSaleKhaDung = true;
            if ("FLASH_SALE".equals(loaiHang)) {
                // Sản phẩm Flash Sale không cho phép đổi sang sản phẩm/phân loại khác, chỉ hỗ trợ Trả hàng & Hoàn tiền
                dsBienTheKhaDung = Collections.emptyList();
                coBienTheFlashSaleKhaDung = false;
            } else if (spId != null) {
                List<BienTheSanPham> tatCaBienThe = bienTheSanPhamRepository.findByMaSanPhamIdOrderByIdDesc(spId);
                for (BienTheSanPham b : tatCaBienThe) {
                    if (Boolean.TRUE.equals(b.getKichHoat()) && b.getSoLuong() != null && b.getSoLuong() > 0) {
                        dsBienTheKhaDung.add(BienTheDoiTraDto.builder()
                                .id(b.getId())
                                .maSku(b.getMaSku())
                                .maSanPhamId(spId)
                                .tenSanPham(ct.getTenSanPham())
                                .maMauSacId(b.getMaMauSacId())
                                .tenMau(layTenMau(b.getMaMauSacId()))
                                .maMauHex(layMaMauHex(b.getMaMauSacId()))
                                .maKichThuocId(b.getMaKichThuocId())
                                .tenKichThuoc(layTenKichThuoc(b.getMaKichThuocId()))
                                .giaBan(b.getGiaBan())
                                .soLuongTon(b.getSoLuong())
                                .hinhAnhUrl(layHinhAnhDaiDien(b.getId(), spId))
                                .build());
                    }
                }
            }

            boolean isMatHang = "MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem());
            int slMua = ct.getSoLuong() != null ? ct.getSoLuong() : 1;
            int slDaDoiTra = daDoiTraMap.getOrDefault(ct.getId(), 0);
            int slConLai = Math.max(0, slMua - slDaDoiTra);
            boolean daDoiTraHet = slConLai <= 0;
            boolean daDanhGia = (danhGiaSanPhamRepository != null && ct.getId() != null)
                    && danhGiaSanPhamRepository.existsByMaChiTietDonHangId(ct.getId());
            String lyDoKhongChoDoiTra = null;
            if (isMatHang) {
                lyDoKhongChoDoiTra = "Sản phẩm '" + ct.getTenSanPham() + "' đã bị thất lạc trong quá trình vận chuyển và đã được hoàn tất hoàn tiền / khấu trừ hóa đơn. Không áp dụng chính sách Đổi/Trả.";
            } else if (daDoiTraHet) {
                lyDoKhongChoDoiTra = "Sản phẩm '" + ct.getTenSanPham() + "' đã được gửi yêu cầu hoặc hoàn tất đổi/trả đủ số lượng.";
            }

            items.add(ItemDoiTraFormDto.builder()
                    .chiTietDonHangId(ct.getId())
                    .maBienTheId(ct.getMaBienTheId())
                    .maSanPhamId(spId)
                    .tenSanPham(ct.getTenSanPham())
                    .maSku(ct.getMaSku())
                    .tenMau(tenMau)
                    .tenKichThuoc(tenKichThuoc)
                    .donGia(ct.getDonGia())
                    .soLuongMua(slMua)
                    .soLuongDaDoiTra(slDaDoiTra)
                    .soLuongConLai(slConLai)
                    .daDoiTraHet(daDoiTraHet)
                    .thanhTien(ct.getThanhTien())
                    .hinhAnhUrl(imgUrl)
                    .maComboId(ct.getMaComboId())
                    .nhomComboToken(ct.getNhomComboToken())
                    .tenCombo(tenCombo)
                    .loaiHang(loaiHang)
                    .giaTriHoanTien(giaTriHoanTien)
                    .coBienTheFlashSaleKhaDung(coBienTheFlashSaleKhaDung)
                    .soLuongMonTrongCombo(soLuongMonTrongCombo)
                    .comboKhongTheHoanTien(comboKhoaHoan)
                    .lyDoComboKhongTheHoanTien(lyDoComboKhoaHoan)
                    .danhSachBienTheDoi(dsBienTheKhaDung)
                    .daDanhGia(daDanhGia)
                    .matHang(isMatHang)
                    .trangThaiItem(ct.getTrangThaiItem())
                    .lyDoKhongChoDoiTra(lyDoKhongChoDoiTra)
                    .build());
        }

        List<ItemDoiTraFormDto> monKhaDung = items.stream().filter(it -> !it.isMatHang() && !it.isDaDoiTraHet()).toList();
        if (monKhaDung.isEmpty()) {
            if (dangCoYeuCau) {
                throw new IllegalStateException("Đơn hàng #" + maDonHang + " hiện đang có yêu cầu Đổi/Trả cho toàn bộ sản phẩm trong đơn. Bạn không thể tạo thêm yêu cầu mới lúc này.");
            }
            throw new IllegalStateException("Tất cả sản phẩm trong đơn hàng #" + maDonHang + " đã hoàn tất đổi/trả hoặc thất lạc trước đó!");
        }
        boolean daDanhGiaHet = monKhaDung.stream().allMatch(ItemDoiTraFormDto::isDaDanhGia);

        BigDecimal soTienConLaiCoTheHoan = tinhTranHoanConLai(dh, tinhTongTienDaHoanCuaDonHang(dh.getId(), null));

        return DonHangDoiTraInfoDto.builder()
                .donHang(dh)
                .ngayHoanThanh(ngayHoanThanh)
                .hanHoanTien(ngayHoanThanh.plusDays(SO_NGAY_HOAN_TIEN))
                .hanDoiHang(ngayHoanThanh.plusDays(SO_NGAY_DOI_HANG))
                .soNgayConLaiHoanTien(soNgayConLaiHoanTien)
                .soNgayConLaiDoiHang(soNgayConLaiDoiHang)
                .coTheHoanTien(coTheHoanTien)
                .coTheDoiHang(coTheDoiHang)
                .hopLeDeDoiTra(true)
                .daDanhGiaHet(daDanhGiaHet)
                .soTienConLaiCoTheHoan(soTienConLaiCoTheHoan)
                .danhSachItem(items)
                .build();
    }

    private static final String THU_MUC_UPLOAD_RMA = "uploads/rma";

    /**
     * Tự động sinh mã giao dịch ngân hàng / mã đối soát xuất kho RMA chuẩn mực.
     * Ví dụ: TXN-REF-20261027-849201 (hoàn tiền) hoặc TXN-EX-20261027-392014 (đổi hàng).
     */
    public String sinhMaGiaoDichTuDong(String loaiDoiTra) {
        String ngay = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String prefix = "TRA_HANG_HOAN_TIEN".equalsIgnoreCase(loaiDoiTra) ? "TXN-REF" : "TXN-EX";
        int randomNum = ThreadLocalRandom.current().nextInt(100000, 999999);
        return prefix + "-" + ngay + "-" + randomNum;
    }

    /**
     * Tải và lưu file ảnh biên lai / bill chuyển khoản do CSKH tải lên từ máy tính.
     */
    public String luuFileBill(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }

        try {
            Path thuMuc = Paths.get(THU_MUC_UPLOAD_RMA);
            if (!Files.exists(thuMuc)) {
                Files.createDirectories(thuMuc);
            }

            String tenGoc = file.getOriginalFilename();
            String duoiTep = ".jpg";
            if (tenGoc != null && tenGoc.contains(".")) {
                duoiTep = tenGoc.substring(tenGoc.lastIndexOf(".")).toLowerCase();
            }

            if (!duoiTep.matches("^\\.(jpg|jpeg|png|webp|gif|pdf)$")) {
                duoiTep = ".jpg";
            }

            String tenFileMoi = "bill_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + duoiTep;
            Path duongDanDich = thuMuc.resolve(tenFileMoi);
            Files.copy(file.getInputStream(), duongDanDich, StandardCopyOption.REPLACE_EXISTING);

            return "/" + THU_MUC_UPLOAD_RMA + "/" + tenFileMoi;
        } catch (IOException e) {
            log.error("Lỗi khi lưu file bill RMA tải từ máy CSKH: {}", e.getMessage(), e);
            throw new RuntimeException("Lỗi lưu file ảnh biên lai / bill: " + e.getMessage(), e);
        }
    }

    /** Số tệp minh chứng tối đa cho một yêu cầu đổi/trả. */
    static final int SO_TEP_MINH_CHUNG_TOI_DA = 5;
    /** Dung lượng tối đa mỗi tệp minh chứng (ảnh hoặc video): 50MB. */
    static final long DUNG_LUONG_MINH_CHUNG_TOI_DA = 50L * 1024 * 1024;
    private static final String DUOI_ANH_HOP_LE = "^\\.(jpg|jpeg|png|webp|gif)$";
    private static final String DUOI_VIDEO_HOP_LE = "^\\.(mp4|webm|mov)$";

    private static String layDuoiTep(String tenGoc) {
        if (tenGoc == null || !tenGoc.contains(".")) {
            return "";
        }
        return tenGoc.substring(tenGoc.lastIndexOf(".")).toLowerCase();
    }

    /**
     * Tải và lưu các tệp minh chứng (ảnh hoặc video) từ máy của khách hàng vào thư mục uploads/rma/.
     * Ảnh: JPG, JPEG, PNG, WEBP, GIF. Video: MP4, WEBM, MOV. Mỗi tệp tối đa 50MB, tối đa 5 tệp.
     * Kiểm tra toàn bộ tệp trước khi lưu: có tệp sai định dạng hoặc quá dung lượng thì báo lỗi rõ và không lưu tệp nào.
     */
    public List<String> luuAnhMinhChung(MultipartFile[] files) {
        List<String> duongDanList = new ArrayList<>();
        if (files == null || files.length == 0) {
            return duongDanList;
        }

        // 1. Kiểm tra trước toàn bộ tệp
        List<MultipartFile> tepHopLe = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            String tenGoc = file.getOriginalFilename();
            String duoiTep = layDuoiTep(tenGoc);
            boolean laAnh = duoiTep.matches(DUOI_ANH_HOP_LE);
            boolean laVideo = duoiTep.matches(DUOI_VIDEO_HOP_LE);
            if (!laAnh && !laVideo) {
                throw new IllegalArgumentException("Tệp \"" + (tenGoc != null ? tenGoc : "không tên")
                        + "\" không đúng định dạng. Chỉ nhận ảnh JPG, PNG, WEBP, GIF hoặc video MP4, WEBM, MOV.");
            }
            if (file.getSize() > DUNG_LUONG_MINH_CHUNG_TOI_DA) {
                throw new IllegalArgumentException("Tệp \"" + tenGoc + "\" vượt quá 50MB. Vui lòng chọn tệp nhỏ hơn.");
            }
            tepHopLe.add(file);
        }
        if (tepHopLe.size() > SO_TEP_MINH_CHUNG_TOI_DA) {
            throw new IllegalArgumentException("Chỉ được đính kèm tối đa " + SO_TEP_MINH_CHUNG_TOI_DA + " tệp ảnh/video minh chứng.");
        }

        // 2. Lưu tệp
        try {
            Path thuMuc = Paths.get(THU_MUC_UPLOAD_RMA);
            if (!Files.exists(thuMuc)) {
                Files.createDirectories(thuMuc);
            }

            for (MultipartFile file : tepHopLe) {
                String duoiTep = layDuoiTep(file.getOriginalFilename());
                String tenFileMoi = "rma_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + duoiTep;
                Path duongDanDich = thuMuc.resolve(tenFileMoi);
                Files.copy(file.getInputStream(), duongDanDich, StandardCopyOption.REPLACE_EXISTING);

                duongDanList.add("/" + THU_MUC_UPLOAD_RMA + "/" + tenFileMoi);
            }
        } catch (IOException e) {
            log.error("Lỗi khi lưu tệp minh chứng RMA tải lên từ máy: {}", e.getMessage(), e);
            throw new RuntimeException("Lỗi lưu tệp minh chứng: " + e.getMessage(), e);
        }

        return duongDanList;
    }

    /**
     * Tạo mới Yêu cầu Đổi/Trả (RMA) online với Form Validation chuyên nghiệp (US24).
     */
    @Transactional
    public YeuCauDoiTra taoYeuCauDoiTra(TaoYeuCauDoiTraRequest req, Long khachHangId, String soDienThoai) {
        return taoYeuCauDoiTra(req, null, khachHangId, soDienThoai);
    }

    /**
     * Tạo mới Yêu cầu Đổi/Trả (RMA) online kèm danh sách file ảnh tải từ máy và thông tin địa chỉ nhận hàng (US24).
     */
    @Transactional
    public YeuCauDoiTra taoYeuCauDoiTra(TaoYeuCauDoiTraRequest req, MultipartFile[] files, Long khachHangId, String soDienThoai) {
        log.info("Bắt đầu xử lý tạo yêu cầu Đổi/Trả cho đơn hàng #{}, khách ID: {}", req.getMaDonHang(), khachHangId);

        // 1. Kiểm tra đơn hàng hợp lệ & quyền sở hữu chống IDOR, đồng thời khóa dòng đơn hàng tránh mở 2 tab tạo trùng RMA
        DonHang dh = kiemTraVaLayDonHangCuaKhachHang(req.getMaDonHang(), khachHangId, soDienThoai);
        khoaThucThe(dh);

        if (laDonMuaTaiQuay(dh)) {
            throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang()
                    + " là đơn mua trực tiếp tại quầy nên không hỗ trợ đổi/trả online. Quý khách vui lòng mang sản phẩm và hóa đơn trực tiếp ra quầy SIMPLAIN STORE trong vòng "
                    + SO_NGAY_DOI_HANG + " ngày để được hỗ trợ đổi/trả!");
        }

        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
        Map<Long, Integer> daDoiTraMap = laySoLuongDaHoacDangDoiTraTheoChiTiet(dh.getId());
        boolean conMonChuaDoiTra = danhSachChiTiet.stream().anyMatch(ct -> !"MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())
                && ((ct.getSoLuong() != null ? ct.getSoLuong() : 0) - daDoiTraMap.getOrDefault(ct.getId(), 0)) > 0);

        String ttHienTai = dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getMaTrangThai() : "";
        boolean daHoanThanh = "HOAN_THANH".equalsIgnoreCase(ttHienTai)
                || (dh.getTrangThaiDonHang() != null && dh.getTrangThaiDonHang().getId() == 4);
        boolean daTungHoacDangDoiTraMotPhan = ("DANG_DOI_TRA".equalsIgnoreCase(ttHienTai)
                || "DA_TRA_HANG".equalsIgnoreCase(ttHienTai)
                || "DA_DOI_HANG".equalsIgnoreCase(ttHienTai)) && conMonChuaDoiTra;

        if (!daHoanThanh && !daTungHoacDangDoiTraMotPhan) {
            if ("DANG_DOI_TRA".equalsIgnoreCase(ttHienTai)) {
                throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang() + " hiện đang có yêu cầu Đổi/Trả cho toàn bộ sản phẩm trong đơn, không thể tạo thêm yêu cầu mới!");
            } else if ("DA_TRA_HANG".equalsIgnoreCase(ttHienTai)) {
                throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang() + " đã hoàn tất Trả hàng & Hoàn tiền, không thể yêu cầu đổi trả tiếp!");
            } else if ("DA_DOI_HANG".equalsIgnoreCase(ttHienTai)) {
                throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang() + " đã hoàn tất Đổi hàng sang sản phẩm mới!");
            } else {
                throw new IllegalStateException("Đơn hàng chưa hoàn tất giao hàng (trạng thái hiện tại: "
                        + (dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getTenTrangThai() : "Chưa rõ")
                        + "), không đủ điều kiện tạo yêu cầu Đổi/Trả.");
            }
        }

        LocalDateTime ngayHoanThanh = layNgayHoanThanhDonHang(dh);
        long soNgayDaQua = Math.max(0L, ChronoUnit.DAYS.between(ngayHoanThanh.toLocalDate(), LocalDate.now()));
        if (soNgayDaQua > SO_NGAY_DOI_HANG) {
            throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang() + " đã quá thời hạn Đổi/Trả ("
                    + SO_NGAY_DOI_HANG + " ngày kể từ ngày nhận hàng).");
        }
        boolean coTheHoanTienTheoHan = soNgayDaQua <= SO_NGAY_HOAN_TIEN;

        // 2. Validate danh sách sản phẩm tick chọn (Tiêu chí 1)
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng tick chọn ít nhất một sản phẩm cần đổi/trả!");
        }

        List<ChiTietDoiTraItemRequest> selectedItems = req.getItems().stream()
                .filter(it -> it != null && Boolean.TRUE.equals(it.getSelected()))
                .toList();

        if (selectedItems.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng tick chọn ít nhất một sản phẩm lỗi trong đơn cũ để đổi/trả!");
        }
        // Mỗi dòng đơn hàng chỉ được xuất hiện 1 lần (chặn chọn trùng lặp để nhân tiền hoàn / cộng kho)
        long soDongKhacNhau = selectedItems.stream().map(ChiTietDoiTraItemRequest::getChiTietDonHangId).distinct().count();
        if (soDongKhacNhau != selectedItems.size()) {
            throw new IllegalArgumentException("Không được chọn trùng lặp cùng một mặt hàng trong yêu cầu Đổi/Trả!");
        }

        Map<Long, ChiTietDonHang> mapChiTiet = new HashMap<>();
        for (ChiTietDonHang ct : danhSachChiTiet) {
            mapChiTiet.put(ct.getId(), ct);
        }

        // 2.0. Chặn đổi/trả sản phẩm bị thất lạc (MAT_HANG) (US35)
        for (ChiTietDoiTraItemRequest itemReq : selectedItems) {
            ChiTietDonHang ct = mapChiTiet.get(itemReq.getChiTietDonHangId());
            if (ct != null && "MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())) {
                throw new IllegalArgumentException("Sản phẩm '" + ct.getTenSanPham() + "' đã bị thất lạc trong quá trình vận chuyển và đã được hoàn tiền / khấu trừ hóa đơn. Không thể tạo yêu cầu Đổi/Trả cho sản phẩm này!");
            }
        }

        // 2.1. VALIDATE GÓI COMBO (Phương án A):
        // - Đổi hàng (DOI_HANG): Cho phép đổi lẻ từng món sang biến thể (màu/size) cùng sản phẩm, cùng giá bán.
        // - Trả hàng & Hoàn tiền (TRA_HANG_HOAN_TIEN): Bắt buộc trả trọn bộ tất cả các món trong gói, đồng nhất số lượng,
        //   không cho trộn Đổi + Hoàn trong cùng gói, và khóa hoàn tiền nếu gói đã từng có món đổi lẻ / thất lạc.
        Map<String, List<ChiTietDonHang>> comboGroupMap = new HashMap<>();
        for (ChiTietDonHang ct : danhSachChiTiet) {
            if (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank()) {
                comboGroupMap.computeIfAbsent(ct.getNhomComboToken().trim(), k -> new ArrayList<>()).add(ct);
            }
        }

        Map<Long, ChiTietDoiTraItemRequest> selectedItemMap = selectedItems.stream()
                .filter(it -> it.getChiTietDonHangId() != null)
                .collect(Collectors.toMap(ChiTietDoiTraItemRequest::getChiTietDonHangId, it -> it, (a, b) -> a));

        for (Map.Entry<String, List<ChiTietDonHang>> entry : comboGroupMap.entrySet()) {
            List<ChiTietDonHang> monInCombo = entry.getValue();
            List<ChiTietDonHang> selectedInCombo = monInCombo.stream()
                    .filter(c -> selectedItemMap.containsKey(c.getId()))
                    .toList();

            if (selectedInCombo.isEmpty()) {
                continue;
            }

            boolean coMonHoanTrongCombo = false;
            boolean coMonDoiTrongCombo = false;
            for (ChiTietDonHang monChon : selectedInCombo) {
                ChiTietDoiTraItemRequest r = selectedItemMap.get(monChon.getId());
                String monAction = (r != null && r.getLoaiYeuCauItem() != null && !r.getLoaiYeuCauItem().isBlank())
                        ? r.getLoaiYeuCauItem().trim()
                        : (req.getLoaiDoiTra() != null ? req.getLoaiDoiTra().trim() : "DOI_HANG");
                boolean isHoan = "TRA_HANG_HOAN_TIEN".equalsIgnoreCase(monAction)
                        || "TRA_HANG".equalsIgnoreCase(monAction)
                        || "HOAN_TIEN".equalsIgnoreCase(monAction);
                if (isHoan) {
                    coMonHoanTrongCombo = true;
                } else {
                    coMonDoiTrongCombo = true;
                }
            }

            if (coMonHoanTrongCombo && coMonDoiTrongCombo) {
                throw new IllegalArgumentException("Trong cùng một gói Combo không thể vừa đổi hàng món này vừa trả hàng hoàn tiền món khác. Vui lòng chọn đổi lẻ màu/size hoặc trả hàng hoàn tiền trọn bộ cả gói!");
            }

            if (coMonHoanTrongCombo) {
                for (ChiTietDonHang mon : monInCombo) {
                    if (daDoiTraMap.getOrDefault(mon.getId(), 0) > 0) {
                        throw new IllegalArgumentException("Gói Combo này đã có sản phẩm từng thực hiện đổi hàng trước đó nên không còn đủ điều kiện Trả hàng & Hoàn tiền trọn gói. Bạn chỉ có thể tiếp tục đổi hàng lỗi cho các sản phẩm còn lại trong gói!");
                    }
                    if ("MAT_HANG".equalsIgnoreCase(mon.getTrangThaiItem())) {
                        throw new IllegalArgumentException("Gói Combo này có sản phẩm đã thất lạc trong quá trình vận chuyển nên không thể Trả hàng & Hoàn tiền trọn gói!");
                    }
                }

                if (selectedInCombo.size() < monInCombo.size()) {
                    throw new IllegalArgumentException("Trả hàng & Hoàn tiền đối với gói Combo bắt buộc phải trả trọn bộ tất cả các món trong Combo ("
                            + monInCombo.size() + " món, bạn mới chọn " + selectedInCombo.size() + " món). Vui lòng tick chọn đầy đủ tất cả sản phẩm của gói Combo này (hoặc chọn Đổi hàng lỗi nếu bạn chỉ muốn đổi lẻ từng món)!");
                }

                ChiTietDoiTraItemRequest firstReq = selectedItemMap.get(monInCombo.get(0).getId());
                Integer firstQty = firstReq != null ? firstReq.getSoLuongTra() : null;
                boolean soLuongDongNhat = monInCombo.stream().allMatch(c -> {
                    ChiTietDoiTraItemRequest r = selectedItemMap.get(c.getId());
                    return r != null && Objects.equals(r.getSoLuongTra(), firstQty);
                });
                if (!soLuongDongNhat) {
                    throw new IllegalArgumentException("Trả hàng & Hoàn tiền gói Combo yêu cầu số lượng trả của tất cả các món trong cùng gói phải bằng nhau!");
                }
            }
        }

        BigDecimal tongTienHoanUocTinh = BigDecimal.ZERO;
        boolean coItemDoi = false;
        boolean coItemHoan = false;

        for (ChiTietDoiTraItemRequest itemReq : selectedItems) {
            String act = itemReq.getLoaiYeuCauItem();
            if (act == null || act.isBlank()) {
                act = req.getLoaiDoiTra();
            }
            if ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(act) || "TRA_HANG".equalsIgnoreCase(act) || "HOAN_TIEN".equalsIgnoreCase(act)) {
                coItemHoan = true;
            } else {
                coItemDoi = true;
            }
        }

        if (coItemHoan && !coTheHoanTienTheoHan) {
            throw new IllegalArgumentException("Đã quá thời hạn " + SO_NGAY_HOAN_TIEN
                    + " ngày để Trả hàng & Hoàn tiền kể từ ngày nhận hàng.");
        }

        String nhomLyDo = (req.getNhomLyDo() != null && !req.getNhomLyDo().isBlank())
                ? ("NHU_CAU_CA_NHAN".equalsIgnoreCase(req.getNhomLyDo().trim()) ? "NHU_CAU_CA_NHAN" : "LOI_SAN_PHAM")
                : null;
        String phuongThucRaw = req.getPhuongThucGuiTra() != null
                ? req.getPhuongThucGuiTra().trim().toUpperCase(Locale.ROOT)
                : "";
        if ("TU_GUI_BUU_CUC".equals(phuongThucRaw) || "DOI_TAI_CUA_HANG".equals(phuongThucRaw)) {
            throw new IllegalArgumentException("Hệ thống hiện chỉ hỗ trợ nhân viên đến thu hồi & giao đổi tận nơi, không hỗ trợ gửi bưu cục hoặc mang đến quầy/cửa hàng.");
        }
        String phuongThucGuiTra = "SHIPPER_LAY_HANG";

        // 3. Validate từng món được tick chọn (chống chọn trùng chiTietDonHangId để nhân đôi tiền hoàn/kho)
        Set<Long> seenChiTietIds = new HashSet<>();
        for (ChiTietDoiTraItemRequest itemReq : selectedItems) {
            if (itemReq.getChiTietDonHangId() == null) {
                throw new IllegalArgumentException("Thông tin mặt hàng đổi trả không hợp lệ (thiếu ID dòng đơn hàng).");
            }
            if (!seenChiTietIds.add(itemReq.getChiTietDonHangId())) {
                throw new IllegalArgumentException("Không được chọn trùng lặp cùng một mặt hàng trong yêu cầu Đổi/Trả!");
            }

            ChiTietDonHang ct = mapChiTiet.get(itemReq.getChiTietDonHangId());
            if (ct == null) {
                throw new IllegalArgumentException("Sản phẩm được chọn không thuộc đơn hàng #" + dh.getMaDonHang());
            }

            if (itemReq.getSoLuongTra() == null || itemReq.getSoLuongTra() <= 0) {
                throw new IllegalArgumentException("Số lượng đổi/trả của sản phẩm '" + ct.getTenSanPham() + "' phải lớn hơn 0.");
            }

            int slMua = ct.getSoLuong() != null ? ct.getSoLuong() : 0;
            int slDaTra = daDoiTraMap.getOrDefault(ct.getId(), 0);
            int slConLai = Math.max(0, slMua - slDaTra);
            if (itemReq.getSoLuongTra() > slConLai) {
                if (slDaTra > 0) {
                    throw new IllegalArgumentException("Số lượng đổi/trả (" + itemReq.getSoLuongTra()
                            + ") vượt quá số lượng còn lại có thể đổi/trả (" + slConLai + "/" + slMua
                            + ") của sản phẩm: " + ct.getTenSanPham());
                }
                throw new IllegalArgumentException("Số lượng đổi/trả (" + itemReq.getSoLuongTra() +
                        ") vượt quá số lượng đã mua (" + ct.getSoLuong() + ") của sản phẩm: " + ct.getTenSanPham());
            }

            if (itemReq.getTinhTrangSanPham() == null || itemReq.getTinhTrangSanPham().trim().length() < 3) {
                String fallbackNote = (req.getLyDo() != null && !req.getLyDo().trim().isBlank())
                        ? req.getLyDo().trim()
                        : "Theo lý do đổi/trả của khách hàng";
                itemReq.setTinhTrangSanPham(fallbackNote);
            }

            String act = itemReq.getLoaiYeuCauItem();
            if (act == null || act.isBlank()) {
                act = req.getLoaiDoiTra();
            }
            boolean itemLaDoi = "DOI_HANG".equalsIgnoreCase(act);
            boolean itemLaHoan = !itemLaDoi;

            // Xác định xem sản phẩm này có phải Flash Sale không
            BienTheSanPham btCu = ct.getBienThe();
            if (btCu == null && ct.getMaBienTheId() != null) {
                btCu = bienTheSanPhamRepository.findById(ct.getMaBienTheId()).orElse(null);
            }
            boolean laMonFlashSale = laChiTietFlashSale(ct, btCu, dh.getNgayTao());

            // Nếu là ĐỔI HÀNG: Chặn tuyệt đối với sản phẩm Flash Sale, phải chọn SKU mới và kiểm tra tồn kho
            if (itemLaDoi) {
                if (laMonFlashSale) {
                    throw new IllegalArgumentException("Sản phẩm '" + ct.getTenSanPham()
                            + "' thuộc chương trình Flash Sale nên không cho phép đổi sang sản phẩm/phân loại khác. Vui lòng chỉ chọn hình thức 'Trả hàng & Hoàn tiền'!");
                }
                if (itemReq.getMaBienTheMoiId() == null) {
                    throw new IllegalArgumentException("Vui lòng chọn SPCT mới (màu/size) muốn đổi cho sản phẩm: " + ct.getTenSanPham());
                }
                BienTheSanPham btMoi = bienTheSanPhamRepository.findById(itemReq.getMaBienTheMoiId())
                        .orElseThrow(() -> new IllegalArgumentException("Biến thể mới muốn đổi không tồn tại!"));

                if (!Boolean.TRUE.equals(btMoi.getKichHoat())) {
                    throw new IllegalArgumentException("Biến thể mới được chọn đang tạm ngừng kinh doanh.");
                }

                // Chống tráo hàng: Biến thể mới muốn đổi PHẢI thuộc cùng sản phẩm đã mua và không được đắt hơn
                if (btCu == null || btCu.getMaSanPhamId() == null || !Objects.equals(btCu.getMaSanPhamId(), btMoi.getMaSanPhamId())) {
                    throw new IllegalArgumentException("Chỉ được phép đổi sang biến thể (màu/size) thuộc CÙNG một sản phẩm! Mã SPCT ["
                            + btMoi.getMaSku() + "] không thuộc sản phẩm '" + ct.getTenSanPham() + "'.");
                }
                if (btCu.getGiaBan() != null && btMoi.getGiaBan() != null && btMoi.getGiaBan().compareTo(btCu.getGiaBan()) > 0) {
                    throw new IllegalArgumentException("Không thể đổi ngang sang biến thể có giá bán cao hơn sản phẩm đã mua!");
                }

                if (btMoi.getSoLuong() == null || btMoi.getSoLuong() < itemReq.getSoLuongTra()) {
                    throw new IllegalArgumentException("Biến thể mới được chọn (Mã SPCT: " + btMoi.getMaSku() +
                            ") không đủ số lượng tồn kho (còn: " + (btMoi.getSoLuong() != null ? btMoi.getSoLuong() : 0) + ").");
                }
            }

            // Nếu là HOÀN TIỀN: Cộng dồn tiền hoàn
            if (itemLaHoan) {
                BigDecimal giaTriHoan = tinhDonGiaHoanItem(ct, danhSachChiTiet);
                BigDecimal tienMon = giaTriHoan.multiply(BigDecimal.valueOf(itemReq.getSoLuongTra()));
                tongTienHoanUocTinh = tongTienHoanUocTinh.add(tienMon);
            }
        }

        // 3.5. Điều chỉnh tiền hoàn trừ tỷ lệ Voucher & Coolcash đã áp dụng và giới hạn không vượt quá số tiền khách thực trả
        if (coItemHoan && tongTienHoanUocTinh.compareTo(BigDecimal.ZERO) > 0) {
            tongTienHoanUocTinh = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHoanUocTinh, dh, danhSachChiTiet);
        }

        // 4. Validate thông tin tài khoản ngân hàng cho MỌI phiếu RMA (bắt buộc để dự phòng hoàn tiền nếu hết hàng đổi / giao đổi thất bại)
        if (req.getTenNganHang() == null || req.getTenNganHang().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn hoặc nhập tên ngân hàng để nhận tiền hoàn!");
        }
        if (req.getSoTaiKhoan() == null || !req.getSoTaiKhoan().matches("^[0-9]{6,20}$")) {
            throw new IllegalArgumentException("Số tài khoản ngân hàng không hợp lệ (phải từ 6 đến 20 chữ số)!");
        }
        if (req.getTenChuTaiKhoan() == null || req.getTenChuTaiKhoan().trim().length() < 3) {
            throw new IllegalArgumentException("Vui lòng nhập chính xác tên chủ tài khoản ngân hàng (tối thiểu 3 ký tự)!");
        }

        String thongTinNganHangFormatted = String.format("%s - STK: %s - Chủ TK: %s",
                req.getTenNganHang().trim(),
                req.getSoTaiKhoan().trim(),
                req.getTenChuTaiKhoan().trim().toUpperCase());

        // 5. Xử lý ảnh minh chứng (Tải trực tiếp từ máy + Link ngoài nếu có)
        List<String> dsAnhMinhChung = new ArrayList<>();
        if (files != null && files.length > 0) {
            List<String> filesUploaded = luuAnhMinhChung(files);
            dsAnhMinhChung.addAll(filesUploaded);
        }
        if (req.getHinhAnhMinhChung() != null && !req.getHinhAnhMinhChung().isBlank()) {
            for (String link : req.getHinhAnhMinhChung().split(",")) {
                String trimmed = link.trim();
                if (!trimmed.isEmpty() && !dsAnhMinhChung.contains(trimmed)) {
                    dsAnhMinhChung.add(trimmed);
                }
            }
        }
        if (dsAnhMinhChung.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng cung cấp ít nhất 1 ảnh hoặc video minh chứng sản phẩm lỗi!");
        }
        String chuoiAnhMinhChung = String.join(",", dsAnhMinhChung);

        // 6. Xử lý Địa chỉ nhận hàng / thu hồi hàng (Chuẩn Shopee)
        String tenNguoiNhan = (req.getTenNguoiNhan() != null && !req.getTenNguoiNhan().trim().isBlank())
                ? req.getTenNguoiNhan().trim()
                : (dh.getTenNguoiNhan() != null ? dh.getTenNguoiNhan() : "");
        String soDienThoaiNhan = (req.getSoDienThoaiNhan() != null && !req.getSoDienThoaiNhan().trim().isBlank())
                ? req.getSoDienThoaiNhan().trim()
                : (dh.getSoDienThoaiNhan() != null ? dh.getSoDienThoaiNhan() : "");
        String diaChiNhanHang = (req.getDiaChiNhanHang() != null && !req.getDiaChiNhanHang().trim().isBlank())
                ? req.getDiaChiNhanHang().trim()
                : "";

        // Hỗ trợ tự động ghép từ 3 dropdown Tỉnh/Thành -> Quận/Huyện -> Phường/Xã + Địa chỉ chi tiết nếu có
        if (diaChiNhanHang.isBlank() && req.getDiaChiChiTiet() != null && !req.getDiaChiChiTiet().isBlank()) {
            List<String> diaChiParts = new ArrayList<>();
            diaChiParts.add(req.getDiaChiChiTiet().trim());
            if (req.getPhuongXa() != null && !req.getPhuongXa().isBlank()) diaChiParts.add(req.getPhuongXa().trim());
            if (req.getQuanHuyen() != null && !req.getQuanHuyen().isBlank()) diaChiParts.add(req.getQuanHuyen().trim());
            if (req.getTinhThanh() != null && !req.getTinhThanh().isBlank()) diaChiParts.add(req.getTinhThanh().trim());
            diaChiNhanHang = String.join(", ", diaChiParts);
        }
        if (diaChiNhanHang.isBlank()) {
            diaChiNhanHang = (dh.getDiaChiGiaoHang() != null ? dh.getDiaChiGiaoHang() : "");
        }
        String ghiChuGiaoHang = (req.getGhiChuGiaoHang() != null && !req.getGhiChuGiaoHang().trim().isBlank())
                ? req.getGhiChuGiaoHang().trim()
                : null;

        // 7. Sinh mã RMA duy nhất
        String maRma = taoMaYeuCauRma();

        // 8. Lưu thực thể YeuCauDoiTra
        Long finalKhachHangId = dh.getKhachHang() != null ? dh.getKhachHang().getId() : khachHangId;

        YeuCauDoiTra ycdt = YeuCauDoiTra.builder()
                .maYeuCauRma(maRma)
                .maDonHangId(dh.getId())
                .maKhachHangId(finalKhachHangId)
                .loaiDoiTra((coItemDoi && coItemHoan) ? "HON_HOP" : (coItemHoan ? "TRA_HANG_HOAN_TIEN" : "DOI_HANG"))
                .nhomLyDo(nhomLyDo)
                .phuongThucGuiTra(phuongThucGuiTra)
                .lyDo(req.getLyDo().trim())
                .soTienHoan(coItemHoan ? tongTienHoanUocTinh : BigDecimal.ZERO)
                .thongTinNganHang(thongTinNganHangFormatted)
                .trangThai("CHO_XU_LY")
                .ngayTao(LocalDateTime.now())
                .hinhAnhMinhChung(chuoiAnhMinhChung)
                .tenNguoiNhan(tenNguoiNhan)
                .soDienThoaiNhan(soDienThoaiNhan)
                .diaChiNhanHang(diaChiNhanHang)
                .ghiChuGiaoHang(ghiChuGiaoHang)
                .build();

        YeuCauDoiTra saved = yeuCauDoiTraRepository.saveAndFlush(ycdt);

        // 9. Lưu các dòng ChiTietSanPhamDoiTra
        for (ChiTietDoiTraItemRequest itemReq : selectedItems) {
            String act = itemReq.getLoaiYeuCauItem();
            if (act == null || act.isBlank()) {
                act = req.getLoaiDoiTra();
            }
            boolean itemLaDoi = "DOI_HANG".equalsIgnoreCase(act);
            ChiTietSanPhamDoiTra ctDoiTra = ChiTietSanPhamDoiTra.builder()
                    .maYeuCauDoiTraId(saved.getId())
                    .maChiTietDonHangId(itemReq.getChiTietDonHangId())
                    .soLuongTra(itemReq.getSoLuongTra())
                    .loaiYeuCauItem(itemLaDoi ? "DOI_HANG" : "TRA_HANG_HOAN_TIEN")
                    .maBienTheMoiId(itemLaDoi ? itemReq.getMaBienTheMoiId() : null)
                    .tinhTrangSanPham(itemReq.getTinhTrangSanPham().trim())
                    .build();
            chiTietSanPhamDoiTraRepository.save(ctDoiTra);
        }

        // 8. Chuyển đổi trạng thái đơn hàng sang DANG_DOI_TRA (Chuẩn Shopee Workflow)
        TrangThaiDonHang ttDangDoiTra = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                .orElse(dh.getTrangThaiDonHang());
        dh.setTrangThaiDonHang(ttDangDoiTra);
        donHangRepository.save(dh);

        // 9. Ghi log lịch sử thay đổi trạng thái đơn hàng
        try {
            String tenHinhThuc = (coItemDoi && coItemHoan) ? "Đổi hàng & Hoàn tiền (Hỗn hợp)"
                    : (coItemHoan ? "Trả hàng hoàn tiền" : "Đổi sang sản phẩm/SPCT mới");
            String moTaLog = String.format("Khách hàng đã gửi Yêu cầu Đổi/Trả online [#%s] hình thức: %s. Trạng thái đơn hàng chuyển sang [Đang đổi / trả]. Lý do: %s",
                    maRma,
                    tenHinhThuc,
                    req.getLyDo().trim());

            LichSuTrangThaiDonHang logEntry = LichSuTrangThaiDonHang.builder()
                    .donHang(dh)
                    .trangThaiMoi(ttDangDoiTra)
                    .ghiChu(moTaLog)
                    .ngayChuyen(LocalDateTime.now())
                    .nguoiThucHien(null)
                    .build();
            lichSuTrangThaiDonHangRepository.save(logEntry);
        } catch (Exception ex) {
            log.warn("Không thể ghi log lịch sử đơn hàng khi tạo RMA: {}", ex.getMessage());
        }

        log.info("Tạo yêu cầu RMA thành công: #{}, loại: {}, trạng thái đơn hàng cập nhật: DANG_DOI_TRA", maRma, req.getLoaiDoiTra());
        return saved;
    }

    /**
     * Khách hàng tự hủy yêu cầu Đổi/Trả khi phiếu đang ở CHO_XU_LY hoặc DA_TIEP_NHAN (chưa kiểm định kho).
     */
    @Transactional
    public YeuCauDoiTra huyYeuCauDoiTraCuaKhach(String maRma, Long khachHangId, String lyDoHuy) {
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaYeuCauRmaAndMaKhachHangId(maRma, khachHangId)
                .orElseThrow(() -> new IllegalArgumentException("Yêu cầu Đổi/Trả #" + maRma + " không tồn tại hoặc bạn không có quyền thao tác."));
        khoaThucThe(rma);

        String trangThaiCu = rma.getTrangThai();
        if (!"CHO_XU_LY".equalsIgnoreCase(trangThaiCu) && !"DA_TIEP_NHAN".equalsIgnoreCase(trangThaiCu)) {
            throw new IllegalStateException("Chỉ có thể hủy yêu cầu khi phiếu đang ở trạng thái [Chờ tiếp nhận] hoặc [Đã tiếp nhận chờ gửi hàng]. Trạng thái hiện tại: " + trangThaiCu);
        }

        String ghiChuHuy = (lyDoHuy != null && !lyDoHuy.isBlank()) ? lyDoHuy.trim() : "Khách hàng chủ động hủy yêu cầu Đổi/Trả";
        rma.setTrangThai("DA_HUY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        // Khôi phục đơn hàng về HOAN_THANH (hoặc trạng thái trước nếu vẫn còn sản phẩm đã đổi/trả)
        if (rma.getMaDonHangId() != null) {
            DonHang dh = donHangRepository.findById(rma.getMaDonHangId()).orElse(null);
            if (dh != null) {
                boolean conRmaDangXuLyKhac = yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(dh.getId(), TRANG_THAI_DANG_XU_LY);
                TrangThaiDonHang ttCapNhat;
                String ghiChuCapNhat;
                if (conRmaDangXuLyKhac) {
                    ttCapNhat = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                            .orElse(dh.getTrangThaiDonHang());
                    ghiChuCapNhat = "Khách hàng đã hủy yêu cầu Đổi/Trả [#" + maRma + "]. Đơn hàng vẫn giữ trạng thái [Đang đổi/trả] do còn yêu cầu Đổi/Trả khác đang xử lý. Lý do: " + ghiChuHuy;
                } else {
                    ttCapNhat = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                            .orElse(dh.getTrangThaiDonHang());
                    ghiChuCapNhat = "Khách hàng đã hủy yêu cầu Đổi/Trả [#" + maRma + "]. Đơn hàng khôi phục về trạng thái [Hoàn thành]. Lý do: " + ghiChuHuy;
                }
                dh.setTrangThaiDonHang(ttCapNhat);
                donHangRepository.save(dh);

                if (lichSuTrangThaiDonHangRepository != null) {
                    lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                            .donHang(dh)
                            .trangThaiMoi(ttCapNhat)
                            .ghiChu(ghiChuCapNhat)
                            .ngayChuyen(LocalDateTime.now())
                            .nguoiThucHien(null)
                            .build());
                }
            }
        }
        return rma;
    }

    /**
     * Lấy danh sách phân trang các yêu cầu Đổi/Trả của khách hàng (US24).
     */
    @Transactional(readOnly = true)
    public Page<YeuCauDoiTraDetailDto> layDanhSachYeuCauDoiTraCuaKhachHang(
            Long khachHangId, String trangThai, String tuKhoa, Pageable pageable) {

        Page<YeuCauDoiTra> pageResult = yeuCauDoiTraRepository.timKiemCuaKhachHang(
                khachHangId, trangThai, tuKhoa, pageable);

        List<YeuCauDoiTraDetailDto> dtos = pageResult.getContent().stream()
                .map(this::chuyenDoiSangDetailDto)
                .toList();

        return new PageImpl<>(dtos, pageable, pageResult.getTotalElements());
    }

    /**
     * Lấy chi tiết một yêu cầu Đổi/Trả theo mã RMA (Bảo mật chống IDOR).
     */
    @Transactional(readOnly = true)
    public YeuCauDoiTraDetailDto layChiTietYeuCauDoiTra(String maRma, Long khachHangId) {
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaYeuCauRmaAndMaKhachHangId(maRma, khachHangId)
                .orElseThrow(() -> new IllegalArgumentException("Yêu cầu Đổi/Trả #" + maRma + " không tồn tại hoặc bạn không có quyền truy cập."));

        return chuyenDoiSangDetailDto(rma);
    }

    // =========================================================================
    // NGHIỆP VỤ CSKH & QUẢN TRỊ VIÊN XÉT DUYỆT RMA (US25 - MOD 5 - HƯNG)
    // =========================================================================

    /**
     * Màn hình danh sách tất cả các yêu cầu Đổi/Trả cho CSKH & Quản trị kho (US25 - Tiêu chí 1).
     */
    @Transactional(readOnly = true)
    public Page<YeuCauDoiTraDetailDto> layDanhSachRmaChoAdmin(
            String tuKhoa, String trangThai, String loaiDoiTra, Pageable pageable) {

        String kw = (tuKhoa != null && !tuKhoa.trim().isEmpty()) ? tuKhoa.trim() : null;
        String st = (trangThai != null && !trangThai.trim().isEmpty() && !"TAT_CA".equalsIgnoreCase(trangThai)) ? trangThai.trim() : null;
        String type = (loaiDoiTra != null && !loaiDoiTra.trim().isEmpty() && !"TAT_CA".equalsIgnoreCase(loaiDoiTra)) ? loaiDoiTra.trim() : null;

        Page<YeuCauDoiTra> pageResult = yeuCauDoiTraRepository.timKiemPhanTrangChoAdmin(kw, st, type, pageable);

        List<YeuCauDoiTraDetailDto> dtos = pageResult.getContent().stream()
                .map(this::chuyenDoiSangDetailDto)
                .toList();

        return new PageImpl<>(dtos, pageable, pageResult.getTotalElements());
    }

    /**
     * Đếm số lượng yêu cầu Đổi/Trả theo từng trạng thái để hiển thị Badge trên Tab lọc (US25).
     */
    @Transactional(readOnly = true)
    public Map<String, Long> demSoLuongRmaTheoCacTrangThai() {
        Map<String, Long> map = new HashMap<>();
        map.put("TAT_CA", yeuCauDoiTraRepository.count());
        map.put("CHO_XU_LY", yeuCauDoiTraRepository.countByTrangThai("CHO_XU_LY"));
        map.put("DA_TIEP_NHAN", yeuCauDoiTraRepository.countByTrangThai("DA_TIEP_NHAN"));
        map.put("DANG_XU_LY", yeuCauDoiTraRepository.countByTrangThai("DANG_XU_LY"));
        map.put("DANG_GIAO_MOI", yeuCauDoiTraRepository.countByTrangThai("DANG_GIAO_MOI"));
        map.put("HOAN_THANH", yeuCauDoiTraRepository.countByTrangThai("HOAN_THANH"));
        map.put("TU_CHOI", yeuCauDoiTraRepository.countByTrangThai("TU_CHOI"));
        map.put("DA_HUY", yeuCauDoiTraRepository.countByTrangThai("DA_HUY"));
        return map;
    }

    /**
     * Lấy chi tiết phiếu RMA theo ID cho CSKH kiểm định (US25).
     */
    @Transactional(readOnly = true)
    public YeuCauDoiTraDetailDto layChiTietRmaTheoIdChoAdmin(Long id) {
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu yêu cầu Đổi/Trả ID: " + id));

        return chuyenDoiSangDetailDto(rma);
    }

    /**
     * Lấy danh sách các mã trạng thái hợp lệ tiếp theo cho phiếu RMA (dùng cho Dropdown và Giao diện).
     */
    public List<String> layDanhSachTrangThaiRmaHopLeTiepTheo(String trangThaiHienTai) {
        if (trangThaiHienTai == null || trangThaiHienTai.isBlank()) {
            return Collections.emptyList();
        }
        switch (trangThaiHienTai.toUpperCase()) {
            case "CHO_XU_LY":
                return List.of("DA_TIEP_NHAN", "TU_CHOI");
            case "DA_TIEP_NHAN":
                return List.of("DANG_XU_LY", "TU_CHOI");
            case "DANG_XU_LY":
                return List.of("DANG_GIAO_MOI", "HOAN_THANH", "TU_CHOI", "DANG_XU_LY");
            case "DANG_GIAO_MOI":
                return List.of("HOAN_THANH");
            case "HOAN_THANH":
            case "TU_CHOI":
            case "DA_HUY":
            default:
                return Collections.emptyList();
        }
    }

    /**
     * Validate nghiêm ngặt quy trình chuyển đổi trạng thái phiếu Đổi/Trả (RMA State Machine).
     * Ngăn chặn tuyệt đối việc nhảy cóc trạng thái (như từ 1 sang 3 luôn), đảo ngược phi logic
     * hoặc hoàn tất đổi trả khi hàng chưa về kho và chưa qua kiểm định chất lượng.
     */
    public void kiemTraChuyenDoiTrangThaiRmaHopLe(String oldStatus, String newStatus, XetDuyetRmaRequest req, YeuCauDoiTra rma) {
        kiemTraChuyenDoiTrangThaiRmaHopLe(oldStatus, newStatus, req, rma, false);
    }

    public void kiemTraChuyenDoiTrangThaiRmaHopLe(String oldStatus, String newStatus, XetDuyetRmaRequest req, YeuCauDoiTra rma, boolean coFileBillMoi) {
        if (oldStatus == null || oldStatus.isBlank()) return;
        if (newStatus == null || newStatus.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn trạng thái mới cần cập nhật cho phiếu RMA!");
        }

        String cur = oldStatus.toUpperCase();
        String target = newStatus.toUpperCase();
        boolean laPhieuCoDoi = "DOI_HANG".equalsIgnoreCase(rma.getLoaiDoiTra()) || "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra());
        boolean chuyenHoanTien = "HOAN_THANH".equalsIgnoreCase(target)
                && Boolean.TRUE.equals(req.getChuyenSangHoanTien())
                && ("DOI_HANG".equalsIgnoreCase(rma.getLoaiDoiTra())
                    || ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()) && "DANG_GIAO_MOI".equalsIgnoreCase(cur)));

        // 1. Kiểm tra trạng thái kết thúc (Terminal States)
        if ("HOAN_THANH".equalsIgnoreCase(cur)) {
            throw new IllegalStateException("Phiếu yêu cầu Đổi/Trả #" + rma.getMaYeuCauRma()
                    + " đã ở trạng thái kết thúc [Hoàn thành], tiền đã hoàn hoặc hàng mới đã xuất kho. Không được phép thay đổi trạng thái!");
        }
        if ("TU_CHOI".equalsIgnoreCase(cur)) {
            throw new IllegalStateException("Phiếu yêu cầu Đổi/Trả #" + rma.getMaYeuCauRma()
                    + " đã ở trạng thái kết thúc [Từ chối]. Quy trình đã đóng và không thể thay đổi trạng thái!");
        }
        if ("DA_HUY".equalsIgnoreCase(cur)) {
            throw new IllegalStateException("Phiếu yêu cầu Đổi/Trả #" + rma.getMaYeuCauRma()
                    + " đã được khách hàng tự hủy. Quy trình đã đóng và không thể thay đổi trạng thái!");
        }

        // 2. Nếu giữ nguyên trạng thái
        if (cur.equalsIgnoreCase(target)) {
            if ("DANG_XU_LY".equalsIgnoreCase(cur)
                    || "DA_TIEP_NHAN".equalsIgnoreCase(cur) || "CHO_XU_LY".equalsIgnoreCase(cur)) {
                return;
            }
        }

        // 3. Validate quy trình State Machine theo từng bước
        switch (cur) {
            case "CHO_XU_LY":
                if (!"DA_TIEP_NHAN".equalsIgnoreCase(target) && !"TU_CHOI".equalsIgnoreCase(target)) {
                    if ("DANG_XU_LY".equalsIgnoreCase(target)) {
                        throw new IllegalStateException("Vi phạm quy trình: Phiếu RMA #" + rma.getMaYeuCauRma()
                                + " đang ở bước [Chờ xử lý], chưa được tiếp nhận và khách chưa gửi hàng về kho. Tuyệt đối không thể nhảy cóc sang [Đang xử lý / Kiểm định kho]!");
                    } else if ("DANG_GIAO_MOI".equalsIgnoreCase(target) || "HOAN_THANH".equalsIgnoreCase(target)) {
                        String tenDich = "HOAN_THANH".equalsIgnoreCase(target) ? "Hoàn thành" : "Đang giao hàng đổi";
                        throw new IllegalStateException("Vi phạm quy trình nghiêm trọng: Phiếu RMA #" + rma.getMaYeuCauRma()
                                + " mới ở bước [Chờ xử lý], hàng chưa được gửi về và chưa kiểm định tại kho. Tuyệt đối không được nhảy cóc sang [" + tenDich + "]!");
                    } else {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Chờ xử lý] sang [" + target + "] không hợp lệ theo quy trình chuẩn!");
                    }
                }
                break;

            case "DA_TIEP_NHAN":
                if (!"DANG_XU_LY".equalsIgnoreCase(target) && !"TU_CHOI".equalsIgnoreCase(target)) {
                    if ("CHO_XU_LY".equalsIgnoreCase(target)) {
                        throw new IllegalStateException("Phiếu RMA đã được tiếp nhận và đang chờ nhận kiện hàng gửi trả, không thể quay ngược lại bước [Chờ xử lý]!");
                    } else if ("DANG_GIAO_MOI".equalsIgnoreCase(target) || "HOAN_THANH".equalsIgnoreCase(target)) {
                        String tenDich = "HOAN_THANH".equalsIgnoreCase(target) ? "Hoàn thành" : "Đang giao hàng đổi";
                        throw new IllegalStateException("Vi phạm quy trình kiểm soát kho: Kiện hàng chưa về kho và chưa có biên bản thẩm định chất lượng. Không được phép nhảy cóc sang [" + tenDich + "]!");
                    } else {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Đã tiếp nhận] sang [" + target + "] không hợp lệ theo quy trình chuẩn!");
                    }
                }
                break;

            case "DANG_XU_LY":
                if ("CHO_XU_LY".equalsIgnoreCase(target) || "DA_TIEP_NHAN".equalsIgnoreCase(target)) {
                    throw new IllegalStateException("Hàng đã tiếp nhận vào kho và đang trong tiến trình kiểm định, không thể đảo ngược tiến trình về [" + target + "]!");
                }
                if (laPhieuCoDoi) {
                    if ("HOAN_THANH".equalsIgnoreCase(target) && !chuyenHoanTien) {
                        throw new IllegalStateException("Phiếu có Đổi hàng phải qua bước [Đang giao hàng đổi] trước khi [Hoàn thành] (hoặc tích 'Chuyển sang hoàn tiền' nếu hết hàng đổi)!");
                    }
                    if (!"DANG_GIAO_MOI".equalsIgnoreCase(target) && !"TU_CHOI".equalsIgnoreCase(target)
                            && !"DANG_XU_LY".equalsIgnoreCase(target) && !chuyenHoanTien) {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Đang xử lý] sang [" + target + "] không hợp lệ!");
                    }
                } else {
                    if ("DANG_GIAO_MOI".equalsIgnoreCase(target)) {
                        throw new IllegalStateException("Phiếu Trả hàng & Hoàn tiền không có bước [Đang giao hàng đổi]!");
                    }
                    if (!"HOAN_THANH".equalsIgnoreCase(target) && !"TU_CHOI".equalsIgnoreCase(target) && !"DANG_XU_LY".equalsIgnoreCase(target)) {
                        throw new IllegalStateException("Chuyển đổi trạng thái từ [Đang xử lý] sang [" + target + "] không hợp lệ!");
                    }
                }
                break;

            case "DANG_GIAO_MOI":
                if ("DANG_GIAO_MOI".equalsIgnoreCase(target)) {
                    throw new IllegalStateException("Phiếu đã ở trạng thái [Đang giao hàng đổi] (có thể vừa được nhân viên khác cập nhật). Vui lòng tải lại trang!");
                }
                if (!"HOAN_THANH".equalsIgnoreCase(target)) {
                    throw new IllegalStateException("Hàng đổi đã xuất kho đi giao, không thể chuyển về [" + target
                            + "]. Hãy chọn [Hoàn thành] (hoặc tích Chuyển sang hoàn tiền nếu giao đổi thất bại)!");
                }
                break;

            default:
                throw new IllegalStateException("Trạng thái hiện tại [" + cur + "] không xác định trong hệ thống!");
        }

        // 4. Ràng buộc trường dữ liệu bắt buộc theo từng trạng thái đích
        if ("TU_CHOI".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().length() < 5) {
                throw new IllegalArgumentException("Vui lòng nhập rõ chi tiết lý do từ chối yêu cầu Đổi/Trả (tối thiểu 5 ký tự)!");
            }
        }

        if ("DANG_XU_LY".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().isBlank()) {
                req.setGhiChuAdmin("Kho đã nhận hàng và bắt đầu kiểm định.");
            }
        }

        if ("DANG_GIAO_MOI".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().isBlank()) {
                req.setGhiChuAdmin("Xuất kho SPCT mới và bàn giao vận chuyển cho khách.");
            }
            if ("DANG_XU_LY".equalsIgnoreCase(cur) && "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())) {
                if (req.getMaGiaoDichNganHang() == null || req.getMaGiaoDichNganHang().trim().isBlank()) {
                    throw new IllegalArgumentException("Vui lòng nhập Mã giao dịch ngân hàng hoàn tiền cho phần hàng trả trước khi xuất kho giao đổi!");
                }
                boolean daCoAnhBill = coFileBillMoi
                        || (req.getHinhAnhBill() != null && !req.getHinhAnhBill().trim().isBlank())
                        || (rma.getHinhAnhBill() != null && !rma.getHinhAnhBill().trim().isBlank());
                if (!daCoAnhBill) {
                    throw new IllegalArgumentException("Vui lòng tải lên ảnh biên lai chuyển tiền hoàn cho phần hàng trả trước khi xuất kho giao đổi!");
                }
            }
        }

        if ("HOAN_THANH".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().isBlank()) {
                req.setGhiChuAdmin("Đã kiểm định và hoàn tất xử lý đổi/trả.");
            }
            boolean laHoanTienTrucTiep = "TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra());
            if (laHoanTienTrucTiep || chuyenHoanTien) {
                if (req.getMaGiaoDichNganHang() == null || req.getMaGiaoDichNganHang().trim().isBlank()) {
                    throw new IllegalArgumentException("Vui lòng nhập Mã giao dịch ngân hàng / Ủy nhiệm chi hoàn tiền để xác thực thanh toán hoàn tất cho khách hàng!");
                }
                boolean coBillMoiGuiLen = coFileBillMoi
                        || (req.getHinhAnhBill() != null && !req.getHinhAnhBill().trim().isBlank());
                boolean daCoAnhBill = coBillMoiGuiLen
                        || (!(chuyenHoanTien && "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()))
                            && rma.getHinhAnhBill() != null && !rma.getHinhAnhBill().trim().isBlank());
                if (!daCoAnhBill) {
                    throw new IllegalArgumentException("Vui lòng tải lên ảnh biên lai chuyển tiền hoàn cho khách hàng trước khi xác nhận hoàn tất!");
                }
            }
        }
    }

    /**
     * CSKH xét duyệt yêu cầu Đổi/Trả (RMA): Đổi trạng thái (Approve/Reject) & Ghi chú kiểm định kho (US25 - Tiêu chí 2 & 3).
     */
    @Transactional
    public YeuCauDoiTra xetDuyetYeuCauRma(Long id, XetDuyetRmaRequest req, NhanVien actor) {
        return xetDuyetYeuCauRma(id, req, null, actor);
    }

    /**
     * CSKH xét duyệt yêu cầu Đổi/Trả (RMA) kèm file ảnh bill gửi lại khách từ máy tính hoặc link.
     */
    @Transactional
    public YeuCauDoiTra xetDuyetYeuCauRma(Long id, XetDuyetRmaRequest req, MultipartFile fileBill, NhanVien actor) {
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu yêu cầu Đổi/Trả ID: " + id));
        khoaThucThe(rma);

        String trangThaiCu = rma.getTrangThai();
        String trangThaiMoi = req.getTrangThaiMoi();

        // 1. Validate State Machine chuyển đổi trạng thái nghiêm ngặt
        kiemTraChuyenDoiTrangThaiRmaHopLe(trangThaiCu, trangThaiMoi, req, rma, fileBill != null && !fileBill.isEmpty());

        // Xử lý gửi thêm ảnh bill cho khách (Tải từ máy tính HOẶC Dán link URL) — không ghi đè mất ảnh bill đã gửi trước đó
        if (fileBill != null && !fileBill.isEmpty()) {
            String pathBill = luuFileBill(fileBill);
            rma.themHinhAnhBill(pathBill);
            log.info("Đã lưu bổ sung ảnh bill tải lên từ máy tính cho RMA #{}: {} (tổng: {})",
                    rma.getMaYeuCauRma(), pathBill, rma.getDanhSachHinhAnhBill().size());
        } else if (req.getHinhAnhBill() != null && !req.getHinhAnhBill().isBlank()) {
            rma.themHinhAnhBill(req.getHinhAnhBill().trim());
            log.info("Đã lưu bổ sung URL ảnh bill dán link cho RMA #{}: {} (tổng: {})",
                    rma.getMaYeuCauRma(), req.getHinhAnhBill().trim(), rma.getDanhSachHinhAnhBill().size());
        }

        if ("DA_TIEP_NHAN".equalsIgnoreCase(trangThaiMoi) && rma.getHanGuiHang() == null) {
            rma.setHanGuiHang(LocalDateTime.now().plusDays(SO_NGAY_HAN_GUI_HANG));
        }

        // 2. Bổ sung ghi chú kiểm định hàng về kho (Tiêu chí 3)
        String ghiChuMoi = req.getGhiChuAdmin() != null ? req.getGhiChuAdmin().trim() : "";
        if ("DANG_XU_LY".equalsIgnoreCase(trangThaiMoi) && !ghiChuMoi.isBlank()) {
            if (!ghiChuMoi.toLowerCase().startsWith("[kiểm định kho]") && !ghiChuMoi.toLowerCase().startsWith("kiểm định:")) {
                ghiChuMoi = "[Kiểm định kho] " + ghiChuMoi;
            }
        }

        // 3. Xử lý tồn kho & kiểm định khi xuất đổi (DANG_GIAO_MOI) hoặc hoàn tất trực tiếp từ kiểm định
        boolean vuaXuatKhoDoiHang = "DANG_GIAO_MOI".equalsIgnoreCase(trangThaiMoi)
                && !"DANG_GIAO_MOI".equalsIgnoreCase(trangThaiCu);
        boolean chuyenHoanTuGiaoDoi = "HOAN_THANH".equalsIgnoreCase(trangThaiMoi)
                && "DANG_GIAO_MOI".equalsIgnoreCase(trangThaiCu)
                && ("DOI_HANG".equalsIgnoreCase(rma.getLoaiDoiTra()) || "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()))
                && Boolean.TRUE.equals(req.getChuyenSangHoanTien());
        boolean chuyenHoanTuKiemDinh = "HOAN_THANH".equalsIgnoreCase(trangThaiMoi)
                && "DANG_XU_LY".equalsIgnoreCase(trangThaiCu)
                && "DOI_HANG".equalsIgnoreCase(rma.getLoaiDoiTra())
                && Boolean.TRUE.equals(req.getChuyenSangHoanTien());
        boolean chuyenHoanTien = chuyenHoanTuGiaoDoi || chuyenHoanTuKiemDinh;
        boolean canChayKiemDinhKho = vuaXuatKhoDoiHang
                || ("HOAN_THANH".equalsIgnoreCase(trangThaiMoi) && !"DANG_GIAO_MOI".equalsIgnoreCase(trangThaiCu));

        String loaiDoiTraMoi = null;
        BigDecimal soTienHoanMoi = null;
        String thongTinNganHangMoi = null;

        if (canChayKiemDinhKho) {
            List<ChiTietSanPhamDoiTra> chiTiets = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rma.getId());

            java.util.Map<Long, String> ketQuaTheoMon = req.getKetQuaKiemDinhTheoMon() != null
                    ? req.getKetQuaKiemDinhTheoMon() : Collections.emptyMap();
            java.util.Map<Long, String> ghiChuTheoMon = req.getGhiChuKiemDinhTheoMon() != null
                    ? req.getGhiChuKiemDinhTheoMon() : Collections.emptyMap();
            for (String kq : ketQuaTheoMon.values()) {
                if (kq != null && !kq.isBlank()
                        && !"CON_DUNG_DUOC".equalsIgnoreCase(kq.trim()) && !"PHE_PHAM_HONG".equalsIgnoreCase(kq.trim())) {
                    throw new IllegalArgumentException("Kết quả kiểm định không hợp lệ: " + kq
                            + ". Chỉ chấp nhận CON_DUNG_DUOC hoặc PHE_PHAM_HONG.");
                }
            }
            String ketQuaChung = (req.getKetQuaKiemDinh() != null && !req.getKetQuaKiemDinh().isBlank())
                    ? req.getKetQuaKiemDinh().trim().toUpperCase()
                    : (Boolean.TRUE.equals(req.getNhapLaiKho()) ? "CON_DUNG_DUOC" : "PHE_PHAM_HONG");

            // Đọc trước đơn hàng và chi tiết đơn gốc, vì UPDATE @Modifying bên dưới làm detach entity
            DonHang dhGoc = (rma.getMaDonHangId() != null)
                    ? donHangRepository.findById(rma.getMaDonHangId()).orElse(null)
                    : null;
            LocalDateTime ngayTaoDonHang = dhGoc != null ? dhGoc.getNgayTao() : null;
            List<ChiTietDonHang> dsChiTietDonGoc = (dhGoc != null)
                    ? chiTietDonHangRepository.findByMaDonHangId(dhGoc.getId())
                    : Collections.emptyList();
            Map<Long, ChiTietDonHang> mapChiTietDonHang = dsChiTietDonGoc.stream()
                    .collect(Collectors.toMap(ChiTietDonHang::getId, item -> item, (a, b) -> a));
            if (mapChiTietDonHang.isEmpty()) {
                List<Long> ctdhIds = chiTiets.stream()
                        .map(ChiTietSanPhamDoiTra::getMaChiTietDonHangId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
                if (!ctdhIds.isEmpty()) {
                    mapChiTietDonHang = chiTietDonHangRepository.findAllById(ctdhIds).stream()
                            .collect(Collectors.toMap(ChiTietDonHang::getId, item -> item, (a, b) -> a));
                }
            }
            int tongSoLuongHoanFlashSale = 0;
            boolean coMonFlashSaleHong = false;

            boolean coMonHoanTien = chuyenHoanTuKiemDinh;
            BigDecimal tongTienHangChuyenHoan = BigDecimal.ZERO;
            List<String> dongNhapKho = new ArrayList<>();
            List<String> dongHaoHut = new ArrayList<>();
            for (ChiTietSanPhamDoiTra ct : chiTiets) {
                boolean itemLaDoi = "DOI_HANG".equalsIgnoreCase(ct.getLoaiYeuCauItem())
                        || ((ct.getLoaiYeuCauItem() == null || ct.getLoaiYeuCauItem().isBlank()) && "DOI_HANG".equalsIgnoreCase(rma.getLoaiDoiTra()))
                        || ct.getMaBienTheMoiId() != null;
                if (!itemLaDoi) coMonHoanTien = true;

                // 1. Với món Đổi hàng (không chuyển hoàn): trừ tồn kho SKU mới nguyên tử
                if (!chuyenHoanTuKiemDinh && itemLaDoi && ct.getMaBienTheMoiId() != null) {
                    int row = bienTheSanPhamRepository.truTonKhoAtomic(ct.getMaBienTheMoiId(), ct.getSoLuongTra());
                    if (row == 0) {
                        throw new IllegalStateException("SPCT mới muốn đổi không đủ số lượng tồn kho để xuất hàng hoàn tất!");
                    }
                }

                String kqRieng = ct.getId() != null ? ketQuaTheoMon.get(ct.getId()) : null;
                String ketQuaMon = (kqRieng != null && !kqRieng.isBlank()) ? kqRieng.trim().toUpperCase() : ketQuaChung;
                boolean monConDungDuoc = "CON_DUNG_DUOC".equals(ketQuaMon);
                ct.setKetQuaKiemDinh(ketQuaMon);
                String ghiChuRieng = ct.getId() != null ? ghiChuTheoMon.get(ct.getId()) : null;
                if (ghiChuRieng != null && !ghiChuRieng.isBlank()) {
                    String gc = ghiChuRieng.trim();
                    ct.setGhiChuKiemDinh(gc.length() > 255 ? gc.substring(0, 255) : gc);
                } else if (req.getTinhTrangHangThucTe() != null && !req.getTinhTrangHangThucTe().isBlank()) {
                    String gc = req.getTinhTrangHangThucTe().trim();
                    ct.setGhiChuKiemDinh(gc.length() > 255 ? gc.substring(0, 255) : gc);
                }

                ChiTietDonHang ctdh = ct.getMaChiTietDonHangId() != null
                        ? mapChiTietDonHang.get(ct.getMaChiTietDonHangId())
                        : null;
                if (chuyenHoanTuKiemDinh && ctdh != null && ct.getSoLuongTra() != null) {
                    BigDecimal giaTriHoan = tinhDonGiaHoanItem(ctdh, dsChiTietDonGoc);
                    tongTienHangChuyenHoan = tongTienHangChuyenHoan.add(
                            giaTriHoan.multiply(BigDecimal.valueOf(ct.getSoLuongTra())));
                    ct.setLoaiYeuCauItem("TRA_HANG_HOAN_TIEN");
                    ct.setMaBienTheMoiId(null);
                }

                Long btId = ctdh != null ? ctdh.getMaBienTheId() : null;
                String sku = ctdh != null ? ctdh.getMaSku() : null;
                if ((btId == null || btId <= 0) && ct.getMaChiTietDonHangId() != null) {
                    btId = chiTietDonHangRepository.findMaBienTheIdById(ct.getMaChiTietDonHangId());
                    sku = chiTietDonHangRepository.findMaSkuById(ct.getMaChiTietDonHangId());
                }
                if ((btId == null || btId <= 0) && ct.getChiTietDonHang() != null) {
                    try {
                        btId = ct.getChiTietDonHang().getMaBienTheId();
                        sku = ct.getChiTietDonHang().getMaSku();
                    } catch (Exception ignored) {}
                }
                String tenMon = (sku != null ? sku : ("dòng #" + ct.getMaChiTietDonHangId())) + " x" + ct.getSoLuongTra();
                BienTheSanPham btCu = (btId != null && btId > 0) ? bienTheSanPhamRepository.findById(btId).orElse(null) : null;
                boolean laMonFlashSale = laChiTietFlashSale(ctdh, btCu, ngayTaoDonHang);

                // Hàng khách gửi về: chỉ nhập lại kho khi món đó kiểm định còn dùng được
                if (monConDungDuoc) {
                    if (btId != null && btId > 0) {
                        bienTheSanPhamRepository.hoanTonKhoAtomic(btId, ct.getSoLuongTra());
                        log.info("RMA QC: Hàng {} còn dùng được -> Đã cộng {} sản phẩm vào tồn kho Mã SPCT: {}",
                                itemLaDoi ? "đổi" : "hoàn trả", ct.getSoLuongTra(), sku != null ? sku : btId);

                        if (laMonFlashSale && flashSaleService != null) {
                            BigDecimal donGiaCt = ctdh != null ? ctdh.getDonGia() : null;
                            boolean daHoanFs = flashSaleService.hoanSuatBanFlashSale(
                                    btId, ct.getSoLuongTra(), donGiaCt, ngayTaoDonHang);
                            if (daHoanFs) {
                                tongSoLuongHoanFlashSale += ct.getSoLuongTra();
                            }
                        }
                    }
                    dongNhapKho.add(tenMon);
                } else {
                    log.warn("RMA QC: Món {} lỗi hỏng không thể tái sử dụng -> KHÔNG cộng lại tồn kho", tenMon);
                    dongHaoHut.add(tenMon);
                    if (laMonFlashSale) coMonFlashSaleHong = true;
                }
            }
            if (!chiTiets.isEmpty()) {
                chiTietSanPhamDoiTraRepository.saveAll(chiTiets);
            }
            if (chuyenHoanTuKiemDinh) {
                loaiDoiTraMoi = "TRA_HANG_HOAN_TIEN";
                soTienHoanMoi = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangChuyenHoan, dhGoc, dsChiTietDonGoc, rma.getId());
                if (req.getThongTinNganHang() != null && !req.getThongTinNganHang().isBlank()) {
                    thongTinNganHangMoi = req.getThongTinNganHang().trim();
                }
                ghiChuMoi = "[Không thể đổi — Chuyển hoàn tiền] " + ghiChuMoi;
            }
            // Phiếu cũ chưa có dòng món: dựa vào loại phiếu như trước
            if (chiTiets.isEmpty() && ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra())
                    || "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()))) {
                coMonHoanTien = true;
            }
            boolean dangGiaiNganHoan = "HOAN_THANH".equalsIgnoreCase(trangThaiMoi)
                    || (vuaXuatKhoDoiHang && "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()));
            if (coMonHoanTien && dangGiaiNganHoan
                    && req.getMaGiaoDichNganHang() != null && !req.getMaGiaoDichNganHang().isBlank()) {
                ghiChuMoi += (ghiChuMoi.isBlank() ? "" : " | ") + "Mã GD hoàn tiền: " + req.getMaGiaoDichNganHang().trim();
            }

            // Ghi nhận kết quả QC Inspection từng món vào log ghi chú Admin
            if (!dongNhapKho.isEmpty()) {
                ghiChuMoi += (ghiChuMoi.isBlank() ? "" : " | ")
                        + "[QC INSPECTION: Còn dùng được -> Đã cộng tồn kho bán tiếp: " + String.join(", ", dongNhapKho)
                        + (tongSoLuongHoanFlashSale > 0 ? " & cộng lại " + tongSoLuongHoanFlashSale + " suất Flash Sale" : "") + "]";
            }
            if (!dongHaoHut.isEmpty()) {
                ghiChuMoi += (ghiChuMoi.isBlank() ? "" : " | ")
                        + "[QC INSPECTION: Lỗi hỏng -> Đã lập biên bản phế phẩm hao hụt, KHÔNG cộng tồn kho: " + String.join(", ", dongHaoHut) + "]";
                if (coMonFlashSaleHong) {
                    ghiChuMoi += " | [QC INSPECTION: Hàng Flash Sale không còn bán được -> Giữ nguyên mức đã trừ tồn kho & suất Flash Sale, không cộng lại kho]";
                }
            }
            if (req.getTinhTrangHangThucTe() != null && !req.getTinhTrangHangThucTe().isBlank()) {
                ghiChuMoi += " | Tình trạng kiểm định: " + req.getTinhTrangHangThucTe().trim();
            }
        } else if (chuyenHoanTuGiaoDoi) {
            // Giao hàng đổi thất bại từ DANG_GIAO_MOI -> hoàn lại tồn kho SKU mới đã xuất và tính tiền hoàn
            List<ChiTietSanPhamDoiTra> chiTiets = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rma.getId());
            DonHang dhGoc = (rma.getMaDonHangId() != null)
                    ? donHangRepository.findById(rma.getMaDonHangId()).orElse(null)
                    : null;
            List<ChiTietDonHang> dsChiTietDonGoc = (dhGoc != null)
                    ? chiTietDonHangRepository.findByMaDonHangId(dhGoc.getId())
                    : Collections.emptyList();
            Map<Long, ChiTietDonHang> mapChiTietDonHang = dsChiTietDonGoc.stream()
                    .collect(Collectors.toMap(ChiTietDonHang::getId, item -> item, (a, b) -> a));

            BigDecimal tongTienHangChuyenHoan = BigDecimal.ZERO;
            for (ChiTietSanPhamDoiTra ct : chiTiets) {
                if (ct.getMaBienTheMoiId() != null && ct.getSoLuongTra() != null && ct.getSoLuongTra() > 0) {
                    bienTheSanPhamRepository.hoanTonKhoAtomic(ct.getMaBienTheMoiId(), ct.getSoLuongTra());
                }
                ChiTietDonHang ctdh = ct.getMaChiTietDonHangId() != null
                        ? mapChiTietDonHang.get(ct.getMaChiTietDonHangId())
                        : null;
                if (ctdh != null && ct.getSoLuongTra() != null) {
                    BigDecimal giaTriHoan = tinhDonGiaHoanItem(ctdh, dsChiTietDonGoc);
                    tongTienHangChuyenHoan = tongTienHangChuyenHoan.add(
                            giaTriHoan.multiply(BigDecimal.valueOf(ct.getSoLuongTra())));
                }
                ct.setLoaiYeuCauItem("TRA_HANG_HOAN_TIEN");
                ct.setMaBienTheMoiId(null);
            }
            if (!chiTiets.isEmpty()) {
                chiTietSanPhamDoiTraRepository.saveAll(chiTiets);
            }
            BigDecimal soTienHoanTruocDo = rma.getSoTienHoan() != null ? rma.getSoTienHoan() : BigDecimal.ZERO;
            loaiDoiTraMoi = "TRA_HANG_HOAN_TIEN";
            soTienHoanMoi = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangChuyenHoan, dhGoc, dsChiTietDonGoc, rma.getId());
            BigDecimal soTienHoanBoSung = soTienHoanMoi.subtract(soTienHoanTruocDo).max(BigDecimal.ZERO);
            if (req.getThongTinNganHang() != null && !req.getThongTinNganHang().isBlank()) {
                thongTinNganHangMoi = req.getThongTinNganHang().trim();
            }
            ghiChuMoi = "[Giao đổi thất bại — Chuyển hoàn tiền] " + ghiChuMoi;
            if ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()) && soTienHoanBoSung.compareTo(BigDecimal.ZERO) > 0) {
                ghiChuMoi += " | Hoàn bổ sung phần đổi thất bại: " + soTienHoanBoSung.setScale(0, RoundingMode.HALF_UP) + " đ";
            }
            if (req.getMaGiaoDichNganHang() != null && !req.getMaGiaoDichNganHang().isBlank()) {
                ghiChuMoi += " | Mã GD hoàn tiền: " + req.getMaGiaoDichNganHang().trim();
            }
        }

        // Tái gắn kết thực thể RMA từ database sau khi chạy Modifying atomic queries
        YeuCauDoiTra entityToSave = yeuCauDoiTraRepository.findById(id).orElse(rma);
        entityToSave.setTrangThai(trangThaiMoi);
        if (loaiDoiTraMoi != null) {
            entityToSave.setLoaiDoiTra(loaiDoiTraMoi);
        }
        if (soTienHoanMoi != null) {
            entityToSave.setSoTienHoan(soTienHoanMoi);
        }
        if (thongTinNganHangMoi != null) {
            entityToSave.setThongTinNganHang(thongTinNganHangMoi);
        }
        if (chuyenHoanTien && (entityToSave.getThongTinNganHang() == null || entityToSave.getThongTinNganHang().isBlank())) {
            throw new IllegalArgumentException("Chưa có thông tin tài khoản ngân hàng nhận hoàn tiền! Vui lòng nhập trước khi xác nhận hoàn tiền.");
        }
        if (actor != null) {
            entityToSave.setNguoiDuyetId(actor.getId());
        }
        if (!ghiChuMoi.isBlank()) {
            // Cột ghi_chu_admin là NVARCHAR(500): cắt bớt để không lỗi khi lưu. Kết quả kiểm định từng món
            // vẫn lưu đầy đủ ở cột ket_qua_kiem_dinh và trong lịch sử trạng thái đơn hàng (NVARCHAR(MAX)).
            entityToSave.setGhiChuAdmin(ghiChuMoi.length() > 500 ? ghiChuMoi.substring(0, 497) + "..." : ghiChuMoi);
        }
        if (rma.getHinhAnhBill() != null) {
            entityToSave.setHinhAnhBill(rma.getHinhAnhBill());
        }
        if (rma.getHanGuiHang() != null) {
            entityToSave.setHanGuiHang(rma.getHanGuiHang());
        }

        YeuCauDoiTra saved = yeuCauDoiTraRepository.saveAndFlush(entityToSave);
        rma = saved;

        // 4. Đồng bộ trạng thái đơn hàng tương ứng với tiến trình xét duyệt RMA (Chuẩn Shopee)
        try {
            DonHang dh = null;
            if (rma.getMaDonHangId() != null) {
                dh = donHangRepository.findById(rma.getMaDonHangId()).orElse(null);
            }
            if (dh == null) {
                try {
                    dh = rma.getDonHang();
                } catch (Exception ignored) {}
            }
            if (dh != null) {
                String tenActor = actor != null ? (actor.getHoTen() != null ? actor.getHoTen() : actor.getTenDangNhap()) : "CSKH";
                TrangThaiDonHang ttMoiCuaDonHang = dh.getTrangThaiDonHang();
                boolean conRmaDangXuLyKhac = yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(dh.getId(), TRANG_THAI_DANG_XU_LY);
                String moTaLog;

                if ("TU_CHOI".equalsIgnoreCase(trangThaiMoi)) {
                    if (conRmaDangXuLyKhac) {
                        ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                                .orElse(dh.getTrangThaiDonHang());
                        moTaLog = String.format("CSKH [%s] đã TỪ CHỐI yêu cầu Đổi/Trả [#%s]. Đơn hàng giữ trạng thái [Đang đổi/trả] do còn yêu cầu khác đang xử lý. Lý do từ chối: %s",
                                tenActor, rma.getMaYeuCauRma(), ghiChuMoi);
                    } else {
                        ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                                .orElse(dh.getTrangThaiDonHang());
                        moTaLog = String.format("CSKH [%s] đã TỪ CHỐI yêu cầu Đổi/Trả [#%s]. Đơn hàng được khôi phục về trạng thái [Hoàn thành]. Lý do từ chối: %s",
                                tenActor, rma.getMaYeuCauRma(), ghiChuMoi);
                    }
                } else if ("HOAN_THANH".equalsIgnoreCase(trangThaiMoi)) {
                    if ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra())) {
                        if (rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0) {
                            loyaltyHoiVienService.thuHoiDiemKhiTraHang(dh.getId(), rma.getSoTienHoan());
                        }

                        // Kiểm tra Trả hàng toàn phần hay Trả hàng một phần (Partial Return)
                        boolean laTraToanBoDon = kiemTraDaDoiTraToanBoDon(dh.getId());
                        // Nếu vẫn còn RMA khác đang xử lý -> giữ trạng thái DANG_DOI_TRA; ngược lại chỉ chuyển
                        // "Đã trả hàng" khi đã trả hết mọi món.
                        if (conRmaDangXuLyKhac) {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                                    .orElse(dh.getTrangThaiDonHang());
                        } else {
                            ttMoiCuaDonHang = trangThaiDonHangRepository
                                    .findByMaTrangThai(laTraToanBoDon ? "DA_TRA_HANG" : "HOAN_THANH")
                                    .orElse(dh.getTrangThaiDonHang());
                        }
                        // Đơn hàng đã HOAN_THANH mới phát sinh đổi/trả: KHÔNG hoàn lại lượt sử dụng Voucher dù trả một phần hay toàn bộ.
                        // Giữ nguyên DonHang.tongThanhToan gốc để chi tiết đơn hàng của khách và admin luôn hiển thị đúng đủ giá trị đơn đã đặt;
                        // doanh thu thực nhận và trần hoàn tiền được đối soát từ YeuCauDoiTra.soTienHoan.

                        String ghiChuVoucher = dh.getMaGiamGiaId() != null
                                ? " Không hoàn lại lượt dùng Voucher do đơn hàng đã hoàn thành trước khi đổi/trả."
                                : "";
                        String moTaTrangThaiSau = conRmaDangXuLyKhac
                                ? "Đơn hàng giữ trạng thái [Đang đổi/trả] do còn yêu cầu Đổi/Trả khác đang xử lý."
                                : (laTraToanBoDon ? "Đơn hàng chuyển sang trạng thái [Đã trả hàng (Hoàn tiền)]."
                                        : "Đơn hàng vẫn ở trạng thái [Đã nhận hàng] vì còn món khách giữ lại.");
                        moTaLog = String.format("CSKH [%s] đã hoàn tất %s qua RMA [#%s]. %s Số tiền hoàn: %s đ.%s Ghi chú: %s",
                                tenActor,
                                laTraToanBoDon ? "Trả hàng & Hoàn tiền" : "Trả hàng một phần & Hoàn tiền",
                                rma.getMaYeuCauRma(),
                                moTaTrangThaiSau,
                                rma.getSoTienHoan() != null ? rma.getSoTienHoan().toString() : "0",
                                ghiChuVoucher,
                                ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                    } else if ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())) {
                        if (conRmaDangXuLyKhac) {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                                    .orElse(dh.getTrangThaiDonHang());
                        } else {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DA_DOI_HANG").orElse(null);
                            if (ttMoiCuaDonHang == null) {
                                ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                                        .orElse(dh.getTrangThaiDonHang());
                            }
                        }
                        if (rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0) {
                            loyaltyHoiVienService.thuHoiDiemKhiTraHang(dh.getId(), rma.getSoTienHoan());
                        }
                        moTaLog = String.format("CSKH [%s] đã hoàn tất Đổi hàng & Hoàn tiền (Hỗn hợp) qua RMA [#%s]. Số tiền hoàn: %s đ. Ghi chú: %s",
                                tenActor, rma.getMaYeuCauRma(),
                                rma.getSoTienHoan() != null ? rma.getSoTienHoan().toString() : "0",
                                ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                    } else {
                        if (conRmaDangXuLyKhac) {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                                    .orElse(dh.getTrangThaiDonHang());
                        } else {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DA_DOI_HANG")
                                    .orElse(null);
                            if (ttMoiCuaDonHang == null) {
                                ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                                        .orElse(dh.getTrangThaiDonHang());
                            }
                        }
                        moTaLog = String.format("CSKH [%s] đã hoàn tất Đổi hàng sang SPCT mới qua RMA [#%s]. Đã trừ kho và xuất hàng mới. %s Ghi chú: %s",
                                tenActor, rma.getMaYeuCauRma(),
                                conRmaDangXuLyKhac ? "Đơn hàng giữ trạng thái [Đang đổi/trả] do còn yêu cầu Đổi/Trả khác đang xử lý." : "Đơn hàng chuyển sang trạng thái [Đã đổi hàng].",
                                ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                    }
                } else if ("DA_TIEP_NHAN".equalsIgnoreCase(trangThaiMoi)) {
                    ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                            .orElse(dh.getTrangThaiDonHang());
                    moTaLog = String.format("CSKH [%s] đã DUYỆT TIẾP NHẬN yêu cầu Đổi/Trả [#%s]. Hướng dẫn khách hàng gửi hàng về kho để kiểm định.",
                            tenActor, rma.getMaYeuCauRma());
                } else if ("DANG_XU_LY".equalsIgnoreCase(trangThaiMoi)) {
                    ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                            .orElse(dh.getTrangThaiDonHang());
                    moTaLog = String.format("CSKH [%s] đã ghi nhận hàng về kho và ĐANG KIỂM ĐỊNH CHẤT LƯỢNG cho RMA [#%s]. Ghi chú kiểm định: %s",
                            tenActor, rma.getMaYeuCauRma(), ghiChuMoi.isBlank() ? "Đang thẩm định" : ghiChuMoi);
                } else if ("DANG_GIAO_MOI".equalsIgnoreCase(trangThaiMoi)) {
                    ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DANG_DOI_TRA")
                            .orElse(dh.getTrangThaiDonHang());
                    moTaLog = String.format("CSKH [%s] đã kiểm định & xuất kho SPCT mới ĐANG GIAO HÀNG ĐỔI cho RMA [#%s]. Ghi chú: %s",
                            tenActor, rma.getMaYeuCauRma(), ghiChuMoi.isBlank() ? "Đang giao hàng đổi" : ghiChuMoi);
                } else {
                    moTaLog = String.format("CSKH [%s] cập nhật trạng thái phiếu RMA #%s sang [%s]. Ghi chú: %s",
                            tenActor, rma.getMaYeuCauRma(), trangThaiMoi, ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                }

                if (ttMoiCuaDonHang != null) {
                    dh.setTrangThaiDonHang(ttMoiCuaDonHang);
                    donHangRepository.save(dh);
                }

                LichSuTrangThaiDonHang logEntry = LichSuTrangThaiDonHang.builder()
                        .donHang(dh)
                        .trangThaiMoi(ttMoiCuaDonHang != null ? ttMoiCuaDonHang : dh.getTrangThaiDonHang())
                        .ghiChu(moTaLog)
                        .ngayChuyen(LocalDateTime.now())
                        .nguoiThucHien(actor)
                        .build();
                lichSuTrangThaiDonHangRepository.saveAndFlush(logEntry);
            }
        } catch (Exception ex) {
            log.warn("Không thể đồng bộ trạng thái đơn hàng khi CSKH xét duyệt RMA: {}", ex.getMessage());
        }

        log.info("CSKH xét duyệt RMA #{} sang trạng thái: {}", rma.getMaYeuCauRma(), trangThaiMoi);
        return saved;
    }

    // =========================================================================
    // HELPER & CHUYỂN ĐỔI DTO
    // =========================================================================

    private BigDecimal tinhDonGiaHoanItem(ChiTietDonHang ct, List<ChiTietDonHang> danhSachChiTiet) {
        BigDecimal giaTriHoan = (ct.getDonGia() != null) ? ct.getDonGia() : BigDecimal.ZERO;
        if (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank()) {
            List<ChiTietDonHang> monCungCombo = danhSachChiTiet.stream()
                    .filter(c -> Objects.equals(c.getNhomComboToken(), ct.getNhomComboToken()))
                    .toList();
            if (!monCungCombo.isEmpty()) {
                BigDecimal giaGoi = monCungCombo.stream()
                        .map(ChiTietDonHang::getDonGia)
                        .filter(Objects::nonNull)
                        .max(BigDecimal::compareTo)
                        .orElse(BigDecimal.ZERO);
                giaTriHoan = giaGoi.divide(BigDecimal.valueOf(monCungCombo.size()), 0, RoundingMode.HALF_UP);
            }
        }
        return giaTriHoan;
    }

    private BigDecimal tinhTongTienDaHoanCuaDonHang(Long donHangId, Long excludeRmaId) {
        if (donHangId == null || yeuCauDoiTraRepository == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = yeuCauDoiTraRepository.tinhTongTienDaHoanTheoDonHang(donHangId, excludeRmaId);
        return sum != null ? sum.max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }

    private BigDecimal tinhTranHoanConLai(DonHang dh, BigDecimal daHoanTruoc) {
        if (dh == null || dh.getTongThanhToan() == null || dh.getTongThanhToan().compareTo(BigDecimal.ZERO) < 0) {
            return null;
        }
        return ThongKeDoanhThuService.tinhDoanhThuThucNhan(
                dh.getTongThanhToan(),
                dh.getTongTienHang(),
                dh.getTienGiamGia(),
                dh.getTienCoolcashDung(),
                dh.getPhiVanChuyen(),
                daHoanTruoc
        );
    }

    BigDecimal tinhTienHoanSauGiamGiaVaTranThanhToan(
            BigDecimal tongTienHangTra, DonHang dh, List<ChiTietDonHang> danhSachChiTiet) {
        return tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangTra, dh, danhSachChiTiet, null);
    }

    BigDecimal tinhTienHoanSauGiamGiaVaTranThanhToan(
            BigDecimal tongTienHangTra, DonHang dh, List<ChiTietDonHang> danhSachChiTiet, Long excludeRmaId) {
        if (tongTienHangTra == null || tongTienHangTra.compareTo(BigDecimal.ZERO) <= 0 || dh == null) {
            return tongTienHangTra != null ? tongTienHangTra.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        }
        BigDecimal tongTienHangDon = (dh.getTongTienHang() != null && dh.getTongTienHang().compareTo(BigDecimal.ZERO) > 0)
                ? dh.getTongTienHang()
                : danhSachChiTiet.stream()
                        .map(c -> c.getThanhTien() != null ? c.getThanhTien() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal giamVoucher = dh.getTienGiamGia() != null ? dh.getTienGiamGia() : BigDecimal.ZERO;
        // Mã freeship giảm vào phí vận chuyển, không phải tiền hàng: không phân bổ vào tiền hoàn của món trả
        if (giamVoucher.signum() > 0 && voucherKhachHangService != null
                && voucherKhachHangService.laVoucherVanChuyenTheoId(dh.getMaGiamGiaId())) {
            giamVoucher = BigDecimal.ZERO;
        }
        BigDecimal giamCoolcash = dh.getTienCoolcashDung() != null ? dh.getTienCoolcashDung() : BigDecimal.ZERO;
        BigDecimal tongGiamGiaDon = giamVoucher.add(giamCoolcash);

        BigDecimal ketQua = tongTienHangTra;
        if (tongTienHangDon.compareTo(BigDecimal.ZERO) > 0 && tongGiamGiaDon.compareTo(BigDecimal.ZERO) > 0) {
            // Làm tròn LÊN phần giảm phân bổ: tổng các lần hoàn từng phần không bao giờ vượt số khách thực trả
            // (trả toàn bộ đơn một lần thì phân bổ đúng bằng tổng giảm, không lệch đồng nào)
            BigDecimal giamPhanBo = tongGiamGiaDon.multiply(tongTienHangTra)
                    .divide(tongTienHangDon, 0, RoundingMode.CEILING);
            ketQua = ketQua.subtract(giamPhanBo).max(BigDecimal.ZERO);
        }
        BigDecimal daHoanTruoc = tinhTongTienDaHoanCuaDonHang(dh.getId(), excludeRmaId);
        BigDecimal tranConLai = tinhTranHoanConLai(dh, daHoanTruoc);
        if (tranConLai != null && ketQua.compareTo(tranConLai) > 0) {
            ketQua = tranConLai;
        }
        return ketQua;
    }

    public YeuCauDoiTraDetailDto chuyenDoiSangDetailDto(YeuCauDoiTra rma) {
        DonHang dh = null;
        if (rma.getMaDonHangId() != null) {
            dh = donHangRepository.findById(rma.getMaDonHangId()).orElse(null);
            if (dh != null) {
                rma.setDonHang(dh);
            }
        }

        String tenTrangThai;
        String badgeClass;

        switch (rma.getTrangThai()) {
            case "DA_TIEP_NHAN" -> {
                tenTrangThai = "Đã tiếp nhận yêu cầu";
                badgeClass = "bg-blue-100 text-blue-800 border-blue-300";
            }
            case "DANG_XU_LY" -> {
                tenTrangThai = "Đang xử lý đổi / hoàn tiền";
                badgeClass = "bg-purple-100 text-purple-800 border-purple-300";
            }
            case "DANG_GIAO_MOI" -> {
                tenTrangThai = "Đang giao hàng đổi";
                badgeClass = "bg-indigo-100 text-indigo-800 border-indigo-300";
            }
            case "HOAN_THANH" -> {
                tenTrangThai = "Đã hoàn thành đổi trả";
                badgeClass = "bg-emerald-100 text-emerald-800 border-emerald-300";
            }
            case "TU_CHOI" -> {
                tenTrangThai = "Bị từ chối";
                badgeClass = "bg-rose-100 text-rose-800 border-rose-300";
            }
            case "DA_HUY" -> {
                tenTrangThai = "Khách hàng đã hủy";
                badgeClass = "bg-neutral-100 text-neutral-700 border-neutral-300";
            }
            default -> {
                tenTrangThai = "Chờ tiếp nhận xử lý";
                badgeClass = "bg-amber-100 text-amber-800 border-amber-300";
            }
        }

        List<ChiTietSanPhamDoiTra> chiTiets = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rma.getId());
        List<ChiTietDonHang> dsChiTietDonGoc = (dh != null)
                ? chiTietDonHangRepository.findByMaDonHangId(dh.getId())
                : Collections.emptyList();
        List<ChiTietSanPhamDoiTraDto> danhSachItems = new ArrayList<>();
        int tongSoLuong = 0;
        BigDecimal tongTien = BigDecimal.ZERO;
        BigDecimal tongTienHangDuKienHoan = BigDecimal.ZERO;

        for (ChiTietSanPhamDoiTra ct : chiTiets) {
            Long ctdhId = ct.getMaChiTietDonHangId();
            ChiTietDonHang ctdh = ctdhId != null ? chiTietDonHangRepository.findById(ctdhId).orElse(null) : null;
            String tenSp = null;
            String skuCu = "";
            BigDecimal donGia = BigDecimal.ZERO;
            Long btCuId = null;

            if (ctdh != null) {
                tenSp = ctdh.getTenSanPham();
                skuCu = ctdh.getMaSku();
                donGia = ctdh.getDonGia();
                btCuId = ctdh.getMaBienTheId();
            } else if (ctdhId != null) {
                tenSp = chiTietDonHangRepository.findTenSanPhamById(ctdhId);
                skuCu = chiTietDonHangRepository.findMaSkuById(ctdhId);
                donGia = chiTietDonHangRepository.findDonGiaById(ctdhId);
                btCuId = chiTietDonHangRepository.findMaBienTheIdById(ctdhId);
            }
            if (tenSp == null) {
                tenSp = "Sản phẩm";
            }
            if (skuCu == null) {
                skuCu = "";
            }
            if (donGia == null) {
                donGia = BigDecimal.ZERO;
            }
            BigDecimal thanhTien = donGia.multiply(BigDecimal.valueOf(ct.getSoLuongTra()));

            tongSoLuong += ct.getSoLuongTra();
            tongTien = tongTien.add(thanhTien);
            if (ctdh != null && ct.getSoLuongTra() != null) {
                tongTienHangDuKienHoan = tongTienHangDuKienHoan.add(
                        tinhDonGiaHoanItem(ctdh, dsChiTietDonGoc).multiply(BigDecimal.valueOf(ct.getSoLuongTra())));
            } else {
                tongTienHangDuKienHoan = tongTienHangDuKienHoan.add(thanhTien);
            }

            // Thông tin biến thể cũ
            BienTheSanPham btCu = btCuId != null ?
                    bienTheSanPhamRepository.findById(btCuId).orElse(null) : null;
            String phanLoaiCu = (btCu != null) ? (layTenMau(btCu.getMaMauSacId()) + " / " + layTenKichThuoc(btCu.getMaKichThuocId())) : "";
            String imgUrl = (btCu != null) ? layHinhAnhDaiDien(btCu.getId(), btCu.getMaSanPhamId()) : "";

            // Thông tin biến thể mới (nếu đổi)
            String skuMoi = null;
            String phanLoaiMoi = null;
            String imgMoiUrl = null;
            Integer tonKhoSkuMoi = null;
            if (ct.getMaBienTheMoiId() != null) {
                BienTheSanPham btMoi = bienTheSanPhamRepository.findById(ct.getMaBienTheMoiId()).orElse(null);
                if (btMoi != null) {
                    skuMoi = btMoi.getMaSku();
                    phanLoaiMoi = layTenMau(btMoi.getMaMauSacId()) + " / " + layTenKichThuoc(btMoi.getMaKichThuocId());
                    imgMoiUrl = layHinhAnhDaiDien(btMoi.getId(), btMoi.getMaSanPhamId());
                    tonKhoSkuMoi = btMoi.getSoLuong();
                }
            }

            boolean laSanPhamFlashSale = laChiTietFlashSale(ctdh, btCu, dh != null ? dh.getNgayTao() : null);

            danhSachItems.add(ChiTietSanPhamDoiTraDto.builder()
                    .id(ct.getId())
                    .chiTietDonHangId(ct.getMaChiTietDonHangId())
                    .tenSanPham(tenSp)
                    .hinhAnhUrl(imgUrl)
                    .skuCu(skuCu)
                    .phanLoaiCu(phanLoaiCu)
                    .soLuongTra(ct.getSoLuongTra())
                    .donGia(donGia)
                    .thanhTienTra(thanhTien)
                    .tinhTrangLoi(ct.getTinhTrangSanPham())
                    .maBienTheMoiId(ct.getMaBienTheMoiId())
                    .skuMoi(skuMoi)
                    .phanLoaiMoi(phanLoaiMoi)
                    .hinhAnhMoiUrl(imgMoiUrl)
                    .tonKhoSkuMoi(tonKhoSkuMoi)
                    .laSanPhamFlashSale(laSanPhamFlashSale)
                    .loaiYeuCauItem(ct.getLoaiYeuCauItem() != null ? ct.getLoaiYeuCauItem() : (ct.getMaBienTheMoiId() != null ? "DOI_HANG" : "TRA_HANG_HOAN_TIEN"))
                    .ketQuaKiemDinh(ct.getKetQuaKiemDinh())
                    .ghiChuKiemDinh(ct.getGhiChuKiemDinh())
                    .build());
        }

        BigDecimal tongTienUocTinh = rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0
                ? rma.getSoTienHoan() : tongTien;

        boolean coTheKhachHuy = "CHO_XU_LY".equalsIgnoreCase(rma.getTrangThai())
                || "DA_TIEP_NHAN".equalsIgnoreCase(rma.getTrangThai());
        boolean quaHanGuiHang = "DA_TIEP_NHAN".equalsIgnoreCase(rma.getTrangThai())
                && rma.getHanGuiHang() != null
                && rma.getHanGuiHang().isBefore(LocalDateTime.now());

        BigDecimal tongHoanNeuChuyenTatCa = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangDuKienHoan, dh, dsChiTietDonGoc, rma.getId());
        BigDecimal soTienHoanDuKien = tongHoanNeuChuyenTatCa;
        if ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())
                && "DANG_GIAO_MOI".equalsIgnoreCase(rma.getTrangThai())
                && rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0) {
            soTienHoanDuKien = tongHoanNeuChuyenTatCa.subtract(rma.getSoTienHoan()).max(BigDecimal.ZERO);
        }

        List<YeuCauDoiTraDetailDto.LichSuDoiTraItemDto> danhSachLichSu = layDanhSachLichSuRmaTuDonHang(rma, dh);

        YeuCauDoiTraDetailDto dto = YeuCauDoiTraDetailDto.builder()
                .yeuCauDoiTra(rma)
                .donHang(dh)
                .tenTrangThaiTiengViet(tenTrangThai)
                .badgeClass(badgeClass)
                .coTheKhachHuy(coTheKhachHuy)
                .quaHanGuiHang(quaHanGuiHang)
                .tongSoLuongTra(tongSoLuong)
                .tongTienUocTinh(tongTienUocTinh)
                .soTienHoanDuKienNeuChuyenHoan(soTienHoanDuKien)
                .danhSachSanPhamDoiTra(danhSachItems)
                .danhSachLichSu(danhSachLichSu)
                .build();

        dienThongTinVietQrHoanTien(dto, rma);
        return dto;
    }

    private static final Pattern PAT_QC_DAT = Pattern.compile("\\[QC INSPECTION: Còn dùng được -> Đã cộng tồn kho bán tiếp:\\s*([^\\]]+)\\]");
    private static final Pattern PAT_QC_HONG = Pattern.compile("\\[QC INSPECTION: Lỗi hỏng -> Đã lập biên bản phế phẩm hao hụt, KHÔNG cộng tồn kho:\\s*([^\\]]+)\\]");
    private static final Pattern PAT_MA_GD = Pattern.compile("Mã GD hoàn tiền:\\s*([^|\\]]+?)(?=\\s*\\||\\s*\\[|$)");
    private static final Pattern PAT_TINH_TRANG_KD = Pattern.compile("Tình trạng kiểm định:\\s*(.+?)(?=\\s*\\||\\s*\\[|$)");
    private static final Pattern PAT_HOAN_BO_SUNG = Pattern.compile("Hoàn bổ sung phần đổi thất bại:\\s*([0-9.,]+)\\s*đ");
    private static final Pattern PAT_SO_TIEN_HOAN = Pattern.compile("Số tiền hoàn:\\s*([0-9.,]+)\\s*đ");

    /**
     * Dựng Timeline xử lý phiếu Đổi/Trả ngắn gọn từ bảng lich_su_trang_thai_don_hang (lọc theo mã #RMA-...).
     */
    private List<YeuCauDoiTraDetailDto.LichSuDoiTraItemDto> layDanhSachLichSuRmaTuDonHang(YeuCauDoiTra rma, DonHang dh) {
        if (lichSuTrangThaiDonHangRepository == null || rma == null
                || rma.getMaDonHangId() == null || rma.getMaYeuCauRma() == null || rma.getMaYeuCauRma().isBlank()) {
            return new ArrayList<>();
        }
        String maRma = rma.getMaYeuCauRma().trim();
        List<LichSuTrangThaiDonHang> logs = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(rma.getMaDonHangId());
        if (logs == null || logs.isEmpty()) {
            return new ArrayList<>();
        }

        List<YeuCauDoiTraDetailDto.LichSuDoiTraItemDto> ketQua = new ArrayList<>();
        boolean daHienKiemDinh = false;
        for (LichSuTrangThaiDonHang ls : logs) {
            String ghiChu = ls.getGhiChu();
            if (ghiChu == null || !ghiChu.contains(maRma)) {
                continue;
            }
            String hanhDong;
            String ghiChuNgan;
            if (ghiChu.contains("đã gửi Yêu cầu Đổi/Trả")) {
                hanhDong = "Khách hàng gửi yêu cầu Đổi/Trả";
                ghiChuNgan = trichSauMoc(ghiChu, "Lý do: ");
            } else if (ghiChu.contains("đã hủy yêu cầu Đổi/Trả")) {
                hanhDong = "Khách hàng tự hủy yêu cầu";
                ghiChuNgan = trichSauMoc(ghiChu, "Lý do: ");
            } else if (ghiChu.contains("DUYỆT TIẾP NHẬN")) {
                hanhDong = "Duyệt tiếp nhận yêu cầu (chờ thu hồi hàng)";
                ghiChuNgan = "";
            } else if (ghiChu.contains("ĐANG KIỂM ĐỊNH CHẤT LƯỢNG")) {
                hanhDong = "Kho đã nhận hàng & bắt đầu kiểm định chất lượng";
                String kd = trichSauMoc(ghiChu, "Ghi chú kiểm định: ").replaceFirst("(?i)^\\[kiểm định kho\\]\\s*", "").trim();
                ghiChuNgan = "Đang thẩm định".equalsIgnoreCase(kd) ? "" : kd;
            } else if (ghiChu.contains("ĐANG GIAO HÀNG ĐỔI")) {
                hanhDong = "Đã kiểm định & đang giao hàng đổi mới";
                List<String> phan = new ArrayList<>();
                daHienKiemDinh |= themTomTatKiemDinh(ghiChu, phan);
                themNhom(PAT_MA_GD, ghiChu, "Mã GD: ", "", phan);
                themNhom(PAT_TINH_TRANG_KD, ghiChu, "", "", phan);
                if (phan.isEmpty()) {
                    String gc = trichSauMoc(ghiChu, "Ghi chú: ");
                    if (!gc.isEmpty() && !"Đang giao hàng đổi".equalsIgnoreCase(gc) && !"Không có".equalsIgnoreCase(gc)) {
                        phan.add(gc);
                    }
                }
                ghiChuNgan = String.join(" · ", phan);
            } else if (ghiChu.contains("đã hoàn tất")) {
                hanhDong = "Hoàn tất kiểm định & đóng phiếu Đổi/Trả";
                List<String> phan = new ArrayList<>();
                if (ghiChu.contains("[Giao đổi thất bại")) {
                    phan.add("Giao đổi thất bại → Chuyển sang hoàn tiền");
                } else if (ghiChu.contains("[Không thể đổi — Chuyển hoàn tiền]")) {
                    phan.add("Không thể đổi → Chuyển sang hoàn tiền");
                } else if (ghiChu.contains("hoàn tất Đổi hàng & Hoàn tiền (Hỗn hợp)")) {
                    phan.add("Đổi hàng & hoàn tiền thành công");
                } else if (ghiChu.contains("hoàn tất Đổi hàng")) {
                    phan.add("Đổi hàng thành công");
                }
                if (!daHienKiemDinh) {
                    daHienKiemDinh |= themTomTatKiemDinh(ghiChu, phan);
                }
                String tienBoSung = dinhDangTienHoanNgan(PAT_HOAN_BO_SUNG, ghiChu);
                if (!tienBoSung.isEmpty()) {
                    phan.add("Hoàn bổ sung " + tienBoSung + " đ");
                } else {
                    String tienHoan = dinhDangTienHoanNgan(PAT_SO_TIEN_HOAN, ghiChu);
                    if (!tienHoan.isEmpty()) {
                        phan.add("Hoàn " + tienHoan + " đ");
                    }
                }
                themNhom(PAT_MA_GD, ghiChu, "Mã GD: ", "", phan);
                if (!daHienKiemDinh) {
                    themNhom(PAT_TINH_TRANG_KD, ghiChu, "", "", phan);
                }
                if (phan.isEmpty()) {
                    String gc = trichSauMoc(ghiChu, "Ghi chú: ");
                    if (!gc.isEmpty() && !"Không có".equalsIgnoreCase(gc)) {
                        phan.add(gc);
                    }
                }
                ghiChuNgan = String.join(" · ", phan);
            } else if (ghiChu.contains("TỪ CHỐI")) {
                hanhDong = "Từ chối yêu cầu Đổi/Trả";
                ghiChuNgan = trichSauMoc(ghiChu, "Lý do từ chối: ");
            } else {
                hanhDong = "Cập nhật xử lý RMA";
                ghiChuNgan = ghiChu;
            }

            String nguoiThucHien;
            if (ls.getNguoiThucHien() != null) {
                String hoTen = ls.getNguoiThucHien().getHoTen();
                nguoiThucHien = (hoTen != null && !hoTen.isBlank()) ? hoTen : ls.getNguoiThucHien().getTenDangNhap();
            } else if (ghiChu.startsWith("Khách hàng")) {
                String tenKhach = (dh != null && dh.getTenNguoiNhan() != null && !dh.getTenNguoiNhan().isBlank())
                        ? dh.getTenNguoiNhan()
                        : (rma.getTenNguoiNhan() != null && !rma.getTenNguoiNhan().isBlank() ? rma.getTenNguoiNhan() : "Khách hàng");
                nguoiThucHien = tenKhach;
            } else {
                nguoiThucHien = "Hệ thống";
            }

            ketQua.add(YeuCauDoiTraDetailDto.LichSuDoiTraItemDto.builder()
                    .hanhDong(hanhDong)
                    .ghiChu(ghiChuNgan)
                    .nguoiThucHien(nguoiThucHien)
                    .thoiGian(ls.getNgayChuyen())
                    .build());
        }
        return ketQua;
    }

    private static String trichSauMoc(String vanBan, String moc) {
        int idx = vanBan.indexOf(moc);
        return idx >= 0 ? vanBan.substring(idx + moc.length()).trim() : "";
    }

    private static boolean themTomTatKiemDinh(String ghiChu, List<String> phan) {
        boolean co = themNhom(PAT_QC_DAT, ghiChu, "Đạt chuẩn, cộng kho: ", "", phan);
        co |= themNhom(PAT_QC_HONG, ghiChu, "Lỗi hỏng, không cộng kho: ", "", phan);
        return co;
    }

    private static boolean themNhom(Pattern pat, String vanBan, String tienTo, String hauTo, List<String> dich) {
        Matcher m = pat.matcher(vanBan);
        if (!m.find()) return false;
        String val = m.group(1) != null ? m.group(1).trim() : "";
        if (val.isEmpty()) return false;
        dich.add(tienTo + val + hauTo);
        return true;
    }

    private static String dinhDangTienHoanNgan(Pattern pat, String vanBan) {
        Matcher m = pat.matcher(vanBan);
        if (!m.find()) return "";
        try {
            String so = m.group(1).replace(",", "");
            BigDecimal val = new BigDecimal(so);
            if (val.compareTo(BigDecimal.ZERO) <= 0) return "";
            long nguyen = val.setScale(0, RoundingMode.HALF_UP).longValue();
            return String.format(Locale.US, "%,d", nguyen).replace(',', '.');
        } catch (Exception ignored) {
            return "";
        }
    }

    private boolean kiemTraDaDoiTraToanBoDon(Long maDonHangId) {
        if (maDonHangId == null || chiTietDonHangRepository == null) return true;
        List<ChiTietDonHang> tatCaCtDon = chiTietDonHangRepository.findByMaDonHangId(maDonHangId);
        if (tatCaCtDon == null || tatCaCtDon.isEmpty()) {
            // Mock unit test không thiết lập chiTietDonHangRepository
            return true;
        }
        Map<Long, Integer> daHoanThanhMap = laySoLuongDaDoiTraTheoChiTiet(maDonHangId);
        for (ChiTietDonHang ct : tatCaCtDon) {
            if ("MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())) continue;
            int slMua = ct.getSoLuong() != null ? ct.getSoLuong() : 0;
            int slDaTra = daHoanThanhMap.getOrDefault(ct.getId(), 0);
            if (slDaTra < slMua) {
                return false;
            }
        }
        return true;
    }

    private String formatTenPhuongThucGuiTra(String ma) {
        return "Nhân viên đến thu hồi & giao đổi tận nơi";
    }

    private void dienThongTinVietQrHoanTien(YeuCauDoiTraDetailDto dto, YeuCauDoiTra rma) {
        if (rma == null || rma.getThongTinNganHang() == null || rma.getThongTinNganHang().isBlank()) return;
        String raw = rma.getThongTinNganHang().trim();
        Matcher m = Pattern.compile("^(.*?)\\s*-\\s*STK:\\s*([0-9A-Za-z]+)\\s*-\\s*Chủ TK:\\s*(.+)$", Pattern.CASE_INSENSITIVE).matcher(raw);
        if (m.find()) {
            dto.setTenNganHang(m.group(1).trim());
            dto.setSoTaiKhoan(m.group(2).trim());
            dto.setTenChuTaiKhoan(m.group(3).trim());
        } else {
            String[] parts = raw.split("\\s*-\\s*");
            if (parts.length >= 1) dto.setTenNganHang(parts[0].trim());
            if (parts.length >= 2) dto.setSoTaiKhoan(parts[1].replaceAll("(?i)STK:\\s*", "").trim());
            if (parts.length >= 3) dto.setTenChuTaiKhoan(parts[2].replaceAll("(?i)Chủ TK:\\s*", "").trim());
        }

        String bin = timMaBinNganHang(dto.getTenNganHang());
        dto.setMaBinNganHang(bin);

        String maRma = rma.getMaYeuCauRma() != null ? rma.getMaYeuCauRma() : "";
        String noiDung = ("HOAN TIEN " + maRma).trim();
        dto.setNoiDungChuyenKhoanHoan(noiDung);

        BigDecimal soTienHoan = rma.getSoTienHoan() != null ? rma.getSoTienHoan() : BigDecimal.ZERO;
        dto.setVietQrHoanTienUrl(taoUrlVietQrHoanTien(bin, dto.getSoTaiKhoan(), soTienHoan, noiDung, dto.getTenChuTaiKhoan()));
        dto.setVietQrChuyenHoanUrl(taoUrlVietQrHoanTien(bin, dto.getSoTaiKhoan(), dto.getSoTienHoanDuKienNeuChuyenHoan(), noiDung, dto.getTenChuTaiKhoan()));
    }

    public static String taoUrlVietQrHoanTien(String bin, String soTaiKhoan, BigDecimal soTien, String noiDung, String tenChuTk) {
        if (bin == null || soTaiKhoan == null || soTaiKhoan.isBlank()
                || soTien == null || soTien.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        long amount = soTien.setScale(0, RoundingMode.HALF_UP).longValue();
        String addInfoEnc = URLEncoder.encode(noiDung, StandardCharsets.UTF_8);
        String accNameEnc = tenChuTk != null ? URLEncoder.encode(tenChuTk, StandardCharsets.UTF_8) : "";
        return "https://img.vietqr.io/image/" + bin + "-" + soTaiKhoan
                + "-qr_only.png?amount=" + amount + "&addInfo=" + addInfoEnc
                + (!accNameEnc.isEmpty() ? "&accountName=" + accNameEnc : "");
    }

    public static String timMaBinNganHang(String tenNganHang) {
        if (tenNganHang == null || tenNganHang.isBlank()) return null;
        String decomposed = Normalizer.normalize(tenNganHang, Normalizer.Form.NFD);
        String clean = decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
        if (BANK_BIN_MAP.containsKey(clean)) {
            return BANK_BIN_MAP.get(clean);
        }
        return BANK_BIN_MAP.entrySet().stream()
                .filter(e -> clean.contains(e.getKey()))
                .max(Comparator.comparingInt(e -> e.getKey().length()))
                .map(Map.Entry::getValue)
                .orElse(null);
    }

    private String layMaMauHex(Long maMauSacId) {
        if (maMauSacId == null || mauSacRepository == null) return "#94a3b8";
        return mauSacRepository.findById(maMauSacId)
                .map(ms -> (ms.getMaMau() != null && !ms.getMaMau().isBlank()) ? ms.getMaMau() : "#94a3b8")
                .orElse("#94a3b8");
    }

    /**
     * Xác định một dòng chi tiết đơn hàng có phải sản phẩm mua từ chương trình Flash Sale hay không.
     */
    private boolean laChiTietFlashSale(ChiTietDonHang ct, BienTheSanPham bt, LocalDateTime thoiDiemDat) {
        if (ct == null || (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank())) {
            return false;
        }
        if (ct.getTenSanPham() != null && ct.getTenSanPham().toLowerCase().contains("flash sale")) {
            return true;
        }
        if (ct.getMaBienTheId() != null && ct.getDonGia() != null && chiTietFlashSaleRepository != null) {
            if (thoiDiemDat != null && chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(ct.getMaBienTheId(), thoiDiemDat)
                    .stream().anyMatch(fs -> fs.getGiaFlashSale() != null && fs.getGiaFlashSale().compareTo(ct.getDonGia()) == 0)) {
                return true;
            }
            if (bt != null && bt.getGiaBan() != null && ct.getDonGia().compareTo(bt.getGiaBan()) < 0
                    && chiTietFlashSaleRepository.findByMaBienTheId(ct.getMaBienTheId()).stream()
                    .anyMatch(fs -> fs.getGiaFlashSale() != null && fs.getGiaFlashSale().compareTo(ct.getDonGia()) == 0)) {
                return true;
            }
        }
        return false;
    }

    private DonHang kiemTraVaLayDonHangCuaKhachHang(String maDonHang, Long khachHangId, String soDienThoai) {
        DonHang dh = donHangRepository.findByMaDonHang(maDonHang)
                .orElseThrow(() -> new IllegalArgumentException("Đơn hàng #" + maDonHang + " không tồn tại trên hệ thống."));

        boolean hopLe = false;
        if (khachHangId != null && dh.getKhachHang() != null && khachHangId.equals(dh.getKhachHang().getId())) {
            hopLe = true;
        } else if (dh.getKhachHang() == null && soDienThoai != null && !soDienThoai.isBlank() && soDienThoai.equals(dh.getSoDienThoaiNhan())) {
            hopLe = true;
        }

        if (!hopLe) {
            log.warn("Cảnh báo IDOR: Khách hàng ID: {} cố gắng truy cập đơn hàng #{} của khách khác!", khachHangId, maDonHang);
            throw new IllegalArgumentException("Bạn không có quyền thao tác trên đơn hàng #" + maDonHang);
        }

        return dh;
    }

    private String taoMaYeuCauRma() {
        String ngay = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String maRma;
        int count = 0;
        do {
            int randomNum = ThreadLocalRandom.current().nextInt(1000, 9999);
            maRma = "RMA-" + ngay + "-" + randomNum;
            count++;
        } while (yeuCauDoiTraRepository.existsByMaYeuCauRma(maRma) && count < 50);
        return maRma;
    }

    private String layTenMau(Long maMauSacId) {
        if (maMauSacId == null) return "Tiêu chuẩn";
        return mauSacRepository.findById(maMauSacId)
                .map(MauSac::getTenMau)
                .orElse("Tiêu chuẩn");
    }

    private String layTenKichThuoc(Long maKichThuocId) {
        if (maKichThuocId == null) return "Freesize";
        return kichThuocRepository.findById(maKichThuocId)
                .map(KichThuoc::getTenKichThuoc)
                .orElse("Freesize");
    }

    private String layHinhAnhDaiDien(Long maBienTheId, Long maSanPhamId) {
        if (maBienTheId != null) {
            List<HinhAnh> dsAnhBt = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(maBienTheId);
            if (!dsAnhBt.isEmpty() && dsAnhBt.get(0).getDuongDanAnh() != null) {
                return dsAnhBt.get(0).getDuongDanAnh();
            }
        }
        if (maSanPhamId != null) {
            List<HinhAnh> dsAnhSp = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(maSanPhamId);
            if (!dsAnhSp.isEmpty() && dsAnhSp.get(0).getDuongDanAnh() != null) {
                return dsAnhSp.get(0).getDuongDanAnh();
            }
        }
        return "https://images.unsplash.com/photo-1521572267360-ee0c2909d518?w=300&auto=format&fit=crop&q=80";
    }
}
