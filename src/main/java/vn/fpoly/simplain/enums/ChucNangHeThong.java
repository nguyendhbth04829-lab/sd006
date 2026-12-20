package vn.fpoly.simplain.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Danh mục toàn bộ Chức năng & Trang Hệ thống phục vụ Phân quyền động theo từng trang (Granular RBAC).
 * Admin có thể cấp phát hoặc thu hồi từng trang riêng lẻ cho các vai trò Nhân viên;
 * vai trò ADMIN luôn giữ toàn quyền cố định.
 */
@Getter
public enum ChucNangHeThong {

    // 1. TỔNG QUAN & BÁO CÁO
    DASHBOARD(
            "DASHBOARD",
            "Dashboard Tổng quan",
            "TỔNG QUAN & BÁO CÁO",
            "fa-solid fa-chart-line",
            "/admin/dashboard",
            "Xem chỉ số kinh doanh tổng hợp, số đơn hôm nay, doanh thu và cảnh báo tồn kho.",
            null,
            true
    ),
    THONG_KE_DOANH_THU(
            "THONG_KE_DOANH_THU",
            "Thống kê Doanh thu chi tiết",
            "TỔNG QUAN & BÁO CÁO",
            "fa-solid fa-chart-pie",
            "/admin/thong-ke-doanh-thu",
            "Xem báo cáo doanh thu Online/POS theo ngày, tháng, biểu đồ và xuất dữ liệu CSV.",
            null,
            true
    ),

    // 2. BÁN HÀNG & ĐƠN HÀNG
    BAN_HANG_POS(
            "BAN_HANG_POS",
            "Bán hàng tại quầy (POS)",
            "BÁN HÀNG & ĐƠN HÀNG",
            "fa-solid fa-cash-register",
            "/admin/ban-hang-tai-quay",
            "Tạo hóa đơn chờ tại quầy, quét mã vạch, áp voucher/điểm và thanh toán.",
            null,
            true
    ),
    DON_HANG(
            "DON_HANG",
            "Quản lý Đơn hàng",
            "BÁN HÀNG & ĐƠN HÀNG",
            "fa-solid fa-box-open",
            "/admin/don-hang/hien-thi",
            "Tra cứu, xác nhận, cập nhật trạng thái đơn hàng và in hóa đơn.",
            null,
            true
    ),
    DOI_TRA(
            "DOI_TRA",
            "Quản lý Đổi / Trả hàng (RMA)",
            "BÁN HÀNG & ĐƠN HÀNG",
            "fa-solid fa-arrows-rotate",
            "/admin/doi-tra/hien-thi",
            "Tiếp nhận, kiểm tra lý do đổi trả của khách, phê duyệt hoặc từ chối yêu cầu RMA.",
            null,
            true
    ),

