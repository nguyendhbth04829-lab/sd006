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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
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

    private static final List<String> TRANG_THAI_DANG_XU_LY = List.of("CHO_XU_LY", "DA_TIEP_NHAN", "DANG_XU_LY");

    /**
     * Lấy dữ liệu đơn hàng và danh sách sản phẩm để render form tạo Yêu cầu Đổi/Trả (US24 - Tiêu chí 1 & 2).
     */
    @Transactional(readOnly = true)
    public DonHangDoiTraInfoDto layThongTinDonHangDeDoiTra(String maDonHang, Long khachHangId, String soDienThoai) {
        DonHang dh = kiemTraVaLayDonHangCuaKhachHang(maDonHang, khachHangId, soDienThoai);

        // Kiểm tra trạng thái đơn: chỉ cho phép đơn đã HOAN_THANH
        boolean daHoanThanh = dh.getTrangThaiDonHang() != null &&
                ("HOAN_THANH".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()) || dh.getTrangThaiDonHang().getId() == 4);

        if (!daHoanThanh) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " chưa hoàn thành (giao thành công). Bạn chỉ có thể tạo yêu cầu Đổi/Trả đối với đơn đã nhận hàng.");
        }

        // Kiểm tra xem đơn đã có yêu cầu RMA đang xử lý chưa
        boolean dangCoYeuCau = yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(dh.getId(), TRANG_THAI_DANG_XU_LY);
        if (dangCoYeuCau) {
            throw new IllegalStateException("Đơn hàng #" + maDonHang + " hiện đang có một yêu cầu Đổi/Trả đang được xử lý. Bạn không thể tạo thêm yêu cầu mới lúc này.");
        }

        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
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
            BigDecimal giaTriHoanTien = ct.getDonGia() != null ? ct.getDonGia() : BigDecimal.ZERO;

            if (ct.getNhomComboToken() != null && !ct.getNhomComboToken().isBlank()) {
                String token = ct.getNhomComboToken().trim();
                loaiHang = "COMBO";
                tenCombo = mapTenCombo.getOrDefault(token, "Gói Combo Ưu Đãi");
                List<ChiTietDonHang> monCungCombo = mapCombo.getOrDefault(token, Collections.emptyList());
                int soMonTrongCombo = Math.max(1, monCungCombo.size());
                soLuongMonTrongCombo = soMonTrongCombo;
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
                                .tenMau(layTenMau(b.getMaMauSacId()))
                                .maMau(layMaMau(b.getMaMauSacId()))
                                .tenKichThuoc(layTenKichThuoc(b.getMaKichThuocId()))
                                .giaBan(b.getGiaBan())
                                .soLuongTon(b.getSoLuong())
                                .hinhAnhUrl(layHinhAnhDaiDien(b.getId(), spId))
                                .build());
                    }
                }
            }

            boolean isMatHang = "MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem());
            boolean daDanhGia = (danhGiaSanPhamRepository != null && ct.getId() != null)
                    && danhGiaSanPhamRepository.existsByMaChiTietDonHangId(ct.getId());
            String lyDoKhongChoDoiTra = null;
            if (isMatHang) {
                lyDoKhongChoDoiTra = "Sản phẩm '" + ct.getTenSanPham() + "' đã bị thất lạc trong quá trình vận chuyển và đã được hoàn tất hoàn tiền / khấu trừ hóa đơn. Không áp dụng chính sách Đổi/Trả.";
            } else if (daDanhGia) {
                lyDoKhongChoDoiTra = "Sản phẩm '" + ct.getTenSanPham() + "' đã được đánh giá chất lượng sản phẩm nên không đủ điều kiện tạo yêu cầu Đổi/Trả theo chính sách của SIMPLAIN.";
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
                    .soLuongMua(ct.getSoLuong())
                    .thanhTien(ct.getThanhTien())
                    .hinhAnhUrl(imgUrl)
                    .maComboId(ct.getMaComboId())
                    .nhomComboToken(ct.getNhomComboToken())
                    .tenCombo(tenCombo)
                    .loaiHang(loaiHang)
                    .giaTriHoanTien(giaTriHoanTien)
                    .coBienTheFlashSaleKhaDung(coBienTheFlashSaleKhaDung)
                    .soLuongMonTrongCombo(soLuongMonTrongCombo)
                    .danhSachBienTheDoi(dsBienTheKhaDung)
                    .daDanhGia(daDanhGia)
                    .matHang(isMatHang)
                    .trangThaiItem(ct.getTrangThaiItem())
                    .lyDoKhongChoDoiTra(lyDoKhongChoDoiTra)
                    .build());
        }

        List<ItemDoiTraFormDto> monKhaDung = items.stream().filter(it -> !it.isMatHang()).toList();
        boolean daDanhGiaHet = !monKhaDung.isEmpty() && monKhaDung.stream().allMatch(ItemDoiTraFormDto::isDaDanhGia);
        if (daDanhGiaHet) {
            throw new IllegalStateException("Tất cả sản phẩm đã nhận trong đơn hàng #" + maDonHang + " đã được bạn gửi đánh giá chất lượng sản phẩm. Theo chính sách của SIMPLAIN, sản phẩm sau khi đã hoàn tất đánh giá sẽ không đủ điều kiện tạo yêu cầu Đổi/Trả!");
        }

        return DonHangDoiTraInfoDto.builder()
                .donHang(dh)
                .ngayHoanThanh(dh.getNgayTao())
                .hopLeDeDoiTra(true)
                .daDanhGiaHet(daDanhGiaHet)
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

        // 1. Kiểm tra đơn hàng hợp lệ & quyền sở hữu chống IDOR
        DonHang dh = kiemTraVaLayDonHangCuaKhachHang(req.getMaDonHang(), khachHangId, soDienThoai);

        boolean daHoanThanh = dh.getTrangThaiDonHang() != null &&
                ("HOAN_THANH".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()) || dh.getTrangThaiDonHang().getId() == 4);
        if (!daHoanThanh) {
            String ttHienTai = dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getMaTrangThai() : "";
            if ("DANG_DOI_TRA".equalsIgnoreCase(ttHienTai)) {
                throw new IllegalStateException("Đơn hàng #" + dh.getMaDonHang() + " đang trong quy trình Đổi/Trả, không thể tạo thêm yêu cầu mới!");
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

        // Chặn tạo trùng lặp
        if (yeuCauDoiTraRepository.existsByMaDonHangIdAndTrangThaiIn(dh.getId(), TRANG_THAI_DANG_XU_LY)) {
            throw new IllegalStateException("Đơn hàng đang có một yêu cầu Đổi/Trả chưa hoàn tất.");
        }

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
        // Mỗi dòng đơn hàng chỉ được xuất hiện 1 lần (chặn gửi trùng để nhân tiền hoàn / cộng kho)
        long soDongKhacNhau = selectedItems.stream().map(ChiTietDoiTraItemRequest::getChiTietDonHangId).distinct().count();
        if (soDongKhacNhau != selectedItems.size()) {
            throw new IllegalArgumentException("Mỗi sản phẩm trong đơn chỉ được chọn đổi/trả một lần (không được chọn trùng lặp) trong một yêu cầu.");
        }

        Map<Long, ChiTietDonHang> mapChiTiet = new HashMap<>();
        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
        for (ChiTietDonHang ct : danhSachChiTiet) {
            mapChiTiet.put(ct.getId(), ct);
        }

        // 2.0. Chặn đổi/trả sản phẩm bị thất lạc (MAT_HANG) hoặc đã đánh giá chất lượng sản phẩm (US15, US24, US35)
        for (ChiTietDoiTraItemRequest itemReq : selectedItems) {
            ChiTietDonHang ct = mapChiTiet.get(itemReq.getChiTietDonHangId());
            if (ct != null && "MAT_HANG".equalsIgnoreCase(ct.getTrangThaiItem())) {
                throw new IllegalArgumentException("Sản phẩm '" + ct.getTenSanPham() + "' đã bị thất lạc trong quá trình vận chuyển và đã được hoàn tiền / khấu trừ hóa đơn. Không thể tạo yêu cầu Đổi/Trả cho sản phẩm này!");
            }
            if (ct != null && danhGiaSanPhamRepository != null && danhGiaSanPhamRepository.existsByMaChiTietDonHangId(ct.getId())) {
                throw new IllegalArgumentException("Sản phẩm '" + ct.getTenSanPham() + "' đã được bạn gửi đánh giá chất lượng sản phẩm nên không thể tạo yêu cầu Đổi/Trả. Theo quy định chính sách của Simplain, sản phẩm sau khi đã hoàn tất đánh giá sẽ không đủ điều kiện đổi/trả!");
            }
        }

        // 2.1. VALIDATE GÓI COMBO: Mua Combo bắt buộc phải đổi/trả trọn bộ tất cả các món trong Combo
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

            if (!selectedInCombo.isEmpty()) {
                for (ChiTietDonHang mon : monInCombo) {
                    if (danhGiaSanPhamRepository != null && danhGiaSanPhamRepository.existsByMaChiTietDonHangId(mon.getId())) {
                        throw new IllegalArgumentException("Sản phẩm '" + mon.getTenSanPham() + "' trong gói Combo đã được bạn gửi đánh giá chất lượng sản phẩm. Do sản phẩm mua theo Combo bắt buộc phải đổi/trả trọn bộ, gói Combo này hiện không đủ điều kiện để đổi/trả!");
                    }
                }
            }

            if (!selectedInCombo.isEmpty() && selectedInCombo.size() < monInCombo.size()) {
                throw new IllegalArgumentException("Sản phẩm thuộc gói Combo bắt buộc phải đổi/trả trọn bộ tất cả các món trong Combo ("
                        + monInCombo.size() + " món, bạn mới chọn " + selectedInCombo.size() + " món). Vui lòng tick chọn đầy đủ tất cả sản phẩm của gói Combo này!");
            }

            if (selectedInCombo.size() == monInCombo.size()) {
                ChiTietDoiTraItemRequest firstReq = selectedItemMap.get(monInCombo.get(0).getId());
                Integer firstQty = firstReq != null ? firstReq.getSoLuongTra() : null;
                boolean soLuongDongNhat = monInCombo.stream().allMatch(c -> {
                    ChiTietDoiTraItemRequest r = selectedItemMap.get(c.getId());
                    return r != null && Objects.equals(r.getSoLuongTra(), firstQty);
                });
                if (!soLuongDongNhat) {
                    throw new IllegalArgumentException("Các món trong cùng gói Combo bắt buộc phải có số lượng đổi/trả bằng nhau!");
                }

                String firstAction = firstReq != null && firstReq.getLoaiYeuCauItem() != null && !firstReq.getLoaiYeuCauItem().isBlank()
                        ? firstReq.getLoaiYeuCauItem() : req.getLoaiDoiTra();
                boolean loaiHanhDongDongNhat = monInCombo.stream().allMatch(c -> {
                    ChiTietDoiTraItemRequest r = selectedItemMap.get(c.getId());
                    String monAction = r != null && r.getLoaiYeuCauItem() != null && !r.getLoaiYeuCauItem().isBlank()
                            ? r.getLoaiYeuCauItem() : req.getLoaiDoiTra();
                    return Objects.equals(monAction, firstAction);
                });
                if (!loaiHanhDongDongNhat) {
                    throw new IllegalArgumentException("Sản phẩm thuộc gói Combo bắt buộc phải lựa chọn chung một hình thức: Hoặc là cùng Đổi hàng, hoặc là cùng Trả hàng hoàn tiền trọn gói!");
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

            if (itemReq.getSoLuongTra() > ct.getSoLuong()) {
                throw new IllegalArgumentException("Số lượng đổi/trả (" + itemReq.getSoLuongTra() +
                        ") vượt quá số lượng đã mua (" + ct.getSoLuong() + ") của sản phẩm: " + ct.getTenSanPham());
            }

            if (itemReq.getTinhTrangSanPham() == null || itemReq.getTinhTrangSanPham().trim().length() < 3) {
                throw new IllegalArgumentException("Vui lòng nhập rõ tình trạng lỗi của sản phẩm: " + ct.getTenSanPham());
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
                    throw new IllegalArgumentException("Vui lòng chọn SKU mới (màu/size) muốn đổi cho sản phẩm: " + ct.getTenSanPham());
                }
                BienTheSanPham btMoi = bienTheSanPhamRepository.findById(itemReq.getMaBienTheMoiId())
                        .orElseThrow(() -> new IllegalArgumentException("Biến thể mới muốn đổi không tồn tại!"));

                if (!Boolean.TRUE.equals(btMoi.getKichHoat())) {
                    throw new IllegalArgumentException("Biến thể mới được chọn đang tạm ngừng kinh doanh.");
                }

                // Chống tráo hàng: Biến thể mới muốn đổi PHẢI thuộc cùng sản phẩm đã mua và không được đắt hơn
                if (btCu == null || btCu.getMaSanPhamId() == null || !Objects.equals(btCu.getMaSanPhamId(), btMoi.getMaSanPhamId())) {
                    throw new IllegalArgumentException("Chỉ được phép đổi sang biến thể (màu/size) thuộc CÙNG một sản phẩm! Biến thể SKU ["
                            + btMoi.getMaSku() + "] không thuộc sản phẩm '" + ct.getTenSanPham() + "'.");
                }
                if (btCu.getGiaBan() != null && btMoi.getGiaBan() != null && btMoi.getGiaBan().compareTo(btCu.getGiaBan()) > 0) {
                    throw new IllegalArgumentException("Không thể đổi ngang sang biến thể có giá bán cao hơn sản phẩm đã mua!");
                }

                if (btMoi.getSoLuong() == null || btMoi.getSoLuong() < itemReq.getSoLuongTra()) {
                    throw new IllegalArgumentException("Biến thể mới được chọn (SKU: " + btMoi.getMaSku() +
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
        String chuoiAnhMinhChung = dsAnhMinhChung.isEmpty() ? null : String.join(",", dsAnhMinhChung);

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
                    : (coItemHoan ? "Trả hàng hoàn tiền" : "Đổi sang sản phẩm/SKU mới");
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
                return List.of("HOAN_THANH", "DANG_GIAO_MOI");
            case "HOAN_THANH":
            case "TU_CHOI":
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

        // 2. Nếu giữ nguyên trạng thái
        if (cur.equalsIgnoreCase(target)) {
            if ("DANG_XU_LY".equalsIgnoreCase(cur) || "DANG_GIAO_MOI".equalsIgnoreCase(cur)
                    || "DA_TIEP_NHAN".equalsIgnoreCase(cur) || "CHO_XU_LY".equalsIgnoreCase(cur)) {
                return;
            }
        }

        // 3. Validate quy trình State Machine theo từng bước
        switch (cur) {
            case "CHO_XU_LY":
                // Từ Bước 1 (Chờ xử lý): Chỉ được sang Bước 2 (Đã tiếp nhận) hoặc Từ chối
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
                // Từ Bước 2 (Đã tiếp nhận): Chỉ được sang Bước 3 (Hàng về kho kiểm định) hoặc Từ chối (quá hạn gửi)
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
                // Từ Bước 3 (Đang kiểm định kho):
                // - Phiếu có Đổi hàng (DOI_HANG / HON_HOP): chuyển sang DANG_GIAO_MOI (hoặc TU_CHOI; riêng DOI_HANG được chuyển thẳng HOAN_THANH nếu hết hàng -> chuyển hoàn tiền).
                // - Phiếu Hoàn tiền (TRA_HANG_HOAN_TIEN): chuyển sang HOAN_THANH hoặc TU_CHOI (cấm DANG_GIAO_MOI).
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
                // Từ Bước 4 (Đang giao hàng đổi): Chỉ được sang HOAN_THANH (giao xong hoặc chuyển hoàn tiền nếu giao thất bại) hoặc lưu ghi chú
                if (!"HOAN_THANH".equalsIgnoreCase(target) && !"DANG_GIAO_MOI".equalsIgnoreCase(target)) {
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

        if ("DANG_XU_LY".equalsIgnoreCase(target) || "DANG_GIAO_MOI".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().length() < 5) {
                throw new IllegalArgumentException("Vui lòng nhập ghi chú kiểm định/xử lý (tối thiểu 5 ký tự)!");
            }
        }

        if ("HOAN_THANH".equalsIgnoreCase(target)) {
            if (req.getGhiChuAdmin() == null || req.getGhiChuAdmin().trim().length() < 5) {
                throw new IllegalArgumentException("Vui lòng nhập ghi chú xác nhận hoàn tất (tối thiểu 5 ký tự)!");
            }
            if ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra())
                    || "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())
                    || chuyenHoanTien) {
                if (req.getMaGiaoDichNganHang() == null || req.getMaGiaoDichNganHang().trim().isBlank()) {
                    throw new IllegalArgumentException("Vui lòng nhập Mã giao dịch ngân hàng / Ủy nhiệm chi hoàn tiền để xác thực thanh toán hoàn tất cho khách hàng!");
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

        String trangThaiMoi = req.getTrangThaiMoi();

        // 1. Validate State Machine chuyển đổi trạng thái nghiêm ngặt (Chống nhảy cóc từ 1 sang 3, đảo ngược phi logic)
        kiemTraChuyenDoiTrangThaiRmaHopLe(rma.getTrangThai(), trangThaiMoi, req, rma);

        // Xử lý gửi lại ảnh bill cho khách (Tải từ máy tính HOẶC Dán link URL)
        if (fileBill != null && !fileBill.isEmpty()) {
            String pathBill = luuFileBill(fileBill);
            rma.setHinhAnhBill(pathBill);
            log.info("Đã lưu ảnh bill tải lên từ máy tính cho RMA #{}: {}", rma.getMaYeuCauRma(), pathBill);
        } else if (req.getHinhAnhBill() != null && !req.getHinhAnhBill().isBlank()) {
            rma.setHinhAnhBill(req.getHinhAnhBill().trim());
            log.info("Đã lưu URL ảnh bill dán link cho RMA #{}: {}", rma.getMaYeuCauRma(), req.getHinhAnhBill().trim());
        }

        // 2. Bổ sung ghi chú kiểm định hàng về kho (Tiêu chí 3)
        String trangThaiCu = rma.getTrangThai();
        String ghiChuMoi = req.getGhiChuAdmin() != null ? req.getGhiChuAdmin().trim() : "";
        if ("DANG_XU_LY".equalsIgnoreCase(trangThaiMoi) && !ghiChuMoi.isBlank()) {
            if (!ghiChuMoi.toLowerCase().startsWith("[kiểm định kho]") && !ghiChuMoi.toLowerCase().startsWith("kiểm định:")) {
                ghiChuMoi = "[Kiểm định kho] " + ghiChuMoi;
            }
        }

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

        // 3. Xử lý tồn kho & kiểm định khi xuất đổi (DANG_GIAO_MOI) hoặc hoàn tất trực tiếp từ kiểm định
        if (canChayKiemDinhKho) {
            List<ChiTietSanPhamDoiTra> chiTiets = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rma.getId());

            java.util.Map<Long, String> ketQuaTheoMon = req.getKetQuaKiemDinhTheoMon() != null
                    ? req.getKetQuaKiemDinhTheoMon() : Collections.emptyMap();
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

            DonHang dhGoc = (rma.getMaDonHangId() != null)
                    ? donHangRepository.findById(rma.getMaDonHangId()).orElse(null)
                    : null;
            LocalDateTime ngayTaoDonHang = dhGoc != null ? dhGoc.getNgayTao() : null;
            List<ChiTietDonHang> dsChiTietDonGoc = (dhGoc != null)
                    ? chiTietDonHangRepository.findByMaDonHangId(dhGoc.getId())
                    : Collections.emptyList();
            Map<Long, ChiTietDonHang> mapChiTietDonHang = dsChiTietDonGoc.stream()
                    .collect(Collectors.toMap(ChiTietDonHang::getId, item -> item, (a, b) -> a));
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

                // 1. Với món Đổi hàng (không chuyển sang hoàn tiền): trừ tồn kho SKU mới nguyên tử
                if (!chuyenHoanTuKiemDinh && itemLaDoi && ct.getMaBienTheMoiId() != null) {
                    int row = bienTheSanPhamRepository.truTonKhoAtomic(ct.getMaBienTheMoiId(), ct.getSoLuongTra());
                    if (row == 0) {
                        throw new IllegalStateException("Biến thể SKU mới muốn đổi không đủ số lượng tồn kho để xuất hàng giao đổi!");
                    }
                }

                String kqRieng = ct.getId() != null ? ketQuaTheoMon.get(ct.getId()) : null;
                String ketQuaMon = (kqRieng != null && !kqRieng.isBlank()) ? kqRieng.trim().toUpperCase() : ketQuaChung;
                boolean monConDungDuoc = "CON_DUNG_DUOC".equals(ketQuaMon);
                ct.setKetQuaKiemDinh(ketQuaMon);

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

                if (monConDungDuoc) {
                    if (btId != null && btId > 0) {
                        bienTheSanPhamRepository.hoanTonKhoAtomic(btId, ct.getSoLuongTra());
                        log.info("RMA QC: Hàng {} còn dùng được -> Đã cộng {} sản phẩm vào tồn kho SKU: {}",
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
            if (chiTiets.isEmpty() && ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra())
                    || "HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra()))) {
                coMonHoanTien = true;
            }
            if (chuyenHoanTuKiemDinh) {
                loaiDoiTraMoi = "TRA_HANG_HOAN_TIEN";
                soTienHoanMoi = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangChuyenHoan, dhGoc, dsChiTietDonGoc);
                if (req.getThongTinNganHang() != null && !req.getThongTinNganHang().isBlank()) {
                    thongTinNganHangMoi = req.getThongTinNganHang().trim();
                }
                ghiChuMoi = "[Không thể đổi — Chuyển hoàn tiền] " + ghiChuMoi;
            }
            if (coMonHoanTien && "HOAN_THANH".equalsIgnoreCase(trangThaiMoi)
                    && req.getMaGiaoDichNganHang() != null && !req.getMaGiaoDichNganHang().isBlank()) {
                ghiChuMoi += (ghiChuMoi.isBlank() ? "" : " | ") + "Mã GD hoàn tiền: " + req.getMaGiaoDichNganHang().trim();
            }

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
            loaiDoiTraMoi = "TRA_HANG_HOAN_TIEN";
            soTienHoanMoi = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangChuyenHoan, dhGoc, dsChiTietDonGoc);
            if (req.getThongTinNganHang() != null && !req.getThongTinNganHang().isBlank()) {
                thongTinNganHangMoi = req.getThongTinNganHang().trim();
            }
            ghiChuMoi = "[Giao đổi thất bại — Chuyển hoàn tiền] " + ghiChuMoi;
            if (req.getMaGiaoDichNganHang() != null && !req.getMaGiaoDichNganHang().isBlank()) {
                ghiChuMoi += " | Mã GD hoàn tiền: " + req.getMaGiaoDichNganHang().trim();
            }
        } else if ("HOAN_THANH".equalsIgnoreCase(trangThaiMoi) && "DANG_GIAO_MOI".equalsIgnoreCase(trangThaiCu)) {
            if ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())
                    && req.getMaGiaoDichNganHang() != null && !req.getMaGiaoDichNganHang().isBlank()) {
                ghiChuMoi += (ghiChuMoi.isBlank() ? "" : " | ") + "Mã GD hoàn tiền: " + req.getMaGiaoDichNganHang().trim();
            }
        }

        // Tái gắn kết thực thể RMA từ database sau khi chạy Modifying atomic queries (đảm bảo entity luôn Managed, không bị Detached)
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
                String moTaLog;

                if ("TU_CHOI".equalsIgnoreCase(trangThaiMoi)) {
                    // Từ chối RMA -> Khôi phục đơn hàng về trạng thái HOAN_THANH
                    ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                            .orElse(dh.getTrangThaiDonHang());
                    moTaLog = String.format("CSKH [%s] đã TỪ CHỐI yêu cầu Đổi/Trả [#%s]. Đơn hàng được khôi phục về trạng thái [Hoàn thành]. Lý do từ chối: %s",
                            tenActor, rma.getMaYeuCauRma(), ghiChuMoi);
                } else if ("HOAN_THANH".equalsIgnoreCase(trangThaiMoi)) {
                    // Hoàn tất RMA -> Chuyển sang DA_TRA_HANG hoặc DA_DOI_HANG & thu hồi điểm thưởng nếu có hoàn tiền
                    if ("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(rma.getLoaiDoiTra())) {
                        String oldOrderStatus = (dh.getTrangThaiDonHang() != null && dh.getTrangThaiDonHang().getMaTrangThai() != null)
                                ? dh.getTrangThaiDonHang().getMaTrangThai()
                                : "";
                        boolean daKetThucTruocDo = "DA_TRA_HANG".equalsIgnoreCase(oldOrderStatus)
                                || "DA_HUY".equalsIgnoreCase(oldOrderStatus)
                                || "GIAO_THAT_BAI".equalsIgnoreCase(oldOrderStatus)
                                || "HANG_THAT_LAC".equalsIgnoreCase(oldOrderStatus);
                        ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DA_TRA_HANG")
                                .orElse(dh.getTrangThaiDonHang());
                        if (rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0) {
                            loyaltyHoiVienService.thuHoiDiemKhiTraHang(dh.getId(), rma.getSoTienHoan());
                        }
                        boolean daHoanVoucher = false;
                        if (!daKetThucTruocDo && dh.getMaGiamGiaId() != null && voucherKhachHangService != null) {
                            Long khId = dh.getKhachHang() != null ? dh.getKhachHang().getId() : null;
                            voucherKhachHangService.hoanLuotSuDungVoucherKhiHuyDon(dh.getMaGiamGiaId(), khId, dh.getTienGiamGia());
                            daHoanVoucher = true;
                        }
                        moTaLog = String.format("CSKH [%s] đã hoàn tất Trả hàng & Hoàn tiền qua RMA [#%s]. Đơn hàng chuyển sang trạng thái [Đã trả hàng (Hoàn tiền)]. Số tiền hoàn: %s đ.%s Ghi chú: %s",
                                tenActor, rma.getMaYeuCauRma(),
                                rma.getSoTienHoan() != null ? rma.getSoTienHoan().toString() : "0",
                                daHoanVoucher ? " Đã hoàn lại lượt dùng Voucher cho khách hàng." : "",
                                ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                    } else if ("HON_HOP".equalsIgnoreCase(rma.getLoaiDoiTra())) {
                        ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DA_DOI_HANG").orElse(null);
                        if (ttMoiCuaDonHang == null) {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                                    .orElse(dh.getTrangThaiDonHang());
                        }
                        if (rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0) {
                            // Thu hồi điểm thưởng tương ứng phần tiền hoàn và trừ phần tiền hoàn khỏi doanh thu đơn
                            loyaltyHoiVienService.thuHoiDiemKhiTraHang(dh.getId(), rma.getSoTienHoan());
                            BigDecimal thanhToanHienTai = dh.getTongThanhToan() != null ? dh.getTongThanhToan() : BigDecimal.ZERO;
                            dh.setTongThanhToan(thanhToanHienTai.subtract(rma.getSoTienHoan()).max(BigDecimal.ZERO));
                        }
                        moTaLog = String.format("CSKH [%s] đã hoàn tất Đổi hàng & Hoàn tiền (Hỗn hợp) qua RMA [#%s]. Số tiền hoàn: %s đ. Ghi chú: %s",
                                tenActor, rma.getMaYeuCauRma(),
                                rma.getSoTienHoan() != null ? rma.getSoTienHoan().toString() : "0",
                                ghiChuMoi.isBlank() ? "Không có" : ghiChuMoi);
                    } else {
                        ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("DA_DOI_HANG")
                                .orElse(null);
                        if (ttMoiCuaDonHang == null) {
                            ttMoiCuaDonHang = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                                    .orElse(dh.getTrangThaiDonHang());
                        }
                        moTaLog = String.format("CSKH [%s] đã hoàn tất Đổi hàng sang SKU mới qua RMA [#%s]. Đã trừ kho và giao hàng mới thành công. Đơn hàng chuyển sang trạng thái [Đã đổi hàng]. Ghi chú: %s",
                                tenActor, rma.getMaYeuCauRma(),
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
                    moTaLog = String.format("CSKH [%s] đã kiểm định đạt và xuất kho ĐANG GIAO HÀNG ĐỔI cho RMA [#%s]. Ghi chú: %s",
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
                lichSuTrangThaiDonHangRepository.save(logEntry);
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

    private BigDecimal tinhTienHoanSauGiamGiaVaTranThanhToan(
            BigDecimal tongTienHangTra, DonHang dh, List<ChiTietDonHang> danhSachChiTiet) {
        if (tongTienHangTra == null || tongTienHangTra.compareTo(BigDecimal.ZERO) <= 0 || dh == null) {
            return tongTienHangTra != null ? tongTienHangTra.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        }
        BigDecimal tongTienHangDon = (dh.getTongTienHang() != null && dh.getTongTienHang().compareTo(BigDecimal.ZERO) > 0)
                ? dh.getTongTienHang()
                : danhSachChiTiet.stream()
                        .map(c -> c.getThanhTien() != null ? c.getThanhTien() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal giamVoucher = dh.getTienGiamGia() != null ? dh.getTienGiamGia() : BigDecimal.ZERO;
        BigDecimal giamCoolcash = dh.getTienCoolcashDung() != null ? dh.getTienCoolcashDung() : BigDecimal.ZERO;
        BigDecimal tongGiamGiaDon = giamVoucher.add(giamCoolcash);

        BigDecimal ketQua = tongTienHangTra;
        if (tongTienHangDon.compareTo(BigDecimal.ZERO) > 0 && tongGiamGiaDon.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal giamPhanBo = tongGiamGiaDon.multiply(tongTienHangTra)
                    .divide(tongTienHangDon, 0, RoundingMode.HALF_UP);
            ketQua = ketQua.subtract(giamPhanBo).max(BigDecimal.ZERO);
        }
        if (dh.getTongThanhToan() != null && dh.getTongThanhToan().compareTo(BigDecimal.ZERO) >= 0
                && ketQua.compareTo(dh.getTongThanhToan()) > 0) {
            ketQua = dh.getTongThanhToan();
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
            if (ct.getMaBienTheMoiId() != null) {
                BienTheSanPham btMoi = bienTheSanPhamRepository.findById(ct.getMaBienTheMoiId()).orElse(null);
                if (btMoi != null) {
                    skuMoi = btMoi.getMaSku();
                    phanLoaiMoi = layTenMau(btMoi.getMaMauSacId()) + " / " + layTenKichThuoc(btMoi.getMaKichThuocId());
                    imgMoiUrl = layHinhAnhDaiDien(btMoi.getId(), btMoi.getMaSanPhamId());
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
                    .laSanPhamFlashSale(laSanPhamFlashSale)
                    .loaiYeuCauItem(ct.getLoaiYeuCauItem() != null ? ct.getLoaiYeuCauItem() : (ct.getMaBienTheMoiId() != null ? "DOI_HANG" : "TRA_HANG_HOAN_TIEN"))
                    .ketQuaKiemDinh(ct.getKetQuaKiemDinh())
                    .build());
        }

        BigDecimal soTienHoanDuKien = tinhTienHoanSauGiamGiaVaTranThanhToan(tongTienHangDuKienHoan, dh, dsChiTietDonGoc);

        return YeuCauDoiTraDetailDto.builder()
                .yeuCauDoiTra(rma)
                .donHang(dh)
                .tenTrangThaiTiengViet(tenTrangThai)
                .badgeClass(badgeClass)
                .tongSoLuongTra(tongSoLuong)
                .tongTienUocTinh(rma.getSoTienHoan() != null && rma.getSoTienHoan().compareTo(BigDecimal.ZERO) > 0 ? rma.getSoTienHoan() : tongTien)
                .soTienHoanDuKienNeuChuyenHoan(soTienHoanDuKien)
                .danhSachSanPhamDoiTra(danhSachItems)
                .build();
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

    private String layMaMau(Long maMauSacId) {
        if (maMauSacId == null) return "#94a3b8";
        return mauSacRepository.findById(maMauSacId)
                .map(MauSac::getMaMau)
                .filter(m -> m != null && !m.isBlank())
                .orElse("#94a3b8");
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
