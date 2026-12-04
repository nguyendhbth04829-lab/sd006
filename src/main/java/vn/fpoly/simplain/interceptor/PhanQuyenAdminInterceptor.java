package vn.fpoly.simplain.interceptor;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.fpoly.simplain.controller.NhanVienController;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.enums.ChucNangHeThong;
import vn.fpoly.simplain.service.NhanVienService;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Interceptor kiểm tra đăng nhập và phân quyền trên toàn bộ đường dẫn /admin/**.
 * Hệ thống có 3 vai trò: Khách hàng (bảng khach_hang, không vào được /admin),
 * Nhân viên (NHAN_VIEN) và Quản trị viên (ADMIN). ADMIN luôn có toàn quyền;
 * NHAN_VIEN chỉ truy cập các nhóm chức năng được gán trong bảng vai_tro_quyen_han.
 */
@Component
public class PhanQuyenAdminInterceptor implements HandlerInterceptor {

    public static final String ATTR_NHAN_VIEN_HIEN_TAI = "SIMPLAIN_AUTH_NHAN_VIEN";

    private final NhanVienService nhanVienService;

    /**
     * Bắt buộc đăng nhập khi vào trang quản trị. Mặc định bật (true).
     * Chỉ bộ kiểm thử MockMvc tắt cờ này (src/test/resources/config/application.properties)
     * để các test cũ không phải đăng nhập trước mỗi request.
     */
    private final boolean yeuCauDangNhap;

    @Autowired
    public PhanQuyenAdminInterceptor(NhanVienService nhanVienService,
                                     @Value("${simplain.admin.yeu-cau-dang-nhap:true}") boolean yeuCauDangNhap) {
        this.nhanVienService = nhanVienService;
        this.yeuCauDangNhap = yeuCauDangNhap;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        // 1. Ngoại lệ: chỉ màn hình đăng nhập, đăng xuất, quên mật khẩu được vào khi CHƯA đăng nhập.
        // Lưu ý: /admin/api/tai-khoan (sửa hồ sơ cá nhân) KHÔNG nằm ở đây — vẫn phải đăng nhập,
        // chỉ là không cần quyền module (xacDinhQuyenYeuCau trả về null).
        if (uri.equals("/admin/dang-nhap") || uri.equals("/admin/dang-xuat") || uri.startsWith("/admin/quen-mat-khau")) {
            return true;
        }

        // 1b. Chống CSRF: yêu cầu tới khu quản trị xuất phát từ TRANG WEB KHÁC (Sec-Fetch-Site: cross-site)
        // không được thực thi — nhiều thao tác xóa/đổi trạng thái cũ vẫn dùng GET.
        boolean laTrangChuQuanTri = uri.equals("/admin") || uri.equals("/admin/") || uri.equals("/admin/dashboard");
        if ("cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))
                && !("GET".equalsIgnoreCase(request.getMethod()) && laTrangChuQuanTri)) {
            if ("GET".equalsIgnoreCase(request.getMethod()) && !laYeuCauAjax(request)) {
                response.sendRedirect("/admin/dashboard");
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu từ trang web khác bị chặn.");
            }
            return false;
        }

        // 2. Xác thực lại nhân viên từ DB (không tin cache HttpSession cũ khi tài khoản bị khóa / thu hồi quyền)
        boolean coThongTinXacThuc = coThongTinDangNhapGuiLen(request);
        XacThucNhanVienResponse nhanVien = layNhanVienTuDbVaDongBoSession(request, response);
        if (nhanVien == null) {
            if (!yeuCauDangNhap && !coThongTinXacThuc) {
                // Chỉ dùng trong môi trường kiểm thử MockMvc khi test ẩn danh (cờ simplain.admin.yeu-cau-dang-nhap=false)
                return true;
            }
            // Chưa đăng nhập hoặc tài khoản vừa bị khóa / vô hiệu hóa: chặn truy cập
            if (laYeuCauAjax(request)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"trangThai\":401,\"thanhCong\":false,\"thongBao\":\"Phiên đăng nhập đã hết hạn, tài khoản bị khóa hoặc bạn chưa đăng nhập.\"}");
                return false;
            }
            response.sendRedirect("/admin/dang-nhap");
            return false;
        }

        request.setAttribute(ATTR_NHAN_VIEN_HIEN_TAI, nhanVien);

        // 3. Xác định quyền yêu cầu cho URI hiện tại
        String quyenYeuCau = xacDinhQuyenYeuCau(uri);
        if (quyenYeuCau == null) {
            // Trang/API chung của khu vực quản trị (ví dụ /admin hoặc /admin/api/tai-khoan/cap-nhat): chỉ cần đã đăng nhập
            return true;
        }

        // 4. Kiểm tra quyền hạn mới nhất từ DB
        Set<String> quyenSet = layTapQuyen(nhanVien);

        // Quản trị viên ADMIN hoặc có quyền ALL luôn được toàn quyền
        if (quyenSet.contains("ALL") || "ADMIN".equalsIgnoreCase(nhanVien.getMaVaiTro())) {
            return true;
        }

        // Kiểm tra quyền cụ thể của module
        if (quyenSet.contains(quyenYeuCau)) {
            return true;
        }

        // 5. Từ chối truy cập (Bị chặn do không đủ quyền)
        if (laYeuCauAjax(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"trangThai\":403,\"thanhCong\":false,\"thongBao\":\"Tài khoản của bạn không có quyền truy cập chức năng [" + quyenYeuCau + "]\"}");
            return false;
        }

