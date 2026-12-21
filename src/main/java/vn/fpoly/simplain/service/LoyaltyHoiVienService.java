package vn.fpoly.simplain.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.HoiVienResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Service quản lý Hội viên, Tự động tích điểm Loyalty (Coolcash) và Thăng hạng thành viên (US16).
 * Tiêu chí 1: Đơn hàng hoàn thành cộng % điểm (so_du_coolcash).
 * Tiêu chí 2: Đạt mốc tự động lên Hạng (hang_thanh_vien).
 */
@Slf4j
@Service
public class LoyaltyHoiVienService {

    public static final String LOAI_BIEN_DONG_CONG = "CONG_HOAN_THANH_DON";
    public static final Long ID_TRANG_THAI_HOAN_THANH = 4L;
    public static final String MA_TRANG_THAI_HOAN_THANH = "HOAN_THANH";

    private final HangThanhVienRepository hangThanhVienRepository;
    private final HoSoHoiVienRepository hoSoHoiVienRepository;
    private final BienDongDiemRepository bienDongDiemRepository;
    private final DonHangRepository donHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final KhachHangRepository khachHangRepository;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    /**
     * Lấy hồ sơ hội viên và KHÓA dòng (SELECT ... UPDLOCK) tới hết transaction,
     * để 2 yêu cầu song song không cùng đọc số dư cũ rồi trừ/cộng 2 lần.
     */
    private HoSoHoiVien layHoSoVaKhoa(Long khachHangId) {
        HoSoHoiVien hoSo = layHoacTaoHoSoHoiVien(khachHangId);
        if (entityManager != null && entityManager.contains(hoSo)) {
            entityManager.flush(); // hồ sơ vừa tạo phải có trong DB trước khi khóa/đọc lại
            entityManager.refresh(hoSo, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
        return hoSo;
    }

    @Autowired
    public LoyaltyHoiVienService(HangThanhVienRepository hangThanhVienRepository,
                                 HoSoHoiVienRepository hoSoHoiVienRepository,
                                 BienDongDiemRepository bienDongDiemRepository,
                                 DonHangRepository donHangRepository,
                                 TrangThaiDonHangRepository trangThaiDonHangRepository,
                                 KhachHangRepository khachHangRepository) {
        this.hangThanhVienRepository = hangThanhVienRepository;
        this.hoSoHoiVienRepository = hoSoHoiVienRepository;
        this.bienDongDiemRepository = bienDongDiemRepository;
        this.donHangRepository = donHangRepository;
        this.trangThaiDonHangRepository = trangThaiDonHangRepository;
        this.khachHangRepository = khachHangRepository;
    }

    /**
     * Khởi tạo dữ liệu các hạng thành viên mặc định nếu bảng đang trống.
     */
    @Transactional
    public void khoiTaoHangThanhVienMacDinh() {
        if (hangThanhVienRepository.count() == 0) {
            hangThanhVienRepository.save(HangThanhVien.builder()
                    .tenHang("Đồng")
                    .chiTieuNamToiThieu(BigDecimal.ZERO)
                    .phanTramHoanTien(new BigDecimal("1.00"))
                    .build());
            hangThanhVienRepository.save(HangThanhVien.builder()
                    .tenHang("Bạc")
                    .chiTieuNamToiThieu(new BigDecimal("1000000.00"))
                    .phanTramHoanTien(new BigDecimal("3.00"))
                    .build());
            hangThanhVienRepository.save(HangThanhVien.builder()
                    .tenHang("Vàng")
                    .chiTieuNamToiThieu(new BigDecimal("3000000.00"))
                    .phanTramHoanTien(new BigDecimal("5.00"))
                    .build());
            hangThanhVienRepository.save(HangThanhVien.builder()
                    .tenHang("Bạch Kim")
                    .chiTieuNamToiThieu(new BigDecimal("6000000.00"))
                    .phanTramHoanTien(new BigDecimal("8.00"))
                    .build());
        }
    }

    /**
     * Lấy hoặc tự động khởi tạo Hồ sơ hội viên cho khách hàng.
     */
    @Transactional
    public HoSoHoiVien layHoacTaoHoSoHoiVien(Long khachHangId) {
        khoiTaoHangThanhVienMacDinh();
        return hoSoHoiVienRepository.findByMaKhachHangId(khachHangId).orElseGet(() -> {
            HangThanhVien hangMacDinh = hangThanhVienRepository.findFirstByOrderByChiTieuNamToiThieuAsc()
                    .orElseGet(() -> hangThanhVienRepository.findAll().stream().findFirst()
                            .orElseThrow(() -> new IllegalStateException("Hệ thống chưa cấu hình Hạng thành viên")));

            HoSoHoiVien moi = HoSoHoiVien.builder()
                    .maKhachHangId(khachHangId)
                    .maHangHienTaiId(hangMacDinh.getId())
                    .soDuCoolcash(BigDecimal.ZERO)
                    .tongChiTieuNam(BigDecimal.ZERO)
                    .build();
            return hoSoHoiVienRepository.save(moi);
        });
    }

    /**
     * Xử lý Tự động tích điểm Loyalty (Coolcash) và Thăng hạng khi Đơn hàng hoàn thành (US16 - Tiêu chí 1 & 2).
     *
     * @param donHangId ID của đơn hàng vừa hoàn thành
     * @return Hồ sơ hội viên sau khi tích điểm và cập nhật hạng
     */
    @Transactional
    public HoSoHoiVien xuLyTichDiemVaThangHang(Long donHangId) {
        DonHang donHang = donHangRepository.findById(donHangId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng với mã ID: " + donHangId));

        if (donHang.getKhachHang() == null || donHang.getKhachHang().getId() == null) {
            // Đơn hàng vãng lai không có tài khoản khách hàng -> không tích điểm
            return null;
        }

        Long khachHangId = donHang.getKhachHang().getId();

        // Kiểm tra điều kiện trạng thái HOAN_THANH
        boolean daHoanThanh = false;
        if (donHang.getTrangThaiDonHang() != null) {
            Long maTtId = donHang.getTrangThaiDonHang().getId();
            String maTt = donHang.getTrangThaiDonHang().getMaTrangThai();
            if (ID_TRANG_THAI_HOAN_THANH.equals(maTtId) || MA_TRANG_THAI_HOAN_THANH.equalsIgnoreCase(maTt)) {
                daHoanThanh = true;
            }
        }

        if (!daHoanThanh) {
            throw new IllegalStateException("Đơn hàng chưa hoàn thành, chỉ tích điểm cho đơn hàng ở trạng thái HOÀN THÀNH!");
        }

        // Khóa hồ sơ trước, rồi mới kiểm tra trùng (2 yêu cầu song song không cùng cộng điểm)
        HoSoHoiVien hoSo = layHoSoVaKhoa(khachHangId);

        // Kiểm tra trùng lặp: Nếu đơn hàng này đã được tích điểm trước đó thì không cộng lại (Idempotent)
        if (bienDongDiemRepository.existsByMaDonHangIdAndLoaiBienDong(donHangId, LOAI_BIEN_DONG_CONG)) {
            return hoSo;
        }

        HangThanhVien hangHienTai = hangThanhVienRepository.findById(hoSo.getMaHangHienTaiId())
                .orElseGet(() -> hangThanhVienRepository.findFirstByOrderByChiTieuNamToiThieuAsc().orElse(null));

        BigDecimal phanTramHoan = (hangHienTai != null && hangHienTai.getPhanTramHoanTien() != null)
                ? hangHienTai.getPhanTramHoanTien()
                : new BigDecimal("1.00");

        // Tiền thực tế thanh toán
        BigDecimal tongThanhToan = donHang.getTongThanhToan() != null ? donHang.getTongThanhToan() : BigDecimal.ZERO;

        // Tiêu chí 1: Tính số điểm tích luỹ = tongThanhToan * (phanTram / 100)
        BigDecimal soDiemCong = tongThanhToan
                .multiply(phanTramHoan)
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);

        // Cộng dồn điểm vào số dư Coolcash
        BigDecimal soDuMoi = (hoSo.getSoDuCoolcash() != null ? hoSo.getSoDuCoolcash() : BigDecimal.ZERO).add(soDiemCong);
        hoSo.setSoDuCoolcash(soDuMoi);

        // Cộng dồn chi tiêu năm
        BigDecimal tongChiTieuMoi = (hoSo.getTongChiTieuNam() != null ? hoSo.getTongChiTieuNam() : BigDecimal.ZERO).add(tongThanhToan);
        hoSo.setTongChiTieuNam(tongChiTieuMoi);

        // Tiêu chí 2: Tự động lên hạng khi đạt mốc chi tiêu (hang_thanh_vien)
        List<HangThanhVien> dsHangGiamDan = hangThanhVienRepository.findAllByOrderByChiTieuNamToiThieuDesc();
        for (HangThanhVien h : dsHangGiamDan) {
            if (tongChiTieuMoi.compareTo(h.getChiTieuNamToiThieu()) >= 0) {
                // Đạt mốc của hạng h
                hoSo.setMaHangHienTaiId(h.getId());
                break;
            }
        }

        // Lưu hồ sơ cập nhật
        HoSoHoiVien hoSoSaved = hoSoHoiVienRepository.save(hoSo);

        // Ghi nhận lịch sử biến động điểm
        BienDongDiem bienDong = BienDongDiem.builder()
                .maKhachHangId(khachHangId)
                .maDonHangId(donHangId)
                .loaiBienDong(LOAI_BIEN_DONG_CONG)
                .soDiem(soDiemCong)
                .noiDung("Tích lũy " + phanTramHoan + "% Coolcash từ đơn hàng #" + donHang.getMaDonHang() + " giao thành công")
                .ngayTao(LocalDateTime.now())
                .build();
        bienDongDiemRepository.save(bienDong);

        return hoSoSaved;
    }

    /**
     * Lấy thông tin Hội viên, Hạng và Tiến trình thăng hạng của khách hàng (chỉ đọc, không ghi DB trong readOnly transaction).
     */
    @Transactional(readOnly = true)
    public HoiVienResponse layThongTinHoiVien(Long khachHangId) {
        HoSoHoiVien hoSo = hoSoHoiVienRepository.findByMaKhachHangId(khachHangId)
                .orElseGet(() -> {
                    HangThanhVien hangMacDinh = hangThanhVienRepository.findFirstByOrderByChiTieuNamToiThieuAsc().orElse(null);
                    return HoSoHoiVien.builder()
                            .maKhachHangId(khachHangId)
                            .maHangHienTaiId(hangMacDinh != null ? hangMacDinh.getId() : 1L)
                            .soDuCoolcash(BigDecimal.ZERO)
                            .tongChiTieuNam(BigDecimal.ZERO)
                            .build();
                });

        KhachHang kh = khachHangRepository.findById(khachHangId).orElse(null);
        HangThanhVien hangHienTai = hangThanhVienRepository.findById(hoSo.getMaHangHienTaiId())
                .orElseGet(() -> hangThanhVienRepository.findFirstByOrderByChiTieuNamToiThieuAsc().orElse(null));

        List<HangThanhVien> dsHangTangDan = hangThanhVienRepository.findAllByOrderByChiTieuNamToiThieuAsc();

        // Tìm hạng tiếp theo
        HangThanhVien hangTiepTheo = null;
        if (hangHienTai != null) {
            for (HangThanhVien h : dsHangTangDan) {
                if (h.getChiTieuNamToiThieu().compareTo(hangHienTai.getChiTieuNamToiThieu()) > 0) {
                    hangTiepTheo = h;
                    break;
                }
            }
        }

        BigDecimal chiTieuHienTai = hoSo.getTongChiTieuNam() != null ? hoSo.getTongChiTieuNam() : BigDecimal.ZERO;
        String tenHangTiep = "Đã đạt Hạng cao nhất (VIP)";
        BigDecimal chiTieuMocTiep = chiTieuHienTai;
        BigDecimal chiTieuCanThem = BigDecimal.ZERO;
        int phanTramTienTrinh = 100;

        if (hangTiepTheo != null) {
            tenHangTiep = hangTiepTheo.getTenHang();
            chiTieuMocTiep = hangTiepTheo.getChiTieuNamToiThieu();
            chiTieuCanThem = chiTieuMocTiep.subtract(chiTieuHienTai).max(BigDecimal.ZERO);

            BigDecimal mocHienTai = (hangHienTai != null && hangHienTai.getChiTieuNamToiThieu() != null)
                    ? hangHienTai.getChiTieuNamToiThieu()
                    : BigDecimal.ZERO;

            BigDecimal khoangCach = chiTieuMocTiep.subtract(mocHienTai);
            BigDecimal daDat = chiTieuHienTai.subtract(mocHienTai).max(BigDecimal.ZERO);

            if (khoangCach.compareTo(BigDecimal.ZERO) > 0) {
                phanTramTienTrinh = daDat.multiply(new BigDecimal("100"))
                        .divide(khoangCach, 0, RoundingMode.DOWN)
                        .min(new BigDecimal("100"))
                        .intValue();
            }
        }

        List<BienDongDiem> dsBienDong = bienDongDiemRepository.findByMaKhachHangIdOrderByNgayTaoDesc(khachHangId);

        return HoiVienResponse.builder()
                .maKhachHangId(khachHangId)
                .maKhachHang(kh != null ? kh.getMaKhachHang() : "")
                .hoTen(kh != null ? kh.getHoTen() : "")
                .maHangHienTaiId(hangHienTai != null ? hangHienTai.getId() : 1L)
                .tenHang(hangHienTai != null ? hangHienTai.getTenHang() : "Đồng")
                .phanTramHoanTien(hangHienTai != null ? hangHienTai.getPhanTramHoanTien() : new BigDecimal("1.00"))
                .chiTieuToiThieuHangHienTai(hangHienTai != null ? hangHienTai.getChiTieuNamToiThieu() : BigDecimal.ZERO)
                .soDuCoolcash(hoSo.getSoDuCoolcash() != null ? hoSo.getSoDuCoolcash() : BigDecimal.ZERO)
                .tongChiTieuNam(chiTieuHienTai)
                .tenHangTiepTheo(tenHangTiep)
                .chiTieuMocTiepTheo(chiTieuMocTiep)
                .chiTieuCanThemDeLenHang(chiTieuCanThem)
                .phanTramTienTrinh(phanTramTienTrinh)
                .danhSachBienDong(dsBienDong != null ? dsBienDong : Collections.emptyList())
                .build();
    }

    /**
     * Cập nhật trạng thái đơn hàng sang HOAN_THANH và tự động kích hoạt tiến trình tích điểm + thăng hạng.
     */
    @Transactional
    public HoSoHoiVien hoanThanhDonHangVaTichDiem(Long donHangId) {
        DonHang donHang = donHangRepository.findById(donHangId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng: " + donHangId));

        String maTrangThaiHienTai = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : null;
        if ("DA_HUY".equalsIgnoreCase(maTrangThaiHienTai) || "HANG_THAT_LAC".equalsIgnoreCase(maTrangThaiHienTai)) {
            throw new IllegalStateException("Đơn hàng đã hủy/thất lạc, không thể hoàn thành và tích điểm.");
        }

        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findById(ID_TRANG_THAI_HOAN_THANH)
                .orElseGet(() -> trangThaiDonHangRepository.findAll().stream()
                        .filter(t -> MA_TRANG_THAI_HOAN_THANH.equalsIgnoreCase(t.getMaTrangThai()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("Chưa cấu hình trạng thái HOAN_THANH")));

        donHang.setTrangThaiDonHang(ttHoanThanh);
        donHangRepository.save(donHang);

        return xuLyTichDiemVaThangHang(donHangId);
    }

    /**
     * Trừ điểm Coolcash khi khách hàng sử dụng để thanh toán đơn hàng (US19).
     */
    @Transactional
    public void truDiemThanhToan(Long khachHangId, Long donHangId, String maDonHang, BigDecimal soDiemTru) {
        if (khachHangId == null || soDiemTru == null || soDiemTru.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        HoSoHoiVien hoSo = layHoSoVaKhoa(khachHangId);
        BigDecimal soDuHienCo = hoSo.getSoDuCoolcash() != null ? hoSo.getSoDuCoolcash() : BigDecimal.ZERO;

        if (soDiemTru.compareTo(soDuHienCo) > 0) {
            throw new IllegalArgumentException("Số điểm Coolcash yêu cầu (" + soDiemTru + ") vượt quá số dư hiện có (" + soDuHienCo + ")!");
        }

        hoSo.setSoDuCoolcash(soDuHienCo.subtract(soDiemTru));
        hoSoHoiVienRepository.save(hoSo);

        BienDongDiem bienDong = BienDongDiem.builder()
                .maKhachHangId(khachHangId)
                .maDonHangId(donHangId)
                .loaiBienDong("TRU_THANH_TOAN_DON")
                .soDiem(soDiemTru.negate())
                .noiDung("Sử dụng " + soDiemTru.stripTrailingZeros().toPlainString() + " Coolcash thanh toán đơn hàng #" + maDonHang)
                .ngayTao(LocalDateTime.now())
                .build();
        bienDongDiemRepository.save(bienDong);
    }

    /**
     * Hoàn lại điểm Coolcash khi đơn hàng bị hủy (US23).
     */
    @Transactional
    public void hoanDiemKhiHuyDon(Long khachHangId, Long donHangId, String maDonHang, BigDecimal soDiemHoan) {
        if (khachHangId == null || soDiemHoan == null || soDiemHoan.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        HoSoHoiVien hoSo = layHoSoVaKhoa(khachHangId);
        // Mỗi đơn chỉ hoàn điểm 1 lần (chặn hủy đơn 2 lần song song hoàn CoolCash 2 lần)
        if (donHangId != null && bienDongDiemRepository.existsByMaDonHangIdAndLoaiBienDong(donHangId, "HOAN_DIEM_HUY_DON")) {
            return;
        }
        BigDecimal soDuHienCo = hoSo.getSoDuCoolcash() != null ? hoSo.getSoDuCoolcash() : BigDecimal.ZERO;
        hoSo.setSoDuCoolcash(soDuHienCo.add(soDiemHoan));
        hoSoHoiVienRepository.save(hoSo);

        BienDongDiem bienDong = BienDongDiem.builder()
                .maKhachHangId(khachHangId)
                .maDonHangId(donHangId)
                .loaiBienDong("HOAN_DIEM_HUY_DON")
                .soDiem(soDiemHoan)
                .noiDung("Hoàn lại " + soDiemHoan.stripTrailingZeros().toPlainString() + " Coolcash từ đơn hàng bị hủy #" + maDonHang)
                .ngayTao(LocalDateTime.now())
                .build();
        bienDongDiemRepository.save(bienDong);
        log.info("Loyalty US23: Đã hoàn lại {} điểm Coolcash cho khách #{} từ đơn hủy #{}", soDiemHoan, khachHangId, maDonHang);
    }

    /**
     * Thu hồi điểm Coolcash và chi tiêu tích lũy (đồng thời tính lại hạng VIP) khi đơn hàng được Trả hàng hoàn tiền (RMA).
     */
    @Transactional
    public HoSoHoiVien thuHoiDiemKhiTraHang(Long donHangId, BigDecimal tongDaHoan) {
        return thuHoiDiemKhiTraHang(donHangId, null, tongDaHoan);
    }

    /**
     * Thu hồi điểm theo hai mốc lũy kế tiền đã hoàn của đơn: {@code daHoanTruocDo} (trước lần chi này) và {@code tongDaHoan} (sau).
     * DonHang.tongThanhToan giữ nguyên gốc khi đổi/trả nên phải truyền mốc trước; null = suy từ đơn cũ (gốc - tongThanhToan).
     */
    public HoSoHoiVien thuHoiDiemKhiTraHang(Long donHangId, BigDecimal daHoanTruocDo, BigDecimal tongDaHoan) {
        if (donHangId == null || tongDaHoan == null || tongDaHoan.signum() <= 0) return null;
        DonHang donHang = donHangRepository.findById(donHangId).orElse(null);
        if (donHang == null || donHang.getKhachHang() == null || donHang.getKhachHang().getId() == null) {
            return null;
        }

        // Chỉ thu hồi nếu đơn hàng này trước đó đã từng được cộng điểm
        java.util.Optional<BienDongDiem> optCongDiem = bienDongDiemRepository
                .findFirstByMaDonHangIdAndLoaiBienDong(donHangId, LOAI_BIEN_DONG_CONG);
        if (optCongDiem.isEmpty()) {
            return null;
        }

        Long khachHangId = donHang.getKhachHang().getId();
        HoSoHoiVien hoSo = layHoSoVaKhoa(khachHangId);
        // So sánh hai mốc lũy kế trước/sau khi chi. Chia nhỏ phiếu không làm tròn nhiều lần.
        BigDecimal goc = donHang.getTongHoaDonBanDau();
        if (goc.signum() <= 0) return hoSo;
        BigDecimal daHoanTruoc = (daHoanTruocDo != null ? daHoanTruocDo
                : goc.subtract(java.util.Objects.requireNonNullElse(donHang.getTongThanhToan(), goc)))
                .max(BigDecimal.ZERO).min(goc);
        BigDecimal chiTieuThuHoi = tongDaHoan.min(goc).subtract(daHoanTruoc);
        if (chiTieuThuHoi.signum() <= 0) return hoSo;
        BigDecimal diemDaCong = optCongDiem.get().getSoDiem();
        BigDecimal soDiemThuHoi = diemDaCong.multiply(tongDaHoan.min(goc)).divide(goc, 0, RoundingMode.HALF_UP)
                .subtract(diemDaCong.multiply(daHoanTruoc).divide(goc, 0, RoundingMode.HALF_UP));

        BigDecimal soDuHienCo = hoSo.getSoDuCoolcash() != null ? hoSo.getSoDuCoolcash() : BigDecimal.ZERO;
        hoSo.setSoDuCoolcash(soDuHienCo.subtract(soDiemThuHoi).max(BigDecimal.ZERO));

        BigDecimal tongChiTieuHienCo = hoSo.getTongChiTieuNam() != null ? hoSo.getTongChiTieuNam() : BigDecimal.ZERO;
        BigDecimal tongChiTieuMoi = tongChiTieuHienCo.subtract(chiTieuThuHoi).max(BigDecimal.ZERO);
        hoSo.setTongChiTieuNam(tongChiTieuMoi);

        // Tính lại hạng thành viên theo tổng chi tiêu năm sau khi trừ trả hàng
        List<HangThanhVien> dsHangGiamDan = hangThanhVienRepository.findAllByOrderByChiTieuNamToiThieuDesc();
        for (HangThanhVien h : dsHangGiamDan) {
            if (tongChiTieuMoi.compareTo(h.getChiTieuNamToiThieu()) >= 0) {
                hoSo.setMaHangHienTaiId(h.getId());
                break;
            }
        }

        HoSoHoiVien saved = hoSoHoiVienRepository.save(hoSo);

        BienDongDiem bienDong = BienDongDiem.builder()
                .maKhachHangId(khachHangId)
                .maDonHangId(donHangId)
                .loaiBienDong("THU_HOI_TRA_HANG")
                .soDiem(soDiemThuHoi.negate())
                .noiDung("Thu hồi " + soDiemThuHoi.stripTrailingZeros().toPlainString()
                        + " Coolcash và " + chiTieuThuHoi.stripTrailingZeros().toPlainString()
                        + " đ chi tiêu do trả hàng hoàn tiền đơn #" + donHang.getMaDonHang())
                .ngayTao(LocalDateTime.now())
                .build();
        bienDongDiemRepository.save(bienDong);
        log.info("Loyalty RMA: Đã thu hồi {} điểm & {} đ chi tiêu cho khách #{} từ đơn trả #{}",
                soDiemThuHoi, chiTieuThuHoi, khachHangId, donHang.getMaDonHang());
        return saved;
    }
}
