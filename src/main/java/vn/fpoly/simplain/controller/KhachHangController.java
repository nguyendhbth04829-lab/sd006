package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.DangKyRequest;
import vn.fpoly.simplain.dto.DangNhapRequest;
import vn.fpoly.simplain.dto.XacNhanDoiMatKhauRequest;
import vn.fpoly.simplain.dto.XacThucResponse;
import vn.fpoly.simplain.dto.YeuCauQuenMatKhauRequest;
import vn.fpoly.simplain.service.KhachHangService;
import vn.fpoly.simplain.service.QuenMatKhauService;

/**
 * Controller MVC xử lý xác thực tài khoản Khách hàng (Đăng ký, Đăng nhập, Đăng xuất, Quên mật khẩu OTP).
 */
@Controller
@RequestMapping("/khach-hang")
public class KhachHangController {

    public static final String COOKIE_TOKEN = "jwt_token";

    private final KhachHangService khachHangService;
    private final QuenMatKhauService quenMatKhauService;

    @Autowired
    public KhachHangController(KhachHangService khachHangService,
                               @Autowired(required = false) QuenMatKhauService quenMatKhauService) {
        this.khachHangService = khachHangService;
        this.quenMatKhauService = quenMatKhauService;
    }

    /**
     * Màn hình đăng nhập khách hàng.
     */
    @GetMapping("/dang-nhap")
    public String hienThiDangNhap(@RequestParam(value = "redirect", required = false) String redirect,
                                  Model model,
                                  HttpServletRequest request) {
        String safeRedirect = chuanHoaRedirectAnToan(redirect);
        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                khachHangService.layThongTinTuToken(token);
                return "redirect:" + (safeRedirect != null ? safeRedirect : "/khach-hang/thong-tin");
            } catch (Exception ignored) {
            }
        }

        if (!model.containsAttribute("dangNhapRequest")) {
            model.addAttribute("dangNhapRequest", new DangNhapRequest());
        }
        if (safeRedirect != null) {
            model.addAttribute("redirectUrl", safeRedirect);
        }
        return "khach-hang/dang-nhap";
    }

    /**
     * Xử lý gửi form đăng nhập từ giao diện web.
     */
    @PostMapping("/dang-nhap")
    public String xuLyDangNhap(@Valid @ModelAttribute("dangNhapRequest") DangNhapRequest dangNhapRequest,
                               BindingResult result,
                               @RequestParam(value = "redirect", required = false) String redirect,
                               HttpServletResponse response,
                               HttpSession session,
                               Model model) {
        String safeRedirect = chuanHoaRedirectAnToan(redirect);
        if (result.hasErrors()) {
            if (safeRedirect != null) {
                model.addAttribute("redirectUrl", safeRedirect);
            }
            return "khach-hang/dang-nhap";
        }

        try {
            XacThucResponse xacThuc = khachHangService.dangNhap(dangNhapRequest);
            luuCookieVaSession(xacThuc, response, session);
            return "redirect:" + (safeRedirect != null ? safeRedirect : "/khach-hang/thong-tin");
        } catch (Exception e) {
            model.addAttribute("loiDangNhap", e.getMessage());
            if (safeRedirect != null) {
                model.addAttribute("redirectUrl", safeRedirect);
            }
            return "khach-hang/dang-nhap";
        }
    }

    /**
     * Màn hình đăng ký tài khoản khách hàng mới.
     */
    @GetMapping("/dang-ky")
    public String hienThiDangKy(@RequestParam(value = "redirect", required = false) String redirect,
                                Model model,
                                HttpServletRequest request) {
        String safeRedirect = chuanHoaRedirectAnToan(redirect);
        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                khachHangService.layThongTinTuToken(token);
                return "redirect:" + (safeRedirect != null ? safeRedirect : "/khach-hang/thong-tin");
            } catch (Exception ignored) {
            }
        }

        if (!model.containsAttribute("dangKyRequest")) {
            model.addAttribute("dangKyRequest", new DangKyRequest());
        }
        if (safeRedirect != null) {
            model.addAttribute("redirectUrl", safeRedirect);
        }
        return "khach-hang/dang-ky";
    }

    /**
     * Xử lý gửi form đăng ký, tự đăng nhập và quay về trang trước (nếu có redirect hợp lệ).
     */
    @PostMapping("/dang-ky")
    public String xuLyDangKy(@Valid @ModelAttribute("dangKyRequest") DangKyRequest dangKyRequest,
                             BindingResult result,
                             @RequestParam(value = "anhDaiDienFile", required = false) MultipartFile anhDaiDienFile,
                             @RequestParam(value = "redirect", required = false) String redirect,
                             HttpServletResponse response,
                             HttpSession session,
                             Model model) {
        String safeRedirect = chuanHoaRedirectAnToan(redirect);

        if (dangKyRequest.getMatKhau() != null
                && dangKyRequest.getXacNhanMatKhau() != null
                && !dangKyRequest.getXacNhanMatKhau().isBlank()
                && !dangKyRequest.getMatKhau().equals(dangKyRequest.getXacNhanMatKhau())) {
            result.rejectValue("xacNhanMatKhau", "error.dangKyRequest", "Mật khẩu xác nhận không trùng khớp");
        }

        if (result.hasErrors()) {
            if (safeRedirect != null) {
                model.addAttribute("redirectUrl", safeRedirect);
            }
            return "khach-hang/dang-ky";
        }

        try {
            XacThucResponse xacThuc = khachHangService.dangKy(dangKyRequest, anhDaiDienFile);
            luuCookieVaSession(xacThuc, response, session);
            return "redirect:" + (safeRedirect != null ? safeRedirect : "/khach-hang/thong-tin");
        } catch (Exception e) {
            model.addAttribute("loiDangKy", e.getMessage());
            if (safeRedirect != null) {
                model.addAttribute("redirectUrl", safeRedirect);
            }
            return "khach-hang/dang-ky";
        }
    }

    /**
     * Đăng xuất tài khoản khách hàng.
     */
    @GetMapping("/dang-xuat")
    public String dangXuat(HttpServletResponse response, HttpSession session) {
        Cookie cookie = new Cookie(COOKIE_TOKEN, "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        session.invalidate();
        return "redirect:/khach-hang/dang-nhap?dangXuat=true";
    }

    /**
     * Màn hình Quên mật khẩu qua Gmail (Bước 1: Nhập email & Bước 2: Xác nhận OTP).
     */
    @GetMapping("/quen-mat-khau")
    public String hienThiQuenMatKhau(@RequestParam(value = "email", required = false) String email,
                                     @RequestParam(value = "buoc", required = false, defaultValue = "1") Integer buoc,
                                     Model model) {
        if (!model.containsAttribute("yeuCauQuenMatKhauRequest")) {
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(email).build());
        }
        if (!model.containsAttribute("xacNhanDoiMatKhauRequest")) {
            model.addAttribute("xacNhanDoiMatKhauRequest", XacNhanDoiMatKhauRequest.builder().email(email).build());
        }
        if (!model.containsAttribute("buoc")) {
            model.addAttribute("buoc", buoc != null ? buoc : 1);
        }
        return "khach-hang/quen-mat-khau";
    }

    /**
     * Xử lý gửi mã OTP xác thực quên mật khẩu qua Gmail.
     */
    @PostMapping("/quen-mat-khau/gui-otp")
    public String xuLyGuiOtpQuenMatKhau(@Valid @ModelAttribute("yeuCauQuenMatKhauRequest") YeuCauQuenMatKhauRequest request,
                                        BindingResult result,
                                        RedirectAttributes redirectAttributes,
                                        Model model) {
        if (result.hasErrors()) {
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "khach-hang/quen-mat-khau";
        }

        if (quenMatKhauService == null) {
            model.addAttribute("thongBaoLoi", "Dịch vụ gửi email chưa sẵn sàng, vui lòng thử lại sau!");
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "khach-hang/quen-mat-khau";
        }

        try {
            quenMatKhauService.guiOtpQuenMatKhau(request, "KHACH_HANG");
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Mã xác thực OTP đã được gửi đến email [" + request.getEmail() + "]. Vui lòng kiểm tra hộp thư đến (hoặc thư mục Spam)!");
            redirectAttributes.addFlashAttribute("emailDaGui", request.getEmail());
            redirectAttributes.addFlashAttribute("buoc", 2);
            redirectAttributes.addFlashAttribute("xacNhanDoiMatKhauRequest",
                    XacNhanDoiMatKhauRequest.builder().email(request.getEmail()).build());
            return "redirect:/khach-hang/quen-mat-khau?buoc=2&email=" + request.getEmail();
        } catch (Exception e) {
            model.addAttribute("thongBaoLoi", e.getMessage());
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "khach-hang/quen-mat-khau";
        }
    }

    /**
     * Xử lý xác nhận mã OTP và đặt lại mật khẩu mới cho khách hàng.
     */
    @PostMapping("/quen-mat-khau/dat-lai")
    public String xuLyDatLaiMatKhau(@Valid @ModelAttribute("xacNhanDoiMatKhauRequest") XacNhanDoiMatKhauRequest request,
                                    BindingResult result,
                                    RedirectAttributes redirectAttributes,
                                    Model model) {
        if (result.hasErrors()) {
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "khach-hang/quen-mat-khau";
        }

        if (quenMatKhauService == null) {
            model.addAttribute("thongBaoLoi", "Dịch vụ xác thực chưa sẵn sàng!");
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "khach-hang/quen-mat-khau";
        }

        try {
            quenMatKhauService.xacNhanVaDoiMatKhau(request, "KHACH_HANG");
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đặt lại mật khẩu thành công! Bạn có thể sử dụng mật khẩu mới để đăng nhập ngay bây giờ.");
            return "redirect:/khach-hang/dang-nhap";
        } catch (Exception e) {
            model.addAttribute("thongBaoLoi", e.getMessage());
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "khach-hang/quen-mat-khau";
        }
    }

    private void luuCookieVaSession(XacThucResponse xacThuc, HttpServletResponse response, HttpSession session) {
        Cookie cookie = new Cookie(COOKIE_TOKEN, xacThuc.getToken());
        cookie.setPath("/");
        cookie.setMaxAge(86400); // 1 ngày
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);

        session.setAttribute("khachHangHienTai", xacThuc);
    }

    private String chuanHoaRedirectAnToan(String redirect) {
        if (redirect == null) {
            return null;
        }
        String r = redirect.trim();
        if (r.isEmpty() || !r.startsWith("/") || r.startsWith("//") || r.startsWith("/\\")
                || r.contains("://") || r.contains("\r") || r.contains("\n")) {
            return null;
        }
        if (r.equals("/khach-hang/dang-nhap") || r.startsWith("/khach-hang/dang-nhap?")
                || r.equals("/khach-hang/dang-ky") || r.startsWith("/khach-hang/dang-ky?")
                || r.equals("/khach-hang/dang-xuat") || r.startsWith("/khach-hang/dang-xuat?")) {
            return null;
        }
        return r;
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