        // Bị chặn ngay tại Dashboard thì không chuyển hướng về Dashboard nữa (tránh vòng lặp chuyển hướng)
        if (ChucNangHeThong.DASHBOARD.getMaQuyen().equals(quyenYeuCau)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Tài khoản của bạn chưa được cấp quyền truy cập chức năng nào. Vui lòng liên hệ Quản trị viên.");
            return false;
        }

        // Chuyển hướng về Dashboard với thông báo cảnh báo
        String thongBao = URLEncoder.encode("Tài khoản quyền [" + nhanVien.getTenVaiTro() + "] không có quyền truy cập module này!", StandardCharsets.UTF_8);
        response.sendRedirect("/admin/dashboard?tuChoiQuyen=" + thongBao);
        return false;
    }

    private static boolean laYeuCauAjax(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri != null && (uri.startsWith("/api/") || uri.startsWith("/admin/api/"))) {
            return true;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.contains("application/json")) {
            return true;
        }
        return "XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))
                || (request.getHeader("Accept") != null && request.getHeader("Accept").contains("application/json"));
    }

    public static String xacDinhQuyenYeuCau(String uri) {
        if (uri == null) return null;
        if (uri.startsWith("/api/don-hang")) {
            return ChucNangHeThong.DON_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/san-pham")
                || uri.startsWith("/admin/danh-muc")
                || uri.startsWith("/admin/bien-the")
                || uri.startsWith("/admin/mau-sac")
                || uri.startsWith("/admin/kich-thuoc")
                || uri.startsWith("/admin/chat-lieu")
                || uri.startsWith("/admin/form-dang")
                || uri.startsWith("/admin/video-san-pham")
                || uri.startsWith("/admin/nhap-hang")) {
            return ChucNangHeThong.SAN_PHAM.getMaQuyen();
        }
        if (uri.startsWith("/admin/ban-hang-tai-quay") || uri.startsWith("/admin/pos")) {
            return ChucNangHeThong.BAN_HANG_POS.getMaQuyen();
        }
        if (uri.startsWith("/admin/don-hang")) {
            return ChucNangHeThong.DON_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/doi-tra")) {
            return ChucNangHeThong.DOI_TRA.getMaQuyen();
        }
        if (uri.startsWith("/admin/voucher") || uri.startsWith("/admin/combo") || uri.startsWith("/admin/flash-sale")) {
            return ChucNangHeThong.KHUYEN_MAI.getMaQuyen();
        }
        if (uri.startsWith("/admin/phuong-thuc-thanh-toan") || uri.startsWith("/admin/giao-dich-thanh-toan")) {
            return ChucNangHeThong.THANH_TOAN.getMaQuyen();
        }
        // Đồng bộ với menu: Bộ sưu tập nằm trong nhóm Nội dung, Đánh giá nằm trong nhóm Khách hàng
        if (uri.startsWith("/admin/noi-dung") || uri.startsWith("/admin/bo-suu-tap")) {
            return ChucNangHeThong.NOI_DUNG.getMaQuyen();
        }
        if (uri.startsWith("/admin/khach-hang") || uri.startsWith("/admin/danh-gia")) {
            return ChucNangHeThong.KHACH_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/nhan-vien") || uri.startsWith("/admin/vai-tro")) {
            return ChucNangHeThong.HE_THONG.getMaQuyen();
        }
        if (uri.startsWith("/admin/dashboard") || uri.startsWith("/admin/thong-ke-doanh-thu")) {
            return ChucNangHeThong.DASHBOARD.getMaQuyen();
        }
        return null;
    }

    private boolean coThongTinDangNhapGuiLen(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("nhanVienHienTai") != null) {
            return true;
        }
        return layTokenTuCookie(request) != null;
    }

    private String layTokenTuCookie(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (NhanVienController.COOKIE_ADMIN_TOKEN.equals(c.getName())
                        && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue();
                }
            }
        }
        return null;
    }

    private XacThucNhanVienResponse layNhanVienTuDbVaDongBoSession(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        XacThucNhanVienResponse fresh = null;

        String token = layTokenTuCookie(request);
        if (token != null) {
            try {
                fresh = nhanVienService.layThongTinNhanVienTuToken(token);
            } catch (Exception ignored) {
                fresh = null;
            }
        }

        if (fresh == null && session != null) {
            Object obj = session.getAttribute("nhanVienHienTai");
            if (obj instanceof XacThucNhanVienResponse cached && cached.getId() != null) {
                try {
                    fresh = nhanVienService.layThongTinNhanVienHoatDongTheoId(cached.getId(), cached.getToken());
                } catch (Exception ignored) {
                    fresh = null;
                }
            }
        }

        if (fresh != null) {
            if (session != null) {
                session.setAttribute("nhanVienHienTai", fresh);
            }
            return fresh;
        }

        if (session != null) {
            session.removeAttribute("nhanVienHienTai");
        }
        if (token != null) {
            Cookie clearCookie = new Cookie(NhanVienController.COOKIE_ADMIN_TOKEN, "");
            clearCookie.setPath("/");
            clearCookie.setMaxAge(0);
            response.addCookie(clearCookie);
        }
        return null;
    }

    private Set<String> layTapQuyen(XacThucNhanVienResponse nhanVien) {
        Set<String> set = new HashSet<>();
        if (nhanVien == null) return set;

        if ("ADMIN".equalsIgnoreCase(nhanVien.getMaVaiTro())) {
            set.add("ALL");
            for (ChucNangHeThong cn : ChucNangHeThong.values()) {
                set.add(cn.getMaQuyen());
            }
        } else if (nhanVien.getDanhSachQuyen() != null) {
            set.addAll(nhanVien.getDanhSachQuyen());
        }
        return set;
    }
}
