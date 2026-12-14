package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.TaoGoiComboRequest;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.GoiCombo;
import vn.fpoly.simplain.entity.HinhAnh;
import vn.fpoly.simplain.entity.KichThuoc;
import vn.fpoly.simplain.entity.MauSac;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.entity.SanPhamTrongCombo;
import vn.fpoly.simplain.repository.DanhMucRepository;
import vn.fpoly.simplain.repository.GoiComboRepository;
import vn.fpoly.simplain.repository.HinhAnhRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;
import vn.fpoly.simplain.repository.SanPhamTrongComboRepository;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Service xử lý nghiệp vụ Thiết lập Gói Combo kích cầu giá fix (US28 - Mod 6 / Bán hàng - Khoa).
 * - Tiêu chí 1: Tạo gói giá fix (VD: Tự chọn 3 áo giá 299k).
 * - Tiêu chí 2: Map san_pham_trong_combo các áo được áp dụng.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GoiComboService {

    private final GoiComboRepository goiComboRepository;
    private final SanPhamTrongComboRepository sanPhamTrongComboRepository;
    private final SanPhamRepository sanPhamRepository;
    private final SanPhamService sanPhamService;
    private final DanhMucRepository danhMucRepository;
    private final HinhAnhRepository hinhAnhRepository;

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    /**
     * Lấy danh sách Gói Combo phân trang và tìm kiếm (US28).
     */
    @Transactional(readOnly = true)
    public Page<GoiCombo> layDanhSachGoiCombo(String tuKhoa, Boolean kichHoat, Pageable pageable) {
        return layDanhSachGoiCombo(tuKhoa, kichHoat, null, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<GoiCombo> layDanhSachGoiCombo(String tuKhoa, Boolean kichHoat, Integer soMonQuyDinh, BigDecimal giaTu, BigDecimal giaDen, Pageable pageable) {
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        Page<GoiCombo> page = goiComboRepository.timKiemGoiCombo(tuKhoaChuan, kichHoat, soMonQuyDinh, giaTu, giaDen, pageable);

        for (GoiCombo combo : page.getContent()) {
            lamGiauThongTinCombo(combo);
        }
        return page;
    }

    /**
     * Lấy chi tiết Gói Combo theo ID kèm danh sách sản phẩm được map (US28).
     */
    @Transactional(readOnly = true)
    public GoiCombo layTheoId(Long id) {
        GoiCombo combo = goiComboRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Gói Combo với ID: " + id));
        lamGiauThongTinCombo(combo);
        return combo;
    }

    /**
     * Tạo mới Gói Combo giá fix và map san_pham_trong_combo (US28).
     */
    @Transactional
    public GoiCombo taoMoi(TaoGoiComboRequest req) {
        log.info("Admin tạo mới gói combo: {}", req.getMaCombo());

        // Chuẩn hóa dữ liệu
        chuanHoaDuLieu(req);

        // Kiểm tra validate nghiệp vụ
        validateNghiepVu(req, null);

        // Lưu Gói Combo vào CSDL
        GoiCombo combo = GoiCombo.builder()
                .maCombo(req.getMaCombo())
                .tenCombo(req.getTenCombo())
                .duongDanSlug(req.getDuongDanSlug())
                .giaCombo(req.getGiaCombo())
                .soMonQuyDinh(req.getSoMonQuyDinh())
                .moTa(req.getMoTa() != null ? req.getMoTa().trim() : null)
                .kichHoat(req.getKichHoat() != null ? req.getKichHoat() : true)
                .build();

        GoiCombo saved = goiComboRepository.saveAndFlush(combo);

        // Tiêu chí 2: Map san_pham_trong_combo
        luuDanhSachSanPhamTrongCombo(saved.getId(), req.getDanhSachSanPhamIds());

        lamGiauThongTinCombo(saved);
        return saved;
    }

    /**
     * Cập nhật thông tin Gói Combo và cập nhật lại map san_pham_trong_combo (US28).
     */
    @Transactional
    public GoiCombo capNhat(Long id, TaoGoiComboRequest req) {
        log.info("Admin cập nhật gói combo ID {}: {}", id, req.getMaCombo());

        GoiCombo existing = goiComboRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Gói Combo cần cập nhật với ID: " + id));

        // Chuẩn hóa dữ liệu
        chuanHoaDuLieu(req);

        // Kiểm tra validate nghiệp vụ (loại trừ ID hiện tại khi check unique)
        validateNghiepVu(req, id);

        // Cập nhật thông tin gói
        existing.setMaCombo(req.getMaCombo());
        existing.setTenCombo(req.getTenCombo());
        existing.setDuongDanSlug(req.getDuongDanSlug());
        existing.setGiaCombo(req.getGiaCombo());
        existing.setSoMonQuyDinh(req.getSoMonQuyDinh());
        existing.setMoTa(req.getMoTa() != null ? req.getMoTa().trim() : null);
        if (req.getKichHoat() != null) {
            existing.setKichHoat(req.getKichHoat());
        }

        GoiCombo updated = goiComboRepository.saveAndFlush(existing);

        // Cập nhật lại mapping san_pham_trong_combo: Xóa cũ và ghi mới
        sanPhamTrongComboRepository.xoaTheoMaComboId(id);
        luuDanhSachSanPhamTrongCombo(id, req.getDanhSachSanPhamIds());

        lamGiauThongTinCombo(updated);
        return updated;
    }

    /**
     * Bật / Tắt trạng thái kích hoạt của gói combo.
     */
    @Transactional
    public boolean toggleKichHoat(Long id) {
        GoiCombo combo = goiComboRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Gói Combo ID: " + id));
        boolean trangThaiMoi = (combo.getKichHoat() == null) || !combo.getKichHoat();
        if (trangThaiMoi) {
            List<SanPham> dsSp = sanPhamTrongComboRepository.layDanhSachSanPhamTheoComboId(id);
            List<String> dsNgungBan = dsSp.stream()
                    .filter(sp -> !Boolean.TRUE.equals(sp.getKichHoat()))
                    .map(SanPham::getTenSanPham)
                    .toList();
            if (!dsNgungBan.isEmpty()) {
                throw new IllegalArgumentException(
                        "Không thể mở lại gói Combo [" + combo.getTenCombo() + "] vì đang chứa sản phẩm ngừng kinh doanh: "
                                + String.join(", ", dsNgungBan)
                                + ". Vui lòng mở bán lại sản phẩm hoặc chỉnh sửa danh sách sản phẩm trong combo trước!");
            }
        }
        combo.setKichHoat(trangThaiMoi);
        goiComboRepository.saveAndFlush(combo);
        return trangThaiMoi;
    }

    /**
     * Xóa gói combo.
     */
    @Transactional
    public void xoa(Long id) {
        GoiCombo combo = goiComboRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Gói Combo ID: " + id));
        sanPhamTrongComboRepository.xoaTheoMaComboId(id);
        goiComboRepository.delete(combo);
    }

    /**
     * Lấy danh sách tất cả sản phẩm đang kinh doanh để hiển thị lên form chọn sản phẩm vào combo (US28).
     */
    @Transactional(readOnly = true)
    public List<SanPham> layTatCaSanPhamKhaDungChoCombo() {
        List<SanPham> dsSanPham = sanPhamRepository.findAll().stream()
                .filter(sp -> Boolean.TRUE.equals(sp.getKichHoat()))
                .toList();
        sanPhamService.lamGiauThongTinHienThi(dsSanPham);
        return dsSanPham;
    }

    /**
     * Tìm kiếm và lọc sản phẩm kiểu POS cho màn hình Thiết lập Gói Combo.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> timKiemSanPhamChoCombo(
            String tuKhoa,
            Long maDanhMucId,
            Long maMauSacId,
            Long maKichThuocId,
            String formDang,
            BigDecimal giaTu,
            BigDecimal giaDen,
            String tonKho) {

        String kwNorm = chuanHoaTimKiem(tuKhoa);
        String formDangFilter = (formDang != null && !formDang.isBlank()) ? formDang.trim() : null;
        String tonKhoFilter = (tonKho != null) ? tonKho.trim().toUpperCase(Locale.ROOT) : "TAT_CA";

        List<SanPham> dsSanPham = layTatCaSanPhamKhaDungChoCombo();

        Set<Long> dmFilter = null;
        if (maDanhMucId != null) {
            List<DanhMuc> tatCaDm = danhMucRepository.findAll();
            dmFilter = new HashSet<>();
            dmFilter.add(maDanhMucId);
            boolean themMoi = true;
            while (themMoi) {
                themMoi = false;
                for (DanhMuc dm : tatCaDm) {
                    if (dm.getId() != null && dm.getMaDanhMucCha() != null
                            && dmFilter.contains(dm.getMaDanhMucCha())
                            && dmFilter.add(dm.getId())) {
                        themMoi = true;
                    }
                }
            }
        }

        final Set<Long> finalDmFilter = dmFilter;
        List<SanPham> dsLoc = dsSanPham.stream()
                .filter(sp -> {
                    if (finalDmFilter != null && (sp.getMaDanhMucId() == null || !finalDmFilter.contains(sp.getMaDanhMucId()))) {
                        return false;
                    }
                    if (formDangFilter != null) {
                        String fd = sp.getFormDang() != null ? sp.getFormDang().trim() : "";
                        if (!fd.equalsIgnoreCase(formDangFilter)) {
                            return false;
                        }
                    }
                    List<BienTheSanPham> dsBt = sp.getDanhSachBienThe() != null ? sp.getDanhSachBienThe() : Collections.emptyList();
                    if (maMauSacId != null && dsBt.stream().noneMatch(bt -> Objects.equals(bt.getMaMauSacId(), maMauSacId))) {
                        return false;
                    }
                    if (maKichThuocId != null && dsBt.stream().noneMatch(bt -> Objects.equals(bt.getMaKichThuocId(), maKichThuocId))) {
                        return false;
                    }
                    BigDecimal gia = sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO;
                    if (giaTu != null && gia.compareTo(giaTu) < 0) {
                        return false;
                    }
                    if (giaDen != null && gia.compareTo(giaDen) > 0) {
                        return false;
                    }
                    int tongTon = sp.getTongTonKho();
                    switch (tonKhoFilter) {
                        case "CON_HANG":
                            if (tongTon <= 0) return false;
                            break;
                        case "SAP_HET":
                            if (tongTon <= 0 || tongTon > 10) return false;
                            break;
                        case "HET_HANG":
                            if (tongTon != 0) return false;
                            break;
                        default:
                            break;
                    }
                    if (!kwNorm.isEmpty()) {
                        StringBuilder sb = new StringBuilder();
                        if (sp.getMaSanPham() != null) sb.append(sp.getMaSanPham()).append(' ');
                        if (sp.getTenSanPham() != null) sb.append(sp.getTenSanPham()).append(' ');
                        if (sp.getTenDanhMuc() != null) sb.append(sp.getTenDanhMuc()).append(' ');
                        if (sp.getFormDang() != null) sb.append(sp.getFormDang()).append(' ');
                        if (sp.getChatLieu() != null) sb.append(sp.getChatLieu()).append(' ');
                        for (BienTheSanPham bt : dsBt) {
                            if (bt.getMaSku() != null) sb.append(bt.getMaSku()).append(' ');
                            if (bt.getMaVachBarcode() != null) sb.append(bt.getMaVachBarcode()).append(' ');
                            if (bt.getTenMauSac() != null) sb.append(bt.getTenMauSac()).append(' ');
                            if (bt.getMaKichThuoc() != null) sb.append(bt.getMaKichThuoc()).append(' ');
                        }
                        if (!chuanHoaTimKiem(sb.toString()).contains(kwNorm)) {
                            return false;
                        }
                    }
                    return true;
                })
                .sorted(Comparator.comparing(SanPham::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        // Nạp ảnh đại diện theo biến thể trong 1 truy vấn để hiển thị chuẩn theo từng màu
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
        for (HinhAnh ha : tatCaAnh) {
            if (ha.getMaBienTheId() != null && ha.getDuongDanAnh() != null && !ha.getDuongDanAnh().isBlank()) {
                mapAnhTheoBienThe.putIfAbsent(ha.getMaBienTheId(), ha.getDuongDanAnh());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>(dsLoc.size());
        for (SanPham sp : dsLoc) {
            List<Map<String, String>> dsMau = new ArrayList<>();
            if (sp.getDanhSachMauSac() != null) {
                for (MauSac ms : sp.getDanhSachMauSac()) {
                    if (dsMau.size() >= 6) break;
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("tenMau", ms.getTenMau() != null ? ms.getTenMau() : "");
                    m.put("maMauHex", ms.getMaMau() != null ? ms.getMaMau() : "#000000");
                    dsMau.add(m);
                }
            }
            List<String> dsSize = new ArrayList<>();
            if (sp.getDanhSachKichThuoc() != null) {
                for (KichThuoc kt : sp.getDanhSachKichThuoc()) {
                    String s = (kt.getMaKichThuoc() != null && !kt.getMaKichThuoc().isBlank())
                            ? kt.getMaKichThuoc().trim()
                            : (kt.getTenKichThuoc() != null ? kt.getTenKichThuoc() : "");
                    if (!s.isBlank() && !dsSize.contains(s)) {
                        dsSize.add(s);
                    }
                }
            }

            String spAnhMacDinh = sp.getAnhDaiDienUrl() != null ? sp.getAnhDaiDienUrl() : "/images/tam/san-pham.jpg";
            List<Map<String, Object>> dsBienTheMap = new ArrayList<>();
            if (sp.getDanhSachBienThe() != null) {
                for (BienTheSanPham bt : sp.getDanhSachBienThe()) {
                    if (Boolean.FALSE.equals(bt.getKichHoat())) continue;
                    String anhBt = mapAnhTheoBienThe.get(bt.getId());
                    if (anhBt == null || anhBt.isBlank()) {
                        anhBt = (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank())
                                ? bt.getAnhDaiDienUrl()
                                : spAnhMacDinh;
                    }
                    Map<String, Object> btMap = new LinkedHashMap<>();
                    btMap.put("maBienTheId", bt.getId());
                    btMap.put("maSku", bt.getMaSku());
                    btMap.put("maVach", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : bt.getMaSku());
                    btMap.put("maMauSacId", bt.getMaMauSacId());
                    btMap.put("tenMauSac", bt.getTenMauSac() != null ? bt.getTenMauSac() : "Mặc định");
                    btMap.put("maMauHex", bt.getMaMauHex() != null ? bt.getMaMauHex() : "#94a3b8");
                    btMap.put("maKichThuocId", bt.getMaKichThuocId());
                    btMap.put("maKichThuoc", bt.getMaKichThuoc() != null ? bt.getMaKichThuoc() : "");
                    btMap.put("tenKichThuoc", bt.getTenKichThuoc() != null && !bt.getTenKichThuoc().isBlank()
                            ? bt.getTenKichThuoc()
                            : (bt.getMaKichThuoc() != null ? bt.getMaKichThuoc() : ""));
                    btMap.put("giaBan", bt.getGiaBan() != null ? bt.getGiaBan()
                            : (sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO));
                    btMap.put("tonKhoHienTai", bt.getSoLuong() != null ? bt.getSoLuong() : 0);
                    btMap.put("anhDaiDienUrl", anhBt);
                    dsBienTheMap.add(btMap);
                }
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", sp.getId());
            item.put("maSanPham", sp.getMaSanPham());
            item.put("tenSanPham", sp.getTenSanPham());
            item.put("tenDanhMuc", sp.getTenDanhMuc() != null ? sp.getTenDanhMuc() : "Mặc định");
            item.put("formDang", sp.getFormDang() != null && !sp.getFormDang().isBlank() ? sp.getFormDang() : "Regular Fit");
            item.put("chatLieu", sp.getChatLieu() != null ? sp.getChatLieu() : "");
            item.put("giaCoBan", sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO);
            item.put("tongTonKho", sp.getTongTonKho());
            item.put("anhDaiDienUrl", spAnhMacDinh);
            item.put("danhSachMau", dsMau);
            item.put("danhSachSize", dsSize);
            item.put("soBienThe", sp.getSoBienThe());
            item.put("bienThes", dsBienTheMap);
            result.add(item);
        }
        return result;
    }

    private String chuanHoaTimKiem(String input) {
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
     * Sinh mã Combo tự động chuẩn hóa: COMBO-{SO_MON}M-{GIA}K hoặc ngẫu nhiên.
     */
    public String sinhMaComboTuDong(Integer soMon, BigDecimal gia) {
        return sinhMaComboTuDong(soMon, gia, null);
    }

    /**
     * Như trên, nhưng bỏ qua mã đang hiển thị trên form (maHienTai) để mỗi lần bấm "Sinh mã" luôn ra mã khác.
     */
    public String sinhMaComboTuDong(Integer soMon, BigDecimal gia, String maHienTai) {
        String boQua = maHienTai != null ? maHienTai.trim() : "";
        String prefix = "COMBO-";
        if (soMon != null && soMon > 0) {
            prefix += soMon + "M-";
        }
        if (gia != null && gia.compareTo(BigDecimal.ZERO) > 0) {
            long giaK = gia.longValue() / 1000;
            prefix += giaK + "K";
        } else {
            prefix += UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        }

        // Đảm bảo không trùng
        String candidate = prefix;
        int counter = 1;
        // Mã đang hiển thị cùng tiền tố (vd. ...-299K-3): sinh tiếp từ số sau nó để mỗi lần bấm đi tới
        // mã mới, không quay vòng giữa 2 mã còn trống.
        if (!boQua.isEmpty() && boQua.regionMatches(true, 0, prefix, 0, prefix.length())) {
            String duoi = boQua.substring(prefix.length());
            if (duoi.isEmpty()) {
                candidate = prefix + "-" + counter++;
            } else if (duoi.matches("-\\d{1,6}")) {
                counter = Integer.parseInt(duoi.substring(1)) + 1;
                candidate = prefix + "-" + counter++;
            }
        }
        while (candidate.equalsIgnoreCase(boQua) || goiComboRepository.existsByMaComboIgnoreCase(candidate)) {
            candidate = prefix + "-" + counter++;
        }
        return candidate;
    }

    /**
     * Tiện ích sinh đường dẫn slug từ tên gói combo.
     */
    public String sinhSlugTuTen(String tenCombo) {
        if (tenCombo == null || tenCombo.isBlank()) {
            return "combo-" + System.currentTimeMillis();
        }
        String normalized = Normalizer.normalize(tenCombo, Normalizer.Form.NFD);
        String withoutDiacritics = Pattern.compile("\\p{InCombiningDiacriticalMarks}+").matcher(normalized).replaceAll("");
        String slug = withoutDiacritics.toLowerCase(Locale.ROOT)
                .replace("đ", "d")
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

        if (slug.isBlank()) {
            slug = "combo-" + System.currentTimeMillis();
        }

        // Đảm bảo không trùng
        String candidate = slug;
        int counter = 1;
        while (goiComboRepository.existsByDuongDanSlugIgnoreCase(candidate)) {
            candidate = slug + "-" + counter++;
        }
        return candidate;
    }

    /**
     * Kiểm tra mã combo đã tồn tại hay chưa.
     */
    @Transactional(readOnly = true)
    public boolean kiemTraMaComboTonTai(String maCombo, Long excludeId) {
        if (maCombo == null || maCombo.isBlank()) {
            return false;
        }
        if (excludeId != null) {
            return goiComboRepository.existsByMaComboIgnoreCaseAndIdNot(maCombo.trim(), excludeId);
        }
        return goiComboRepository.existsByMaComboIgnoreCase(maCombo.trim());
    }

    // =========================================================================
    // PRIVATE HELPER METHODS
    // =========================================================================

    private void chuanHoaDuLieu(TaoGoiComboRequest req) {
        if (req.getMaCombo() != null) {
            req.setMaCombo(req.getMaCombo().trim().toUpperCase());
        }
        if (req.getTenCombo() != null) {
            req.setTenCombo(req.getTenCombo().trim());
        }
        if (req.getDuongDanSlug() != null && !req.getDuongDanSlug().isBlank()) {
            req.setDuongDanSlug(req.getDuongDanSlug().trim().toLowerCase(Locale.ROOT));
        } else if (req.getTenCombo() != null) {
            req.setDuongDanSlug(sinhSlugTuTen(req.getTenCombo()));
        }
    }

    private void validateNghiepVu(TaoGoiComboRequest req, Long excludeId) {
        // 1. Kiểm tra mã combo trùng lặp
        if (excludeId == null) {
            if (goiComboRepository.existsByMaComboIgnoreCase(req.getMaCombo())) {
                throw new IllegalArgumentException("Mã gói combo [" + req.getMaCombo() + "] đã tồn tại trên hệ thống! Vui lòng chọn mã khác.");
            }
        } else {
            if (goiComboRepository.existsByMaComboIgnoreCaseAndIdNot(req.getMaCombo(), excludeId)) {
                throw new IllegalArgumentException("Mã gói combo [" + req.getMaCombo() + "] đã được sử dụng bởi gói combo khác!");
            }
        }

        // 2. Kiểm tra slug format & trùng lặp
        if (!SLUG_PATTERN.matcher(req.getDuongDanSlug()).matches()) {
            throw new IllegalArgumentException("Đường dẫn slug [" + req.getDuongDanSlug() + "] không đúng định dạng. Chỉ gồm chữ thường không dấu, số và dấu gạch ngang.");
        }

        if (excludeId == null) {
            if (goiComboRepository.existsByDuongDanSlugIgnoreCase(req.getDuongDanSlug())) {
                throw new IllegalArgumentException("Đường dẫn slug [" + req.getDuongDanSlug() + "] đã tồn tại! Vui lòng đặt slug khác.");
            }
        } else {
            if (goiComboRepository.existsByDuongDanSlugIgnoreCaseAndIdNot(req.getDuongDanSlug(), excludeId)) {
                throw new IllegalArgumentException("Đường dẫn slug [" + req.getDuongDanSlug() + "] đã được sử dụng bởi gói combo khác!");
            }
        }

        // 3. Kiểm tra số món quy định
        if (req.getSoMonQuyDinh() == null || req.getSoMonQuyDinh() < 2) {
            throw new IllegalArgumentException("Số món quy định trong gói combo phải từ 2 món trở lên (Ví dụ: Tự chọn 3 áo)!");
        }

        // 4. Kiểm tra giá gói combo
        if (req.getGiaCombo() == null || req.getGiaCombo().compareTo(new BigDecimal("1000")) < 0) {
            throw new IllegalArgumentException("Giá gói combo kích cầu phải từ 1.000 VNĐ trở lên!");
        }

        // 5. Tiêu chí 2: Kiểm tra danh sách sản phẩm được map (san_pham_trong_combo)
        if (req.getDanhSachSanPhamIds() == null || req.getDanhSachSanPhamIds().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 sản phẩm áp dụng cho gói combo này!");
        }

        // Loại bỏ ID trùng lặp
        Set<Long> uniqueIds = new LinkedHashSet<>(req.getDanhSachSanPhamIds());
        req.setDanhSachSanPhamIds(new ArrayList<>(uniqueIds));

        // Kiểm tra xem số sản phẩm chọn có đủ để khách hàng tự chọn đủ số món không
        if (req.getDanhSachSanPhamIds().size() < req.getSoMonQuyDinh()) {
            throw new IllegalArgumentException("Gói Combo yêu cầu " + req.getSoMonQuyDinh()
                    + " món quy định, danh sách sản phẩm áp dụng phải có ít nhất " + req.getSoMonQuyDinh()
                    + " sản phẩm để khách hàng lựa chọn (Hiện bạn mới chọn " + req.getDanhSachSanPhamIds().size() + " sản phẩm)!");
        }

        // Kiểm tra sự tồn tại và trạng thái đang mở bán của từng sản phẩm
        for (Long spId : req.getDanhSachSanPhamIds()) {
            SanPham sp = sanPhamRepository.findById(spId)
                    .orElseThrow(() -> new IllegalArgumentException("Sản phẩm có ID [" + spId + "] không tồn tại trên hệ thống!"));
            if (!Boolean.TRUE.equals(sp.getKichHoat())) {
                throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] đang tạm ẩn/ngừng kinh doanh, không thể đưa vào gói Combo!");
            }
        }
    }

    private void luuDanhSachSanPhamTrongCombo(Long comboId, List<Long> sanPhamIds) {
        if (sanPhamIds == null || sanPhamIds.isEmpty()) return;

        for (Long spId : sanPhamIds) {
            SanPhamTrongCombo map = SanPhamTrongCombo.builder()
                    .maComboId(comboId)
                    .maSanPhamId(spId)
                    .build();
            sanPhamTrongComboRepository.save(map);
        }
        sanPhamTrongComboRepository.flush();
    }

    /**
     * Giữ lại trong combo các sản phẩm khách còn mua được (đang bán, còn biến thể đang bán có hàng).
     * Trả về true nếu số sản phẩm còn lại vẫn đủ số món quy định của combo.
     */
    public boolean locSanPhamConBanDuoc(GoiCombo combo) {
        if (combo == null || combo.getDanhSachSanPham() == null) return false;
        List<SanPham> conBan = combo.getDanhSachSanPham().stream()
                .filter(sp -> sp != null && Boolean.TRUE.equals(sp.getKichHoat())
                        && sp.getDanhSachBienThe() != null
                        && sp.getDanhSachBienThe().stream().anyMatch(bt -> Boolean.TRUE.equals(bt.getKichHoat())
                                && bt.getSoLuong() != null && bt.getSoLuong() > 0))
                .toList();
        combo.setDanhSachSanPham(new ArrayList<>(conBan));
        int soMon = combo.getSoMonQuyDinh() != null ? combo.getSoMonQuyDinh() : 1;
        return conBan.size() >= soMon;
    }

    /** Combo đang bán cho khách: chỉ lấy combo kích hoạt và còn đủ sản phẩm bán được. */
    @Transactional(readOnly = true)
    public List<GoiCombo> layComboDangBanChoKhach(int toiDa) {
        List<GoiCombo> kq = new ArrayList<>();
        for (GoiCombo cb : layDanhSachGoiCombo(null, true, org.springframework.data.domain.PageRequest.of(0, 50)).getContent()) {
            if (locSanPhamConBanDuoc(cb)) {
                kq.add(cb);
                if (kq.size() >= toiDa) break;
            }
        }
        return kq;
    }

    /** Chi tiết combo cho khách chọn món: bỏ sản phẩm ngừng bán / hết hàng. */
    @Transactional(readOnly = true)
    public GoiCombo layComboChoKhach(Long id) {
        GoiCombo combo = layTheoId(id);
        if (!Boolean.TRUE.equals(combo.getKichHoat())) {
            throw new IllegalArgumentException("Gói combo này hiện không còn áp dụng.");
        }
        if (!locSanPhamConBanDuoc(combo)) {
            throw new IllegalArgumentException("Gói combo này tạm hết sản phẩm để chọn đủ " + combo.getSoMonQuyDinh() + " món.");
        }
        return combo;
    }

    private void lamGiauThongTinCombo(GoiCombo combo) {
        if (combo == null || combo.getId() == null) return;

        List<Long> dsMaSp = sanPhamTrongComboRepository.layDanhSachMaSanPhamIdTheoComboId(combo.getId());
        List<SanPham> dsSp = sanPhamTrongComboRepository.layDanhSachSanPhamTheoComboId(combo.getId());
        sanPhamService.lamGiauThongTinHienThi(dsSp);

        combo.setDanhSachMaSanPham(dsMaSp);
        combo.setDanhSachSanPham(dsSp);
        combo.setSoLuongSanPhamApDung(dsMaSp.size());
    }
}
