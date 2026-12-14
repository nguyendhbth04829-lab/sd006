package vn.fpoly.simplain.interceptor;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.fpoly.simplain.controller.KhachHangController;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.dto.XacThucResponse;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.service.KiemTraHauMaiKhachHangService;
import vn.fpoly.simplain.util.JwtUtil;

/**
 * Interceptor kiểm tra trạng thái tài khoản Khách hàng trên các trang cửa hàng & tài khoản.
 * Nếu tài khoản đã bị Admin tạm khóa (trang_thai = 0):
 * - Nếu còn đơn đang xử lý/giao, đơn trong hạn đổi trả (15 ngày), phiếu đổi trả đang mở hoặc đơn chờ hoàn tiền:
 *   chuyển sang Chế độ Hạn chế hậu mãi (chỉ mở /khach-hang/don-hang/** và /khach-hang/doi-tra/**, chặn mua mới).
 * - Nếu không còn quyền hậu mãi nào: xóa phiên và đẩy về đăng nhập?biKhoa=true như khóa cứng.
 */
@Component
public class KiemTraKhoaKhachHangInterceptor implements HandlerInterceptor {

    private final KhachHangRepository khachHangRepository;
    private final JwtUtil jwtUtil;
    private final KiemTraHauMaiKhachHangService kiemTraHauMaiKhachHangService;

    @Autowired
    public KiemTraKhoaKhachHangInterceptor(KhachHangRepository khachHangRepository,
                                           JwtUtil jwtUtil,
                                           @Autowired(required = false) KiemTraHauMaiKhachHangService kiemTraHauMaiKhachHangService) {
        this.khachHangRepository = khachHangRepository;
        this.jwtUtil = jwtUtil;
        this.kiemTraHauMaiKhachHangService = kiemTraHauMaiKhachHangService;
    }

    public KiemTraKhoaKhachHangInterceptor(KhachHangRepository khachHangRepository, JwtUtil jwtUtil) {
        this(khachHangRepository, jwtUtil, null);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = layTokenTuCookie(request);
        HttpSession session = request.getSession(false);
        Object sessionUser = session != null ? session.getAttribute("khachHangHienTai") : null;
        Object sessionKhId = session != null ? session.getAttribute("khach_hang_id") : null;

        // Khách vãng lai (không có cookie jwt_token và không có session khách hàng): cho qua luôn, không query DB
        if (token == null && sessionUser == null && sessionKhId == null) {
            return true;
        }

        KhachHang khachHang = timKhachHangTuPhien(token, sessionUser, sessionKhId);
        if (khachHang != null && Integer.valueOf(0).equals(khachHang.getTrangThai())) {
            KiemTraHauMaiKhachHangService.ThongTinHauMai hauMai = kiemTraHauMaiKhachHangService != null
                    ? kiemTraHauMaiKhachHangService.thongKeHauMai(khachHang)
                    : new KiemTraHauMaiKhachHangService.ThongTinHauMai(0, 0, 0, 0);

            if (hauMai.coQuyenHauMai()) {
                request.setAttribute("taiKhoanBiKhoaHanChe", true);
                request.setAttribute("moTaHauMaiKhachHang", hauMai.moTaNgan());

                if (kiemTraHauMaiKhachHangService.laDuongDanDuocPhepKhiHanChe(request.getRequestURI())) {
                    return true;
                }

                if (laYeuCauAjax(request)) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write(
                            "{\"thanhCong\":false,\"biKhoaHanChe\":true,"
                                    + "\"thongBao\":\"Tài khoản của bạn đang bị tạm khóa (Chế độ hạn chế hậu mãi). Bạn chỉ được theo dõi đơn hàng hiện có và xử lý đổi/trả, không thể mua hàng hoặc thực hiện thao tác này!\"}");
                } else {
                    response.sendRedirect("/khach-hang/don-hang?hanChe=true");
                }
                return false;
            }

            xoaPhienKhachHang(response, session);
            if (laYeuCauAjax(request)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(
                        "{\"thanhCong\":false,\"chuaDangNhap\":true,\"biKhoa\":true,"
                                + "\"thongBao\":\"Tài khoản của bạn đã bị tạm khóa, vui lòng liên hệ quản trị viên!\"}");
            } else {
                response.sendRedirect("/khach-hang/dang-nhap?biKhoa=true");
            }
            return false;
        }

        return true;
    }

    private KhachHang timKhachHangTuPhien(String token, Object sessionUser, Object sessionKhId) {
        if (token != null) {
            try {
                if (jwtUtil.validateToken(token) && !"NHAN_VIEN".equals(jwtUtil.extractUserType(token))) {
                    Long id = jwtUtil.extractCustomerId(token);
                    if (id != null) {
                        KhachHang kh = khachHangRepository.findById(id).orElse(null);
                        if (kh != null) {
                            return kh;
                        }
                    }
                    String subject = jwtUtil.extractSubject(token);
                    if (subject != null && !subject.isBlank()) {
                        return khachHangRepository.findByEmailOrSoDienThoai(subject, subject).orElse(null);
                    }
                }
            } catch (Exception ignored) {
            }
        }

        Long sessionId = trichXuatIdTuSession(sessionUser, sessionKhId);
        if (sessionId != null) {
            return khachHangRepository.findById(sessionId).orElse(null);
        }
        return null;
    }

    private Long trichXuatIdTuSession(Object sessionUser, Object sessionKhId) {
        if (sessionUser instanceof XacThucResponse xt) {
            return xt.getId();
        }
        if (sessionUser instanceof ThongTinKhachHangResponse tt) {
            return tt.getId();
        }
        if (sessionUser instanceof KhachHang kh) {
            return kh.getId();
        }
        if (sessionKhId instanceof Long id) {
            return id;
        }
        return null;
    }

    private void xoaPhienKhachHang(HttpServletResponse response, HttpSession session) {
        Cookie cookie = new Cookie(KhachHangController.COOKIE_TOKEN, "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);

        if (session != null) {
            session.removeAttribute("khachHangHienTai");
            session.removeAttribute("khach_hang_id");
        }
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (KhachHangController.COOKIE_TOKEN.equals(cookie.getName())
                    && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue().trim();
            }
        }
        return null;
    }

    private boolean laYeuCauAjax(HttpServletRequest request) {
        if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))) {
            return true;
        }
        String accept = request.getHeader("Accept");
        if (accept != null && accept.toLowerCase().contains("application/json")) {
            return true;
        }
        String uri = request.getRequestURI();
        return uri != null && (uri.contains("/api/")
                || uri.contains("/toggle/")
                || uri.endsWith("/so-luong")
                || uri.contains("/kiem-tra-dieu-kien/"));
    }
}
