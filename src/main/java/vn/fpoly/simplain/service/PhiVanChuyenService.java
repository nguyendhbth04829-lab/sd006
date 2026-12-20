package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.PhiVanChuyenDto;
import vn.fpoly.simplain.entity.PhiVanChuyenTinhThanh;
import vn.fpoly.simplain.repository.PhiVanChuyenTinhThanhRepository;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;

/**
 * Tính phí vận chuyển theo tỉnh/thành nhận hàng, có phụ phí thu hộ (COD).
 * - Chưa có tỉnh/thành: chưa tính phí (trả về 0 kèm daCoDiaChi = false).
 * - Có tỉnh/thành: phí = phí giao hàng của vùng; nếu thanh toán COD cộng thêm phí thu hộ.
 * - Tỉnh/thành không có trong bảng: tính theo mức vùng xa nhất (miền Nam).
 * Bảng phí lưu ở [phi_van_chuyen_tinh_thanh] và được giữ trong bộ nhớ vì rất ít thay đổi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PhiVanChuyenService {

    public static final String VUNG_NOI_THANH = "NOI_THANH";
    public static final String VUNG_MIEN_BAC = "MIEN_BAC";
    public static final String VUNG_MIEN_TRUNG = "MIEN_TRUNG";
    public static final String VUNG_MIEN_NAM = "MIEN_NAM";

    public static final BigDecimal PHI_NOI_THANH = new BigDecimal("20000");
    public static final BigDecimal PHI_MIEN_BAC = new BigDecimal("30000");
    public static final BigDecimal PHI_MIEN_TRUNG = new BigDecimal("35000");
    public static final BigDecimal PHI_MIEN_NAM = new BigDecimal("40000");
    public static final BigDecimal PHI_THU_HO_COD = new BigDecimal("10000");
    /**
     * Ngưỡng miễn phí giao hàng: tiền hàng của đơn (trước voucher và CoolCash) từ 500.000 đ thì phí giao hàng theo vùng = 0 đ.
     * Phí thu hộ COD (nếu khách chọn COD) vẫn tính riêng và hiển thị rõ. Đây là nơi DUY NHẤT định nghĩa quy tắc này.
     */
    public static final BigDecimal NGUONG_MIEN_PHI_GIAO_HANG = new BigDecimal("500000");

    /** Đơn có tiền hàng đạt ngưỡng miễn phí giao hàng hay chưa. */
    public static boolean duocMienPhiGiaoHang(BigDecimal tongTienHang) {
        return tongTienHang != null && tongTienHang.compareTo(NGUONG_MIEN_PHI_GIAO_HANG) >= 0;
    }

    /** Danh sách mặc định 63 tỉnh/thành theo vùng (cửa hàng ở Hà Nội). */
    public static final Map<String, List<String>> TINH_THANH_THEO_VUNG;

    static {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put(VUNG_NOI_THANH, List.of("Hà Nội"));
        m.put(VUNG_MIEN_BAC, List.of("Hải Phòng", "Bắc Giang", "Bắc Kạn", "Bắc Ninh", "Cao Bằng", "Điện Biên", "Hà Giang",
                "Hà Nam", "Hải Dương", "Hòa Bình", "Hưng Yên", "Lai Châu", "Lạng Sơn", "Lào Cai", "Nam Định", "Ninh Bình",
                "Phú Thọ", "Quảng Ninh", "Sơn La", "Thái Bình", "Thái Nguyên", "Tuyên Quang", "Vĩnh Phúc", "Yên Bái"));
        m.put(VUNG_MIEN_TRUNG, List.of("Thanh Hóa", "Nghệ An", "Hà Tĩnh", "Quảng Bình", "Quảng Trị", "Thừa Thiên Huế",
                "Đà Nẵng", "Quảng Nam", "Quảng Ngãi", "Bình Định", "Phú Yên", "Khánh Hòa", "Ninh Thuận", "Bình Thuận",
                "Kon Tum", "Gia Lai", "Đắk Lắk", "Đắk Nông", "Lâm Đồng"));
        m.put(VUNG_MIEN_NAM, List.of("TP. Hồ Chí Minh", "Cần Thơ", "An Giang", "Bà Rịa - Vũng Tàu", "Bạc Liêu", "Bến Tre",
                "Bình Dương", "Bình Phước", "Cà Mau", "Đồng Nai", "Đồng Tháp", "Hậu Giang", "Kiên Giang", "Long An",
                "Sóc Trăng", "Tây Ninh", "Tiền Giang", "Trà Vinh", "Vĩnh Long"));
        TINH_THANH_THEO_VUNG = Collections.unmodifiableMap(m);
    }

    private final PhiVanChuyenTinhThanhRepository phiVanChuyenTinhThanhRepository;

    private volatile Map<String, PhiVanChuyenTinhThanh> boNhoDem;

    /**
     * Tính phí vận chuyển cho tỉnh/thành và hình thức thanh toán.
     */
    public PhiVanChuyenDto tinhPhi(String tinhThanh, boolean laCod) {
        return tinhPhi(tinhThanh, laCod, null);
    }

    /**
     * Tính phí vận chuyển có xét ngưỡng miễn phí giao hàng theo tiền hàng của đơn.
     * tongTienHang = null nghĩa là chưa biết giá trị đơn (chỉ tra bảng phí), khi đó không áp dụng miễn phí.
     */
    public PhiVanChuyenDto tinhPhi(String tinhThanh, boolean laCod, BigDecimal tongTienHang) {
        if (tinhThanh == null || tinhThanh.isBlank()) {
            return PhiVanChuyenDto.builder()
                    .daCoDiaChi(false)
                    .phiGiaoHang(BigDecimal.ZERO)
                    .phiThuHoCod(BigDecimal.ZERO)
                    .tongPhi(BigDecimal.ZERO)
                    .build();
        }

        PhiVanChuyenTinhThanh bang = layBangPhi().get(chuanHoa(tinhThanh));
        String vung = bang != null ? bang.getVung() : VUNG_MIEN_NAM;
        BigDecimal phiGiaoGoc = bang != null ? bang.getPhiGiaoHang() : phiMacDinh(VUNG_MIEN_NAM);
        boolean mienPhiGiao = duocMienPhiGiaoHang(tongTienHang);
        BigDecimal phiGiao = mienPhiGiao ? BigDecimal.ZERO : phiGiaoGoc;
        BigDecimal phiCod = laCod ? (bang != null ? bang.getPhiThuHoCod() : PHI_THU_HO_COD) : BigDecimal.ZERO;

        return PhiVanChuyenDto.builder()
                .daCoDiaChi(true)
                .tinhThanh(tinhThanh.trim())
                .vung(vung)
                .tenVung(tenVung(vung))
                .phiGiaoHang(phiGiao)
                .phiGiaoHangGoc(phiGiaoGoc)
                .mienPhiGiaoHang(mienPhiGiao)
                .nguongMienPhiGiaoHang(NGUONG_MIEN_PHI_GIAO_HANG)
                .phiThuHoCod(phiCod)
                .tongPhi(phiGiao.add(phiCod))
                .thoiGianDuKien(bang != null ? bang.getThoiGianDuKien() : thoiGianMacDinh(VUNG_MIEN_NAM))
                .build();
    }

    /**
     * Tìm tỉnh/thành trong chuỗi địa chỉ đầy đủ (dùng cho đơn cũ hoặc đơn POS chỉ có địa chỉ dạng chuỗi).
     * Địa chỉ Việt Nam ghi tỉnh/thành ở cuối, nên lấy phần sau dấu phẩy cuối cùng.
     */
    public String timTinhThanhTrongDiaChi(String diaChiDayDu) {
        if (diaChiDayDu == null || diaChiDayDu.isBlank()) return null;
        String[] parts = diaChiDayDu.split(",");
        String cuoi = parts[parts.length - 1].trim();
        return layBangPhi().containsKey(chuanHoa(cuoi)) ? cuoi : null;
    }

    public List<PhiVanChuyenTinhThanh> layDanhSach() {
        return phiVanChuyenTinhThanhRepository.findAll();
    }

    /**
     * Nạp bảng phí mặc định nếu bảng đang trống (chạy khi khởi động, an toàn khi chạy lại).
     */
    @Transactional
    public void khoiTaoBangPhiMacDinhNeuTrong() {
        if (phiVanChuyenTinhThanhRepository.count() > 0) return;
        List<PhiVanChuyenTinhThanh> ds = new ArrayList<>();
        TINH_THANH_THEO_VUNG.forEach((vung, dsTinh) -> dsTinh.forEach(tinh -> ds.add(PhiVanChuyenTinhThanh.builder()
                .tinhThanh(tinh)
                .vung(vung)
                .phiGiaoHang(phiMacDinh(vung))
                .phiThuHoCod(PHI_THU_HO_COD)
                .thoiGianDuKien(thoiGianMacDinh(vung))
                .build())));
        phiVanChuyenTinhThanhRepository.saveAll(ds);
        boNhoDem = null;
        log.info("Đã nạp bảng phí vận chuyển mặc định cho {} tỉnh/thành.", ds.size());
    }

    public void xoaBoNhoDem() {
        boNhoDem = null;
    }

    private Map<String, PhiVanChuyenTinhThanh> layBangPhi() {
        Map<String, PhiVanChuyenTinhThanh> m = boNhoDem;
        if (m == null) {
            Map<String, PhiVanChuyenTinhThanh> moi = new HashMap<>();
            try {
                for (PhiVanChuyenTinhThanh p : phiVanChuyenTinhThanhRepository.findAll()) {
                    moi.put(chuanHoa(p.getTinhThanh()), p);
                }
            } catch (Exception e) {
                log.warn("Không đọc được bảng phí vận chuyển: {}", e.getMessage());
            }
            if (moi.isEmpty()) {
                // Chưa có bảng trong CSDL: dùng bảng mặc định trong mã nguồn
                TINH_THANH_THEO_VUNG.forEach((vung, dsTinh) -> dsTinh.forEach(tinh -> moi.put(chuanHoa(tinh),
                        PhiVanChuyenTinhThanh.builder().tinhThanh(tinh).vung(vung).phiGiaoHang(phiMacDinh(vung))
                                .phiThuHoCod(PHI_THU_HO_COD).thoiGianDuKien(thoiGianMacDinh(vung)).build())));
                return moi;
            }
            boNhoDem = moi;
            m = moi;
        }
        return m;
    }

    /** Bỏ dấu, chữ thường, bỏ tiền tố "Thành phố", "TP.", "Tỉnh" để so khớp tên tỉnh. */
    static String chuanHoa(String ten) {
        if (ten == null) return "";
        String s = Normalizer.normalize(ten.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd');
        s = s.replaceAll("^(thanh pho|tp\\.?|tinh)\\s*", "");
        s = s.replaceAll("[^a-z0-9]", "");
        return BIET_DANH.getOrDefault(s, s);
    }

    /** Cách viết tắt hay gặp trong địa chỉ khách nhập. */
    private static final Map<String, String> BIET_DANH = Map.of(
            "hcm", "hochiminh",
            "tphcm", "hochiminh",
            "saigon", "hochiminh",
            "hn", "hanoi",
            "hue", "thuathienhue",
            "vungtau", "bariavungtau",
            "brvt", "bariavungtau");

    public static BigDecimal phiMacDinh(String vung) {
        switch (vung) {
            case VUNG_NOI_THANH: return PHI_NOI_THANH;
            case VUNG_MIEN_BAC: return PHI_MIEN_BAC;
            case VUNG_MIEN_TRUNG: return PHI_MIEN_TRUNG;
            default: return PHI_MIEN_NAM;
        }
    }

    public static String thoiGianMacDinh(String vung) {
        switch (vung) {
            case VUNG_NOI_THANH: return "1 - 2 ngày";
            case VUNG_MIEN_BAC: return "2 - 3 ngày";
            case VUNG_MIEN_TRUNG: return "3 - 4 ngày";
            default: return "3 - 5 ngày";
        }
    }

    public static String tenVung(String vung) {
        if (vung == null) return "";
        switch (vung) {
            case VUNG_NOI_THANH: return "Nội thành Hà Nội";
            case VUNG_MIEN_BAC: return "Miền Bắc";
            case VUNG_MIEN_TRUNG: return "Miền Trung";
            default: return "Miền Nam";
        }
    }
}
