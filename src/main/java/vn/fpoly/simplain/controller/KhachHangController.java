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
import vn.fpoly.simplain.dto.DangKyRequest;
import vn.fpoly.simplain.dto.DangNhapRequest;
import vn.fpoly.simplain.dto.XacThucResponse;
import vn.fpoly.simplain.service.KhachHangService;

/**
 * Controller MVC xử lý xác thực tài khoản Khách hàng (Đăng ký, Đăng nhập, Đăng xuất).
 */
@Controller
@RequestMapping("/khach-hang")
public class KhachHangController {

    public static final String COOKIE_TOKEN = "jwt_token";

    private final KhachHangService khachHangService;

    @Autowired
    public KhachHangController(KhachHangService khachHangService) {
        this.khachHangService = khachHangService;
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
