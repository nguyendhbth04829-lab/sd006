package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.DanhGiaRequest;
import vn.fpoly.simplain.dto.HoiVienResponse;
import vn.fpoly.simplain.dto.ThongKeDanhGiaResponse;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.dto.VoucherKhachHangDto;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.DanhGiaSanPhamRepository;
import vn.fpoly.simplain.service.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Controller MVC phục vụ giao diện Storefront Simplain cho Khách hàng (Mod 2 - Nguyên):
 * - Danh sách, tìm kiếm và lọc sản phẩm đa tiêu chí (/cua-hang, /cua-hang/san-pham, /san-pham).
 * - Chi tiết sản phẩm, chọn Màu/Size nhảy ảnh & hiển thị tồn kho thực tế, video, hướng dẫn chọn size.
 * (Trang chủ / của Minh, /bo-suu-tap* của Khoa và các hook Flash Sale/Combo/Đánh giá/Yêu thích nối ở Đợt 4-5.)
 */
@Controller
public class CuaHangController {

    private final SanPhamService sanPhamService;
    private final DanhMucService danhMucService;
    private final BoSuuTapService boSuuTapService;
    private final MauSacService mauSacService;
    private final KichThuocService kichThuocService;
    private final KhachHangService khachHangService;
    private final VideoSanPhamService videoSanPhamService;

    @Autowired(required = false)
    private GoiYMacCungService goiYMacCungService;

    @Autowired(required = false)
    private GoiComboService goiComboService;

    @Autowired(required = false)
    private FlashSaleService flashSaleService;

    @Autowired(required = false)
    private vn.fpoly.simplain.repository.ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired(required = false)
    private vn.fpoly.simplain.repository.SanPhamRepository sanPhamRepository;

    @Autowired(required = false)
    private SanPhamYeuThichService sanPhamYeuThichService;

    @Autowired(required = false)
    private LoyaltyHoiVienService loyaltyHoiVienService;

    @Autowired(required = false)
    private VoucherKhachHangService voucherKhachHangService;

    @Autowired(required = false)
    private DanhGiaSanPhamService danhGiaSanPhamService;

    @Autowired(required = false)
    private DanhGiaSanPhamRepository danhGiaSanPhamRepository;

    @Autowired(required = false)
    private BannerQuangCaoService bannerQuangCaoService;

    @Autowired
    public CuaHangController(SanPhamService sanPhamService,
                             DanhMucService danhMucService,
                             BoSuuTapService boSuuTapService,
                             MauSacService mauSacService,
                             KichThuocService kichThuocService,
                             KhachHangService khachHangService,
                             VideoSanPhamService videoSanPhamService) {
        this.sanPhamService = sanPhamService;
        this.danhMucService = danhMucService;
        this.boSuuTapService = boSuuTapService;
        this.mauSacService = mauSacService;
        this.kichThuocService = kichThuocService;
        this.khachHangService = khachHangService;
        this.videoSanPhamService = videoSanPhamService;
    }

    /**
     * Trang chủ storefront: hero bộ sưu tập, hàng mới về, flash sale + combo,
     * bộ sưu tập nổi bật và sản phẩm bán chạy. Trang tất cả sản phẩm vẫn ở /cua-hang.
     */
    @GetMapping({"/", "/trang-chu"})
    public String trangChu(HttpServletRequest request, Model model) {
        napThongTinKhachHangDangNhap(request, model);

        List<BoSuuTap> boSuuTapDangMo = boSuuTapService.layTatCa().stream()
                .filter(bst -> Boolean.TRUE.equals(bst.getKichHoat()))
                .toList();
        List<BoSuuTap> boSuuTapHero = new ArrayList<>(boSuuTapDangMo.stream()
                .filter(bst -> bst.getHinhBannerUrl() != null && !bst.getHinhBannerUrl().isBlank())
                .toList());
        for (BoSuuTap bst : boSuuTapDangMo) {
            if (boSuuTapHero.size() >= 5) break;
            if (!boSuuTapHero.contains(bst)) boSuuTapHero.add(bst);
        }
        if (boSuuTapHero.size() > 5) boSuuTapHero = boSuuTapHero.subList(0, 5);
        model.addAttribute("boSuuTapHero", boSuuTapHero);
        model.addAttribute("boSuuTapNoiBat", boSuuTapDangMo.size() > 10 ? boSuuTapDangMo.subList(0, 10) : boSuuTapDangMo);

        List<SanPham> sanPhamMoiVe = Collections.emptyList();
        try {
            sanPhamMoiVe = sanPhamService.timKiemVaLocStorefront("", null, null, null, null,
                    "", null, null, "moi-nhat", 0, 12).getContent();
        } catch (Exception ignored) {
        }
        model.addAttribute("sanPhamMoiVe", sanPhamMoiVe);
        model.addAttribute("sanPhamBanChay", laySanPhamBanChay(12));

        if (flashSaleService != null) {
            try {
                model.addAttribute("flashSaleHienTai", flashSaleService.layFlashSaleHienTai());
            } catch (Exception ignored) {
                model.addAttribute("flashSaleHienTai", null);
            }
        }
        if (goiComboService != null) {
            try {
                model.addAttribute("danhSachComboTrangChu", goiComboService.layDanhSachGoiCombo(
                        null, true, org.springframework.data.domain.PageRequest.of(0, 4)).getContent());
            } catch (Exception ignored) {
                model.addAttribute("danhSachComboTrangChu", Collections.emptyList());
            }
        }
        return "khach-hang/trang-chu";
    }

