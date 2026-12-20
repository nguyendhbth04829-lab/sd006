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
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.exception.TrungSoDienThoaiException;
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
    private final vn.fpoly.simplain.service.LoyaltyHoiVienService loyaltyHoiVienService;
    private final vn.fpoly.simplain.repository.DanhMucRepository danhMucRepository;
    private final vn.fpoly.simplain.service.VoucherKhachHangService voucherKhachHangService;
    private final vn.fpoly.simplain.repository.MaGiamGiaRepository maGiamGiaRepository;
    private final vn.fpoly.simplain.repository.VoucherSoHuuRepository voucherSoHuuRepository;
    private final vn.fpoly.simplain.service.PhiVanChuyenService phiVanChuyenService;
    private final vn.fpoly.simplain.repository.MauSacRepository mauSacRepository;
    private final vn.fpoly.simplain.repository.KichThuocRepository kichThuocRepository;
    private final vn.fpoly.simplain.service.GiaoCaService giaoCaService;

    /**
     * Màn hình Bán hàng tại quầy (POS Fullscreen Workspace).
     */
    @GetMapping({"/admin/ban-hang-tai-quay", "/admin/pos"})
    public String hienThiManHinhPos(Model model, HttpServletRequest request, HttpSession session) {
        NhanVien actor = layNhanVienHienTai(request, session);
        List<PosHoaDonChoDto> dsHoaDonCho = banHangTaiQuayService.layDanhSachHoaDonCho();

        // Lấy phương thức thanh toán tại quầy: Tiền mặt, QR Pay, ShopeePay
        List<PhuongThucThanhToan> tatCaPttt = phuongThucThanhToanRepository.findAll();
        List<PhuongThucThanhToan> dsPttt = tatCaPttt.stream()
                .filter(p -> Boolean.TRUE.equals(p.getKichHoat()))
                .filter(p -> "TIEN_MAT".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "QR_PAY".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "SHOPEEPAY".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "CHUYEN_KHOAN".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "CHUYEN_KHOAN_QR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "VIETQR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "VIETQR".equalsIgnoreCase(p.getLoaiCong()) ||
                             "SHOPEEPAY".equalsIgnoreCase(p.getLoaiCong()) ||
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

        PhuongThucThanhToan ptttQrPayObj = dsPttt.stream()
                .filter(p -> "QR_PAY".equalsIgnoreCase(p.getMaPhuongThuc()))
                .findFirst()
                .orElseGet(() -> dsPttt.stream()
                        .filter(p -> "VIETQR".equalsIgnoreCase(p.getLoaiCong()) ||
                                     "VIETQR".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                                     "CHUYEN_KHOAN".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                                     "CHUYEN_KHOAN_QR".equalsIgnoreCase(p.getMaPhuongThuc()))
                        .findFirst()
                        .orElse(null));

        Long ptttQrPayId = ptttQrPayObj != null ? ptttQrPayObj.getId() : null;

        PhuongThucThanhToan ptttShopeeObj = dsPttt.stream()
                .filter(p -> "SHOPEEPAY".equalsIgnoreCase(p.getMaPhuongThuc()) ||
                             "SHOPEEPAY".equalsIgnoreCase(p.getLoaiCong()))
                .findFirst()
                .orElse(null);

        Long ptttShopeePayId = ptttShopeeObj != null ? ptttShopeeObj.getId() : null;

        Long ptttChuyenKhoanId = ptttQrPayId != null ? ptttQrPayId : ptttShopeePayId;

        // Giải mã cấu hình ngân hàng QR Pay từ Admin để POS hiển thị đồng bộ theo DB
        String posQrBankBin = "970415";
        String posQrBankName = "VietinBank";
        String posQrAccountNo = "106886470388";
        String posQrAccountName = "DO HUU BAO NGUYEN";
        String posQrBranch = "CN TP HA NOI - HOI SO";
        String posQrSyntax = "DH {maDonHang}";
        String posQrBackupUrl = "/uploads/qr-vietinbank-shop.jpg";
        if (ptttQrPayObj != null && ptttQrPayObj.getCauHinh() != null && !ptttQrPayObj.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(ptttQrPayObj.getCauHinh());
                if (json.has("maNganHang") && !json.get("maNganHang").asText().isBlank()) posQrBankBin = json.get("maNganHang").asText().trim();
                if (json.has("tenNganHang") && !json.get("tenNganHang").asText().isBlank()) posQrBankName = json.get("tenNganHang").asText().trim();
                if (json.has("soTaiKhoan") && !json.get("soTaiKhoan").asText().isBlank()) posQrAccountNo = json.get("soTaiKhoan").asText().trim();
                if (json.has("tenChuTaiKhoan") && !json.get("tenChuTaiKhoan").asText().isBlank()) posQrAccountName = json.get("tenChuTaiKhoan").asText().trim();
                if (json.has("chiNhanh") && !json.get("chiNhanh").asText().isBlank()) posQrBranch = json.get("chiNhanh").asText().trim();
                if (json.has("cuPhapChuyenKhoan") && !json.get("cuPhapChuyenKhoan").asText().isBlank()) posQrSyntax = json.get("cuPhapChuyenKhoan").asText().trim();
                if (json.has("qrCodeUrl") && !json.get("qrCodeUrl").asText().isBlank()) posQrBackupUrl = json.get("qrCodeUrl").asText().trim();
            } catch (Exception ignored) {
            }
        }

        // Giải mã cấu hình ShopeePay EMVCo QR từ Admin để POS sinh mã QR quét thật
        String posShopeeQrRaw = vn.fpoly.simplain.service.payment.ShopeePayService.SHOPEEPAY_DEFAULT_QR_RAW;
        String posShopeeMerchantName = vn.fpoly.simplain.service.payment.ShopeePayService.SHOPEEPAY_DEFAULT_ACCOUNT_NAME;
        String posShopeeBackupUrl = vn.fpoly.simplain.service.payment.ShopeePayService.SHOPEEPAY_DEFAULT_QR_BACKUP;
        if (ptttShopeeObj != null && ptttShopeeObj.getCauHinh() != null && !ptttShopeeObj.getCauHinh().isBlank()) {
            try {
                com.fasterxml.jackson.databind.JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(ptttShopeeObj.getCauHinh());
                if (json.has("qr_raw") && !json.get("qr_raw").asText().isBlank()) posShopeeQrRaw = json.get("qr_raw").asText().trim();
                if (json.has("ten_chu_vi") && !json.get("ten_chu_vi").asText().isBlank()) posShopeeMerchantName = json.get("ten_chu_vi").asText().trim();
                if (json.has("qrCodeUrl") && !json.get("qrCodeUrl").asText().isBlank()) posShopeeBackupUrl = json.get("qrCodeUrl").asText().trim();
            } catch (Exception ignored) {
            }
        }

        model.addAttribute("dsHoaDonCho", dsHoaDonCho);
        model.addAttribute("dsPttt", dsPttt);
        model.addAttribute("ptttTienMatId", ptttTienMatId);
        model.addAttribute("ptttQrPayId", ptttQrPayId);
        model.addAttribute("ptttShopeePayId", ptttShopeePayId);
        model.addAttribute("ptttChuyenKhoanId", ptttChuyenKhoanId);
        model.addAttribute("posQrBankBin", posQrBankBin);
        model.addAttribute("posQrBankName", posQrBankName);
        model.addAttribute("posQrAccountNo", posQrAccountNo);
        model.addAttribute("posQrAccountName", posQrAccountName);
        model.addAttribute("posQrBranch", posQrBranch);
        model.addAttribute("posQrSyntax", posQrSyntax);
        model.addAttribute("posQrBackupUrl", posQrBackupUrl);
        model.addAttribute("posShopeeMerchantName", posShopeeMerchantName);
        model.addAttribute("posShopeeQrRaw", posShopeeQrRaw);
        model.addAttribute("posShopeeBackupUrl", posShopeeBackupUrl);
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
        model.addAttribute("danhSachMauSac", mauSacRepository.findAll());
        model.addAttribute("danhSachKichThuoc", kichThuocRepository.findAll());
        model.addAttribute("nhanVienHienTai", actor);
        // Giao ca: chỉ trạng thái ca (mã, chủ ca, giờ mở), KHÔNG có số tiền/số đơn (đếm mù)
        model.addAttribute("caHienTai", giaoCaService.layCaHienTai(actor));
        model.addAttribute("menuActive", "pos");
        model.addAttribute("dsTinhThanh", vn.fpoly.simplain.service.PhiVanChuyenService.TINH_THANH_THEO_VUNG.values().stream()
                .flatMap(List::stream).sorted(java.text.Collator.getInstance(new java.util.Locale("vi", "VN"))).toList());

        return "admin/ban-hang-tai-quay/index";
    }

    /**
     * Màn hình khách: mở trên màn thứ 2 ở quầy. Dữ liệu (giỏ hàng, tổng tiền, QR) do màn nhân viên
     * gửi sang qua trình duyệt (BroadcastChannel/localStorage), nên trang không cần dữ liệu từ máy chủ.
     */
    @GetMapping("/admin/ban-hang-tai-quay/man-hinh-khach")
    public String manHinhKhach() {
        return "admin/ban-hang-tai-quay/man-hinh-khach";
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
     * Cập nhật thông tin khách hàng cho hóa đơn chờ.
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/cap-nhat-khach-hang")
    @ResponseBody
    public ResponseEntity<?> capNhatKhachHang(
            @RequestParam("hoaDonChoId") Long hoaDonChoId,
            @RequestParam(name = "khachHangId", required = false) Long khachHangId,
            @RequestParam(name = "tenKhachHang", required = false) String tenKhachHang,
            @RequestParam(name = "soDienThoai", required = false) String soDienThoai) {
        try {
            PosHoaDonChoDto updated = banHangTaiQuayService.capNhatKhachHangChoHoaDon(hoaDonChoId, khachHangId, tenKhachHang, soDienThoai);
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
            @RequestParam(name = "maDanhMucId", required = false) Long maDanhMucId,
            @RequestParam(name = "maMauSacId", required = false) Long maMauSacId,
            @RequestParam(name = "maKichThuocId", required = false) Long maKichThuocId,
            @RequestParam(name = "tonKho", required = false) String tonKho) {
        try {
            List<PosItemDto> ds = banHangTaiQuayService.timKiemBienTheChoPos(q, maDanhMucId, maMauSacId, maKichThuocId, tonKho);
            return ResponseEntity.ok(ds);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Tìm kiếm khách hàng theo Tên, SĐT, Mã KH.
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/khach-hang")
    @ResponseBody
    public ResponseEntity<?> timKiemKhachHang(@RequestParam(name = "q", required = false) String q) {
        try {
            List<KhachHang> ds = banHangTaiQuayService.timKiemKhachHangChoPos(q);
            return ResponseEntity.ok(ds);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Tạo nhanh khách hàng mới ngay trên giao diện POS.
     * Kiểm tra chặt chẽ số điện thoại không được trùng lặp.
     * Nếu trùng, trả về mã lỗi 400 và dữ liệu chi tiết khách hàng cũ để thu ngân chọn ngay.
     */
    @PostMapping("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
    @ResponseBody
    public ResponseEntity<?> taoKhachHangNhanh(@RequestBody PosTaoKhachHangNhanhRequest req) {
        try {
            KhachHang kh = banHangTaiQuayService.taoKhachHangNhanh(req);
            return ResponseEntity.ok(kh);
        } catch (TrungSoDienThoaiException e) {
            Map<String, Object> err = taoErrorMap(e.getMessage());
            err.put("trungSoDienThoai", true);
            err.put("field", "soDienThoai");
            if (e.getKhachHangId() != null) {
                Map<String, Object> khCu = new HashMap<>();
                khCu.put("id", e.getKhachHangId());
                khCu.put("maKhachHang", e.getMaKhachHang());
                khCu.put("hoTen", e.getHoTen());
                khCu.put("soDienThoai", e.getSoDienThoai());
                err.put("khachHangTonTai", khCu);
            }
            return ResponseEntity.badRequest().body(err);
        } catch (IllegalArgumentException e) {
            Map<String, Object> err = taoErrorMap(e.getMessage());
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            if (msg.contains("họ và tên") || msg.contains("họ tên") || msg.contains("tên khách")) {
                err.put("field", "hoTen");
            } else if (msg.contains("số điện thoại") || msg.contains("sđt")) {
                err.put("field", "soDienThoai");
            } else if (msg.contains("email")) {
                err.put("field", "email");
            }
            return ResponseEntity.badRequest().body(err);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Tra cứu thông tin điểm tích lũy Coolcash và hạng hội viên của khách hàng tại quầy.
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/khach-hang/{id}/diem")
    @ResponseBody
    public ResponseEntity<?> layThongTinDiemKhachHang(@PathVariable("id") Long id) {
        try {
            vn.fpoly.simplain.dto.HoiVienResponse info = loyaltyHoiVienService.layThongTinHoiVien(id);
            return ResponseEntity.ok(info);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(taoErrorMap(e.getMessage()));
        }
    }

    /**
     * Danh sách kho voucher đang hiệu lực để thu ngân mở kho chọn nhanh cho khách tại quầy.
     * Tự động đánh giá khả năng áp dụng và mức giảm dự kiến theo tổng tiền hàng + khách hàng hiện tại.
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/voucher")
    @ResponseBody
    public ResponseEntity<?> layDanhSachVoucherTaiQuay(
            @RequestParam(name = "tongTienHang", required = false) java.math.BigDecimal tongTienHang,
            @RequestParam(name = "khachHangId", required = false) Long khachHangId,
            @RequestParam(name = "hinhThucNhanHang", required = false) String hinhThucNhanHang,
            @RequestParam(name = "tinhThanh", required = false) String tinhThanh) {
        // Mã freeship chỉ dùng được cho đơn giao hàng có phí ship (tính như lúc kiểm tra mã)
        final boolean laGiaoHang = "GIAO_HANG".equalsIgnoreCase(hinhThucNhanHang);
        java.math.BigDecimal phiShipTam = java.math.BigDecimal.ZERO;
        if (laGiaoHang && tinhThanh != null && !tinhThanh.isBlank()) {
            phiShipTam = phiVanChuyenService.tinhPhi(tinhThanh, false, tongTienHang).getTongPhi();
        }
        final java.math.BigDecimal phiShip = phiShipTam;
        java.math.BigDecimal tienHang = (tongTienHang != null && tongTienHang.compareTo(java.math.BigDecimal.ZERO) > 0)
                ? tongTienHang : java.math.BigDecimal.ZERO;
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

        java.util.Set<Long> voucherTrongVi = new java.util.HashSet<>();
        if (khachHangId != null) {
            try {
                voucherSoHuuRepository.layDanhSachChuaSuDung(khachHangId)
                        .forEach(vsh -> voucherTrongVi.add(vsh.getMaGiamGiaId()));
            } catch (Exception ignored) {}
        }

        List<java.util.Map<String, Object>> ds = maGiamGiaRepository
                .layDanhSachVoucherKhaDungChoKhachHang(java.time.LocalDateTime.now()).stream()
                .map(v -> {
                    ValidateVoucherResultDto kq = voucherKhachHangService.kiemTraVoucherTaiQuay(
                            v.getMaCode(), tienHang, khachHangId, laGiaoHang, phiShip);

                    java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", v.getId());
                    m.put("maCode", v.getMaCode());
                    m.put("tenVoucher", v.getTenVoucher());
                    m.put("moTa", v.getMoTa());
                    m.put("dieuKien", vn.fpoly.simplain.service.VoucherKhachHangService.moTaDieuKien(v));
                    m.put("loaiGiamGia", v.getLoaiGiamGia());
                    m.put("giaTriGiam", v.getGiaTriGiam());
                    m.put("giamToiDa", v.getGiamToiDa());
                    m.put("giaTriDonToiThieu", v.getGiaTriDonToiThieu() != null ? v.getGiaTriDonToiThieu() : java.math.BigDecimal.ZERO);
                    m.put("hanSuDung", v.getNgayKetThuc() != null ? v.getNgayKetThuc().format(fmt) : "Không giới hạn");
                    Integer luotConLai = null;
                    if (v.getTongSoLuong() != null) {
                        int daDung = v.getSoLuongDaDung() != null ? v.getSoLuongDaDung() : 0;
                        luotConLai = Math.max(0, v.getTongSoLuong() - daDung);
                    }
                    m.put("luotConLai", luotConLai);
                    boolean coTheDung = tienHang.compareTo(java.math.BigDecimal.ZERO) > 0 && kq.isHopLe();
                    m.put("coTheDung", coTheDung);
                    m.put("tienGiamDuKien", coTheDung && kq.getTienGiam() != null ? kq.getTienGiam() : java.math.BigDecimal.ZERO);
                    m.put("soTienConThieu", kq.getSoTienConThieu() != null ? kq.getSoTienConThieu() : java.math.BigDecimal.ZERO);
                    if (tienHang.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                        m.put("lyDoKhongDungDuoc", "Hóa đơn chưa có sản phẩm để áp dụng voucher.");
                    } else {
                        m.put("lyDoKhongDungDuoc", kq.isHopLe() ? null : kq.getThongBao());
                    }
                    m.put("trongViKhach", voucherTrongVi.contains(v.getId()));
                    return m;
                })
                .sorted((a, b) -> {
                    boolean okA = Boolean.TRUE.equals(a.get("coTheDung"));
                    boolean okB = Boolean.TRUE.equals(b.get("coTheDung"));
                    if (okA != okB) return okA ? -1 : 1;
                    java.math.BigDecimal giamA = (java.math.BigDecimal) a.get("tienGiamDuKien");
                    java.math.BigDecimal giamB = (java.math.BigDecimal) b.get("tienGiamDuKien");
                    return giamB.compareTo(giamA);
                })
                .toList();
        return ResponseEntity.ok(ds);
    }

    /**
     * Kiểm tra voucher với tổng tiền hàng của hóa đơn chờ (máy chủ tính số tiền giảm).
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/voucher/kiem-tra")
    @ResponseBody
    public ResponseEntity<?> kiemTraVoucherTaiQuay(
            @RequestParam("maVoucher") String maVoucher,
            @RequestParam("tongTienHang") java.math.BigDecimal tongTienHang,
            @RequestParam(name = "khachHangId", required = false) Long khachHangId,
            @RequestParam(name = "hinhThucNhanHang", required = false) String hinhThucNhanHang,
            @RequestParam(name = "tinhThanh", required = false) String tinhThanh) {
        // Phí ship do máy chủ tự tính theo tỉnh/thành (không tin số gửi từ trình duyệt)
        boolean laGiaoHang = "GIAO_HANG".equalsIgnoreCase(hinhThucNhanHang);
        java.math.BigDecimal phiShip = java.math.BigDecimal.ZERO;
        if (laGiaoHang && tinhThanh != null && !tinhThanh.isBlank()) {
            phiShip = phiVanChuyenService.tinhPhi(tinhThanh, false, tongTienHang).getTongPhi();
        }
        return ResponseEntity.ok(voucherKhachHangService.kiemTraVoucherTaiQuay(maVoucher, tongTienHang, khachHangId, laGiaoHang, phiShip));
    }

    /**
     * Phí vận chuyển cho đơn bán tại quầy nhưng giao đến địa chỉ khách (đã thanh toán tại quầy, không có phí COD).
     */
    @GetMapping("/admin/ban-hang-tai-quay/api/phi-van-chuyen")
    @ResponseBody
    public ResponseEntity<?> tinhPhiVanChuyenTaiQuay(@RequestParam(name = "tinhThanh", required = false) String tinhThanh,
                                                     @RequestParam(name = "tongTienHang", required = false) java.math.BigDecimal tongTienHang) {
        return ResponseEntity.ok(phiVanChuyenService.tinhPhi(tinhThanh, false, tongTienHang));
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
        } catch (vn.fpoly.simplain.exception.GiaoCaException e) {
            // Lỗi giao ca trả đúng status (401/409/400) để giao diện hiện nút Mở ca
            Map<String, Object> err = taoErrorMap(e.getMessage());
            err.put("maLoi", e.getMaLoi());
            return ResponseEntity.status(e.getStatus()).body(err);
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
