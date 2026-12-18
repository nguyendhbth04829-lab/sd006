package vn.fpoly.simplain.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.HinhAnh;
import vn.fpoly.simplain.entity.KichThuoc;
import vn.fpoly.simplain.entity.MauSac;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.entity.VideoSanPham;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.BoSuuTapRepository;
import vn.fpoly.simplain.repository.ChatLieuRepository;
import vn.fpoly.simplain.repository.ChiTietPhieuNhapHangRepository;
import vn.fpoly.simplain.repository.FormDangRepository;
import vn.fpoly.simplain.repository.HinhAnhRepository;
import vn.fpoly.simplain.repository.KichThuocRepository;
import vn.fpoly.simplain.repository.MauSacRepository;
import vn.fpoly.simplain.repository.VideoSanPhamRepository;
import vn.fpoly.simplain.service.BienTheSanPhamService;
import vn.fpoly.simplain.service.DanhMucService;
import vn.fpoly.simplain.service.SanPhamService;
import vn.fpoly.simplain.service.ThemSanPhamService;
import vn.fpoly.simplain.service.VideoSanPhamService;

/**
 * Controller MVC Quản lý thông tin chung Sản phẩm trên giao diện Web (US08).
 *
 * <p>Đáp ứng tiêu chí US08:
 * 1. Tạo san_pham gắn với danh mục (ma_danh_muc_id) và bộ sưu tập tùy chọn (ma_bo_suu_tap_id).
 * 2. Nhập chất liệu, form dáng, mô tả chi tiết, hướng dẫn chọn size và giá bán cơ bản.
 */
@Controller
@RequestMapping("/admin/san-pham")
public class SanPhamController {

    private static final Logger log = LoggerFactory.getLogger(SanPhamController.class);

    private final SanPhamService sanPhamService;
    private final DanhMucService danhMucService;
    private final BoSuuTapRepository boSuuTapRepository;
    private final ChatLieuRepository chatLieuRepository;
    private final FormDangRepository formDangRepository;
    private final BienTheSanPhamService bienTheSanPhamService;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final VideoSanPhamService videoSanPhamService;
    private final VideoSanPhamRepository videoSanPhamRepository;
    private ThemSanPhamService themSanPhamService;

    @Autowired(required = false)
    public void setThemSanPhamService(ThemSanPhamService themSanPhamService) {
        this.themSanPhamService = themSanPhamService;
    }

    @Autowired(required = false)
    private ChiTietPhieuNhapHangRepository chiTietPhieuNhapHangRepository;
    private final PhanQuyenAdminInterceptor phanQuyenAdminInterceptor;

    @Autowired
    public SanPhamController(SanPhamService sanPhamService,
                             DanhMucService danhMucService,
                             BoSuuTapRepository boSuuTapRepository,
                             ChatLieuRepository chatLieuRepository,
                             FormDangRepository formDangRepository,
                             BienTheSanPhamService bienTheSanPhamService,
                             BienTheSanPhamRepository bienTheSanPhamRepository,
                             MauSacRepository mauSacRepository,
                             KichThuocRepository kichThuocRepository,
                             HinhAnhRepository hinhAnhRepository,
                             VideoSanPhamService videoSanPhamService,
                             VideoSanPhamRepository videoSanPhamRepository,
                             PhanQuyenAdminInterceptor phanQuyenAdminInterceptor) {
        this.sanPhamService = sanPhamService;
        this.danhMucService = danhMucService;
        this.boSuuTapRepository = boSuuTapRepository;
        this.chatLieuRepository = chatLieuRepository;
        this.formDangRepository = formDangRepository;
        this.bienTheSanPhamService = bienTheSanPhamService;
        this.bienTheSanPhamRepository = bienTheSanPhamRepository;
        this.mauSacRepository = mauSacRepository;
        this.kichThuocRepository = kichThuocRepository;
        this.hinhAnhRepository = hinhAnhRepository;
        this.videoSanPhamService = videoSanPhamService;
        this.videoSanPhamRepository = videoSanPhamRepository;
        this.phanQuyenAdminInterceptor = phanQuyenAdminInterceptor;
    }

    @GetMapping({"", "/"})
    public String chuyenHuongMacDinh() {
        return "redirect:/admin/san-pham/hien-thi";
    }

    /**
     * Danh sách sản phẩm (quản trị): tab trạng thái có số đếm, lọc danh mục theo cả danh mục con,
     * sắp xếp, 20 sản phẩm/trang. Trang lọc không tải lại nhờ /js/loc-khong-tai-lai.js (vùng main[data-vung-loc]).
     */
    @GetMapping("/hien-thi")
    public String hienThi(Model model,
                          @RequestParam(defaultValue = "0") Integer page,
                          @RequestParam(defaultValue = "20") Integer size,
                          @RequestParam(required = false) String tuKhoa,
                          @RequestParam(required = false) Long maDanhMucId,
                          @RequestParam(required = false) Long maBoSuuTapId,
                          @RequestParam(required = false) Long maChatLieuId,
                          @RequestParam(required = false) String formDang,
                          @RequestParam(required = false) java.math.BigDecimal giaTu,
                          @RequestParam(required = false) java.math.BigDecimal giaDen,
                          @RequestParam(required = false) Boolean kichHoat,
                          @RequestParam(required = false) String tab,
                          @RequestParam(required = false) String sapXep,
                          HttpServletRequest request) {
        return hienThiDanhSach(model, page, size, tuKhoa, maDanhMucId, maBoSuuTapId, maChatLieuId, formDang, giaTu, giaDen,
                kichHoat, tab, sapXep, request);
    }

    private static final List<String> CAC_TAB = List.of("tat-ca", "dang-ban", "ngung-ban", "sap-het", "het-hang");

