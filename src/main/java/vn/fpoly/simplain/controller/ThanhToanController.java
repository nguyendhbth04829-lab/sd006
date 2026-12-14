package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.service.*;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller xử lý màn hình Checkout & Đặt hàng của Khách hàng (US19).
 * - Tiêu chí 1: Tính Tổng tiền = Hàng - Voucher - Điểm + Ship.
 * - Tiêu chí 2: Xác nhận địa chỉ và phương thức thanh toán.
 */
@Slf4j
@Controller
@RequestMapping("/thanh-toan")
@RequiredArgsConstructor
public class ThanhToanController {

    public static final String COOKIE_TOKEN = "jwt_token";
    public static final String COOKIE_CART = "simplain_cart_id";

    private final DonHangService donHangService;
    private final vn.fpoly.simplain.repository.PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final GioHangService gioHangService;
    private final PhuongThucThanhToanService phuongThucThanhToanService;
    private final DiaChiService diaChiService;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final KhachHangService khachHangService;
    private final GiaoDichThanhToanService giaoDichThanhToanService;
    private final vn.fpoly.simplain.service.payment.VNPayService vnPayService;
    private final QuanLyVanDonService quanLyVanDonService;

    @org.springframework.beans.factory.annotation.Value("${simplain.payment.allow-simulation:false}")
    private boolean choPhepGiaLapThanhToan;

    @org.springframework.beans.factory.annotation.Value("${simplain.thanh-toan.cho-phep-gia-lap:true}")
    private boolean choPhepCongSandbox;

