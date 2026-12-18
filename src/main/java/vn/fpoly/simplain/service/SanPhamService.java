package vn.fpoly.simplain.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ xử lý nghiệp vụ và Validate chuyên nghiệp cho Quản lý Thông tin chung Sản phẩm (US08)
 * và Tìm kiếm & Lọc danh sách sản phẩm trên Storefront cho Khách hàng (US10).
 *
 * <p>Đáp ứng tiêu chí US08 & US10:
 * 1. Tạo san_pham gắn với danh mục (ma_danh_muc_id) và bộ sưu tập tùy chọn (ma_bo_suu_tap_id).
 * 2. Nhập và chuẩn hóa chất liệu (chat_lieu), form dáng (form_dang), mô tả chi tiết (mo_ta_chi_tiet), hướng dẫn chọn size.
 * 3. Hiển thị Grid sản phẩm, Tìm kiếm text và Lọc đa tiêu chí theo Giá, Màu, Size, Danh mục trên Storefront (US10).
 * 4. Bảo vệ toàn vẹn dữ liệu khi xóa: Chặn xóa sản phẩm đang có biến thể SKU, hình ảnh, combo hoặc đánh giá.
 */
@Service
public class SanPhamService {

    public static final String ANH_MAC_DINH_STOREFRONT =
            "https://images.unsplash.com/photo-1581655353564-df123a1eb820?w=500&auto=format&fit=crop&q=80";

    private final SanPhamRepository sanPhamRepository;
    private final DanhMucRepository danhMucRepository;
    private final BoSuuTapRepository boSuuTapRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final ChatLieuRepository chatLieuRepository;
    private final FormDangRepository formDangRepository;
    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private GoiComboRepository goiComboRepository;

    @Autowired
    public SanPhamService(SanPhamRepository sanPhamRepository,
                          DanhMucRepository danhMucRepository,
                          BoSuuTapRepository boSuuTapRepository,
                          BienTheSanPhamRepository bienTheSanPhamRepository,
                          HinhAnhRepository hinhAnhRepository,
                          MauSacRepository mauSacRepository,
                          KichThuocRepository kichThuocRepository,
                          ChatLieuRepository chatLieuRepository,
                          FormDangRepository formDangRepository,
                          JdbcTemplate jdbcTemplate) {
        this.sanPhamRepository = sanPhamRepository;
        this.danhMucRepository = danhMucRepository;
        this.boSuuTapRepository = boSuuTapRepository;
        this.bienTheSanPhamRepository = bienTheSanPhamRepository;
        this.hinhAnhRepository = hinhAnhRepository;
        this.mauSacRepository = mauSacRepository;
        this.kichThuocRepository = kichThuocRepository;
        this.chatLieuRepository = chatLieuRepository;
        this.formDangRepository = formDangRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Lấy danh sách sản phẩm có phân trang, tìm kiếm đa tiêu chí và lọc theo danh mục, bộ sưu tập, form dáng, trạng thái (US08).
     */
    @Transactional(readOnly = true)
    public Page<SanPham> layDanhSachPhanTrang(String tuKhoa,
                                              Long maDanhMucId,
                                              Long maBoSuuTapId,
                                              String formDang,
                                              Boolean kichHoat,
                                              Pageable pageable) {
        return layDanhSachPhanTrang(tuKhoa, maDanhMucId, maBoSuuTapId, formDang, null, null, null, null, kichHoat, pageable);
    }

    /**
     * Lấy danh sách sản phẩm có phân trang, tìm kiếm đa tiêu chí kèm lọc theo chất liệu và khoảng giá tiền (US08 & US10).
     */
    @Transactional(readOnly = true)
    public Page<SanPham> layDanhSachPhanTrang(String tuKhoa,
                                              Long maDanhMucId,
                                              Long maBoSuuTapId,
                                              String formDang,
                                              String chatLieu,
                                              Long maChatLieuId,
                                              BigDecimal giaTu,
                                              BigDecimal giaDen,
                                              Boolean kichHoat,
                                              Pageable pageable) {
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String formDangChuan = (formDang != null && !formDang.isBlank()) ? formDang.trim() : null;
        String chatLieuChuan = (chatLieu != null && !chatLieu.isBlank()) ? chatLieu.trim() : null;
        BigDecimal giaTuChuan = giaTu;
        BigDecimal giaDenChuan = giaDen;
        if (giaTuChuan != null && giaDenChuan != null && giaTuChuan.compareTo(giaDenChuan) > 0) {
            BigDecimal tmp = giaTuChuan;
            giaTuChuan = giaDenChuan;
            giaDenChuan = tmp;
        }

        Page<SanPham> pageData = sanPhamRepository.timKiemPhanTrang(
                tuKhoaChuan, maDanhMucId, maBoSuuTapId, formDangChuan, chatLieuChuan, maChatLieuId, giaTuChuan, giaDenChuan, kichHoat, pageable);

        lamGiauThongTinHienThi(pageData.getContent());
        return pageData;
    }

    /**
     * Giá cơ bản = giá thấp nhất của các biến thể đang bán (dùng cho sắp xếp / lọc giá ở trang quản lý).
     * Không có biến thể đang bán thì giữ nguyên.
     */
    @Transactional
    public void dongBoGiaCoBanTheoBienThe(Long sanPhamId) {
        if (sanPhamId == null) return;
        bienTheSanPhamRepository.findByMaSanPhamIdInOrderByIdDesc(List.of(sanPhamId)).stream()
                .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getGiaBan() != null)
                .map(BienTheSanPham::getGiaBan)
                .min(BigDecimal::compareTo)
                .ifPresent(gia -> sanPhamRepository.findById(sanPhamId).ifPresent(sp -> {
                    if (sp.getGiaCoBan() == null || sp.getGiaCoBan().compareTo(gia) != 0) {
                        sp.setGiaCoBan(gia);
                        sanPhamRepository.save(sp);
                    }
                }));
    }

    /** Ngưỡng tồn kho coi là sắp hết của một biến thể (dùng chung cho trang quản lý sản phẩm). */
    public static final int NGUONG_SAP_HET = 10;

    /**
     * Danh sách sản phẩm ở trang quản trị: lọc danh mục theo cả con cháu (dsDanhMucId = null là không lọc),
     * lọc tình trạng kho ("sap-het", "het-hang"). lamGiau = false khi chỉ cần đếm.
     */
    @Transactional(readOnly = true)
    public Page<SanPham> timKiemQuanTri(String tuKhoa, java.util.Collection<Long> dsDanhMucId, Long maBoSuuTapId,
                                        String formDang, Long maChatLieuId, BigDecimal giaTu, BigDecimal giaDen,
                                        Boolean kichHoat, String tinhTrangKho, Pageable pageable, boolean lamGiau) {
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String formDangChuan = (formDang != null && !formDang.isBlank()) ? formDang.trim() : null;
        boolean locDanhMuc = dsDanhMucId != null;
        java.util.Collection<Long> ds = (dsDanhMucId == null || dsDanhMucId.isEmpty()) ? List.of(-1L) : dsDanhMucId;
        String kho = ("sap-het".equals(tinhTrangKho) || "het-hang".equals(tinhTrangKho)) ? tinhTrangKho : null;
        Page<SanPham> trang = sanPhamRepository.timKiemQuanTri(tuKhoaChuan, locDanhMuc, ds, maBoSuuTapId, formDangChuan,
                maChatLieuId, giaTu, giaDen, kichHoat, kho, NGUONG_SAP_HET, pageable);
        if (lamGiau) {
            lamGiauThongTinHienThi(trang.getContent());
        }
        return trang;
    }

    /**
     * Tìm kiếm và lọc danh sách sản phẩm trên Storefront cho Khách hàng (US10):
     * 1. Hiển thị Grid sản phẩm (chỉ lấy sản phẩm đang kích hoạt mở bán, làm giàu ảnh đại diện, màu sắc, size, tồn kho).
     * 2. Bộ lọc Filter theo Danh mục (hỗ trợ cả Danh mục Cha và Con), Khoảng Giá (giaTu - giaDen hoặc mucGia),
     *    Màu sắc (maMauSacId), Kích thước/Size (maKichThuocId), Bộ sưu tập (maBoSuuTapId).
     * 3. Tìm kiếm text (tuKhoa).
     */
    @Transactional(readOnly = true)
    public Page<SanPham> timKiemVaLocStorefront(String tuKhoa,
                                                Long maDanhMucId,
                                                Long maBoSuuTapId,
                                                Long maMauSacId,
                                                Long maKichThuocId,
                                                String mucGia,
                                                BigDecimal giaTu,
                                                BigDecimal giaDen,
                                                String sapXep,
                                                int page,
                                                int size) {
        return timKiemVaLocStorefront(tuKhoa, maDanhMucId, maBoSuuTapId, maMauSacId, maKichThuocId,
                mucGia, giaTu, giaDen, null, sapXep, page, size);
    }

    /**
     * Danh sách giới tính được tính là khớp khi khách lọc: Nam gồm NAM + UNISEX, Nữ gồm NU + UNISEX,
     * Unisex chỉ gồm UNISEX. Trả về null nếu không lọc theo giới tính.
     */
    public static List<String> danhSachGioiTinhKhop(String gioiTinh) {
        if (gioiTinh == null || gioiTinh.isBlank()) return null;
        return switch (gioiTinh.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "NAM" -> List.of("NAM", "UNISEX");
            case "NU" -> List.of("NU", "UNISEX");
            case "UNISEX" -> List.of("UNISEX");
            default -> null;
        };
    }

    /** Chuẩn hóa tham số lọc giới tính trên URL (NAM / NU / UNISEX), giá trị lạ coi như không lọc. */
    public static String chuanHoaThamSoGioiTinh(String gioiTinh) {
        List<String> ds = danhSachGioiTinhKhop(gioiTinh);
        return ds == null ? null : gioiTinh.trim().toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Tìm kiếm và lọc Storefront có thêm bộ lọc giới tính (gioiTinh = NAM / NU / UNISEX hoặc null).
     */
    @Transactional(readOnly = true)
    public Page<SanPham> timKiemVaLocStorefront(String tuKhoa,
                                                Long maDanhMucId,
                                                Long maBoSuuTapId,
                                                Long maMauSacId,
                                                Long maKichThuocId,
                                                String mucGia,
                                                BigDecimal giaTu,
                                                BigDecimal giaDen,
                                                String gioiTinh,
                                                String sapXep,
                                                int page,
                                                int size) {
        String gioiTinhLoc = chuanHoaThamSoGioiTinh(gioiTinh);
        List<String> danhSachGioiTinh = danhSachGioiTinhKhop(gioiTinhLoc);
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;

        // Chuẩn hóa khoảng giá từ nút chọn nhanh (mucGia) hoặc từ ô nhập tùy chỉnh (giaTu, giaDen)
        BigDecimal minPrice = giaTu;
        BigDecimal maxPrice = giaDen;
        if (minPrice == null && maxPrice == null && mucGia != null && !mucGia.isBlank()) {
            switch (mucGia.trim().toLowerCase()) {
                case "duoi-200k" -> {
                    minPrice = BigDecimal.ZERO;
                    maxPrice = new BigDecimal("200000");
                }
                case "200k-350k" -> {
                    minPrice = new BigDecimal("200000");
                    maxPrice = new BigDecimal("350000");
                }
                case "tren-350k" -> {
                    minPrice = new BigDecimal("350000");
                    maxPrice = null;
                }
                default -> {
                }
            }
        }

        // Validate khoảng giá hợp lệ
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Mức giá tối thiểu (Giá từ) không được nhỏ hơn 0 VNĐ!");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Mức giá tối đa (Giá đến) không được nhỏ hơn 0 VNĐ!");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("Khoảng giá lọc không hợp lệ: 'Giá từ' không được lớn hơn 'Giá đến'!");
        }

