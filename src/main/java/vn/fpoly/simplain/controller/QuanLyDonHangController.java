package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.LichSuTrangThaiDonHangResponse;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.ChiTietDonHang;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.LichSuTrangThaiDonHang;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.TrangThaiDonHang;
import vn.fpoly.simplain.repository.ChiTietDonHangRepository;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.LichSuTrangThaiDonHangRepository;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.TrangThaiDonHangRepository;
import vn.fpoly.simplain.service.DoiTraService;
import vn.fpoly.simplain.service.DonHangQuaHanThanhToanScheduler;
import vn.fpoly.simplain.service.LoyaltyHoiVienService;
import vn.fpoly.simplain.service.NhanVienService;
import vn.fpoly.simplain.service.QuanLyVanDonService;

import java.math.BigDecimal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller Quản lý Đơn hàng cho Admin (Mod 5 / Đơn hàng - US21, US22).
 * Hỗ trợ tiếp nhận đơn (US21), Cập nhật trạng thái vận đơn & Ghi log lịch sử (US22).
 */
@Slf4j
@Controller
@RequestMapping("/admin/don-hang")
@RequiredArgsConstructor
public class QuanLyDonHangController {

    public static final String COOKIE_ADMIN_TOKEN = "jwt_admin_token";

    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final QuanLyVanDonService quanLyVanDonService;
    private final NhanVienRepository nhanVienRepository;
    private final NhanVienService nhanVienService;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final DonHangQuaHanThanhToanScheduler donHangQuaHanThanhToanScheduler;
    private final vn.fpoly.simplain.service.DonHangService donHangService;