    // 3. HÀNG HÓA & KHO
    SAN_PHAM(
            "SAN_PHAM",
            "Quản lý Sản phẩm",
            "HÀNG HÓA & KHO",
            "fa-solid fa-shirt",
            "/admin/san-pham/hien-thi",
            "Thêm, sửa, ngừng bán sản phẩm, quản lý album ảnh và mô tả chi tiết.",
            null,
            true
    ),
    BIEN_THE(
            "BIEN_THE",
            "Sản phẩm chi tiết (SPCT) & Tồn kho",
            "HÀNG HÓA & KHO",
            "fa-solid fa-cubes",
            "/admin/bien-the/hien-thi",
            "Quản lý Mã SPCT, giá bán, barcode và tồn kho từng biến thể màu/size.",
            null,
            true
    ),
    VIDEO_SAN_PHAM(
            "VIDEO_SAN_PHAM",
            "Video Sản phẩm",
            "HÀNG HÓA & KHO",
            "fa-solid fa-film",
            "/admin/video-san-pham/hien-thi",
            "Quản lý video giới thiệu và review thực tế gắn trên trang sản phẩm.",
            null,
            true
    ),
    DANH_MUC(
            "DANH_MUC",
            "Danh mục Sản phẩm",
            "HÀNG HÓA & KHO",
            "fa-solid fa-folder-tree",
            "/admin/danh-muc/hien-thi",
            "Thiết lập cây danh mục sản phẩm cha/con và thứ tự hiển thị storefront.",
            null,
            true
    ),
    MAU_SAC(
            "MAU_SAC",
            "Thuộc tính Màu sắc",
            "HÀNG HÓA & KHO",
            "fa-solid fa-palette",
            "/admin/mau-sac/hien-thi",
            "Quản lý bảng màu sắc và mã màu Hex dùng cho biến thể sản phẩm.",
            null,
            true
    ),
    KICH_THUOC(
            "KICH_THUOC",
            "Thuộc tính Kích thước (Size)",
            "HÀNG HÓA & KHO",
            "fa-solid fa-ruler",
            "/admin/kich-thuoc/hien-thi",
            "Quản lý danh mục size S, M, L, XL và thứ tự sắp xếp.",
            null,
            true
    ),
    CHAT_LIEU(
            "CHAT_LIEU",
            "Thuộc tính Chất liệu",
            "HÀNG HÓA & KHO",
            "fa-solid fa-layer-group",
            "/admin/chat-lieu/hien-thi",
            "Quản lý danh mục chất liệu vải (Cotton, Excool, Linen...).",
            null,
            true
    ),
    FORM_DANG(
            "FORM_DANG",
            "Thuộc tính Form dáng",
            "HÀNG HÓA & KHO",
            "fa-solid fa-vest",
            "/admin/form-dang/hien-thi",
            "Quản lý danh mục form dáng sản phẩm (Regular, Slim, Oversize...).",
            null,
            true
    ),
    NHAP_HANG(
            "NHAP_HANG",
            "Nhập hàng & Nhà cung cấp",
            "HÀNG HÓA & KHO",
            "fa-solid fa-truck-ramp-box",
            "/admin/nhap-hang/hien-thi",
            "Tạo phiếu nhập kho, quản lý nhà cung cấp và cộng tồn kho tự động.",
            null,
            true
    ),

    // 4. KHÁCH HÀNG & CHĂM SÓC
    KHACH_HANG(
            "KHACH_HANG",
            "Khách hàng & Hội viên",
            "KHÁCH HÀNG & CHĂM SÓC",
            "fa-solid fa-users",
            "/admin/khach-hang/hien-thi",
            "Tra cứu hồ sơ khách hàng, hạng hội viên, điểm tích lũy và lịch sử đơn.",
            null,
            true
    ),
    DANH_GIA(
            "DANH_GIA",
            "Đánh giá Sản phẩm",
            "KHÁCH HÀNG & CHĂM SÓC",
            "fa-solid fa-star-half-stroke",
            "/admin/danh-gia/hien-thi",
            "Kiểm duyệt, phản hồi và ẩn/hiện đánh giá của khách hàng.",
            null,
            true
    ),

    // 5. KHUYẾN MÃI & MARKETING
    VOUCHER(
            "VOUCHER",
            "Mã giảm giá (Voucher)",
            "KHUYẾN MÃI & MARKETING",
            "fa-solid fa-ticket",
            "/admin/voucher/hien-thi",
            "Tạo và quản lý voucher trừ tiền đơn hàng, voucher freeship, ngân sách và lượt dùng.",
            "KHUYEN_MAI",
            true
    ),
    COMBO(
            "COMBO",
            "Gói Combo kích cầu",
            "KHUYẾN MÃI & MARKETING",
            "fa-solid fa-boxes-stacked",
            "/admin/combo/hien-thi",
            "Thiết lập gói combo mua nhiều giảm giá và gán sản phẩm áp dụng.",
            "KHUYEN_MAI",
            true
    ),
    FLASH_SALE(
            "FLASH_SALE",
            "Chương trình Flash Sale",
            "KHUYẾN MÃI & MARKETING",
            "fa-solid fa-bolt",
            "/admin/flash-sale/hien-thi",
            "Thiết lập khung giờ Flash Sale, giá sốc và số suất mở bán.",
            "KHUYEN_MAI",
            true
    ),

