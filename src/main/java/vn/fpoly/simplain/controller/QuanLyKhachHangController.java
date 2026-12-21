package vn.fpoly.simplain.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.dto.HoiVienResponse;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.GiaoDichThanhToan;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.GiaoDichThanhToanRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.service.KiemTraHauMaiKhachHangService;
import vn.fpoly.simplain.service.LoyaltyHoiVienService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Controller quản lý Khách hàng trong CMS Quản trị:
 * Phân loại rõ ràng giữa Khách hàng lưu tại quầy (POS) và Khách hàng đăng ký tài khoản trực tuyến (Online).
 * Hỗ trợ bộ lọc đa tiêu chí, tra cứu điểm thưởng Loyalty Coolcash, xem lịch sử đơn hàng, và bật/tắt trạng thái.
 */
@Slf4j
@Controller
@RequestMapping("/admin/khach-hang")
@RequiredArgsConstructor
public class QuanLyKhachHangController {

    private final KhachHangRepository khachHangRepository;
    private final DonHangRepository donHangRepository;
    private final GiaoDichThanhToanRepository giaoDichThanhToanRepository;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final PasswordEncoder passwordEncoder;
    private final KiemTraHauMaiKhachHangService kiemTraHauMaiKhachHangService;

    /**
     * Màn hình danh sách và lọc khách hàng theo nguồn (Online / POS) và trạng thái.
     */
    @GetMapping({"", "/", "/hien-thi"})
    public String hienThiDanhSach(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "nguon", required = false, defaultValue = "ALL") String nguon,
            @RequestParam(name = "trangThai", required = false) Integer trangThai,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            Model model) {

        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String nguonChuan = (nguon != null && !nguon.isBlank()) ? nguon.trim().toUpperCase() : "ALL";

        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(5, size));
        Page<KhachHang> pageData = khachHangRepository.locKhachHangAdmin(tuKhoaChuan, nguonChuan, trangThai, pageable);

        Map<Long, KiemTraHauMaiKhachHangService.ThongTinHauMai> mapHauMaiKhachHang = new HashMap<>();
        for (KhachHang khItem : pageData.getContent()) {
            if (khItem != null && khItem.getId() != null) {
                mapHauMaiKhachHang.put(khItem.getId(), kiemTraHauMaiKhachHangService.thongKeHauMai(khItem));
            }
        }

        // Thống kê số lượng theo nhóm
        long tongTatCa = khachHangRepository.count();
        long tongOnline = khachHangRepository.countKhachHangOnline();
        long tongPos = khachHangRepository.countKhachHangPos();
        long tongHoatDong = khachHangRepository.countByTrangThai(1);
        long tongKhoa = khachHangRepository.countByTrangThai(0);

        model.addAttribute("danhSachKhachHang", pageData);
        model.addAttribute("mapHauMaiKhachHang", mapHauMaiKhachHang);
        model.addAttribute("tongTatCa", tongTatCa);
        model.addAttribute("tongOnline", tongOnline);
        model.addAttribute("tongPos", tongPos);
        model.addAttribute("tongHoatDong", tongHoatDong);
        model.addAttribute("tongKhoa", tongKhoa);

        // Tiêu chí tìm kiếm / lọc
        model.addAttribute("tuKhoa", tuKhoaChuan != null ? tuKhoaChuan : "");
        model.addAttribute("nguon", nguonChuan);
        model.addAttribute("trangThai", trangThai);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", pageData.getTotalPages());
        model.addAttribute("totalElements", pageData.getTotalElements());
        model.addAttribute("menuActive", "khach-hang");

        return "admin/khach-hang/hien-thi";
    }

    /**
     * Chuyển đổi trạng thái hoạt động (Kích hoạt / Tạm khóa) của khách hàng.
     */
    @PostMapping("/doi-trang-thai/{id}")
    public String doiTrangThai(@PathVariable("id") Long id,
                               @RequestParam(value = "hoatDong", required = false) Boolean hoatDong,
                               RedirectAttributes redirectAttributes) {
        KhachHang kh = khachHangRepository.findById(id).orElse(null);
        if (kh == null) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", "Không tìm thấy khách hàng cần đổi trạng thái!");
            return "redirect:/admin/khach-hang/hien-thi";
        }

        int trangThaiMoi = (hoatDong != null)
                ? (hoatDong ? 1 : 0)
                : ((kh.getTrangThai() != null && kh.getTrangThai() == 1) ? 0 : 1);
        kh.setTrangThai(trangThaiMoi);
        khachHangRepository.save(kh);

        if (trangThaiMoi == 0) {
            KiemTraHauMaiKhachHangService.ThongTinHauMai hauMai = kiemTraHauMaiKhachHangService.thongKeHauMai(kh);
            if (hauMai.coQuyenHauMai()) {
                redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                        "Đã tạm khóa tài khoản [" + kh.getHoTen() + "] (Chế độ Hạn chế hậu mãi: khách hiện có "
                                + hauMai.moTaNgan()
                                + " nên bị chặn mua hàng mới nhưng vẫn được theo dõi đơn & đổi/trả cho tới khi hoàn tất).");
                return "redirect:/admin/khach-hang/hien-thi";
            }
        }

        String trangThaiText = (trangThaiMoi == 1) ? "KÍCH HOẠT" : "TẠM KHÓA";
        redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                "Đã chuyển trạng thái khách hàng [" + kh.getHoTen() + "] sang: " + trangThaiText + " thành công!");
        return "redirect:/admin/khach-hang/hien-thi";
    }

    /**
     * Khóa / mở khóa tài khoản khách hàng bằng công tắc trên danh sách (không tải lại trang, trả về JSON).
     */
    @PostMapping("/api/doi-trang-thai/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> doiTrangThaiApi(
            @PathVariable("id") Long id,
            @RequestParam(value = "hoatDong", required = false) Boolean hoatDong) {
        KhachHang kh = khachHangRepository.findById(id).orElse(null);
        if (kh == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Không tìm thấy khách hàng cần đổi trạng thái!"));
        }
        boolean hoatDongMoi = (hoatDong != null)
                ? hoatDong
                : !(kh.getTrangThai() != null && kh.getTrangThai() == 1);
        kh.setTrangThai(hoatDongMoi ? 1 : 0);
        khachHangRepository.save(kh);
        String message = (hoatDongMoi ? "Đã mở khóa " : "Đã khóa ") + kh.getHoTen();
        if (!hoatDongMoi) {
            KiemTraHauMaiKhachHangService.ThongTinHauMai hauMai = kiemTraHauMaiKhachHangService.thongKeHauMai(kh);
            if (hauMai.coQuyenHauMai()) {
                message += " (vẫn theo dõi được " + hauMai.moTaNgan() + ")";
            }
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "hoatDong", hoatDongMoi,
                "message", message));
    }

    /**
     * Thêm nhanh khách hàng mới từ trang quản trị CMS.
     */
    @PostMapping("/them-nhanh")
    public String themNhanhKhachHang(
            @RequestParam("hoTen") String hoTen,
            @RequestParam("soDienThoai") String soDienThoai,
            @RequestParam(value = "email", required = false) String email,
            @RequestParam(value = "gioiTinh", required = false) String gioiTinh,
            @RequestParam(value = "ngaySinh", required = false) String ngaySinhStr,
            @RequestParam(value = "matKhau", required = false) String matKhau,
            @RequestParam(value = "laTaiQuay", defaultValue = "false") boolean laTaiQuay,
            RedirectAttributes redirectAttributes) {
        try {
            if (hoTen == null || hoTen.isBlank()) {
                throw new IllegalArgumentException("Họ và tên khách hàng không được để trống!");
            }
            if (soDienThoai == null || soDienThoai.isBlank()) {
                throw new IllegalArgumentException("Số điện thoại không được để trống!");
            }

            String sdtRaw = soDienThoai.trim();
            String sdtChuan = sdtRaw.replaceAll("[^0-9]", "");
            if (sdtChuan.startsWith("84") && sdtChuan.length() >= 10) {
                sdtChuan = "0" + sdtChuan.substring(2);
            }
            if (!sdtChuan.matches("^0[35789][0-9]{8}$")) {
                throw new IllegalArgumentException("Số điện thoại '" + sdtRaw + "' không đúng định dạng di động Việt Nam (10 số, đầu 03, 05, 07, 08, 09)!");
            }

            if (khachHangRepository.existsBySoDienThoai(sdtChuan)) {
                throw new IllegalArgumentException("Số điện thoại '" + sdtChuan + "' đã tồn tại trong hệ thống!");
            }

            String emailChuan;
            if (email != null && !email.isBlank()) {
                String emailTrim = email.trim().toLowerCase();
                if (!emailTrim.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                    throw new IllegalArgumentException("Địa chỉ email không đúng định dạng chuẩn!");
                }
                if (khachHangRepository.existsByEmail(emailTrim)) {
                    throw new IllegalArgumentException("Địa chỉ email '" + emailTrim + "' đã tồn tại trong hệ thống!");
                }
                emailChuan = emailTrim;
            } else if (laTaiQuay) {
                emailChuan = sdtChuan + "@pos.simplain.vn";
            } else {
                throw new IllegalArgumentException("Vui lòng nhập Email cho khách hàng đăng ký trực tuyến!");
            }

            LocalDate ngaySinh = null;
            if (ngaySinhStr != null && !ngaySinhStr.isBlank()) {
                try {
                    ngaySinh = LocalDate.parse(ngaySinhStr.trim());
                } catch (Exception ignored) {
                }
            }

            String maKh = "KH" + System.currentTimeMillis();
            String matKhauTam = null;
            String matKhauHash = null;
            if (!laTaiQuay) {
                if (matKhau != null && !matKhau.isBlank()) {
                    if (matKhau.trim().length() < 6) {
                        throw new IllegalArgumentException("Mật khẩu tài khoản Online phải có ít nhất 6 ký tự!");
                    }
                    matKhauTam = matKhau.trim();
                } else {
                    matKhauTam = "Smpl@" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                }
                matKhauHash = passwordEncoder.encode(matKhauTam);
            }

            KhachHang kh = KhachHang.builder()
                    .maKhachHang(maKh)
                    .hoTen(hoTen.trim())
                    .soDienThoai(sdtChuan)
                    .email(emailChuan)
                    .matKhauHash(matKhauHash)
                    .gioiTinh(gioiTinh != null && !gioiTinh.isBlank() ? gioiTinh.trim() : "Nam")
                    .ngaySinh(ngaySinh)
                    .trangThai(1)
                    .ngayTao(LocalDateTime.now())
                    .build();

            khachHangRepository.save(kh);
            String msg = "Thêm mới khách hàng [" + kh.getHoTen() + "] (" + kh.getTenNguonHienThi() + ") thành công!";
            if (matKhauTam != null) {
                msg += " Mật khẩu đăng nhập tạm thời: " + matKhauTam;
            }
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", msg);
        } catch (Exception ex) {
            log.error("Lỗi thêm nhanh khách hàng: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("thongBaoLoi", ex.getMessage());
        }
        return "redirect:/admin/khach-hang/hien-thi";
    }

    /**
     * API xem chi tiết nhanh thông tin khách hàng, thẻ hội viên và các đơn hàng gần nhất.
     */
    @GetMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> chiTietKhachHangApi(@PathVariable("id") Long id) {
        KhachHang kh = khachHangRepository.findById(id).orElse(null);
        if (kh == null) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> data = new HashMap<>();
        data.put("id", kh.getId());
        data.put("maKhachHang", kh.getMaKhachHang());
        data.put("hoTen", kh.getHoTen());
        data.put("soDienThoai", kh.getSoDienThoai() != null ? kh.getSoDienThoai() : "--");
        data.put("email", kh.getEmail() != null ? kh.getEmail() : "--");
        data.put("gioiTinh", kh.getGioiTinh() != null ? kh.getGioiTinh() : "--");
        data.put("ngaySinh", kh.getNgaySinh() != null ? kh.getNgaySinh().toString() : "--");
        data.put("trangThai", kh.getTrangThai());
        data.put("laTaiQuay", kh.isTaiQuay());
        data.put("tenNguon", kh.getTenNguonHienThi());
        data.put("ngayTao", kh.getNgayTao() != null ? kh.getNgayTao().toString() : "--");

        // Thông tin Loyalty Hội viên
        String hangThanhVien = "Khách hàng mới";
        BigDecimal soDuCoolcash = BigDecimal.ZERO;
        BigDecimal tongChiTieu = BigDecimal.ZERO;
        try {
            HoiVienResponse hoiVien = loyaltyHoiVienService.layThongTinHoiVien(kh.getId());
            if (hoiVien != null) {
                if (hoiVien.getTenHang() != null) hangThanhVien = hoiVien.getTenHang();
                if (hoiVien.getSoDuCoolcash() != null) soDuCoolcash = hoiVien.getSoDuCoolcash();
                if (hoiVien.getTongChiTieuNam() != null) tongChiTieu = hoiVien.getTongChiTieuNam();
            }
        } catch (Exception ex) {
            log.warn("Không lấy được hồ sơ hội viên cho KH #{}: {}", kh.getId(), ex.getMessage());
        }
        data.put("hangThanhVien", hangThanhVien);
        data.put("soDuCoolcash", soDuCoolcash);
        data.put("tongChiTieu", tongChiTieu);

        // Số đơn hàng và đơn hàng gần đây
        long soDonHang = donHangRepository.countByKhachHangId(kh.getId());
        data.put("soDonHang", soDonHang);

        List<DonHang> topDonHang = donHangRepository.findTop5ByKhachHangIdOrderByIdDesc(kh.getId());
        List<Map<String, Object>> donHangList = new ArrayList<>();
        for (DonHang dh : topDonHang) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", dh.getId());
            item.put("maDonHang", dh.getMaDonHang());
            item.put("ngayTao", dh.getNgayTao() != null ? dh.getNgayTao().toString() : "");
            item.put("tongTien", dh.getTongHoaDonBanDau());
            item.put("loaiDonHang", dh.getLoaiDonHang() != null ? dh.getLoaiDonHang() : "ONLINE");
            item.put("tenTrangThai", dh.getTrangThaiDonHang() != null ? dh.getTrangThaiDonHang().getTenTrangThai() : "Đang xử lý");
            item.put("tenPhuongThuc", dh.getPhuongThucThanhToan() != null ? dh.getPhuongThucThanhToan().getTenPhuongThuc() : "--");
            item.put("maPhuongThuc", dh.getPhuongThucThanhToan() != null ? dh.getPhuongThucThanhToan().getMaPhuongThuc() : "");
            item.put("loaiCong", dh.getPhuongThucThanhToan() != null ? dh.getPhuongThucThanhToan().getLoaiCong() : "");
            item.put("trangThaiThanhToan", dh.getTrangThaiThanhToan() != null ? dh.getTrangThaiThanhToan() : "CHUA_THANH_TOAN");
            item.put("daThanhToan", dh.isDaThanhToan());
            donHangList.add(item);
        }
        data.put("danhSachDonHang", donHangList);

        // Lịch sử giao dịch thanh toán gắn với khách hàng (liên kết cổng QR Pay / ShopeePay / ...)
        List<GiaoDichThanhToan> topGiaoDich = giaoDichThanhToanRepository.findTop10ByDonHangKhachHangIdOrderByIdDesc(kh.getId());
        List<Map<String, Object>> giaoDichList = new ArrayList<>();
        for (GiaoDichThanhToan gd : topGiaoDich) {
            Map<String, Object> gdItem = new HashMap<>();
            gdItem.put("id", gd.getId());
            gdItem.put("maGiaoDichNoiBo", gd.getMaGiaoDichNoiBo());
            gdItem.put("maGiaoDichCong", gd.getMaGiaoDichCong() != null ? gd.getMaGiaoDichCong() : "---");
            gdItem.put("maDonHang", gd.getDonHang() != null ? gd.getDonHang().getMaDonHang() : "---");
            gdItem.put("tenPhuongThuc", gd.getPhuongThucThanhToan() != null ? gd.getPhuongThucThanhToan().getTenPhuongThuc() : "--");
            gdItem.put("maPhuongThuc", gd.getPhuongThucThanhToan() != null ? gd.getPhuongThucThanhToan().getMaPhuongThuc() : "");
            gdItem.put("loaiCong", gd.getPhuongThucThanhToan() != null ? gd.getPhuongThucThanhToan().getLoaiCong() : "");
            gdItem.put("soTien", gd.getSoTien());
            gdItem.put("trangThai", gd.getTrangThai());
            gdItem.put("ngayTao", gd.getNgayTao() != null ? gd.getNgayTao().toString() : "--");
            giaoDichList.add(gdItem);
        }
        data.put("danhSachGiaoDich", giaoDichList);

        return ResponseEntity.ok(data);
    }
}
