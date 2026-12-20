package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.YeuCauDoiTra;
import vn.fpoly.simplain.service.DoiTraService;
import vn.fpoly.simplain.service.KhachHangService;
import vn.fpoly.simplain.service.LoyaltyHoiVienService;
import vn.fpoly.simplain.service.SanPhamYeuThichService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Controller phục vụ Khách hàng tạo & theo dõi Yêu cầu Đổi/Trả (RMA) Online (US24 - Mod 5 - Hưng).
 * - Tiêu chí 1: Form tick chọn sản phẩm lỗi trong đơn cũ.
 * - Tiêu chí 2: Chọn SKU mới muốn đổi hoặc Nhập STK nếu muốn hoàn tiền.
 * - Form Validation chuyên nghiệp & Bảo mật chống IDOR.
 */
@Slf4j
@Controller
@RequestMapping("/khach-hang")
@RequiredArgsConstructor
public class DoiTraKhachHangController {

    private final DoiTraService doiTraService;
    private final KhachHangService khachHangService;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final SanPhamYeuThichService sanPhamYeuThichService;
    private final vn.fpoly.simplain.service.DiaChiService diaChiService;

    /**
     * Màn hình danh sách tất cả Yêu cầu Đổi/Trả của khách hàng (US24).
     */
    @GetMapping("/doi-tra")
    public String hienThiDanhSachDoiTra(
            @RequestParam(name = "trangThai", defaultValue = "TAT_CA") String trangThai,
            @RequestParam(name = "q", required = false) String tuKhoa,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        String token = layTokenTuCookie(request);
        if (token == null) {
            redirectAttributes.addFlashAttribute("loiDangNhap", "Vui lòng đăng nhập để xem danh sách yêu cầu Đổi/Trả");
            return "redirect:/khach-hang/dang-nhap?redirect=/khach-hang/doi-tra";
        }

        try {
            ThongTinKhachHangResponse thongTin = khachHangService.layThongTinTuTokenChoHauMai(token);

            if (page < 0) page = 0;
            if (size <= 0) size = 10;

            Page<YeuCauDoiTraDetailDto> pageResult = doiTraService.layDanhSachYeuCauDoiTraCuaKhachHang(
                    thongTin.getId(),
                    trangThai,
                    tuKhoa,
                    PageRequest.of(page, size)
            );

            model.addAttribute("thongTin", thongTin);
            model.addAttribute("danhSachRma", pageResult);
            model.addAttribute("trangThaiHienTai", trangThai);
            model.addAttribute("tuKhoaHienTai", tuKhoa != null ? tuKhoa : "");
            model.addAttribute("currentPage", page);
            model.addAttribute("pageSize", size);
            model.addAttribute("totalPages", pageResult.getTotalPages());
            model.addAttribute("totalElements", pageResult.getTotalElements());

            napThongTinBoTro(model, thongTin.getId());

            return "khach-hang/doi-tra/danh-sach";

        } catch (Exception e) {
            log.warn("Lỗi phiên đăng nhập khi xem danh sách đổi trả: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("loiDangNhap", "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại!");
            return "redirect:/khach-hang/dang-nhap?redirect=/khach-hang/doi-tra";
        }
    }

    /**
     * Màn hình biểu mẫu tạo Yêu cầu Đổi/Trả cho một đơn hàng cũ đã hoàn thành (US24 - Tiêu chí 1 & 2).
     */
    @GetMapping("/don-hang/{maDonHang}/doi-tra")
    public String hienThiFormTaoYeuCauDoiTra(
            @PathVariable("maDonHang") String maDonHang,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        String token = layTokenTuCookie(request);
        if (token == null) {
            redirectAttributes.addFlashAttribute("loiDangNhap", "Vui lòng đăng nhập để tạo yêu cầu Đổi/Trả hàng");
            return "redirect:/khach-hang/dang-nhap?redirect=/khach-hang/don-hang/" + maDonHang + "/doi-tra";
        }

        try {
            ThongTinKhachHangResponse thongTin = khachHangService.layThongTinTuTokenChoHauMai(token);

            DonHangDoiTraInfoDto donHangInfo = doiTraService.layThongTinDonHangDeDoiTra(
                    maDonHang, thongTin.getId(), thongTin.getSoDienThoai());

            if (!model.containsAttribute("taoYeuCauRequest")) {
                TaoYeuCauDoiTraRequest formReq = new TaoYeuCauDoiTraRequest();
                formReq.setMaDonHang(maDonHang);
                formReq.setLoaiDoiTra("DOI_HANG"); // Mặc định hình thức đổi hàng

                // Gán mặc định thông tin nhận hàng từ đơn hàng gốc (Chuẩn Shopee)
                if (donHangInfo.getDonHang() != null) {
                    formReq.setTenNguoiNhan(donHangInfo.getDonHang().getTenNguoiNhan());
                    formReq.setSoDienThoaiNhan(donHangInfo.getDonHang().getSoDienThoaiNhan());
                    formReq.setDiaChiNhanHang(donHangInfo.getDonHang().getDiaChiGiaoHang());
                }

                List<ChiTietDoiTraItemRequest> itemRequests = new ArrayList<>();
                boolean tatCaLaFlashSale = !donHangInfo.getDanhSachItem().isEmpty();
                for (ItemDoiTraFormDto itemDto : donHangInfo.getDanhSachItem()) {
                    boolean isFlashSale = "FLASH_SALE".equals(itemDto.getLoaiHang());
                    if (!isFlashSale) {
                        tatCaLaFlashSale = false;
                    }
                    String loaiItemMacDinh = isFlashSale ? "TRA_HANG_HOAN_TIEN" : "DOI_HANG";
                    BigDecimal giaGoc = itemDto.getDonGia();
                    Long bienTheCuId = itemDto.getMaBienTheId();
                    Long macDinhBienTheMoiId = isFlashSale ? null : itemDto.getDanhSachBienTheDoi().stream()
                            .filter(b -> b.getGiaBan() == null || giaGoc == null || b.getGiaBan().compareTo(giaGoc) <= 0)
                            .filter(b -> bienTheCuId != null && bienTheCuId.equals(b.getId()))
                            .map(BienTheDoiTraDto::getId)
                            .findFirst()
                            .orElseGet(() -> itemDto.getDanhSachBienTheDoi().stream()
                                    .filter(b -> b.getGiaBan() == null || giaGoc == null || b.getGiaBan().compareTo(giaGoc) <= 0)
                                    .map(BienTheDoiTraDto::getId)
                                    .findFirst()
                                    .orElse(null));
                    ChiTietDoiTraItemRequest itemReq = ChiTietDoiTraItemRequest.builder()
                            .selected(false)
                            .chiTietDonHangId(itemDto.getChiTietDonHangId())
                            .soLuongTra(1)
                            .tinhTrangSanPham("")
                            .loaiYeuCauItem(loaiItemMacDinh)
                            .maBienTheMoiId(macDinhBienTheMoiId)
                            .build();
                    itemRequests.add(itemReq);
                }
                formReq.setPhuongThucGuiTra("SHIPPER_LAY_HANG");
                if (tatCaLaFlashSale && donHangInfo.isCoTheHoanTien()) {
                    formReq.setLoaiDoiTra("TRA_HANG_HOAN_TIEN");
                } else if (!donHangInfo.isCoTheHoanTien()) {
                    formReq.setLoaiDoiTra("DOI_HANG");
                }
                formReq.setItems(itemRequests);
                model.addAttribute("taoYeuCauRequest", formReq);
            }

            model.addAttribute("thongTin", thongTin);
            model.addAttribute("donHangInfo", donHangInfo);
            model.addAttribute("danhSachDiaChi", diaChiService.layDanhSach(thongTin.getId()));
            napThongTinBoTro(model, thongTin.getId());

            return "khach-hang/doi-tra/tao-yeu-cau";

        } catch (IllegalArgumentException | IllegalStateException e) {
            log.warn("Không thể mở form đổi trả cho đơn #{}: {}", maDonHang, e.getMessage());
            redirectAttributes.addFlashAttribute("loiTruyCap", e.getMessage());
            return "redirect:/khach-hang/don-hang/" + maDonHang;
        } catch (Exception e) {
            log.error("Lỗi khi mở form đổi trả đơn #{}: {}", maDonHang, e.getMessage());
            redirectAttributes.addFlashAttribute("loiDangNhap", "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại!");
            return "redirect:/khach-hang/dang-nhap";
        }
    }

    /**
     * Xử lý gửi biểu mẫu Yêu cầu Đổi/Trả online (US24 - Form Validation).
     */
    @PostMapping("/don-hang/{maDonHang}/doi-tra")
    public String xuLyTaoYeuCauDoiTra(
            @PathVariable("maDonHang") String maDonHang,
            @Valid @ModelAttribute("taoYeuCauRequest") TaoYeuCauDoiTraRequest req,
            BindingResult bindingResult,
            @RequestParam(value = "hinhAnhFiles", required = false) MultipartFile[] hinhAnhFiles,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        String token = layTokenTuCookie(request);
        if (token == null) {
            redirectAttributes.addFlashAttribute("loiDangNhap", "Vui lòng đăng nhập để gửi yêu cầu Đổi/Trả");
            return "redirect:/khach-hang/dang-nhap";
        }

        ThongTinKhachHangResponse thongTin;
        try {
            thongTin = khachHangService.layThongTinTuTokenChoHauMai(token);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("loiDangNhap", "Phiên đăng nhập đã hết hạn");
            return "redirect:/khach-hang/dang-nhap";
        }

        // Validate tùy chỉnh bổ sung cho form
        boolean coItemDuocChon = req.getItems() != null && req.getItems().stream().anyMatch(it -> it != null && Boolean.TRUE.equals(it.getSelected()));
        if (!coItemDuocChon) {
            bindingResult.reject("error.selectedItems", "Vui lòng tick chọn ít nhất một sản phẩm lỗi trong đơn hàng để đổi/trả!");
        }

        if (req.getItems() != null) {
            for (ChiTietDoiTraItemRequest it : req.getItems()) {
                if (it != null && Boolean.TRUE.equals(it.getSelected())) {
                    String act = it.getLoaiYeuCauItem();
                    if (act == null || act.isBlank()) {
                        act = req.getLoaiDoiTra();
                    }
                    if (!("TRA_HANG_HOAN_TIEN".equalsIgnoreCase(act) || "TRA_HANG".equalsIgnoreCase(act) || "HOAN_TIEN".equalsIgnoreCase(act))) {
                        if (it.getMaBienTheMoiId() == null) {
                            bindingResult.reject("error.maBienTheMoi", "Vui lòng chọn SPCT mới (màu/size) muốn đổi cho tất cả các sản phẩm đã tick chọn!");
                            break;
                        }
                    }
                }
            }
        }

        // Bắt buộc thông tin tài khoản ngân hàng cho MỌI phiếu RMA (dự phòng hoàn tiền khi hết hàng / giao đổi thất bại)
        if (req.getTenNganHang() == null || req.getTenNganHang().isBlank()) {
            bindingResult.rejectValue("tenNganHang", "error.tenNganHang", "Vui lòng chọn hoặc nhập tên ngân hàng nhận tiền hoàn!");
        }
        if (req.getSoTaiKhoan() == null || !req.getSoTaiKhoan().matches("^[0-9]{6,20}$")) {
            bindingResult.rejectValue("soTaiKhoan", "error.soTaiKhoan", "Số tài khoản ngân hàng không hợp lệ (phải từ 6 đến 20 chữ số)!");
        }
        if (req.getTenChuTaiKhoan() == null || req.getTenChuTaiKhoan().trim().length() < 3) {
            bindingResult.rejectValue("tenChuTaiKhoan", "error.tenChuTaiKhoan", "Vui lòng nhập tên chủ tài khoản nhận hoàn tiền (tối thiểu 3 ký tự)!");
        }

        // Bắt buộc ít nhất 1 ảnh hoặc video minh chứng lỗi
        boolean coFileMinhChung = hinhAnhFiles != null
                && Arrays.stream(hinhAnhFiles).anyMatch(f -> f != null && !f.isEmpty());
        boolean coLinkMinhChung = req.getHinhAnhMinhChung() != null && !req.getHinhAnhMinhChung().isBlank();
        if (!coFileMinhChung && !coLinkMinhChung) {
            bindingResult.rejectValue("hinhAnhMinhChung", "error.hinhAnhMinhChung", "Vui lòng tải lên ít nhất 1 ảnh hoặc video minh chứng sản phẩm lỗi!");
        }

        if (bindingResult.hasErrors()) {
            try {
                DonHangDoiTraInfoDto donHangInfo = doiTraService.layThongTinDonHangDeDoiTra(
                        maDonHang, thongTin.getId(), thongTin.getSoDienThoai());
                model.addAttribute("thongTin", thongTin);
                model.addAttribute("donHangInfo", donHangInfo);
                model.addAttribute("danhSachDiaChi", diaChiService.layDanhSach(thongTin.getId()));
                napThongTinBoTro(model, thongTin.getId());
                model.addAttribute("loiValidation", "Thông tin yêu cầu chưa hợp lệ. Vui lòng kiểm tra lại các trường được thông báo đỏ!");
                return "khach-hang/doi-tra/tao-yeu-cau";
            } catch (Exception ex) {
                redirectAttributes.addFlashAttribute("loiTruyCap", ex.getMessage());
                return "redirect:/khach-hang/don-hang/" + maDonHang;
            }
        }

        try {
            req.setMaDonHang(maDonHang);
            YeuCauDoiTra saved = doiTraService.taoYeuCauDoiTra(req, hinhAnhFiles, thongTin.getId(), thongTin.getSoDienThoai());

            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Gửi Yêu cầu Đổi/Trả #" + saved.getMaYeuCauRma() + " thành công! Bộ phận CSKH sẽ liên hệ và xử lý trong vòng 24h.");
            return "redirect:/khach-hang/doi-tra/" + saved.getMaYeuCauRma();

        } catch (IllegalArgumentException | IllegalStateException e) {
            log.warn("Lỗi nghiệp vụ khi tạo RMA: {}", e.getMessage());
            try {
                DonHangDoiTraInfoDto donHangInfo = doiTraService.layThongTinDonHangDeDoiTra(
                        maDonHang, thongTin.getId(), thongTin.getSoDienThoai());
                model.addAttribute("thongTin", thongTin);
                model.addAttribute("donHangInfo", donHangInfo);
                model.addAttribute("danhSachDiaChi", diaChiService.layDanhSach(thongTin.getId()));
                napThongTinBoTro(model, thongTin.getId());
                model.addAttribute("loiNghiepVu", e.getMessage());
                return "khach-hang/doi-tra/tao-yeu-cau";
            } catch (Exception ex) {
                redirectAttributes.addFlashAttribute("loiTruyCap", e.getMessage());
                return "redirect:/khach-hang/don-hang/" + maDonHang;
            }
        } catch (Exception e) {
            log.error("Lỗi hệ thống khi tạo RMA: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("loiTruyCap", "Đã xảy ra lỗi hệ thống: " + e.getMessage());
            return "redirect:/khach-hang/don-hang/" + maDonHang;
        }
    }

    /**
     * Màn hình xem chi tiết tiến trình một Yêu cầu Đổi/Trả (RMA).
     */
    @GetMapping("/doi-tra/{maRma}")
    public String hienThiChiTietYeuCauDoiTra(
            @PathVariable("maRma") String maRma,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        String token = layTokenTuCookie(request);
        if (token == null) {
            redirectAttributes.addFlashAttribute("loiDangNhap", "Vui lòng đăng nhập để xem chi tiết phiếu Đổi/Trả");
            return "redirect:/khach-hang/dang-nhap?redirect=/khach-hang/doi-tra/" + maRma;
        }

        try {
            ThongTinKhachHangResponse thongTin = khachHangService.layThongTinTuTokenChoHauMai(token);

            YeuCauDoiTraDetailDto rmaDetail = doiTraService.layChiTietYeuCauDoiTra(maRma, thongTin.getId());

            model.addAttribute("thongTin", thongTin);
            model.addAttribute("rmaDetail", rmaDetail);
            napThongTinBoTro(model, thongTin.getId());

            return "khach-hang/doi-tra/chi-tiet";

        } catch (IllegalArgumentException e) {
            log.warn("Lỗi truy cập chi tiết RMA #{}: {}", maRma, e.getMessage());
            redirectAttributes.addFlashAttribute("loiTruyCap", e.getMessage());
            return "redirect:/khach-hang/doi-tra";
        } catch (Exception e) {
            log.error("Lỗi phiên đăng nhập khi xem RMA #{}: {}", maRma, e.getMessage());
            redirectAttributes.addFlashAttribute("loiDangNhap", "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại!");
            return "redirect:/khach-hang/dang-nhap";
        }
    }

    /**
     * Khách hàng tự hủy yêu cầu đổi trả khi phiếu đang ở CHO_XU_LY hoặc DA_TIEP_NHAN.
     */
    @org.springframework.web.bind.annotation.PostMapping("/doi-tra/{maRma}/huy")
    public String huyYeuCauDoiTra(@PathVariable("maRma") String maRma,
                                  @org.springframework.web.bind.annotation.RequestParam(value = "lyDoHuy", required = false) String lyDoHuy,
                                  HttpServletRequest request,
                                  RedirectAttributes redirectAttributes) {
        String token = layTokenTuCookie(request);
        if (token == null) {
            return "redirect:/khach-hang/dang-nhap";
        }
        try {
            ThongTinKhachHangResponse thongTin = khachHangService.layThongTinTuTokenChoHauMai(token);
            doiTraService.huyYeuCauDoiTraCuaKhach(maRma, thongTin.getId(), lyDoHuy);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã hủy yêu cầu đổi/trả #" + maRma + " thành công. Đơn hàng của bạn đã được mở khóa lại!");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        } catch (Exception e) {
            log.error("Lỗi khi khách hủy RMA #{}: {}", maRma, e.getMessage());
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không thể hủy yêu cầu đổi/trả lúc này: " + e.getMessage());
        }
        return "redirect:/khach-hang/doi-tra/" + maRma;
    }

    // =========================================================================
    // TIỆN ÍCH HỖ TRỢ
    // =========================================================================

    private void napThongTinBoTro(Model model, Long khachHangId) {
        try {
            model.addAttribute("soLuongYeuThich", sanPhamYeuThichService.demSoLuongYeuThich(khachHangId));
            model.addAttribute("hoiVien", loyaltyHoiVienService.layThongTinHoiVien(khachHangId));
        } catch (Exception ignored) {
        }
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (KhachHangController.COOKIE_TOKEN.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