    /**
     * Màn hình danh sách đơn hàng cho Admin (US21).
     */
    @GetMapping("/hien-thi")
    public String hienThiDanhSach(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "maTrangThai", required = false) String maTrangThai,
            @RequestParam(name = "loaiDonHang", required = false) String loaiDonHang,
            @RequestParam(name = "tuNgay", required = false) String tuNgay,
            @RequestParam(name = "denNgay", required = false) String denNgay,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            Model model) {

        try {
            donHangQuaHanThanhToanScheduler.quetVaHuyDonQuaHan();
        } catch (Exception e) {
            log.warn("Lỗi quét đơn quá hạn 15 phút khi mở danh sách đơn hàng: {}", e.getMessage());
        }

        String kw = (tuKhoa != null && !tuKhoa.trim().isEmpty()) ? tuKhoa.trim() : null;
        String st = (maTrangThai != null && !maTrangThai.trim().isEmpty()) ? maTrangThai.trim() : null;
        String ldh = (loaiDonHang != null && !loaiDonHang.trim().isEmpty()) ? loaiDonHang.trim() : null;

        // Lọc theo ngày đặt đơn (US5.02 - Tiêu chí 1): nhận yyyy-MM-dd từ ô chọn ngày, sai định dạng thì bỏ qua.
        // Khoảng lọc tính trọn ngày: từ 00:00 của "Từ ngày" đến hết 23:59:59 của "Đến ngày".
        LocalDate ngayBatDau = docNgay(tuNgay);
        LocalDate ngayKetThuc = docNgay(denNgay);
        if (ngayBatDau != null && ngayKetThuc != null && ngayBatDau.isAfter(ngayKetThuc)) {
            LocalDate tam = ngayBatDau;
            ngayBatDau = ngayKetThuc;
            ngayKetThuc = tam;
        }
        LocalDateTime tuThoiDiem = ngayBatDau != null ? ngayBatDau.atStartOfDay() : null;
        LocalDateTime denTruocThoiDiem = ngayKetThuc != null ? ngayKetThuc.plusDays(1).atStartOfDay() : null;

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.max(size, 1));
        Page<DonHang> trangDonHang = donHangRepository.timKiemPhanTrang(kw, st, ldh, tuThoiDiem, denTruocThoiDiem, pageable);

        List<TrangThaiDonHang> dsTrangThai = trangThaiDonHangRepository.findAll();

        // Số đơn ở từng tab trạng thái, tính theo cùng bộ lọc (từ khóa, loại đơn, khoảng ngày) trừ chính trạng thái
        final String kwLoc = kw;
        final String ldhLoc = ldh;
        final LocalDateTime tuLoc = tuThoiDiem;
        final LocalDateTime denLoc = denTruocThoiDiem;
        java.util.function.Function<String, Long> dem = ma -> donHangRepository
                .timKiemPhanTrang(kwLoc, ma, ldhLoc, tuLoc, denLoc, PageRequest.of(0, 1)).getTotalElements();
        Map<String, Long> soLuongTab = new HashMap<>();
        soLuongTab.put("tat-ca", dem.apply(null));
        for (String ma : new String[]{"CHO_XAC_NHAN", "DANG_XU_LY", "DANG_GIAO", "HOAN_THANH", "DA_HUY", "CHO_HOAN_TIEN"}) {
            soLuongTab.put(ma, dem.apply(ma));
        }

        Map<Long, String> vietQrHoanTienMap = new HashMap<>();
        Map<Long, BigDecimal> soTienHoanMap = new HashMap<>();
        Map<Long, String> noiDungHoanMap = new HashMap<>();
        for (DonHang dh : trangDonHang.getContent()) {
            if ("DA_HOAN_TIEN".equalsIgnoreCase(dh.getTrangThaiHoanTien())
                    || dh.getSoTaiKhoanHoanTien() == null || dh.getSoTaiKhoanHoanTien().isBlank()) {
                continue;
            }
            // Cùng một công thức với ghi chú hoàn tiền: tính từ các dòng hóa đơn, không vượt số khách đã trả
            String maTtHoan = dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getMaTrangThai() : "";
            BigDecimal soTienHoan = vn.fpoly.simplain.service.QuanLyVanDonService.tinhSoTienCanHoan(
                    dh, chiTietDonHangRepository.findByMaDonHangId(dh.getId()), maTtHoan);
            if (soTienHoan.compareTo(BigDecimal.ZERO) <= 0
                    && ("DANG_DOI_TRA".equalsIgnoreCase(maTtHoan) || "DA_TRA_HANG".equalsIgnoreCase(maTtHoan) || "DA_DOI_HANG".equalsIgnoreCase(maTtHoan))) {
                // Hoàn tiền đổi/trả tính ở màn Đổi/Trả; ở đây chỉ giữ cách hiển thị cũ
                soTienHoan = dh.getTongThanhToan() != null ? dh.getTongThanhToan() : BigDecimal.ZERO;
            }
            if (soTienHoan.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            String noiDung = ("HOAN TIEN " + (dh.getMaDonHang() != null ? dh.getMaDonHang() : "")).trim();
            soTienHoanMap.put(dh.getId(), soTienHoan);
            noiDungHoanMap.put(dh.getId(), noiDung);
            String bin = DoiTraService.timMaBinNganHang(dh.getNganHangHoanTien());
            String qrUrl = DoiTraService.taoUrlVietQrHoanTien(
                    bin, dh.getSoTaiKhoanHoanTien().trim(), soTienHoan, noiDung, dh.getChuTaiKhoanHoanTien());
            if (qrUrl != null) {
                vietQrHoanTienMap.put(dh.getId(), qrUrl);
            }
        }

        model.addAttribute("trangDonHang", trangDonHang);
        model.addAttribute("vietQrHoanTienMap", vietQrHoanTienMap);
        model.addAttribute("soTienHoanMap", soTienHoanMap);
        model.addAttribute("noiDungHoanMap", noiDungHoanMap);
        model.addAttribute("dsTrangThai", dsTrangThai);
        model.addAttribute("tuKhoa", tuKhoa != null ? tuKhoa : "");
        model.addAttribute("maTrangThai", maTrangThai != null ? maTrangThai : "");
        model.addAttribute("loaiDonHang", loaiDonHang != null ? loaiDonHang : "");
        model.addAttribute("tuNgay", ngayBatDau != null ? ngayBatDau.toString() : "");
        model.addAttribute("denNgay", ngayKetThuc != null ? ngayKetThuc.toString() : "");
        model.addAttribute("currentPage", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("soLuongTab", soLuongTab);
        model.addAttribute("tongDonHang", soLuongTab.get("tat-ca"));

        return "admin/don-hang/hien-thi";
    }

    /** Đọc ngày dạng yyyy-MM-dd (giá trị của input type="date"); rỗng hoặc sai định dạng trả về null. */
    private static LocalDate docNgay(String giaTri) {
        if (giaTri == null || giaTri.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(giaTri.trim());
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Điều hướng an toàn cho các liên kết cũ /admin/don-hang/chi-tiet/{id} sang màn hình quản lý đơn hàng lọc đúng mã đơn.
     */
    @GetMapping("/chi-tiet/{id}")
    public String dieuHuongChiTietDonHang(@PathVariable("id") Long id) {
        return donHangRepository.findById(id)
                .map(dh -> "redirect:/admin/don-hang/hien-thi?tuKhoa="
                        + java.net.URLEncoder.encode(dh.getMaDonHang(), java.nio.charset.StandardCharsets.UTF_8))
                .orElse("redirect:/admin/don-hang/hien-thi");
    }

    /**
     * API xem chi tiết mặt hàng của đơn hàng (AJAX Modal).
     */
    @GetMapping("/api/chi-tiet/{id}")
    @ResponseBody
    public List<Map<String, Object>> layChiTietDonHang(@PathVariable("id") Long id) {
        // Chỉ trả các trường của dòng hóa đơn đã chụp (không lộ dữ liệu biến thể / khách hàng), kèm màu / size để in hóa đơn
        Map<Long, vn.fpoly.simplain.dto.DonHangItemDto> phanLoai = new HashMap<>();
        donHangRepository.findById(id).ifPresent(dh -> {
            vn.fpoly.simplain.dto.DonHangKhachHangDto dto = donHangService.chuyenDoiDonHangSangDto(dh);
            if (dto != null && dto.getDanhSachItem() != null) {
                dto.getDanhSachItem().forEach(it -> { if (it.getId() != null) phanLoai.put(it.getId(), it); });
            }
        });
        List<Map<String, Object>> ketQua = new java.util.ArrayList<>();
        for (ChiTietDonHang ct : chiTietDonHangRepository.findByMaDonHangId(id)) {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", ct.getId());
            m.put("maBienTheId", ct.getMaBienTheId());
            m.put("maComboId", ct.getMaComboId());
            m.put("nhomComboToken", ct.getNhomComboToken());
            vn.fpoly.simplain.dto.DonHangItemDto pl = phanLoai.get(ct.getId());
            m.put("tenSanPham", ct.getTenSanPham());
            m.put("maSanPham", pl != null ? pl.getMaSanPham() : null);
            m.put("maSku", ct.getMaSku());
            m.put("soLuong", ct.getSoLuong());
            m.put("donGia", ct.getDonGia());
            m.put("thanhTien", ct.getThanhTien());
            m.put("trangThaiItem", ct.getTrangThaiItem());
            m.put("ghiChuItem", ct.getGhiChuItem());
            m.put("tenMau", pl != null ? pl.getTenMau() : null);
            m.put("tenKichThuoc", pl != null ? pl.getTenKichThuoc() : null);
            ketQua.add(m);
        }
        return ketQua;
    }

    /**
     * Cập nhật trạng thái đơn hàng & mã vận đơn, ghi log lịch sử (US22 - Mod 5 - Hưng).
     * Khi chuyển sang HOAN_THANH -> Tự động tích lũy Loyalty Coolcash (US16).
     * Khi chuyển sang DA_HUY / GIAO_THAT_BAI -> bắt buộc lý do; hoàn kho theo ô "Hoàn hàng về kho" (hoanKho, mặc định có),
     * bỏ tích khi hàng hỏng/không đạt (voucher, CoolCash, hoàn tiền vẫn xử lý); lịch sử ghi rõ đã/không hoàn kho.
     * Khi chuyển sang HANG_THAT_LAC hoặc tích Hàng bị mất -> Tồn kho KHÔNG được cộng lại.
     */
    @PostMapping("/cap-nhat-trang-thai/{id}")
    public String capNhatTrangThai(
            @PathVariable("id") Long id,
            @RequestParam("maTrangThai") String maTrangThai,
            @RequestParam(name = "maVanDon", required = false) String maVanDon,
            @RequestParam(name = "donViVanChuyen", required = false) String donViVanChuyen,
            @RequestParam(name = "hangBiThatLac", defaultValue = "false") Boolean hangBiThatLac,
            @RequestParam(name = "chiTietBiMatIds", required = false) List<Long> chiTietBiMatIds,
            @RequestParam(name = "ghiChu", required = false) String ghiChu,
            @RequestParam(name = "hoanKho", defaultValue = "true") Boolean hoanKho,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            if (!"DA_HUY".equalsIgnoreCase(maTrangThai) && quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(id)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi",
                        "Đơn hàng đã quá 15 phút chưa thanh toán trực tuyến và đã được hệ thống tự động hủy. Admin không thể xác nhận đơn này!");
                return "redirect:/admin/don-hang/hien-thi";
            }
            NhanVien actor = layNhanVienHienTai(request, session);
            CapNhatTrangThaiVanDonRequest req = CapNhatTrangThaiVanDonRequest.builder()
                    .maTrangThai(maTrangThai)
                    .maVanDon(maVanDon)
                    .donViVanChuyen(donViVanChuyen)
                    .hangBiThatLac(hangBiThatLac)
                    .chiTietBiMatIds(chiTietBiMatIds)
                    .ghiChu(ghiChu)
                    .hoanKho(hoanKho)
                    .build();

            DonHang donHang = quanLyVanDonService.capNhatTrangThaiVanDon(id, req, actor);

            String thongBao = "Cập nhật đơn hàng #" + donHang.getMaDonHang() + " sang trạng thái ["
                    + donHang.getTrangThaiDonHang().getTenTrangThai() + "]";
            if (chiTietBiMatIds != null && !chiTietBiMatIds.isEmpty()) {
                thongBao += " (Đã đánh dấu " + chiTietBiMatIds.size() + " món bị mất - Tồn kho KHÔNG cộng lại, các món còn lại giữ nguyên)";
            } else if (Boolean.TRUE.equals(hangBiThatLac) || "HANG_THAT_LAC".equalsIgnoreCase(maTrangThai)) {
                thongBao += " (Hàng thất lạc toàn bộ - Tồn kho KHÔNG cộng lại)";
            } else if ("DA_HUY".equalsIgnoreCase(maTrangThai) || "GIAO_THAT_BAI".equalsIgnoreCase(maTrangThai)) {
                thongBao += Boolean.FALSE.equals(hoanKho) ? " (Không hoàn kho: hàng hỏng/không đạt)" : " (Đã hoàn hàng về kho)";
            }
            thongBao += " và đã ghi nhận log lịch sử thành công!";

            redirectAttributes.addFlashAttribute("thongBaoThanhCong", thongBao);
            redirectAttributes.addFlashAttribute("donHangVuaCapNhatId", donHang.getId());
        } catch (Exception e) {
            log.error("Lỗi cập nhật trạng thái đơn hàng ID {}: {}", id, e.getMessage());
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }

        return "redirect:/admin/don-hang/hien-thi";
    }

    /**
     * Xác nhận đơn hàng đã thanh toán (chuyển khoản / cổng thanh toán / COD đã đối soát).
     */
    @PostMapping("/xac-nhan-thanh-toan/{id}")
    public String xacNhanThanhToan(
            @PathVariable("id") Long id,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            if (quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(id)) {
                redirectAttributes.addFlashAttribute("thongBaoLoi",
                        "Đơn hàng đã quá 15 phút chưa thanh toán trực tuyến và đã được hệ thống tự động hủy!");
                return "redirect:/admin/don-hang/hien-thi";
            }
            NhanVien actor = layNhanVienHienTai(request, session);
            DonHang donHang = quanLyVanDonService.xacNhanThanhToan(id, actor);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã xác nhận thanh toán cho đơn #" + donHang.getMaDonHang() + ".");
            redirectAttributes.addFlashAttribute("donHangVuaCapNhatId", donHang.getId());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/don-hang/hien-thi";
    }

    /**
     * API xem Lịch sử thay đổi trạng thái & hành trình vận đơn (Tracking Timeline - US22).
     */
    @GetMapping("/api/lich-su/{id}")
    @ResponseBody
    public List<LichSuTrangThaiDonHangResponse> layLichSuDonHang(@PathVariable("id") Long id) {
        return quanLyVanDonService.layLichSuDonHang(id);
    }

    /**
     * API AJAX Cập nhật trạng thái & mã vận đơn nhanh từ Client (US22).
     */
    @PostMapping("/api/cap-nhat-trang-thai/{id}")
    @ResponseBody
    public ResponseEntity<?> capNhatTrangThaiAjax(
            @PathVariable("id") Long id,
            @RequestBody CapNhatTrangThaiVanDonRequest req,
            HttpServletRequest request,
            HttpSession session) {
        try {
            if (req != null && !"DA_HUY".equalsIgnoreCase(req.getMaTrangThai())
                    && quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(id)) {
                Map<String, Object> err = new HashMap<>();
                err.put("success", false);
                err.put("message", "Đơn hàng đã quá 15 phút chưa thanh toán trực tuyến và đã được hệ thống tự động hủy. Admin không thể xác nhận đơn này!");
                return ResponseEntity.badRequest().body(err);
            }
            NhanVien actor = layNhanVienHienTai(request, session);
            DonHang donHang = quanLyVanDonService.capNhatTrangThaiVanDon(id, req, actor);

            Map<String, Object> res = new HashMap<>();
            res.put("success", true);
            res.put("message", "Cập nhật trạng thái đơn hàng thành công!");
            res.put("donHangId", donHang.getId());
            res.put("maDonHang", donHang.getMaDonHang());
            res.put("maVanDon", donHang.getMaVanDon());
            res.put("maTrangThai", donHang.getTrangThaiDonHang().getMaTrangThai());
            res.put("tenTrangThai", donHang.getTrangThaiDonHang().getTenTrangThai());
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(err);
        }
    }

    /**
     * Admin xác nhận hoàn tiền cho đơn thanh toán trước và gửi bill chuyển khoản cho khách.
     */
    @PostMapping("/xac-nhan-hoan-tien/{id}")
    public String xacNhanHoanTien(
            @PathVariable("id") Long id,
            @RequestParam(name = "maGiaoDichHoanTien", required = false) String maGiaoDich,
            @RequestParam(name = "anhBillUrl", required = false) String anhBillUrl,
            @RequestParam(name = "anhBillFile", required = false) MultipartFile anhBillFile,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            DonHang donHang = donHangRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Đơn hàng không tồn tại!"));

            String billPath = (anhBillUrl != null && !anhBillUrl.isBlank()) ? anhBillUrl.trim() : null;
            if (anhBillFile != null && !anhBillFile.isEmpty()) {
                Path folder = Paths.get("uploads", "refunds");
                if (!Files.exists(folder)) {
                    Files.createDirectories(folder);
                }
                String originalName = anhBillFile.getOriginalFilename();
                String ext = (originalName != null && originalName.contains("."))
                        ? originalName.substring(originalName.lastIndexOf("."))
                        : ".jpg";
                String fileName = "refund_" + id + "_" + System.currentTimeMillis() + ext;
                Files.copy(anhBillFile.getInputStream(), folder.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
                billPath = "/uploads/refunds/" + fileName;
            }

            if (billPath == null && (donHang.getAnhBillHoanTien() == null || donHang.getAnhBillHoanTien().isBlank())) {
                redirectAttributes.addFlashAttribute("thongBaoLoi",
                        "Vui lòng tải lên ảnh biên lai chuyển tiền hoàn cho khách hàng trước khi xác nhận đã hoàn tiền!");
                return "redirect:/admin/don-hang/hien-thi";
            }

            if (billPath != null) {
                donHang.setAnhBillHoanTien(billPath);
            }
            donHang.setMaGiaoDichHoanTien(maGiaoDich != null ? maGiaoDich.trim() : null);
            donHang.setNgayHoanTien(LocalDateTime.now());
            donHang.setTrangThaiHoanTien("DA_HOAN_TIEN");
            donHang.setNgayCapNhat(LocalDateTime.now());
            donHangRepository.save(donHang);

            // Ghi log lịch sử hoàn tiền (US35)
            NhanVien actor = layNhanVienHienTai(request, session);
            String lyDoHoanTien = (donHang.getTrangThaiDonHang() != null && "DA_HUY".equalsIgnoreCase(donHang.getTrangThaiDonHang().getMaTrangThai()))
                    ? "đơn hàng đã hủy"
                    : "sản phẩm bị thất lạc / đổi trả";
            LichSuTrangThaiDonHang logRefund = LichSuTrangThaiDonHang.builder()
                    .donHang(donHang)
                    .trangThaiMoi(donHang.getTrangThaiDonHang())
                    .nguoiThucHien(actor)
                    .ghiChu("Shop đã hoàn tiền thành công cho " + lyDoHoanTien
                            + (maGiaoDich != null && !maGiaoDich.isBlank() ? " (Mã GD: " + maGiaoDich.trim() + ")" : "")
                            + ". Quý khách vui lòng kiểm tra tài khoản ngân hàng hoặc xem biên lai chuyển khoản.")
                    .ngayChuyen(LocalDateTime.now())
                    .build();
            lichSuTrangThaiDonHangRepository.save(logRefund);

            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Đã xác nhận hoàn tiền và gửi bill thành công cho khách hàng đơn #" + donHang.getMaDonHang() + "!");
            redirectAttributes.addFlashAttribute("donHangVuaCapNhatId", donHang.getId());
        } catch (Exception e) {
            log.error("Lỗi xác nhận hoàn tiền: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Lỗi hoàn tiền: " + e.getMessage());
        }
        return "redirect:/admin/don-hang/hien-thi";
    }

    /**
     * Tiện ích lấy thông tin Nhân viên đang đăng nhập phiên làm việc CMS.
     */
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