    private String hienThiDanhSach(Model model, Integer page, Integer size, String tuKhoa, Long maDanhMucId, Long maBoSuuTapId,
                           Long maChatLieuId, String formDang, java.math.BigDecimal giaTu, java.math.BigDecimal giaDen,
                           Boolean kichHoat, String tab, String sapXep, HttpServletRequest request) {
        if (page == null || page < 0) {
            page = 0;
        }
        if (size == null || !(size == 20 || size == 50 || size == 100)) {
            size = 20;
        }
        if (tab == null || !CAC_TAB.contains(tab)) {
            tab = kichHoat == null ? "tat-ca" : (kichHoat ? "dang-ban" : "ngung-ban");
        }
        Sort sort = switch (sapXep == null ? "" : sapXep) {
            case "cu-nhat" -> Sort.by("id").ascending();
            case "ten-az" -> Sort.by("tenSanPham").ascending().and(Sort.by("id").descending());
            case "gia-tang" -> Sort.by("giaCoBan").ascending().and(Sort.by("id").descending());
            case "gia-giam" -> Sort.by("giaCoBan").descending().and(Sort.by("id").descending());
            default -> Sort.by("id").descending();
        };
        if (sapXep == null || !List.of("cu-nhat", "ten-az", "gia-tang", "gia-giam").contains(sapXep)) {
            sapXep = "moi-nhat";
        }

        List<Long> dsDanhMucId = maDanhMucId != null ? danhMucService.layTatCaIdDanhMucVaConChau(maDanhMucId) : null;
        final String tuKhoaLoc = tuKhoa;
        final String formDangLoc = formDang;

        // Đếm cho từng tab theo cùng bộ lọc (trừ chính tab)
        java.util.function.BiFunction<Boolean, String, Long> dem = (kh, kho) -> sanPhamService.timKiemQuanTri(
                tuKhoaLoc, dsDanhMucId, maBoSuuTapId, formDangLoc, maChatLieuId, giaTu, giaDen, kh, kho,
                PageRequest.of(0, 1), false).getTotalElements();
        Map<String, Long> soLuongTab = new java.util.LinkedHashMap<>();
        soLuongTab.put("tat-ca", dem.apply(null, null));
        soLuongTab.put("dang-ban", dem.apply(true, null));
        soLuongTab.put("ngung-ban", dem.apply(false, null));
        soLuongTab.put("sap-het", dem.apply(true, "sap-het"));
        soLuongTab.put("het-hang", dem.apply(true, "het-hang"));

        Boolean kichHoatTab = switch (tab) {
            case "dang-ban", "sap-het", "het-hang" -> Boolean.TRUE;
            case "ngung-ban" -> Boolean.FALSE;
            default -> null;
        };
        String khoTab = ("sap-het".equals(tab) || "het-hang".equals(tab)) ? tab : null;
        Page<SanPham> sanPhamPage = sanPhamService.timKiemQuanTri(tuKhoa, dsDanhMucId, maBoSuuTapId, formDang,
                maChatLieuId, giaTu, giaDen, kichHoatTab, khoTab, PageRequest.of(page, size, sort), true);
        if (page > 0 && sanPhamPage.getContent().isEmpty() && sanPhamPage.getTotalPages() > 0) {
            page = sanPhamPage.getTotalPages() - 1;
            sanPhamPage = sanPhamService.timKiemQuanTri(tuKhoa, dsDanhMucId, maBoSuuTapId, formDang,
                    maChatLieuId, giaTu, giaDen, kichHoatTab, khoTab, PageRequest.of(page, size, sort), true);
        }

        // Số biến thể đang bán sắp hết của từng sản phẩm; size xếp theo thứ tự tạo
        Map<Long, Long> soSapHet = new HashMap<>();
        for (SanPham sp : sanPhamPage.getContent()) {
            soSapHet.put(sp.getId(), sp.getDanhSachBienThe().stream()
                    .filter(bt -> bt.getSoLuong() != null && bt.getSoLuong() <= SanPhamService.NGUONG_SAP_HET)
                    .count());
            sp.getDanhSachKichThuoc().sort(java.util.Comparator.comparing(KichThuoc::getId,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
        }

        List<DanhMuc> tatCaDanhMuc = danhMucService.layTatCa();
        Map<Long, String> tenDanhMuc = new HashMap<>();
        tatCaDanhMuc.forEach(dm -> tenDanhMuc.put(dm.getId(), dm.getTenDanhMuc()));
        var listBoSuuTap = boSuuTapRepository.findAll(Sort.by("tenBoSuuTap").ascending());
        var listChatLieu = chatLieuRepository.findByKichHoatTrue(Sort.by("tenChatLieu").ascending());
        var listFormDang = formDangRepository.findByKichHoatTrue(Sort.by("tenFormDang").ascending());

        // Chip bộ lọc đang áp dụng: [tên tham số, nhãn]
        List<String[]> chipLoc = new ArrayList<>();
        if (maDanhMucId != null) {
            chipLoc.add(new String[]{"maDanhMucId", "Danh mục: " + tenDanhMuc.getOrDefault(maDanhMucId, "#" + maDanhMucId)});
        }
        if (maBoSuuTapId != null) {
            chipLoc.add(new String[]{"maBoSuuTapId", "BST: " + listBoSuuTap.stream().filter(b -> maBoSuuTapId.equals(b.getId()))
                    .map(b -> b.getTenBoSuuTap()).findFirst().orElse("#" + maBoSuuTapId)});
        }
        if (maChatLieuId != null) {
            chipLoc.add(new String[]{"maChatLieuId", "Chất liệu: " + listChatLieu.stream().filter(c -> maChatLieuId.equals(c.getId()))
                    .map(c -> c.getTenChatLieu()).findFirst().orElse("#" + maChatLieuId)});
        }
        if (formDang != null && !formDang.isBlank()) {
            chipLoc.add(new String[]{"formDang", "Form: " + formDang});
        }
        if (giaTu != null || giaDen != null) {
            java.text.NumberFormat nf = java.text.NumberFormat.getIntegerInstance(new java.util.Locale("vi", "VN"));
            String nhan = giaTu != null && giaDen != null ? nf.format(giaTu) + " – " + nf.format(giaDen) + " đ"
                    : giaTu != null ? "Từ " + nf.format(giaTu) + " đ" : "Đến " + nf.format(giaDen) + " đ";
            chipLoc.add(new String[]{"gia", "Giá: " + nhan});
        }

        model.addAttribute("listSanPham", sanPhamPage.getContent());
        model.addAttribute("pageData", sanPhamPage);
        model.addAttribute("soSapHet", soSapHet);
        model.addAttribute("nhomDanhMuc", nhomDanhMucDangBat(tatCaDanhMuc));
        model.addAttribute("listDanhMuc", tatCaDanhMuc);
        model.addAttribute("listBoSuuTap", listBoSuuTap);
        model.addAttribute("listChatLieu", listChatLieu);
        model.addAttribute("listFormDang", listFormDang);
        model.addAttribute("soLuongTab", soLuongTab);
        model.addAttribute("chipLoc", chipLoc);
        if (!model.containsAttribute("sanPham")) {
            model.addAttribute("sanPham", new SanPham());
        }
        model.addAttribute("tongSanPham", soLuongTab.get("tat-ca"));
        model.addAttribute("sanPhamDangBan", soLuongTab.get("dang-ban"));
        model.addAttribute("sanPhamNoiBat", sanPhamService.demSanPhamNoiBat());

        model.addAttribute("page", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("totalPages", sanPhamPage.getTotalPages());
        model.addAttribute("totalElements", sanPhamPage.getTotalElements());
        model.addAttribute("tuKhoa", tuKhoa != null ? tuKhoa : "");
        model.addAttribute("maDanhMucLoc", maDanhMucId);
        model.addAttribute("maBoSuuTapLoc", maBoSuuTapId);
        model.addAttribute("maChatLieuLoc", maChatLieuId);
        model.addAttribute("formDangLoc", formDang != null ? formDang : "");
        model.addAttribute("giaTuLoc", giaTu);
        model.addAttribute("giaDenLoc", giaDen);
        model.addAttribute("tabLoc", tab);
        model.addAttribute("sapXepLoc", sapXep);
        model.addAttribute("nguongSapHet", SanPhamService.NGUONG_SAP_HET);
        model.addAttribute("coQuyenXemGiaVon", phanQuyenAdminInterceptor.coQuyenXemGiaVon(request));
        model.addAttribute("coQuyenDieuChinhGiaVon", phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request));

        return "admin/san-pham/hien-thi";
    }

    private void dongBoGiaCoBan(Long sanPhamId) {
        sanPhamService.dongBoGiaCoBanTheoBienThe(sanPhamId);
    }

    /** Danh mục đang bật, nhóm theo danh mục gốc: [{goc, con}]. */
    private List<Map<String, Object>> nhomDanhMucDangBat(List<DanhMuc> tatCa) {
        List<DanhMuc> danhMucDangBat = tatCa.stream()
                .filter(dm -> !Boolean.FALSE.equals(dm.getKichHoat()))
                .toList();
        List<Map<String, Object>> nhomDanhMuc = new ArrayList<>();
        for (DanhMuc goc : danhMucDangBat) {
            if (goc.getMaDanhMucCha() != null) {
                continue;
            }
            List<DanhMuc> con = danhMucDangBat.stream()
                    .filter(dm -> goc.getId().equals(dm.getMaDanhMucCha()))
                    .toList();
            Map<String, Object> nhom = new HashMap<>();
            nhom.put("goc", goc);
            nhom.put("con", con);
            nhomDanhMuc.add(nhom);
        }
        return nhomDanhMuc;
    }

    /**
     * Trang con thêm sản phẩm (thay popup cũ): thông tin, ảnh, phân loại và biến thể trên cùng một trang.
     */
    @GetMapping("/them")
    public String trangThemSanPham(Model model) {
        List<Map<String, Object>> nhomDanhMuc = nhomDanhMucDangBat(danhMucService.layTatCa());
        model.addAttribute("nhomDanhMuc", nhomDanhMuc);
        model.addAttribute("listBoSuuTap", boSuuTapRepository.findAll(Sort.by("tenBoSuuTap").ascending()).stream()
                .filter(b -> !Boolean.FALSE.equals(b.getKichHoat())).toList());
        model.addAttribute("listChatLieu", chatLieuRepository.findByKichHoatTrue(Sort.by("tenChatLieu").ascending()));
        model.addAttribute("listFormDang", formDangRepository.findByKichHoatTrue(Sort.by("tenFormDang").ascending()));
        model.addAttribute("listMauSac", mauSacRepository.findAll(Sort.by("tenMau").ascending()).stream()
                .filter(m -> !Boolean.FALSE.equals(m.getKichHoat())).toList());
        model.addAttribute("listKichThuoc", kichThuocRepository.findAll(Sort.by("id").ascending()).stream()
                .filter(k -> !Boolean.FALSE.equals(k.getKichHoat())).toList());
        model.addAttribute("maGoiY", themSanPhamService.goiYMaSanPham());
        return "admin/san-pham/them";
    }

    /**
     * Lưu sản phẩm từ trang con: sản phẩm, ảnh chính, ảnh phụ, ảnh theo màu và các biến thể trong một giao dịch.
     * Trả JSON để trang giữ nguyên dữ liệu đã nhập (kể cả ảnh) khi có lỗi.
     */
    @PostMapping(value = "/them", produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> luuTrangThemSanPham(
            @RequestParam String tenSanPham,
            @RequestParam(required = false) String maSanPham,
            @RequestParam String moTaChiTiet,
            @RequestParam(required = false) String huongDanChonSize,
            @RequestParam(required = false) Long maDanhMucId,
            @RequestParam(required = false) Long maBoSuuTapId,
            @RequestParam(required = false) Long maChatLieuId,
            @RequestParam(required = false) Long maFormDangId,
            @RequestParam(required = false) String gioiTinh,
            @RequestParam(defaultValue = "false") boolean kichHoat,
            @RequestParam(defaultValue = "false") boolean noiBat,
            @RequestParam(value = "btMau", required = false) List<Long> btMau,
            @RequestParam(value = "btSize", required = false) List<Long> btSize,
            @RequestParam(value = "btSku", required = false) List<String> btSku,
            @RequestParam(value = "btGia", required = false) List<String> btGia,
            @RequestParam(value = "anhChinh", required = false) MultipartFile anhChinh,
            @RequestParam(value = "anhPhu", required = false) MultipartFile[] anhPhu,
            org.springframework.web.multipart.MultipartHttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response) {
        Map<String, Object> ketQua = new HashMap<>();
        try {
            SanPham sp = new SanPham();
            sp.setTenSanPham(tenSanPham);
            sp.setMaSanPham(maSanPham);
            sp.setMoTaChiTiet(moTaChiTiet);
            sp.setHuongDanChonSize(huongDanChonSize);
            sp.setMaDanhMucId(maDanhMucId);
            sp.setMaBoSuuTapId(maBoSuuTapId);
            sp.setMaChatLieuId(maChatLieuId);
            sp.setMaFormDangId(maFormDangId);
            sp.setGioiTinh(SanPham.chuanHoaGioiTinh(gioiTinh));
            sp.setKichHoat(kichHoat);
            sp.setNoiBat(false);

            List<ThemSanPhamService.DongBienThe> dong = new ArrayList<>();
            int n = btMau == null ? 0 : btMau.size();
            if (btSize == null || btSize.size() != n || btGia == null || btGia.size() != n) {
                throw new IllegalArgumentException("Dữ liệu biến thể không hợp lệ, vui lòng tải lại trang!");
            }
            for (int i = 0; i < n; i++) {
                String giaChu = btGia.get(i) == null ? "" : btGia.get(i).replaceAll("[^0-9]", "");
                java.math.BigDecimal gia = giaChu.isEmpty() ? null : new java.math.BigDecimal(giaChu);
                String sku = btSku != null && i < btSku.size() ? btSku.get(i) : null;
                dong.add(new ThemSanPhamService.DongBienThe(btMau.get(i), btSize.get(i), sku, gia));
            }

            Map<Long, MultipartFile> anhTheoMau = new HashMap<>();
            for (Map.Entry<String, MultipartFile> e : request.getFileMap().entrySet()) {
                if (e.getKey().startsWith("anhMau_")) {
                    try {
                        anhTheoMau.put(Long.parseLong(e.getKey().substring(7)), e.getValue());
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            SanPham saved = themSanPhamService.taoSanPham(sp, dong, anhChinh, anhPhu, anhTheoMau);

            var flash = org.springframework.web.servlet.support.RequestContextUtils.getOutputFlashMap(request);
            flash.put("thongBaoThanhCong", "Đã thêm sản phẩm " + saved.getMaSanPham() + " - " + saved.getTenSanPham()
                    + " với " + n + " biến thể.");
            org.springframework.web.servlet.support.RequestContextUtils
                    .saveOutputFlashMap("/admin/san-pham/hien-thi", request, response);

            ketQua.put("success", true);
            ketQua.put("redirect", "/admin/san-pham/hien-thi");
            return ResponseEntity.ok(ketQua);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ketQua.put("success", false);
            ketQua.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(ketQua);
        }
    }

    /**
     * Xử lý thêm mới sản phẩm gắn với danh mục, chất liệu, form dáng, mô tả chi tiết (US08)
     * và hỗ trợ tải lên riêng biệt Ảnh đại diện chính (Cover Image) và Album ảnh phụ chi tiết.
     */
    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("sanPham") SanPham sanPham,
                      BindingResult result,
                      @RequestParam(value = "fileAnhDaiDien", required = false) MultipartFile fileAnhDaiDien,
                      @RequestParam(value = "urlAnhDaiDien", required = false) String urlAnhDaiDien,
                      @RequestParam(value = "filesAnhPhu", required = false) MultipartFile[] filesAnhPhu,
                      @RequestParam(value = "urlsAnhPhu", required = false) String urlsAnhPhu,
                      @RequestParam(value = "filesAnh", required = false) MultipartFile[] filesAnh,
                      @RequestParam(value = "duongDanAnhUrl", required = false) String duongDanAnhUrl,
                      @RequestParam(value = "fileVideoQuangCao", required = false) MultipartFile fileVideoQuangCao,
                      @RequestParam(value = "urlVideoQuangCao", required = false) String urlVideoQuangCao,
                      @RequestParam(value = "tieuDeVideoQuangCao", required = false) String tieuDeVideoQuangCao,
                      @RequestParam(value = "moTaVideoQuangCao", required = false) String moTaVideoQuangCao,
                      Model model,
                      RedirectAttributes redirectAttributes,
                      @RequestParam(defaultValue = "0") Integer page,
                      HttpServletRequest request) {
        if (result.hasErrors()) {
            model.addAttribute("thongBaoLoi", "Dữ liệu sản phẩm chưa hợp lệ, vui lòng kiểm tra lại các trường báo đỏ!");
            return hienThiDanhSach(model, page, 20, null, null, null, null, null, null, null, null, null, null, request);
        }

        SanPham saved = null;
        try {
            saved = sanPhamService.them(sanPham);

            boolean coAnhMoiTachBiet = (fileAnhDaiDien != null && !fileAnhDaiDien.isEmpty())
                    || (urlAnhDaiDien != null && !urlAnhDaiDien.isBlank())
                    || (filesAnhPhu != null && filesAnhPhu.length > 0)
                    || (urlsAnhPhu != null && !urlsAnhPhu.isBlank());

            if (coAnhMoiTachBiet) {
                sanPhamService.luuAnhChoSanPhamTachBiet(saved.getId(), fileAnhDaiDien, urlAnhDaiDien, filesAnhPhu, urlsAnhPhu);
            } else if ((filesAnh != null && filesAnh.length > 0) || (duongDanAnhUrl != null && !duongDanAnhUrl.isBlank())) {
                sanPhamService.luuDanhSachHinhAnhSanPham(saved.getId(), filesAnh, duongDanAnhUrl);
            }

            // Lưu Video quảng cáo gắn kèm sản phẩm (nếu có tải file hoặc nhập URL)
            boolean coVideoMoi = (fileVideoQuangCao != null && !fileVideoQuangCao.isEmpty())
                    || (urlVideoQuangCao != null && !urlVideoQuangCao.isBlank());
            if (coVideoMoi) {
                VideoSanPham videoMoi = VideoSanPham.builder()
                        .maSanPhamId(saved.getId())
                        .tieuDe((tieuDeVideoQuangCao != null && !tieuDeVideoQuangCao.isBlank())
                                ? tieuDeVideoQuangCao.trim()
                                : "Video giới thiệu " + saved.getTenSanPham())
                        .videoUrl(urlVideoQuangCao != null ? urlVideoQuangCao.trim() : null)
                        .moTa(moTaVideoQuangCao != null ? moTaVideoQuangCao.trim() : null)
                        .kichHoat(true)
                        .build();
                videoSanPhamService.them(videoMoi, fileVideoQuangCao);
            }

            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Thêm mới sản phẩm [" + saved.getMaSanPham() + " - " + saved.getTenSanPham() + "] thành công!");
            return "redirect:/admin/san-pham/hien-thi";
        } catch (IllegalArgumentException | IllegalStateException e) {
            // Dọn dẹp sản phẩm mới tạo nếu bước lưu ảnh/video thất bại để tránh để lại sản phẩm mồ côi trong DB
            if (saved != null && saved.getId() != null) {
                try {
                    sanPhamService.xoa(saved.getId());
                    sanPham.setId(null);
                } catch (Exception ignored) {
                }
            }
            model.addAttribute("thongBaoLoi", e.getMessage());
            return hienThiDanhSach(model, page, 20, null, null, null, null, null, null, null, null, null, null, request);
        }
    }

    /**
     * Hiển thị màn hình chi tiết và cập nhật thông tin chung sản phẩm kèm bộ sưu tập ảnh sản phẩm.
     */
    @GetMapping("/view")
    public String view(Model model,
                       @RequestParam Long id,
                       RedirectAttributes redirectAttributes,
                       HttpServletRequest request) {
        try {
            SanPham sp = sanPhamService.layTheoId(id);
            List<HinhAnh> tatCaAnh = sanPhamService.layDanhSachHinhAnhSanPham(id);
            HinhAnh anhDaiDien = sanPhamService.layAnhDaiDienSanPham(id);
            List<HinhAnh> dsAnhPhu = sanPhamService.layDanhSachAnhPhuSanPham(id);

            List<BienTheSanPham> dsBienThe = bienTheSanPhamService.layDanhSachTheoSanPhamId(id);
            VideoSanPham videoSanPham = videoSanPhamService.layTheoSanPhamId(id).orElse(null);
            boolean coQuyenXemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
            boolean coQuyenDieuChinhGiaVon = phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request);
            BigDecimal giaVonCaoNhat = null;
            if (coQuyenXemGiaVon) {
                giaVonCaoNhat = dsBienThe.stream()
                        .map(BienTheSanPham::getGiaGoc)
                        .filter(java.util.Objects::nonNull)
                        .max(BigDecimal::compareTo)
                        .orElse(BigDecimal.ZERO);
            }
            model.addAttribute("sanPham", sp);
            model.addAttribute("videoSanPham", videoSanPham);
            model.addAttribute("anhDaiDien", anhDaiDien);
            model.addAttribute("danhSachAnhPhu", dsAnhPhu);
            model.addAttribute("danhSachHinhAnh", tatCaAnh);
            model.addAttribute("listBienThe", dsBienThe);
            napThongTinGiaSkuChoView(model, dsBienThe);
            model.addAttribute("coQuyenXemGiaVon", coQuyenXemGiaVon);
            model.addAttribute("coQuyenDieuChinhGiaVon", coQuyenDieuChinhGiaVon);
            model.addAttribute("giaVonCaoNhat", giaVonCaoNhat);
            model.addAttribute("listMauSac", mauSacRepository.findByKichHoatTrueOrderByTenMauAsc());
            model.addAttribute("listKichThuoc", kichThuocRepository.findByKichHoatTrueOrderByThuTuHienThiAsc());
            List<DanhMuc> tatCaDanhMuc = danhMucService.layTatCa();
            model.addAttribute("listDanhMuc", tatCaDanhMuc);
            model.addAttribute("nhomDanhMuc", nhomDanhMucDangBat(tatCaDanhMuc));
            model.addAttribute("listBoSuuTap", boSuuTapRepository.findAll(Sort.by("tenBoSuuTap").ascending()));
            model.addAttribute("listChatLieu", chatLieuRepository.findByKichHoatTrue(Sort.by("tenChatLieu").ascending()));
            model.addAttribute("listFormDang", formDangRepository.findByKichHoatTrue(Sort.by("tenFormDang").ascending()));
            return "admin/san-pham/view";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            return "redirect:/admin/san-pham/hien-thi";
        }
    }

    /**
     * Xử lý cập nhật thông tin chung sản phẩm (US08).
     */
    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("sanPham") SanPham sanPham,
                         BindingResult result,
                         @RequestParam(value = "apDungGiaChoBienThe", defaultValue = "false") boolean apDungGiaChoBienThe,
                         Model model,
                         RedirectAttributes redirectAttributes,
                         HttpServletRequest request) {
        if (result.hasErrors()) {
            model.addAttribute("thongBaoLoi", "Dữ liệu cập nhật sản phẩm chưa hợp lệ, vui lòng kiểm tra lại!");
            napDuLieuPhuChoView(model, sanPham.getId(), request);
            return "admin/san-pham/view";
        }

        try {
            // Giá cơ bản = giá thấp nhất của các biến thể đang bán (giống trang thêm); chưa có biến thể thì giữ giá đã gửi
            if (sanPham.getId() != null && !apDungGiaChoBienThe) {
                bienTheSanPhamService.layDanhSachTheoSanPhamId(sanPham.getId()).stream()
                        .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getGiaBan() != null)
                        .map(BienTheSanPham::getGiaBan)
                        .min(java.math.BigDecimal::compareTo)
                        .ifPresent(sanPham::setGiaCoBan);
            }
            SanPham updated = sanPhamService.sua(sanPham.getId(), sanPham, apDungGiaChoBienThe);
            String msg = "Cập nhật sản phẩm [" + updated.getMaSanPham() + " - " + updated.getTenSanPham() + "] thành công!";
            if (apDungGiaChoBienThe) {
                msg += " (Đã đồng bộ giá bán cơ bản cho toàn bộ biến thể SKU)";
            }
            if (updated.getSoComboDaDongTuDong() != null && updated.getSoComboDaDongTuDong() > 0) {
                msg += " (Đã tự động đóng " + updated.getSoComboDaDongTuDong() + " gói combo chứa sản phẩm này)";
            }
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", msg);
            return "redirect:/admin/san-pham/hien-thi";
        } catch (IllegalArgumentException e) {
            model.addAttribute("thongBaoLoi", e.getMessage());
            napDuLieuPhuChoView(model, sanPham.getId(), request);
            return "admin/san-pham/view";
        }
    }

    private void napDuLieuPhuChoView(Model model, Long sanPhamId, HttpServletRequest request) {
        List<DanhMuc> tatCaDanhMuc = danhMucService.layTatCa();
        model.addAttribute("listDanhMuc", tatCaDanhMuc);
        model.addAttribute("nhomDanhMuc", nhomDanhMucDangBat(tatCaDanhMuc));
        model.addAttribute("listBoSuuTap", boSuuTapRepository.findAll(Sort.by("tenBoSuuTap").ascending()));
        model.addAttribute("listChatLieu", chatLieuRepository.findByKichHoatTrue(Sort.by("tenChatLieu").ascending()));
        model.addAttribute("listFormDang", formDangRepository.findByKichHoatTrue(Sort.by("tenFormDang").ascending()));
        boolean coQuyenXemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
        boolean coQuyenDieuChinhGiaVon = phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request);
        model.addAttribute("coQuyenXemGiaVon", coQuyenXemGiaVon);
        model.addAttribute("coQuyenDieuChinhGiaVon", coQuyenDieuChinhGiaVon);
        if (sanPhamId != null) {
            List<BienTheSanPham> dsBienThe = bienTheSanPhamService.layDanhSachTheoSanPhamId(sanPhamId);
            BigDecimal giaVonCaoNhat = null;
            if (coQuyenXemGiaVon) {
                giaVonCaoNhat = dsBienThe.stream()
                        .map(BienTheSanPham::getGiaGoc)
                        .filter(java.util.Objects::nonNull)
                        .max(BigDecimal::compareTo)
                        .orElse(BigDecimal.ZERO);
            }
            model.addAttribute("giaVonCaoNhat", giaVonCaoNhat);
            model.addAttribute("videoSanPham", videoSanPhamService.layTheoSanPhamId(sanPhamId).orElse(null));
            model.addAttribute("danhSachHinhAnh", sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId));
            model.addAttribute("anhDaiDien", sanPhamService.layAnhDaiDienSanPham(sanPhamId));
            model.addAttribute("danhSachAnhPhu", sanPhamService.layDanhSachAnhPhuSanPham(sanPhamId));
            model.addAttribute("listBienThe", dsBienThe);
            napThongTinGiaSkuChoView(model, dsBienThe);
            model.addAttribute("listMauSac", mauSacRepository.findByKichHoatTrueOrderByTenMauAsc());
            model.addAttribute("listKichThuoc", kichThuocRepository.findByKichHoatTrueOrderByThuTuHienThiAsc());
        } else {
            napThongTinGiaSkuChoView(model, java.util.Collections.emptyList());
        }
    }

