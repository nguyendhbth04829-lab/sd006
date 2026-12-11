package vn.fpoly.simplain.controller.advice;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import vn.fpoly.simplain.controller.NhanVienController;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.enums.ChucNangHeThong;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;
import vn.fpoly.simplain.service.NhanVienService;

import java.util.HashSet;
import java.util.Set;

/**
 * Controller Advice tự động nạp thông tin Nhân viên và Tập quyền hạn (quyenSet)
 * vào Model của tất cả các trang quản trị CMS (/admin/**).
 */
@ControllerAdvice(basePackages = "vn.fpoly.simplain.controller")
public class AdminGlobalModelAttributes {

    private final NhanVienService nhanVienService;

    @Autowired
    public AdminGlobalModelAttributes(NhanVienService nhanVienService) {
        this.nhanVienService = nhanVienService;
    }

    @ModelAttribute("nhanVienHienTai")
    public XacThucNhanVienResponse napNhanVienHienTai(HttpServletRequest request) {
        String uri = request != null ? request.getRequestURI() : null;
        if (uri == null || !uri.startsWith("/admin")) {
            return null;
        }

        Object attr = request.getAttribute(PhanQuyenAdminInterceptor.ATTR_NHAN_VIEN_HIEN_TAI);
        if (attr instanceof XacThucNhanVienResponse) {
            return (XacThucNhanVienResponse) attr;
        }

        HttpSession session = request.getSession(false);
        XacThucNhanVienResponse user = null;
        String token = layTokenTuCookie(request);
        if (token != null && !token.isBlank()) {
            try {
                user = nhanVienService.layThongTinNhanVienTuToken(token);
            } catch (Exception ignored) {
                user = null;
            }
        }

        if (user == null && session != null) {
            Object sessionUser = session.getAttribute("nhanVienHienTai");
            if (sessionUser instanceof XacThucNhanVienResponse cached && cached.getId() != null) {
                try {
                    user = nhanVienService.layThongTinNhanVienHoatDongTheoId(cached.getId(), cached.getToken());
                } catch (Exception ignored) {
                    user = null;
                }
            }
        }

        if (session != null) {
            if (user != null) {
                session.setAttribute("nhanVienHienTai", user);
            } else {
                session.removeAttribute("nhanVienHienTai");
            }
        }
        return user;
    }

    @ModelAttribute("nhanVien")
    public XacThucNhanVienResponse napNhanVien(HttpServletRequest request) {
        // Không tự tạo JSESSIONID cho khách vãng lai / API: chỉ lấy session nếu đã có
        HttpSession session = request.getSession(false);
        return napNhanVienHienTai(request);
    }

    @ModelAttribute("quyenSet")
    public Set<String> napQuyenSet(HttpServletRequest request) {
        String uri = request != null ? request.getRequestURI() : null;
        if (uri == null || !uri.startsWith("/admin")) {
            return new HashSet<>();
        }

        XacThucNhanVienResponse user = napNhanVienHienTai(request);
        Set<String> set = new HashSet<>();
        if (user != null) {
            if ("ADMIN".equalsIgnoreCase(user.getMaVaiTro())) {
                set.add("ALL");
                for (ChucNangHeThong cn : ChucNangHeThong.values()) {
                    set.add(cn.getMaQuyen());
                }
            } else if (user.getDanhSachQuyen() != null) {
                set.addAll(ChucNangHeThong.moRongQuyenHieuLuc(user.getDanhSachQuyen()));
            }
        }
        return set;
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (NhanVienController.COOKIE_ADMIN_TOKEN.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