    /**
     * Màn hình Thanh toán đơn hàng / Checkout (US19).
     */
    @GetMapping
    public String hienThiTrangThanhToan(
            @RequestParam(name = "diaChiId", required = false) Long diaChiId,
            @RequestParam(name = "bienTheId", required = false) Long bienTheId,
            @RequestParam(name = "soLuong", required = false) Integer soLuong,
            @RequestParam(name = "maVoucher", required = false) String maVoucherTuVi,
            Model model,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        Long khachHangId = layKhachHangIdTuCookie(request);
        if (khachHangId == null) {
            String redirectUrl = "/thanh-toan";
            if (bienTheId != null) {
                redirectUrl += "?bienTheId=" + bienTheId + "&soLuong=" + (soLuong != null ? soLuong : 1);
            }
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Vui lòng đăng nhập để tiến hành thanh toán đơn hàng!");
            return "redirect:/khach-hang/dang-nhap?redirect=" + java.net.URLEncoder.encode(redirectUrl, java.nio.charset.StandardCharsets.UTF_8);
        }
        Long cartIdVangLai = layCartIdVangLaiTuCookie(request);

        // 1. Kiểm tra giỏ hàng hoặc thông tin Mua ngay 1 sản phẩm đang xem
        GioHangResponse gioHang;
        if (bienTheId != null) {
            gioHang = gioHangService.layThongTinMuaNgay(bienTheId, soLuong);
            if (gioHang == null || Boolean.TRUE.equals(gioHang.getGioHangRong())) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Sản phẩm bạn chọn không hợp lệ hoặc đã ngừng kinh doanh!");
                return "redirect:/cua-hang";
            }
        } else {
            gioHang = gioHangService.layThongTinGioHang(khachHangId, cartIdVangLai);
            if (gioHang == null || Boolean.TRUE.equals(gioHang.getGioHangRong())) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Giỏ hàng của bạn đang trống! Hãy thêm sản phẩm trước khi thanh toán.");
                return "redirect:/gio-hang";
            }
        }
        if (Boolean.TRUE.equals(gioHang.getCoSanPhamNgungKinhDoanh())) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Sản phẩm bạn chọn đã ngừng kinh doanh. Vui lòng chọn sản phẩm khác!");
            return bienTheId != null ? "redirect:/cua-hang" : "redirect:/gio-hang";
        }

        // 2. Lấy danh sách cổng thanh toán đang BẬT kích hoạt (loại trừ Tiền mặt tại quầy TIEN_MAT)
        // Sắp xếp nổi bật kiểu napthe.vn: QR Pay -> ShopeePay -> Cổng trực tuyến khác -> COD
        List<PhuongThucThanhToan> dsPhuongThuc = phuongThucThanhToanService.layDanhSachDangKichHoat()
                .stream()
                .filter(pt -> !"TIEN_MAT".equalsIgnoreCase(pt.getMaPhuongThuc()) && !"TAI_QUAY".equalsIgnoreCase(pt.getMaPhuongThuc()))
                .sorted(java.util.Comparator.comparingInt((PhuongThucThanhToan pt) -> {
                    String ma = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().toUpperCase() : "";
                    String loai = pt.getLoaiCong() != null ? pt.getLoaiCong().toUpperCase() : "";
                    if ("QR_PAY".equals(ma) || "VIETQR".equals(loai)) return 1;
                    if (ma.contains("SHOPEE") || "SHOPEEPAY".equals(loai)) return 2;
                    if (Boolean.TRUE.equals(pt.getLaTrucTuyen())) return 3;
                    return 4;
                }).thenComparingLong(pt -> pt.getId() != null ? pt.getId() : 0L))
                .toList();

        // 3. Thông tin địa chỉ & Hội viên (Nếu đã đăng nhập)
        List<DiaChi> dsDiaChi = Collections.emptyList();
        DiaChi diaChiMacDinh = null;
        DiaChi diaChiDuocChon = null;
        BigDecimal soDuCoolcash = BigDecimal.ZERO;
        String hoTenKhach = "";
        String sdtKhach = "";

        if (khachHangId != null) {
            try {
                dsDiaChi = diaChiService.layDanhSach(khachHangId);
                diaChiMacDinh = diaChiService.layDiaChiMacDinh(khachHangId);
                if (diaChiId != null) {
                    try {
                        diaChiDuocChon = diaChiService.layTheoIdVaKhachHang(diaChiId, khachHangId);
                    } catch (Exception ignored) {
                    }
                }
                if (diaChiDuocChon == null) {
                    diaChiDuocChon = diaChiMacDinh;
                }

                HoiVienResponse hoiVien = loyaltyHoiVienService.layThongTinHoiVien(khachHangId);
                if (hoiVien != null && hoiVien.getSoDuCoolcash() != null) {
                    soDuCoolcash = hoiVien.getSoDuCoolcash();
                }
                String token = layTokenTuCookie(request);
                ThongTinKhachHangResponse kh = khachHangService.layThongTinTuToken(token);
                if (kh != null) {
                    hoTenKhach = kh.getHoTen() != null ? kh.getHoTen() : "";
                    sdtKhach = kh.getSoDienThoai() != null ? kh.getSoDienThoai() : "";
                }
            } catch (Exception e) {
                log.warn("Lỗi tải thông tin khách hàng cho checkout: {}", e.getMessage());
            }
        }

        // 4. Khởi tạo đối tượng form Đặt hàng nếu chưa có
        DatHangRequest req = model.containsAttribute("datHangRequest")
                ? (DatHangRequest) model.getAttribute("datHangRequest")
                : new DatHangRequest();
        // Bấm "Áp dụng và thanh toán" từ ví voucher: điền sẵn mã vào ô voucher
        if ((req.getMaVoucher() == null || req.getMaVoucher().isBlank())
                && maVoucherTuVi != null && !maVoucherTuVi.isBlank()) {
            req.setMaVoucher(maVoucherTuVi.trim().toUpperCase());
        }

        if (req.getTenNguoiNhan() == null || req.getTenNguoiNhan().isBlank()) {
            if (diaChiDuocChon != null) {
                req.setTenNguoiNhan(diaChiDuocChon.getTenNguoiNhan());
                req.setSoDienThoaiNhan(diaChiDuocChon.getSoDienThoai());
                req.setTinhThanh(diaChiDuocChon.getTinhThanh());
                req.setQuanHuyen(diaChiDuocChon.getQuanHuyen());
                req.setPhuongXa(diaChiDuocChon.getPhuongXa());
                req.setDiaChiChiTiet(diaChiDuocChon.getDiaChiChiTiet());
                req.setDiaChiGiaoHang(diaChiDuocChon.getDiaChiDayDu());
                req.setDiaChiId(diaChiDuocChon.getId());
            } else {
                req.setTenNguoiNhan(hoTenKhach);
                req.setSoDienThoaiNhan(sdtKhach);
            }
        }
        if (bienTheId != null) {
            req.setBienTheId(bienTheId);
            req.setSoLuong(soLuong != null && soLuong > 0 ? soLuong : 1);
        }

        // 5. Tính toán chi phí ban đầu (Hàng - Voucher - Điểm + Ship).
        // Phí ship chỉ tính khi đã có tỉnh/thành (từ sổ địa chỉ); chưa có địa chỉ thì để trống.
        // Lần đầu tính theo COD (mặc định); trình duyệt sẽ tính lại khi khách đổi phương thức thanh toán.
        boolean laCodBanDau = true;
        if (req.getPhuongThucThanhToanId() != null) {
            PhuongThucThanhToan ptDaChon = phuongThucThanhToanRepository.findById(req.getPhuongThucThanhToanId()).orElse(null);
            if (ptDaChon != null) {
                laCodBanDau = "COD".equalsIgnoreCase(ptDaChon.getMaPhuongThuc()) || !Boolean.TRUE.equals(ptDaChon.getLaTrucTuyen());
            }
        }
        CheckoutTinhTienResponse chiPhiBanDau = donHangService.tinhToanChiPhi(
                gioHang.getTongTienHang(),
                null,
                BigDecimal.ZERO,
                khachHangId,
                req.getTinhThanh(),
                laCodBanDau
        );

        // 5.1. Kiểm tra điều kiện áp dụng COD (Chống gom hàng & Chống bom hàng)
        String sdtKiemTra = (req.getSoDienThoaiNhan() != null && !req.getSoDienThoaiNhan().isBlank())
                ? req.getSoDienThoaiNhan()
                : (diaChiDuocChon != null ? diaChiDuocChon.getSoDienThoai() : sdtKhach);
        KiemTraCodResult codCheck = donHangService.kiemTraDieuKienApDungCod(khachHangId, sdtKiemTra, chiPhiBanDau.getTongThanhToan());
        chiPhiBanDau.setChoPhepCod(codCheck.isChoPhepCod());
        chiPhiBanDau.setLyDoChanCod(codCheck.getLyDoChanCod());

        if (!dsPhuongThuc.isEmpty()) {
            if (req.getPhuongThucThanhToanId() == null) {
                if (codCheck.isChoPhepCod()) {
                    req.setPhuongThucThanhToanId(dsPhuongThuc.get(0).getId());
                } else {
                    // Nếu COD bị chặn, mặc định chọn cổng trực tuyến (Online)
                    PhuongThucThanhToan ptttOnline = dsPhuongThuc.stream()
                            .filter(p -> Boolean.TRUE.equals(p.getLaTrucTuyen()) || !"COD".equalsIgnoreCase(p.getMaPhuongThuc()))
                            .findFirst().orElse(dsPhuongThuc.get(0));
                    req.setPhuongThucThanhToanId(ptttOnline.getId());
                }
            } else if (!codCheck.isChoPhepCod()) {
                // Nếu đang chọn COD nhưng bị chặn, đổi sang cổng Online
                boolean dangChonCod = dsPhuongThuc.stream()
                        .anyMatch(p -> p.getId().equals(req.getPhuongThucThanhToanId()) && ("COD".equalsIgnoreCase(p.getMaPhuongThuc()) || !Boolean.TRUE.equals(p.getLaTrucTuyen())));
                if (dangChonCod) {
                    PhuongThucThanhToan ptttOnline = dsPhuongThuc.stream()
                            .filter(p -> Boolean.TRUE.equals(p.getLaTrucTuyen()) || !"COD".equalsIgnoreCase(p.getMaPhuongThuc()))
                            .findFirst().orElse(null);
                    if (ptttOnline != null) {
                        req.setPhuongThucThanhToanId(ptttOnline.getId());
                    }
                }
            }
        }
        model.addAttribute("datHangRequest", req);

        model.addAttribute("gioHang", gioHang);
        model.addAttribute("dsPhuongThuc", dsPhuongThuc);
        model.addAttribute("dsDiaChi", dsDiaChi);
        model.addAttribute("diaChiMacDinh", diaChiMacDinh);
        model.addAttribute("soDuCoolcash", soDuCoolcash);
        model.addAttribute("chiPhi", chiPhiBanDau);
        model.addAttribute("daDangNhap", khachHangId != null);

        return "khach-hang/thanh-toan";
    }

    /**
     * API tính toán chi phí Checkout động qua AJAX khi nhập Voucher hoặc đổi điểm Coolcash (US19).
     */
    @PostMapping("/tinh-phi")
    @ResponseBody
    public ResponseEntity<CheckoutTinhTienResponse> tinhPhiDong(
            @RequestParam(name = "maVoucher", required = false) String maVoucher,
            @RequestParam(name = "soDiemCoolcash", required = false) BigDecimal soDiemCoolcash,
            @RequestParam(name = "bienTheId", required = false) Long bienTheId,
            @RequestParam(name = "soLuong", required = false) Integer soLuong,
            @RequestParam(name = "tinhThanh", required = false) String tinhThanh,
            @RequestParam(name = "phuongThucThanhToanId", required = false) Long phuongThucThanhToanId,
            HttpServletRequest request) {

        Long khachHangId = layKhachHangIdTuCookie(request);
        Long cartIdVangLai = layCartIdVangLaiTuCookie(request);

        GioHangResponse gioHang;
        if (bienTheId != null) {
            gioHang = gioHangService.layThongTinMuaNgay(bienTheId, soLuong);
        } else {
            gioHang = gioHangService.layThongTinGioHang(khachHangId, cartIdVangLai);
        }
        BigDecimal tongTienHang = (gioHang != null) ? gioHang.getTongTienHang() : BigDecimal.ZERO;

        boolean laCod = true;
        if (phuongThucThanhToanId != null) {
            PhuongThucThanhToan pt = phuongThucThanhToanRepository.findById(phuongThucThanhToanId).orElse(null);
            if (pt != null) {
                laCod = "COD".equalsIgnoreCase(pt.getMaPhuongThuc()) || !Boolean.TRUE.equals(pt.getLaTrucTuyen());
            }
        }

        CheckoutTinhTienResponse response = donHangService.tinhToanChiPhi(
                tongTienHang,
                maVoucher,
                soDiemCoolcash,
                khachHangId,
                tinhThanh,
                laCod
        );

        // Kiểm tra điều kiện COD động theo số tiền mới và thông tin khách hàng
        String sdtKhach = "";
        if (khachHangId != null) {
            try {
                String token = layTokenTuCookie(request);
                ThongTinKhachHangResponse kh = khachHangService.layThongTinTuToken(token);
                if (kh != null && kh.getSoDienThoai() != null) {
                    sdtKhach = kh.getSoDienThoai();
                }
            } catch (Exception ignored) {
            }
        }
        KiemTraCodResult codCheck = donHangService.kiemTraDieuKienApDungCod(khachHangId, sdtKhach, response.getTongThanhToan());
        response.setChoPhepCod(codCheck.isChoPhepCod());
        response.setLyDoChanCod(codCheck.getLyDoChanCod());

        return ResponseEntity.ok(response);
    }

    /**
     * Tiếp nhận form submit Đặt hàng / Checkout (US19).
     */
    @PostMapping("/dat-hang")
    public String datHang(
            @Valid @ModelAttribute("datHangRequest") DatHangRequest request,
            BindingResult result,
            HttpServletRequest httpRequest,
            RedirectAttributes redirectAttributes) {

        Long khachHangId = layKhachHangIdTuCookie(httpRequest);
        if (khachHangId == null) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Vui lòng đăng nhập để tiến hành đặt hàng!");
            return "redirect:/khach-hang/dang-nhap?redirect=/thanh-toan";
        }
        Long cartIdVangLai = layCartIdVangLaiTuCookie(httpRequest);

        String redirectOnError = "/thanh-toan";
        if (request.getBienTheId() != null) {
            redirectOnError += "?bienTheId=" + request.getBienTheId() + "&soLuong=" + (request.getSoLuong() != null ? request.getSoLuong() : 1);
        }

        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.datHangRequest", result);
            redirectAttributes.addFlashAttribute("datHangRequest", request);
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Vui lòng kiểm tra lại thông tin nhận hàng!");
            return "redirect:" + redirectOnError;
        }

        try {
            DonHang donHangMoi = donHangService.taoDonHangTuGioHang(khachHangId, cartIdVangLai, request);

            // Kiểm tra nếu là cổng thanh toán trực tuyến (QR Pay / ShopeePay / VNPay / MoMo / ZaloPay) thì chuyển sang màn hình QR / Thanh toán trực tuyến (US20)
            PhuongThucThanhToan pttt = donHangMoi.getPhuongThucThanhToan();
            String maPt = pttt != null && pttt.getMaPhuongThuc() != null ? pttt.getMaPhuongThuc().toUpperCase() : "";
            String loaiCong = pttt != null && pttt.getLoaiCong() != null ? pttt.getLoaiCong().toUpperCase() : "";
            boolean laTrucTuyen = pttt != null && (Boolean.TRUE.equals(pttt.getLaTrucTuyen())
                    || maPt.contains("VNPAY") || maPt.contains("MOMO")
                    || maPt.contains("ZALO") || maPt.contains("SHOPEE")
                    || maPt.contains("QR_PAY") || maPt.contains("VIETQR")
                    || "VIETQR".equals(loaiCong) || "SHOPEEPAY".equals(loaiCong));

            if (laTrucTuyen) {
                return "redirect:/thanh-toan/qr/" + donHangMoi.getMaDonHang();
            }

            return "redirect:/thanh-toan/thanh-cong/" + donHangMoi.getMaDonHang();
        } catch (Exception e) {
            log.error("Lỗi khi tạo đơn hàng: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("datHangRequest", request);
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            return "redirect:" + redirectOnError;
        }
    }

    /**
     * Màn hình Quét mã QR thanh toán Cổng trực tuyến VNPay / MoMo / ZaloPay (US20 - Tiêu chí 1).
     */
    @GetMapping("/qr/{maDonHang}")
    public String hienThiManHinhQR(
            @PathVariable("maDonHang") String maDonHang,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Bạn không có quyền truy cập giao dịch của đơn hàng này!");
                return "redirect:/khach-hang/dang-nhap?redirect=/thanh-toan/qr/" + maDonHang;
            }
            if (donHang.isDaThanhToan()) {
                return "redirect:/thanh-toan/thanh-cong/" + donHang.getMaDonHang();
            }
            boolean vuaTuDongHuy = quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId());
            if (vuaTuDongHuy) {
                donHang = donHangService.layTheoMaDonHang(maDonHang);
            }
            String maTt = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : "";
            if ("DA_HUY".equalsIgnoreCase(maTt)) {
                String lyDoHuy = "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến.";
                redirectAttributes.addFlashAttribute("thongBaoLoi", lyDoHuy);
                return "redirect:/thanh-toan/that-bai/" + donHang.getMaDonHang()
                        + "?lyDo=" + java.net.URLEncoder.encode(lyDoHuy, java.nio.charset.StandardCharsets.UTF_8);
            }
            vn.fpoly.simplain.dto.PaymentUrlResponse paymentInfo = giaoDichThanhToanService.taoUrlThanhToanVaQr(donHang, request);
            long soGiayConLai = quanLyVanDonService.tinhSoGiayConLaiThanhToan(donHang);

            boolean laUrlNoiBo = paymentInfo.getPaymentUrl() != null && paymentInfo.getPaymentUrl().startsWith("/");
            boolean laVnpayDemo = "VNPAY".equalsIgnoreCase(paymentInfo.getLoaiCong())
                    && paymentInfo.getPaymentUrl() != null
                    && paymentInfo.getPaymentUrl().contains("vnp_TmnCode=SIMPLAIN01");
            boolean dungCongSandboxChinh = choPhepCongSandbox
                    && paymentInfo.getSandboxGatewayUrl() != null
                    && (laUrlNoiBo || laVnpayDemo || "VNPAY".equalsIgnoreCase(paymentInfo.getLoaiCong())
                    || "MOMO".equalsIgnoreCase(paymentInfo.getLoaiCong())
                    || "ZALOPAY".equalsIgnoreCase(paymentInfo.getLoaiCong())
                    || "SHOPEEPAY".equalsIgnoreCase(paymentInfo.getLoaiCong())
                    || "VIETQR".equalsIgnoreCase(paymentInfo.getLoaiCong()));

            model.addAttribute("donHang", donHang);
            model.addAttribute("paymentInfo", paymentInfo);
            model.addAttribute("soGiayConLai", soGiayConLai);
            model.addAttribute("dsCongTrucTuyen", layDanhSachCongTrucTuyenDangBat());
            model.addAttribute("choPhepGiaLapThanhToan", choPhepGiaLapThanhToan);
            model.addAttribute("choPhepCongSandbox", choPhepCongSandbox);
            model.addAttribute("dungCongSandboxChinh", dungCongSandboxChinh);
            return "khach-hang/thanh-toan-qr";
        } catch (Exception e) {
            log.error("Lỗi khi tạo mã QR thanh toán cho đơn #{}: {}", maDonHang, e.getMessage());
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không thể tạo mã QR thanh toán: " + e.getMessage());
            return "redirect:/gio-hang";
        }
    }

    /**
     * Đổi sang cổng thanh toán trực tuyến khác (VNPay / MoMo / ZaloPay) cho đơn chưa thanh toán.
     */
    @PostMapping("/doi-cong/{maDonHang}")
    public String doiCongThanhToan(
            @PathVariable("maDonHang") String maDonHang,
            @RequestParam("phuongThucThanhToanId") Long phuongThucThanhToanId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Bạn không có quyền thay đổi phương thức thanh toán của đơn hàng này!");
                return "redirect:/khach-hang/dang-nhap?redirect=/thanh-toan/qr/" + maDonHang;
            }
            if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId())
                    || (donHang.getTrangThaiDonHang() != null && "DA_HUY".equalsIgnoreCase(donHang.getTrangThaiDonHang().getMaTrangThai()))) {
                String lyDoHuy = "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến.";
                redirectAttributes.addFlashAttribute("thongBaoLoi", lyDoHuy);
                return "redirect:/thanh-toan/that-bai/" + maDonHang
                        + "?lyDo=" + java.net.URLEncoder.encode(lyDoHuy, java.nio.charset.StandardCharsets.UTF_8);
            }
            giaoDichThanhToanService.doiCongThanhToan(donHang, phuongThucThanhToanId);
            return "redirect:/thanh-toan/qr/" + maDonHang;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            return "redirect:/thanh-toan/qr/" + maDonHang;
        }
    }

    /**
     * Màn hình Gateway VNPay Sandbox nội bộ (chỉ mở cho đúng chủ đơn đang chờ thanh toán khi bật cấu hình sandbox).
     */
    @GetMapping("/vnpay-gateway")
    public String hienThiVNPayGateway(
            @RequestParam(name = "txnRef", required = false) String txnRef,
            @RequestParam(name = "amount", required = false) Long amount,
            @RequestParam(name = "maDonHang", required = false) String maDonHang,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        DonHang donHang = kiemTraVaLayDonChoCongSandbox(maDonHang, request, redirectAttributes);
        if (donHang == null) {
            return "redirect:/gio-hang";
        }
        long soTienThat = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
        model.addAttribute("txnRef", txnRef != null ? txnRef : "");
        model.addAttribute("amount", soTienThat);
        model.addAttribute("maDonHang", donHang.getMaDonHang());
        return "khach-hang/vnpay-gateway";
    }

    /**
     * Tiếp nhận xác nhận từ màn hình Gateway Sandbox nội bộ (VNPay/MoMo/ZaloPay) và chuyển hướng qua Return URL đã ký hợp lệ.
     */
    @PostMapping("/sandbox-xac-nhan")
    public Object xacNhanSandboxGateway(
            @RequestParam("cong") String cong,
            @RequestParam("maDonHang") String maDonHang,
            @RequestParam(name = "maGiaoDich", required = false) String maGiaoDich,
            @RequestParam(name = "thanhCong", defaultValue = "true") boolean thanhCong,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        if (!choPhepCongSandbox) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "Chức năng cổng thanh toán thử nghiệm đã bị tắt để đảm bảo an toàn giao dịch!"
            ));
        }
        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                return ResponseEntity.status(403).body(Map.of(
                        "success", false,
                        "message", "Bạn không có quyền xác nhận thanh toán cho đơn hàng này!"
                ));
            }
            if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId())
                    || (donHang.getTrangThaiDonHang() != null && "DA_HUY".equalsIgnoreCase(donHang.getTrangThaiDonHang().getMaTrangThai()))) {
                String lyDoHuy = "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến.";
                redirectAttributes.addFlashAttribute("thongBaoLoi", lyDoHuy);
                return "redirect:/thanh-toan/that-bai/" + maDonHang
                        + "?lyDo=" + java.net.URLEncoder.encode(lyDoHuy, java.nio.charset.StandardCharsets.UTF_8);
            }
            String scheme = request.getScheme();
            String serverName = request.getServerName();
            int serverPort = request.getServerPort();
            String baseUrl = scheme + "://" + serverName + (serverPort == 80 || serverPort == 443 ? "" : ":" + serverPort);
            String signedReturnUrl = giaoDichThanhToanService.taoUrlReturnSandboxHopLe(cong, maDonHang, maGiaoDich, baseUrl, thanhCong);
            return "redirect:" + signedReturnUrl;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không thể xử lý cổng thử nghiệm: " + e.getMessage());
            return "redirect:/thanh-toan/that-bai/" + maDonHang;
        }
    }

    /**
     * Tiếp nhận Return URL từ cổng VNPay sau khi khách hàng hoàn tất hoặc hủy thanh toán (US20 - Tiêu chí 2).
     */
    @GetMapping("/vnpay-return")
    public String xuLyReturnVNPay(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes) {

        String vnpTxnRef = allParams.get("vnp_TxnRef");
        String responseCode = allParams.get("vnp_ResponseCode");
        String maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(vnpTxnRef);

        log.info("Khách hàng quay lại từ VNPay: TxnRef = {}, maDonHang = {}, ResponseCode = {}", vnpTxnRef, maDonHang, responseCode);

        boolean thanhCong = giaoDichThanhToanService.xuLyReturnVNPay(allParams);
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy đơn hàng tương ứng với giao dịch VNPay!");
            return "redirect:/gio-hang";
        }
        if (thanhCong) {
            return "redirect:/thanh-toan/thanh-cong/" + maDonHang;
        } else {
            String thongBaoLoi = "00".equals(responseCode)
                    ? "Xác thực chữ ký hoặc số tiền giao dịch VNPay không hợp lệ!"
                    : vnPayService.giaiMaLoiVNPay(responseCode);
            redirectAttributes.addFlashAttribute("thongBaoLoi", thongBaoLoi);
            return "redirect:/thanh-toan/that-bai/" + maDonHang + "?lyDo=" + java.net.URLEncoder.encode(thongBaoLoi, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /**
     * Màn hình Gateway Ví MoMo Sandbox (mở cho đúng chủ đơn đang chờ thanh toán khi bật cấu hình sandbox).
     */
    @GetMapping("/momo-gateway")
    public String hienThiMoMoGateway(
            @RequestParam(name = "orderId", required = false) String orderId,
            @RequestParam(name = "amount", required = false) Long amount,
            @RequestParam(name = "maDonHang", required = false) String maDonHang,
            @RequestParam(name = "returnUrl", required = false) String returnUrl,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        DonHang donHang = kiemTraVaLayDonChoCongSandbox(maDonHang, request, redirectAttributes);
        if (donHang == null) {
            return "redirect:/gio-hang";
        }
        long soTienThat = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
        model.addAttribute("orderId", orderId != null ? orderId : "");
        model.addAttribute("amount", soTienThat);
        model.addAttribute("maDonHang", donHang.getMaDonHang());
        model.addAttribute("returnUrl", returnUrl != null ? returnUrl : "/");
        return "khach-hang/momo-gateway";
    }

    /**
     * Tiếp nhận Return URL từ ví MoMo: Bắt buộc xác thực chữ ký HMAC-SHA256 & số tiền (US20 - Tiêu chí 2).
     */
    @GetMapping("/momo-return")
    public String xuLyReturnMoMo(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes) {

        String orderId = allParams.get("orderId");
        String resultCode = allParams.get("resultCode");
        String message = allParams.getOrDefault("message", "Thanh toán qua MoMo không thành công!");
        String maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(orderId);
        if (maDonHang == null || maDonHang.isBlank()) {
            maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(allParams.get("maDonHang"));
        }

        log.info("Khách hàng quay lại từ MoMo: OrderId = {}, ResultCode = {}, maDonHang = {}", orderId, resultCode, maDonHang);

        boolean thanhCong = giaoDichThanhToanService.xuLyReturnMoMo(allParams);
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy đơn hàng tương ứng với giao dịch MoMo!");
            return "redirect:/gio-hang";
        }

        if (thanhCong) {
            return "redirect:/thanh-toan/thanh-cong/" + maDonHang;
        } else {
            String lyDo = "0".equals(resultCode)
                    ? "Xác thực chữ ký hoặc số tiền giao dịch MoMo không hợp lệ!"
                    : message;
            redirectAttributes.addFlashAttribute("thongBaoLoi", lyDo);
            return "redirect:/thanh-toan/that-bai/" + maDonHang + "?lyDo=" + java.net.URLEncoder.encode(lyDo, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /**
     * Màn hình Gateway Ví ZaloPay Sandbox (mở cho đúng chủ đơn đang chờ thanh toán khi bật cấu hình sandbox).
     */
    @GetMapping("/zalopay-gateway")
    public String hienThiZaloPayGateway(
            @RequestParam(name = "apptransid", required = false) String apptransid,
            @RequestParam(name = "amount", required = false) Long amount,
            @RequestParam(name = "maDonHang", required = false) String maDonHang,
            @RequestParam(name = "returnUrl", required = false) String returnUrl,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        DonHang donHang = kiemTraVaLayDonChoCongSandbox(maDonHang, request, redirectAttributes);
        if (donHang == null) {
            return "redirect:/gio-hang";
        }
        long soTienThat = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
        model.addAttribute("apptransid", apptransid != null ? apptransid : "");
        model.addAttribute("amount", soTienThat);
        model.addAttribute("maDonHang", donHang.getMaDonHang());
        model.addAttribute("returnUrl", returnUrl != null ? returnUrl : "/");
        return "khach-hang/zalopay-gateway";
    }

    /**
     * Tiếp nhận Return URL từ cổng ví ZaloPay: Bắt buộc xác thực checksum HMAC-SHA256 & số tiền (US20).
     */
    @GetMapping("/zalopay-return")
    public String xuLyReturnZaloPay(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes) {

        String appTransId = allParams.get("apptransid");
        String status = allParams.getOrDefault("status", "");
        String maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(appTransId);
        if (maDonHang == null || maDonHang.isBlank()) {
            maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(allParams.get("maDonHang"));
        }

        log.info("Khách hàng quay lại từ ZaloPay: apptransid = {}, maDonHang = {}, status = {}", appTransId, maDonHang, status);

        boolean thanhCong = giaoDichThanhToanService.xuLyReturnZaloPay(allParams);
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy đơn hàng tương ứng với giao dịch ZaloPay!");
            return "redirect:/gio-hang";
        }

        if (thanhCong) {
            return "redirect:/thanh-toan/thanh-cong/" + maDonHang;
        } else {
            String loi = "1".equals(status)
                    ? "Xác thực chữ ký hoặc số tiền giao dịch ZaloPay không hợp lệ!"
                    : "Thanh toán ZaloPay không thành công hoặc đã bị hủy.";
            redirectAttributes.addFlashAttribute("thongBaoLoi", loi);
            return "redirect:/thanh-toan/that-bai/" + maDonHang + "?lyDo=" + java.net.URLEncoder.encode(loi, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /**
     * Màn hình Gateway Ví ShopeePay Sandbox (kiểu napthe.vn).
     */
    @GetMapping("/shopeepay-gateway")
    public String hienThiShopeePayGateway(
            @RequestParam(name = "orderId", required = false) String orderId,
            @RequestParam(name = "amount", required = false) Long amount,
            @RequestParam(name = "maDonHang", required = false) String maDonHang,
            @RequestParam(name = "returnUrl", required = false) String returnUrl,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        DonHang donHang = kiemTraVaLayDonChoCongSandbox(maDonHang, request, redirectAttributes);
        if (donHang == null) {
            return "redirect:/gio-hang";
        }
        PaymentUrlResponse paymentInfo = giaoDichThanhToanService.taoUrlThanhToanVaQr(donHang, request);
        long soTienThat = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
        model.addAttribute("orderId", orderId != null && !orderId.isBlank() ? orderId : paymentInfo.getMaGiaoDichNoiBo());
        model.addAttribute("amount", soTienThat);
        model.addAttribute("maDonHang", donHang.getMaDonHang());
        model.addAttribute("qrCodeUrl", paymentInfo.getQrCodeUrl());
        model.addAttribute("paymentInfo", paymentInfo);
        model.addAttribute("returnUrl", returnUrl != null ? returnUrl : "/");
        model.addAttribute("soGiayConLai", quanLyVanDonService.tinhSoGiayConLaiThanhToan(donHang));
        return "khach-hang/shopeepay-gateway";
    }

    /**
     * Tiếp nhận Return URL từ Ví ShopeePay: Bắt buộc xác thực chữ ký HMAC-SHA256 & số tiền.
     */
    @GetMapping("/shopeepay-return")
    public String xuLyReturnShopeePay(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes) {

        String orderId = allParams.get("orderId");
        String resultCode = allParams.get("resultCode");
        String message = allParams.getOrDefault("message", "Thanh toán qua Ví ShopeePay không thành công!");
        String maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(orderId);
        if (maDonHang == null || maDonHang.isBlank()) {
            maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(allParams.get("maDonHang"));
        }

        log.info("Khách hàng quay lại từ ShopeePay: OrderId = {}, ResultCode = {}, maDonHang = {}", orderId, resultCode, maDonHang);

        boolean thanhCong = giaoDichThanhToanService.xuLyReturnShopeePay(allParams);
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy đơn hàng tương ứng với giao dịch ShopeePay!");
            return "redirect:/gio-hang";
        }

        if (thanhCong) {
            return "redirect:/thanh-toan/thanh-cong/" + maDonHang;
        } else {
            String lyDo = "0".equals(resultCode)
                    ? "Xác thực chữ ký hoặc số tiền giao dịch ShopeePay không hợp lệ!"
                    : message;
            redirectAttributes.addFlashAttribute("thongBaoLoi", lyDo);
            return "redirect:/thanh-toan/that-bai/" + maDonHang + "?lyDo=" + java.net.URLEncoder.encode(lyDo, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /**
     * Màn hình Gateway QR Pay / VietQR Sandbox nội bộ (hiển thị VietQR thật + xác nhận Sandbox trên localhost).
     */
    @GetMapping("/qrpay-gateway")
    public String hienThiQrPayGateway(
            @RequestParam(name = "txnRef", required = false) String txnRef,
            @RequestParam(name = "amount", required = false) Long amount,
            @RequestParam(name = "maDonHang", required = false) String maDonHang,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        DonHang donHang = kiemTraVaLayDonChoCongSandbox(maDonHang, request, redirectAttributes);
        if (donHang == null) {
            return "redirect:/gio-hang";
        }
        PaymentUrlResponse paymentInfo = giaoDichThanhToanService.taoUrlThanhToanVaQr(donHang, request);
        long soTienThat = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan().longValue() : 0L;
        model.addAttribute("txnRef", txnRef != null && !txnRef.isBlank() ? txnRef : paymentInfo.getMaGiaoDichNoiBo());
        model.addAttribute("amount", soTienThat);
        model.addAttribute("maDonHang", donHang.getMaDonHang());
        model.addAttribute("donHang", donHang);
        model.addAttribute("paymentInfo", paymentInfo);
        model.addAttribute("soGiayConLai", quanLyVanDonService.tinhSoGiayConLaiThanhToan(donHang));
        return "khach-hang/qrpay-gateway";
    }

    /**
     * Tiếp nhận Return URL từ cổng QR Pay Sandbox: Xác thực HMAC-SHA256 & số tiền.
     */
    @GetMapping("/qrpay-return")
    public String xuLyReturnQrPay(
            @RequestParam Map<String, String> allParams,
            RedirectAttributes redirectAttributes) {

        String txnRef = allParams.get("txnRef");
        String resultCode = allParams.get("resultCode");
        String message = allParams.getOrDefault("message", "Thanh toán QR Pay chưa hoàn tất!");
        String maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(txnRef);
        if (maDonHang == null || maDonHang.isBlank()) {
            maDonHang = giaoDichThanhToanService.timMaDonHangTuMaGiaoDich(allParams.get("maDonHang"));
        }

        boolean thanhCong = giaoDichThanhToanService.xuLyReturnQrPay(allParams);
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy đơn hàng tương ứng với giao dịch QR Pay!");
            return "redirect:/gio-hang";
        }

        if (thanhCong) {
            return "redirect:/thanh-toan/thanh-cong/" + maDonHang;
        } else {
            String lyDo = "0".equals(resultCode)
                    ? "Xác thực chữ ký hoặc số tiền giao dịch QR Pay không hợp lệ!"
                    : message;
            redirectAttributes.addFlashAttribute("thongBaoLoi", lyDo);
            return "redirect:/thanh-toan/that-bai/" + maDonHang + "?lyDo=" + java.net.URLEncoder.encode(lyDo, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /**
     * Trang thông báo Thanh toán thất bại hoặc Người dùng hủy giao dịch (US20).
     */
    @GetMapping("/that-bai/{maDonHang}")
    public String hienThiThanhToanThatBai(
            @PathVariable("maDonHang") String maDonHang,
            @RequestParam(name = "lyDo", required = false) String lyDo,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Bạn không có quyền xem thông tin đơn hàng này!");
                return "redirect:/khach-hang/dang-nhap?redirect=/thanh-toan/that-bai/" + maDonHang;
            }
            if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId())) {
                donHang = donHangService.layTheoMaDonHang(maDonHang);
            }
            boolean daBiHuy = donHang.getTrangThaiDonHang() != null
                    && "DA_HUY".equalsIgnoreCase(donHang.getTrangThaiDonHang().getMaTrangThai());
            long soGiayConLai = quanLyVanDonService.tinhSoGiayConLaiThanhToan(donHang);
            String lyDoHienThi = (lyDo != null && !lyDo.isBlank())
                    ? lyDo
                    : (daBiHuy
                    ? "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến."
                    : "Giao dịch thanh toán chưa hoàn tất!");
            model.addAttribute("donHang", donHang);
            model.addAttribute("lyDo", lyDoHienThi);
            model.addAttribute("daBiHuy", daBiHuy);
            model.addAttribute("soGiayConLai", soGiayConLai);
            model.addAttribute("dsCongTrucTuyen", layDanhSachCongTrucTuyenDangBat());
            return "khach-hang/thanh-toan-that-bai";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy thông tin đơn hàng #" + maDonHang);
            return "redirect:/gio-hang";
        }
    }

    /**
     * API Polling kiểm tra trạng thái thanh toán của đơn hàng (AJAX gọi định kỳ trên trang QR) (US20).
     */
    @GetMapping("/kiem-tra-trang-thai/{maDonHang}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> kiemTraTrangThai(
            @PathVariable("maDonHang") String maDonHang,
            HttpServletRequest request) {
        DonHang donHang;
        try {
            donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                return ResponseEntity.status(403).body(Map.of(
                        "error", "Bạn không có quyền kiểm tra trạng thái đơn hàng này!"
                ));
            }
        } catch (Exception e) {
            return ResponseEntity.status(404).body(Map.of("error", "Không tìm thấy đơn hàng!"));
        }

        boolean vuaHuyQuaHan = quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId());
        if (vuaHuyQuaHan) {
            donHang = donHangService.layTheoMaDonHang(maDonHang);
        }
        String maTt = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : "";
        boolean daHuy = vuaHuyQuaHan || "DA_HUY".equalsIgnoreCase(maTt);
        long soGiayConLai = quanLyVanDonService.tinhSoGiayConLaiThanhToan(donHang);

        String trangThai = giaoDichThanhToanService.kiemTraTrangThaiDonHang(maDonHang);
        if (daHuy) {
            trangThai = GiaoDichThanhToanService.TRANG_THAI_DA_HUY;
        }
        String lyDoHuy = "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến.";

        Map<String, Object> res = new HashMap<>();
        res.put("maDonHang", maDonHang);
        res.put("trangThai", trangThai);
        res.put("daThanhCong", "THANH_CONG".equals(trangThai) || donHang.isDaThanhToan());
        res.put("daHuy", daHuy);
        res.put("hetHan", daHuy || soGiayConLai <= 0);
        res.put("soGiayConLai", soGiayConLai);
        res.put("redirectUrl", "/thanh-toan/thanh-cong/" + maDonHang);
        res.put("redirectThatBaiUrl", "/thanh-toan/that-bai/" + maDonHang
                + "?lyDo=" + java.net.URLEncoder.encode(lyDoHuy, java.nio.charset.StandardCharsets.UTF_8));
        return ResponseEntity.ok(res);
    }

    /**
     * API Giả lập thanh toán thành công tức thì (Tắt mặc định qua simplain.payment.allow-simulation=false).
     */
    @PostMapping("/gia-lap-thanh-cong/{maDonHang}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> giaLapThanhCong(
            @PathVariable("maDonHang") String maDonHang,
            HttpServletRequest request) {
        if (!choPhepGiaLapThanhToan) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "Chức năng giả lập thanh toán đã bị tắt để đảm bảo an toàn giao dịch!"
            ));
        }
        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                return ResponseEntity.status(403).body(Map.of(
                        "success", false,
                        "message", "Bạn không có quyền xác nhận thanh toán cho đơn hàng này!"
                ));
            }
            giaoDichThanhToanService.giaLapThanhToanThanhCong(maDonHang);
            Map<String, Object> res = new HashMap<>();
            res.put("success", true);
            res.put("redirectUrl", "/thanh-toan/thanh-cong/" + maDonHang);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(err);
        }
    }

    /**
     * Trang thông báo Đặt hàng thành công & Chi tiết hóa đơn (US19).
     */
    @GetMapping("/thanh-cong/{maDonHang}")
    public String hienThiDatHangThanhCong(
            @PathVariable("maDonHang") String maDonHang,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang);
            if (khongCoQuyenXemDonHang(donHang, request)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Bạn không có quyền xem thông tin đơn hàng này!");
                return "redirect:/khach-hang/dang-nhap?redirect=/thanh-toan/thanh-cong/" + maDonHang;
            }
            List<ChiTietDonHang> danhSachChiTiet = donHangService.layChiTietTheoDonHangId(donHang.getId());

            model.addAttribute("donHang", donHang);
            model.addAttribute("danhSachChiTiet", danhSachChiTiet);
            return "khach-hang/dat-hang-thanh-cong";
        } catch (Exception e) {
            log.error("Không tìm thấy đơn hàng #{}: {}", maDonHang, e.getMessage());
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy thông tin đơn hàng #" + maDonHang);
            return "redirect:/gio-hang";
        }
    }

    private boolean khongCoQuyenXemDonHang(DonHang donHang, HttpServletRequest request) {
        if (donHang == null) {
            return true;
        }
        // Đơn hàng gắn với tài khoản khách hàng bắt buộc phải đúng chủ đơn mới được xem/truy vấn
        if (donHang.getKhachHang() != null && donHang.getKhachHang().getId() != null) {
            Long khachHangId = layKhachHangIdTuCookie(request);
            return khachHangId == null || !khachHangId.equals(donHang.getKhachHang().getId());
        }
        return false;
    }

    private List<PhuongThucThanhToan> layDanhSachCongTrucTuyenDangBat() {
        return phuongThucThanhToanService.layDanhSachDangKichHoat()
                .stream()
                .filter(pt -> {
                    String ma = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().toUpperCase() : "";
                    return Boolean.TRUE.equals(pt.getLaTrucTuyen())
                            && !"COD".equals(ma)
                            && !"TIEN_MAT".equals(ma)
                            && !"TAI_QUAY".equals(ma);
                })
                .toList();
    }

    private DonHang kiemTraVaLayDonChoCongSandbox(
            String maDonHang,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        if (!choPhepCongSandbox) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Cổng giả lập Sandbox hiện đang tắt vì lý do bảo mật!");
            return null;
        }
        if (maDonHang == null || maDonHang.isBlank()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Thiếu mã đơn hàng để mở cổng thanh toán!");
            return null;
        }
        try {
            DonHang donHang = donHangService.layTheoMaDonHang(maDonHang.trim());
            if (khongCoQuyenXemDonHang(donHang, request)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Bạn không có quyền thanh toán đơn hàng này!");
                return null;
            }
            if (donHang.isDaThanhToan()) {
                redirectAttributes.addFlashAttribute("thongBaoLoi", "Đơn hàng #" + donHang.getMaDonHang() + " đã được thanh toán!");
                return null;
            }
            if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(donHang.getId())
                    || (donHang.getTrangThaiDonHang() != null && "DA_HUY".equalsIgnoreCase(donHang.getTrangThaiDonHang().getMaTrangThai()))) {
                redirectAttributes.addFlashAttribute("thongBaoLoi",
                        "Đơn hàng #" + donHang.getMaDonHang() + " đã tự động hủy do quá 15 phút chưa thanh toán trực tuyến!");
                return null;
            }
            return donHang;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy thông tin đơn hàng #" + maDonHang + "!");
            return null;
        }
    }

    // ==========================================
    // CÁC HÀM TIỆN ÍCH HỖ TRỢ XÁC THỰC VÀ COOKIE
    // ==========================================

    private Long layKhachHangIdTuCookie(HttpServletRequest request) {
        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                ThongTinKhachHangResponse thongTin = khachHangService.layThongTinTuToken(token);
                return thongTin != null ? thongTin.getId() : null;
            } catch (Exception e) {
                return null;
            }
        }

        try {
            jakarta.servlet.http.HttpSession session = request.getSession(false);
            if (session != null) {
                Object obj = session.getAttribute("khachHangHienTai");
                if (obj instanceof vn.fpoly.simplain.dto.XacThucResponse xt) {
                    return xt.getId();
                } else if (obj instanceof vn.fpoly.simplain.dto.ThongTinKhachHangResponse tt) {
                    return tt.getId();
                } else if (obj instanceof vn.fpoly.simplain.entity.KhachHang kh) {
                    return kh.getId();
                }
                Object khIdObj = session.getAttribute("khach_hang_id");
                if (khIdObj instanceof Long id) {
                    return id;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private Long layCartIdVangLaiTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_CART.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                try {
                    return Long.parseLong(cookie.getValue().trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_TOKEN.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
