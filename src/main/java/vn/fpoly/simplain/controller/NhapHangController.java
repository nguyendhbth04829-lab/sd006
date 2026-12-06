package vn.fpoly.simplain.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.fpoly.simplain.entity.NhaCungCap;
import vn.fpoly.simplain.service.NhapHangService;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller Quản lý Nhà cung cấp (US8.01).
 */
@Slf4j
@Controller
@RequestMapping("/admin/nhap-hang")
@RequiredArgsConstructor
public class NhapHangController {

    private final NhapHangService nhapHangService;

    @GetMapping("/nha-cung-cap")
    public String danhSachNhaCungCap(@RequestParam(required = false) String q,
                                     @RequestParam(required = false, defaultValue = "TAT_CA") String trangThai,
                                     Model model) {
        nhapHangService.khoiTaoNhaCungCapChinhHangMacDinh();
        model.addAttribute("listNhaCungCap", nhapHangService.timKiemNhaCungCap(q, trangThai));
        model.addAttribute("tuKhoa", q != null ? q : "");
        model.addAttribute("trangThaiHienTai", trangThai);
        model.addAttribute("demTatCa", nhapHangService.demNhaCungCapTatCa());
        model.addAttribute("demDangHopTac", nhapHangService.demNhaCungCapDangHopTac());
        model.addAttribute("demNgungHopTac", nhapHangService.demNhaCungCapNgungHopTac());
        if (!model.containsAttribute("nccForm")) {
            model.addAttribute("nccForm", new NhaCungCap());
        }
        return "admin/nhap-hang/nha-cung-cap";
    }

    @PostMapping("/nha-cung-cap/luu")
    public String luuNhaCungCap(@ModelAttribute("nccForm") NhaCungCap ncc, RedirectAttributes redirectAttributes) {
        try {
            nhapHangService.luuNhaCungCap(ncc);
            redirectAttributes.addFlashAttribute("thongBaoThanhCong", "Lưu thông tin nhà cung cấp thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/nhap-hang/nha-cung-cap";
    }

    /**
     * Chuyển đổi trạng thái Hợp tác / Ngưng hợp tác với Nhà cung cấp (GET redirect).
     */
    @GetMapping("/nha-cung-cap/doi-trang-thai")
    public String doiTrangThaiNhaCungCap(@RequestParam Long id, RedirectAttributes redirectAttributes) {
        try {
            NhaCungCap ncc = nhapHangService.doiTrangThaiNhaCungCap(id);
            String trangThaiText = Boolean.TRUE.equals(ncc.getKichHoat()) ? "ĐANG HỢP TÁC" : "NGƯNG HỢP TÁC";
            redirectAttributes.addFlashAttribute("thongBaoThanhCong",
                    "Đã chuyển trạng thái nhà cung cấp [" + ncc.getTenNhaCungCap() + "] sang: " + trangThaiText);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("thongBaoLoi", e.getMessage());
        }
        return "redirect:/admin/nhap-hang/nha-cung-cap";
    }

    /**
     * API JSON Chuyển đổi trạng thái nhanh bằng AJAX.
     */
    @PostMapping("/nha-cung-cap/api/doi-trang-thai")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiDoiTrangThaiNhaCungCap(@RequestParam Long id) {
        Map<String, Object> resp = new HashMap<>();
        try {
            NhaCungCap ncc = nhapHangService.doiTrangThaiNhaCungCap(id);
            resp.put("success", true);
            resp.put("kichHoat", ncc.getKichHoat());
            resp.put("tenNcc", ncc.getTenNhaCungCap());
            resp.put("trangThaiText", Boolean.TRUE.equals(ncc.getKichHoat()) ? "Đang hợp tác" : "Ngưng hợp tác");
            resp.put("message", "Đã " + (Boolean.TRUE.equals(ncc.getKichHoat()) ? "khôi phục hợp tác với" : "ngưng hợp tác với")
                    + " nhà cung cấp [" + ncc.getTenNhaCungCap() + "]!");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(resp);
        }
    }
}