    /**
     * Sản phẩm bán chạy theo tổng số lượng đã bán; nếu chưa đủ thì bổ sung sản phẩm nổi bật.
     */
    private List<SanPham> laySanPhamBanChay(int gioiHan) {
        List<SanPham> ketQua = new ArrayList<>();
        Set<Long> daCo = new HashSet<>();
        try {
            if (chiTietDonHangRepository != null && sanPhamRepository != null) {
                List<Long> ids = new ArrayList<>();
                for (Object[] row : chiTietDonHangRepository.findSanPhamBanChayNhat(
                        org.springframework.data.domain.PageRequest.of(0, gioiHan * 2))) {
                    if (row != null && row.length > 0 && row[0] instanceof Long id) ids.add(id);
                }
                Map<Long, SanPham> theoId = new HashMap<>();
                for (SanPham sp : sanPhamRepository.findAllById(ids)) theoId.put(sp.getId(), sp);
                for (Long id : ids) {
                    SanPham sp = theoId.get(id);
                    if (sp != null && Boolean.TRUE.equals(sp.getKichHoat()) && ketQua.size() < gioiHan && daCo.add(id)) {
                        ketQua.add(sp);
                    }
                }
                if (!ketQua.isEmpty()) sanPhamService.lamGiauThongTinHienThi(ketQua);
            }
        } catch (Exception ignored) {
            ketQua.clear();
            daCo.clear();
        }
        if (ketQua.size() < gioiHan) {
            try {
                for (SanPham sp : sanPhamService.timKiemVaLocStorefront("", null, null, null, null,
                        "", null, null, "noi-bat", 0, gioiHan * 2).getContent()) {
                    if (ketQua.size() >= gioiHan) break;
                    if (daCo.add(sp.getId())) ketQua.add(sp);
                }
            } catch (Exception ignored) {
            }
        }
        return ketQua;
    }

    /**
     * Ô danh mục đầu trang /cua-hang: danh mục cha; khi đang chọn một danh mục thì hiện các danh mục con
     * của nhánh đó. Ảnh lấy từ sản phẩm đầu tiên của danh mục (null nếu chưa có, giao diện dùng ảnh tạm).
     */
    private void napODanhMuc(List<DanhMuc> cayDanhMuc, Long maDanhMucId, Model model) {
        List<DanhMuc> oDanhMuc = new ArrayList<>();
        DanhMuc nhanhDangChon = null;
        if (cayDanhMuc != null) {
            if (maDanhMucId != null) {
                for (DanhMuc cha : cayDanhMuc) {
                    boolean laCha = Objects.equals(cha.getId(), maDanhMucId);
                    boolean chuaCon = cha.getDanhMucConList() != null && cha.getDanhMucConList().stream()
                            .anyMatch(con -> Objects.equals(con.getId(), maDanhMucId));
                    if (laCha || chuaCon) {
                        nhanhDangChon = cha;
                        break;
                    }
                }
            }
            if (nhanhDangChon != null && nhanhDangChon.getDanhMucConList() != null && !nhanhDangChon.getDanhMucConList().isEmpty()) {
                oDanhMuc.addAll(nhanhDangChon.getDanhMucConList());
            } else {
                for (DanhMuc cha : cayDanhMuc) {
                    if (cha.getId() != null && cha.getId() > 0) oDanhMuc.add(cha);
                }
            }
        }
        Map<Long, String> anhDanhMuc = new HashMap<>();
        for (DanhMuc dm : oDanhMuc) {
            try {
                List<SanPham> mot = sanPhamService.timKiemVaLocStorefront("", dm.getId(), null, null, null,
                        "", null, null, "noi-bat", 0, 1).getContent();
                if (!mot.isEmpty() && mot.get(0).getAnhDaiDienUrl() != null) {
                    anhDanhMuc.put(dm.getId(), mot.get(0).getAnhDaiDienUrl());
                }
            } catch (Exception ignored) {
            }
        }
        model.addAttribute("oDanhMuc", oDanhMuc);
        model.addAttribute("nhanhDanhMucDangChon", nhanhDangChon);
        model.addAttribute("anhDanhMuc", anhDanhMuc);
    }