    private BigDecimal toBigDecimalOrNull(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        if (val instanceof Number num) {
            return BigDecimal.valueOf(num.doubleValue());
        }
        return new BigDecimal(val.toString());
    }

    private void napThongTinGiaSkuChoView(Model model, List<BienTheSanPham> dsBienThe) {
        boolean coBienThe = dsBienThe != null && !dsBienThe.isEmpty();
        BigDecimal giaThapNhatSku = null;
        BigDecimal giaCaoNhatSku = null;
        if (coBienThe) {
            List<BigDecimal> dsGiaActive = dsBienThe.stream()
                    .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getGiaBan() != null)
                    .map(BienTheSanPham::getGiaBan)
                    .toList();
            List<BigDecimal> dsGiaNguon = !dsGiaActive.isEmpty()
                    ? dsGiaActive
                    : dsBienThe.stream().map(BienTheSanPham::getGiaBan).filter(java.util.Objects::nonNull).toList();
            giaThapNhatSku = dsGiaNguon.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            giaCaoNhatSku = dsGiaNguon.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        }
        model.addAttribute("coBienThe", coBienThe);
        model.addAttribute("giaThapNhatSku", giaThapNhatSku);
        model.addAttribute("giaCaoNhatSku", giaCaoNhatSku);
    }

    /**
     * Đổi nhanh trạng thái Kinh doanh (Đang mở bán / Ngừng kinh doanh).
     */
    @GetMapping("/doi-trang-thai")
    public String doiTrangThai(@RequestParam Long id,
                               @RequestParam(value = "kichHoat", required = false) Boolean kichHoat,
                               RedirectAttributes redirectAttributes) {
        try {
            SanPham sp = sanPhamService.doiTrangThai(id, kichHoat);
            String trangThaiText = Boolean.TRUE.equals(sp.getKichHoat()) ? "ĐANG MỞ BÁN" : "NGỪNG KINH DOANH";
            String msg = "Đã chuyển trạng thái sản phẩm [" + sp.getTenSanPham() + "] sang: " + trangThaiText;
            if (sp.getSoComboDaDongTuDong() != null && sp.getSoComboDaDongTuDong() > 0) {
                msg += " (Đã tự động đóng " + sp.getSoComboDaDongTuDong() + " gói combo chứa sản phẩm này)";
            }
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", msg);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/hien-thi";
    }

    /**
     * Bật/tắt bán sản phẩm ngay trên danh sách (JSON, không tải lại trang).
     */
    @PostMapping("/api/doi-trang-thai")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiTrangThai(
            @RequestParam Long id,
            @RequestParam(value = "kichHoat", required = false) Boolean kichHoat) {
        Map<String, Object> resp = new HashMap<>();
        try {
            SanPham sp = sanPhamService.doiTrangThai(id, kichHoat);
            String msg = Boolean.TRUE.equals(sp.getKichHoat()) ? "Đã mở bán " + sp.getTenSanPham() : "Đã ngừng bán " + sp.getTenSanPham();
            if (sp.getSoComboDaDongTuDong() != null && sp.getSoComboDaDongTuDong() > 0) {
                msg += " (đóng " + sp.getSoComboDaDongTuDong() + " combo chứa sản phẩm này)";
            }
            resp.put("success", true);
            resp.put("kichHoat", sp.getKichHoat());
            resp.put("message", msg);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Bật/tắt nổi bật ngay trên danh sách (JSON).
     */
    @PostMapping("/api/doi-noi-bat")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiNoiBat(@RequestParam Long id) {
        Map<String, Object> resp = new HashMap<>();
        try {
            SanPham sp = sanPhamService.doiNoiBat(id);
            resp.put("success", true);
            resp.put("noiBat", sp.getNoiBat());
            resp.put("message", Boolean.TRUE.equals(sp.getNoiBat()) ? "Đã đánh dấu nổi bật" : "Đã bỏ nổi bật");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Đổi nhanh trạng thái Sản phẩm nổi bật (Best Seller / Thường).
     */
    @GetMapping("/doi-noi-bat")
    public String doiNoiBat(@RequestParam Long id, RedirectAttributes redirectAttributes) {
        try {
            SanPham sp = sanPhamService.doiNoiBat(id);
            String noiBatText = Boolean.TRUE.equals(sp.getNoiBat()) ? "SẢN PHẨM NỔI BẬT (BEST SELLER)" : "SẢN PHẨM THƯỜNG";
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã cập nhật đánh dấu sản phẩm [" + sp.getTenSanPham() + "] thành: " + noiBatText);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/hien-thi";
    }

    /**
     * Xử lý xóa sản phẩm (Bảo vệ toàn vẹn nếu sản phẩm đang có biến thể, hình ảnh hoặc nằm trong combo).
     */
    @GetMapping("/delete")
    public String delete(@RequestParam Long id, RedirectAttributes redirectAttributes) {
        try {
            sanPhamService.xoa(id);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Xóa sản phẩm thành công!");
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/hien-thi";
    }

    /**
     * Thao tác hàng loạt trên danh sách ID sản phẩm được chọn (Mở bán hoặc Ngừng kinh doanh).
     */
    @PostMapping("/thao-tac-hang-loat")
    public String thaoTacHangLoat(@RequestParam(name = "ids", required = false) List<Long> ids,
                                  @RequestParam(name = "hanhDong", required = false) String hanhDong,
                                  RedirectAttributes redirectAttributes) {
        if (hanhDong == null || hanhDong.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Hành động thao tác hàng loạt không hợp lệ!");
            return "redirect:/admin/san-pham/hien-thi";
        }

        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Vui lòng tích chọn ít nhất một sản phẩm để thao tác hàng loạt!");
            return "redirect:/admin/san-pham/hien-thi";
        }

        boolean batHoatDong = "KICH_HOAT".equalsIgnoreCase(hanhDong);
        int soLuong = 0;
        int tongComboDong = 0;
        for (Long id : ids) {
            try {
                SanPham sp = sanPhamService.layTheoId(id);
                if (sp != null && !Boolean.valueOf(batHoatDong).equals(sp.getKichHoat())) {
                    SanPham updated = sanPhamService.doiTrangThai(id);
                    soLuong++;
                    if (updated.getSoComboDaDongTuDong() != null) {
                        tongComboDong += updated.getSoComboDaDongTuDong();
                    }
                }
            } catch (Exception ignored) {
            }
        }

        String trangThaiMoi = batHoatDong ? "ĐANG MỞ BÁN" : "NGỪNG KINH DOANH";
        String msg = "Đã chuyển trạng thái " + soLuong + " sản phẩm đã chọn sang: " + trangThaiMoi + " thành công!";
        if (tongComboDong > 0) {
            msg += " (Đã tự động đóng " + tongComboDong + " gói combo chứa sản phẩm ngừng kinh doanh)";
        }
        redirectAttributes.addFlashAttribute("thongBaoThanhCong", msg);
        return "redirect:/admin/san-pham/hien-thi";
    }

    // =========================================================================
    // QUẢN LÝ ALBUM HÌNH ẢNH SẢN PHẨM (ẢNH BÌA & ẢNH PHỤ CHUẨN SÀN TMĐT SIMPLAIN)
    // =========================================================================

    /**
     * Upload bổ sung hình ảnh (File hoặc URL) cho sản phẩm từ trang Chi tiết (view.html).
     */
    @PostMapping("/upload-anh")
    public String uploadAnh(@RequestParam Long id,
                            @RequestParam(value = "filesAnh", required = false) MultipartFile[] filesAnh,
                            @RequestParam(value = "duongDanAnhUrl", required = false) String duongDanAnhUrl,
                            RedirectAttributes redirectAttributes) {
        try {
            int soAnh = sanPhamService.luuDanhSachHinhAnhSanPham(id, filesAnh, duongDanAnhUrl);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã tải lên thành công " + soAnh + " hình ảnh cho sản phẩm!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + id;
    }

    /**
     * Cập nhật riêng Ảnh đại diện chính (Cover Image) cho sản phẩm từ trang Chi tiết (view.html).
     */
    @PostMapping("/cap-nhat-anh-dai-dien")
    public String capNhatAnhDaiDien(@RequestParam Long sanPhamId,
                                    @RequestParam(value = "fileAnhDaiDien", required = false) MultipartFile fileAnhDaiDien,
                                    @RequestParam(value = "urlAnhDaiDien", required = false) String urlAnhDaiDien,
                                    RedirectAttributes redirectAttributes) {
        try {
            sanPhamService.capNhatAnhDaiDienSanPham(sanPhamId, fileAnhDaiDien, urlAnhDaiDien);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã cập nhật Ảnh đại diện chính cho sản phẩm thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Tải lên bổ sung các Ảnh phụ chi tiết cho sản phẩm từ trang Chi tiết (view.html).
     */
    @PostMapping("/them-anh-phu")
    public String themAnhPhu(@RequestParam Long sanPhamId,
                             @RequestParam(value = "filesAnhPhu", required = false) MultipartFile[] filesAnhPhu,
                             @RequestParam(value = "urlsAnhPhu", required = false) String urlsAnhPhu,
                             RedirectAttributes redirectAttributes) {
        try {
            int count = sanPhamService.themAnhPhuChoSanPham(sanPhamId, filesAnhPhu, urlsAnhPhu);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã thêm thành công " + count + " ảnh phụ vào Album!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Đặt ảnh được chọn làm Ảnh bìa / Ảnh đại diện chính cho sản phẩm.
     */
    @GetMapping("/chon-anh-dai-dien")
    public String chonAnhDaiDien(@RequestParam Long hinhAnhId,
                                 @RequestParam Long sanPhamId,
                                 RedirectAttributes redirectAttributes) {
        try {
            sanPhamService.datAnhDaiDienSanPham(sanPhamId, hinhAnhId);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã đặt làm Ảnh bìa (Ảnh đại diện chính) sản phẩm thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Xóa một hình ảnh khỏi sản phẩm.
     */
    @GetMapping("/xoa-anh")
    public String xoaAnh(@RequestParam Long hinhAnhId,
                         @RequestParam Long sanPhamId,
                         RedirectAttributes redirectAttributes) {
        try {
            sanPhamService.xoaHinhAnhSanPham(sanPhamId, hinhAnhId);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã xóa hình ảnh khỏi sản phẩm thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Thay đổi vị trí / thứ tự hiển thị của hình ảnh sản phẩm.
     */
    @GetMapping("/doi-thu-tu-anh")
    public String doiThuTuAnh(@RequestParam Long hinhAnhId,
                              @RequestParam Long sanPhamId,
                              @RequestParam String huongDi,
                              RedirectAttributes redirectAttributes) {
        try {
            sanPhamService.doiThuTuHinhAnhSanPham(sanPhamId, hinhAnhId, huongDi);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã cập nhật thứ tự hình ảnh thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    // =========================================================================
    // REST API DÀNH CHO POPUP MODAL QUẢN LÝ ẢNH NHANH TRÊN DANH SÁCH (hien-thi.html)
    // =========================================================================

    /**
     * Lấy danh sách ảnh của sản phẩm qua AJAX (tách riêng ảnh đại diện và ảnh phụ).
     */
    @GetMapping("/api/danh-sach-anh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLayDanhSachAnh(@RequestParam Long sanPhamId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            HinhAnh daiDien = sanPhamService.layAnhDaiDienSanPham(sanPhamId);
            List<HinhAnh> dsPhu = sanPhamService.layDanhSachAnhPhuSanPham(sanPhamId);

            resp.put("success", true);
            resp.put("sanPhamId", sp.getId());
            resp.put("maSanPham", sp.getMaSanPham());
            resp.put("tenSanPham", sp.getTenSanPham());
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            resp.put("anhDaiDien", daiDien);
            resp.put("danhSachAnhPhu", dsPhu);
            resp.put("danhSachHinhAnh", ds);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Cập nhật riêng Ảnh đại diện qua AJAX.
     */
    @PostMapping("/api/cap-nhat-anh-dai-dien")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiCapNhatAnhDaiDien(
            @RequestParam Long sanPhamId,
            @RequestParam(value = "fileAnhDaiDien", required = false) MultipartFile fileAnhDaiDien,
            @RequestParam(value = "urlAnhDaiDien", required = false) String urlAnhDaiDien) {
        Map<String, Object> resp = new HashMap<>();
        try {
            sanPhamService.capNhatAnhDaiDienSanPham(sanPhamId, fileAnhDaiDien, urlAnhDaiDien);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            HinhAnh daiDien = sanPhamService.layAnhDaiDienSanPham(sanPhamId);
            List<HinhAnh> dsPhu = sanPhamService.layDanhSachAnhPhuSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã cập nhật Ảnh đại diện chính thành công!");
            resp.put("anhDaiDien", daiDien);
            resp.put("danhSachAnhPhu", dsPhu);
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Thêm riêng Ảnh phụ qua AJAX.
     */
    @PostMapping("/api/them-anh-phu")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiThemAnhPhu(
            @RequestParam Long sanPhamId,
            @RequestParam(value = "filesAnhPhu", required = false) MultipartFile[] filesAnhPhu,
            @RequestParam(value = "urlsAnhPhu", required = false) String urlsAnhPhu) {
        Map<String, Object> resp = new HashMap<>();
        try {
            int count = sanPhamService.themAnhPhuChoSanPham(sanPhamId, filesAnhPhu, urlsAnhPhu);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            HinhAnh daiDien = sanPhamService.layAnhDaiDienSanPham(sanPhamId);
            List<HinhAnh> dsPhu = sanPhamService.layDanhSachAnhPhuSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã thêm thành công " + count + " ảnh phụ vào Album!");
            resp.put("anhDaiDien", daiDien);
            resp.put("danhSachAnhPhu", dsPhu);
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Upload ảnh mới qua AJAX trong popup modal (hỗ trợ cả chọn làm ảnh đại diện).
     */
    @PostMapping("/api/upload-anh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiUploadAnh(@RequestParam Long sanPhamId,
                                                            @RequestParam(value = "filesAnh", required = false) MultipartFile[] filesAnh,
                                                            @RequestParam(value = "duongDanAnhUrl", required = false) String duongDanAnhUrl,
                                                            @RequestParam(value = "laAnhDaiDien", required = false) Boolean laAnhDaiDien) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (Boolean.TRUE.equals(laAnhDaiDien)) {
                MultipartFile fileDauTien = (filesAnh != null && filesAnh.length > 0) ? filesAnh[0] : null;
                sanPhamService.capNhatAnhDaiDienSanPham(sanPhamId, fileDauTien, duongDanAnhUrl);
            } else {
                sanPhamService.luuDanhSachHinhAnhSanPham(sanPhamId, filesAnh, duongDanAnhUrl);
            }
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            HinhAnh daiDien = sanPhamService.layAnhDaiDienSanPham(sanPhamId);
            List<HinhAnh> dsPhu = sanPhamService.layDanhSachAnhPhuSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã cập nhật hình ảnh thành công!");
            resp.put("anhDaiDien", daiDien);
            resp.put("danhSachAnhPhu", dsPhu);
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Chọn ảnh bìa qua AJAX.
     */
    @PostMapping("/api/chon-anh-dai-dien")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiChonAnhDaiDien(@RequestParam Long sanPhamId,
                                                                 @RequestParam Long hinhAnhId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            sanPhamService.datAnhDaiDienSanPham(sanPhamId, hinhAnhId);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã đặt làm Ảnh bìa chính thành công!");
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Xóa ảnh qua AJAX.
     */
    @PostMapping("/api/xoa-anh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiXoaAnh(@RequestParam Long sanPhamId,
                                                         @RequestParam Long hinhAnhId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            sanPhamService.xoaHinhAnhSanPham(sanPhamId, hinhAnhId);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã xóa hình ảnh thành công!");
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * Đổi vị trí ảnh qua AJAX.
     */
    @PostMapping("/api/doi-thu-tu-anh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiThuTuAnh(@RequestParam Long sanPhamId,
                                                              @RequestParam Long hinhAnhId,
                                                              @RequestParam String huongDi) {
        Map<String, Object> resp = new HashMap<>();
        try {
            sanPhamService.doiThuTuHinhAnhSanPham(sanPhamId, hinhAnhId, huongDi);
            List<HinhAnh> ds = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Đã di chuyển vị trí ảnh thành công!");
            resp.put("danhSachHinhAnh", ds);
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    // =========================================================================
    // API GỘP QUẢN LÝ BIẾN THỂ TRỰC TIẾP TRONG SẢN PHẨM & XEM CHI TIẾT TỒN KHO
    // =========================================================================

    /**
     * API JSON Lấy chi tiết đầy đủ sản phẩm (bao gồm toàn bộ thuộc tính, album ảnh và danh sách biến thể tồn kho).
     */
    @GetMapping("/api/chi-tiet-day-du")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLayChiTietDayDu(@RequestParam Long sanPhamId, HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        try {
            boolean xemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
            boolean suaGiaVon = phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request);

            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            List<HinhAnh> dsAnh = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);
            List<BienTheSanPham> dsBienThe = bienTheSanPhamRepository.findByMaSanPhamId(sanPhamId);

            Long ton = bienTheSanPhamRepository.tinhTongTonKhoTheoSanPham(sanPhamId);
            Long sapHet = bienTheSanPhamRepository.demBienTheSapHetHangTheoSanPham(sanPhamId, 10);

            List<BienTheSanPham> btKichHoat = dsBienThe.stream()
                    .filter(b -> Boolean.TRUE.equals(b.getKichHoat()) && b.getGiaBan() != null)
                    .toList();
            List<BienTheSanPham> nguonGia = btKichHoat.isEmpty()
                    ? dsBienThe.stream().filter(b -> b.getGiaBan() != null).toList()
                    : btKichHoat;
            BigDecimal giaBanThapNhat = nguonGia.stream()
                    .map(BienTheSanPham::getGiaBan)
                    .min(BigDecimal::compareTo)
                    .orElse(sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO);
            BigDecimal giaBanCaoNhat = nguonGia.stream()
                    .map(BienTheSanPham::getGiaBan)
                    .max(BigDecimal::compareTo)
                    .orElse(giaBanThapNhat);

            Map<String, Object> spData = new HashMap<>();
            spData.put("id", sp.getId());
            spData.put("maSanPham", sp.getMaSanPham());
            spData.put("tenSanPham", sp.getTenSanPham());
            spData.put("slug", sp.getDuongDanSlug());
            spData.put("giaBan", sp.getGiaCoBan());
            spData.put("giaBanThapNhat", giaBanThapNhat);
            spData.put("giaBanCaoNhat", giaBanCaoNhat);
            spData.put("kichHoat", sp.getKichHoat());
            spData.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            spData.put("huongDanChonSize", sp.getHuongDanChonSize());
            spData.put("moTaChiTiet", sp.getMoTaChiTiet());

            // Thuộc tính danh mục & phân loại
            DanhMuc dm = null;
            if (sp.getMaDanhMucId() != null) {
                try {
                    dm = danhMucService.layTheoId(sp.getMaDanhMucId());
                } catch (Exception ignored) {}
            }
            String tenDm = dm != null ? dm.getTenDanhMuc() : (sp.getTenDanhMuc() != null ? sp.getTenDanhMuc() : "Chưa phân loại");
            String tenDmCha = "Danh mục gốc";
            if (dm != null && dm.getMaDanhMucCha() != null) {
                try {
                    DanhMuc dmCha = danhMucService.layTheoId(dm.getMaDanhMucCha());
                    if (dmCha != null) {
                        tenDmCha = dmCha.getTenDanhMuc();
                    }
                } catch (Exception ignored) {}
            }

            spData.put("tenDanhMuc", tenDm);
            spData.put("tenDanhMucCha", tenDmCha);
            spData.put("tenBoSuuTap", sp.getTenBoSuuTap() != null ? sp.getTenBoSuuTap() : "Không có");
            spData.put("tenChatLieu", sp.getChatLieu() != null ? sp.getChatLieu() : "Chưa xác định");
            spData.put("tenFormDang", sp.getFormDang() != null ? sp.getFormDang() : "Tiêu chuẩn");

            spData.put("tongTonKho", ton != null ? ton : 0L);
            spData.put("soBienThe", dsBienThe.size());
            spData.put("soBienTheSapHet", sapHet != null ? sapHet : 0L);

            // Dữ liệu biến thể kèm thông tin màu/size
            Map<Long, MauSac> mapMau = mauSacRepository.findAll().stream()
                    .collect(java.util.stream.Collectors.toMap(MauSac::getId, m -> m, (a, b) -> a));
            Map<Long, KichThuoc> mapSize = kichThuocRepository.findAll().stream()
                    .collect(java.util.stream.Collectors.toMap(KichThuoc::getId, k -> k, (a, b) -> a));

            List<Map<String, Object>> listBtDto = dsBienThe.stream().map(bt -> {
                Map<String, Object> mapBt = new HashMap<>();
                mapBt.put("id", bt.getId());
                mapBt.put("maSku", bt.getMaSku());
                mapBt.put("maVachBarcode", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "");
                int tonKho = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                mapBt.put("soLuongTon", tonKho);
                mapBt.put("giaBan", bt.getGiaBan());
                mapBt.put("giaGoc", xemGiaVon ? (bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO) : null);
                mapBt.put("kichHoat", bt.getKichHoat());
                MauSac ms = mapMau.get(bt.getMaMauSacId());
                mapBt.put("tenMauSac", ms != null ? ms.getTenMau() : (bt.getTenMauSac() != null ? bt.getTenMauSac() : ""));
                mapBt.put("maMauHex", ms != null ? ms.getMaMau() : (bt.getMaMauHex() != null ? bt.getMaMauHex() : "#cccccc"));
                mapBt.put("maMauSacId", bt.getMaMauSacId());
                KichThuoc kt = mapSize.get(bt.getMaKichThuocId());
                mapBt.put("tenKichThuoc", kt != null ? kt.getTenKichThuoc() : (bt.getTenKichThuoc() != null ? bt.getTenKichThuoc() : ""));
                mapBt.put("maKichThuocId", bt.getMaKichThuocId());
                mapBt.put("hetHang", tonKho <= 0);
                mapBt.put("sapHetHang", tonKho > 0 && tonKho <= 10);
                mapBt.put("anhDaiDienUrl", bt.getAnhDaiDienUrl() != null ? bt.getAnhDaiDienUrl() : sp.getAnhDaiDienUrl());
                return mapBt;
            }).toList();

            resp.put("success", true);
            resp.put("coQuyenXemGiaVon", xemGiaVon);
            resp.put("coQuyenDieuChinhGiaVon", suaGiaVon);
            resp.put("sanPham", spData);
            resp.put("danhSachHinhAnh", dsAnh);
            resp.put("danhSachBienThe", listBtDto);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi lấy thông tin: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Danh mục Màu sắc và Kích thước phục vụ Modal thêm biến thể trực tiếp.
     */
    @GetMapping("/api/danh-muc-mau-size")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLayDanhMucMauSize() {
        Map<String, Object> resp = new HashMap<>();
        resp.put("listMauSac", mauSacRepository.findByKichHoatTrueOrderByTenMauAsc());
        resp.put("listKichThuoc", kichThuocRepository.findByKichHoatTrueOrderByThuTuHienThiAsc());
        return ResponseEntity.ok(resp);
    }

    /**
     * API JSON Thêm trực tiếp 1 biến thể vào sản phẩm ngay trên màn hình sản phẩm.
     */
    @PostMapping("/api/them-bien-the-truc-tiep")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiThemBienTheTrucTiep(
            @RequestParam Long sanPhamId,
            @RequestParam Long maMauSacId,
            @RequestParam Long maKichThuocId,
            @RequestParam java.math.BigDecimal giaBan,
            @RequestParam(required = false) java.math.BigDecimal giaGoc,
            @RequestParam(required = false, defaultValue = "0") Integer soLuongTon,
            @RequestParam(required = false) String maSku,
            @RequestParam(required = false) String maVachBarcode) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (giaBan == null || giaBan.compareTo(java.math.BigDecimal.ZERO) < 0) {
                resp.put("success", false);
                resp.put("message", "Giá bán biến thể không được nhỏ hơn 0 VNĐ!");
                return ResponseEntity.badRequest().body(resp);
            }
            if (giaGoc != null && giaGoc.compareTo(java.math.BigDecimal.ZERO) < 0) {
                resp.put("success", false);
                resp.put("message", "Giá gốc biến thể không được nhỏ hơn 0 VNĐ!");
                return ResponseEntity.badRequest().body(resp);
            }
            if (soLuongTon != null && soLuongTon < 0) {
                resp.put("success", false);
                resp.put("message", "Số lượng tồn kho không được nhỏ hơn 0!");
                return ResponseEntity.badRequest().body(resp);
            }

            // Kiểm tra trùng lặp màu + size
            boolean daCo = bienTheSanPhamRepository.findByMaSanPhamIdAndMaMauSacIdAndMaKichThuocId(
                    sanPhamId, maMauSacId, maKichThuocId).isPresent();
            if (daCo) {
                String tenMau = mauSacRepository.findById(maMauSacId)
                        .map(vn.fpoly.simplain.entity.MauSac::getTenMau)
                        .orElse("Màu #" + maMauSacId);
                String tenSize = kichThuocRepository.findById(maKichThuocId)
                        .map(kt -> kt.getTenKichThuoc() != null ? kt.getTenKichThuoc() : kt.getMaKichThuoc())
                        .orElse("Size #" + maKichThuocId);
                resp.put("success", false);
                resp.put("message", "Biến thể Màu [" + tenMau + "] - Size [" + tenSize + "] đã tồn tại trên sản phẩm!");
                return ResponseEntity.badRequest().body(resp);
            }

            // Nếu người dùng tự nhập SKU mà đã tồn tại -> báo lỗi rõ ràng; nếu để trống -> tự sinh
            String sku;
            if (maSku != null && !maSku.trim().isEmpty()) {
                sku = maSku.trim().toUpperCase();
                if (bienTheSanPhamRepository.existsByMaSkuIgnoreCase(sku)) {
                    resp.put("success", false);
                    resp.put("message", "Mã SKU [" + sku + "] đã tồn tại trên hệ thống!");
                    return ResponseEntity.badRequest().body(resp);
                }
            } else {
                sku = bienTheSanPhamService.sinhMaSkuTuDong(sanPhamId, maMauSacId, maKichThuocId);
                if (bienTheSanPhamRepository.existsByMaSku(sku)) {
                    sku = sku + "-" + System.currentTimeMillis() % 1000;
                }
            }

            // Sinh mã Barcode nếu chưa có & kiểm tra trùng barcode
            String barcode;
            if (maVachBarcode != null && !maVachBarcode.trim().isEmpty()) {
                barcode = maVachBarcode.trim().toUpperCase();
                if (bienTheSanPhamRepository.existsByMaVachBarcodeIgnoreCase(barcode)) {
                    resp.put("success", false);
                    resp.put("message", "Mã vạch Barcode [" + barcode + "] đã tồn tại trên hệ thống!");
                    return ResponseEntity.badRequest().body(resp);
                }
            } else {
                barcode = bienTheSanPhamService.sinhMaVachBarcodeTuDong(sku);
            }

            BienTheSanPham bt = BienTheSanPham.builder()
                    .maSanPhamId(sanPhamId)
                    .maMauSacId(maMauSacId)
                    .maKichThuocId(maKichThuocId)
                    .maSku(sku)
                    .maVachBarcode(barcode)
                    .giaBan(giaBan)
                    // Biến thể mới luôn khởi tạo tồn kho = 0 và giá vốn = 0 đ; cập nhật qua Phiếu nhập kho
                    .giaGoc(java.math.BigDecimal.ZERO)
                    .soLuong(0)
                    .kichHoat(true)
                    .build();

            BienTheSanPham saved = bienTheSanPhamRepository.save(bt);
            bienTheSanPhamService.dongBoGiaCoBanTuBienThe(sanPhamId);
            resp.put("success", true);
            resp.put("message", "Thêm biến thể [" + saved.getMaSku() + "] thành công!");
            resp.put("bienTheId", saved.getId());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi tạo biến thể: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Cập nhật nhanh biến thể trực tiếp (chỉ cập nhật giá bán, mã vạch).
     * Tồn kho và Giá vốn (AVCO) được bảo vệ, chỉ thay đổi qua Phiếu nhập kho / luồng kho.
     */
    @PostMapping("/api/sua-bien-the-truc-tiep")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiSuaBienTheTrucTiep(
            @RequestParam Long id,
            @RequestParam(required = false) Integer soLuongTon,
            @RequestParam java.math.BigDecimal giaBan,
            @RequestParam(required = false) java.math.BigDecimal giaGoc,
            @RequestParam(required = false) String maVachBarcode,
            HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (giaBan == null || giaBan.compareTo(java.math.BigDecimal.ZERO) < 0) {
                resp.put("success", false);
                resp.put("message", "Giá bán biến thể không được nhỏ hơn 0 VNĐ!");
                return ResponseEntity.badRequest().body(resp);
            }
            if (soLuongTon != null && soLuongTon < 0) {
                resp.put("success", false);
                resp.put("message", "Số lượng tồn kho không hợp lệ! Tồn kho chỉ được điều chỉnh qua Phiếu nhập kho.");
                return ResponseEntity.badRequest().body(resp);
            }

            BienTheSanPham bt = bienTheSanPhamRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy biến thể #" + id));

            if (maVachBarcode != null && !maVachBarcode.trim().isEmpty()) {
                String bcMoi = maVachBarcode.trim().toUpperCase();
                if (bienTheSanPhamRepository.existsByMaVachBarcodeIgnoreCaseAndIdNot(bcMoi, bt.getId())) {
                    resp.put("success", false);
                    resp.put("message", "Mã vạch Barcode [" + bcMoi + "] đã được sử dụng bởi biến thể khác!");
                    return ResponseEntity.badRequest().body(resp);
                }
                bt.setMaVachBarcode(bcMoi);
            }

            bt.setGiaBan(giaBan);

            BienTheSanPham saved = bienTheSanPhamRepository.save(bt);
            dongBoGiaCoBan(saved.getMaSanPhamId());

            boolean xemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
            boolean canhBaoDuoiGiaVon = xemGiaVon
                    && saved.getGiaGoc() != null
                    && saved.getGiaGoc().compareTo(BigDecimal.ZERO) > 0
                    && saved.getGiaBan().compareTo(saved.getGiaGoc()) < 0;
            resp.put("success", true);
            resp.put("canhBaoDuoiGiaVon", canhBaoDuoiGiaVon);
            if (canhBaoDuoiGiaVon) {
                resp.put("giaVonHienTai", saved.getGiaGoc());
            }
            resp.put("message", canhBaoDuoiGiaVon
                    ? "Cập nhật biến thể thành công (Lưu ý: Giá bán đang thấp hơn giá vốn bình quân)!"
                    : "Cập nhật biến thể thành công!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi cập nhật: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Đặt đồng giá bán cho toàn bộ biến thể SKU của một sản phẩm (giữ nguyên giá vốn AVCO)
     * và đồng bộ luôn giá đại diện trên sản phẩm cha.
     */
    @PostMapping("/api/dat-dong-gia-tat-ca-bien-the")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDatDongGiaTatCaBienThe(
            @RequestParam Long sanPhamId,
            @RequestParam BigDecimal giaBanMoi) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (giaBanMoi == null || giaBanMoi.compareTo(BigDecimal.ZERO) < 0
                    || giaBanMoi.compareTo(new BigDecimal("999999999")) > 0) {
                resp.put("success", false);
                resp.put("message", "Giá bán mới phải từ 0 đến 999.999.999 VNĐ!");
                return ResponseEntity.badRequest().body(resp);
            }
            int soCapNhat = sanPhamService.apDungGiaBanChoTatCaBienThe(sanPhamId, giaBanMoi);
            if (soCapNhat == 0) {
                resp.put("success", false);
                resp.put("message", "Sản phẩm chưa có biến thể SKU nào để đặt đồng giá!");
                return ResponseEntity.badRequest().body(resp);
            }
            String giaFormatted = java.text.NumberFormat.getInstance(new java.util.Locale("vi", "VN")).format(giaBanMoi);
            resp.put("success", true);
            resp.put("soBienTheCapNhat", soCapNhat);
            resp.put("giaBanMoi", giaBanMoi);
            resp.put("message", "Đã đặt đồng giá " + giaFormatted + " đ cho toàn bộ " + soCapNhat + " biến thể SKU!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi đặt đồng giá: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Điều chỉnh giá vốn thủ công (chỉ dành cho Quản trị viên ADMIN).
     */
    @PostMapping("/api/dieu-chinh-gia-von")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDieuChinhGiaVon(
            @RequestParam Long id,
            @RequestParam BigDecimal giaVonMoi,
            @RequestParam(required = false) String lyDo,
            HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        if (!phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request)) {
            resp.put("success", false);
            resp.put("message", "Chỉ Quản trị viên (ADMIN) mới có quyền điều chỉnh giá vốn thủ công!");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(resp);
        }
        try {
            BienTheSanPham truoc = bienTheSanPhamService.layTheoId(id);
            BigDecimal giaVonCu = truoc.getGiaGoc() != null ? truoc.getGiaGoc() : BigDecimal.ZERO;
            BienTheSanPham updated = bienTheSanPhamService.dieuChinhGiaVonThuCong(id, giaVonMoi);
            XacThucNhanVienResponse actor = phanQuyenAdminInterceptor.layNhanVienDangNhap(request);
            String nguoiThaoTac = actor != null ? actor.getTenDangNhap() : "ADMIN_SYSTEM";
            log.info("ADMIN [{}] điều chỉnh giá vốn SKU [{}] (#{}): {} -> {}. Lý do: {}",
                    nguoiThaoTac, updated.getMaSku(), updated.getId(), giaVonCu, updated.getGiaGoc(),
                    (lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "Không ghi chú");
            resp.put("success", true);
            resp.put("giaGoc", updated.getGiaGoc());
            resp.put("message", "Đã điều chỉnh giá vốn SKU [" + updated.getMaSku() + "] thành công!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi điều chỉnh giá vốn: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Bật/Tắt trạng thái biến thể trực tiếp.
     */
    @PostMapping("/api/doi-trang-thai-bien-the-truc-tiep")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiTrangThaiBienTheTrucTiep(@RequestParam Long id) {
        Map<String, Object> resp = new HashMap<>();
        try {
            BienTheSanPham bt = bienTheSanPhamService.doiTrangThai(id);
            dongBoGiaCoBan(bt.getMaSanPhamId());
            resp.put("success", true);
            resp.put("kichHoat", bt.getKichHoat());
            resp.put("message", "Đã " + (Boolean.TRUE.equals(bt.getKichHoat()) ? "kích hoạt" : "tạm ngưng") + " biến thể!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi đổi trạng thái: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Xóa biến thể trực tiếp.
     */
    @PostMapping("/api/xoa-bien-the-truc-tiep")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiXoaBienTheTrucTiep(@RequestParam Long id) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("success", false);
        resp.put("message", "Chức năng xóa biến thể SKU đã bị vô hiệu hóa để bảo đảm toàn vẹn dữ liệu đơn hàng và lịch sử kho. Vui lòng chuyển trạng thái biến thể sang Tạm ngưng bán.");
        return ResponseEntity.badRequest().body(resp);
    }

    /**
     * API JSON Lấy danh sách biến thể theo sản phẩm (phục vụ hiển thị inline và modal quản lý biến thể).
     */
    @GetMapping({"/api/bien-the-theo-san-pham", "/api/bien-the"})
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLayBienTheTheoSanPham(@RequestParam Long sanPhamId, HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        try {
            boolean xemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
            boolean suaGiaVon = phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request);
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            List<BienTheSanPham> ds = bienTheSanPhamService.layDanhSachTheoSanPhamId(sanPhamId);
            List<HinhAnh> dsAnhSp = sanPhamService.layDanhSachHinhAnhSanPham(sanPhamId);

            Map<Long, BigDecimal> mapGiaNhapGanNhat = new HashMap<>();
            if (xemGiaVon && chiTietPhieuNhapHangRepository != null && !ds.isEmpty()) {
                for (Object[] row : chiTietPhieuNhapHangRepository.timTatCaLichSuGiaNhapHoanTat()) {
                    if (row != null && row.length >= 2 && row[0] instanceof Long btId && row[1] instanceof BigDecimal gia) {
                        if (gia.compareTo(BigDecimal.ZERO) >= 0) {
                            mapGiaNhapGanNhat.putIfAbsent(btId, gia);
                        }
                    }
                }
            }

            List<Map<String, Object>> dtos = ds.stream().map(bt -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", bt.getId());
                m.put("maSku", bt.getMaSku());
                m.put("maVachBarcode", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "");
                m.put("tenMauSac", bt.getTenMauSac());
                m.put("maMauHex", bt.getMaMauHex() != null ? bt.getMaMauHex() : "#cccccc");
                m.put("maMauSacId", bt.getMaMauSacId());
                m.put("tenKichThuoc", bt.getTenKichThuoc());
                m.put("maKichThuocId", bt.getMaKichThuocId());
                int tonKho = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                m.put("soLuongTon", tonKho);
                m.put("giaBan", bt.getGiaBan());
                m.put("giaGoc", xemGiaVon ? (bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO) : null);
                m.put("giaNhapGanNhat", xemGiaVon ? mapGiaNhapGanNhat.get(bt.getId()) : null);
                m.put("kichHoat", bt.getKichHoat());
                m.put("hetHang", tonKho <= 0);
                m.put("sapHetHang", tonKho > 0 && tonKho <= 10);
                String anhUrl = bt.getAnhDaiDienUrl();
                if (anhUrl == null || anhUrl.isBlank()) {
                    anhUrl = sp.getAnhDaiDienUrl();
                }
                m.put("anhDaiDienUrl", anhUrl);
                return m;
            }).toList();

            resp.put("success", true);
            resp.put("coQuyenXemGiaVon", xemGiaVon);
            resp.put("coQuyenDieuChinhGiaVon", suaGiaVon);
            resp.put("sanPhamId", sp.getId());
            resp.put("maSanPham", sp.getMaSanPham());
            resp.put("tenSanPham", sp.getTenSanPham());
            resp.put("giaCoBan", sp.getGiaCoBan());
            resp.put("anhDaiDienUrl", sp.getAnhDaiDienUrl());
            resp.put("danhSachBienThe", dtos);
            resp.put("data", dtos);
            resp.put("albumAnhSanPham", dsAnhSp);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi tải biến thể: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Gán hoặc đổi ảnh cho biến thể (hỗ trợ chọn từ album ảnh có sẵn, tải file mới, hoặc áp dụng cho cả màu).
     */
    @PostMapping("/api/gan-anh-bien-the")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiGanAnhBienThe(
            @RequestParam Long bienTheId,
            @RequestParam(required = false) Long hinhAnhId,
            @RequestParam(value = "fileAnh", required = false) MultipartFile fileAnh,
            @RequestParam(value = "urlAnh", required = false) String urlAnh,
            @RequestParam(required = false) Boolean apDungCungMau) {
        Map<String, Object> resp = new HashMap<>();
        try {
            BienTheSanPham bt = bienTheSanPhamService.layTheoId(bienTheId);
            if (Boolean.TRUE.equals(apDungCungMau) && bt.getMaSanPhamId() != null && bt.getMaMauSacId() != null) {
                int count = bienTheSanPhamService.ganAnhTheoMauSac(bt.getMaSanPhamId(), bt.getMaMauSacId(), hinhAnhId, fileAnh, urlAnh);
                resp.put("success", true);
                resp.put("message", "Đã áp dụng hình ảnh cho toàn bộ " + count + " biến thể màu [" + bt.getTenMauSac() + "]!");
            } else {
                BienTheSanPham updated = bienTheSanPhamService.ganAnhChoBienThe(bienTheId, hinhAnhId, fileAnh, urlAnh);
                resp.put("success", true);
                resp.put("message", "Đã cập nhật hình ảnh cho biến thể SKU [" + updated.getMaSku() + "]!");
                resp.put("anhDaiDienUrl", updated.getAnhDaiDienUrl());
            }
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi gán ảnh: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Thêm nhanh 1 biến thể SKU đơn lẻ.
     */
    @PostMapping("/api/them-bien-the-nhanh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiThemBienTheNhanh(
            @RequestParam(required = false) Long maSanPhamId,
            @RequestParam(required = false) Long sanPhamId,
            @RequestParam Long maMauSacId,
            @RequestParam Long maKichThuocId,
            @RequestParam java.math.BigDecimal giaBan,
            @RequestParam(required = false) java.math.BigDecimal giaGoc,
            @RequestParam(required = false, defaultValue = "0") Integer soLuong,
            @RequestParam(required = false) Integer soLuongTon,
            @RequestParam(required = false) String maSku,
            @RequestParam(required = false) String maVachBarcode) {
        Map<String, Object> resp = new HashMap<>();
        try {
            Long spId = (maSanPhamId != null) ? maSanPhamId : sanPhamId;
            if (spId == null) {
                resp.put("success", false);
                resp.put("message", "Mã sản phẩm không được để trống!");
                return ResponseEntity.badRequest().body(resp);
            }
            if ((soLuongTon != null && soLuongTon < 0) || (soLuong != null && soLuong < 0)) {
                resp.put("success", false);
                resp.put("message", "Số lượng tồn kho không được nhỏ hơn 0!");
                return ResponseEntity.badRequest().body(resp);
            }
            if (giaGoc != null && giaGoc.compareTo(java.math.BigDecimal.ZERO) < 0) {
                resp.put("success", false);
                resp.put("message", "Giá gốc biến thể không được nhỏ hơn 0 VNĐ!");
                return ResponseEntity.badRequest().body(resp);
            }

            BienTheSanPham bt = BienTheSanPham.builder()
                    .maSanPhamId(spId)
                    .maMauSacId(maMauSacId)
                    .maKichThuocId(maKichThuocId)
                    .giaBan(giaBan)
                    // Biến thể mới luôn khởi tạo tồn kho = 0 và giá vốn = 0 đ; cập nhật qua Phiếu nhập kho
                    .giaGoc(java.math.BigDecimal.ZERO)
                    .soLuong(0)
                    .maSku(maSku)
                    .maVachBarcode(maVachBarcode)
                    .kichHoat(true)
                    .build();
            BienTheSanPham saved = bienTheSanPhamService.them(bt, null, null);
            resp.put("success", true);
            resp.put("message", "Đã thêm biến thể SKU [" + saved.getMaSku() + "] thành công!");
            resp.put("bienThe", saved);
            return ResponseEntity.ok(resp);
        } catch (IllegalArgumentException | IllegalStateException e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi tạo biến thể: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Thêm nhanh nhiều biến thể SKU cùng 1 lần theo Ma trận (Màu x Size).
     */
    @PostMapping(value = "/api/them-hang-loat", consumes = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiThemHangLoat(@RequestBody Map<String, Object> body) {
        Map<String, Object> resp = new HashMap<>();
        try {
            Long spId = null;
            if (body.get("sanPhamId") != null) {
                spId = Long.valueOf(body.get("sanPhamId").toString());
            } else if (body.get("maSanPhamId") != null) {
                spId = Long.valueOf(body.get("maSanPhamId").toString());
            }

            if (spId == null) {
                resp.put("success", false);
                resp.put("message", "Vui lòng chọn sản phẩm cần thêm biến thể!");
                return ResponseEntity.badRequest().body(resp);
            }

            vn.fpoly.simplain.dto.ThemNhanhBienTheRequest batchReq = new vn.fpoly.simplain.dto.ThemNhanhBienTheRequest();
            batchReq.setMaSanPhamId(spId);
            List<vn.fpoly.simplain.dto.BienTheHangLoatItemRequest> items = new ArrayList<>();

            if (body.containsKey("mauSacIds") && body.containsKey("kichThuocIds")) {
                List<?> maus = (List<?>) body.get("mauSacIds");
                List<?> sizes = (List<?>) body.get("kichThuocIds");
                java.math.BigDecimal giaBan = body.get("giaBanChung") != null
                        ? new java.math.BigDecimal(body.get("giaBanChung").toString())
                        : (body.get("giaBan") != null ? new java.math.BigDecimal(body.get("giaBan").toString()) : java.math.BigDecimal.ZERO);
                Integer soLuongTruyenVao = body.get("soLuongTonChung") != null
                        ? Integer.valueOf(body.get("soLuongTonChung").toString())
                        : (body.get("soLuong") != null ? Integer.valueOf(body.get("soLuong").toString()) : 0);
                if (soLuongTruyenVao < 0) {
                    resp.put("success", false);
                    resp.put("message", "Số lượng tồn kho không được nhỏ hơn 0!");
                    return ResponseEntity.badRequest().body(resp);
                }
                java.math.BigDecimal giaGocTruyenVao = body.get("giaGocChung") != null
                        ? new java.math.BigDecimal(body.get("giaGocChung").toString())
                        : (body.get("giaGoc") != null ? new java.math.BigDecimal(body.get("giaGoc").toString()) : java.math.BigDecimal.ZERO);
                if (giaGocTruyenVao.compareTo(java.math.BigDecimal.ZERO) < 0) {
                    resp.put("success", false);
                    resp.put("message", "Giá gốc của biến thể không được nhỏ hơn 0 VNĐ!");
                    return ResponseEntity.badRequest().body(resp);
                }
                java.math.BigDecimal giaGoc = java.math.BigDecimal.ZERO;
                Integer soLuong = 0;

                for (Object m : maus) {
                    Long mId = Long.valueOf(m.toString());
                    for (Object s : sizes) {
                        Long sId = Long.valueOf(s.toString());
                        vn.fpoly.simplain.dto.BienTheHangLoatItemRequest item = vn.fpoly.simplain.dto.BienTheHangLoatItemRequest.builder()
                                .maSanPhamId(spId)
                                .maMauSacId(mId)
                                .maKichThuocId(sId)
                                .giaBan(giaBan)
                                .giaGoc(giaGoc)
                                .soLuong(soLuong)
                                .kichHoat(true)
                                .build();
                        items.add(item);
                    }
                }
            } else if (body.containsKey("danhSachBienThe")) {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                mapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                batchReq = mapper.convertValue(body, vn.fpoly.simplain.dto.ThemNhanhBienTheRequest.class);
                items = batchReq.getDanhSachBienThe();
            }

            if (items == null || items.isEmpty()) {
                resp.put("success", false);
                resp.put("message", "Vui lòng chọn ít nhất 1 màu sắc và 1 kích thước!");
                return ResponseEntity.badRequest().body(resp);
            }

            batchReq.setDanhSachBienThe(items);
            List<BienTheSanPham> ketQua = bienTheSanPhamService.themHangLoat(batchReq);
            dongBoGiaCoBan(spId);
            resp.put("success", true);
            resp.put("soLuong", ketQua.size());
            resp.put("message", "Đã tạo thành công " + ketQua.size() + " biến thể phân loại cho sản phẩm!");
            return ResponseEntity.ok(resp);
        } catch (IllegalArgumentException | IllegalStateException e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi thêm ma trận biến thể: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API JSON Tra cứu & Tìm kiếm Biến thể SKU chuyên nghiệp đa tiêu chí.
     */
    @GetMapping("/api/tra-cuu-bien-the")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiTraCuuBienThe(
            @RequestParam(required = false) String tuKhoa,
            @RequestParam(required = false) Long sanPhamId,
            @RequestParam(required = false) Long maMauSacId,
            @RequestParam(required = false) Long maKichThuocId,
            @RequestParam(required = false) java.math.BigDecimal giaTu,
            @RequestParam(required = false) java.math.BigDecimal giaDen,
            @RequestParam(required = false) String tonKhoTrangThai,
            @RequestParam(required = false) Boolean kichHoat,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        try {
            boolean xemGiaVon = phanQuyenAdminInterceptor.coQuyenXemGiaVon(request);
            boolean suaGiaVon = phanQuyenAdminInterceptor.coQuyenDieuChinhGiaVon(request);
            Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 100), Sort.by("id").descending());
            Page<BienTheSanPham> pageData = bienTheSanPhamService.layDanhSachPhanTrang(
                    tuKhoa, sanPhamId, maMauSacId, maKichThuocId, giaTu, giaDen, tonKhoTrangThai, kichHoat, pageable);

            List<Map<String, Object>> dtos = new ArrayList<>();
            for (BienTheSanPham bt : pageData.getContent()) {
                Map<String, Object> m = new HashMap<>();
                m.put("id", bt.getId());
                m.put("maSanPhamId", bt.getMaSanPhamId());
                m.put("maSanPham", bt.getMaSanPham() != null ? bt.getMaSanPham() : "");
                m.put("tenSanPham", bt.getTenSanPham() != null ? bt.getTenSanPham() : "Sản phẩm");
                m.put("maSku", bt.getMaSku() != null ? bt.getMaSku() : "");
                m.put("maVachBarcode", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "");
                m.put("tenMauSac", bt.getTenMauSac() != null ? bt.getTenMauSac() : "Màu");
                m.put("maMauHex", bt.getMaMauHex() != null ? bt.getMaMauHex() : "#cccccc");
                m.put("maMauSacId", bt.getMaMauSacId());
                m.put("tenKichThuoc", bt.getTenKichThuoc() != null ? bt.getTenKichThuoc() : "Size");
                m.put("maKichThuocId", bt.getMaKichThuocId());
                int tonKho = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                m.put("soLuongTon", tonKho);
                m.put("giaBan", bt.getGiaBan() != null ? bt.getGiaBan() : java.math.BigDecimal.ZERO);
                m.put("giaGoc", xemGiaVon ? (bt.getGiaGoc() != null ? bt.getGiaGoc() : java.math.BigDecimal.ZERO) : null);
                m.put("kichHoat", bt.getKichHoat() != null ? bt.getKichHoat() : true);
                m.put("anhDaiDienUrl", bt.getAnhDaiDienUrl() != null ? bt.getAnhDaiDienUrl() : "");
                m.put("sapHetHang", tonKho <= 10 && tonKho > 0);
                m.put("hetHang", tonKho == 0);
                dtos.add(m);
            }

            resp.put("success", true);
            resp.put("coQuyenXemGiaVon", xemGiaVon);
            resp.put("coQuyenDieuChinhGiaVon", suaGiaVon);
            resp.put("danhSachBienThe", dtos);
            resp.put("totalElements", pageData.getTotalElements());
            resp.put("totalPages", pageData.getTotalPages());
            resp.put("currentPage", pageData.getNumber());
            resp.put("hasNext", pageData.hasNext());
            resp.put("hasPrevious", pageData.hasPrevious());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "Lỗi tra cứu biến thể: " + e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    // =========================================================================
    // QUẢN LÝ VIDEO QUẢNG CÁO GỘP TRỰC TIẾP TRONG QUẢN LÝ SẢN PHẨM
    // =========================================================================

    /**
     * Lưu (thêm mới hoặc cập nhật) Video quảng cáo cho sản phẩm từ trang chi tiết (/admin/san-pham/view).
     */
    @PostMapping("/luu-video")
    public String luuVideoSanPham(
            @RequestParam Long sanPhamId,
            @RequestParam(value = "tieuDe", required = false) String tieuDe,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            @RequestParam(value = "moTa", required = false) String moTa,
            @RequestParam(value = "kichHoat", defaultValue = "false") Boolean kichHoat,
            @RequestParam(value = "fileVideo", required = false) MultipartFile fileVideo,
            RedirectAttributes redirectAttributes) {
        try {
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            String tieuDeChuan = (tieuDe != null && !tieuDe.isBlank())
                    ? tieuDe.trim()
                    : "Video giới thiệu " + sp.getTenSanPham();

            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId).orElse(null);
            VideoSanPham payload = VideoSanPham.builder()
                    .maSanPhamId(sanPhamId)
                    .tieuDe(tieuDeChuan)
                    .videoUrl(videoUrl != null ? videoUrl.trim() : null)
                    .moTa(moTa != null ? moTa.trim() : null)
                    .kichHoat(Boolean.TRUE.equals(kichHoat))
                    .build();

            if (hienCo != null) {
                videoSanPhamService.sua(hienCo.getId(), payload, fileVideo);
                redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                        "Đã cập nhật video quảng cáo cho sản phẩm [" + sp.getTenSanPham() + "] thành công!");
            } else {
                videoSanPhamService.them(payload, fileVideo);
                redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                        "Đã gắn video quảng cáo cho sản phẩm [" + sp.getTenSanPham() + "] thành công!");
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Lỗi lưu video quảng cáo: " + e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Bật / tạm ngưng hiển thị Video quảng cáo từ trang chi tiết sản phẩm.
     */
    @GetMapping("/doi-trang-thai-video")
    public String doiTrangThaiVideoSanPham(@RequestParam Long sanPhamId,
                                           RedirectAttributes redirectAttributes) {
        try {
            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId)
                    .orElseThrow(() -> new IllegalArgumentException("Sản phẩm này chưa có video quảng cáo!"));
            VideoSanPham updated = videoSanPhamService.doiTrangThai(hienCo.getId());
            String st = Boolean.TRUE.equals(updated.getKichHoat()) ? "Đang hiển thị" : "Tạm ngưng";
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã chuyển trạng thái video quảng cáo sang: " + st);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * Xóa Video quảng cáo của sản phẩm từ trang chi tiết sản phẩm.
     */
    @GetMapping("/xoa-video")
    public String xoaVideoSanPham(@RequestParam Long sanPhamId,
                                  RedirectAttributes redirectAttributes) {
        try {
            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId)
                    .orElseThrow(() -> new IllegalArgumentException("Sản phẩm này chưa có video quảng cáo!"));
            videoSanPhamService.xoa(hienCo.getId());
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã xóa video quảng cáo khỏi sản phẩm thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/san-pham/view?id=" + sanPhamId;
    }

    /**
     * API AJAX lấy thông tin video quảng cáo của 1 sản phẩm (phục vụ Modal nhanh ở trang danh sách sản phẩm).
     */
    @GetMapping("/api/video")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLayVideoSanPham(@RequestParam Long sanPhamId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            VideoSanPham video = videoSanPhamService.layTheoSanPhamId(sanPhamId).orElse(null);
            resp.put("success", true);
            resp.put("sanPhamId", sp.getId());
            resp.put("maSanPham", sp.getMaSanPham());
            resp.put("tenSanPham", sp.getTenSanPham());
            resp.put("video", video);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API AJAX lưu (thêm mới / cập nhật) video quảng cáo trực tiếp từ modal trang danh sách sản phẩm.
     */
    @PostMapping("/api/luu-video")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiLuuVideoSanPham(
            @RequestParam Long sanPhamId,
            @RequestParam(value = "tieuDe", required = false) String tieuDe,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            @RequestParam(value = "moTa", required = false) String moTa,
            @RequestParam(value = "kichHoat", defaultValue = "false") Boolean kichHoat,
            @RequestParam(value = "fileVideo", required = false) MultipartFile fileVideo) {
        Map<String, Object> resp = new HashMap<>();
        try {
            SanPham sp = sanPhamService.layTheoId(sanPhamId);
            String tieuDeChuan = (tieuDe != null && !tieuDe.isBlank())
                    ? tieuDe.trim()
                    : "Video giới thiệu " + sp.getTenSanPham();

            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId).orElse(null);
            VideoSanPham payload = VideoSanPham.builder()
                    .maSanPhamId(sanPhamId)
                    .tieuDe(tieuDeChuan)
                    .videoUrl(videoUrl != null ? videoUrl.trim() : null)
                    .moTa(moTa != null ? moTa.trim() : null)
                    .kichHoat(Boolean.TRUE.equals(kichHoat))
                    .build();

            VideoSanPham saved = (hienCo != null)
                    ? videoSanPhamService.sua(hienCo.getId(), payload, fileVideo)
                    : videoSanPhamService.them(payload, fileVideo);

            resp.put("success", true);
            resp.put("message", (hienCo != null ? "Đã cập nhật" : "Đã gắn") + " video quảng cáo thành công!");
            resp.put("video", saved);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API AJAX bật / tạm ngưng hiển thị video quảng cáo của sản phẩm.
     */
    @PostMapping("/api/doi-trang-thai-video")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiTrangThaiVideo(@RequestParam Long sanPhamId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId)
                    .orElseThrow(() -> new IllegalArgumentException("Sản phẩm này chưa có video quảng cáo!"));
            VideoSanPham updated = videoSanPhamService.doiTrangThai(hienCo.getId());
            resp.put("success", true);
            resp.put("message", Boolean.TRUE.equals(updated.getKichHoat())
                    ? "Đã bật hiển thị video quảng cáo!" : "Đã tạm ngưng hiển thị video quảng cáo!");
            resp.put("video", updated);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }

    /**
     * API AJAX xóa video quảng cáo của sản phẩm.
     */
    @PostMapping("/api/xoa-video")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiXoaVideo(@RequestParam Long sanPhamId) {
        Map<String, Object> resp = new HashMap<>();
        try {
            VideoSanPham hienCo = videoSanPhamService.layTheoSanPhamId(sanPhamId)
                    .orElseThrow(() -> new IllegalArgumentException("Sản phẩm này chưa có video quảng cáo!"));
            videoSanPhamService.xoa(hienCo.getId());
            resp.put("success", true);
            resp.put("message", "Đã xóa video quảng cáo khỏi sản phẩm!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }
}