    // 6. NỘI DUNG WEBSITE
    BANNER(
            "BANNER",
            "Banner Quảng cáo",
            "NỘI DUNG WEBSITE",
            "fa-solid fa-image",
            "/admin/noi-dung/banner",
            "Quản lý banner slide trang chủ và các vị trí quảng cáo.",
            "NOI_DUNG",
            true
    ),
    BO_SUU_TAP(
            "BO_SUU_TAP",
            "Bộ sưu tập",
            "NỘI DUNG WEBSITE",
            "fa-solid fa-swatchbook",
            "/admin/bo-suu-tap/hien-thi",
            "Quản lý bộ sưu tập thời trang theo mùa hoặc chủ đề.",
            "NOI_DUNG",
            true
    ),
    BLOG(
            "BLOG",
            "Bài viết Blog",
            "NỘI DUNG WEBSITE",
            "fa-solid fa-newspaper",
            "/admin/noi-dung/blog",
            "Soạn thảo, xuất bản và quản lý bài viết Blog tin tức thời trang.",
            "NOI_DUNG",
            true
    ),

    // 7. THANH TOÁN & ĐỐI SOÁT
    PHUONG_THUC_THANH_TOAN(
            "PHUONG_THUC_THANH_TOAN",
            "Cổng thanh toán",
            "THANH TOÁN & ĐỐI SOÁT",
            "fa-solid fa-credit-card",
            "/admin/phuong-thuc-thanh-toan/hien-thi",
            "Bật/tắt và cấu hình QR Pay, ShopeePay, COD và tiền mặt tại quầy.",
            "THANH_TOAN",
            true
    ),
    GIAO_DICH_THANH_TOAN(
            "GIAO_DICH_THANH_TOAN",
            "Lịch sử Giao dịch thanh toán",
            "THANH TOÁN & ĐỐI SOÁT",
            "fa-solid fa-money-bill-transfer",
            "/admin/giao-dich-thanh-toan/hien-thi",
            "Tra cứu và đối soát lịch sử giao dịch thanh toán qua các cổng.",
            "THANH_TOAN",
            true
    ),

    // 8. HỆ THỐNG & NHÂN SỰ
    NHAN_VIEN(
            "NHAN_VIEN",
            "Quản lý Nhân viên",
            "HỆ THỐNG & NHÂN SỰ",
            "fa-solid fa-id-badge",
            "/admin/nhan-vien/hien-thi",
            "Tạo, chỉnh sửa, khóa/mở khóa tài khoản nhân viên và gán vai trò.",
            "HE_THONG",
            true
    ),
    VAI_TRO(
            "VAI_TRO",
            "Vai trò & Phân quyền",
            "HỆ THỐNG & NHÂN SỰ",
            "fa-solid fa-user-shield",
            "/admin/vai-tro/hien-thi",
            "Quản lý vai trò và cấp phát quyền truy cập từng trang cho vai trò nhân viên.",
            "HE_THONG",
            true
    ),

    // Các mã nhóm cũ (chỉ giữ để tương thích dữ liệu/kiểm thử cũ, không render thành ô trang riêng)
    KHUYEN_MAI(
            "KHUYEN_MAI",
            "Nhóm Khuyến mãi (Cũ)",
            "KHUYẾN MÃI & MARKETING",
            "fa-solid fa-bolt",
            "/admin/voucher/hien-thi",
            "Quyền gộp toàn bộ mục Khuyến mãi.",
            null,
            false
    ),
    NOI_DUNG(
            "NOI_DUNG",
            "Nhóm Nội dung Web (Cũ)",
            "NỘI DUNG WEBSITE",
            "fa-solid fa-newspaper",
            "/admin/noi-dung/blog",
            "Quyền gộp toàn bộ mục Nội dung.",
            null,
            false
    ),
    THANH_TOAN(
            "THANH_TOAN",
            "Nhóm Thanh toán (Cũ)",
            "THANH TOÁN & ĐỐI SOÁT",
            "fa-solid fa-credit-card",
            "/admin/phuong-thuc-thanh-toan/hien-thi",
            "Quyền gộp toàn bộ mục Thanh toán.",
            null,
            false
    ),
    HE_THONG(
            "HE_THONG",
            "Nhóm Hệ thống & Nhân sự (Cũ)",
            "HỆ THỐNG & NHÂN SỰ",
            "fa-solid fa-user-shield",
            "/admin/nhan-vien/hien-thi",
            "Quyền gộp toàn bộ mục Nhân sự & Vai trò.",
            null,
            false
    );

    private final String maQuyen;
    private final String tenChucNang;
    private final String nhomChucNang;
    private final String icon;
    private final String duongDanMacDinh;
    private final String moTa;
    private final String maQuyenNhomCha;
    private final boolean laQuyenTrang;