        // Hỗ trợ lọc theo Danh mục Cha hoặc Danh mục Con nhiều cấp:
        // Nếu khách hàng chọn 1 danh mục Cha, tự động lấy cả sản phẩm của danh mục Cha lẫn mọi cấp Con/Cháu trực thuộc
        boolean locTheoDanhMuc = (maDanhMucId != null);
        List<Long> danhSachDanhMucId = new ArrayList<>();
        if (locTheoDanhMuc) {
            // Lấy mọi cấp con cháu (vd. Phụ kiện > Trang sức > Nhẫn) để bấm nhóm trên mega menu không sót sản phẩm
            danhSachDanhMucId.add(maDanhMucId);
            for (int i = 0; i < danhSachDanhMucId.size() && danhSachDanhMucId.size() < 500; i++) {
                List<DanhMuc> danhMucCon = danhMucRepository.findByMaDanhMucChaOrderByThuTuHienThiAsc(danhSachDanhMucId.get(i));
                for (DanhMuc dmCon : danhMucCon) {
                    if (dmCon.getId() != null && !danhSachDanhMucId.contains(dmCon.getId())) {
                        danhSachDanhMucId.add(dmCon.getId());
                    }
                }
            }
        } else {
            // Danh sách giả để tránh lỗi cú pháp IN () rỗng trên SQL Server khi locTheoDanhMuc = false
            danhSachDanhMucId.add(-1L);
        }

        List<String> dsGioiTinhThamSo = danhSachGioiTinh != null ? danhSachGioiTinh : List.of("-");

        // Sắp xếp "Bán chạy": xếp theo số lượng đã bán trong 30 ngày qua (đơn hoàn thành), rồi phân trang trong bộ nhớ
        if (sapXep != null && "ban-chay".equalsIgnoreCase(sapXep.trim())) {
            List<SanPham> tatCa = new ArrayList<>(sanPhamRepository.timKiemStorefront(
                    tuKhoaChuan, locTheoDanhMuc, danhSachDanhMucId, maBoSuuTapId, minPrice, maxPrice,
                    maMauSacId, maKichThuocId, gioiTinhLoc, dsGioiTinhThamSo,
                    PageRequest.of(0, 2000, Sort.by(Sort.Direction.DESC, "id"))).getContent());
            Map<Long, Long> daBan = laySoLuongDaBanGanDay(SO_NGAY_BAN_CHAY);
            tatCa.sort(java.util.Comparator.comparing((SanPham sp) -> daBan.getOrDefault(sp.getId(), 0L)).reversed()
                    .thenComparing(SanPham::getId, java.util.Comparator.reverseOrder()));
            int kichThuocTrang = Math.max(size, 1);
            int trang = Math.max(page, 0);
            int tu = Math.min(trang * kichThuocTrang, tatCa.size());
            int den = Math.min(tu + kichThuocTrang, tatCa.size());
            List<SanPham> noiDung = new ArrayList<>(tatCa.subList(tu, den));
            lamGiauThongTinHienThi(noiDung);
            for (SanPham sp : noiDung) sp.setSoDaBan(daBan.getOrDefault(sp.getId(), 0L));
            return new org.springframework.data.domain.PageImpl<>(noiDung, PageRequest.of(trang, kichThuocTrang), tatCa.size());
        }

