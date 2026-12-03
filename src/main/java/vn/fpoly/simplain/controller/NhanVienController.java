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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.CapNhatHoSoNhanVienRequest;
import vn.fpoly.simplain.dto.DangNhapNhanVienRequest;
import vn.fpoly.simplain.dto.XacNhanDoiMatKhauRequest;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.dto.YeuCauQuenMatKhauRequest;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;
import vn.fpoly.simplain.service.NhanVienService;
import vn.fpoly.simplain.service.QuenMatKhauService;

import java.util.Map;

/**
 * Controller MVC quản lý xác thực CMS, quên mật khẩu OTP và hồ sơ tài khoản cá nhân Nhân viên (US1.04, US1.05).
 */
@Controller
@RequestMapping("/admin")
public class NhanVienController {

    public static final String COOKIE_ADMIN_TOKEN = "jwt_admin_token";

    private final NhanVienService nhanVienService;
    private final QuenMatKhauService quenMatKhauService;

    @Autowired
    public NhanVienController(NhanVienService nhanVienService,
                              @Autowired(required = false) QuenMatKhauService quenMatKhauService) {
        this.nhanVienService = nhanVienService;
        this.quenMatKhauService = quenMatKhauService;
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
     * Màn hình Quên mật khẩu quản trị CMS qua Gmail (US1.05).
     */
    @GetMapping("/quen-mat-khau")
    public String hienThiQuenMatKhauCms(@RequestParam(value = "email", required = false) String email,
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
        return "admin/quen-mat-khau";
    }

    /**
     * Xử lý gửi OTP cho nhân viên CMS qua Gmail (US1.05).
     */
    @PostMapping("/quen-mat-khau/gui-otp")
    public String xuLyGuiOtpQuenMatKhauCms(@Valid @ModelAttribute("yeuCauQuenMatKhauRequest") YeuCauQuenMatKhauRequest request,
                                           BindingResult result,
                                           RedirectAttributes redirectAttributes,
                                           Model model) {
        if (result.hasErrors()) {
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "admin/quen-mat-khau";
        }

        if (quenMatKhauService == null) {
            model.addAttribute("thongBaoLoi", "Dịch vụ gửi email chưa sẵn sàng!");
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "admin/quen-mat-khau";
        }

        try {
            quenMatKhauService.guiOtpQuenMatKhau(request, "NHAN_VIEN");
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Mã OTP xác thực đã được gửi đến email [" + request.getEmail() + "]. Vui lòng kiểm tra hộp thư!");
            redirectAttributes.addFlashAttribute("emailDaGui", request.getEmail());
            redirectAttributes.addFlashAttribute("buoc", 2);
            redirectAttributes.addFlashAttribute("xacNhanDoiMatKhauRequest",
                    XacNhanDoiMatKhauRequest.builder().email(request.getEmail()).build());
            return "redirect:/admin/quen-mat-khau?buoc=2&email=" + request.getEmail();
        } catch (Exception e) {
            model.addAttribute("thongBaoLoi", e.getMessage());
            model.addAttribute("buoc", 1);
            model.addAttribute("xacNhanDoiMatKhauRequest", new XacNhanDoiMatKhauRequest());
            return "admin/quen-mat-khau";
        }
    }

    /**
     * Xử lý xác nhận OTP và đặt lại mật khẩu cho nhân viên CMS (US1.05).
     */
    @PostMapping("/quen-mat-khau/dat-lai")
    public String xuLyDatLaiMatKhauCms(@Valid @ModelAttribute("xacNhanDoiMatKhauRequest") XacNhanDoiMatKhauRequest request,
                                       BindingResult result,
                                       RedirectAttributes redirectAttributes,
                                       Model model) {
        if (result.hasErrors()) {
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "admin/quen-mat-khau";
        }

        if (quenMatKhauService == null) {
            model.addAttribute("thongBaoLoi", "Dịch vụ xác thực chưa sẵn sàng!");
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "admin/quen-mat-khau";
        }

        try {
            quenMatKhauService.xacNhanVaDoiMatKhau(request, "NHAN_VIEN");
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đặt lại mật khẩu thành công! Bạn có thể sử dụng mật khẩu mới để đăng nhập CMS.");
            return "redirect:/admin/dang-nhap";
        } catch (Exception e) {
            model.addAttribute("thongBaoLoi", e.getMessage());
            model.addAttribute("buoc", 2);
            model.addAttribute("yeuCauQuenMatKhauRequest", YeuCauQuenMatKhauRequest.builder().email(request.getEmail()).build());
            return "admin/quen-mat-khau";
        }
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