    ChucNangHeThong(String maQuyen, String tenChucNang, String nhomChucNang, String icon,
                    String duongDanMacDinh, String moTa, String maQuyenNhomCha, boolean laQuyenTrang) {
        this.maQuyen = maQuyen;
        this.tenChucNang = tenChucNang;
        this.nhomChucNang = nhomChucNang;
        this.icon = icon;
        this.duongDanMacDinh = duongDanMacDinh;
        this.moTa = moTa;
        this.maQuyenNhomCha = maQuyenNhomCha;
        this.laQuyenTrang = laQuyenTrang;
    }

    public static ChucNangHeThong timTheoMa(String ma) {
        if (ma == null) return null;
        for (ChucNangHeThong cn : values()) {
            if (cn.getMaQuyen().equalsIgnoreCase(ma.trim())) {
                return cn;
            }
        }
        return null;
    }

    /**
     * Nhóm toàn bộ các trang chức năng theo nhóm phục vụ hiển thị ma trận phân quyền đầy đủ.
     */
    public static Map<String, List<ChucNangHeThong>> layTheoNhomTrang() {
        return Arrays.stream(values())
                .filter(ChucNangHeThong::isLaQuyenTrang)
                .collect(Collectors.groupingBy(
                        ChucNangHeThong::getNhomChucNang,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    public static Map<String, List<ChucNangHeThong>> layTheoNhom() {
        return layTheoNhomTrang();
    }

    public static List<String> layTatCaMaQuyenTrang() {
        return Arrays.stream(values())
                .filter(ChucNangHeThong::isLaQuyenTrang)
                .map(ChucNangHeThong::getMaQuyen)
                .toList();
    }

    public static Map<String, String> layBanDoTenQuyen() {
        Map<String, String> map = new LinkedHashMap<>();
        for (ChucNangHeThong cn : values()) {
            map.put(cn.getMaQuyen(), cn.getTenChucNang());
        }
        return map;
    }

    /**
     * Mở rộng tập quyền hiệu lực từ danh sách quyền thô lưu trong DB:
     * giữ nguyên các quyền thô và mở rộng các mã nhóm cũ (KHUYEN_MAI, NOI_DUNG, THANH_TOAN, HE_THONG)
     * sang các trang con tương ứng.
     */
    public static Set<String> moRongQuyenHieuLuc(Collection<String> rawQuyen) {
        Set<String> result = new LinkedHashSet<>();
        if (rawQuyen == null) {
            return result;
        }
        for (String q : rawQuyen) {
            if (q == null || q.isBlank()) continue;
            String code = q.trim().toUpperCase();
            result.add(code);
            if ("ALL".equals(code)) {
                result.addAll(layTatCaMaQuyenTrang());
                continue;
            }
            for (ChucNangHeThong cn : values()) {
                if (cn.isLaQuyenTrang() && code.equals(cn.getMaQuyenNhomCha())) {
                    result.add(cn.getMaQuyen());
                }
            }
        }
        return result;
    }

    /**
     * Chuẩn hóa thành tập mã quyền cấp trang để pre-check checkbox trên UI và đếm số trang được cấp.
     */
    public static Set<String> chuanHoaQuyenHienThiTrang(Collection<String> rawQuyen) {
        Set<String> hieuLuc = moRongQuyenHieuLuc(rawQuyen);
        Set<String> chiTrang = new LinkedHashSet<>();
        for (ChucNangHeThong cn : values()) {
            if (cn.isLaQuyenTrang() && hieuLuc.contains(cn.getMaQuyen())) {
                chiTrang.add(cn.getMaQuyen());
            }
        }
        return chiTrang;
    }

    /**
     * Tìm đường dẫn trang đầu tiên mà vai trò hiện tại được phép truy cập.
     */
    public static String timTrangDauTienDuocPhep(Collection<String> quyenHieuLuc) {
        if (quyenHieuLuc == null || quyenHieuLuc.isEmpty()) {
            return null;
        }
        if (quyenHieuLuc.contains("ALL")) {
            return DASHBOARD.getDuongDanMacDinh();
        }
        for (ChucNangHeThong cn : values()) {
            if (cn.isLaQuyenTrang() && quyenHieuLuc.contains(cn.getMaQuyen())) {
                return cn.getDuongDanMacDinh();
            }
        }
        return null;
    }
}