        // Thiết lập tiêu chí sắp xếp trên Grid sản phẩm
        Sort sort = taoSortStorefront(sapXep);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.max(size, 1), sort);

        Page<SanPham> pageData = sanPhamRepository.timKiemStorefront(
                tuKhoaChuan,
                locTheoDanhMuc,
                danhSachDanhMucId,
                maBoSuuTapId,
                minPrice,
                maxPrice,
                maMauSacId,
                maKichThuocId,
                gioiTinhLoc,
                dsGioiTinhThamSo,
                pageable
        );

        lamGiauThongTinHienThi(pageData.getContent());
        return pageData;
    }

    /**
     * Màu sắc đang thực sự được dùng bởi biến thể đang bán (biến thể và sản phẩm đều kich_hoat = 1),
     * phục vụ bộ lọc Màu sắc ở /cua-hang (không đổ toàn bộ bảng mau_sac có màu trùng/không dùng).
     */
    @Transactional(readOnly = true)
    public List<MauSac> layMauSacDangBan() {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT bt.[ma_mau_sac_id] FROM [bien_the_san_pham] bt JOIN [san_pham] sp ON sp.[id] = bt.[ma_san_pham_id] " +
                "WHERE bt.[kich_hoat] = 1 AND sp.[kich_hoat] = 1 AND bt.[ma_mau_sac_id] IS NOT NULL " +
                "GROUP BY bt.[ma_mau_sac_id] ORDER BY COUNT(*) DESC", Long.class);
        Map<Long, MauSac> theoId = new HashMap<>();
        for (MauSac ms : mauSacRepository.findAllById(ids)) theoId.put(ms.getId(), ms);
        List<MauSac> ketQua = new ArrayList<>();
        for (Long id : ids) if (theoId.containsKey(id)) ketQua.add(theoId.get(id));
        return ketQua;
    }

    /**
     * Kích thước đang được dùng bởi biến thể đang bán, sắp thứ tự hợp lý:
     * size chữ (XS, S, M, L, XL, 2XL, 3XL) → số quần → số giày → Freesize → còn lại (vd. chiều dài thắt lưng).
     */
    @Transactional(readOnly = true)
    public List<KichThuoc> layKichThuocDangBan() {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT DISTINCT bt.[ma_kich_thuoc_id] FROM [bien_the_san_pham] bt JOIN [san_pham] sp ON sp.[id] = bt.[ma_san_pham_id] " +
                "WHERE bt.[kich_hoat] = 1 AND sp.[kich_hoat] = 1 AND bt.[ma_kich_thuoc_id] IS NOT NULL", Long.class);
        List<KichThuoc> ketQua = new ArrayList<>(kichThuocRepository.findAllById(ids));
        ketQua.sort(Comparator.comparingInt(SanPhamService::hangKichThuoc)
                .thenComparing(kt -> kt.getMaKichThuoc() != null ? kt.getMaKichThuoc() : ""));
        return ketQua;
    }

    private static final List<String> THU_TU_SIZE_CHU = List.of("XXS", "XS", "S", "M", "L", "XL", "2XL", "XXL", "3XL", "XXXL", "4XL");

    /** Thứ hạng sắp xếp của một kích thước (số nhỏ đứng trước). */
    static int hangKichThuoc(KichThuoc kt) {
        String ma = kt.getMaKichThuoc() != null ? kt.getMaKichThuoc().trim().toUpperCase(Locale.ROOT) : "";
        int viTriChu = THU_TU_SIZE_CHU.indexOf(ma);
        if (viTriChu >= 0) return viTriChu;
        if (ma.matches("\\d{1,3}")) return 100 + Integer.parseInt(ma); // số quần (26-34) rồi số giày (35-46)
        if (ma.contains("FREE")) return 1000;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(ma);
        return m.find() ? 2000 + Integer.parseInt(m.group(1)) : 3000;
    }

    /** Số đánh giá tối thiểu để điểm sao được dùng xếp hạng "Được yêu thích" (tránh 1 đánh giá 5 sao đứng đầu). */
    public static final int SO_DANH_GIA_TOI_THIEU = 3;

    /** Khoảng thời gian (ngày) tính "Bán chạy" trên trang chủ và sắp xếp ban-chay ở /cua-hang. */
    public static final int SO_NGAY_BAN_CHAY = 30;

    /**
     * Tổng số lượng đã bán theo sản phẩm trong {@code soNgay} ngày gần nhất, chỉ tính đơn đã HOÀN THÀNH
     * (không tính dòng hàng đã trả). Khóa là ID sản phẩm.
     */
    @Transactional(readOnly = true)
    public Map<Long, Long> laySoLuongDaBanGanDay(int soNgay) {
        Map<Long, Long> ketQua = new HashMap<>();
        try {
            jdbcTemplate.query(
                    "SELECT bt.[ma_san_pham_id] AS sp_id, SUM(ct.[so_luong]) AS sl " +
                    "FROM [chi_tiet_don_hang] ct " +
                    "JOIN [bien_the_san_pham] bt ON bt.[id] = ct.[ma_bien_the_id] " +
                    "JOIN [don_hang] d ON d.[id] = ct.[ma_don_hang_id] " +
                    "JOIN [trang_thai_don_hang] tt ON tt.[id] = d.[ma_trang_thai_id] " +
                    "WHERE tt.[ma_trang_thai] = 'HOAN_THANH' AND d.[ngay_tao] >= DATEADD(DAY, ?, GETDATE()) " +
                    "AND (ct.[trang_thai_item] IS NULL OR ct.[trang_thai_item] NOT IN ('DA_TRA', 'DA_TRA_HANG')) " +
                    "GROUP BY bt.[ma_san_pham_id]",
                    rs -> { ketQua.put(rs.getLong("sp_id"), rs.getLong("sl")); },
                    -Math.max(soNgay, 1));
        } catch (Exception ignored) {
        }
        return ketQua;
    }

    /**
     * Sản phẩm bán chạy trong {@code soNgay} ngày qua (đơn hoàn thành), chỉ lấy sản phẩm đang bán còn hàng.
     * Không bù bằng sản phẩm nổi bật: mục chỉ hiển thị dữ liệu bán thật, mỗi thẻ có soDaBan > 0.
     */
    @Transactional(readOnly = true)
    public List<SanPham> laySanPhamBanChayGanDay(int soNgay, int gioiHan) {
        Map<Long, Long> daBan = laySoLuongDaBanGanDay(soNgay);
        if (daBan.isEmpty()) return new ArrayList<>();
        List<Long> ids = daBan.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue() > 0)
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
        Map<Long, SanPham> theoId = new HashMap<>();
        for (SanPham sp : sanPhamRepository.findAllById(ids)) theoId.put(sp.getId(), sp);
        List<SanPham> ungVien = new ArrayList<>();
        for (Long id : ids) {
            SanPham sp = theoId.get(id);
            if (sp != null && Boolean.TRUE.equals(sp.getKichHoat())) ungVien.add(sp);
        }
        lamGiauThongTinHienThi(ungVien);
        List<SanPham> ketQua = new ArrayList<>();
        for (SanPham sp : ungVien) {
            if (ketQua.size() >= gioiHan) break;
            if (sp.getSoBienThe() > 0 && sp.getTongTonKho() > 0) {
                sp.setSoDaBan(daBan.get(sp.getId()));
                ketQua.add(sp);
            }
        }
        return ketQua;
    }

    /**
     * Thống kê đánh giá và lượt yêu thích theo sản phẩm: [điểm trung bình, số đánh giá, số lượt tim].
     */
    @Transactional(readOnly = true)
    public Map<Long, double[]> layThongKeDanhGiaVaYeuThich() {
        Map<Long, double[]> ketQua = new HashMap<>();
        try {
            jdbcTemplate.query(
                    "SELECT [ma_san_pham_id] AS sp_id, AVG(CAST([so_sao] AS FLOAT)) AS diem, COUNT(*) AS so FROM [danh_gia_san_pham] GROUP BY [ma_san_pham_id]",
                    rs -> { ketQua.computeIfAbsent(rs.getLong("sp_id"), k -> new double[3]);
                            ketQua.get(rs.getLong("sp_id"))[0] = rs.getDouble("diem");
                            ketQua.get(rs.getLong("sp_id"))[1] = rs.getLong("so"); });
            jdbcTemplate.query(
                    "SELECT [ma_san_pham_id] AS sp_id, COUNT(*) AS so FROM [san_pham_yeu_thich] GROUP BY [ma_san_pham_id]",
                    rs -> { ketQua.computeIfAbsent(rs.getLong("sp_id"), k -> new double[3])[2] = rs.getLong("so"); });
        } catch (Exception ignored) {
        }
        return ketQua;
    }

    /** Gắn điểm đánh giá, số đánh giá và số lượt tim lên danh sách sản phẩm (để thẻ sản phẩm hiển thị). */
    public void ganThongKeDanhGia(List<SanPham> ds, Map<Long, double[]> thongKe) {
        if (ds == null || thongKe == null) return;
        for (SanPham sp : ds) {
            double[] tk = thongKe.get(sp.getId());
            if (tk == null) continue;
            if (tk[1] > 0) {
                sp.setDiemDanhGia(Math.round(tk[0] * 10.0) / 10.0);
                sp.setSoDanhGia((long) tk[1]);
            }
            if (tk[2] > 0) sp.setSoLuotThich((long) tk[2]);
        }
    }

    /**
     * Sản phẩm được yêu thích: điểm trung bình từ 4.0 sao (có ít nhất 3 đánh giá) hoặc nhiều lượt tim (>= 3).
     * Sắp theo điểm sao, rồi số đánh giá, rồi số lượt tim. Chỉ lấy sản phẩm đang bán còn hàng,
     * bỏ qua các ID trong {@code loaiTru} (vd. đã hiện ở mục Bán chạy).
     */
    @Transactional(readOnly = true)
    public List<SanPham> laySanPhamDuocYeuThich(int gioiHan, Collection<Long> loaiTru) {
        Map<Long, double[]> thongKe = layThongKeDanhGiaVaYeuThich();
        Set<Long> boQua = loaiTru != null ? new HashSet<>(loaiTru) : Collections.emptySet();
        List<Long> ids = thongKe.entrySet().stream()
                .filter(e -> !boQua.contains(e.getKey()))
                .filter(e -> (e.getValue()[1] >= SO_DANH_GIA_TOI_THIEU && e.getValue()[0] >= 4.0) || e.getValue()[2] >= 3)
                .sorted((x, y) -> {
                    int c = Double.compare(y.getValue()[1] >= SO_DANH_GIA_TOI_THIEU ? y.getValue()[0] : 0,
                            x.getValue()[1] >= SO_DANH_GIA_TOI_THIEU ? x.getValue()[0] : 0);
                    if (c != 0) return c;
                    c = Double.compare(y.getValue()[1], x.getValue()[1]);
                    if (c != 0) return c;
                    c = Double.compare(y.getValue()[2], x.getValue()[2]);
                    return c != 0 ? c : Long.compare(x.getKey(), y.getKey());
                })
                .map(Map.Entry::getKey).toList();
        Map<Long, SanPham> theoId = new HashMap<>();
        for (SanPham sp : sanPhamRepository.findAllById(ids)) theoId.put(sp.getId(), sp);
        List<SanPham> ungVien = new ArrayList<>();
        for (Long id : ids) {
            SanPham sp = theoId.get(id);
            if (sp != null && Boolean.TRUE.equals(sp.getKichHoat())) ungVien.add(sp);
        }
        lamGiauThongTinHienThi(ungVien);
        List<SanPham> ketQua = new ArrayList<>();
        for (SanPham sp : ungVien) {
            if (ketQua.size() >= gioiHan) break;
            if (sp.getSoBienThe() > 0 && sp.getTongTonKho() > 0) ketQua.add(sp);
        }
        ganThongKeDanhGia(ketQua, thongKe);
        return ketQua;
    }

    /**
     * Lấy danh sách sản phẩm còn hàng hiển thị trên Trang chủ (ẩn sản phẩm chưa có biến thể hoặc hết sạch tồn kho).
     */
    @Transactional(readOnly = true)
    public List<SanPham> laySanPhamTrangChuConHang(String sapXep, int gioiHan) {
        Sort sort = taoSortStorefront(sapXep);
        Pageable pageable = PageRequest.of(0, Math.max(gioiHan, 1), sort);
        List<SanPham> ds = sanPhamRepository.timSanPhamTrangChuConHang(pageable).getContent();
        lamGiauThongTinHienThi(ds);
        return ds;
    }

    private Sort taoSortStorefront(String sapXep) {
        if (sapXep == null || sapXep.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "noiBat").and(Sort.by(Sort.Direction.DESC, "id"));
        }
        return switch (sapXep.trim().toLowerCase()) {
            case "gia-tang" -> Sort.by(Sort.Direction.ASC, "giaCoBan").and(Sort.by(Sort.Direction.DESC, "id"));
            case "gia-giam" -> Sort.by(Sort.Direction.DESC, "giaCoBan").and(Sort.by(Sort.Direction.DESC, "id"));
            case "ten-az" -> Sort.by(Sort.Direction.ASC, "tenSanPham");
            case "ten-za" -> Sort.by(Sort.Direction.DESC, "tenSanPham");
            case "moi-nhat" -> Sort.by(Sort.Direction.DESC, "ngayTao").and(Sort.by(Sort.Direction.DESC, "id"));
            default -> Sort.by(Sort.Direction.DESC, "noiBat").and(Sort.by(Sort.Direction.DESC, "id"));
        };
    }

    /**
     * Làm giàu thông tin hiển thị cho danh sách sản phẩm (tên danh mục, bộ sưu tập, ảnh đại diện,
     * khoảng giá biến thể, tổng tồn kho, danh sách màu sắc và kích thước đang có).
     */
    /**
     * Thứ tự ảnh giống truy vấn cũ: ảnh đại diện lên đầu, rồi theo thứ tự hiển thị, rồi theo ID.
     * (SQL Server xếp NULL nhỏ nhất: DESC thì NULL cuối, ASC thì NULL đầu.)
     */
    /**
     * Đọc dữ liệu một lần cho mỗi HTTP request (ngoài request thì đọc trực tiếp).
     */
    @SuppressWarnings("unchecked")
    private static <T> T docMotLanTrongRequest(String khoa, java.util.function.Supplier<T> nap) {
        org.springframework.web.context.request.RequestAttributes ra =
                org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (ra == null) return nap.get();
        Object daCo = ra.getAttribute(khoa, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
        if (daCo != null) return (T) daCo;
        T moi = nap.get();
        ra.setAttribute(khoa, moi, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
        return moi;
    }

    private static final Comparator<HinhAnh> THU_TU_ANH = Comparator
            .comparing(HinhAnh::getLaAnhDaiDien, Comparator.nullsLast(Comparator.<Boolean>reverseOrder()))
            .thenComparing(HinhAnh::getThuTu, Comparator.nullsFirst(Comparator.<Integer>naturalOrder()))
            .thenComparing(HinhAnh::getId, Comparator.nullsFirst(Comparator.<Long>naturalOrder()));

    public void lamGiauThongTinHienThi(List<SanPham> danhSachSanPham) {
        if (danhSachSanPham == null || danhSachSanPham.isEmpty()) {
            return;
        }

        // Bảng tra cứu nhỏ (danh mục, BST, màu, size): một trang storefront gọi hàm này nhiều lần
        // (lưới sản phẩm, combo, sản phẩm liên quan...) nên chỉ đọc 1 lần cho mỗi request.
        Map<Long, String> mapDanhMuc = docMotLanTrongRequest("simplain.mapDanhMuc", () -> danhMucRepository.findAll().stream()
                .collect(Collectors.toMap(DanhMuc::getId, DanhMuc::getTenDanhMuc, (a, b) -> a)));

        Map<Long, String> mapBoSuuTap = docMotLanTrongRequest("simplain.mapBoSuuTap", () -> boSuuTapRepository.findAll().stream()
                .collect(Collectors.toMap(BoSuuTap::getId, BoSuuTap::getTenBoSuuTap, (a, b) -> a)));

        Map<Long, MauSac> mapMauSac = docMotLanTrongRequest("simplain.mapMauSac", () -> mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, m -> m, (a, b) -> a)));

        Map<Long, KichThuoc> mapKichThuoc = docMotLanTrongRequest("simplain.mapKichThuoc", () -> kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, k -> k, (a, b) -> a)));

        // Nạp biến thể và hình ảnh của cả trang trong 3 truy vấn thay vì 2-3 truy vấn cho mỗi sản phẩm / biến thể
        List<Long> dsSanPhamId = danhSachSanPham.stream().map(SanPham::getId).filter(Objects::nonNull).distinct().toList();
        Map<Long, List<BienTheSanPham>> bienTheTheoSanPham = dsSanPhamId.isEmpty() ? Map.of()
                : bienTheSanPhamRepository.findByMaSanPhamIdInOrderByIdDesc(dsSanPhamId).stream()
                .collect(Collectors.groupingBy(BienTheSanPham::getMaSanPhamId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, HinhAnh> tatCaAnh = new LinkedHashMap<>();
        if (!dsSanPhamId.isEmpty()) {
            hinhAnhRepository.findByMaSanPhamIdIn(dsSanPhamId).forEach(a -> tatCaAnh.put(a.getId(), a));
        }
        List<Long> dsBienTheId = bienTheTheoSanPham.values().stream().flatMap(List::stream)
                .map(BienTheSanPham::getId).filter(Objects::nonNull).toList();
        if (!dsBienTheId.isEmpty()) {
            hinhAnhRepository.findByMaBienTheIdIn(dsBienTheId).forEach(a -> tatCaAnh.put(a.getId(), a));
        }
        List<HinhAnh> anhDaSapXep = new ArrayList<>(tatCaAnh.values());
        anhDaSapXep.sort(THU_TU_ANH);
        Map<Long, List<HinhAnh>> anhTheoSanPham = anhDaSapXep.stream().filter(a -> a.getMaSanPhamId() != null)
                .collect(Collectors.groupingBy(HinhAnh::getMaSanPhamId, Collectors.toList()));
        Map<Long, List<HinhAnh>> anhTheoBienThe = anhDaSapXep.stream().filter(a -> a.getMaBienTheId() != null)
                .collect(Collectors.groupingBy(HinhAnh::getMaBienTheId, Collectors.toList()));

        for (SanPham sp : danhSachSanPham) {
            if (sp.getMaDanhMucId() != null) {
                sp.setTenDanhMuc(mapDanhMuc.getOrDefault(sp.getMaDanhMucId(), "Danh mục #" + sp.getMaDanhMucId()));
            }
            if (sp.getMaBoSuuTapId() != null) {
                sp.setTenBoSuuTap(mapBoSuuTap.getOrDefault(sp.getMaBoSuuTapId(), "BST #" + sp.getMaBoSuuTapId()));
            }

            List<BienTheSanPham> tatCaBienThe = bienTheTheoSanPham.getOrDefault(sp.getId(), List.of());
            sp.setSoBienThe(tatCaBienThe.size());

            List<BienTheSanPham> bienTheKichHoat = tatCaBienThe.stream()
                    .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()))
                    .toList();

            int tongTon = bienTheKichHoat.stream()
                    .mapToInt(bt -> bt.getSoLuong() != null ? bt.getSoLuong() : 0)
                    .sum();
            sp.setTongTonKho(tongTon);

            // Tính khoảng giá thấp nhất / cao nhất từ biến thể đang kích hoạt (fallback về giá cơ bản)
            BigDecimal giaMin = bienTheKichHoat.stream()
                    .map(BienTheSanPham::getGiaBan)
                    .filter(Objects::nonNull)
                    .min(BigDecimal::compareTo)
                    .orElse(sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO);

            BigDecimal giaMax = bienTheKichHoat.stream()
                    .map(BienTheSanPham::getGiaBan)
                    .filter(Objects::nonNull)
                    .max(BigDecimal::compareTo)
                    .orElse(giaMin);

            sp.setGiaThapNhat(giaMin);
            sp.setGiaCaoNhat(giaMax);

            // Lấy toàn bộ ảnh của sản phẩm từ bảng hinh_anh (Ưu tiên ảnh cấp sản phẩm)
            List<HinhAnh> anhCuaSanPham = anhTheoSanPham.getOrDefault(sp.getId(), List.of());
            List<HinhAnh> danhSachAnhSp = new ArrayList<>(
                    anhCuaSanPham.stream().filter(h -> h.getMaBienTheId() == null).toList()
            );
            if (danhSachAnhSp.isEmpty()) {
                danhSachAnhSp.addAll(anhCuaSanPham);
            }
            if (!danhSachAnhSp.isEmpty() && danhSachAnhSp.get(0).getDuongDanAnh() != null && !danhSachAnhSp.get(0).getDuongDanAnh().isBlank()) {
                sp.setAnhDaiDienUrl(danhSachAnhSp.get(0).getDuongDanAnh());
            } else {
                sp.setAnhDaiDienUrl(ANH_MAC_DINH_STOREFRONT);
                danhSachAnhSp.add(HinhAnh.builder()
                        .id(0L)
                        .maSanPhamId(sp.getId())
                        .duongDanAnh(ANH_MAC_DINH_STOREFRONT)
                        .laAnhDaiDien(true)
                        .thuTu(1)
                        .build());
            }
            sp.setDanhSachHinhAnh(danhSachAnhSp);

            // Sắp xếp biến thể theo ID tăng dần để biến thể mặc định luôn ổn định
            List<BienTheSanPham> bienTheSapXep = new ArrayList<>(bienTheKichHoat);
            bienTheSapXep.sort(Comparator.comparing(BienTheSanPham::getId));

            // Tập hợp danh sách Màu sắc, Kích thước duy nhất và làm giàu từng biến thể SKU (US11)
            Map<Long, MauSac> mauDuyNhat = new LinkedHashMap<>();
            Map<Long, KichThuoc> sizeDuyNhat = new LinkedHashMap<>();
            for (BienTheSanPham bt : bienTheSapXep) {
                bt.setMaSanPham(sp.getMaSanPham());
                bt.setTenSanPham(sp.getTenSanPham());

                if (bt.getMaMauSacId() != null && mapMauSac.containsKey(bt.getMaMauSacId())) {
                    MauSac ms = mapMauSac.get(bt.getMaMauSacId());
                    mauDuyNhat.putIfAbsent(bt.getMaMauSacId(), ms);
                    bt.setTenMauSac(ms.getTenMau());
                    bt.setMaMauHex(ms.getMaMau());
                } else {
                    bt.setTenMauSac("Màu #" + bt.getMaMauSacId());
                    bt.setMaMauHex("#000000");
                }

                if (bt.getMaKichThuocId() != null && mapKichThuoc.containsKey(bt.getMaKichThuocId())) {
                    KichThuoc kt = mapKichThuoc.get(bt.getMaKichThuocId());
                    sizeDuyNhat.putIfAbsent(bt.getMaKichThuocId(), kt);
                    bt.setMaKichThuoc(kt.getMaKichThuoc());
                    String sizeRutGon = (kt.getMaKichThuoc() != null && !kt.getMaKichThuoc().isBlank())
                            ? kt.getMaKichThuoc()
                            : (kt.getTenKichThuoc() != null ? kt.getTenKichThuoc().replaceAll("\\s*\\([^)]*\\)", "").trim() : "");
                    bt.setTenKichThuoc(sizeRutGon);
                } else {
                    bt.setMaKichThuoc("SIZE#" + bt.getMaKichThuocId());
                }

                List<HinhAnh> dsAnhBienThe = new ArrayList<>(anhTheoBienThe.getOrDefault(bt.getId(), List.of()));
                bt.setDanhSachHinhAnh(dsAnhBienThe);
                if (!dsAnhBienThe.isEmpty() && dsAnhBienThe.get(0).getDuongDanAnh() != null && !dsAnhBienThe.get(0).getDuongDanAnh().isBlank()) {
                    bt.setAnhDaiDienUrl(dsAnhBienThe.get(0).getDuongDanAnh());
                } else {
                    bt.setAnhDaiDienUrl(sp.getAnhDaiDienUrl());
                }
            }
            sp.setDanhSachMauSac(new ArrayList<>(mauDuyNhat.values()));
            sp.setDanhSachKichThuoc(new ArrayList<>(sizeDuyNhat.values()));
            sp.setDanhSachBienThe(bienTheSapXep);
        }
    }

    /**
     * Lấy chi tiết sản phẩm hiển thị trên Storefront cho Khách hàng theo ID (US11).
     * Chỉ cho phép xem sản phẩm đang mở bán (kichHoat = true).
     */
    @Transactional(readOnly = true)
    public SanPham layChiTietSanPhamStorefront(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        SanPham sp = sanPhamRepository.findById(id)
                .filter(item -> Boolean.TRUE.equals(item.getKichHoat()))
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại hoặc đã ngừng kinh doanh!"));
        lamGiauThongTinHienThi(Collections.singletonList(sp));
        return sp;
    }

    /**
     * Lấy chi tiết sản phẩm hiển thị trên Storefront cho Khách hàng theo đường dẫn Slug (US11).
     */
    @Transactional(readOnly = true)
    public SanPham layChiTietSanPhamTheoSlugStorefront(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new IllegalArgumentException("Đường dẫn sản phẩm không hợp lệ!");
        }
        SanPham sp = sanPhamRepository.findByDuongDanSlug(slug.trim())
                .filter(item -> Boolean.TRUE.equals(item.getKichHoat()))
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại hoặc đã ngừng kinh doanh!"));
        lamGiauThongTinHienThi(Collections.singletonList(sp));
        return sp;
    }

    /**
     * Lấy danh sách sản phẩm liên quan cùng danh mục trên Storefront (US11).
     */
    @Transactional(readOnly = true)
    public List<SanPham> laySanPhamLienQuanStorefront(Long sanPhamHienTaiId, Long maDanhMucId, String gioiTinh, int gioiHan) {
        String gt = SanPham.chuanHoaGioiTinh(gioiTinh);
        if ("UNISEX".equals(gt)) return laySanPhamLienQuanStorefront(sanPhamHienTaiId, maDanhMucId, gioiHan);
        List<SanPham> ds = sanPhamRepository.timSanPhamLienQuanTheoGioiTinh(
                sanPhamHienTaiId != null ? sanPhamHienTaiId : -1L, maDanhMucId, danhSachGioiTinhKhop(gt),
                org.springframework.data.domain.PageRequest.of(0, Math.max(gioiHan, 1)));
        lamGiauThongTinHienThi(ds);
        return ds;
    }

    @Transactional(readOnly = true)
    public List<SanPham> laySanPhamLienQuanStorefront(Long sanPhamHienTaiId, Long maDanhMucId, int gioiHan) {
        // Chỉ lấy đúng số dòng cần (trước đây nạp toàn bộ bảng sản phẩm vào RAM ở mọi trang chi tiết)
        List<SanPham> tatCaCungDanhMuc = sanPhamRepository.timSanPhamLienQuan(
                sanPhamHienTaiId != null ? sanPhamHienTaiId : -1L, maDanhMucId,
                org.springframework.data.domain.PageRequest.of(0, Math.max(gioiHan, 1)));
        lamGiauThongTinHienThi(tatCaCungDanhMuc);
        return tatCaCungDanhMuc;
    }

    /**
     * Lấy tất cả sản phẩm.
     */
    @Transactional(readOnly = true)
    public List<SanPham> layTatCa() {
        return sanPhamRepository.findAll();
    }

    /**
     * Đếm tổng số lượng sản phẩm trên hệ thống.
     */
    @Transactional(readOnly = true)
    public long demTongSanPham() {
        return sanPhamRepository.count();
    }

    /**
     * Đếm số lượng sản phẩm đang mở bán (kichHoat = true).
     */
    @Transactional(readOnly = true)
    public long demSanPhamDangBan() {
        return sanPhamRepository.countByKichHoatTrue();
    }

    /**
     * Đếm số lượng sản phẩm nổi bật (noiBat = true).
     */
    @Transactional(readOnly = true)
    public long demSanPhamNoiBat() {
        return sanPhamRepository.countByNoiBatTrue();
    }

    /**
     * Lấy chi tiết sản phẩm theo ID kèm thông tin tên danh mục, bộ sưu tập và số biến thể.
     */
    @Transactional(readOnly = true)
    public SanPham layTheoId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        SanPham sp = sanPhamRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sản phẩm với ID: " + id));

        if (sp.getMaDanhMucId() != null) {
            danhMucRepository.findById(sp.getMaDanhMucId())
                    .ifPresent(dm -> sp.setTenDanhMuc(dm.getTenDanhMuc()));
        }
        if (sp.getMaBoSuuTapId() != null) {
            boSuuTapRepository.findById(sp.getMaBoSuuTapId())
                    .ifPresent(bst -> sp.setTenBoSuuTap(bst.getTenBoSuuTap()));
        }
        if (sp.getMaChatLieuId() == null && sp.getChatLieu() != null) {
            chatLieuRepository.findByTenChatLieu(sp.getChatLieu().trim())
                    .ifPresent(cl -> sp.setMaChatLieuId(cl.getId()));
        }
        if (sp.getMaFormDangId() == null && sp.getFormDang() != null) {
            formDangRepository.findByTenFormDang(sp.getFormDang().trim())
                    .ifPresent(fd -> sp.setMaFormDangId(fd.getId()));
        }
        sp.setSoBienThe(demSoBienTheCuaSanPham(sp.getId()));

        List<HinhAnh> dsAnh = layDanhSachHinhAnhSanPham(sp.getId());
        sp.setDanhSachHinhAnh(dsAnh);
        if (!dsAnh.isEmpty() && dsAnh.get(0).getDuongDanAnh() != null && !dsAnh.get(0).getDuongDanAnh().isBlank()) {
            sp.setAnhDaiDienUrl(dsAnh.get(0).getDuongDanAnh());
        } else {
            sp.setAnhDaiDienUrl(ANH_MAC_DINH_STOREFRONT);
        }

        return sp;
    }

    /**
     * Thêm mới sản phẩm gắn với danh mục, bộ sưu tập và thông tin chất liệu, form dáng, mô tả chi tiết (US08).
     */
    @Transactional
    public SanPham them(SanPham sanPham) {
        chuanHoaVaValidateCoBan(sanPham);

        // 1. Kiểm tra danh mục tồn tại và còn bật
        DanhMuc dm = danhMucRepository.findById(sanPham.getMaDanhMucId())
                .orElseThrow(() -> new IllegalArgumentException("Danh mục được chọn không tồn tại trên hệ thống!"));
        if (Boolean.FALSE.equals(dm.getKichHoat())) {
            throw new IllegalArgumentException("Danh mục [" + dm.getTenDanhMuc() + "] hiện đã bị tắt!");
        }

        // 2. Kiểm tra bộ sưu tập tồn tại và còn bật (nếu có chọn)
        if (sanPham.getMaBoSuuTapId() != null) {
            BoSuuTap bst = boSuuTapRepository.findById(sanPham.getMaBoSuuTapId())
                    .orElseThrow(() -> new IllegalArgumentException("Bộ sưu tập được chọn không tồn tại trên hệ thống!"));
            if (Boolean.FALSE.equals(bst.getKichHoat())) {
                throw new IllegalArgumentException("Bộ sưu tập [" + bst.getTenBoSuuTap() + "] hiện đã bị tắt!");
            }
        }

        // 3. Kiểm tra trùng mã sản phẩm
        if (sanPhamRepository.existsByMaSanPhamIgnoreCase(sanPham.getMaSanPham())) {
            throw new IllegalArgumentException("Mã sản phẩm [" + sanPham.getMaSanPham() + "] đã tồn tại trên hệ thống!");
        }

        // 4. Kiểm tra trùng tên sản phẩm
        if (sanPhamRepository.existsByTenSanPhamIgnoreCase(sanPham.getTenSanPham())) {
            throw new IllegalArgumentException("Tên sản phẩm [" + sanPham.getTenSanPham() + "] đã tồn tại trên hệ thống!");
        }

        // 5. Kiểm tra trùng đường dẫn slug
        if (sanPhamRepository.existsByDuongDanSlugIgnoreCase(sanPham.getDuongDanSlug())) {
            throw new IllegalArgumentException("Đường dẫn slug [" + sanPham.getDuongDanSlug() + "] đã được sử dụng!");
        }

        if (sanPham.getMaChatLieuId() != null) {
            chatLieuRepository.findById(sanPham.getMaChatLieuId())
                    .ifPresent(cl -> sanPham.setChatLieu(cl.getTenChatLieu()));
        } else if (sanPham.getChatLieu() != null && !sanPham.getChatLieu().isBlank()) {
            chatLieuRepository.findByTenChatLieu(sanPham.getChatLieu().trim())
                    .ifPresent(cl -> sanPham.setMaChatLieuId(cl.getId()));
        }

        if (sanPham.getMaFormDangId() != null) {
            formDangRepository.findById(sanPham.getMaFormDangId())
                    .ifPresent(fd -> sanPham.setFormDang(fd.getTenFormDang()));
        } else if (sanPham.getFormDang() != null && !sanPham.getFormDang().isBlank()) {
            formDangRepository.findByTenFormDang(sanPham.getFormDang().trim())
                    .ifPresent(fd -> sanPham.setMaFormDangId(fd.getId()));
        }

        if (sanPham.getNgayTao() == null) {
            sanPham.setNgayTao(LocalDateTime.now());
        }

        return sanPhamRepository.save(sanPham);
    }

    /**
     * Cập nhật thông tin chung sản phẩm (US08).
     */
    @Transactional
    public SanPham sua(Long id, SanPham duLieuMoi) {
        return sua(id, duLieuMoi, false);
    }

    /**
     * Cập nhật thông tin chung sản phẩm kèm tùy chọn đồng bộ giá bán cơ bản xuống toàn bộ biến thể SKU.
     * Tuyệt đối không thay đổi giá vốn (giaGoc) của từng biến thể.
     */
    @Transactional
    public SanPham sua(Long id, SanPham duLieuMoi, boolean apDungGiaChoBienThe) {
        SanPham hienTai = layTheoId(id);
        chuanHoaVaValidateCoBan(duLieuMoi);

        // 1. Kiểm tra danh mục tồn tại
        if (!danhMucRepository.existsById(duLieuMoi.getMaDanhMucId())) {
            throw new IllegalArgumentException("Danh mục được chọn không tồn tại trên hệ thống!");
        }

        // 2. Kiểm tra bộ sưu tập tồn tại (nếu có chọn)
        if (duLieuMoi.getMaBoSuuTapId() != null && !boSuuTapRepository.existsById(duLieuMoi.getMaBoSuuTapId())) {
            throw new IllegalArgumentException("Bộ sưu tập được chọn không tồn tại trên hệ thống!");
        }

        // 3. Kiểm tra trùng mã sản phẩm (loại trừ chính ID đang sửa)
        if (sanPhamRepository.existsByMaSanPhamIgnoreCaseAndIdNot(duLieuMoi.getMaSanPham(), id)) {
            throw new IllegalArgumentException("Mã sản phẩm [" + duLieuMoi.getMaSanPham() + "] đã được sử dụng ở sản phẩm khác!");
        }

        // 4. Kiểm tra trùng tên sản phẩm (loại trừ chính ID đang sửa)
        if (sanPhamRepository.existsByTenSanPhamIgnoreCaseAndIdNot(duLieuMoi.getTenSanPham(), id)) {
            throw new IllegalArgumentException("Tên sản phẩm [" + duLieuMoi.getTenSanPham() + "] đã tồn tại ở sản phẩm khác!");
        }

        // 5. Kiểm tra trùng đường dẫn slug (loại trừ chính ID đang sửa)
        if (sanPhamRepository.existsByDuongDanSlugIgnoreCaseAndIdNot(duLieuMoi.getDuongDanSlug(), id)) {
            throw new IllegalArgumentException("Đường dẫn slug [" + duLieuMoi.getDuongDanSlug() + "] đã được sử dụng ở sản phẩm khác!");
        }

        hienTai.setMaDanhMucId(duLieuMoi.getMaDanhMucId());
        hienTai.setMaBoSuuTapId(duLieuMoi.getMaBoSuuTapId());
        hienTai.setMaSanPham(duLieuMoi.getMaSanPham());
        hienTai.setTenSanPham(duLieuMoi.getTenSanPham());
        hienTai.setDuongDanSlug(duLieuMoi.getDuongDanSlug());

        hienTai.setMaChatLieuId(duLieuMoi.getMaChatLieuId());
        hienTai.setMaFormDangId(duLieuMoi.getMaFormDangId());
        if (duLieuMoi.getMaChatLieuId() != null) {
            chatLieuRepository.findById(duLieuMoi.getMaChatLieuId())
                    .ifPresent(cl -> hienTai.setChatLieu(cl.getTenChatLieu()));
        } else if (duLieuMoi.getChatLieu() != null) {
            hienTai.setChatLieu(duLieuMoi.getChatLieu());
            chatLieuRepository.findByTenChatLieu(duLieuMoi.getChatLieu().trim())
                    .ifPresent(cl -> hienTai.setMaChatLieuId(cl.getId()));
        }

        if (duLieuMoi.getMaFormDangId() != null) {
            formDangRepository.findById(duLieuMoi.getMaFormDangId())
                    .ifPresent(fd -> hienTai.setFormDang(fd.getTenFormDang()));
        } else if (duLieuMoi.getFormDang() != null) {
            hienTai.setFormDang(duLieuMoi.getFormDang());
            formDangRepository.findByTenFormDang(duLieuMoi.getFormDang().trim())
                    .ifPresent(fd -> hienTai.setMaFormDangId(fd.getId()));
        }

        hienTai.setMoTaChiTiet(duLieuMoi.getMoTaChiTiet());
        hienTai.setHuongDanChonSize(duLieuMoi.getHuongDanChonSize());
        if (duLieuMoi.getVideoUrl() != null && !duLieuMoi.getVideoUrl().isBlank()) {
            hienTai.setVideoUrl(duLieuMoi.getVideoUrl());
        }
        List<BienTheSanPham> dsBienTheHienCo = bienTheSanPhamRepository.findByMaSanPhamIdOrderByIdDesc(id);
        boolean daCoBienThe = dsBienTheHienCo != null && !dsBienTheHienCo.isEmpty();

        if (!daCoBienThe) {
            hienTai.setGiaCoBan(duLieuMoi.getGiaCoBan() != null ? duLieuMoi.getGiaCoBan() : BigDecimal.ZERO);
        } else if (apDungGiaChoBienThe && duLieuMoi.getGiaCoBan() != null) {
            hienTai.setGiaCoBan(duLieuMoi.getGiaCoBan());
        } else {
            // Bảo vệ Single Source of Truth: đã có SKU thì gia_co_ban luôn bám theo MIN(gia_ban) của SKU
            BigDecimal giaMinSku = dsBienTheHienCo.stream()
                    .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getGiaBan() != null)
                    .map(BienTheSanPham::getGiaBan)
                    .min(BigDecimal::compareTo)
                    .or(() -> dsBienTheHienCo.stream()
                            .map(BienTheSanPham::getGiaBan)
                            .filter(java.util.Objects::nonNull)
                            .min(BigDecimal::compareTo))
                    .orElse(hienTai.getGiaCoBan() != null ? hienTai.getGiaCoBan() : BigDecimal.ZERO);
            hienTai.setGiaCoBan(giaMinSku);
        }

        hienTai.setNoiBat(duLieuMoi.getNoiBat());
        hienTai.setKichHoat(duLieuMoi.getKichHoat());
        if (duLieuMoi.getGioiTinh() != null) hienTai.setGioiTinh(SanPham.chuanHoaGioiTinh(duLieuMoi.getGioiTinh()));

        SanPham saved = sanPhamRepository.save(hienTai);
        if (daCoBienThe && apDungGiaChoBienThe && duLieuMoi.getGiaCoBan() != null) {
            apDungGiaBanChoTatCaBienThe(saved.getId(), duLieuMoi.getGiaCoBan());
            saved.setGiaCoBan(duLieuMoi.getGiaCoBan());
        }
        if (Boolean.FALSE.equals(saved.getKichHoat())) {
            int soCombo = dongCacComboChuaSanPham(saved.getId());
            saved.setSoComboDaDongTuDong(soCombo);
        }
        return saved;
    }

    /**
     * Đồng bộ một mức giá bán chung sang toàn bộ biến thể SKU của sản phẩm (không đụng giá vốn AVCO)
     * và cập nhật luôn giá đại diện (gia_co_ban) trên sản phẩm cha.
     */
    @Transactional
    public int apDungGiaBanChoTatCaBienThe(Long sanPhamId, BigDecimal giaBanMoi) {
        if (sanPhamId == null) {
            return 0;
        }
        if (giaBanMoi == null || giaBanMoi.compareTo(BigDecimal.ZERO) < 0 || giaBanMoi.compareTo(new BigDecimal("999999999")) > 0) {
            throw new IllegalArgumentException("Giá bán áp dụng cho biến thể phải từ 0 đến 999.999.999 VNĐ!");
        }
        List<BienTheSanPham> dsBienThe = bienTheSanPhamRepository.findByMaSanPhamIdOrderByIdDesc(sanPhamId);
        if (dsBienThe == null || dsBienThe.isEmpty()) {
            return 0;
        }
        for (BienTheSanPham bt : dsBienThe) {
            bt.setGiaBan(giaBanMoi);
        }
        bienTheSanPhamRepository.saveAll(dsBienThe);
        sanPhamRepository.findById(sanPhamId).ifPresent(sp -> {
            sp.setGiaCoBan(giaBanMoi);
            sanPhamRepository.save(sp);
        });
        return dsBienThe.size();
    }

    /**
     * Đổi nhanh trạng thái Kinh doanh (Đang mở bán / Ngừng kinh doanh) của sản phẩm.
     * Khi ngừng kinh doanh, tự động đóng mọi gói Combo đang hoạt động có chứa sản phẩm này.
     */
    @Transactional
    public SanPham doiTrangThai(Long id) {
        return doiTrangThai(id, null);
    }

    /**
     * Đổi trạng thái Kinh doanh theo trạng thái đích rõ ràng (nếu null thì đảo trạng thái).
     */
    @Transactional
    public SanPham doiTrangThai(Long id, Boolean kichHoatMucTieu) {
        SanPham sp = layTheoId(id);
        boolean trangThaiMoi = (kichHoatMucTieu != null)
                ? kichHoatMucTieu
                : (sp.getKichHoat() == null || !sp.getKichHoat());
        sp.setKichHoat(trangThaiMoi);
        SanPham saved = sanPhamRepository.save(sp);
        if (!trangThaiMoi) {
            int soCombo = dongCacComboChuaSanPham(saved.getId());
            saved.setSoComboDaDongTuDong(soCombo);
        }
        return saved;
    }

    /**
     * Tự động đóng (tắt kích hoạt) mọi gói Combo đang chứa sản phẩm vừa ngừng kinh doanh.
     */
    @Transactional
    public int dongCacComboChuaSanPham(Long sanPhamId) {
        if (sanPhamId == null) {
            return 0;
        }
        if (goiComboRepository != null) {
            return goiComboRepository.tatCacComboChuaSanPham(sanPhamId);
        }
        return jdbcTemplate.update(
                "UPDATE goi_combo SET kich_hoat = 0 WHERE kich_hoat = 1 AND id IN (SELECT ma_combo_id FROM san_pham_trong_combo WHERE ma_san_pham_id = ?)",
                sanPhamId);
    }

    /**
     * Đổi nhanh trạng thái Nổi bật (Best Seller / Thường) của sản phẩm.
     */
    @Transactional
    public SanPham doiNoiBat(Long id) {
        SanPham sp = layTheoId(id);
        boolean noiBatMoi = (sp.getNoiBat() == null || !sp.getNoiBat());
        sp.setNoiBat(noiBatMoi);
        return sanPhamRepository.save(sp);
    }

    /**
     * Xóa sản phẩm có kiểm tra ràng buộc dữ liệu biến thể, hình ảnh, combo, đánh giá.
     */
    @Transactional
    public void xoa(Long id) {
        SanPham sp = layTheoId(id);

        long soBienThe = demSoBienTheCuaSanPham(id);
        if (soBienThe > 0) {
            throw new IllegalStateException(
                    "Không thể xóa sản phẩm [" + sp.getTenSanPham() + "] vì đang có " + soBienThe + " biến thể SKU thuộc sản phẩm này!"
            );
        }

        long soHinhAnh = demBanGhiThamChieu("hinh_anh", id);
        if (soHinhAnh > 0) {
            throw new IllegalStateException(
                    "Không thể xóa sản phẩm [" + sp.getTenSanPham() + "] vì đang có " + soHinhAnh + " hình ảnh gắn với sản phẩm này!"
            );
        }

        long soCombo = demBanGhiThamChieu("san_pham_trong_combo", id);
        if (soCombo > 0) {
            throw new IllegalStateException(
                    "Không thể xóa sản phẩm [" + sp.getTenSanPham() + "] vì sản phẩm đang nằm trong gói Combo khuyến mãi!"
            );
        }

        try {
            sanPhamRepository.delete(sp);
            sanPhamRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException(
                    "Không thể xóa sản phẩm [" + sp.getTenSanPham() + "] do đang được tham chiếu bởi dữ liệu biến thể hoặc đơn hàng trên hệ thống!"
            );
        }
    }

    private void chuanHoaVaValidateCoBan(SanPham sp) {
        if (sp == null) {
            throw new IllegalArgumentException("Dữ liệu sản phẩm không được để trống!");
        }

        if (sp.getMaDanhMucId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn danh mục cho sản phẩm!");
        }

        String maSp = sp.getMaSanPham() != null ? sp.getMaSanPham().trim().toUpperCase() : "";
        if (maSp.isEmpty()) {
            throw new IllegalArgumentException("Mã sản phẩm không được để trống!");
        }
        if (maSp.length() < 3 || maSp.length() > 50) {
            throw new IllegalArgumentException("Mã sản phẩm phải từ 3 đến 50 ký tự!");
        }
        if (!maSp.matches("^[A-Z0-9_-]+$")) {
            throw new IllegalArgumentException("Mã sản phẩm chỉ gồm chữ cái không dấu, chữ số, dấu gạch ngang (-) hoặc gạch dưới (_)!");
        }
        sp.setMaSanPham(maSp);

        String tenSp = sp.getTenSanPham() != null ? sp.getTenSanPham().trim() : "";
        if (tenSp.isEmpty()) {
            throw new IllegalArgumentException("Tên sản phẩm không được để trống!");
        }
        if (tenSp.length() < 3 || tenSp.length() > 255) {
            throw new IllegalArgumentException("Tên sản phẩm phải từ 3 đến 255 ký tự!");
        }
        sp.setTenSanPham(tenSp);

        String slug = sp.getDuongDanSlug() != null ? sp.getDuongDanSlug().trim().toLowerCase() : "";
        if (slug.isEmpty()) {
            throw new IllegalArgumentException("Đường dẫn slug không được để trống!");
        }
        if (slug.length() < 3 || slug.length() > 255) {
            throw new IllegalArgumentException("Đường dẫn slug phải từ 3 đến 255 ký tự!");
        }
        if (!slug.matches("^[a-z0-9]+(-[a-z0-9]+)*$")) {
            throw new IllegalArgumentException("Slug chỉ gồm chữ thường không dấu, chữ số và dấu gạch ngang (VD: ao-polo-nam-excool)!");
        }
        sp.setDuongDanSlug(slug);

        String chatLieu = sp.getChatLieu() != null ? sp.getChatLieu().trim() : "";
        if (chatLieu.isEmpty()) {
            throw new IllegalArgumentException("Chất liệu sản phẩm không được để trống!");
        }
        if (chatLieu.length() < 2 || chatLieu.length() > 150) {
            throw new IllegalArgumentException("Chất liệu sản phẩm phải từ 2 đến 150 ký tự!");
        }
        sp.setChatLieu(chatLieu);

        String formDang = sp.getFormDang() != null ? sp.getFormDang().trim() : "";
        if (formDang.isEmpty()) {
            throw new IllegalArgumentException("Form dáng sản phẩm không được để trống!");
        }
        if (formDang.length() < 2 || formDang.length() > 100) {
            throw new IllegalArgumentException("Form dáng sản phẩm phải từ 2 đến 100 ký tự!");
        }
        sp.setFormDang(formDang);

        String moTa = sp.getMoTaChiTiet() != null ? sp.getMoTaChiTiet().trim() : "";
        if (moTa.isEmpty()) {
            throw new IllegalArgumentException("Mô tả chi tiết sản phẩm không được để trống!");
        }
        if (moTa.length() < 10 || moTa.length() > 5000) {
            throw new IllegalArgumentException("Mô tả chi tiết sản phẩm phải từ 10 đến 5000 ký tự!");
        }
        sp.setMoTaChiTiet(moTa);

        if (sp.getHuongDanChonSize() != null) {
            String hdSize = sp.getHuongDanChonSize().trim();
            if (hdSize.length() > 3000) {
                throw new IllegalArgumentException("Hướng dẫn chọn size không được vượt quá 3000 ký tự!");
            }
            sp.setHuongDanChonSize(hdSize.isEmpty() ? null : hdSize);
        }

        if (sp.getGiaCoBan() == null) {
            sp.setGiaCoBan(BigDecimal.ZERO);
        }
        if (sp.getGiaCoBan().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá cơ bản không được nhỏ hơn 0 VNĐ!");
        }
        if (sp.getGiaCoBan().compareTo(new BigDecimal("999999999")) > 0) {
            throw new IllegalArgumentException("Giá cơ bản không được vượt quá 999.999.999 VNĐ!");
        }

        if (sp.getNoiBat() == null) {
            sp.setNoiBat(false);
        }
        if (sp.getKichHoat() == null) {
            sp.setKichHoat(true);
        }
    }

    private long demSoBienTheCuaSanPham(Long sanPhamId) {
        return demBanGhiThamChieu("bien_the_san_pham", sanPhamId);
    }

    private long demBanGhiThamChieu(String tenBang, Long sanPhamId) {
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [" + tenBang + "] WHERE [ma_san_pham_id] = ?",
                    Long.class,
                    sanPhamId
            );
            return count != null ? count : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /**
     * Lấy toàn bộ hình ảnh thuộc sản phẩm (ảnh bìa đại diện và toàn bộ ảnh phụ).
     */
    @Transactional(readOnly = true)
    public List<HinhAnh> layDanhSachHinhAnhSanPham(Long sanPhamId) {
        if (sanPhamId == null) {
            return Collections.emptyList();
        }
        List<HinhAnh> list = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        if (list.isEmpty()) {
            list = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        }
        return list;
    }

    /**
     * Tải lên và lưu danh sách hình ảnh (File từ máy tính hoặc Link URL) cho sản phẩm (chuẩn sàn TMĐT SIMPLAIN).
     */
    @Transactional
    public int luuDanhSachHinhAnhSanPham(Long sanPhamId, MultipartFile[] filesAnh, String duongDanAnhUrl) {
        if (sanPhamId == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        SanPham sp = sanPhamRepository.findById(sanPhamId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sản phẩm với ID: " + sanPhamId));

        List<MultipartFile> filesHopLe = locVaValidateDanhSachFileAnh(filesAnh);
        boolean coUrl = duongDanAnhUrl != null && !duongDanAnhUrl.isBlank();

        if (filesHopLe.isEmpty() && !coUrl) {
            return 0;
        }

        List<HinhAnh> hienCo = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        boolean daCoAnhDaiDien = hienCo.stream().anyMatch(ha -> Boolean.TRUE.equals(ha.getLaAnhDaiDien()));
        int thuTuTiepTheo = hienCo.size() + 1;
        int soAnhDaLuu = 0;

        // 1. Lưu các file upload từ máy tính
        if (!filesHopLe.isEmpty()) {
            try {
                Path thuMucUpload = Paths.get("uploads");
                if (!Files.exists(thuMucUpload)) {
                    Files.createDirectories(thuMucUpload);
                }

                for (MultipartFile file : filesHopLe) {
                    String tenGoc = Objects.requireNonNull(file.getOriginalFilename());
                    String duoiFile = tenGoc.substring(tenGoc.lastIndexOf('.')).toLowerCase();
                    String tenFileAnToan = "sp_" + sanPhamId + "_" + System.currentTimeMillis() + "_" +
                            UUID.randomUUID().toString().substring(0, 6) + duoiFile;

                    Files.copy(file.getInputStream(), thuMucUpload.resolve(tenFileAnToan), StandardCopyOption.REPLACE_EXISTING);

                    boolean datLamDaiDien = !daCoAnhDaiDien;
                    if (datLamDaiDien) {
                        daCoAnhDaiDien = true;
                    }

                    HinhAnh hinhAnh = HinhAnh.builder()
                            .maSanPhamId(sanPhamId)
                            .maBienTheId(null)
                            .duongDanAnh("/uploads/" + tenFileAnToan)
                            .laAnhDaiDien(datLamDaiDien)
                            .thuTu(thuTuTiepTheo++)
                            .build();
                    hinhAnhRepository.save(hinhAnh);
                    soAnhDaLuu++;
                }
            } catch (IOException e) {
                throw new IllegalStateException("Lỗi khi lưu file hình ảnh sản phẩm lên máy chủ: " + e.getMessage());
            }
        }

        // 2. Lưu các URL ảnh (hỗ trợ nhiều link phân cách bằng phẩy hoặc xuống dòng)
        if (coUrl) {
            String[] urls = duongDanAnhUrl.split("[,\\r\\n]+");
            for (String rawUrl : urls) {
                String cleanUrl = rawUrl.trim();
                if (!cleanUrl.isEmpty()) {
                    boolean datLamDaiDien = !daCoAnhDaiDien;
                    if (datLamDaiDien) {
                        daCoAnhDaiDien = true;
                    }
                    HinhAnh hinhAnh = HinhAnh.builder()
                            .maSanPhamId(sanPhamId)
                            .maBienTheId(null)
                            .duongDanAnh(cleanUrl)
                            .laAnhDaiDien(datLamDaiDien)
                            .thuTu(thuTuTiepTheo++)
                            .build();
                    hinhAnhRepository.save(hinhAnh);
                    soAnhDaLuu++;
                }
            }
        }

        hinhAnhRepository.flush();
        return soAnhDaLuu;
    }

    /**
     * Tải lên và lưu riêng biệt Ảnh đại diện (Cover/Avatar) và Album Ảnh phụ (Secondary Images) cho sản phẩm (US08, US09).
     * <p>Cho phép người dùng quản lý độc lập ảnh bìa chính và các góc chụp chi tiết.</p>
     */
    @Transactional
    public void luuAnhChoSanPhamTachBiet(Long sanPhamId,
                                         MultipartFile fileAnhDaiDien,
                                         String urlAnhDaiDien,
                                         MultipartFile[] filesAnhPhu,
                                         String urlsAnhPhu) {
        if (sanPhamId == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }

        boolean coFileDaiDien = fileAnhDaiDien != null && !fileAnhDaiDien.isEmpty();
        boolean coUrlDaiDien = urlAnhDaiDien != null && !urlAnhDaiDien.isBlank();
        boolean coAnhDaiDienMoi = coFileDaiDien || coUrlDaiDien;

        // 1. Xử lý Ảnh đại diện nếu người dùng cung cấp riêng
        if (coAnhDaiDienMoi) {
            // Đặt các ảnh đại diện cũ thành ảnh phụ
            List<HinhAnh> dsHienCo = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
            for (HinhAnh ha : dsHienCo) {
                if (Boolean.TRUE.equals(ha.getLaAnhDaiDien())) {
                    ha.setLaAnhDaiDien(false);
                }
            }
            hinhAnhRepository.saveAll(dsHienCo);

            if (coFileDaiDien) {
                MultipartFile validated = validateMotFileAnh(fileAnhDaiDien);
                if (validated != null) {
                    luuMotFileAnh(sanPhamId, validated, true, 1);
                }
            } else {
                luuMotUrlAnh(sanPhamId, urlAnhDaiDien.trim(), true, 1);
            }
        }

        // 2. Xử lý Album Ảnh phụ
        List<MultipartFile> filesPhuHopLe = locVaValidateDanhSachFileAnh(filesAnhPhu);
        boolean coUrlsPhu = urlsAnhPhu != null && !urlsAnhPhu.isBlank();

        // Kiểm tra xem hiện tại đã có ảnh đại diện chưa (nếu chưa có thì ảnh phụ đầu tiên sẽ làm ảnh đại diện)
        List<HinhAnh> dsSauDaiDien = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        boolean daCoAnhDaiDien = dsSauDaiDien.stream().anyMatch(ha -> Boolean.TRUE.equals(ha.getLaAnhDaiDien()));
        int thuTuTiepTheo = dsSauDaiDien.size() + 1;

        if (!filesPhuHopLe.isEmpty()) {
            for (MultipartFile file : filesPhuHopLe) {
                boolean datLamDaiDien = !daCoAnhDaiDien;
                if (datLamDaiDien) {
                    daCoAnhDaiDien = true;
                }
                luuMotFileAnh(sanPhamId, file, datLamDaiDien, datLamDaiDien ? 1 : thuTuTiepTheo++);
            }
        }

        if (coUrlsPhu) {
            String[] urls = urlsAnhPhu.split("[,\\r\\n]+");
            for (String rawUrl : urls) {
                String cleanUrl = rawUrl.trim();
                if (!cleanUrl.isEmpty()) {
                    boolean datLamDaiDien = !daCoAnhDaiDien;
                    if (datLamDaiDien) {
                        daCoAnhDaiDien = true;
                    }
                    luuMotUrlAnh(sanPhamId, cleanUrl, datLamDaiDien, datLamDaiDien ? 1 : thuTuTiepTheo++);
                }
            }
        }

        hinhAnhRepository.flush();
    }

    /**
     * Cập nhật hoặc thay thế riêng Ảnh đại diện chính (Cover Image) cho sản phẩm.
     */
    @Transactional
    public HinhAnh capNhatAnhDaiDienSanPham(Long sanPhamId, MultipartFile fileAnhDaiDien, String urlAnhDaiDien) {
        if (sanPhamId == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        boolean coFile = fileAnhDaiDien != null && !fileAnhDaiDien.isEmpty();
        boolean coUrl = urlAnhDaiDien != null && !urlAnhDaiDien.isBlank();
        if (!coFile && !coUrl) {
            throw new IllegalArgumentException("Vui lòng chọn file ảnh đại diện hoặc nhập đường dẫn URL ảnh!");
        }

        // Đổi các ảnh đại diện cũ thành ảnh phụ
        List<HinhAnh> dsHienCo = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        for (HinhAnh ha : dsHienCo) {
            if (Boolean.TRUE.equals(ha.getLaAnhDaiDien())) {
                ha.setLaAnhDaiDien(false);
            }
        }
        hinhAnhRepository.saveAll(dsHienCo);

        HinhAnh anhMoi;
        if (coFile) {
            MultipartFile validated = validateMotFileAnh(fileAnhDaiDien);
            anhMoi = luuMotFileAnh(sanPhamId, validated, true, 1);
        } else {
            anhMoi = luuMotUrlAnh(sanPhamId, urlAnhDaiDien.trim(), true, 1);
        }
        hinhAnhRepository.flush();
        return anhMoi;
    }

    /**
     * Tải lên bổ sung các ảnh phụ cho sản phẩm mà không làm thay đổi ảnh đại diện hiện tại.
     */
    @Transactional
    public int themAnhPhuChoSanPham(Long sanPhamId, MultipartFile[] filesAnhPhu, String urlsAnhPhu) {
        if (sanPhamId == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        List<MultipartFile> filesHopLe = locVaValidateDanhSachFileAnh(filesAnhPhu);
        boolean coUrl = urlsAnhPhu != null && !urlsAnhPhu.isBlank();
        if (filesHopLe.isEmpty() && !coUrl) {
            return 0;
        }

        List<HinhAnh> dsHienCo = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        boolean daCoDaiDien = dsHienCo.stream().anyMatch(ha -> Boolean.TRUE.equals(ha.getLaAnhDaiDien()));
        int thuTuTiepTheo = dsHienCo.size() + 1;
        int count = 0;

        for (MultipartFile file : filesHopLe) {
            boolean datLamDaiDien = !daCoDaiDien;
            if (datLamDaiDien) {
                daCoDaiDien = true;
            }
            luuMotFileAnh(sanPhamId, file, datLamDaiDien, datLamDaiDien ? 1 : thuTuTiepTheo++);
            count++;
        }

        if (coUrl) {
            String[] urls = urlsAnhPhu.split("[,\\r\\n]+");
            for (String rawUrl : urls) {
                String cleanUrl = rawUrl.trim();
                if (!cleanUrl.isEmpty()) {
                    boolean datLamDaiDien = !daCoDaiDien;
                    if (datLamDaiDien) {
                        daCoDaiDien = true;
                    }
                    luuMotUrlAnh(sanPhamId, cleanUrl, datLamDaiDien, datLamDaiDien ? 1 : thuTuTiepTheo++);
                    count++;
                }
            }
        }
        hinhAnhRepository.flush();
        return count;
    }

    /**
     * Lấy riêng Ảnh đại diện chính của sản phẩm.
     */
    @Transactional(readOnly = true)
    public HinhAnh layAnhDaiDienSanPham(Long sanPhamId) {
        if (sanPhamId == null) return null;
        List<HinhAnh> ds = layDanhSachHinhAnhSanPham(sanPhamId);
        return ds.stream()
                .filter(ha -> Boolean.TRUE.equals(ha.getLaAnhDaiDien()))
                .findFirst()
                .orElse(!ds.isEmpty() ? ds.get(0) : null);
    }

    /**
     * Lấy danh sách các Ảnh phụ của sản phẩm (loại trừ ảnh đại diện chính).
     */
    @Transactional(readOnly = true)
    public List<HinhAnh> layDanhSachAnhPhuSanPham(Long sanPhamId) {
        if (sanPhamId == null) return Collections.emptyList();
        List<HinhAnh> ds = layDanhSachHinhAnhSanPham(sanPhamId);
        HinhAnh daiDien = layAnhDaiDienSanPham(sanPhamId);
        if (daiDien == null) return Collections.emptyList();
        return ds.stream()
                .filter(ha -> !Objects.equals(ha.getId(), daiDien.getId()))
                .toList();
    }

    /**
     * Đặt một hình ảnh làm Ảnh bìa / Ảnh đại diện chính (Cover Image) cho sản phẩm (chuẩn sàn TMĐT).
     */
    @Transactional
    public HinhAnh datAnhDaiDienSanPham(Long sanPhamId, Long hinhAnhId) {
        if (sanPhamId == null || hinhAnhId == null) {
            throw new IllegalArgumentException("ID sản phẩm và ID hình ảnh không được để trống!");
        }
        HinhAnh anhChon = hinhAnhRepository.findById(hinhAnhId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hình ảnh với ID: " + hinhAnhId));

        if (!Objects.equals(anhChon.getMaSanPhamId(), sanPhamId)) {
            throw new IllegalArgumentException("Hình ảnh không thuộc về sản phẩm này!");
        }

        List<HinhAnh> dsAnhSp = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        if (dsAnhSp.isEmpty()) {
            dsAnhSp = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        }

        for (HinhAnh ha : dsAnhSp) {
            boolean laChon = ha.getId().equals(hinhAnhId);
            ha.setLaAnhDaiDien(laChon);
            if (laChon) {
                ha.setThuTu(1);
            }
        }
        hinhAnhRepository.saveAll(dsAnhSp);
        hinhAnhRepository.flush();
        return anhChon;
    }

    /**
     * Xóa một hình ảnh khỏi sản phẩm. Nếu là ảnh bìa đại diện thì tự động đôn ảnh phụ đầu tiên lên làm ảnh bìa.
     */
    @Transactional
    public void xoaHinhAnhSanPham(Long sanPhamId, Long hinhAnhId) {
        if (sanPhamId == null || hinhAnhId == null) {
            throw new IllegalArgumentException("ID sản phẩm và ID hình ảnh không được để trống!");
        }
        HinhAnh anh = hinhAnhRepository.findById(hinhAnhId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hình ảnh với ID: " + hinhAnhId));

        if (!Objects.equals(anh.getMaSanPhamId(), sanPhamId)) {
            throw new IllegalArgumentException("Hình ảnh không thuộc về sản phẩm này!");
        }

        boolean dangLaDaiDien = Boolean.TRUE.equals(anh.getLaAnhDaiDien());
        String duongDan = anh.getDuongDanAnh();

        hinhAnhRepository.delete(anh);
        hinhAnhRepository.flush();

        // Chỉ xóa file vật lý khi không còn bản ghi HinhAnh nào (ở sản phẩm hoặc biến thể) dùng chung đường dẫn này
        if (duongDan != null && duongDan.startsWith("/uploads/")
                && hinhAnhRepository.countByDuongDanAnh(duongDan) == 0) {
            try {
                // Chặn path traversal: chỉ xóa file nằm trong thư mục uploads
                Path pathFile = vn.fpoly.simplain.util.TepTaiLenAnToan.duongDanTrongUploads(duongDan);
                if (pathFile != null) {
                    Files.deleteIfExists(pathFile);
                }
            } catch (Exception ignored) {
            }
        }

        // Tự động đôn ảnh tiếp theo lên làm ảnh bìa đại diện
        if (dangLaDaiDien) {
            List<HinhAnh> conLai = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
            if (conLai.isEmpty()) {
                conLai = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
            }
            if (!conLai.isEmpty()) {
                HinhAnh dauTien = conLai.get(0);
                dauTien.setLaAnhDaiDien(true);
                dauTien.setThuTu(1);
                hinhAnhRepository.save(dauTien);
                hinhAnhRepository.flush();
            }
        }
    }

    /**
     * Đổi thứ tự hiển thị của ảnh phụ (tiến/lùi) để sắp xếp bộ sưu tập ảnh theo ý muốn.
     */
    @Transactional
    public void doiThuTuHinhAnhSanPham(Long sanPhamId, Long hinhAnhId, String huongDi) {
        if (sanPhamId == null || hinhAnhId == null) {
            return;
        }
        List<HinhAnh> dsAnh = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
        if (dsAnh.size() < 2) {
            return;
        }

        int viTri = -1;
        for (int i = 0; i < dsAnh.size(); i++) {
            if (dsAnh.get(i).getId().equals(hinhAnhId)) {
                viTri = i;
                break;
            }
        }
        if (viTri == -1) {
            return;
        }

        int viTriHoanDoi = -1;
        if ("trai".equalsIgnoreCase(huongDi) || "len".equalsIgnoreCase(huongDi)) {
            if (viTri > 0) viTriHoanDoi = viTri - 1;
        } else if ("phai".equalsIgnoreCase(huongDi) || "xuong".equalsIgnoreCase(huongDi)) {
            if (viTri < dsAnh.size() - 1) viTriHoanDoi = viTri + 1;
        }

        if (viTriHoanDoi != -1) {
            HinhAnh a = dsAnh.get(viTri);
            HinhAnh b = dsAnh.get(viTriHoanDoi);

            Integer thuTuTemp = a.getThuTu();
            a.setThuTu(b.getThuTu() != null ? b.getThuTu() : viTri);
            b.setThuTu(thuTuTemp != null ? thuTuTemp : viTriHoanDoi);

            Boolean daiDienTemp = a.getLaAnhDaiDien();
            a.setLaAnhDaiDien(b.getLaAnhDaiDien());
            b.setLaAnhDaiDien(daiDienTemp);

            hinhAnhRepository.save(a);
            hinhAnhRepository.save(b);
            hinhAnhRepository.flush();
        }
    }

    private List<MultipartFile> locVaValidateDanhSachFileAnh(MultipartFile[] filesAnh) {
        List<MultipartFile> filesHopLe = new ArrayList<>();
        if (filesAnh == null || filesAnh.length == 0) {
            return filesHopLe;
        }

        long maxBytes = 10L * 1024 * 1024; // 10MB
        List<String> duoiHopLe = List.of(".jpg", ".jpeg", ".png", ".webp", ".gif");

        for (MultipartFile file : filesAnh) {
            if (file == null || file.isEmpty() || file.getOriginalFilename() == null) {
                continue;
            }
            if (file.getSize() > maxBytes) {
                throw new IllegalArgumentException("File ảnh [" + file.getOriginalFilename() +
                        "] vượt quá kích thước cho phép 10MB!");
            }
            String tenGoc = file.getOriginalFilename().toLowerCase();
            boolean dungDinhDang = duoiHopLe.stream().anyMatch(tenGoc::endsWith);
            if (!dungDinhDang) {
                throw new IllegalArgumentException("File [" + file.getOriginalFilename() +
                        "] không đúng định dạng ảnh hợp lệ (chỉ chấp nhận: JPG, JPEG, PNG, WEBP, GIF, SVG)!");
            }
            filesHopLe.add(file);
        }
        return filesHopLe;
    }

    private MultipartFile validateMotFileAnh(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getOriginalFilename() == null) {
            return null;
        }
        long maxBytes = 10L * 1024 * 1024; // 10MB
        List<String> duoiHopLe = List.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException("File ảnh [" + file.getOriginalFilename() +
                    "] vượt quá kích thước cho phép 10MB!");
        }
        String tenGoc = file.getOriginalFilename().toLowerCase();
        boolean dungDinhDang = duoiHopLe.stream().anyMatch(tenGoc::endsWith);
        if (!dungDinhDang) {
            throw new IllegalArgumentException("File [" + file.getOriginalFilename() +
                    "] không đúng định dạng ảnh hợp lệ (chỉ chấp nhận: JPG, JPEG, PNG, WEBP, GIF, SVG)!");
        }
        return file;
    }

    private HinhAnh luuMotFileAnh(Long sanPhamId, MultipartFile file, boolean laAnhDaiDien, int thuTu) {
        try {
            Path thuMucUpload = Paths.get("uploads");
            if (!Files.exists(thuMucUpload)) {
                Files.createDirectories(thuMucUpload);
            }
            String tenGoc = Objects.requireNonNull(file.getOriginalFilename());
            String duoiFile = tenGoc.substring(tenGoc.lastIndexOf('.')).toLowerCase();
            String prefix = laAnhDaiDien ? "thumb_" : "sp_";
            String tenFileAnToan = prefix + sanPhamId + "_" + System.currentTimeMillis() + "_" +
                    UUID.randomUUID().toString().substring(0, 6) + duoiFile;

            Files.copy(file.getInputStream(), thuMucUpload.resolve(tenFileAnToan), StandardCopyOption.REPLACE_EXISTING);

            HinhAnh hinhAnh = HinhAnh.builder()
                    .maSanPhamId(sanPhamId)
                    .maBienTheId(null)
                    .duongDanAnh("/uploads/" + tenFileAnToan)
                    .laAnhDaiDien(laAnhDaiDien)
                    .thuTu(thuTu)
                    .build();
            return hinhAnhRepository.save(hinhAnh);
        } catch (IOException e) {
            throw new IllegalStateException("Lỗi khi lưu file hình ảnh sản phẩm: " + e.getMessage());
        }
    }

    private HinhAnh luuMotUrlAnh(Long sanPhamId, String url, boolean laAnhDaiDien, int thuTu) {
        HinhAnh hinhAnh = HinhAnh.builder()
                .maSanPhamId(sanPhamId)
                .maBienTheId(null)
                .duongDanAnh(url.trim())
                .laAnhDaiDien(laAnhDaiDien)
                .thuTu(thuTu)
                .build();
        return hinhAnhRepository.save(hinhAnh);
    }
}
