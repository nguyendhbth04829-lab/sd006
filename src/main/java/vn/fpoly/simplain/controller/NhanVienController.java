package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import vn.fpoly.simplain.dto.NhanVienRequest;
import vn.fpoly.simplain.dto.XacNhanDoiMatKhauRequest;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.dto.YeuCauQuenMatKhauRequest;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;
import vn.fpoly.simplain.repository.VaiTroRepository;
import vn.fpoly.simplain.service.NhanVienService;
import vn.fpoly.simplain.service.QuenMatKhauService;

import java.util.List;
import java.util.Map;

/**
 * Controller MVC quản lý xác thực CMS, quên mật khẩu OTP và hồ sơ tài khoản cá nhân Nhân viên (US1.04, US1.05).
 */
@Controller
@RequestMapping("/admin")
public class NhanVienController {

    public static final String COOKIE_ADMIN_TOKEN = "jwt_admin_token";

    private final NhanVienService nhanVienService;
    private final VaiTroRepository vaiTroRepository;
    private final QuenMatKhauService quenMatKhauService;

    @Autowired
    public NhanVienController(NhanVienService nhanVienService,
                              VaiTroRepository vaiTroRepository,
                              @Autowired(required = false) QuenMatKhauService quenMatKhauService) {
        this.nhanVienService = nhanVienService;
        this.vaiTroRepository = vaiTroRepository;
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

    // =========================================================================
    // PHẦN 2: GIAO DIỆN WEB QUẢN LÝ NHÂN SỰ (US04 - THYMELEAF)
    // =========================================================================

    /**
     * Màn hình danh sách nhân viên có phân trang, tìm kiếm và lọc theo vai trò, trạng thái.
     */
    @GetMapping({"/nhan-vien", "/nhan-vien/", "/nhan-vien/hien-thi"})
    public String hienThiDanhSachNhanVien(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "vaiTroId", required = false) Long vaiTroId,
            @RequestParam(name = "trangThai", required = false) Integer trangThai,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "5") int size,
            Model model,
            HttpServletRequest request,
            HttpSession session) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
        Page<NhanVien> pageData = nhanVienService.layDanhSach(tuKhoa, vaiTroId, trangThai, pageable);

        model.addAttribute("pageData", pageData);
        model.addAttribute("tuKhoa", tuKhoa != null ? tuKhoa : "");
        model.addAttribute("vaiTroId", vaiTroId);
        model.addAttribute("trangThai", trangThai);
        model.addAttribute("danhSachVaiTro", vaiTroRepository.findAll());

        if (!model.containsAttribute("nhanVienRequest")) {
            model.addAttribute("nhanVienRequest", new NhanVienRequest());
        }

        // Lấy thông tin user đang đăng nhập để hiển thị và kiểm tra quyền
        model.addAttribute("tenDangNhapHienTai", layTenDangNhapHienTai(request, session));

        return "admin/nhan-vien/hien-thi";
    }

    /**
     * Màn hình xem chi tiết và form chỉnh sửa thông tin nhân viên, gán lại vai trò.
     */
    @GetMapping("/nhan-vien/view/{id}")
    public String hienThiChiTietNhanVien(@PathVariable("id") Long id,
                                         Model model,
                                         RedirectAttributes redirectAttributes) {
        try {
            NhanVien nv = nhanVienService.layTheoId(id);

            if (!model.containsAttribute("nhanVienRequest")) {
                NhanVienRequest request = NhanVienRequest.builder()
                        .id(nv.getId())
                        .maNhanVien(nv.getMaNhanVien())
                        .hoTen(nv.getHoTen())
                        .tenDangNhap(nv.getTenDangNhap())
                        .soDienThoai(nv.getSoDienThoai())
                        .email(nv.getEmail())
                        .maVaiTroId(nv.getVaiTro() != null ? nv.getVaiTro().getId() : null)
                        .trangThai(nv.getTrangThai())
                        .build();
                model.addAttribute("nhanVienRequest", request);
            }

            model.addAttribute("nhanVien", nv);
            model.addAttribute("danhSachVaiTro", vaiTroRepository.findAll());
            return "admin/nhan-vien/view";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            return "redirect:/admin/nhan-vien/hien-thi";
        }
    }

    /**
     * Xử lý thêm mới nhân viên từ form giao diện web.
     */
    @PostMapping("/nhan-vien/them")
    public String xuLyThemNhanVien(@Valid @ModelAttribute("nhanVienRequest") NhanVienRequest request,
                                   BindingResult result,
                                   RedirectAttributes redirectAttributes,
                                   Model model,
                                   HttpServletRequest httpRequest,
                                   HttpSession session) {
        if (request.getMatKhau() == null || request.getMatKhau().trim().length() < 6) {
            result.rejectValue("matKhau", "error.matKhau", "Mật khẩu tạo mới cho nhân viên phải có ít nhất 6 ký tự");
        }

        if (result.hasErrors()) {
            String loiDauTien = result.getAllErrors().get(0).getDefaultMessage();
            model.addAttribute("thongBaoLoi", "Dữ liệu không hợp lệ: " + loiDauTien);
            model.addAttribute("moModalThem", true);
            return hienThiDanhSachNhanVien(null, null, null, 0, 5, model, httpRequest, session);
        }

        try {
            nhanVienService.them(request);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Thêm mới nhân viên [" + request.getHoTen() + "] thành công!");
            return "redirect:/admin/nhan-vien/hien-thi";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            redirectAttributes.addFlashAttribute("nhanVienRequest", request);
            redirectAttributes.addFlashAttribute("moModalThem", true);
            return "redirect:/admin/nhan-vien/hien-thi";
        }
    }

    /**
     * Xử lý cập nhật thông tin nhân viên, gán vai trò từ form giao diện web.
     */
    @PostMapping("/nhan-vien/sua/{id}")
    public String xuLySuaNhanVien(@PathVariable("id") Long id,
                                  @Valid @ModelAttribute("nhanVienRequest") NhanVienRequest request,
                                  BindingResult result,
                                  RedirectAttributes redirectAttributes,
                                  Model model) {
        if (result.hasErrors()) {
            try {
                NhanVien nv = nhanVienService.layTheoId(id);
                model.addAttribute("nhanVien", nv);
                model.addAttribute("danhSachVaiTro", vaiTroRepository.findAll());
            } catch (Exception ignored) {
            }
            String loiDauTien = result.getAllErrors().get(0).getDefaultMessage();
            model.addAttribute("thongBaoLoi", "Dữ liệu cập nhật chưa hợp lệ: " + loiDauTien);
            return "admin/nhan-vien/view";
        }

        try {
            nhanVienService.sua(id, request);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Cập nhật thông tin nhân viên thành công!");
            return "redirect:/admin/nhan-vien/hien-thi";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            redirectAttributes.addFlashAttribute("nhanVienRequest", request);
            return "redirect:/admin/nhan-vien/view/" + id;
        }
    }

    /**
     * Tiêu chí 3: Active / Deactive nhanh tài khoản nhân sự từ giao diện web.
     */
    @GetMapping({"/nhan-vien/doi-trang-thai/{id}", "/nhan-vien/doi-trang-thai"})
    public String xuLyDoiTrangThai(@PathVariable(value = "id", required = false) Long pathId,
                                   @RequestParam(value = "id", required = false) Long paramId,
                                   HttpServletRequest request,
                                   HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        Long targetId = pathId != null ? pathId : paramId;
        if (targetId == null) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy ID nhân viên cần đổi trạng thái!");
            return "redirect:/admin/nhan-vien/hien-thi";
        }
        try {
            String currentUser = layTenDangNhapHienTai(request, session);
            NhanVien nv = nhanVienService.doiTrangThai(targetId, currentUser);
            String trangThaiText = (nv.getTrangThai() != null && nv.getTrangThai() == 1) ? "KÍCH HOẠT" : "KHÓA";
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã chuyển trạng thái tài khoản [" + nv.getTenDangNhap() + "] sang: " + trangThaiText + " thành công!");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/nhan-vien/hien-thi";
    }

    /**
     * Xử lý xóa nhân viên có kiểm tra an toàn và toàn vẹn dữ liệu.
     */
    @GetMapping("/nhan-vien/xoa/{id}")
    public String xuLyXoaNhanVien(@PathVariable("id") Long id,
                                  HttpServletRequest request,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        try {
            String currentUser = layTenDangNhapHienTai(request, session);
            nhanVienService.xoa(id, currentUser);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Xóa nhân viên thành công!");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Lỗi khi xóa: " + e.getMessage());
        }
        return "redirect:/admin/nhan-vien/hien-thi";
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

    private String layTenDangNhapHienTai(HttpServletRequest request, HttpSession session) {
        XacThucNhanVienResponse hienTai = layNhanVienHienTai(request, session);
        return hienTai != null ? hienTai.getTenDangNhap() : "ADMIN_SYSTEM";
    }

    /**
     * Thao tác hàng loạt trên danh sách ID nhân viên được chọn (Kích hoạt hoặc Khóa).
     */
    @PostMapping("/nhan-vien/thao-tac-hang-loat")
    public String thaoTacHangLoat(@RequestParam(name = "ids", required = false) List<Long> ids,
                                  @RequestParam(name = "hanhDong") String hanhDong,
                                  HttpServletRequest request,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Vui lòng tích chọn ít nhất một nhân viên để thao tác hàng loạt!");
            return "redirect:/admin/nhan-vien/hien-thi";
        }

        String currentUser = layTenDangNhapHienTai(request, session);
        boolean batHoatDong = "KICH_HOAT".equalsIgnoreCase(hanhDong);
        int targetTrangThai = batHoatDong ? 1 : 0;
        int soLuong = 0;
        for (Long id : ids) {
            try {
                NhanVien nv = nhanVienService.layTheoId(id);
                if (nv != null && (nv.getTrangThai() == null || nv.getTrangThai() != targetTrangThai)) {
                    nhanVienService.doiTrangThai(id, currentUser);
                    soLuong++;
                }
            } catch (Exception ignored) {
            }
        }

        String trangThaiMoi = batHoatDong ? "KÍCH HOẠT" : "KHÓA TẠM NGƯNG";
        redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                "Đã chuyển trạng thái " + soLuong + " nhân viên đã chọn sang: " + trangThaiMoi + " thành công!");
        return "redirect:/admin/nhan-vien/hien-thi";
    }
}
