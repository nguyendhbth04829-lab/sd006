package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.ValidateVoucherResultDto;
import vn.fpoly.simplain.dto.VoucherKhachHangDto;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.entity.VoucherSoHuu;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.repository.VoucherSoHuuRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Service xử lý nghiệp vụ Khách hàng Thu thập và Áp dụng Mã giảm giá (US27 - Mod 6 / Voucher - Khoa).
 * - Tiêu chí 1: Lưu voucher vào voucher_so_huu (Ví voucher cá nhân).
 * - Tiêu chí 2: API Validate check mã còn lượt / có hợp lệ với đơn hàng hay không.
 * - Thông báo lỗi rõ ràng, chi tiết, thân thiện để người dùng nhận biết ngay lập tức.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoucherKhachHangService {

    private final MaGiamGiaRepository maGiamGiaRepository;
    private final VoucherSoHuuRepository voucherSoHuuRepository;
    private final KhachHangRepository khachHangRepository;
    private final DonHangRepository donHangRepository;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    public static final String THONG_BAO_CAN_TAI_KHOAN_VOUCHER =
            "Mã giảm giá chỉ áp dụng cho khách hàng có tài khoản. Vui lòng đăng nhập hoặc chọn/tạo khách hàng trước khi áp mã.";

    // =========================================================================
    // TIÊU CHÍ 1: THU THẬP & LƯU VOUCHER VÀO VÍ VOUCHER_SO_HUU (US27)
    // =========================================================================

    /**
     * Khách hàng thu thập Voucher vào Ví cá nhân (voucher_so_huu).
     * Kiểm tra chặt chẽ điều kiện: Đăng nhập, trạng thái hoạt động, hạn sử dụng,
     * lượt dùng toàn hệ thống, ngân sách, giới hạn mỗi người dùng.
     */
    @Transactional
    public VoucherSoHuu luuVoucherVaoVi(Long khachHangId, Long voucherId) {
        if (khachHangId == null) {
            throw new IllegalArgumentException("Vui lòng đăng nhập tài khoản để thu thập mã giảm giá vào Ví Voucher!");
        }

        KhachHang khachHang = khachHangRepository.findById(khachHangId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin khách hàng trong hệ thống!"));

        if (voucherId == null) {
            throw new IllegalArgumentException("Mã chương trình giảm giá không hợp lệ!");
        }

        MaGiamGia voucher = maGiamGiaRepository.findById(voucherId)
                .orElseThrow(() -> new IllegalArgumentException("Mã giảm giá này không tồn tại trên hệ thống!"));

        LocalDateTime now = LocalDateTime.now();

        // 1. Kiểm tra kích hoạt
        if (!Boolean.TRUE.equals(voucher.getKichHoat())) {
            throw new IllegalArgumentException("Mã giảm giá [" + voucher.getMaCode() + "] đang tạm ngưng phát hành.");
        }

        // 2. Kiểm tra thời gian bắt đầu
        if (voucher.getNgayBatDau() != null && now.isBefore(voucher.getNgayBatDau())) {
            throw new IllegalArgumentException("Mã giảm giá [" + voucher.getMaCode() +
                    "] chưa đến thời gian áp dụng (Bắt đầu từ: " + voucher.getNgayBatDau().format(DATE_TIME_FORMATTER) + ").");
        }

        // 3. Kiểm tra hạn sử dụng
        if (voucher.getNgayKetThuc() != null && now.isAfter(voucher.getNgayKetThuc())) {
            throw new IllegalArgumentException("Mã giảm giá [" + voucher.getMaCode() +
                    "] đã hết hạn sử dụng vào lúc: " + voucher.getNgayKetThuc().format(DATE_TIME_FORMATTER) + ".");
        }

        // 4. Kiểm tra lượt phát hành toàn sàn
        if (voucher.getTongSoLuong() != null && voucher.getSoLuongDaDung() != null
                && voucher.getSoLuongDaDung() >= voucher.getTongSoLuong()) {
            throw new IllegalArgumentException("Rất tiếc! Mã giảm giá [" + voucher.getMaCode() +
                    "] đã được thu thập và sử dụng hết lượt trên toàn hệ thống.");
        }

        // 5. Kiểm tra ngân sách chương trình
        if (voucher.getNganSach() != null && voucher.getNganSachDaDung() != null
                && voucher.getNganSachDaDung().compareTo(voucher.getNganSach()) >= 0) {
            throw new IllegalArgumentException("Rất tiếc! Chương trình ưu đãi [" + voucher.getMaCode() +
                    "] đã đạt hạn mức ngân sách tối đa.");
        }

        // 6. Kiểm tra xem khách hàng đã có voucher này trong ví mà chưa sử dụng chưa
        boolean daCoChuaDung = voucherSoHuuRepository.existsByMaKhachHangIdAndMaGiamGiaIdAndDaSuDung(khachHangId, voucher.getId(), false);
        if (daCoChuaDung) {
            throw new IllegalArgumentException("Bạn đã thu thập và đã lưu mã giảm giá [" + voucher.getMaCode() +
                    "] trong Ví Voucher rồi! Hãy mở Giỏ hàng hoặc Thanh toán để sử dụng ngay.");
        }

        // 7. Kiểm tra giới hạn mỗi khách hàng (gioiHanMoiUser) cả số lần đã lưu và số đơn đã sử dụng
        int gioiHanUser = voucher.getGioiHanMoiUser() != null ? voucher.getGioiHanMoiUser() : 1;
        long soLanDaNhan = voucherSoHuuRepository.countByMaKhachHangIdAndMaGiamGiaId(khachHangId, voucher.getId());
        long soDonDaDung = donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHangId, voucher.getId());
        if (soDonDaDung >= gioiHanUser) {
            throw new IllegalArgumentException("Bạn đã dùng hết lượt cho phép của mã giảm giá [" + voucher.getMaCode() +
                    "] (Tối đa " + gioiHanUser + " lượt/khách hàng)!");
        }
        if (soLanDaNhan >= gioiHanUser) {
            throw new IllegalArgumentException("Bạn đã đạt giới hạn nhận mã giảm giá [" + voucher.getMaCode() +
                    "] (Tối đa " + gioiHanUser + " lượt/khách hàng)!");
        }

        // 8. Lưu vào ví. Bảng voucher_so_huu chỉ cho mỗi khách 1 dòng/voucher (unique index), nên nếu khách
        //    đã từng dùng mã này và vẫn còn lượt thì "nạp lại" dòng cũ thay vì thêm dòng mới (trước đây gây lỗi trùng khóa).
        VoucherSoHuu soHuu = voucherSoHuuRepository.findFirstByMaKhachHangIdAndMaGiamGiaId(khachHangId, voucher.getId())
                .orElseGet(() -> VoucherSoHuu.builder()
                        .maKhachHangId(khachHangId)
                        .maGiamGiaId(voucher.getId())
                        .build());
        soHuu.setMaGiamGia(voucher);
        soHuu.setKhachHang(khachHang);
        soHuu.setDaSuDung(false);
        soHuu.setNgayNhan(now);
        soHuu.setNgaySuDung(null);

        VoucherSoHuu saved;
        try {
            saved = voucherSoHuuRepository.saveAndFlush(soHuu);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // Bấm 2 lần / 2 tab cùng lúc: yêu cầu kia đã lưu trước
            log.info("Thu thập trùng voucher ID={} của khách ID={} (đã có trong ví)", voucher.getId(), khachHangId);
            throw new IllegalArgumentException("Bạn đã thu thập mã [" + voucher.getMaCode() + "] rồi! Mã đang nằm trong Ví Voucher.");
        }
        log.info("Khách hàng ID={} thu thập thành công voucher ID={} [Code={}] vào ví", khachHangId, voucher.getId(), voucher.getMaCode());
        return saved;
    }

    /**
     * Khách hàng thu thập Voucher theo mã code chữ (VD: gõ tay "COOL20").
     */
    @Transactional
    public VoucherSoHuu luuVoucherVaoViTheoMaCode(Long khachHangId, String maCode) {
        if (maCode == null || maCode.trim().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập mã giảm giá cần lưu!");
        }
        MaGiamGia voucher = maGiamGiaRepository.findByMaCodeIgnoreCase(maCode.trim())
                .orElseThrow(() -> new IllegalArgumentException("Mã giảm giá '" + maCode.trim().toUpperCase() + "' không tồn tại trên hệ thống!"));
        return luuVoucherVaoVi(khachHangId, voucher.getId());
    }

    // =========================================================================
    // TIÊU CHÍ 2: API VALIDATE CHECK MÃ CÒN LƯỢT / HỢP LỆ ĐƠN HÀNG (US27)
    // =========================================================================

    /**
     * Kiểm tra tính hợp lệ toàn diện của mã giảm giá với đơn hàng hiện tại.
     * Trả về thông báo lỗi chi tiết, rõ ràng cho mọi kịch bản.
     */
    @Transactional(readOnly = true)
    public ValidateVoucherResultDto kiemTraVaApDungVoucher(String maCode, BigDecimal tongTienHang, Long khachHangId) {
        // Chuẩn hóa dữ liệu đầu vào
        if (maCode == null || maCode.trim().isBlank()) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .thongBao("Vui lòng nhập mã giảm giá!")
                    .tienGiam(BigDecimal.ZERO)
                    .build();
        }

        String code = maCode.trim().toUpperCase();
        if (tongTienHang == null || tongTienHang.compareTo(BigDecimal.ZERO) < 0) {
            tongTienHang = BigDecimal.ZERO;
        }

        // 1. Kiểm tra tồn tại trong DB
        Optional<MaGiamGia> opt = maGiamGiaRepository.findByMaCodeIgnoreCase(code);
        if (opt.isEmpty()) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Mã giảm giá '" + code + "' không tồn tại trên hệ thống. Vui lòng kiểm tra lại!")
                    .build();
        }

        MaGiamGia voucher = opt.get();
        LocalDateTime now = LocalDateTime.now();

        // 2. Kiểm tra kích hoạt
        if (!Boolean.TRUE.equals(voucher.getKichHoat())) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Mã giảm giá '" + voucher.getMaCode() + "' đang tạm ngưng áp dụng.")
                    .build();
        }

        // 3. Kiểm tra thời điểm bắt đầu
        if (voucher.getNgayBatDau() != null && now.isBefore(voucher.getNgayBatDau())) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Mã giảm giá '" + voucher.getMaCode() + "' chưa có hiệu lực. Chương trình bắt đầu từ: " +
                            voucher.getNgayBatDau().format(DATE_TIME_FORMATTER) + ".")
                    .build();
        }

        // 4. Kiểm tra thời điểm hết hạn
        if (voucher.getNgayKetThuc() != null && now.isAfter(voucher.getNgayKetThuc())) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Mã giảm giá '" + voucher.getMaCode() + "' đã hết hạn sử dụng vào lúc: " +
                            voucher.getNgayKetThuc().format(DATE_TIME_FORMATTER) + ".")
                    .build();
        }

        // 5. Kiểm tra tổng lượt dùng toàn hệ thống
        if (voucher.getTongSoLuong() != null && voucher.getSoLuongDaDung() != null
                && voucher.getSoLuongDaDung() >= voucher.getTongSoLuong()) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Rất tiếc! Mã giảm giá '" + voucher.getMaCode() + "' đã hết lượt sử dụng trên hệ thống.")
                    .build();
        }

        // 6. Kiểm tra giới hạn ngân sách
        if (voucher.getNganSach() != null && voucher.getNganSachDaDung() != null
                && voucher.getNganSachDaDung().compareTo(voucher.getNganSach()) >= 0) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Rất tiếc! Chương trình ưu đãi '" + voucher.getMaCode() + "' đã đạt giới hạn ngân sách tối đa.")
                    .build();
        }

        // 7. Kiểm tra giới hạn sử dụng của từng khách hàng
        if (khachHangId == null) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao(THONG_BAO_CAN_TAI_KHOAN_VOUCHER)
                    .build();
        }
        int maxPerUser = voucher.getGioiHanMoiUser() != null ? voucher.getGioiHanMoiUser() : 1;
        long soDonDaDung = donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHangId, voucher.getId());
        if (soDonDaDung >= maxPerUser) {
            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao("Bạn đã sử dụng hết số lượt cho phép của mã '" + voucher.getMaCode() +
                            "' (Tối đa " + maxPerUser + " lượt/khách hàng).")
                    .build();
        }

        // 8. Kiểm tra giá trị đơn hàng tối thiểu (Minimum Order Value)
        BigDecimal donToiThieu = (voucher.getGiaTriDonToiThieu() != null) ? voucher.getGiaTriDonToiThieu() : BigDecimal.ZERO;
        if (tongTienHang.compareTo(donToiThieu) < 0) {
            BigDecimal conThieu = donToiThieu.subtract(tongTienHang);
            String thongBaoLoi = String.format(java.util.Locale.forLanguageTag("vi-VN"), "Đơn hàng chưa đạt giá trị tối thiểu %,d đ (Hiện tại: %,d đ, bạn cần mua thêm %,d đ để áp dụng mã này)!",
                    donToiThieu.longValue(), tongTienHang.longValue(), conThieu.longValue());

            return ValidateVoucherResultDto.builder()
                    .hopLe(false)
                    .maCode(code)
                    .voucherId(voucher.getId())
                    .tenVoucher(voucher.getTenVoucher())
                    .loaiGiamGia(voucher.getLoaiGiamGia())
                    .giaTriGiam(voucher.getGiaTriGiam())
                    .giamToiDa(voucher.getGiamToiDa())
                    .giaTriDonToiThieu(donToiThieu)
                    .soTienConThieu(conThieu)
                    .tienGiam(BigDecimal.ZERO)
                    .thongBao(thongBaoLoi)
                    .build();
        }

        // 9. Tính toán số tiền chiết khấu thực tế
        BigDecimal tienGiam = BigDecimal.ZERO;
        if ("PERCENT".equalsIgnoreCase(voucher.getLoaiGiamGia())) {
            // Làm tròn về bội số 1.000đ ngay tại nguồn, TRƯỚC khi chặn trần giảm tối đa / tiền hàng / ngân sách
            tienGiam = vn.fpoly.simplain.util.LamTronTien.lamTronNghin(
                    tongTienHang.multiply(voucher.getGiaTriGiam()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));

            // Giới hạn trần giảm tối đa (nếu có)
            if (voucher.getGiamToiDa() != null && voucher.getGiamToiDa().compareTo(BigDecimal.ZERO) > 0) {
                if (tienGiam.compareTo(voucher.getGiamToiDa()) > 0) {
                    tienGiam = voucher.getGiamToiDa();
                }
            }
        } else if ("FIXED_AMOUNT".equalsIgnoreCase(voucher.getLoaiGiamGia())) {
            tienGiam = voucher.getGiaTriGiam();
        }

        // Không cho phép số tiền giảm vượt quá tổng tiền hàng
        if (tienGiam.compareTo(tongTienHang) > 0) {
            tienGiam = tongTienHang;
        }

        // 10. Kiểm tra lại giới hạn ngân sách SAU KHI tính tiền giảm (chặn trường hợp nganSachDaDung + tienGiam > nganSach)
        if (voucher.getNganSach() != null) {
            BigDecimal nganSachDaDung = voucher.getNganSachDaDung() != null ? voucher.getNganSachDaDung() : BigDecimal.ZERO;
            BigDecimal nganSachConLai = voucher.getNganSach().subtract(nganSachDaDung);
            if (nganSachConLai.compareTo(BigDecimal.ZERO) <= 0 || tienGiam.compareTo(nganSachConLai) > 0) {
                return ValidateVoucherResultDto.builder()
                        .hopLe(false)
                        .maCode(code)
                        .voucherId(voucher.getId())
                        .tenVoucher(voucher.getTenVoucher())
                        .tienGiam(BigDecimal.ZERO)
                        .thongBao(String.format(
                                "Rất tiếc! Ngân sách còn lại của chương trình '%s' (%,d đ) không đủ để áp dụng mức giảm %,d đ cho đơn hàng này.",
                                voucher.getMaCode(), nganSachConLai.max(BigDecimal.ZERO).longValue(), tienGiam.longValue()))
                        .build();
            }
        }

        // Mã freeship không trừ vào tiền hàng: tiền giảm thật được tính lại theo phí ship ở kiemTraVoucherOnline / kiemTraVoucherTaiQuay
        boolean laMaVanChuyen = laVoucherVanChuyen(voucher.getMaCode(), voucher.getTenVoucher());
        BigDecimal tongThanhToanSauGiam = laMaVanChuyen ? tongTienHang : tongTienHang.subtract(tienGiam).max(BigDecimal.ZERO);
        String thongBaoThanhCong = laMaVanChuyen
                ? String.format(java.util.Locale.forLanguageTag("vi-VN"), "Mã '%s' giảm tối đa %,d đ phí vận chuyển (không trừ vào tiền hàng).",
                        voucher.getMaCode(), tienGiam.longValue())
                : String.format(java.util.Locale.forLanguageTag("vi-VN"), "Áp dụng thành công mã giảm giá '%s'! Bạn được giảm %,d đ.",
                        voucher.getMaCode(), tienGiam.longValue());

        return ValidateVoucherResultDto.builder()
                .hopLe(true)
                .maCode(voucher.getMaCode())
                .voucherId(voucher.getId())
                .tenVoucher(voucher.getTenVoucher())
                .loaiGiamGia(voucher.getLoaiGiamGia())
                .giaTriGiam(voucher.getGiaTriGiam())
                .giamToiDa(voucher.getGiamToiDa())
                .giaTriDonToiThieu(donToiThieu)
                .soTienConThieu(BigDecimal.ZERO)
                .tienGiam(tienGiam)
                .tongThanhToanMoi(tongThanhToanSauGiam)
                .thongBao(thongBaoThanhCong)
                .voucherVanChuyen(laMaVanChuyen)
                .build();
    }

    // =========================================================================
    // TIỆN ÍCH LẤY DỮ LIỆU HIỂN THỊ VÍ VOUCHER & SÀN (US27)
    // =========================================================================

    /**
     * Lấy danh sách Voucher trong Ví của khách hàng kèm phân loại Tab.
     */
    @Transactional(readOnly = true)
    public List<VoucherKhachHangDto> layDanhSachViVoucher(Long khachHangId, String tab) {
        if (khachHangId == null) {
            return Collections.emptyList();
        }

        List<VoucherSoHuu> danhSachGoc = voucherSoHuuRepository.layDanhSachVoucherCuaKhachHang(khachHangId);
        List<VoucherKhachHangDto> ketQua = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (VoucherSoHuu vsh : danhSachGoc) {
            MaGiamGia m = vsh.getMaGiamGia();
            if (m == null) continue;

            // Đồng bộ với bước kiểm tra lúc thanh toán: đã dùng hết số lượt/khách (đếm theo đơn hàng) cũng coi là đã dùng
            int maxPerUser = m.getGioiHanMoiUser() != null ? m.getGioiHanMoiUser() : 1;
            boolean daDung = Boolean.TRUE.equals(vsh.getDaSuDung())
                    || donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHangId, m.getId()) >= maxPerUser;
            boolean tamNgung = !Boolean.TRUE.equals(m.getKichHoat());
            boolean hetHan = (m.getNgayKetThuc() != null && now.isAfter(m.getNgayKetThuc()))
                    || m.isHetLuot() || m.isHetNganSach();
            boolean chuaBatDau = m.getNgayBatDau() != null && now.isBefore(m.getNgayBatDau());
            boolean khaDung = !daDung && !tamNgung && !hetHan && !chuaBatDau;

            String trangThaiHienThi;
            String trangThaiLabel;
            String trangThaiBadgeClass;

            if (daDung) {
                trangThaiHienThi = "DA_SU_DUNG";
                trangThaiLabel = "Đã sử dụng";
                trangThaiBadgeClass = "bg-slate-100 text-slate-600 border border-slate-200";
            } else if (tamNgung) {
                trangThaiHienThi = "TAM_NGUNG";
                trangThaiLabel = "Tạm ngưng";
                trangThaiBadgeClass = "bg-neutral-100 text-neutral-600 border border-neutral-300";
            } else if (hetHan) {
                trangThaiHienThi = "HET_HAN";
                trangThaiLabel = "Hết hạn";
                trangThaiBadgeClass = "bg-rose-50 text-rose-600 border border-rose-200";
            } else if (chuaBatDau) {
                trangThaiHienThi = "CHUA_BAT_DAU";
                trangThaiLabel = "Chưa diễn ra";
                trangThaiBadgeClass = "bg-amber-50 text-amber-700 border border-amber-200";
            } else {
                trangThaiHienThi = "KHA_DUNG";
                trangThaiLabel = "Khả dụng";
                trangThaiBadgeClass = "bg-emerald-50 text-emerald-700 border border-emerald-200";
            }

            // Lọc theo Tab yêu cầu
            if ("KHA_DUNG".equalsIgnoreCase(tab) && !khaDung) continue;
            if ("DA_DUNG".equalsIgnoreCase(tab) && !daDung) continue;
            if ("HET_HAN".equalsIgnoreCase(tab) && (!(hetHan || tamNgung) || daDung)) continue;

            ketQua.add(VoucherKhachHangDto.builder()
                    .id(vsh.getId())
                    .voucherId(m.getId())
                    .maCode(m.getMaCode())
                    .tenVoucher(m.getTenVoucher())
                    .loaiGiamGia(m.getLoaiGiamGia())
                    .giaTriGiam(m.getGiaTriGiam())
                    .giamToiDa(m.getGiamToiDa())
                    .giaTriDonToiThieu(m.getGiaTriDonToiThieu())
                    .tongSoLuong(m.getTongSoLuong())
                    .soLuongDaDung(m.getSoLuongDaDung())
                    .gioiHanMoiUser(m.getGioiHanMoiUser())
                    .ngayBatDau(m.getNgayBatDau())
                    .ngayKetThuc(m.getNgayKetThuc())
                    .moTa(m.getMoTa())
                    .daThuThap(true)
                    .daSuDung(daDung)
                    .ngayNhan(vsh.getNgayNhan())
                    .ngaySuDung(vsh.getNgaySuDung())
                    .khaDung(khaDung)
                    .trangThaiHienThi(trangThaiHienThi)
                    .trangThaiLabel(trangThaiLabel)
                    .trangThaiBadgeClass(trangThaiBadgeClass)
                    .dieuKienApDung(taoMoTaDieuKien(m))
                    .hanSuDungFormatted(m.getNgayKetThuc() != null ? m.getNgayKetThuc().format(DATE_TIME_FORMATTER) : "Không giới hạn")
                    .build());
        }

        return ketQua;
    }

    /**
     * Lấy danh sách Voucher khả dụng trên sàn để Khách hàng xem và bấm "Thu thập".
     */
    @Transactional(readOnly = true)
    public List<VoucherKhachHangDto> layDanhSachVoucherSanCoChoKhachHang(Long khachHangId) {
        LocalDateTime now = LocalDateTime.now();
        List<MaGiamGia> danhSachVoucher = maGiamGiaRepository.layDanhSachVoucherKhaDungChoKhachHang(now);
        List<VoucherKhachHangDto> ketQua = new ArrayList<>();

        // Trạng thái theo ví của khách: đang có trong ví (chưa dùng) / đã dùng hết lượt của riêng khách
        Set<Long> setVoucherDaLuu = new HashSet<>();
        Set<Long> setVoucherDaDung = new HashSet<>();
        if (khachHangId != null) {
            for (VoucherSoHuu v : voucherSoHuuRepository.layDanhSachVoucherCuaKhachHang(khachHangId)) {
                if (Boolean.TRUE.equals(v.getDaSuDung())) setVoucherDaDung.add(v.getMaGiamGiaId());
                else setVoucherDaLuu.add(v.getMaGiamGiaId());
            }
        }

        for (MaGiamGia m : danhSachVoucher) {
            boolean chuaBatDau = m.getNgayBatDau() != null && now.isBefore(m.getNgayBatDau());
            boolean hetLuotSan = m.isHetLuot() || m.isHetNganSach();
            if (chuaBatDau || hetLuotSan) {
                continue;
            }
            boolean daLuu = setVoucherDaLuu.contains(m.getId());
            // Đã dùng hết lượt cho phép của riêng khách hàng (kể cả nhập mã trực tiếp không qua ví) thì không hiển thị nữa
            boolean daDungHetLuot = false;
            if (!daLuu && khachHangId != null) {
                int gioiHan = m.getGioiHanMoiUser() != null ? m.getGioiHanMoiUser() : 1;
                daDungHetLuot = donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHangId, m.getId()) >= gioiHan;
            }
            if (daDungHetLuot) {
                continue;
            }

            String badgeClass = daLuu
                    ? "bg-blue-50 text-blue-700 border border-blue-200"
                    : "bg-emerald-50 text-emerald-700 border border-emerald-200";

            String label = daLuu ? "Đã lưu trong ví" : "Sẵn sàng thu thập";

            ketQua.add(VoucherKhachHangDto.builder()
                    .id(m.getId())
                    .voucherId(m.getId())
                    .maCode(m.getMaCode())
                    .tenVoucher(m.getTenVoucher())
                    .loaiGiamGia(m.getLoaiGiamGia())
                    .giaTriGiam(m.getGiaTriGiam())
                    .giamToiDa(m.getGiamToiDa())
                    .giaTriDonToiThieu(m.getGiaTriDonToiThieu())
                    .tongSoLuong(m.getTongSoLuong())
                    .soLuongDaDung(m.getSoLuongDaDung())
                    .gioiHanMoiUser(m.getGioiHanMoiUser())
                    .ngayBatDau(m.getNgayBatDau())
                    .ngayKetThuc(m.getNgayKetThuc())
                    .moTa(m.getMoTa())
                    .daThuThap(daLuu)
                    .daSuDung(false)
                    .khaDung(true)
                    .trangThaiHienThi(daLuu ? "DA_THU_THAP" : "SAN_CO")
                    .trangThaiLabel(label)
                    .trangThaiBadgeClass(badgeClass)
                    .dieuKienApDung(taoMoTaDieuKien(m))
                    .hanSuDungFormatted(m.getNgayKetThuc() != null ? m.getNgayKetThuc().format(DATE_TIME_FORMATTER) : "Không giới hạn")
                    .build());
        }

        return ketQua;
    }

    /**
     * Ghi nhận sử dụng voucher sau khi Đặt hàng thành công:
     * - Tăng số lượng đã dùng của chương trình mã giảm giá.
     * - Cộng dồn ngân sách đã giải ngân.
     * - Cập nhật trạng thái da_su_dung = true trong ví voucher_so_huu của khách hàng.
     */
    @Transactional
    public void ghiNhanSuDungVoucher(Long voucherId, Long khachHangId, BigDecimal tienGiam) {
        if (voucherId == null) return;
        if (khachHangId == null) {
            throw new IllegalStateException(THONG_BAO_CAN_TAI_KHOAN_VOUCHER);
        }

        // Khóa dòng khách hàng tới hết transaction để 2 tab của cùng khách dùng 1 mã phải xếp hàng
        if (entityManager != null) {
            entityManager.flush();
            entityManager.createNativeQuery("SELECT id FROM khach_hang WITH (UPDLOCK, ROWLOCK) WHERE id = ?1")
                    .setParameter(1, khachHangId)
                    .getResultList();
        }

        BigDecimal soTienGiamAnToan = (tienGiam != null && tienGiam.compareTo(BigDecimal.ZERO) > 0)
                ? tienGiam
                : BigDecimal.ZERO;

        int updated = maGiamGiaRepository.tangLuotDungVaNganSachAtomic(voucherId, soTienGiamAnToan);
        if (updated == 0) {
            throw new IllegalStateException("Mã giảm giá đã hết lượt sử dụng, tạm khóa hoặc vượt quá ngân sách tối đa!");
        }
        log.info("Cập nhật nguyên tử lượt dùng voucher ID={}: +1 lượt, +{} ngân sách", voucherId, soTienGiamAnToan);

        if (khachHangId != null) {
            voucherSoHuuRepository.findFirstByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungFalseOrderByNgayNhanAsc(khachHangId, voucherId)
                    .ifPresent(vsh -> {
                        int marked = voucherSoHuuRepository.danhDauDaSuDungAtomic(vsh.getId(), LocalDateTime.now());
                        if (marked == 0) {
                            throw new IllegalStateException("Mã giảm giá trong ví của bạn đã được sử dụng!");
                        }
                        log.info("Đánh dấu nguyên tử voucher_so_huu ID={} của khách hàng ID={} sang ĐÃ SỬ DỤNG", vsh.getId(), khachHangId);
                    });

            if (donHangRepository != null) {
                MaGiamGia voucher = maGiamGiaRepository.findById(voucherId).orElse(null);
                if (voucher != null && voucher.getGioiHanMoiUser() != null && voucher.getGioiHanMoiUser() > 0) {
                    long soDonDaDung = donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHangId, voucherId);
                    if (soDonDaDung > voucher.getGioiHanMoiUser()) {
                        throw new IllegalStateException("Bạn đã sử dụng hết số lượt áp dụng của mã giảm giá [" + voucher.getMaCode() + "]!");
                    }
                }
            }
        }
    }

    /**
     * Trả lại lượt dùng voucher khi đơn bị hủy hoặc giao thất bại (US5.02 / US5.03 - Tiêu chí 3).
     * Làm ngược đúng những gì {@link #ghiNhanSuDungVoucher} đã làm lúc đặt hàng:
     * - Giảm số lượng đã dùng của chương trình (không để âm).
     * - Trừ ngân sách đã giải ngân (không để âm).
     * - Đưa voucher trong ví khách về trạng thái chưa sử dụng.
     */
    @Transactional
    public void hoanLuotSuDungVoucherKhiHuyDon(Long voucherId, Long khachHangId, BigDecimal tienGiam) {
        hoanLuotSuDungVoucher(voucherId, khachHangId, tienGiam);
    }

    /**
     * Trả lại lượt dùng voucher khi đơn bị hủy, giao thất bại hoặc trả hàng (US5.02 / US5.03 - Tiêu chí 3).
     */
    @Transactional
    public void hoanLuotSuDungVoucher(Long voucherId, Long khachHangId, BigDecimal tienGiam) {
        if (voucherId == null) return;

        maGiamGiaRepository.findById(voucherId).ifPresent(voucher -> {
            int slHienTai = (voucher.getSoLuongDaDung() != null) ? voucher.getSoLuongDaDung() : 0;
            voucher.setSoLuongDaDung(Math.max(0, slHienTai - 1));

            if (tienGiam != null && tienGiam.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal nsHienTai = (voucher.getNganSachDaDung() != null) ? voucher.getNganSachDaDung() : BigDecimal.ZERO;
                voucher.setNganSachDaDung(nsHienTai.subtract(tienGiam).max(BigDecimal.ZERO));
            }
            maGiamGiaRepository.saveAndFlush(voucher);
            log.info("Hoàn lượt dùng voucher [{}] do hủy/hoàn đơn: Lượt dùng còn={}, Ngân sách đã dùng={}",
                    voucher.getMaCode(), voucher.getSoLuongDaDung(), voucher.getNganSachDaDung());
        });

        if (khachHangId != null) {
            voucherSoHuuRepository.findFirstByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungTrueOrderByNgaySuDungDesc(khachHangId, voucherId)
                    .ifPresent(vsh -> {
                        vsh.setDaSuDung(false);
                        vsh.setNgaySuDung(null);
                        voucherSoHuuRepository.saveAndFlush(vsh);
                        log.info("Đã hoàn voucher_so_huu ID={} về trạng thái CHƯA SỬ DỤNG cho khách #{}", vsh.getId(), khachHangId);
                    });
        }
    }

    /**
     * Lấy danh sách voucher trong ví của khách đang khả dụng VÀ đủ điều kiện áp dụng cho đơn hàng hiện tại.
     */
    @Transactional(readOnly = true)
    public List<VoucherKhachHangDto> layDanhSachViVoucherKhaDungChoDonHang(
            Long khachHangId, BigDecimal tongTienHang, boolean daCoDiaChi, BigDecimal phiVanChuyen) {
        List<VoucherKhachHangDto> khaDung = layDanhSachViVoucher(khachHangId, "KHA_DUNG");
        if (tongTienHang == null) {
            return khaDung;
        }
        return khaDung.stream()
                .filter(dto -> kiemTraVoucherOnline(dto.getMaCode(), tongTienHang, khachHangId, daCoDiaChi, phiVanChuyen).isHopLe())
                .toList();
    }

    /**
     * Đếm tổng số voucher khả dụng trong ví của khách hàng.
     */
    @Transactional(readOnly = true)
    public long demSoVoucherKhaDung(Long khachHangId) {
        if (khachHangId == null) return 0;
        return layDanhSachViVoucher(khachHangId, "KHA_DUNG").size();
    }

    private String taoMoTaDieuKien(MaGiamGia m) {
        return moTaDieuKien(m);
    }

    /** Mô tả điều kiện sinh tự động từ số liệu thật của voucher (luôn khớp với số tiền giảm thực tế). */
    public static String moTaDieuKien(MaGiamGia m) {
        boolean laFreeship = laVoucherVanChuyen(m);
        StringBuilder sb = new StringBuilder();
        if ("PERCENT".equalsIgnoreCase(m.getLoaiGiamGia())) {
            sb.append("Giảm ").append(m.getGiaTriGiam().stripTrailingZeros().toPlainString()).append("%");
            if (laFreeship) {
                sb.append(" phí vận chuyển");
            }
            if (m.getGiamToiDa() != null && m.getGiamToiDa().compareTo(BigDecimal.ZERO) > 0) {
                sb.append(String.format(java.util.Locale.forLanguageTag("vi-VN"), " (tối đa %,d đ)", m.getGiamToiDa().longValue()));
            }
        } else {
            if (laFreeship) {
                sb.append(String.format(java.util.Locale.forLanguageTag("vi-VN"), "Giảm %,d đ phí vận chuyển", m.getGiaTriGiam().longValue()));
            } else {
                sb.append(String.format(java.util.Locale.forLanguageTag("vi-VN"), "Giảm trực tiếp %,d đ", m.getGiaTriGiam().longValue()));
            }
        }

        if (m.getGiaTriDonToiThieu() != null && m.getGiaTriDonToiThieu().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format(java.util.Locale.forLanguageTag("vi-VN"), " cho đơn từ %,d đ", m.getGiaTriDonToiThieu().longValue()));
        } else {
            sb.append(" cho mọi đơn hàng");
        }
        return sb.toString();
    }

    /** Voucher có ID này là mã giảm phí vận chuyển (giảm vào phí ship, không vào tiền hàng)? */
    public boolean laVoucherVanChuyenTheoId(Long voucherId) {
        if (voucherId == null) return false;
        return maGiamGiaRepository.findById(voucherId).map(VoucherKhachHangService::laVoucherVanChuyen).orElse(false);
    }

    /** Nhận biết mã giảm phí vận chuyển của một voucher (theo mã/tên, không có cột riêng trong CSDL). */
    public static boolean laVoucherVanChuyen(MaGiamGia voucher) {
        if (voucher == null) return false;
        return laVoucherVanChuyen(voucher.getMaCode(), voucher.getTenVoucher());
    }

    /**
     * Bảng ma_giam_gia không có cột "loại áp dụng", nên mã giảm phí vận chuyển được nhận biết theo mã/tên
     * (vd. FREESHIP30K - "Miễn phí vận chuyển 30K").
     */
    public static boolean laVoucherVanChuyen(String maCode, String tenVoucher) {
        String ma = maCode == null ? "" : maCode.toUpperCase(java.util.Locale.ROOT);
        if (ma.contains("SHIP")) return true;
        String ten = tenVoucher == null ? "" : java.text.Normalizer.normalize(tenVoucher, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D').toLowerCase(java.util.Locale.ROOT);
        return ten.contains("van chuyen") || ten.contains("freeship") || ten.contains("free ship")
                || ten.contains("phi ship") || ten.contains("mien phi giao")
                || java.util.regex.Pattern.compile("(?<![a-z0-9])ship(?![a-z0-9])").matcher(ten).find();
    }

    /**
     * Kiểm tra voucher cho đơn bán tại quầy, có xét hình thức nhận hàng:
     * mã miễn phí vận chuyển chỉ dùng cho đơn Giao hàng có phí ship, và chỉ giảm tối đa bằng phí ship.
     */
    public ValidateVoucherResultDto kiemTraVoucherTaiQuay(String maCode, BigDecimal tongTienHang, Long khachHangId,
                                                          boolean laGiaoHang, BigDecimal phiVanChuyen) {
        ValidateVoucherResultDto kq = kiemTraVaApDungVoucher(maCode, tongTienHang, khachHangId);
        if (!kq.isHopLe() || !kq.isVoucherVanChuyen()) return kq;

        BigDecimal phi = phiVanChuyen != null ? phiVanChuyen.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        if (!laGiaoHang || phi.compareTo(BigDecimal.ZERO) <= 0) {
            kq.setHopLe(false);
            kq.setTienGiam(BigDecimal.ZERO);
            kq.setTongThanhToanMoi(null);
            kq.setThongBao(!laGiaoHang
                    ? "Mã miễn phí vận chuyển '" + kq.getMaCode() + "' chỉ áp dụng cho đơn giao hàng. Đơn nhận tại quầy không có phí vận chuyển."
                    : "Đơn giao hàng này chưa có phí vận chuyển (hãy chọn Tỉnh/Thành trước), nên chưa áp dụng được mã '" + kq.getMaCode() + "'.");
            return kq;
        }
        BigDecimal tienGiam = tinhTienGiamPhiVanChuyen(kq, phi);
        kq.setTienGiam(tienGiam);
        kq.setTongThanhToanMoi(null);
        kq.setThongBao(String.format(java.util.Locale.forLanguageTag("vi-VN"), "Áp dụng thành công mã '%s'! Giảm %,d đ phí vận chuyển.", kq.getMaCode(), tienGiam.longValue()));
        return kq;
    }

    public static final String THONG_BAO_CAN_DIA_CHI_FREESHIP = "Vui lòng chọn địa chỉ giao hàng trước khi dùng mã freeship";

    /**
     * Kiểm tra voucher cho đơn đặt online (trang thanh toán và bước tạo đơn), có xét phí vận chuyển.
     * - Mã thường: giữ nguyên cách tính trên tiền hàng.
     * - Mã freeship: chỉ trừ vào phí vận chuyển, không bao giờ trừ vào tiền hàng, và không vượt quá phí ship thực tế.
     *   Chưa chọn địa chỉ (chưa có phí ship) thì không áp dụng.
     */
    public ValidateVoucherResultDto kiemTraVoucherOnline(String maCode, BigDecimal tongTienHang, Long khachHangId,
                                                         boolean daCoDiaChi, BigDecimal phiVanChuyen) {
        ValidateVoucherResultDto kq = kiemTraVaApDungVoucher(maCode, tongTienHang, khachHangId);
        if (!kq.isHopLe() || !kq.isVoucherVanChuyen()) return kq;

        BigDecimal tienHang = tongTienHang != null ? tongTienHang.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        BigDecimal phi = phiVanChuyen != null ? phiVanChuyen.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        kq.setTongThanhToanMoi(null);
        if (!daCoDiaChi) {
            kq.setHopLe(false);
            kq.setTienGiam(BigDecimal.ZERO);
            kq.setThongBao(THONG_BAO_CAN_DIA_CHI_FREESHIP + " '" + kq.getMaCode() + "'.");
            return kq;
        }
        if (phi.compareTo(BigDecimal.ZERO) <= 0) {
            kq.setHopLe(false);
            kq.setTienGiam(BigDecimal.ZERO);
            kq.setThongBao("Đơn hàng này không có phí vận chuyển nên không cần dùng mã freeship '" + kq.getMaCode() + "'.");
            return kq;
        }

        BigDecimal tienGiam = tinhTienGiamPhiVanChuyen(kq, phi);
        kq.setTienGiam(tienGiam);
        kq.setTongThanhToanMoi(tienHang.add(phi).subtract(tienGiam).max(BigDecimal.ZERO));
        kq.setThongBao(String.format(java.util.Locale.forLanguageTag("vi-VN"),
                "Áp dụng thành công mã '%s'! Giảm %,d đ phí vận chuyển.", kq.getMaCode(), tienGiam.longValue()));
        return kq;
    }

    /** Tiền giảm của mã freeship tính trên phí ship: % thì lấy % phí ship (có trần), số tiền cố định thì lấy giá trị mã; luôn ≤ phí ship. */
    private static BigDecimal tinhTienGiamPhiVanChuyen(ValidateVoucherResultDto kq, BigDecimal phi) {
        BigDecimal giaTri = kq.getGiaTriGiam() != null ? kq.getGiaTriGiam() : BigDecimal.ZERO;
        BigDecimal tienGiam;
        if ("PERCENT".equalsIgnoreCase(kq.getLoaiGiamGia())) {
            // Làm tròn về bội số 1.000đ trước khi chặn trần giảm tối đa và phí ship
            tienGiam = vn.fpoly.simplain.util.LamTronTien.lamTronNghin(
                    phi.multiply(giaTri).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
            if (kq.getGiamToiDa() != null && kq.getGiamToiDa().compareTo(BigDecimal.ZERO) > 0) {
                tienGiam = tienGiam.min(kq.getGiamToiDa());
            }
        } else {
            tienGiam = giaTri;
        }
        return tienGiam.max(BigDecimal.ZERO).min(phi);
    }
}
