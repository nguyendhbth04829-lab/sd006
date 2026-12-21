package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.BaoCaoDoanhThuResponse;
import vn.fpoly.simplain.dto.ChiTietNgayDoanhThuDto;
import vn.fpoly.simplain.dto.TopSanPhamDoanhThuDto;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.repository.ChiTietDonHangRepository;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.YeuCauDoiTraRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service tính toán và tổng hợp dữ liệu Báo cáo Thống kê Doanh thu chuyên sâu cho SIMPLAIN CMS.
 * Cung cấp các chỉ số tài chính chuẩn xác, tỷ trọng theo kênh, biểu đồ doanh thu và Top sản phẩm bán chạy.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThongKeDoanhThuService {

    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final YeuCauDoiTraRepository yeuCauDoiTraRepository;

    private static final DateTimeFormatter FMT_NGAY_LABEL = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter FMT_NGAY_TABLE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Tạo báo cáo doanh thu theo kỳ thống kê, khoảng ngày và kênh bán hàng.
     */
    @Transactional(readOnly = true)
    public BaoCaoDoanhThuResponse taoBaoCaoDoanhThu(String kyThongKe, String tuNgayStr, String denNgayStr, String kenhBan) {
        LocalDate homNay = LocalDate.now();
        LocalDate tuNgay;
        LocalDate denNgay;

        String kyChuan = (kyThongKe != null && !kyThongKe.isBlank()) ? kyThongKe.trim().toUpperCase() : "30_NGAY";
        String kenhChuan = (kenhBan != null && !kenhBan.isBlank()) ? kenhBan.trim().toUpperCase() : "ALL";

        switch (kyChuan) {
            case "HOM_NAY":
                tuNgay = homNay;
                denNgay = homNay;
                break;
            case "HOM_QUA":
                tuNgay = homNay.minusDays(1);
                denNgay = homNay.minusDays(1);
                break;
            case "7_NGAY":
                tuNgay = homNay.minusDays(6);
                denNgay = homNay;
                break;
            case "THANG_NAY":
                tuNgay = homNay.withDayOfMonth(1);
                denNgay = homNay;
                break;
            case "THANG_TRUOC":
                LocalDate thangTruoc = homNay.minusMonths(1);
                tuNgay = thangTruoc.withDayOfMonth(1);
                denNgay = thangTruoc.withDayOfMonth(thangTruoc.lengthOfMonth());
                break;
            case "NAM_NAY":
                tuNgay = homNay.withDayOfYear(1);
                denNgay = homNay;
                break;
            case "TUY_CHON":
                try {
                    tuNgay = (tuNgayStr != null && !tuNgayStr.isBlank()) ? LocalDate.parse(tuNgayStr.trim()) : homNay.minusDays(29);
                    denNgay = (denNgayStr != null && !denNgayStr.isBlank()) ? LocalDate.parse(denNgayStr.trim()) : homNay;
                } catch (Exception ex) {
                    tuNgay = homNay.minusDays(29);
                    denNgay = homNay;
                }
                break;
            case "30_NGAY":
            default:
                kyChuan = "30_NGAY";
                tuNgay = homNay.minusDays(29);
                denNgay = homNay;
                break;
        }

        if (tuNgay.isAfter(denNgay)) {
            LocalDate temp = tuNgay;
            tuNgay = denNgay;
            denNgay = temp;
        }
        // Giới hạn tối đa 366 ngày (tránh vòng lặp hàng triệu ngày khi nhập 0001-01-01 → 9999-12-31)
        if (ChronoUnit.DAYS.between(tuNgay, denNgay) > 365) {
            tuNgay = denNgay.minusDays(365);
        }

        LocalDateTime batDau = tuNgay.atStartOfDay();
        // Không dùng LocalTime.MAX: SQL Server làm tròn 23:59:59.999999999 thành 00:00 ngày hôm sau
        LocalDateTime ketThuc = denNgay.atTime(23, 59, 59);

        // 1. Lấy tất cả đơn hàng trong khoảng thời gian
        List<DonHang> danhSachDonGoc = donHangRepository.findByNgayTaoBetweenOrderByNgayTaoAsc(batDau, ketThuc);

        // 2. Lọc theo kênh bán hàng nếu có yêu cầu
        List<DonHang> danhSachDon = danhSachDonGoc.stream().filter(dh -> {
            boolean isPos = "TAI_QUAY".equalsIgnoreCase(dh.getLoaiDonHang());
            if ("ONLINE".equals(kenhChuan)) return !isPos;
            if ("POS".equals(kenhChuan)) return isPos;
            return true;
        }).collect(Collectors.toList());

        // 3. Phân loại đơn hàng
        List<DonHang> donThanhCong = danhSachDon.stream().filter(dh ->
                dh.getTrangThaiDonHang() != null &&
                        ("HOAN_THANH".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()) ||
                         "DA_DOI_HANG".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()))
        ).collect(Collectors.toList());

        List<DonHang> donHuy = danhSachDon.stream().filter(dh ->
                dh.getTrangThaiDonHang() != null &&
                        "DA_HUY".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai())
        ).collect(Collectors.toList());

        // 4. Tính toán các chỉ số KPI (trừ phần tiền hoàn RMA thực tế khi DonHang.tongThanhToan được giữ nguyên gốc)
        Map<Long, BigDecimal> tienHoanRmaMap = layMapTienHoanRma(yeuCauDoiTraRepository, donThanhCong);
        BigDecimal tongDoanhThu = donThanhCong.stream()
                .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal doanhThuOnline = donThanhCong.stream()
                .filter(d -> !"TAI_QUAY".equalsIgnoreCase(d.getLoaiDonHang()))
                .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal doanhThuPos = donThanhCong.stream()
                .filter(d -> "TAI_QUAY".equalsIgnoreCase(d.getLoaiDonHang()))
                .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongTienHangChuaGiam = donThanhCong.stream()
                .map(d -> d.getTongTienHang() != null ? d.getTongTienHang() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongTienGiamVoucher = donThanhCong.stream()
                .map(d -> d.getTienGiamGia() != null ? d.getTienGiamGia() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongTienGiamDiem = donThanhCong.stream()
                .map(d -> d.getTienCoolcashDung() != null ? d.getTienCoolcashDung() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongPhiVanChuyen = donThanhCong.stream()
                .map(d -> d.getPhiVanChuyen() != null ? d.getPhiVanChuyen() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long tongDonHang = danhSachDon.size();
        long soDonHoanThanh = donThanhCong.size();
        long soDonHuy = donHuy.size();

        double tyLeHoanThanh = (tongDonHang > 0)
                ? BigDecimal.valueOf((soDonHoanThanh * 100.0) / tongDonHang).setScale(1, RoundingMode.HALF_UP).doubleValue()
                : 0.0;

        BigDecimal giaTriTrungBinhDon = (soDonHoanThanh > 0)
                ? tongDoanhThu.divide(BigDecimal.valueOf(soDonHoanThanh), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 5. Tính tỷ lệ tăng trưởng so với kỳ trước liền kề (đồng bộ theo kênh đang lọc)
        long soNgayTrongKy = ChronoUnit.DAYS.between(tuNgay, denNgay) + 1;
        LocalDate tuNgayTruoc = tuNgay.minusDays(soNgayTrongKy);
        LocalDate denNgayTruoc = tuNgay.minusDays(1);
        // Kỳ trước phải lọc CÙNG kênh bán và cùng tiêu chí "đơn thành công" như kỳ này
        List<DonHang> donThanhCongKyTruoc = donHangRepository
                .findByNgayTaoBetweenOrderByNgayTaoAsc(tuNgayTruoc.atStartOfDay(), denNgayTruoc.atTime(23, 59, 59))
                .stream()
                .filter(dh -> {
                    boolean isPos = "TAI_QUAY".equalsIgnoreCase(dh.getLoaiDonHang());
                    if ("ONLINE".equals(kenhChuan)) return !isPos;
                    if ("POS".equals(kenhChuan)) return isPos;
                    return true;
                })
                .filter(dh -> dh.getTrangThaiDonHang() != null &&
                        ("HOAN_THANH".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()) ||
                         "DA_DOI_HANG".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai())))
                .collect(Collectors.toList());
        Map<Long, BigDecimal> tienHoanRmaKyTruoc = layMapTienHoanRma(yeuCauDoiTraRepository, donThanhCongKyTruoc);
        BigDecimal doanhThuKyTruoc = donThanhCongKyTruoc.stream()
                .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaKyTruoc.getOrDefault(d.getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long soDonKyTruoc = donThanhCongKyTruoc.size();

        // Chỉ so sánh khi kỳ trước đủ dữ liệu: có doanh thu và ít nhất SO_DON_TOI_THIEU_SO_SANH đơn hoàn thành.
        // Kỳ trước chỉ 1-2 đơn thì % tăng trưởng vọt lên hàng trăm/nghìn % (vd +966,7%), không có ý nghĩa nên ẩn.
        double tyLeTangTruong = 0.0;
        boolean coSoSanh = false;
        String ghiChuSoSanh;
        if (doanhThuKyTruoc.compareTo(BigDecimal.ZERO) <= 0) {
            ghiChuSoSanh = "Kỳ trước không có dữ liệu";
        } else if (soDonKyTruoc < SO_DON_TOI_THIEU_SO_SANH) {
            ghiChuSoSanh = "Kỳ trước chỉ " + soDonKyTruoc + " đơn, chưa đủ so sánh";
        } else {
            tyLeTangTruong = tongDoanhThu.subtract(doanhThuKyTruoc).multiply(BigDecimal.valueOf(100))
                    .divide(doanhThuKyTruoc, 1, RoundingMode.HALF_UP).doubleValue();
            coSoSanh = true;
            ghiChuSoSanh = "so với " + tuNgayTruoc.format(FMT_NGAY_LABEL) + " – " + denNgayTruoc.format(FMT_NGAY_LABEL);
        }

        // 6. Phân tích chi tiết theo từng ngày (Dữ liệu Biểu đồ + Bảng kê)
        List<String> nhanThoiGian = new ArrayList<>();
        List<BigDecimal> duLieuDoanhThu = new ArrayList<>();
        List<Long> duLieuSoDon = new ArrayList<>();
        List<BigDecimal> duLieuDoanhThuOnline = new ArrayList<>();
        List<BigDecimal> duLieuDoanhThuPos = new ArrayList<>();
        List<ChiTietNgayDoanhThuDto> chiTietCacNgay = new ArrayList<>();

        Map<LocalDate, List<DonHang>> donTheoNgayMap = danhSachDon.stream()
                .collect(Collectors.groupingBy(d -> d.getNgayTao().toLocalDate()));

        for (LocalDate loop = tuNgay; !loop.isAfter(denNgay); loop = loop.plusDays(1)) {
            nhanThoiGian.add(loop.format(FMT_NGAY_LABEL));

            List<DonHang> donTrongNgay = donTheoNgayMap.getOrDefault(loop, Collections.emptyList());
            long countDon = donTrongNgay.size();

            List<DonHang> donTcNgay = donTrongNgay.stream().filter(dh ->
                    dh.getTrangThaiDonHang() != null &&
                            ("HOAN_THANH".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()) ||
                             "DA_DOI_HANG".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai()))
            ).collect(Collectors.toList());

            long countTc = donTcNgay.size();
            long countHuy = donTrongNgay.stream().filter(dh ->
                    dh.getTrangThaiDonHang() != null &&
                            "DA_HUY".equalsIgnoreCase(dh.getTrangThaiDonHang().getMaTrangThai())
            ).count();

            BigDecimal revOnline = donTcNgay.stream()
                    .filter(d -> !"TAI_QUAY".equalsIgnoreCase(d.getLoaiDonHang()))
                    .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal revPos = donTcNgay.stream()
                    .filter(d -> "TAI_QUAY".equalsIgnoreCase(d.getLoaiDonHang()))
                    .map(d -> tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal revTotal = revOnline.add(revPos);

            BigDecimal discountNgay = donTcNgay.stream()
                    .map(d -> {
                        BigDecimal v = d.getTienGiamGia() != null ? d.getTienGiamGia() : BigDecimal.ZERO;
                        BigDecimal p = d.getTienCoolcashDung() != null ? d.getTienCoolcashDung() : BigDecimal.ZERO;
                        return v.add(p);
                    })
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            duLieuDoanhThu.add(revTotal);
            duLieuSoDon.add(countDon);
            duLieuDoanhThuOnline.add(revOnline);
            duLieuDoanhThuPos.add(revPos);

            chiTietCacNgay.add(ChiTietNgayDoanhThuDto.builder()
                    .ngay(loop.format(FMT_NGAY_TABLE))
                    .soDon(countDon)
                    .soDonHoanThanh(countTc)
                    .soDonHuy(countHuy)
                    .doanhThuOnline(revOnline)
                    .doanhThuPos(revPos)
                    .tongDoanhThu(revTotal)
                    .tienGiamGia(discountNgay)
                    .build());
        }

        // Đảo ngược danh sách bảng kê để ngày mới nhất nằm trên cùng
        Collections.reverse(chiTietCacNgay);
        long soNgayCoDon = chiTietCacNgay.stream().filter(r -> r.getSoDon() > 0).count();
        BigDecimal doanhThuNgayCaoNhat = chiTietCacNgay.stream()
                .map(r -> r.getTongDoanhThu() != null ? r.getTongDoanhThu() : BigDecimal.ZERO)
                .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);

        // 7. Thống kê tỷ trọng theo phương thức thanh toán (đồng bộ theo kênh đang lọc)
        List<String> nhanPhuongThuc = new ArrayList<>();
        List<BigDecimal> duLieuPhuongThuc = new ArrayList<>();
        // Tính từ chính danh sách đơn thành công đã lọc theo kênh (trước đây query riêng quên lọc kênh)
        Map<String, BigDecimal> doanhThuTheoPt = new java.util.LinkedHashMap<>();
        for (DonHang d : donThanhCong) {
            String tenPt = tenNganPhuongThuc(d.getPhuongThucThanhToan());
            doanhThuTheoPt.merge(tenPt, tinhDoanhThuThucNhan(d, tienHoanRmaMap.getOrDefault(d.getId(), BigDecimal.ZERO)), BigDecimal::add);
        }
        doanhThuTheoPt.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .forEach(e -> {
                    nhanPhuongThuc.add(e.getKey());
                    duLieuPhuongThuc.add(e.getValue());
                });

        // 7b. Phân bổ số đơn theo trạng thái trong kỳ (cho biểu đồ tròn)
        List<String> nhanTrangThai = new ArrayList<>();
        List<Long> duLieuTrangThai = new ArrayList<>();
        List<String> mauTrangThai = new ArrayList<>();
        Map<String, Long> donTheoTrangThai = new java.util.LinkedHashMap<>();
        Map<String, String> mauTheoTrangThai = new HashMap<>();
        for (DonHang d : danhSachDon) {
            String ten = d.getTrangThaiDonHang() != null && d.getTrangThaiDonHang().getTenTrangThai() != null
                    ? d.getTrangThaiDonHang().getTenTrangThai() : "Khác";
            donTheoTrangThai.merge(ten, 1L, Long::sum);
            if (d.getTrangThaiDonHang() != null && d.getTrangThaiDonHang().getMaMauHex() != null) {
                mauTheoTrangThai.putIfAbsent(ten, d.getTrangThaiDonHang().getMaMauHex());
            }
        }
        donTheoTrangThai.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> {
                    nhanTrangThai.add(e.getKey());
                    duLieuTrangThai.add(e.getValue());
                    mauTrangThai.add(mauTheoTrangThai.getOrDefault(e.getKey(), ""));
                });

        // 8. Top 5 sản phẩm mang lại doanh thu cao nhất (đồng bộ theo kênh đang lọc, tỷ trọng không vượt quá 100%)
        List<TopSanPhamDoanhThuDto> topSanPham = new ArrayList<>();
        BigDecimal mauSoTyTrong = (tongTienHangChuaGiam.compareTo(BigDecimal.ZERO) > 0) ? tongTienHangChuaGiam : tongDoanhThu;
        try {
            List<Object[]> topData = chiTietDonHangRepository.findTopSanPhamTheoDoanhThu(batDau, ketThuc, kenhChuan, PageRequest.of(0, 5));
            for (Object[] row : topData) {
                if (row != null && row.length >= 3) {
                    String tenSp = (String) row[0];
                    Long sl = (Long) row[1];
                    BigDecimal dt = (BigDecimal) row[2];
                    double tyLe = (tongDoanhThu.compareTo(BigDecimal.ZERO) > 0 && dt != null)
                            ? Math.min(100.0, dt.multiply(BigDecimal.valueOf(100)).divide(tongDoanhThu, 1, RoundingMode.HALF_UP).doubleValue())
                            : 0.0;

                    topSanPham.add(TopSanPhamDoanhThuDto.builder()
                            .tenSanPham(tenSp)
                            .soLuongDaBan(sl)
                            .doanhThu(dt != null ? dt : BigDecimal.ZERO)
                            .tyLeDongGop(tyLe)
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Lỗi thống kê Top sản phẩm: {}", ex.getMessage());
        }

        return BaoCaoDoanhThuResponse.builder()
                .kyThongKe(kyChuan)
                .tuNgay(tuNgay)
                .denNgay(denNgay)
                .kenhBan(kenhChuan)
                .tongDoanhThu(tongDoanhThu)
                .tongDoanhThuTruocDo(doanhThuKyTruoc)
                .tyLeTangTruongDoanhThu(tyLeTangTruong)
                .coSoSanhKyTruoc(coSoSanh)
                .soDonHoanThanhKyTruoc(soDonKyTruoc)
                .ghiChuSoSanh(ghiChuSoSanh)
                .soNgayCoDon(soNgayCoDon)
                .doanhThuNgayCaoNhat(doanhThuNgayCaoNhat)
                .tongDonHang(tongDonHang)
                .soDonHoanThanh(soDonHoanThanh)
                .soDonHuy(soDonHuy)
                .tyLeHoanThanh(tyLeHoanThanh)
                .giaTriTrungBinhDon(giaTriTrungBinhDon)
                .doanhThuOnline(doanhThuOnline)
                .doanhThuPos(doanhThuPos)
                .tongTienHangChuaGiam(tongTienHangChuaGiam)
                .tongTienGiamVoucher(tongTienGiamVoucher)
                .tongTienGiamDiem(tongTienGiamDiem)
                .tongPhiVanChuyen(tongPhiVanChuyen)
                .nhanThoiGian(nhanThoiGian)
                .duLieuDoanhThu(duLieuDoanhThu)
                .duLieuSoDon(duLieuSoDon)
                .duLieuDoanhThuOnline(duLieuDoanhThuOnline)
                .duLieuDoanhThuPos(duLieuDoanhThuPos)
                .nhanPhuongThuc(nhanPhuongThuc)
                .duLieuPhuongThuc(duLieuPhuongThuc)
                .nhanTrangThai(nhanTrangThai)
                .duLieuTrangThai(duLieuTrangThai)
                .mauTrangThai(mauTrangThai)
                .topSanPham(topSanPham)
                .chiTietCacNgay(chiTietCacNgay)
                .build();
    }

    /** Kỳ trước cần ít nhất ngần này đơn hoàn thành mới hiện % tăng trưởng doanh thu. */
    public static final long SO_DON_TOI_THIEU_SO_SANH = 3;

    /**
     * Tên ngắn của phương thức thanh toán cho biểu đồ: COD, Tiền mặt, VNPay, MoMo, ZaloPay, ShopeePay, VietQR.
     * Hai phương thức chuyển khoản (CHUYEN_KHOAN, QR_PAY) cùng cổng VietQR được gộp làm một.
     */
    static String tenNganPhuongThuc(vn.fpoly.simplain.entity.PhuongThucThanhToan pt) {
        if (pt == null) return "Khác";
        String ma = pt.getMaPhuongThuc() != null ? pt.getMaPhuongThuc().trim().toUpperCase() : "";
        String cong = pt.getLoaiCong() != null ? pt.getLoaiCong().trim().toUpperCase() : "";
        if ("TIEN_MAT".equals(ma)) return "Tiền mặt";
        if ("COD".equals(ma)) return "COD";
        if ("VIETQR".equals(cong) || ma.contains("VIETQR") || "QR_PAY".equals(ma) || ma.startsWith("CHUYEN_KHOAN")) return "VietQR";
        if ("VNPAY".equals(cong) || ma.startsWith("VNPAY")) return "VNPay";
        if ("MOMO".equals(cong) || ma.startsWith("MOMO")) return "MoMo";
        if ("ZALOPAY".equals(cong) || ma.startsWith("ZALOPAY")) return "ZaloPay";
        if ("SHOPEEPAY".equals(cong) || ma.startsWith("SHOPEEPAY")) return "ShopeePay";
        return pt.getTenPhuongThuc() != null ? pt.getTenPhuongThuc() : "Khác";
    }

    /**
     * Tính doanh thu thực nhận của đơn hàng sau khi trừ khoản hoàn tiền RMA.
     * Vừa hỗ trợ đơn mới (giữ nguyên tongThanhToan gốc), vừa không trừ đúp với đơn cũ từng bị trừ sẵn tongThanhToan.
     */
    public static BigDecimal tinhDoanhThuThucNhan(DonHang d, BigDecimal daHoanRma) {
        if (d == null) return BigDecimal.ZERO;
        return tinhDoanhThuThucNhan(
                d.getTongThanhToan(),
                d.getTongTienHang(),
                d.getTienGiamGia(),
                d.getTienCoolcashDung(),
                d.getPhiVanChuyen(),
                daHoanRma
        );
    }

    public static BigDecimal tinhDoanhThuThucNhan(
            BigDecimal tongThanhToan, BigDecimal tongTienHang, BigDecimal tienGiamGia,
            BigDecimal tienCoolcashDung, BigDecimal phiVanChuyen, BigDecimal daHoanRma) {
        BigDecimal tt = tongThanhToan != null ? tongThanhToan : BigDecimal.ZERO;
        BigDecimal hoan = daHoanRma != null ? daHoanRma.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        if (hoan.compareTo(BigDecimal.ZERO) <= 0) {
            return tt;
        }
        if (tongTienHang != null && tongTienHang.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal giam = tienGiamGia != null ? tienGiamGia : BigDecimal.ZERO;
            BigDecimal diem = tienCoolcashDung != null ? tienCoolcashDung : BigDecimal.ZERO;
            BigDecimal ship = phiVanChuyen != null ? phiVanChuyen : BigDecimal.ZERO;
            BigDecimal tongGoc = tongTienHang.subtract(giam).subtract(diem).add(ship).max(BigDecimal.ZERO);
            BigDecimal thucNhanTheoGoc = tongGoc.subtract(hoan).max(BigDecimal.ZERO);
            return tt.min(thucNhanTheoGoc);
        }
        return tt.subtract(hoan).max(BigDecimal.ZERO);
    }

    /**
     * Tính tổng số tiền cần khấu trừ thêm khỏi SUM(d.tongThanhToan) cho các đơn có phát sinh hoàn RMA.
     */
    public static BigDecimal tinhTongKhauTruHoanRma(List<Object[]> rows) {
        if (rows == null || rows.isEmpty()) return BigDecimal.ZERO;
        BigDecimal tongKhauTru = BigDecimal.ZERO;
        for (Object[] row : rows) {
            if (row == null || row.length < 7) continue;
            BigDecimal tongThanhToan = (BigDecimal) row[1];
            BigDecimal tt = tongThanhToan != null ? tongThanhToan : BigDecimal.ZERO;
            BigDecimal thucNhan = tinhDoanhThuThucNhan(
                    tongThanhToan,
                    (BigDecimal) row[2],
                    (BigDecimal) row[3],
                    (BigDecimal) row[4],
                    (BigDecimal) row[5],
                    (BigDecimal) row[6]
            );
            tongKhauTru = tongKhauTru.add(tt.subtract(thucNhan).max(BigDecimal.ZERO));
        }
        return tongKhauTru;
    }

    /**
     * Nạp tổng tiền hoàn RMA theo từng đơn hàng (chia lô tối đa 500 ID để tương thích giới hạn tham số SQL Server).
     */
    public static Map<Long, BigDecimal> layMapTienHoanRma(YeuCauDoiTraRepository repo, Collection<DonHang> donHangs) {
        Map<Long, BigDecimal> map = new HashMap<>();
        if (repo == null || donHangs == null || donHangs.isEmpty()) return map;
        List<Long> ids = donHangs.stream()
                .map(DonHang::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        for (int i = 0; i < ids.size(); i += 500) {
            List<Long> batch = ids.subList(i, Math.min(i + 500, ids.size()));
            List<Object[]> rows = repo.tinhTongTienHoanTheoDanhSachDonHang(batch);
            if (rows == null) continue;
            for (Object[] row : rows) {
                if (row != null && row.length >= 2 && row[0] instanceof Long id && row[1] instanceof BigDecimal sum) {
                    map.put(id, sum);
                }
            }
        }
        return map;
    }
}
