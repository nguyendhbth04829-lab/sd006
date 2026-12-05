package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.PhuongThucThanhToanRepository;
import vn.fpoly.simplain.service.BanHangTaiQuayService;
import vn.fpoly.simplain.service.NhanVienService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller Quản lý Bán hàng trực tiếp tại quầy (POS) cho SIMPLAIN STORE.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class BanHangTaiQuayController {

    public static final String COOKIE_ADMIN_TOKEN = "jwt_admin_token";

    private final BanHangTaiQuayService banHangTaiQuayService;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final NhanVienRepository nhanVienRepository;
    private final NhanVienService nhanVienService;
    private final vn.fpoly.simplain.repository.DanhMucRepository danhMucRepository;

    /**
     * Màn hình Bán hàng tại quầy (POS Fullscreen Workspace).
     */
    @GetMapping({"/admin/ban-hang-tai-quay", "/admin/pos"})
    public String hienThiManHinhPos(Model model, HttpServletRequest request, HttpSession session) {
        NhanVien actor = layNhanVienHienTai(request, session);
        List<PosHoaDonChoDto> dsHoaDonCho = banHangTaiQuayService.layDanhSachHoaDonCho();

        // Lấy phương thức thanh toán tại quầy: Tiền mặt, Chuyển khoản QR
        List<PhuongThucThanhToan> tatCaPttt = phuongThucThanhToanRepository.findAll();
        List<PhuongThucThanhToan> dsPttt = tatCaPttt.stream()
                .filter(p -> Boolean.TRUE.equals(p.getKichHoat()))
                .filter(p -> "TIEN_MAT".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "CHUYEN_KHOAN".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "CHUYEN_KHOAN_QR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "VIETQR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "VNPAY_QR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "MOMO_WALLET".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "COD".equalsIgnoreCase(p.getMaPhuongThuc()))
                .toList();

        Long ptttTienMatId = dsPttt.stream()
                .filter(p -> "TIEN_MAT".equalsIgnoreCase(p.getMaPhuongThuc()))
                .map(PhuongThucThanhToan::getId)
                .findFirst()
                .orElseGet(() -> tatCaPttt.stream()
                        .filter(p -> "TIEN_MAT".equalsIgnoreCase(p.getMaPhuongThuc()))
                        .map(PhuongThucThanhToan::getId)
                        .findFirst()
                        .orElse(null));

        Long ptttChuyenKhoanId = dsPttt.stream()
                .filter(p -> "CHUYEN_KHOAN".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "CHUYEN_KHOAN_QR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "VIETQR".equalsIgnoreCase(p.getMaPhuongThuc()))
                .map(PhuongThucThanhToan::getId)
                .findFirst()
                .orElseGet(() -> dsPttt.stream()
                        .filter(p -> "VNPAY_QR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                                     "MOMO_WALLET".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                                     Boolean.TRUE.equals(p.getLaTrucTuyen()))
                        .map(PhuongThucThanhToan::getId)
                        .findFirst()
                        .orElseGet(() -> tatCaPttt.stream()
                                .filter(p -> "CHUYEN_KHOAN".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                                             "VNPAY_QR".equalsIgnoreCase(p.getMaPhuongThuc()))
                                .map(PhuongThucThanhToan::getId)
                                .findFirst()
                                .orElse(null)));

        model.addAttribute("dsHoaDonCho", dsHoaDonCho);
        model.addAttribute("dsPttt", dsPttt);
        model.addAttribute("ptttTienMatId", ptttTienMatId);
        model.addAttribute("ptttChuyenKhoanId", ptttChuyenKhoanId);
        List<vn.fpoly.simplain.entity.DanhMuc> dsDmCha = danhMucRepository.findByMaDanhMucChaIsNullOrderByThuTuHienThiAsc().stream()
                .filter(dm -> !Boolean.FALSE.equals(dm.getKichHoat()))
                .toList();
        List<vn.fpoly.simplain.entity.DanhMuc> dsDmAll = danhMucRepository.findAll().stream()
                .filter(dm -> !Boolean.FALSE.equals(dm.getKichHoat()))
                .sorted(java.util.Comparator.comparingInt((vn.fpoly.simplain.entity.DanhMuc d) -> d.getThuTuHienThi() != null ? d.getThuTuHienThi() : 999)
                        .thenComparingLong(d -> d.getId() != null ? d.getId() : 0L))
                .toList();
        model.addAttribute("danhSachDanhMucCha", dsDmCha);
        model.addAttribute("danhSachDanhMuc", dsDmAll);
        model.addAttribute("nhanVienHienTai", actor);
        model.addAttribute("menuActive", "pos");
        return "admin/ban-hang-tai-quay/index";
    }

    // =========================================================================
    // REST APIs CHO GIAO DIỆN POS THỜI GIAN THỰC (AJAX / FETCH)
    // =========================================================================

    /**
     * Lấy danh sách tất cả các tab hóa đơn chờ.
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/hoa-don-cho")
    @ResponseBody
    public ResponseEntity<?> layDanhSachHoaDonCho() {
        return ResponseEntity.ok(banHangTaiQuayService.layDanhSachHoaDonCho());
    }

    /**
     * Tạo thêm tab hóa đơn chờ mới.
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao")
    @ResponseBody
    public ResponseEntity<?> taoHoaDonChoMoi(HttpServletRequest request, HttpSession session) {
        try {
            NhanVien actor = layNhanVienHienTai(request, session);
            PosHoaDonChoDto hdc = banHangTaiQuayService.taoHoaDonChoMoi(actor);
            return ResponseEntity.ok(hdc);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Đóng / Hủy tab hóa đơn chờ.
     */
    @DeleteMapping("/admin/ban-hang-tai-quay/api/hoa-don-cho/{id}")
    @ResponseBody
    public ResponseEntity<?> dongHoaDonCho(@PathVariable("id") Long id) {
        try {
            List<PosHoaDonChoDto> ds = banHangTaiQuayService.dongHoaDonCho(id);
            return ResponseEntity.ok(ds);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Thêm mặt hàng vào tab hóa đơn chờ.
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/them-mat-hang")
    @ResponseBody
    public ResponseEntity<?> themMatHang(@RequestBody PosThemMatHangRequest req) {
        try {
            PosHoaDonChoDto updated = banHangTaiQuayService.themMatHangVaoHoaDonCho(req);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Cập nhật số lượng của dòng mặt hàng trong tab.
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/cap-nhat-so-luong")
    @ResponseBody
    public ResponseEntity<?> capNhatSoLuong(@RequestBody PosCapNhatSoLuongRequest req) {
        try {
            PosHoaDonChoDto updated = banHangTaiQuayService.capNhatSoLuong(req);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Xóa một dòng mặt hàng khỏi tab.
     */
    @DeleteMapping("/admin/ban-hang-tai-quay/api/chi-tiet/{id}")
    @ResponseBody
    public ResponseEntity<?> xoaMatHang(@PathVariable("id") Long id) {
        try {
            PosHoaDonChoDto updated = banHangTaiQuayService.xoaMatHang(id);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Tìm kiếm sản phẩm / biến thể SKU hoặc quét mã vạch Barcode, có hỗ trợ lọc theo Danh mục.
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/san-pham")
    @ResponseBody
    public ResponseEntity<?> timKiemSanPham(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "maDanhMucId", required = false) Long maDanhMucId) {
        try {
            List<PosItemDto> ds = banHangTaiQuayService.timKiemBienTheChoPos(q, maDanhMucId);
            return ResponseEntity.ok(ds);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Thực hiện thanh toán & hoàn thành đơn hàng tại quầy (In hóa đơn).
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/thanh-toan")
    @ResponseBody
    public ResponseEntity<?> thanhToan(
            @RequestBody PosThanhToanRequest req,
            HttpServletRequest request,
            HttpSession session) {
        try {
            NhanVien actor = layNhanVienHienTai(request, session);
            PosThanhToanResponse res = banHangTaiQuayService.thanhToan(req, actor);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Lỗi thanh toán POS: {}", e.getMessage());
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    // =========================================================================
    // TIỆN ÍCH
    // =========================================================================

    private Map<String, Object> taoErrorMap(String message) {
        Map<String, Object> err = new HashMap<>();
        err.put("success", false);
        err.put("error", message);
        err.put("message", message);
        return err;
    }

    private NhanVien layNhanVienHienTai(HttpServletRequest request, HttpSession session) {
        if (session != null) {
            Object obj = session.getAttribute("nhanVienHienTai");
            if (obj instanceof XacThucNhanVienResponse xacThuc && xacThuc.getId() != null) {
                return nhanVienRepository.findById(xacThuc.getId()).orElse(null);
            }
        }
        if (request != null && request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (COOKIE_ADMIN_TOKEN.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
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
        // Không còn "lấy nhân viên đầu tiên" làm người thao tác: chưa xác định được thì trả null.
        return null;
    }
}
