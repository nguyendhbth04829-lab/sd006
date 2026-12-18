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
                ghiJsonLoiQuyen(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Phiên đăng nhập đã hết hạn, tài khoản bị khóa hoặc bạn chưa đăng nhập. Vui lòng tải lại trang để đăng nhập lại.");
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
            ChucNangHeThong cnYeuCau = ChucNangHeThong.timTheoMa(quyenYeuCau);
            String tenMaQuyenBaoLoi = (cnYeuCau != null && cnYeuCau.getMaQuyenNhomCha() != null)
                    ? cnYeuCau.getMaQuyenNhomCha() + "] (" + quyenYeuCau + ")"
                    : quyenYeuCau + "]";
            ghiJsonLoiQuyen(response, HttpServletResponse.SC_FORBIDDEN,
                    "Tài khoản của bạn không có quyền truy cập chức năng [" + tenMaQuyenBaoLoi + ". Vui lòng tải lại trang để cập nhật quyền mới nhất.");
            return false;
        }

        // Bị chặn ngay tại Dashboard: chuyển sang trang hợp lệ đầu tiên mà nhân viên có quyền (tránh lặp) hoặc trả 403
        if (ChucNangHeThong.DASHBOARD.getMaQuyen().equals(quyenYeuCau)) {
            String trangHopLe = ChucNangHeThong.timTrangDauTienDuocPhep(quyenSet);
            if (trangHopLe != null && !trangHopLe.equals("/admin/dashboard")) {
                String tuChoi = request.getParameter("tuChoiQuyen");
                String suffix = (tuChoi != null && !tuChoi.isBlank())
                        ? "?tuChoiQuyen=" + URLEncoder.encode(tuChoi, StandardCharsets.UTF_8)
                        : "";
                response.sendRedirect(trangHopLe + suffix);
                return false;
            }
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Tài khoản của bạn chưa được cấp quyền truy cập chức năng nào. Vui lòng liên hệ Quản trị viên.");
            return false;
        }

        // Chuyển hướng về Dashboard với thông báo cảnh báo
        String thongBao = URLEncoder.encode("Tài khoản quyền [" + nhanVien.getTenVaiTro() + "] không có quyền truy cập trang này!", StandardCharsets.UTF_8);
        response.sendRedirect("/admin/dashboard?tuChoiQuyen=" + thongBao);
        return false;
    }

    private static void ghiJsonLoiQuyen(HttpServletResponse response, int status, String msg) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        String safeMsg = msg.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"trangThai\":" + status
                + ",\"thanhCong\":false,\"success\":false"
                + ",\"thongBao\":\"" + safeMsg
                + "\",\"message\":\"" + safeMsg
                + "\",\"error\":\"" + safeMsg + "\"}");
    }

    private static boolean laYeuCauAjax(HttpServletRequest request) {
        String uri = request.getRequestURI();
        // Mọi route API (kể cả /admin/ban-hang-tai-quay/api/**, /admin/giao-ca/api/**) luôn trả JSON 401/403, không 302 HTML
        if (uri != null && (uri.startsWith("/api/") || uri.startsWith("/admin/api/") || uri.contains("/api/"))) {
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
        if (uri.startsWith("/admin/dashboard")) {
            return ChucNangHeThong.DASHBOARD.getMaQuyen();
        }
        if (uri.startsWith("/admin/thong-ke-doanh-thu")) {
            return ChucNangHeThong.THONG_KE_DOANH_THU.getMaQuyen();
        }
        if (uri.startsWith("/admin/ban-hang-tai-quay") || uri.startsWith("/admin/pos")
                || uri.startsWith("/admin/giao-ca")) {
            return ChucNangHeThong.BAN_HANG_POS.getMaQuyen();
        }
        if (uri.startsWith("/admin/don-hang")) {
            return ChucNangHeThong.DON_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/doi-tra")) {
            return ChucNangHeThong.DOI_TRA.getMaQuyen();
        }
        if (uri.startsWith("/admin/san-pham")) {
            return ChucNangHeThong.SAN_PHAM.getMaQuyen();
        }
        if (uri.startsWith("/admin/bien-the")) {
            return ChucNangHeThong.BIEN_THE.getMaQuyen();
        }
        if (uri.startsWith("/admin/video-san-pham")) {
            return ChucNangHeThong.VIDEO_SAN_PHAM.getMaQuyen();
        }
        if (uri.startsWith("/admin/danh-muc")) {
            return ChucNangHeThong.DANH_MUC.getMaQuyen();
        }
        if (uri.startsWith("/admin/mau-sac")) {
            return ChucNangHeThong.MAU_SAC.getMaQuyen();
        }
        if (uri.startsWith("/admin/kich-thuoc")) {
            return ChucNangHeThong.KICH_THUOC.getMaQuyen();
        }
        if (uri.startsWith("/admin/chat-lieu")) {
            return ChucNangHeThong.CHAT_LIEU.getMaQuyen();
        }
        if (uri.startsWith("/admin/form-dang")) {
            return ChucNangHeThong.FORM_DANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/nhap-hang")) {
            return ChucNangHeThong.NHAP_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/khach-hang")) {
            return ChucNangHeThong.KHACH_HANG.getMaQuyen();
        }
        if (uri.startsWith("/admin/danh-gia")) {
            return ChucNangHeThong.DANH_GIA.getMaQuyen();
        }
        if (uri.startsWith("/admin/voucher")) {
            return ChucNangHeThong.VOUCHER.getMaQuyen();
        }
        if (uri.startsWith("/admin/combo")) {
            return ChucNangHeThong.COMBO.getMaQuyen();
        }
        if (uri.startsWith("/admin/flash-sale")) {
            return ChucNangHeThong.FLASH_SALE.getMaQuyen();
        }
        if (uri.startsWith("/admin/noi-dung/banner")) {
            return ChucNangHeThong.BANNER.getMaQuyen();
        }
        if (uri.startsWith("/admin/bo-suu-tap")) {
            return ChucNangHeThong.BO_SUU_TAP.getMaQuyen();
        }
        if (uri.startsWith("/admin/noi-dung")) {
            return ChucNangHeThong.BLOG.getMaQuyen();
        }
        if (uri.startsWith("/admin/phuong-thuc-thanh-toan")) {
            return ChucNangHeThong.PHUONG_THUC_THANH_TOAN.getMaQuyen();
        }
        if (uri.startsWith("/admin/giao-dich-thanh-toan")) {
            return ChucNangHeThong.GIAO_DICH_THANH_TOAN.getMaQuyen();
        }
        if (uri.startsWith("/admin/nhan-vien")) {
            return ChucNangHeThong.NHAN_VIEN.getMaQuyen();
        }
        if (uri.startsWith("/admin/vai-tro")) {
            return ChucNangHeThong.VAI_TRO.getMaQuyen();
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

    /**
     * Lấy thông tin nhân viên đang đăng nhập từ request attribute (đã xác thực bởi interceptor) hoặc session.
     */
    public XacThucNhanVienResponse layNhanVienDangNhap(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object attr = request.getAttribute(ATTR_NHAN_VIEN_HIEN_TAI);
        if (attr instanceof XacThucNhanVienResponse nv) {
            return nv;
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object sessObj = session.getAttribute("nhanVienHienTai");
            if (sessObj instanceof XacThucNhanVienResponse nv) {
                return nv;
            }
        }
        return null;
    }

    /**
     * Kiểm tra nhân viên hiện tại có quyền xem Giá vốn (AVCO) hay không.
     * Chỉ Quản trị viên (ADMIN) hoặc nhân viên có quyền Nhập hàng / Thống kê doanh thu được xem.
     */
    public boolean coQuyenXemGiaVon(HttpServletRequest request) {
        XacThucNhanVienResponse nv = layNhanVienDangNhap(request);
        if (nv == null) {
            return !yeuCauDangNhap;
        }
        if ("ADMIN".equalsIgnoreCase(nv.getMaVaiTro())) {
            return true;
        }
        Set<String> quyenSet = layTapQuyen(nv);
        return quyenSet.contains("ALL")
                || quyenSet.contains(ChucNangHeThong.NHAP_HANG.getMaQuyen())
                || quyenSet.contains(ChucNangHeThong.THONG_KE_DOANH_THU.getMaQuyen());
    }

    /**
     * Kiểm tra nhân viên hiện tại có quyền điều chỉnh Giá vốn thủ công hay không (chỉ ADMIN).
     */
    public boolean coQuyenDieuChinhGiaVon(HttpServletRequest request) {
        XacThucNhanVienResponse nv = layNhanVienDangNhap(request);
        if (nv == null) {
            return !yeuCauDangNhap;
        }
        return "ADMIN".equalsIgnoreCase(nv.getMaVaiTro()) || layTapQuyen(nv).contains("ALL");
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
            set.addAll(ChucNangHeThong.moRongQuyenHieuLuc(nhanVien.getDanhSachQuyen()));
        }
        return set;
    }
}
