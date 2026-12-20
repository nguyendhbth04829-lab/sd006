package vn.fpoly.simplain.controller.advice;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import vn.fpoly.simplain.entity.BannerQuangCao;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.service.BannerQuangCaoService;
import vn.fpoly.simplain.service.DanhMucService;
import vn.fpoly.simplain.service.KhachHangService;

import java.util.Collections;
import java.util.List;

/**
 * Nạp dữ liệu cho header dùng chung của các trang khách hàng
 * (templates/fragments/header-khach.html): cây danh mục cho mega menu
 * và khách hàng đang đăng nhập. Chỉ chạy cho trang HTML phía cửa hàng,
 * bỏ qua /admin, /api và các lời gọi fetch/JSON.
 */
@ControllerAdvice(basePackages = "vn.fpoly.simplain.controller")
public class StoreHeaderModelAttributes {

    private static final String COOKIE_TOKEN = "jwt_token";

    private final DanhMucService danhMucService;
    private final KhachHangService khachHangService;

    @Autowired(required = false)
    private BannerQuangCaoService bannerQuangCaoService;

    public StoreHeaderModelAttributes(DanhMucService danhMucService, KhachHangService khachHangService) {
        this.danhMucService = danhMucService;
        this.khachHangService = khachHangService;
    }

    /** Banner chân trang (FOOTER) dùng chung cho các trang storefront (trừ trang thanh toán). */
    @ModelAttribute("footerDanhSachBanner")
    public List<BannerQuangCao> napBannerFooter(HttpServletRequest request) {
        if (!laTrangCuaHang(request) || bannerQuangCaoService == null) return Collections.emptyList();
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/thanh-toan")) return Collections.emptyList();
        try {
            return bannerQuangCaoService.layBannerTheoViTri("FOOTER");
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @ModelAttribute("headerCayDanhMuc")
    public List<DanhMuc> napCayDanhMucHeader(HttpServletRequest request) {
        if (!laTrangCuaHang(request)) return Collections.emptyList();
        try {
            return danhMucService.layCayDanhMuc(null, true);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** Mega menu Nam / Nữ trên header (dựng từ cây danh mục thật trong CSDL). */
    @ModelAttribute("headerMenuGioiTinh")
    public List<DanhMucService.MenuGioiTinh> napMenuGioiTinhHeader(HttpServletRequest request) {
        if (!laTrangCuaHang(request)) return Collections.emptyList();
        try {
            return danhMucService.layMenuTheoGioiTinh();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * Khách hàng đang đăng nhập cho header. Cookie JWT là nguồn chuẩn (giống các controller);
     * dùng bản lưu trong session nếu có để khỏi truy vấn lại.
     */
    @ModelAttribute("headerKhachHang")
    public Object napKhachHangHeader(HttpServletRequest request) {
        if (!laTrangCuaHang(request)) return null;
        String token = layTokenTuCookie(request);
        if (token == null || token.isBlank()) return null;

        try {
            try {
                return khachHangService.layThongTinTuToken(token);
            } catch (Exception khoa) {
                // Tài khoản bị khóa nhưng còn hậu mãi (đơn đang giao / đổi trả) vẫn đăng nhập để theo dõi đơn:
                // header phải hiện tên khách thay vì nút "Đăng nhập".
                return khachHangService.layThongTinTuTokenChoHauMai(token);
            }
        } catch (Exception e) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute("khachHangHienTai");
            }
            return null;
        }
    }

    private boolean laTrangCuaHang(HttpServletRequest request) {
        if (request == null) return false;
        String method = request.getMethod();
        if (!"GET".equalsIgnoreCase(method) && !"POST".equalsIgnoreCase(method)) return false;

        String uri = request.getRequestURI();
        if (uri == null
                || uri.startsWith("/admin")
                || uri.startsWith("/api")
                || uri.contains("/api/")
                || uri.startsWith("/css/")
                || uri.startsWith("/js/")
                || uri.startsWith("/images/")
                || uri.startsWith("/uploads/")
                || uri.startsWith("/favicon")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/docs")) {
            return false;
        }

        if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))) {
            return false;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("application/json")) {
            return false;
        }
        String accept = request.getHeader("Accept");
        if (accept != null && !accept.isBlank()) {
            String acceptLower = accept.toLowerCase();
            if (!acceptLower.contains("text/html") && !acceptLower.contains("*/*")) {
                return false;
            }
        }
        return true;
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_TOKEN.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }
}
