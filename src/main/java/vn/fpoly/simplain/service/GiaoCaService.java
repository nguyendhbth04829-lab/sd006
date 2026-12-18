package vn.fpoly.simplain.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CaHienTaiDto;
import vn.fpoly.simplain.dto.DoiChieuCaDto;
import vn.fpoly.simplain.dto.DongCaRequest;
import vn.fpoly.simplain.dto.MoCaRequest;
import vn.fpoly.simplain.dto.PhieuThuChiRequest;
import vn.fpoly.simplain.entity.CaLamViec;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.PhieuThuChiCa;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.exception.GiaoCaException;
import vn.fpoly.simplain.exception.ThieuLyDoChenhLechException;
import vn.fpoly.simplain.repository.CaLamViecRepository;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.PhieuThuChiCaRepository;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Module Giao ca: mở ca, phiếu thu/chi, đóng ca (đếm mù), đóng hộ.
 *
 * Luật chính:
 * - Cả cửa hàng tối đa 1 ca DANG_MO (DB: filtered unique index UX_ca_lam_viec_dang_mo).
 * - Chỉ chủ ca được thanh toán POS và lập phiếu thu/chi; ADMIN chỉ được đóng hộ.
 * - Thứ tự khóa thống nhất: luôn khóa dòng ca_lam_viec TRƯỚC, rồi mới tới hoa_don_cho.
 * - Ca đã đóng bất biến; số liệu chốt là snapshot, không tính lại.
 * - Đếm mù: khi ca DANG_MO không trả bất kỳ tổng tiền / số đơn / kỳ vọng nào ra ngoài.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GiaoCaService {

    public static final String NHOM_TIEN_MAT = "TIEN_MAT";
    public static final String NHOM_QR_CHUYEN_KHOAN = "QR_CHUYEN_KHOAN";
    public static final String NHOM_SHOPEEPAY = "SHOPEEPAY";
    public static final String NHOM_KHAC = "KHAC";

    public static final String TEN_INDEX_CA_DANG_MO = "UX_ca_lam_viec_dang_mo";

    /** Mệnh giá tiền Việt Nam được phép đếm, từ lớn tới nhỏ. */
    public static final List<Long> MENH_GIA_HOP_LE = List.of(
            500000L, 200000L, 100000L, 50000L, 20000L, 10000L, 5000L, 2000L, 1000L);

    private static final Set<String> MA_QR_CHUYEN_KHOAN = Set.of("QR_PAY", "CHUYEN_KHOAN", "CHUYEN_KHOAN_QR", "VIETQR");
    private static final DateTimeFormatter FMT_MA = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final String KY_TU_MA = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @PersistenceContext
    private EntityManager entityManager;

    private final CaLamViecRepository caLamViecRepository;
    private final PhieuThuChiCaRepository phieuThuChiCaRepository;
    private final NhanVienRepository nhanVienRepository;

    @Value("${simplain.giao-ca.nguong-chenh-lech:0}")
    private BigDecimal nguongChenhLech = BigDecimal.ZERO;

    @Value("${simplain.giao-ca.canh-bao-sau-gio:12}")
    private long canhBaoSauGio = 12;

    // =========================================================================
    // TIỆN ÍCH DÙNG CHUNG
    // =========================================================================

    /**
     * Nhóm phương thức thanh toán hợp lệ tại quầy. Trả null nếu phương thức KHÔNG được dùng ở POS
     * (COD, MOMO_WALLET, VNPAY_QR, ZALOPAY...). Dùng chung cho chặn thanh toán và snapshot doanh thu.
     */
    public static String nhomPhuongThucPos(String maPhuongThuc, String loaiCong) {
        String ma = maPhuongThuc != null ? maPhuongThuc.trim().toUpperCase() : "";
        String cong = loaiCong != null ? loaiCong.trim().toUpperCase() : "";
        if ("TIEN_MAT".equals(ma)) {
            return NHOM_TIEN_MAT;
        }
        if (MA_QR_CHUYEN_KHOAN.contains(ma) || "VIETQR".equals(cong)) {
            return NHOM_QR_CHUYEN_KHOAN;
        }
        if ("SHOPEEPAY".equals(ma) || "SHOPEEPAY".equals(cong)) {
            return NHOM_SHOPEEPAY;
        }
        return null;
    }

    public static String nhomPhuongThucPos(PhuongThucThanhToan pttt) {
        return pttt == null ? null : nhomPhuongThucPos(pttt.getMaPhuongThuc(), pttt.getLoaiCong());
    }

    public static boolean laAdmin(NhanVien nv) {
        return nv != null && nv.getVaiTro() != null && "ADMIN".equalsIgnoreCase(nv.getVaiTro().getMaVaiTro());
    }

    private static String sinhMa(String tienTo) {
        StringBuilder sb = new StringBuilder(tienTo).append(LocalDateTime.now().format(FMT_MA)).append('-');
        for (int i = 0; i < 4; i++) {
            sb.append(KY_TU_MA.charAt(RANDOM.nextInt(KY_TU_MA.length())));
        }
        return sb.toString();
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static boolean laSoTienNguyenKhongAm(BigDecimal v) {
        return v != null && v.signum() >= 0 && v.stripTrailingZeros().scale() <= 0;
    }

    private static boolean trong(String s) {
        return s == null || s.trim().isEmpty();
    }

    private void yeuCauDaDangNhap(NhanVien actor) {
        if (actor == null || actor.getId() == null) {
            throw new GiaoCaException(HttpStatus.UNAUTHORIZED, "KHONG_XAC_DINH_NHAN_VIEN",
                    "Không xác định được nhân viên đang đăng nhập. Vui lòng tải lại trang và đăng nhập lại.");
        }
    }

    private String tenNhanVien(Long id) {
        if (id == null) return null;
        return nhanVienRepository.findById(id).map(NhanVien::getHoTen).orElse("Nhân viên #" + id);
    }

    private boolean quaHan(CaLamViec ca) {
        return ca != null && ca.isDangMo() && ca.getThoiGianMo() != null
                && Duration.between(ca.getThoiGianMo(), LocalDateTime.now()).toHours() >= canhBaoSauGio;
    }

    // =========================================================================
    // KHÓA (luôn khóa ca_lam_viec trước hoa_don_cho)
    // =========================================================================

    /**
     * Khóa (UPDLOCK + HOLDLOCK) vùng "ca đang mở" và trả về ca đang mở nếu có. HOLDLOCK giữ khóa khoảng
     * trên filtered index nên 2 giao dịch "mở ca" cùng lúc phải xếp hàng. Phải gọi trong transaction.
     */
    private Optional<CaLamViec> khoaVaLayCaDangMo() {
        List<?> ids = entityManager.createNativeQuery(
                        "SELECT id FROM ca_lam_viec WITH (UPDLOCK, ROWLOCK, HOLDLOCK) WHERE trang_thai = 'DANG_MO'")
                .getResultList();
        if (ids.isEmpty()) {
            return Optional.empty();
        }
        Long id = ((Number) ids.get(0)).longValue();
        CaLamViec ca = entityManager.find(CaLamViec.class, id);
        if (ca != null) {
            entityManager.refresh(ca);
        }
        return Optional.ofNullable(ca);
    }

    private CaLamViec khoaCaTheoId(Long caId) {
        if (caId == null) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "THIEU_MA_CA", "Thiếu mã ca cần đóng. Vui lòng tải lại trang.");
        }
        List<?> ids = entityManager.createNativeQuery(
                        "SELECT id FROM ca_lam_viec WITH (UPDLOCK, ROWLOCK) WHERE id = ?1")
                .setParameter(1, caId)
                .getResultList();
        if (ids.isEmpty()) {
            throw new GiaoCaException(HttpStatus.NOT_FOUND, "KHONG_TIM_THAY_CA", "Không tìm thấy ca làm việc này.");
        }
        CaLamViec ca = entityManager.find(CaLamViec.class, caId);
        entityManager.refresh(ca);
        return ca;
    }

    /**
     * Dùng ở đầu BanHangTaiQuayService.thanhToan (trước khi khóa hoa_don_cho): khóa ca đang mở và
     * bắt buộc người thanh toán là chủ ca (ADMIN cũng không được bán trên ca của người khác).
     */
    public CaLamViec khoaCaChoThanhToan(NhanVien actor) {
        yeuCauDaDangNhap(actor);
        CaLamViec ca = khoaVaLayCaDangMo().orElseThrow(() -> new GiaoCaException(HttpStatus.CONFLICT, "CA_CHUA_MO",
                "Chưa có ca làm việc nào đang mở. Bấm \"Mở ca\" và nhập tiền đầu ca trước khi thanh toán."));
        if (!Objects.equals(ca.getMaNhanVienMoId(), actor.getId())) {
            throw new GiaoCaException(HttpStatus.CONFLICT, "CA_CUA_NGUOI_KHAC",
                    "Ca " + ca.getMaCa() + " đang mở bởi " + tenNhanVien(ca.getMaNhanVienMoId())
                            + ". Chỉ người mở ca mới được thanh toán. Đợi ca này đóng hoặc nhờ quản trị viên đóng hộ rồi mở ca mới.");
        }
        return ca;
    }

    // =========================================================================
    // TRUY VẤN TRẠNG THÁI
    // =========================================================================

    @Transactional(readOnly = true)
    public boolean coCaDangMo() {
        return caLamViecRepository.existsByTrangThai(CaLamViec.DANG_MO);
    }

    /** Dùng khi đăng nhập CMS: khóa vùng ca đang mở rồi mới quyết định có xóa hóa đơn chờ hay không. */
    @Transactional
    public boolean coCaDangMoCoKhoa() {
        return khoaVaLayCaDangMo().isPresent();
    }

    @Transactional(readOnly = true)
    public CaHienTaiDto layCaHienTai(NhanVien actor) {
        boolean admin = laAdmin(actor);
        Optional<CaLamViec> caOpt = caLamViecRepository.findFirstByTrangThai(CaLamViec.DANG_MO);
        if (caOpt.isEmpty()) {
            BigDecimal tienTruoc = caLamViecRepository.findFirstByTrangThaiOrderByThoiGianDongDescIdDesc(CaLamViec.DA_DONG)
                    .map(CaLamViec::getTienDeLaiKet).orElse(null);
            return CaHienTaiDto.builder().coCaMo(false).laAdmin(admin).tienCaTruocDeLai(tienTruoc).build();
        }
        CaLamViec ca = caOpt.get();
        boolean cuaToi = actor != null && Objects.equals(actor.getId(), ca.getMaNhanVienMoId());
        return CaHienTaiDto.builder()
                .coCaMo(true)
                .laCuaToi(cuaToi)
                .laAdmin(admin)
                .id(ca.getId())
                .maCa(ca.getMaCa())
                .chuCaId(ca.getMaNhanVienMoId())
                .tenChuCa(tenNhanVien(ca.getMaNhanVienMoId()))
                .thoiGianMo(ca.getThoiGianMo())
                .quaHan(quaHan(ca))
                .tienDauCa(cuaToi ? ca.getTienDauCa() : null)
                .build();
    }

    // =========================================================================
    // MỞ CA
    // =========================================================================

    @Transactional(rollbackFor = Exception.class)
    public CaHienTaiDto moCa(NhanVien actor, MoCaRequest req) {
        yeuCauDaDangNhap(actor);
        if (req == null || !laSoTienNguyenKhongAm(req.getTienDauCa())) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "TIEN_KHONG_HOP_LE",
                    "Tiền đầu ca phải là số tiền nguyên (đồng) và không âm. Vui lòng đếm và nhập lại.");
        }
        Optional<CaLamViec> dangMo = khoaVaLayCaDangMo();
        if (dangMo.isPresent()) {
            throw loiCaDaMo(dangMo.get());
        }
        BigDecimal tienCaTruoc = caLamViecRepository.findFirstByTrangThaiOrderByThoiGianDongDescIdDesc(CaLamViec.DA_DONG)
                .map(CaLamViec::getTienDeLaiKet).orElse(null);
        String ghiChu = trong(req.getGhiChu()) ? null : req.getGhiChu().trim();
        if (tienCaTruoc != null && tienCaTruoc.compareTo(req.getTienDauCa()) != 0 && ghiChu == null) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "THIEU_GHI_CHU_MO_CA",
                    "Tiền đầu ca khác số tiền ca trước để lại két. Vui lòng nhập ghi chú giải thích trước khi mở ca.");
        }
        if (ghiChu != null && ghiChu.length() > 500) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "GHI_CHU_QUA_DAI", "Ghi chú tối đa 500 ký tự.");
        }
        CaLamViec ca = CaLamViec.builder()
                .maCa(sinhMa("CA-"))
                .trangThai(CaLamViec.DANG_MO)
                .maNhanVienMoId(actor.getId())
                .thoiGianMo(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS))
                .tienDauCa(req.getTienDauCa())
                .tienCaTruocDeLai(tienCaTruoc)
                .ghiChuMoCa(ghiChu)
                .build();
        try {
            ca = caLamViecRepository.saveAndFlush(ca);
        } catch (DataIntegrityViolationException ex) {
            if (laViPhamIndexCaDangMo(ex)) {
                throw new GiaoCaException(HttpStatus.CONFLICT, "CA_DA_MO",
                        "Đã có ca khác vừa được mở. Tải lại trang để xem ca đang mở.");
            }
            throw ex;
        }
        log.info("Giao ca: {} mở ca {} với tiền đầu ca {} đ", actor.getHoTen(), ca.getMaCa(), ca.getTienDauCa());
        return layCaHienTai(actor);
    }

    private static boolean laViPhamIndexCaDangMo(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().contains(TEN_INDEX_CA_DANG_MO)) {
                return true;
            }
            if (t.getCause() == t) break;
        }
        return false;
    }

    private GiaoCaException loiCaDaMo(CaLamViec ca) {
        String gio = ca.getThoiGianMo() != null ? ca.getThoiGianMo().format(DateTimeFormatter.ofPattern("HH:mm dd/MM")) : "";
        return new GiaoCaException(HttpStatus.CONFLICT, "CA_DA_MO",
                "Ca " + ca.getMaCa() + " của " + tenNhanVien(ca.getMaNhanVienMoId()) + " đang mở từ " + gio
                        + ". Đợi ca này đóng hoặc nhờ quản trị viên đóng hộ rồi mới mở ca mới.");
    }

    // =========================================================================
    // PHIẾU THU / CHI
    // =========================================================================

    @Transactional(rollbackFor = Exception.class)
    public PhieuThuChiCa taoPhieuThuChi(NhanVien actor, PhieuThuChiRequest req) {
        CaLamViec ca = khoaCaChuCa(actor);
        String loai = req != null && req.getLoai() != null ? req.getLoai().trim().toUpperCase() : "";
        if (!PhieuThuChiCa.THU.equals(loai) && !PhieuThuChiCa.CHI.equals(loai)) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "LOAI_PHIEU_KHONG_HOP_LE", "Vui lòng chọn loại phiếu Thu hoặc Chi.");
        }
        if (!laSoTienNguyenKhongAm(req.getSoTien()) || req.getSoTien().signum() == 0) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "TIEN_KHONG_HOP_LE",
                    "Số tiền phiếu phải là số tiền nguyên (đồng) lớn hơn 0.");
        }
        if (trong(req.getLyDo()) || req.getLyDo().trim().length() > 255) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "THIEU_LY_DO", "Vui lòng nhập lý do (tối đa 255 ký tự).");
        }
        PhieuThuChiCa phieu = PhieuThuChiCa.builder()
                .maPhieu(sinhMa("PTC-"))
                .maCaLamViecId(ca.getId())
                .loai(loai)
                .soTien(req.getSoTien())
                .lyDo(req.getLyDo().trim())
                .maNhanVienTaoId(actor.getId())
                .ngayTao(LocalDateTime.now())
                .build();
        return phieuThuChiCaRepository.saveAndFlush(phieu);
    }

    @Transactional(readOnly = true)
    public List<PhieuThuChiCa> layPhieuCuaCaDangMo(NhanVien actor) {
        yeuCauDaDangNhap(actor);
        CaLamViec ca = caLamViecRepository.findFirstByTrangThai(CaLamViec.DANG_MO).orElseThrow(this::loiChuaMoCa);
        kiemTraChuCa(ca, actor);
        return phieuThuChiCaRepository.findByMaCaLamViecIdOrderByNgayTaoAscIdAsc(ca.getId());
    }

    private GiaoCaException loiChuaMoCa() {
        return new GiaoCaException(HttpStatus.CONFLICT, "CA_CHUA_MO",
                "Chưa có ca làm việc nào đang mở. Bấm \"Mở ca\" trước.");
    }

    private CaLamViec khoaCaChuCa(NhanVien actor) {
        yeuCauDaDangNhap(actor);
        CaLamViec ca = khoaVaLayCaDangMo().orElseThrow(this::loiChuaMoCa);
        kiemTraChuCa(ca, actor);
        return ca;
    }

    private void kiemTraChuCa(CaLamViec ca, NhanVien actor) {
        if (!Objects.equals(ca.getMaNhanVienMoId(), actor.getId())) {
            throw new GiaoCaException(HttpStatus.FORBIDDEN, "CA_CUA_NGUOI_KHAC",
                    "Ca " + ca.getMaCa() + " thuộc " + tenNhanVien(ca.getMaNhanVienMoId())
                            + ". Bạn chỉ thao tác được trên ca của chính mình.");
        }
    }

    // =========================================================================
    // HÓA ĐƠN CHỜ CÒN HÀNG (chặn đóng ca)
    // =========================================================================

    /** Hóa đơn chờ CHO_THANH_TOAN có ít nhất 1 mặt hàng (tab rỗng không chặn đóng ca). */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> layHoaDonChoConHang() {
        entityManager.flush();
        List<?> rows = entityManager.createNativeQuery(
                        "SELECT hdc.id, hdc.ma_hoa_don, hdc.ten_khach_hang, "
                                + "(SELECT COUNT(*) FROM chi_tiet_hoa_don_cho ct WHERE ct.ma_hoa_don_cho_id = hdc.id) "
                                + "FROM hoa_don_cho hdc WHERE hdc.trang_thai = 'CHO_THANH_TOAN' "
                                + "AND EXISTS (SELECT 1 FROM chi_tiet_hoa_don_cho ct WHERE ct.ma_hoa_don_cho_id = hdc.id) "
                                + "ORDER BY hdc.id")
                .getResultList();
        List<Map<String, Object>> kq = new ArrayList<>();
        for (Object r : rows) {
            Object[] a = (Object[]) r;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ((Number) a[0]).longValue());
            m.put("maHoaDon", a[1]);
            m.put("tenKhachHang", a[2]);
            m.put("soMatHang", ((Number) a[3]).intValue());
            kq.add(m);
        }
        return kq;
    }

    // =========================================================================
    // ĐÓNG CA / ĐÓNG HỘ
    // =========================================================================

    /**
     * Chủ ca đóng ca của mình. ThieuLyDoChenhLechException không rollback để giữ 2 cột chống dò số.
     */
    @Transactional(rollbackFor = Exception.class, noRollbackFor = ThieuLyDoChenhLechException.class)
    public DoiChieuCaDto dongCa(NhanVien actor, DongCaRequest req) {
        yeuCauDaDangNhap(actor);
        CaLamViec ca = khoaCaTheoId(req != null ? req.getCaId() : null);
        if (!ca.isDangMo()) {
            return snapshotDaDongNeuDuocXem(ca, actor);
        }
        if (!Objects.equals(ca.getMaNhanVienMoId(), actor.getId())) {
            throw new GiaoCaException(HttpStatus.FORBIDDEN, "CA_CUA_NGUOI_KHAC",
                    "Bạn không phải người mở ca " + ca.getMaCa() + ". Chỉ người mở ca mới được đóng ca; quản trị viên dùng chức năng Đóng hộ.");
        }
        return chotCa(ca, actor, req, false);
    }

    /** ADMIN đóng hộ ca bị bỏ quên (bắt buộc lý do). */
    @Transactional(rollbackFor = Exception.class, noRollbackFor = ThieuLyDoChenhLechException.class)
    public DoiChieuCaDto dongHo(NhanVien actor, Long caId, DongCaRequest req) {
        yeuCauDaDangNhap(actor);
        if (!laAdmin(actor)) {
            throw new GiaoCaException(HttpStatus.FORBIDDEN, "KHONG_PHAI_ADMIN",
                    "Chỉ quản trị viên (ADMIN) mới được đóng hộ ca của nhân viên khác.");
        }
        CaLamViec ca = khoaCaTheoId(caId);
        if (!ca.isDangMo()) {
            return snapshotDaDongNeuDuocXem(ca, actor);
        }
        if (req == null || trong(req.getLyDoDongHo())) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "THIEU_LY_DO_DONG_HO",
                    "Vui lòng nhập lý do đóng hộ ca trước khi xác nhận.");
        }
        if (req.getLyDoDongHo().trim().length() > 500) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "THIEU_LY_DO_DONG_HO", "Lý do đóng hộ tối đa 500 ký tự.");
        }
        DoiChieuCaDto kq = chotCa(ca, actor, req, true);
        log.warn("Giao ca: ADMIN {} đóng hộ ca {} của nhân viên #{}. Lý do: {}",
                actor.getHoTen(), ca.getMaCa(), ca.getMaNhanVienMoId(), req.getLyDoDongHo().trim());
        return kq;
    }

    /** Gọi đóng ca lần 2 (double-click, gửi lặp): không đóng lại, trả snapshot cũ. */
    private DoiChieuCaDto snapshotDaDongNeuDuocXem(CaLamViec ca, NhanVien actor) {
        kiemTraQuyenXem(ca, actor);
        DoiChieuCaDto dto = taoDoiChieu(ca);
        dto.setDaDongTruocDo(true);
        return dto;
    }

    private DoiChieuCaDto chotCa(CaLamViec ca, NhanVien actor, DongCaRequest req, boolean laDongHo) {
        // 1. Server tự cộng tiền thực đếm từ mệnh giá (không nhận tổng từ client)
        Map<Long, Integer> menhGia = chuanHoaMenhGia(req.getMenhGia());
        BigDecimal thucDem = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> e : menhGia.entrySet()) {
            thucDem = thucDem.add(BigDecimal.valueOf(e.getKey()).multiply(BigDecimal.valueOf(e.getValue())));
        }
        BigDecimal deLai = req.getTienDeLaiKet();
        if (!laSoTienNguyenKhongAm(deLai) || deLai.compareTo(thucDem) > 0) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "TIEN_DE_LAI_KHONG_HOP_LE",
                    "Tiền để lại két phải là số tiền nguyên, không âm và không lớn hơn số tiền vừa đếm.");
        }
        String lyDoLech = trong(req.getLyDoChenhLech()) ? null : req.getLyDoChenhLech().trim();
        if (lyDoLech != null && lyDoLech.length() > 500) {
            throw new GiaoCaException(HttpStatus.BAD_REQUEST, "LY_DO_QUA_DAI", "Lý do chênh lệch tối đa 500 ký tự.");
        }

        // 2. Còn hóa đơn chờ có hàng (đang giữ kho) thì chặn (đọc sau khi đã khóa dòng ca)
        List<Map<String, Object>> hdcConHang = layHoaDonChoConHang();
        if (!hdcConHang.isEmpty()) {
            List<String> ma = hdcConHang.stream().map(m -> String.valueOf(m.get("maHoaDon"))).toList();
            throw new GiaoCaException(HttpStatus.CONFLICT, "CON_HOA_DON_CHO",
                    "Còn " + ma.size() + " hóa đơn chờ đang giữ hàng (" + String.join(", ", ma)
                            + "). Thanh toán hoặc hủy các hóa đơn này ở màn hình Bán tại quầy rồi đóng ca lại.",
                    hdcConHang);
        }

        // 3. Tính số liệu từ đơn POS của ca + phiếu thu/chi
        TongHopCa th = tongHop(ca);
        BigDecimal kyVong = nz(ca.getTienDauCa()).add(th.tienMatDon).add(th.tongThu).subtract(th.tongChi);
        BigDecimal chenhLech = thucDem.subtract(kyVong);

        if (ca.getTienMatDemLanDau() == null) {
            ca.setTienMatDemLanDau(thucDem);
        }

        // 4. Lệch vượt ngưỡng mà thiếu lý do: CHỈ lưu 2 cột chống dò số rồi báo lỗi (không rollback)
        if (chenhLech.abs().compareTo(nz(nguongChenhLech)) > 0 && lyDoLech == null) {
            ca.setSoLanNopDem((ca.getSoLanNopDem() != null ? ca.getSoLanNopDem() : 0) + 1);
            caLamViecRepository.saveAndFlush(ca);
            throw new ThieuLyDoChenhLechException();
        }

        // 5. Snapshot
        BigDecimal tong = th.dtTienMat.add(th.dtQr).add(th.dtShopee).add(th.dtKhac);
        if (tong.compareTo(th.tongDoanhThu) != 0) {
            throw new IllegalStateException("Tổng doanh thu theo phương thức không khớp tổng doanh thu POS, hủy đóng ca.");
        }
        ca.setTrangThai(CaLamViec.DA_DONG);
        ca.setThoiGianDong(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS)); // khớp độ chính xác datetime2(6)
        ca.setMaNhanVienDongId(actor.getId());
        ca.setLaDongHo(laDongHo);
        ca.setLyDoDongHo(laDongHo ? req.getLyDoDongHo().trim() : null);
        ca.setChiTietMenhGia(menhGiaSangJson(menhGia));
        ca.setTienMatThucDem(thucDem);
        ca.setTongTienMatDon(th.tienMatDon);
        ca.setTongPhieuThu(th.tongThu);
        ca.setTongPhieuChi(th.tongChi);
        ca.setTienMatKyVong(kyVong);
        ca.setChenhLech(chenhLech);
        ca.setLyDoChenhLech(lyDoLech);
        ca.setTienDeLaiKet(deLai);
        ca.setTienNopQuy(thucDem.subtract(deLai));
        ca.setSoDonPos(th.soDon);
        ca.setDtTienMat(th.dtTienMat);
        ca.setDtQrChuyenKhoan(th.dtQr);
        ca.setDtShopeepay(th.dtShopee);
        ca.setDtKhac(th.dtKhac);
        ca.setTongDoanhThuPos(tong);
        caLamViecRepository.saveAndFlush(ca);
        log.info("Giao ca: đóng ca {} (đóng hộ: {}), thực đếm {} đ, kỳ vọng {} đ, lệch {} đ",
                ca.getMaCa(), laDongHo, thucDem, kyVong, chenhLech);
        return taoDoiChieu(ca);
    }

    private static Map<Long, Integer> chuanHoaMenhGia(Map<String, Integer> raw) {
        Map<Long, Integer> kq = new LinkedHashMap<>();
        for (Long mg : MENH_GIA_HOP_LE) {
            kq.put(mg, 0);
        }
        if (raw == null) {
            return kq;
        }
        for (Map.Entry<String, Integer> e : raw.entrySet()) {
            Long mg;
            try {
                mg = Long.parseLong(e.getKey().trim());
            } catch (Exception ex) {
                mg = null;
            }
            Integer soTo = e.getValue() != null ? e.getValue() : 0;
            if (mg == null || !kq.containsKey(mg) || soTo < 0 || soTo > 100000) {
                throw new GiaoCaException(HttpStatus.BAD_REQUEST, "MENH_GIA_KHONG_HOP_LE",
                        "Mệnh giá hoặc số tờ không hợp lệ. Chỉ nhập số tờ (số nguyên không âm) cho các mệnh giá 1.000đ đến 500.000đ.");
            }
            kq.put(mg, soTo);
        }
        return kq;
    }

    private static String menhGiaSangJson(Map<Long, Integer> m) {
        StringBuilder sb = new StringBuilder("{");
        for (Map.Entry<Long, Integer> e : m.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(e.getKey()).append("\":").append(e.getValue());
        }
        return sb.append('}').toString();
    }

    private static Map<Long, Integer> jsonSangMenhGia(String json) {
        Map<Long, Integer> kq = new LinkedHashMap<>();
        if (json == null || json.isBlank()) return kq;
        String body = json.trim().replaceAll("^\\{|}$", "");
        for (String cap : body.split(",")) {
            String[] kv = cap.split(":");
            if (kv.length == 2) {
                try {
                    kq.put(Long.parseLong(kv[0].replace("\"", "").trim()), Integer.parseInt(kv[1].trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return kq;
    }

    private static final class TongHopCa {
        int soDon;
        BigDecimal tienMatDon = BigDecimal.ZERO;
        BigDecimal dtTienMat = BigDecimal.ZERO;
        BigDecimal dtQr = BigDecimal.ZERO;
        BigDecimal dtShopee = BigDecimal.ZERO;
        BigDecimal dtKhac = BigDecimal.ZERO;
        BigDecimal tongDoanhThu = BigDecimal.ZERO;
        BigDecimal tongThu = BigDecimal.ZERO;
        BigDecimal tongChi = BigDecimal.ZERO;
    }

    /**
     * Tiền thu mỗi đơn = tien_khach_dua − tien_thua_tra_khach (bất biến sau khi bán).
     * KHÔNG dùng tong_thanh_toan vì đổi trả có thể giảm cột này về sau.
     */
    private TongHopCa tongHop(CaLamViec ca) {
        entityManager.flush();
        TongHopCa th = new TongHopCa();
        List<?> rows = entityManager.createNativeQuery(
                        "SELECT p.ma_phuong_thuc, p.loai_cong, d.tien_khach_dua, d.tien_thua_tra_khach "
                                + "FROM don_hang d LEFT JOIN phuong_thuc_thanh_toan p ON p.id = d.ma_phuong_thuc_id "
                                + "WHERE d.ma_ca_lam_viec_id = ?1 AND d.loai_don_hang = 'TAI_QUAY'")
                .setParameter(1, ca.getId())
                .getResultList();
        for (Object r : rows) {
            Object[] a = (Object[]) r;
            BigDecimal thu = nz((BigDecimal) a[2]).subtract(nz((BigDecimal) a[3]));
            String nhom = nhomPhuongThucPos((String) a[0], (String) a[1]);
            th.soDon++;
            th.tongDoanhThu = th.tongDoanhThu.add(thu);
            if (NHOM_TIEN_MAT.equals(nhom)) {
                th.dtTienMat = th.dtTienMat.add(thu);
                th.tienMatDon = th.tienMatDon.add(thu);
            } else if (NHOM_QR_CHUYEN_KHOAN.equals(nhom)) {
                th.dtQr = th.dtQr.add(thu);
            } else if (NHOM_SHOPEEPAY.equals(nhom)) {
                th.dtShopee = th.dtShopee.add(thu);
            } else {
                th.dtKhac = th.dtKhac.add(thu);
            }
        }
        for (PhieuThuChiCa p : phieuThuChiCaRepository.findByMaCaLamViecIdOrderByNgayTaoAscIdAsc(ca.getId())) {
            if (PhieuThuChiCa.THU.equals(p.getLoai())) {
                th.tongThu = th.tongThu.add(nz(p.getSoTien()));
            } else {
                th.tongChi = th.tongChi.add(nz(p.getSoTien()));
            }
        }
        return th;
    }

    /** Chỉ dùng cho ca DA_DONG: đọc thẳng từ snapshot, không tính lại. */
    private DoiChieuCaDto taoDoiChieu(CaLamViec ca) {
        if (ca.isDangMo()) {
            throw new IllegalStateException("Không được tạo bảng đối chiếu cho ca đang mở (đếm mù).");
        }
        return DoiChieuCaDto.builder()
                .id(ca.getId())
                .maCa(ca.getMaCa())
                .trangThai(ca.getTrangThai())
                .tenChuCa(tenNhanVien(ca.getMaNhanVienMoId()))
                .thoiGianMo(ca.getThoiGianMo())
                .thoiGianDong(ca.getThoiGianDong())
                .tenNguoiDong(tenNhanVien(ca.getMaNhanVienDongId()))
                .laDongHo(Boolean.TRUE.equals(ca.getLaDongHo()))
                .lyDoDongHo(ca.getLyDoDongHo())
                .tienDauCa(ca.getTienDauCa())
                .tienCaTruocDeLai(ca.getTienCaTruocDeLai())
                .ghiChuMoCa(ca.getGhiChuMoCa())
                .chiTietMenhGia(jsonSangMenhGia(ca.getChiTietMenhGia()))
                .tienMatThucDem(ca.getTienMatThucDem())
                .tienMatDemLanDau(ca.getTienMatDemLanDau())
                .soLanNopDem(ca.getSoLanNopDem())
                .tongTienMatDon(ca.getTongTienMatDon())
                .tongPhieuThu(ca.getTongPhieuThu())
                .tongPhieuChi(ca.getTongPhieuChi())
                .tienMatKyVong(ca.getTienMatKyVong())
                .chenhLech(ca.getChenhLech())
                .lyDoChenhLech(ca.getLyDoChenhLech())
                .tienDeLaiKet(ca.getTienDeLaiKet())
                .tienNopQuy(ca.getTienNopQuy())
                .soDonPos(ca.getSoDonPos())
                .dtTienMat(ca.getDtTienMat())
                .dtQrChuyenKhoan(ca.getDtQrChuyenKhoan())
                .dtShopeepay(ca.getDtShopeepay())
                .dtKhac(ca.getDtKhac())
                .tongDoanhThuPos(ca.getTongDoanhThuPos())
                .build();
    }

    // =========================================================================
    // LỊCH SỬ & CHI TIẾT (trang /admin/giao-ca)
    // =========================================================================

    private void kiemTraQuyenXem(CaLamViec ca, NhanVien actor) {
        yeuCauDaDangNhap(actor);
        if (!laAdmin(actor) && !Objects.equals(ca.getMaNhanVienMoId(), actor.getId())) {
            throw new GiaoCaException(HttpStatus.FORBIDDEN, "KHONG_CO_QUYEN_XEM_CA",
                    "Bạn chỉ được xem ca của chính mình.");
        }
    }

    /** Nhân viên chỉ thấy ca của mình; ADMIN thấy toàn bộ và lọc được theo nhân viên. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> danhSachCa(NhanVien actor, LocalDate tuNgay, LocalDate denNgay,
                                                Long nhanVienId, String trangThai) {
        yeuCauDaDangNhap(actor);
        Long locNv = laAdmin(actor) ? nhanVienId : actor.getId();
        String tt = (CaLamViec.DANG_MO.equals(trangThai) || CaLamViec.DA_DONG.equals(trangThai)) ? trangThai : null;
        List<CaLamViec> ds = caLamViecRepository.timKiem(
                tuNgay != null ? tuNgay.atStartOfDay() : null,
                denNgay != null ? denNgay.plusDays(1).atStartOfDay() : null,
                locNv, tt);
        List<Map<String, Object>> kq = new ArrayList<>();
        for (CaLamViec ca : ds) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ca.getId());
            m.put("maCa", ca.getMaCa());
            m.put("trangThai", ca.getTrangThai());
            m.put("tenChuCa", tenNhanVien(ca.getMaNhanVienMoId()));
            m.put("thoiGianMo", ca.getThoiGianMo());
            m.put("thoiGianDong", ca.getThoiGianDong());
            m.put("laDongHo", Boolean.TRUE.equals(ca.getLaDongHo()));
            m.put("quaHan", quaHan(ca));
            // Đếm mù: ca đang mở không có số liệu tiền
            if (!ca.isDangMo()) {
                m.put("soDonPos", ca.getSoDonPos());
                m.put("tongDoanhThuPos", ca.getTongDoanhThuPos());
                m.put("chenhLech", ca.getChenhLech());
            }
            kq.add(m);
        }
        return kq;
    }

    @Transactional(readOnly = true)
    public CaLamViec layCaDuocXem(NhanVien actor, Long caId) {
        CaLamViec ca = caLamViecRepository.findById(caId)
                .orElseThrow(() -> new GiaoCaException(HttpStatus.NOT_FOUND, "KHONG_TIM_THAY_CA", "Không tìm thấy ca làm việc này."));
        kiemTraQuyenXem(ca, actor);
        return ca;
    }

    @Transactional(readOnly = true)
    public DoiChieuCaDto layDoiChieuCaDaDong(NhanVien actor, Long caId) {
        CaLamViec ca = layCaDuocXem(actor, caId);
        return ca.isDangMo() ? null : taoDoiChieu(ca);
    }

    @Transactional(readOnly = true)
    public CaHienTaiDto thongTinCaDangMo(CaLamViec ca, NhanVien actor) {
        boolean cuaToi = actor != null && Objects.equals(actor.getId(), ca.getMaNhanVienMoId());
        return CaHienTaiDto.builder()
                .coCaMo(ca.isDangMo()).laCuaToi(cuaToi).laAdmin(laAdmin(actor))
                .id(ca.getId()).maCa(ca.getMaCa()).chuCaId(ca.getMaNhanVienMoId())
                .tenChuCa(tenNhanVien(ca.getMaNhanVienMoId())).thoiGianMo(ca.getThoiGianMo())
                .quaHan(quaHan(ca)).tienDauCa(cuaToi ? ca.getTienDauCa() : null)
                .build();
    }

    /** Đơn POS của ca ĐÃ ĐÓNG (danh sách hiển thị; tổng tiền chính thức vẫn lấy từ snapshot). */
    @Transactional(readOnly = true)
    public List<DonHang> layDonCuaCaDaDong(CaLamViec ca) {
        if (ca.isDangMo()) {
            return List.of();
        }
        return entityManager.createQuery(
                        "SELECT d FROM DonHang d WHERE d.maCaLamViecId = :id ORDER BY d.ngayTao ASC, d.id ASC", DonHang.class)
                .setParameter("id", ca.getId())
                .getResultList();
    }

    @Transactional(readOnly = true)
    public List<PhieuThuChiCa> layPhieuCuaCa(CaLamViec ca, NhanVien actor) {
        kiemTraQuyenXem(ca, actor);
        return phieuThuChiCaRepository.findByMaCaLamViecIdOrderByNgayTaoAscIdAsc(ca.getId());
    }

    @Transactional(readOnly = true)
    public List<NhanVien> layDanhSachNhanVien() {
        return nhanVienRepository.findAll();
    }
}
