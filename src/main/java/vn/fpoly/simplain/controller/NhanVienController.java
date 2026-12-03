package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import vn.fpoly.simplain.dto.CapNhatHoSoNhanVienRequest;
import vn.fpoly.simplain.dto.DangNhapNhanVienRequest;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;
import vn.fpoly.simplain.service.NhanVienService;

import java.util.Map;

/**
 * Controller MVC quản lý xác thực CMS và hồ sơ tài khoản cá nhân Nhân viên (US1.04, US1.05).
 */
@Controller
@RequestMapping("/admin")
public class NhanVienController {

    public static final String COOKIE_ADMIN_TOKEN = "jwt_admin_token";

    private final NhanVienService nhanVienService;

    @Autowired
    public NhanVienController(NhanVienService nhanVienService) {
        this.nhanVienService = nhanVienService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    /**
     * Màn hình đăng nhập hệ thống quản trị CMS dành cho nhân viên.
     */
    @GetMapping("/dang-nhap")
    public String hienThiDangNhapCms(Model model, HttpServletRequest request, HttpSession session) {
        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                XacThucNhanVienResponse nv = nhanVienService.layThongTinNhanVienTuToken(token);
                session.setAttribute("nhanVienHienTai", nv);
                return "redirect:/admin/dashboard";
            } catch (Exception ignored) {
                session.removeAttribute("nhanVienHienTai");
            }
        }

        if (!model.containsAttribute("dangNhapRequest")) {
            model.addAttribute("dangNhapRequest", new DangNhapNhanVienRequest());
        }
        return "admin/dang-nhap";
    }

    /**
     * Xử lý đăng nhập CMS: Kiểm tra phân quyền và từ chối nếu tài khoản/vai trò bị khóa.
     */
    @PostMapping("/dang-nhap")
    public String xuLyDangNhapCms(@Valid @ModelAttribute("dangNhapRequest") DangNhapNhanVienRequest dangNhapRequest,
                                  BindingResult result,
                                  HttpServletResponse response,
                                  HttpSession session,
                                  Model model) {
        if (result.hasErrors()) {
            return "admin/dang-nhap";
        }

        try {
            XacThucNhanVienResponse xacThuc = nhanVienService.dangNhap(dangNhapRequest);

            Cookie cookie = new Cookie(COOKIE_ADMIN_TOKEN, xacThuc.getToken());
            cookie.setPath("/");
            cookie.setMaxAge(86400);
            cookie.setHttpOnly(true);
            cookie.setAttribute("SameSite", "Lax");
            response.addCookie(cookie);

            session.setAttribute("nhanVienHienTai", xacThuc);
            return "redirect:/admin/dashboard";
        } catch (IllegalStateException e) {
            model.addAttribute("loiKhoaTaiKhoan", e.getMessage());
            model.addAttribute("thongBaoLoi", e.getMessage());
            return "admin/dang-nhap";
        } catch (Exception e) {
            model.addAttribute("loiDangNhap", e.getMessage());
            model.addAttribute("thongBaoLoi", e.getMessage());
            return "admin/dang-nhap";
        }
    }

    /**
     * Điều hướng trang gốc /admin về Dashboard CMS.
     */
    @GetMapping({"", "/"})
    public String dieuHuongTrangChuAdmin() {
        return "redirect:/admin/dashboard";
    }

    /**
     * Đăng xuất khỏi hệ thống quản trị CMS.
     */
    @GetMapping("/dang-xuat")
    public String dangXuatCms(HttpServletResponse response, HttpSession session) {
        Cookie cookie = new Cookie(COOKIE_ADMIN_TOKEN, "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        session.invalidate();
        return "redirect:/admin/dang-nhap?dangXuat=true";
    }

    /**
     * API cập nhật thông tin hồ sơ tài khoản cá nhân và đổi mật khẩu của nhân sự.
     */
    @PostMapping("/api/tai-khoan/cap-nhat")
    @ResponseBody
    public ResponseEntity<?> capNhatThongTinCaNhanAjax(@RequestBody CapNhatHoSoNhanVienRequest req,
                                                      HttpServletRequest request,
                                                      HttpServletResponse response,
                                                      HttpSession session) {
        XacThucNhanVienResponse hienTai = layNhanVienHienTai(request, session);
        if (hienTai == null || hienTai.getId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "thanhCong", false,
                    "thongBao", "Phiên làm việc đã hết hạn hoặc không tìm thấy thông tin tài khoản. Vui lòng đăng nhập lại!"
            ));
        }

        try {
            XacThucNhanVienResponse updated = nhanVienService.capNhatHoSoCaNhan(hienTai.getId(), req);

            if (session != null) {
                session.setAttribute("nhanVienHienTai", updated);
            }

            Cookie cookie = new Cookie(COOKIE_ADMIN_TOKEN, updated.getToken());
            cookie.setPath("/");
            cookie.setMaxAge(86400);
            cookie.setHttpOnly(true);
            cookie.setAttribute("SameSite", "Lax");
            response.addCookie(cookie);

            String initial = (updated.getHoTen() != null && !updated.getHoTen().isBlank())
                    ? updated.getHoTen().trim().substring(0, 1).toUpperCase()
                    : "A";

            return ResponseEntity.ok(Map.of(
                    "thanhCong", true,
                    "thongBao", "Cập nhật thông tin tài khoản thành công!",
                    "hoTen", updated.getHoTen(),
                    "email", updated.getEmail() != null ? updated.getEmail() : "",
                    "soDienThoai", updated.getSoDienThoai() != null ? updated.getSoDienThoai() : "",
                    "maNhanVien", updated.getMaNhanVien(),
                    "tenVaiTro", updated.getTenVaiTro(),
                    "tenDangNhap", updated.getTenDangNhap(),
                    "avatarLetter", initial
            ));
        } catch (IllegalStateException e) {
            if (session != null) {
                session.removeAttribute("nhanVienHienTai");
            }
            Cookie clearCookie = new Cookie(COOKIE_ADMIN_TOKEN, "");
            clearCookie.setPath("/");
            clearCookie.setMaxAge(0);
            response.addCookie(clearCookie);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "thanhCong", false,
                    "thongBao", e.getMessage()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "thanhCong", false,
                    "thongBao", e.getMessage()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "thanhCong", false,
                    "thongBao", "Đã xảy ra lỗi khi cập nhật: " + e.getMessage()
            ));
        }
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_ADMIN_TOKEN.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private XacThucNhanVienResponse layNhanVienHienTai(HttpServletRequest request, HttpSession session) {
        if (request != null) {
            Object verified = request.getAttribute(PhanQuyenAdminInterceptor.ATTR_NHAN_VIEN_HIEN_TAI);
            if (verified instanceof XacThucNhanVienResponse) {
                return (XacThucNhanVienResponse) verified;
            }
        }
        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                XacThucNhanVienResponse fresh = nhanVienService.layThongTinNhanVienTuToken(token);
                if (session != null) {
                    session.setAttribute("nhanVienHienTai", fresh);
                }
                return fresh;
            } catch (Exception ignored) {
            }
        }
        if (session != null) {
            Object sessObj = session.getAttribute("nhanVienHienTai");
            if (sessObj instanceof XacThucNhanVienResponse cached && cached.getId() != null) {
                try {
                    XacThucNhanVienResponse fresh = nhanVienService.layThongTinNhanVienHoatDongTheoId(cached.getId(), cached.getToken());
                    session.setAttribute("nhanVienHienTai", fresh);
                    return fresh;
                } catch (Exception ignored) {
                    session.removeAttribute("nhanVienHienTai");
                }
            }
        }
        return null;
    }
}
