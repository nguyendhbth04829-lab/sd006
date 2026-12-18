package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.fpoly.simplain.dto.DongCaRequest;
import vn.fpoly.simplain.dto.MoCaRequest;
import vn.fpoly.simplain.dto.PhieuThuChiRequest;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.CaLamViec;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.exception.GiaoCaException;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.service.GiaoCaService;
import vn.fpoly.simplain.service.NhanVienService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Module Giao ca.
 * - API trên POS: /admin/ban-hang-tai-quay/api/ca/** (quyền BAN_HANG_POS, chủ ca kiểm ở service).
 * - Trang lịch sử / chi tiết: /admin/giao-ca/** (NV chỉ thấy ca của mình, ADMIN thấy hết).
 * - Đóng hộ: POST /admin/giao-ca/api/{id}/dong-ho (chỉ ADMIN, kiểm cứng ở service).
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class GiaoCaController {

    private final GiaoCaService giaoCaService;
    private final NhanVienRepository nhanVienRepository;
    private final NhanVienService nhanVienService;

    // =========================================================================
    // API TRÊN POS
    // =========================================================================

    @GetMapping("/admin/ban-hang-tai-quay/api/ca/hien-tai")
    @ResponseBody
    public ResponseEntity<?> caHienTai(HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.layCaHienTai(batBuocDangNhap(layNhanVien(request, session))));
    }

    @PostMapping("/admin/ban-hang-tai-quay/api/ca/mo")
    @ResponseBody
    public ResponseEntity<?> moCa(@RequestBody(required = false) MoCaRequest req, HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.moCa(layNhanVien(request, session), req));
    }

    @PostMapping("/admin/ban-hang-tai-quay/api/ca/phieu-thu-chi")
    @ResponseBody
    public ResponseEntity<?> taoPhieu(@RequestBody(required = false) PhieuThuChiRequest req, HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.taoPhieuThuChi(layNhanVien(request, session), req));
    }

    @GetMapping("/admin/ban-hang-tai-quay/api/ca/phieu-thu-chi")
    @ResponseBody
    public ResponseEntity<?> dsPhieu(HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.layPhieuCuaCaDangMo(layNhanVien(request, session)));
    }

    @GetMapping("/admin/ban-hang-tai-quay/api/ca/hoa-don-cho-dang-giu")
    @ResponseBody
    public ResponseEntity<?> hoaDonChoDangGiu(HttpServletRequest request, HttpSession session) {
        return xuLy(() -> {
            batBuocDangNhap(layNhanVien(request, session));
            return giaoCaService.layHoaDonChoConHang();
        });
    }

    @PostMapping("/admin/ban-hang-tai-quay/api/ca/dong")
    @ResponseBody
    public ResponseEntity<?> dongCa(@RequestBody(required = false) DongCaRequest req, HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.dongCa(layNhanVien(request, session), req));
    }

    @PostMapping("/admin/giao-ca/api/{id}/dong-ho")
    @ResponseBody
    public ResponseEntity<?> dongHo(@PathVariable Long id, @RequestBody(required = false) DongCaRequest req,
                                    HttpServletRequest request, HttpSession session) {
        return xuLy(() -> giaoCaService.dongHo(layNhanVien(request, session), id, req));
    }

    // =========================================================================
    // TRANG LỊCH SỬ / CHI TIẾT
    // =========================================================================

    @GetMapping("/admin/giao-ca")
    public String danhSach(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
                           @RequestParam(required = false) Long nhanVienId,
                           @RequestParam(required = false) String trangThai,
                           Model model, HttpServletRequest request, HttpSession session) {
        NhanVien actor = layNhanVien(request, session);
        if (actor == null) {
            return "redirect:/admin/dang-nhap";
        }
        boolean admin = GiaoCaService.laAdmin(actor);
        model.addAttribute("dsCa", giaoCaService.danhSachCa(actor, tuNgay, denNgay, nhanVienId, trangThai));
        model.addAttribute("laAdmin", admin);
        model.addAttribute("dsNhanVien", admin ? giaoCaService.layDanhSachNhanVien() : List.of());
        model.addAttribute("tuNgay", tuNgay);
        model.addAttribute("denNgay", denNgay);
        model.addAttribute("nhanVienId", nhanVienId);
        model.addAttribute("trangThai", trangThai);
        model.addAttribute("menuActive", "giao-ca");
        return "admin/giao-ca/danh-sach";
    }

    @GetMapping("/admin/giao-ca/{id}")
    public String chiTiet(@PathVariable Long id, Model model, HttpServletRequest request, HttpSession session,
                          org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        NhanVien actor = layNhanVien(request, session);
        if (actor == null) {
            return "redirect:/admin/dang-nhap";
        }
        CaLamViec ca;
        try {
            ca = giaoCaService.layCaDuocXem(actor, id);
        } catch (GiaoCaException e) {
            // Không có quyền xem / không tồn tại: quay về danh sách kèm thông báo (danh sách tự nạp đủ model)
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
            return "redirect:/admin/giao-ca";
        }
        model.addAttribute("laAdmin", GiaoCaService.laAdmin(actor));
        model.addAttribute("menuActive", "giao-ca");
        if (ca.isDangMo()) {
            // Đếm mù: ca đang mở chỉ có thông tin chung, không có số liệu tiền
            model.addAttribute("caDangMo", giaoCaService.thongTinCaDangMo(ca, actor));
        } else {
            model.addAttribute("doiChieu", giaoCaService.layDoiChieuCaDaDong(actor, id));
            model.addAttribute("dsDon", giaoCaService.layDonCuaCaDaDong(ca));
            model.addAttribute("dsPhieu", giaoCaService.layPhieuCuaCa(ca, actor));
        }
        return "admin/giao-ca/chi-tiet";
    }

    // =========================================================================
    // TIỆN ÍCH
    // =========================================================================

    private ResponseEntity<?> xuLy(Supplier<Object> hanhDong) {
        try {
            Object data = hanhDong.get();
            Map<String, Object> res = new HashMap<>();
            res.put("success", true);
            res.put("data", data);
            return ResponseEntity.ok(res);
        } catch (GiaoCaException e) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("error", e.getMessage());
            err.put("message", e.getMessage());
            err.put("maLoi", e.getMaLoi());
            if (e.getDuLieu() != null) {
                err.put("duLieu", e.getDuLieu());
            }
            return ResponseEntity.status(e.getStatus()).body(err);
        } catch (Exception e) {
            log.error("Lỗi giao ca: {}", e.getMessage(), e);
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("error", "Có lỗi khi xử lý giao ca. Vui lòng thử lại; nếu vẫn lỗi hãy báo quản trị viên.");
            err.put("message", err.get("error"));
            err.put("maLoi", "LOI_HE_THONG");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(err);
        }
    }

    private static NhanVien batBuocDangNhap(NhanVien nv) {
        if (nv == null) {
            throw new GiaoCaException(HttpStatus.UNAUTHORIZED, "KHONG_XAC_DINH_NHAN_VIEN",
                    "Không xác định được nhân viên đang đăng nhập. Vui lòng tải lại trang và đăng nhập lại.");
        }
        return nv;
    }

    /** Lấy nhân viên đang đăng nhập (giống BanHangTaiQuayController): session, rồi cookie token. */
    private NhanVien layNhanVien(HttpServletRequest request, HttpSession session) {
        if (session != null) {
            Object obj = session.getAttribute("nhanVienHienTai");
            if (obj instanceof XacThucNhanVienResponse xacThuc && xacThuc.getId() != null) {
                return nhanVienRepository.findById(xacThuc.getId()).orElse(null);
            }
        }
        if (request != null && request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (BanHangTaiQuayController.COOKIE_ADMIN_TOKEN.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                    try {
                        XacThucNhanVienResponse xacThuc = nhanVienService.layThongTinNhanVienTuToken(c.getValue().trim());
                        if (xacThuc != null && xacThuc.getId() != null) {
                            return nhanVienRepository.findById(xacThuc.getId()).orElse(null);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return null;
    }
}