    /**
     * Hiển thị trang Storefront Tìm kiếm & Lọc danh sách sản phẩm (US2.13, US2.14).
     * Hỗ trợ các đường dẫn: /cua-hang, /cua-hang/san-pham, /san-pham
     */
    @GetMapping({"/cua-hang", "/cua-hang/san-pham", "/san-pham"})
    public String hienThiCuaHang(@RequestParam(name = "tuKhoa", defaultValue = "") String tuKhoa,
                                 @RequestParam(name = "maDanhMucId", required = false) Long maDanhMucId,
                                 @RequestParam(name = "maBoSuuTapId", required = false) Long maBoSuuTapId,
                                 @RequestParam(name = "maMauSacId", required = false) Long maMauSacId,
                                 @RequestParam(name = "maKichThuocId", required = false) Long maKichThuocId,
                                 @RequestParam(name = "mucGia", defaultValue = "") String mucGia,
                                 @RequestParam(name = "giaTu", defaultValue = "") String giaTuStr,
                                 @RequestParam(name = "giaDen", defaultValue = "") String giaDenStr,
                                 @RequestParam(name = "sapXep", defaultValue = "noi-bat") String sapXep,
                                 @RequestParam(name = "page", defaultValue = "0") int page,
                                 @RequestParam(name = "size", defaultValue = "9") int size,
                                 HttpServletRequest request,
                                 Model model) {

        napThongTinKhachHangDangNhap(request, model);

        BigDecimal giaTu = null;
        BigDecimal giaDen = null;
        String loiLocGia = null;

        try {
            if (giaTuStr != null && !giaTuStr.isBlank()) {
                giaTu = new BigDecimal(giaTuStr.trim().replace(",", "").replace(".", ""));
            }
            if (giaDenStr != null && !giaDenStr.isBlank()) {
                giaDen = new BigDecimal(giaDenStr.trim().replace(",", "").replace(".", ""));
            }
        } catch (NumberFormatException e) {
            loiLocGia = "Khoảng giá nhập vào phải là số hợp lệ (VD: 150000 đến 350000)!";
        }

        Page<SanPham> pageSanPham;
        if (loiLocGia != null) {
            model.addAttribute("loiLoc", loiLocGia);
            pageSanPham = sanPhamService.timKiemVaLocStorefront(
                    tuKhoa, maDanhMucId, maBoSuuTapId, maMauSacId, maKichThuocId,
                    "", null, null, sapXep, page, size);
        } else {
            try {
                pageSanPham = sanPhamService.timKiemVaLocStorefront(
                        tuKhoa, maDanhMucId, maBoSuuTapId, maMauSacId, maKichThuocId,
                        mucGia, giaTu, giaDen, sapXep, page, size);
            } catch (IllegalArgumentException e) {
                model.addAttribute("loiLoc", e.getMessage());
                pageSanPham = sanPhamService.timKiemVaLocStorefront(
                        tuKhoa, maDanhMucId, maBoSuuTapId, maMauSacId, maKichThuocId,
                        "", null, null, sapXep, page, size);
            }
        }

        List<DanhMuc> danhSachDanhMuc = danhMucService.layTatCa().stream()
                .filter(dm -> Boolean.TRUE.equals(dm.getKichHoat()))
                .toList();
        List<DanhMuc> cayDanhMuc = danhMucService.layCayDanhMuc(null, true);
        model.addAttribute("cayDanhMuc", cayDanhMuc);
        List<BoSuuTap> danhSachBoSuuTap = boSuuTapService.layTatCa().stream()
                .filter(bst -> Boolean.TRUE.equals(bst.getKichHoat()))
                .toList();
        List<BoSuuTap> danhSachBanner = boSuuTapService.layTatCa().stream()
                .filter(bst -> Boolean.TRUE.equals(bst.getKichHoat())
                        && bst.getHinhBannerUrl() != null
                        && !bst.getHinhBannerUrl().isBlank())
                .toList();

        int soBoLocDangApDung = 0;
        if (tuKhoa != null && !tuKhoa.isBlank()) soBoLocDangApDung++;
        if (maDanhMucId != null) soBoLocDangApDung++;
        if (maBoSuuTapId != null) soBoLocDangApDung++;
        if ((mucGia != null && !mucGia.isBlank()) || giaTu != null || giaDen != null) soBoLocDangApDung++;

        model.addAttribute("pageSanPham", pageSanPham);
        model.addAttribute("danhSachSanPham", pageSanPham.getContent());
        model.addAttribute("tongKetQua", pageSanPham.getTotalElements());

        model.addAttribute("danhSachDanhMuc", danhSachDanhMuc);
        model.addAttribute("danhSachBoSuuTap", danhSachBoSuuTap);
        model.addAttribute("danhSachBanner", danhSachBanner);

        // Banner Quảng Cáo Quản Trị Động (US6.08)
        if (bannerQuangCaoService != null) {
            List<BannerQuangCao> bannerHero = bannerQuangCaoService.layBannerTheoViTri("HERO_SLIDER");
            if (bannerHero.isEmpty()) {
                bannerHero = bannerQuangCaoService.layBannerTheoViTri("STORE_TOP");
            }
            List<BannerQuangCao> bannerMiddle = bannerQuangCaoService.layBannerTheoViTri("HOME_MIDDLE");
            List<BannerQuangCao> bannerPopup = bannerQuangCaoService.layBannerTheoViTri("POPUP");
            List<BannerQuangCao> bannerFooter = bannerQuangCaoService.layBannerTheoViTri("FOOTER");

            model.addAttribute("danhSachBannerQuangCao", bannerHero);
            model.addAttribute("bannerMiddle", !bannerMiddle.isEmpty() ? bannerMiddle.get(0) : null);
            model.addAttribute("bannerPopup", !bannerPopup.isEmpty() ? bannerPopup.get(0) : null);
            model.addAttribute("bannerFooter", !bannerFooter.isEmpty() ? bannerFooter.get(0) : null);
        }

        model.addAttribute("tuKhoa", tuKhoa != null ? tuKhoa.trim() : "");
        model.addAttribute("maDanhMucId", maDanhMucId);
        model.addAttribute("maBoSuuTapId", maBoSuuTapId);
        model.addAttribute("maMauSacId", maMauSacId);
        model.addAttribute("maKichThuocId", maKichThuocId);
        model.addAttribute("mucGia", mucGia != null ? mucGia.trim() : "");
        model.addAttribute("giaTu", giaTu != null ? giaTu.toPlainString() : "");
        model.addAttribute("giaDen", giaDen != null ? giaDen.toPlainString() : "");
        model.addAttribute("sapXep", sapXep);
        model.addAttribute("soBoLocDangApDung", soBoLocDangApDung);

        // Nạp đợt Flash Sale đang diễn ra (US6.05) và các Gói Combo ưu đãi (US6.06) nếu module Khuyến mãi đã sẵn sàng
        if (flashSaleService != null) {
            try {
                model.addAttribute("flashSaleHienTai", flashSaleService.layFlashSaleHienTai());
            } catch (Exception ignored) {
                model.addAttribute("flashSaleHienTai", null);
            }
        }
        if (goiComboService != null) {
            try {
                model.addAttribute("danhSachComboTrangChu", goiComboService.layDanhSachGoiCombo(
                        null, true, org.springframework.data.domain.PageRequest.of(0, 4)).getContent());
            } catch (Exception ignored) {
                model.addAttribute("danhSachComboTrangChu", Collections.emptyList());
            }
        }

        if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With")) || "true".equalsIgnoreCase(request.getParameter("ajax"))) {
            return "khach-hang/cua-hang :: khuVucDanhSachSanPham";
        }
        napODanhMuc(cayDanhMuc, maDanhMucId, model);
        return "khach-hang/cua-hang";
    }

    /**
     * Hiển thị danh sách các Bộ sưu tập thời trang đang mở bán (US2.16).
     */
    @GetMapping({"/bo-suu-tap", "/cua-hang/bo-suu-tap"})
    public String danhSachBoSuuTap(HttpServletRequest request, Model model) {
        napThongTinKhachHangDangNhap(request, model);

        List<BoSuuTap> danhSachBoSuuTap = boSuuTapService.layTatCa().stream()
                .filter(bst -> Boolean.TRUE.equals(bst.getKichHoat()))
                .toList();

        model.addAttribute("danhSachBoSuuTap", danhSachBoSuuTap);
        return "khach-hang/bo-suu-tap-danh-sach";
    }

    /**
     * Xem chi tiết Bộ sưu tập theo Slug kèm Banner lớn và danh sách sản phẩm đang bật (US2.16).
     */
    @GetMapping({"/bo-suu-tap/{slug}", "/cua-hang/bo-suu-tap/{slug}"})
    public String chiTietBoSuuTap(@PathVariable("slug") String slug,
                                  @RequestParam(name = "sapXep", defaultValue = "noi-bat") String sapXep,
                                  @RequestParam(name = "page", defaultValue = "0") int page,
                                  @RequestParam(name = "size", defaultValue = "12") int size,
                                  HttpServletRequest request,
                                  Model model) {
        napThongTinKhachHangDangNhap(request, model);

        BoSuuTap bst;
        try {
            bst = boSuuTapService.layTheoSlug(slug);
        } catch (Exception e) {
            return "redirect:/cua-hang";
        }

        if (!Boolean.TRUE.equals(bst.getKichHoat())) {
            return "redirect:/cua-hang";
        }

        Page<SanPham> pageSanPham = sanPhamService.timKiemVaLocStorefront(
                "", null, bst.getId(), null, null,
                "", null, null, sapXep, page, size
        );

        model.addAttribute("boSuuTap", bst);
        model.addAttribute("pageSanPham", pageSanPham);
        model.addAttribute("danhSachSanPham", pageSanPham.getContent());
        model.addAttribute("tongKetQua", pageSanPham.getTotalElements());
        model.addAttribute("sapXep", sapXep);

        List<BoSuuTap> bstKhac = boSuuTapService.layTatCa().stream()
                .filter(b -> Boolean.TRUE.equals(b.getKichHoat()) && !Objects.equals(b.getId(), bst.getId()))
                .limit(4)
                .toList();
        model.addAttribute("bstKhac", bstKhac);

        return "khach-hang/bo-suu-tap-chi-tiet";
    }

    /**
     * Xem trang Chi tiết sản phẩm trên Storefront Simplain theo ID (US2.15).
     */
    @GetMapping({"/cua-hang/san-pham/{id:\\d+}", "/san-pham/{id:\\d+}"})
    public String hienThiChiTietSanPham(@PathVariable("id") Long id,
                                        @RequestParam(name = "mauId", required = false) Long mauId,
                                        @RequestParam(name = "sizeId", required = false) Long sizeId,
                                        @RequestParam(name = "bienTheId", required = false) Long bienTheId,
                                        HttpServletRequest request,
                                        Model model,
                                        RedirectAttributes redirectAttributes) {
        try {
            SanPham sp = sanPhamService.layChiTietSanPhamStorefront(id);
            return chuanBiDuLieuChiTietSanPham(sp, mauId, sizeId, bienTheId, request, model);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("loiLoc", e.getMessage());
            return "redirect:/cua-hang";
        }
    }

    /**
     * Xem trang Chi tiết sản phẩm theo tham số query (?id=...) hoặc tự động chọn sản phẩm đầu tiên nếu không truyền id.
     */
    @GetMapping("/cua-hang/chi-tiet")
    public String hienThiChiTietTheoThamSo(@RequestParam(name = "id", required = false) Long id,
                                           @RequestParam(name = "mauId", required = false) Long mauId,
                                           @RequestParam(name = "sizeId", required = false) Long sizeId,
                                           @RequestParam(name = "bienTheId", required = false) Long bienTheId,
                                           HttpServletRequest request,
                                           Model model,
                                           RedirectAttributes redirectAttributes) {
        try {
            Long targetId = id;
            if (targetId == null) {
                List<SanPham> dsMoBan = sanPhamService.layTatCa().stream()
                        .filter(sp -> Boolean.TRUE.equals(sp.getKichHoat()))
                        .toList();
                if (dsMoBan.isEmpty()) {
                    redirectAttributes.addFlashAttribute("loiLoc", "Hiện chưa có sản phẩm nào đang mở bán!");
                    return "redirect:/cua-hang";
                }
                targetId = dsMoBan.get(0).getId();
            }
            SanPham sp = sanPhamService.layChiTietSanPhamStorefront(targetId);
            return chuanBiDuLieuChiTietSanPham(sp, mauId, sizeId, bienTheId, request, model);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("loiLoc", e.getMessage());
            return "redirect:/cua-hang";
        }
    }

    /**
     * Xem trang Chi tiết sản phẩm theo đường dẫn Slug chuẩn SEO.
     */
    @GetMapping({"/cua-hang/san-pham/slug/{slug}", "/san-pham/slug/{slug}", "/cua-hang/{slug:[a-z0-9-]+}", "/san-pham/{slug:[a-z0-9-]+}"})
    public String hienThiChiTietTheoSlug(@PathVariable("slug") String slug,
                                         @RequestParam(name = "mauId", required = false) Long mauId,
                                         @RequestParam(name = "sizeId", required = false) Long sizeId,
                                         @RequestParam(name = "bienTheId", required = false) Long bienTheId,
                                         HttpServletRequest request,
                                         Model model,
                                         RedirectAttributes redirectAttributes) {
        if ("san-pham".equals(slug) || "bo-suu-tap".equals(slug) || "chi-tiet".equals(slug)) {
            return "redirect:/cua-hang";
        }
        try {
            SanPham sp = sanPhamService.layChiTietSanPhamTheoSlugStorefront(slug);
            return chuanBiDuLieuChiTietSanPham(sp, mauId, sizeId, bienTheId, request, model);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("loiLoc", e.getMessage());
            return "redirect:/cua-hang";
        }
    }

    private String chuanBiDuLieuChiTietSanPham(SanPham sp,
                                               Long mauId,
                                               Long sizeId,
                                               Long bienTheId,
                                               HttpServletRequest request,
                                               Model model) {
        napThongTinKhachHangDangNhap(request, model);

        List<BienTheSanPham> dsBienThe = sp.getDanhSachBienThe();
        BienTheSanPham bienTheDangChon = xacDinhBienTheDangChon(dsBienThe, mauId, sizeId, bienTheId);

        boolean coChonBienTheChuDong = (mauId != null || bienTheId != null);
        String anhChinhHienThi = (coChonBienTheChuDong && bienTheDangChon != null && bienTheDangChon.getAnhDaiDienUrl() != null && !bienTheDangChon.getAnhDaiDienUrl().isBlank())
                ? bienTheDangChon.getAnhDaiDienUrl()
                : (sp.getAnhDaiDienUrl() != null ? sp.getAnhDaiDienUrl() : "");

        int soLuongTonKhoHienThi = (bienTheDangChon != null && bienTheDangChon.getSoLuong() != null)
                ? bienTheDangChon.getSoLuong()
                : sp.getTongTonKho();

        BigDecimal giaBanHienThi = (bienTheDangChon != null && bienTheDangChon.getGiaBan() != null)
                ? bienTheDangChon.getGiaBan()
                : sp.getGiaCoBan();

        BigDecimal giaGocHienThi = (bienTheDangChon != null && bienTheDangChon.getGiaGoc() != null
                && giaBanHienThi != null && bienTheDangChon.getGiaGoc().compareTo(giaBanHienThi) > 0)
                ? bienTheDangChon.getGiaGoc()
                : giaBanHienThi;

        ChiTietFlashSale chiTietFlashSaleDangChon = null;
        Map<Long, Map<String, Object>> mapFlashSaleData = new HashMap<>();
        if (flashSaleService != null) {
            Map<Long, ChiTietFlashSale> mapFs = flashSaleService.layMapFlashSaleHienTaiTheoBienTheId();
            if (mapFs != null) {
                for (Map.Entry<Long, ChiTietFlashSale> entry : mapFs.entrySet()) {
                    ChiTietFlashSale ct = entry.getValue();
                    int daBan = ct.getSoLuongDaBan() != null ? ct.getSoLuongDaBan() : 0;
                    int moBan = ct.getSoLuongMoBan() != null ? ct.getSoLuongMoBan() : 0;
                    Map<String, Object> fsInfo = new HashMap<>();
                    fsInfo.put("giaFlashSale", ct.getGiaFlashSale());
                    fsInfo.put("giaBanGoc", ct.getGiaBanGoc());
                    fsInfo.put("soLuongMoBan", moBan);
                    fsInfo.put("soLuongDaBan", daBan);
                    fsInfo.put("conLai", Math.max(0, moBan - daBan));
                    fsInfo.put("phanTramGiamGia", ct.getPhanTramGiamGia());
                    mapFlashSaleData.put(entry.getKey(), fsInfo);
                }
                if (bienTheDangChon != null && mapFlashSaleData.containsKey(bienTheDangChon.getId())) {
                    Map<String, Object> curFs = mapFlashSaleData.get(bienTheDangChon.getId());
                    int conLai = (int) curFs.get("conLai");
                    if (conLai > 0) {
                        BigDecimal giaThuong = bienTheDangChon.getGiaBan() != null ? bienTheDangChon.getGiaBan() : giaBanHienThi;
                        giaGocHienThi = giaGocHienThi != null && giaGocHienThi.compareTo(giaThuong) > 0 ? giaGocHienThi : giaThuong;
                        giaBanHienThi = (BigDecimal) curFs.get("giaFlashSale");
                        chiTietFlashSaleDangChon = mapFs.get(bienTheDangChon.getId());
                    }
                }
            }
        }

        String maSkuHienThi = (bienTheDangChon != null && bienTheDangChon.getMaSku() != null)
                ? bienTheDangChon.getMaSku()
                : sp.getMaSanPham();

        String barcodeHienThi = (bienTheDangChon != null && bienTheDangChon.getMaVachBarcode() != null)
                ? bienTheDangChon.getMaVachBarcode()
                : ("BC-" + maSkuHienThi);

        Long mauDangChonId = (bienTheDangChon != null) ? bienTheDangChon.getMaMauSacId() : mauId;
        Long sizeDangChonId = (bienTheDangChon != null) ? bienTheDangChon.getMaKichThuocId() : sizeId;

        List<DanhMuc> danhSachDanhMuc = danhMucService.layTatCa().stream()
                .filter(dm -> Boolean.TRUE.equals(dm.getKichHoat()))
                .toList();
        List<DanhMuc> cayDanhMuc = danhMucService.layCayDanhMuc(null, true);
        model.addAttribute("cayDanhMuc", cayDanhMuc);

        List<SanPham> sanPhamLienQuan = sanPhamService.laySanPhamLienQuanStorefront(sp.getId(), sp.getMaDanhMucId(), 4);

        VideoSanPham videoSanPham = videoSanPhamService.layVideoKichHoatTheoSanPhamId(sp.getId()).orElse(null);
        boolean coVideoQuanLy = videoSanPhamService.layTheoSanPhamId(sp.getId()).isPresent();
        String videoUrlHienThi = (videoSanPham != null && videoSanPham.getVideoUrl() != null && !videoSanPham.getVideoUrl().isBlank())
                ? videoSanPham.getVideoUrl()
                : (coVideoQuanLy ? null : sp.getVideoUrl());
        model.addAttribute("videoUrlHienThi", videoUrlHienThi);

        List<HinhAnh> dsHinhAnh = sanPhamService.layDanhSachHinhAnhSanPham(sp.getId());
        List<HinhAnh> dsAnhPhu = sanPhamService.layDanhSachAnhPhuSanPham(sp.getId());

        model.addAttribute("sanPham", sp);
        model.addAttribute("danhSachHinhAnh", dsHinhAnh);
        model.addAttribute("danhSachAnhPhu", dsAnhPhu);
        model.addAttribute("coChonBienTheChuDong", coChonBienTheChuDong);
        model.addAttribute("videoSanPham", videoSanPham);

        // Lọc danh sách biến thể đại diện theo từng màu sắc (các size cùng màu dùng chung ảnh, tránh lặp lại nhiều lần thumbnail)
        List<BienTheSanPham> danhSachAnhMauDuyNhat = new ArrayList<>();
        Set<String> setAnhDaThem = new HashSet<>();
        Set<Long> setMauDaThem = new HashSet<>();
        for (BienTheSanPham bt : dsBienThe) {
            if (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank()) {
                if (!setMauDaThem.contains(bt.getMaMauSacId()) && !setAnhDaThem.contains(bt.getAnhDaiDienUrl())) {
                    danhSachAnhMauDuyNhat.add(bt);
                    setMauDaThem.add(bt.getMaMauSacId());
                    setAnhDaThem.add(bt.getAnhDaiDienUrl());
                }
            }
        }
        model.addAttribute("danhSachAnhMauDuyNhat", danhSachAnhMauDuyNhat);
        model.addAttribute("danhSachBienThe", dsBienThe);
        model.addAttribute("bienTheDangChon", bienTheDangChon);
        model.addAttribute("chiTietFlashSaleDangChon", chiTietFlashSaleDangChon);
        model.addAttribute("giaGocHienThi", giaGocHienThi);
        model.addAttribute("mapFlashSaleData", mapFlashSaleData);
        model.addAttribute("anhChinhHienThi", anhChinhHienThi);
        model.addAttribute("soLuongTonKhoHienThi", soLuongTonKhoHienThi);
        model.addAttribute("giaBanHienThi", giaBanHienThi);
        model.addAttribute("maSkuHienThi", maSkuHienThi);
        model.addAttribute("barcodeHienThi", barcodeHienThi);
        model.addAttribute("mauDangChonId", mauDangChonId);
        model.addAttribute("sizeDangChonId", sizeDangChonId);
        model.addAttribute("danhSachDanhMuc", danhSachDanhMuc);
        model.addAttribute("sanPhamLienQuan", sanPhamLienQuan);

        List<SanPham> goiYMacCung = Collections.emptyList();
        Map<Long, List<Map<String, Object>>> bienTheMacCung = Collections.emptyMap();
        if (goiYMacCungService != null) {
            try {
                goiYMacCung = goiYMacCungService.layGoiYMacCung(sp, 3);
                bienTheMacCung = goiYMacCungService.duLieuBienThe(goiYMacCung);
            } catch (Exception e) {
                goiYMacCung = Collections.emptyList();
                bienTheMacCung = Collections.emptyMap();
            }
        }
        model.addAttribute("goiYMacCung", goiYMacCung);
        model.addAttribute("bienTheMacCung", bienTheMacCung);

        ThongTinKhachHangResponse kh = (ThongTinKhachHangResponse) model.getAttribute("khachHangDangNhap");
        boolean daYeuThich = false;
        List<ChiTietDonHang> dsChiTietDuDieuKien = Collections.emptyList();
        boolean daDanhGiaSanPhamNay = false;
        if (kh != null && sp.getId() != null) {
            if (sanPhamYeuThichService != null) {
                daYeuThich = sanPhamYeuThichService.kiemTraDaYeuThich(kh.getId(), sp.getId());
            }
            if (danhGiaSanPhamRepository != null) {
                daDanhGiaSanPhamNay = danhGiaSanPhamRepository.existsByMaKhachHangIdAndMaSanPhamId(kh.getId(), sp.getId());
            }
            if (!daDanhGiaSanPhamNay && danhGiaSanPhamService != null) {
                dsChiTietDuDieuKien = danhGiaSanPhamService.layDanhSachChiTietDonHangDuDieuKien(kh.getId(), sp.getId());
            }
        }
        boolean coQuyenDanhGia = (kh != null) && !daDanhGiaSanPhamNay && !dsChiTietDuDieuKien.isEmpty();
        model.addAttribute("daYeuThich", daYeuThich);
        model.addAttribute("daDanhGiaSanPhamNay", daDanhGiaSanPhamNay);
        model.addAttribute("dsChiTietDuDieuKien", dsChiTietDuDieuKien);
        model.addAttribute("coQuyenDanhGia", coQuyenDanhGia);
        model.addAttribute("daDangNhapKhachHang", kh != null);
        if (danhGiaSanPhamService != null) {
            model.addAttribute("thongKeDanhGia", danhGiaSanPhamService.layThongKeDanhGiaTheoSanPham(sp.getId()));
            model.addAttribute("danhSachDanhGia", danhGiaSanPhamService.layDanhSachDanhGiaTheoSanPham(sp.getId()));
        } else {
            model.addAttribute("thongKeDanhGia", null);
            model.addAttribute("danhSachDanhGia", Collections.emptyList());
        }
        if (!model.containsAttribute("danhGiaRequest")) {
            model.addAttribute("danhGiaRequest", new DanhGiaRequest());
        }

        return "khach-hang/chi-tiet-san-pham";
    }

    private BienTheSanPham xacDinhBienTheDangChon(List<BienTheSanPham> dsBienThe,
                                                  Long mauId,
                                                  Long sizeId,
                                                  Long bienTheId) {
        if (dsBienThe == null || dsBienThe.isEmpty()) {
            return null;
        }
        if (bienTheId != null) {
            for (BienTheSanPham bt : dsBienThe) {
                if (Objects.equals(bt.getId(), bienTheId)) {
                    return bt;
                }
            }
        }
        if (mauId != null && sizeId != null) {
            for (BienTheSanPham bt : dsBienThe) {
                if (Objects.equals(bt.getMaMauSacId(), mauId) && Objects.equals(bt.getMaKichThuocId(), sizeId)) {
                    return bt;
                }
            }
        }
        if (mauId != null) {
            for (BienTheSanPham bt : dsBienThe) {
                if (Objects.equals(bt.getMaMauSacId(), mauId)) {
                    return bt;
                }
            }
        }
        if (sizeId != null) {
            for (BienTheSanPham bt : dsBienThe) {
                if (Objects.equals(bt.getMaKichThuocId(), sizeId)) {
                    return bt;
                }
            }
        }
        return dsBienThe.get(0);
    }

    private void napThongTinKhachHangDangNhap(HttpServletRequest request, Model model) {
        ThongTinKhachHangResponse kh = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (KhachHangController.COOKIE_TOKEN.equals(cookie.getName())
                        && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    try {
                        kh = khachHangService.layThongTinTuToken(cookie.getValue());
                        model.addAttribute("khachHangDangNhap", kh);

                        if (sanPhamYeuThichService != null) {
                            List<Long> danhSachYeuThichIds = sanPhamYeuThichService.layDanhSachMaSanPhamYeuThich(kh.getId());
                            model.addAttribute("danhSachYeuThichIds", danhSachYeuThichIds);
                            model.addAttribute("soLuongYeuThich", danhSachYeuThichIds.size());
                        }
                        if (loyaltyHoiVienService != null) {
                            HoiVienResponse hoiVien = loyaltyHoiVienService.layThongTinHoiVien(kh.getId());
                            model.addAttribute("hoiVien", hoiVien);
                        }
                    } catch (Exception ignored) {
                    }
                    break;
                }
            }
        }
        if (!model.containsAttribute("danhSachYeuThichIds")) {
            model.addAttribute("danhSachYeuThichIds", Collections.emptyList());
            model.addAttribute("soLuongYeuThich", 0);
        }
        if (voucherKhachHangService != null) {
            try {
                Long khachHangId = (kh != null) ? kh.getId() : null;
                List<VoucherKhachHangDto> dsVoucher = voucherKhachHangService.layDanhSachVoucherSanCoChoKhachHang(khachHangId);
                model.addAttribute("dsVoucherHot", dsVoucher);
            } catch (Exception ignored) {
                model.addAttribute("dsVoucherHot", Collections.emptyList());
            }
        }
    }
}
