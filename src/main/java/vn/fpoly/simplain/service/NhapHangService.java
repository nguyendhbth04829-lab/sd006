package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ Quản lý Nhập hàng từ Nhà Cung Cấp.
 * Hỗ trợ quét mã vạch Barcode sản phẩm từ các nhà cung cấp lớn chính hãng.
 * Tự động cập nhật số lượng tồn kho của biến thể khi hoàn tất phiếu nhập.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NhapHangService {

    private final NhaCungCapRepository nhaCungCapRepository;
    private final PhieuNhapHangRepository phieuNhapHangRepository;
    private final ChiTietPhieuNhapHangRepository chiTietPhieuNhapHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final SanPhamRepository sanPhamRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final vn.fpoly.simplain.repository.MauSacRepository mauSacRepository;
    private final vn.fpoly.simplain.repository.KichThuocRepository kichThuocRepository;
    private final NhanVienRepository nhanVienRepository;
    private final DanhMucRepository danhMucRepository;

    // =========================================================================
    // 1. QUẢN LÝ NHÀ CUNG CẤP HÀNG HÓA
    // =========================================================================

    @Transactional(readOnly = true)
    public List<NhaCungCap> layTatCaNhaCungCap() {
        return nhaCungCapRepository.findAll(Sort.by("id").descending());
    }

    @Transactional(readOnly = true)
    public List<NhaCungCap> layDanhSachNhaCungCapDangHoatDong() {
        return nhaCungCapRepository.findByKichHoatTrue(Sort.by("tenNhaCungCap").ascending());
    }

    @Transactional(readOnly = true)
    public Optional<NhaCungCap> layNhaCungCapTheoId(Long id) {
        return nhaCungCapRepository.findById(id);
    }

    /**
     * Chuyển đổi trạng thái Hợp tác <-> Ngưng hợp tác với Nhà cung cấp.
     */
    @Transactional
    public NhaCungCap doiTrangThaiNhaCungCap(Long id) {
        NhaCungCap ncc = nhaCungCapRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Nhà cung cấp có ID: " + id));
        boolean trangThaiMoi = !Boolean.TRUE.equals(ncc.getKichHoat());
        ncc.setKichHoat(trangThaiMoi);
        log.info("Đã chuyển đổi trạng thái nhà cung cấp ID {} [{}] sang: {}", id, ncc.getTenNhaCungCap(), trangThaiMoi ? "ĐANG HỢP TÁC" : "NGƯNG HỢP TÁC");
        return nhaCungCapRepository.save(ncc);
    }

    /**
     * Tìm kiếm và lọc nhà cung cấp theo từ khóa và trạng thái hợp tác.
     */
    @Transactional(readOnly = true)
    public List<NhaCungCap> timKiemNhaCungCap(String tuKhoa, String trangThai) {
        List<NhaCungCap> list;
        if ("DANG_HOP_TAC".equalsIgnoreCase(trangThai)) {
            list = nhaCungCapRepository.findByKichHoat(true, Sort.by("id").descending());
        } else if ("NGUNG_HOP_TAC".equalsIgnoreCase(trangThai)) {
            list = nhaCungCapRepository.findByKichHoat(false, Sort.by("id").descending());
        } else {
            list = nhaCungCapRepository.findAll(Sort.by("id").descending());
        }

        if (tuKhoa == null || tuKhoa.trim().isBlank()) {
            return list;
        }

        String kw = tuKhoa.trim().toLowerCase();
        return list.stream().filter(ncc ->
                (ncc.getMaNhaCungCap() != null && ncc.getMaNhaCungCap().toLowerCase().contains(kw)) ||
                (ncc.getTenNhaCungCap() != null && ncc.getTenNhaCungCap().toLowerCase().contains(kw)) ||
                (ncc.getSoDienThoai() != null && ncc.getSoDienThoai().toLowerCase().contains(kw)) ||
                (ncc.getEmail() != null && ncc.getEmail().toLowerCase().contains(kw)) ||
                (ncc.getMaSoThue() != null && ncc.getMaSoThue().toLowerCase().contains(kw)) ||
                (ncc.getDiaChi() != null && ncc.getDiaChi().toLowerCase().contains(kw))
        ).toList();
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapTatCa() {
        return nhaCungCapRepository.count();
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapDangHopTac() {
        return nhaCungCapRepository.countByKichHoat(true);
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapNgungHopTac() {
        return nhaCungCapRepository.countByKichHoat(false);
    }

    @Transactional
    public NhaCungCap luuNhaCungCap(NhaCungCap ncc) {
        if (ncc.getTenNhaCungCap() == null || ncc.getTenNhaCungCap().trim().length() < 2) {
            throw new IllegalArgumentException("Tên nhà cung cấp phải có từ 2 ký tự trở lên!");
        }
        ncc.setTenNhaCungCap(ncc.getTenNhaCungCap().trim());

        if (ncc.getMaNhaCungCap() != null) {
            ncc.setMaNhaCungCap(ncc.getMaNhaCungCap().trim().toUpperCase());
            if (!ncc.getMaNhaCungCap().isEmpty() && ncc.getMaNhaCungCap().length() < 2) {
                throw new IllegalArgumentException("Mã nhà cung cấp phải có từ 2 đến 50 ký tự!");
            }
        }
        if (ncc.getSoDienThoai() != null) {
            String sdt = ncc.getSoDienThoai().trim();
            ncc.setSoDienThoai(sdt.isEmpty() ? null : sdt);
            if (ncc.getSoDienThoai() != null && !ncc.getSoDienThoai().matches("^0[0-9]{9,10}$")) {
                throw new IllegalArgumentException("Số điện thoại nhà cung cấp không hợp lệ (cần 10-11 chữ số, bắt đầu bằng số 0)!");
            }
        }
        if (ncc.getEmail() != null) {
            String email = ncc.getEmail().trim();
            ncc.setEmail(email.isEmpty() ? null : email);
            if (ncc.getEmail() != null && !ncc.getEmail().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalArgumentException("Email nhà cung cấp không hợp lệ!");
            }
        }
        if (ncc.getMaSoThue() != null) {
            ncc.setMaSoThue(ncc.getMaSoThue().trim());
        }

        if (ncc.getId() == null) {
            if (ncc.getMaNhaCungCap() == null || ncc.getMaNhaCungCap().isBlank()) {
                ncc.setMaNhaCungCap("NCC-" + (System.currentTimeMillis() % 1000000));
            }
            if (nhaCungCapRepository.existsByMaNhaCungCapIgnoreCase(ncc.getMaNhaCungCap())) {
                throw new IllegalArgumentException("Mã nhà cung cấp [" + ncc.getMaNhaCungCap() + "] đã tồn tại trên hệ thống!");
            }
            if (ncc.getKichHoat() == null) {
                ncc.setKichHoat(true);
            }
            // Không ép thành true khi checkbox bỏ tích (null = nhà cung cấp phổ thông / false)
            ncc.setChinhHang(Boolean.TRUE.equals(ncc.getChinhHang()));
        } else {
            NhaCungCap hienTai = nhaCungCapRepository.findById(ncc.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhà cung cấp có ID: " + ncc.getId()));
            if (ncc.getMaNhaCungCap() == null || ncc.getMaNhaCungCap().isBlank()) {
                ncc.setMaNhaCungCap(hienTai.getMaNhaCungCap());
            } else if (nhaCungCapRepository.existsByMaNhaCungCapIgnoreCaseAndIdNot(ncc.getMaNhaCungCap(), ncc.getId())) {
                throw new IllegalArgumentException("Mã nhà cung cấp [" + ncc.getMaNhaCungCap() + "] đã được sử dụng bởi nhà cung cấp khác!");
            }
            if (ncc.getKichHoat() == null) {
                ncc.setKichHoat(Boolean.TRUE.equals(hienTai.getKichHoat()));
            }
            ncc.setChinhHang(Boolean.TRUE.equals(ncc.getChinhHang()));
        }
        return nhaCungCapRepository.save(ncc);
    }

    /**
     * Khởi tạo sẵn các Nhà cung cấp lớn chính hãng uy tín nếu chưa có dữ liệu.
     */
    @Transactional
    public void khoiTaoNhaCungCapChinhHangMacDinh() {
        if (nhaCungCapRepository.count() == 0) {
            List<NhaCungCap> dsMacDinh = List.of(
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-VINATEX")
                            .tenNhaCungCap("Tập đoàn Dệt May Việt Nam (Vinatex Official)")
                            .soDienThoai("02438257700")
                            .email("contact@vinatex.com.vn")
                            .diaChi("25 Bà Triệu, Hàng Bài, Hoàn Kiếm, Hà Nội")
                            .maSoThue("0100100008")
                            .ghiChu("Nhà cung cấp lớn chính hãng vải Cotton, sợi Pima và dệt may xuất khẩu cao cấp.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-VIETTIEN")
                            .tenNhaCungCap("Tổng Công ty Cổ phần May Việt Tiến")
                            .soDienThoai("02838640800")
                            .email("viettien@viettien.com.vn")
                            .diaChi("07 Lê Minh Xuân, Phường 7, Tân Bình, TP. Hồ Chí Minh")
                            .maSoThue("0300401524")
                            .ghiChu("Chuyên cung cấp sơ mi Oxford, quần âu công sở và áo khoác chính hãng.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-MAY10")
                            .tenNhaCungCap("Tổng Công ty May 10 - CTCP (Garment 10)")
                            .soDienThoai("02438276923")
                            .email("cty@may10.com.vn")
                            .diaChi("Sài Đồng, Long Biên, Hà Nội")
                            .maSoThue("0100101308")
                            .ghiChu("Cung ứng hàng thời trang nam nữ cao cấp, tem nhãn chuẩn GS1 quốc tế.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-YKK")
                            .tenNhaCungCap("YKK Fastening Vietnam (Khóa kéo chính hãng YKK)")
                            .soDienThoai("02513836952")
                            .email("sales@ykk.com.vn")
                            .diaChi("KCN Amata, Long Bình, Biên Hòa, Đồng Nai")
                            .maSoThue("3600262100")
                            .ghiChu("Tập đoàn khóa kéo số 1 thế giới YKK Nhật Bản, mã vạch Barcode dập nổi từng sản phẩm.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-COTTONUSA")
                            .tenNhaCungCap("Cotton USA & Supima Hi-Tech Material Co.")
                            .soDienThoai("0908123456")
                            .email("supplier@cottonusa.vn")
                            .diaChi("KCN VSIP II, Bến Cát, Bình Dương")
                            .maSoThue("3702118899")
                            .ghiChu("Nhà phân phối sợi bông Cotton Mỹ 100%, vải cá sấu Pique cao cấp.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build()
            );
            nhaCungCapRepository.saveAll(dsMacDinh);
            log.info("Đã khởi tạo thành công 5 Nhà cung cấp lớn chính hãng có mã quét Barcode.");
        }
    }

    // =========================================================================
    // 2. TÌM KIẾM SẢN PHẨM / BIẾN THỂ QUA MÃ QUÉT BARCODE CỦA NHÀ CUNG CẤP
    // =========================================================================

    /**
     * Tìm kiếm toàn bộ biến thể đang kinh doanh phục vụ màn hình chọn nhanh kiểu POS khi lập phiếu nhập kho.
     * Hỗ trợ tìm kiếm không dấu theo tên SP, mã SP, SKU, barcode, màu sắc, size, danh mục
     * và lọc theo Danh mục (gồm cả danh mục con nhiều cấp), Màu sắc, Kích thước, Tình trạng tồn kho.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> timKiemBienTheChoNhapHang(
            String tuKhoa,
            Long maDanhMucId,
            Long maMauSacId,
            Long maKichThuocId,
            String tonKho) {

        String kwNorm = chuanHoaTimKiem(tuKhoa);
        String tonKhoFilter = (tonKho != null) ? tonKho.trim().toUpperCase(Locale.ROOT) : "TAT_CA";

        Map<Long, SanPham> mapSp = sanPhamRepository.findAll().stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));
        Map<Long, MauSac> mapMs = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKt = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));
        List<DanhMuc> tatCaDm = danhMucRepository.findAll();
        Map<Long, DanhMuc> mapDm = tatCaDm.stream()
                .filter(d -> d.getId() != null)
                .collect(Collectors.toMap(DanhMuc::getId, d -> d, (a, b) -> a));

        // Tập ID danh mục cần lọc (gồm danh mục đang chọn và toàn bộ danh mục con nhiều cấp)
        Set<Long> dmFilter = null;
        if (maDanhMucId != null) {
            dmFilter = new HashSet<>();
            dmFilter.add(maDanhMucId);
            boolean themMoi = true;
            while (themMoi) {
                themMoi = false;
                for (DanhMuc dm : tatCaDm) {
                    if (dm.getId() != null && dm.getMaDanhMucCha() != null
                            && dmFilter.contains(dm.getMaDanhMucCha())
                            && dmFilter.add(dm.getId())) {
                        themMoi = true;
                    }
                }
            }
        }

        // Nạp ảnh đại diện theo biến thể -> sản phẩm trong 1 truy vấn
        List<HinhAnh> tatCaAnh = hinhAnhRepository.findAll();
        tatCaAnh.sort((a, b) -> {
            int ddCmp = Boolean.compare(Boolean.TRUE.equals(b.getLaAnhDaiDien()), Boolean.TRUE.equals(a.getLaAnhDaiDien()));
            if (ddCmp != 0) return ddCmp;
            int ttA = a.getThuTu() != null ? a.getThuTu() : Integer.MAX_VALUE;
            int ttB = b.getThuTu() != null ? b.getThuTu() : Integer.MAX_VALUE;
            int ttCmp = Integer.compare(ttA, ttB);
            if (ttCmp != 0) return ttCmp;
            return Long.compare(a.getId() != null ? a.getId() : 0L, b.getId() != null ? b.getId() : 0L);
        });
        Map<Long, String> mapAnhTheoBienThe = new HashMap<>();
        Map<Long, String> mapAnhTheoSanPham = new HashMap<>();
        for (HinhAnh ha : tatCaAnh) {
            if (ha.getDuongDanAnh() == null || ha.getDuongDanAnh().isBlank()) continue;
            if (ha.getMaBienTheId() != null) {
                mapAnhTheoBienThe.putIfAbsent(ha.getMaBienTheId(), ha.getDuongDanAnh());
            }
            if (ha.getMaSanPhamId() != null) {
                mapAnhTheoSanPham.putIfAbsent(ha.getMaSanPhamId(), ha.getDuongDanAnh());
            }
        }

        // Nạp lịch sử giá nhập gần nhất theo biến thể trong 1 truy vấn
        Map<Long, BigDecimal> mapGiaNhapGanNhat = new HashMap<>();
        for (Object[] row : chiTietPhieuNhapHangRepository.timTatCaLichSuGiaNhapHoanTat()) {
            if (row != null && row.length >= 2 && row[0] instanceof Long btId && row[1] instanceof BigDecimal gia) {
                if (gia.compareTo(BigDecimal.ZERO) >= 0) {
                    mapGiaNhapGanNhat.putIfAbsent(btId, gia);
                }
            }
        }

        final Set<Long> finalDmFilter = dmFilter;
        List<BienTheSanPham> dsLoc = bienTheSanPhamRepository
                .findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .filter(bt -> !Boolean.FALSE.equals(bt.getKichHoat()))
                .filter(bt -> {
                    SanPham sp = mapSp.get(bt.getMaSanPhamId());
                    if (sp == null || Boolean.FALSE.equals(sp.getKichHoat())) {
                        return false;
                    }
                    if (finalDmFilter != null && (sp.getMaDanhMucId() == null || !finalDmFilter.contains(sp.getMaDanhMucId()))) {
                        return false;
                    }
                    if (maMauSacId != null && !maMauSacId.equals(bt.getMaMauSacId())) {
                        return false;
                    }
                    if (maKichThuocId != null && !maKichThuocId.equals(bt.getMaKichThuocId())) {
                        return false;
                    }
                    int sl = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                    if ("HET_HANG".equals(tonKhoFilter) && sl > 0) {
                        return false;
                    }
                    if ("SAP_HET".equals(tonKhoFilter) && sl > 10) {
                        return false;
                    }
                    if ("CON_HANG".equals(tonKhoFilter) && sl <= 0) {
                        return false;
                    }
                    if (kwNorm.isEmpty()) {
                        return true;
                    }
                    MauSac ms = mapMs.get(bt.getMaMauSacId());
                    KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
                    DanhMuc dm = sp.getMaDanhMucId() != null ? mapDm.get(sp.getMaDanhMucId()) : null;
                    String combined = String.join(" ",
                            sp.getTenSanPham() != null ? sp.getTenSanPham() : "",
                            sp.getMaSanPham() != null ? sp.getMaSanPham() : "",
                            bt.getMaSku() != null ? bt.getMaSku() : "",
                            bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "",
                            ms != null && ms.getTenMau() != null ? ms.getTenMau() : "",
                            kt != null && kt.getMaKichThuoc() != null ? kt.getMaKichThuoc() : "",
                            kt != null && kt.getTenKichThuoc() != null ? kt.getTenKichThuoc() : "",
                            dm != null && dm.getTenDanhMuc() != null ? dm.getTenDanhMuc() : "");
                    return chuanHoaTimKiem(combined).contains(kwNorm);
                })
                .sorted((a, b) -> {
                    int slA = a.getSoLuong() != null ? a.getSoLuong() : 0;
                    int slB = b.getSoLuong() != null ? b.getSoLuong() : 0;
                    int slCmp = Integer.compare(slA, slB);
                    if (slCmp != 0) return slCmp;
                    SanPham spA = mapSp.get(a.getMaSanPhamId());
                    SanPham spB = mapSp.get(b.getMaSanPhamId());
                    String tenA = (spA != null && spA.getTenSanPham() != null) ? spA.getTenSanPham() : "";
                    String tenB = (spB != null && spB.getTenSanPham() != null) ? spB.getTenSanPham() : "";
                    int tenCmp = tenA.compareToIgnoreCase(tenB);
                    if (tenCmp != 0) return tenCmp;
                    return Long.compare(b.getId() != null ? b.getId() : 0L, a.getId() != null ? a.getId() : 0L);
                })
                .toList();

        List<Map<String, Object>> result = new ArrayList<>(dsLoc.size());
        for (BienTheSanPham bt : dsLoc) {
            SanPham sp = mapSp.get(bt.getMaSanPhamId());
            MauSac ms = mapMs.get(bt.getMaMauSacId());
            KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
            DanhMuc dm = (sp != null && sp.getMaDanhMucId() != null) ? mapDm.get(sp.getMaDanhMucId()) : null;

            String anhUrl = mapAnhTheoBienThe.get(bt.getId());
            if (anhUrl == null || anhUrl.isBlank()) {
                if (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank()) {
                    anhUrl = bt.getAnhDaiDienUrl();
                } else if (bt.getMaSanPhamId() != null) {
                    anhUrl = mapAnhTheoSanPham.get(bt.getMaSanPhamId());
                }
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("bienTheId", bt.getId());
            item.put("maSanPhamId", bt.getMaSanPhamId());
            item.put("maSanPham", sp != null ? sp.getMaSanPham() : "");
            item.put("tenSanPham", sp != null ? sp.getTenSanPham() : "Sản phẩm");
            item.put("maDanhMucId", sp != null ? sp.getMaDanhMucId() : null);
            item.put("tenDanhMuc", dm != null ? dm.getTenDanhMuc() : "");
            item.put("maSku", bt.getMaSku());
            item.put("maVach", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "");
            item.put("maMauSacId", bt.getMaMauSacId());
            item.put("tenMauSac", ms != null ? ms.getTenMau() : "Màu #" + bt.getMaMauSacId());
            item.put("maMauHex", ms != null && ms.getMaMau() != null ? ms.getMaMau() : "#161615");
            item.put("maKichThuocId", bt.getMaKichThuocId());
            item.put("maKichThuoc", kt != null ? kt.getMaKichThuoc() : "Size #" + bt.getMaKichThuocId());
            item.put("tenKichThuoc", kt != null ? kt.getTenKichThuoc() : "");
            item.put("tonKhoHienTai", bt.getSoLuong() != null ? bt.getSoLuong() : 0);
            item.put("giaBan", bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO);
            item.put("giaNhapGoiY", tinhGiaNhapGoiYTuGia(bt, mapGiaNhapGanNhat.get(bt.getId())));
            item.put("anhUrl", anhUrl != null ? anhUrl : "");
            result.add(item);
        }
        return result;
    }

    /**
     * Lấy danh sách Sản phẩm chính kèm danh sách Biến thể SKU để chọn nhập hàng dạng Master–Detail
     * (click vào sản phẩm chính bên trái sẽ hiển thị các biến thể bên phải).
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> layDanhSachSanPhamKemBienTheChoNhapHang(
            String tuKhoa,
            Long maDanhMucId,
            Long maMauSacId,
            Long maKichThuocId,
            String tonKho) {

        String kwNorm = chuanHoaTimKiem(tuKhoa);
        String tonKhoFilter = (tonKho != null && !tonKho.isBlank()) ? tonKho.trim().toUpperCase(Locale.ROOT) : "TAT_CA";

        List<SanPham> tatCaSp = sanPhamRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .filter(sp -> !Boolean.FALSE.equals(sp.getKichHoat()))
                .toList();
        Map<Long, MauSac> mapMs = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKt = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));
        List<DanhMuc> tatCaDm = danhMucRepository.findAll();
        Map<Long, DanhMuc> mapDm = tatCaDm.stream()
                .filter(d -> d.getId() != null)
                .collect(Collectors.toMap(DanhMuc::getId, d -> d, (a, b) -> a));

        Set<Long> dmFilter = moRongTapDanhMuc(maDanhMucId, tatCaDm);

        AnhVaGiaNhapCache cache = napAnhVaGiaNhapCache();

        Map<Long, List<BienTheSanPham>> btTheoSp = bienTheSanPhamRepository
                .findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .filter(bt -> !Boolean.FALSE.equals(bt.getKichHoat()) && bt.getMaSanPhamId() != null)
                .collect(Collectors.groupingBy(BienTheSanPham::getMaSanPhamId));

        boolean coBoLocBienTheRieng = maMauSacId != null
                || maKichThuocId != null
                || !"TAT_CA".equals(tonKhoFilter);

        List<Map<String, Object>> result = new ArrayList<>();
        for (SanPham sp : tatCaSp) {
            if (dmFilter != null && (sp.getMaDanhMucId() == null || !dmFilter.contains(sp.getMaDanhMucId()))) {
                continue;
            }
            DanhMuc dm = sp.getMaDanhMucId() != null ? mapDm.get(sp.getMaDanhMucId()) : null;
            List<BienTheSanPham> tatCaBtCuaSp = btTheoSp.getOrDefault(sp.getId(), List.of());

            boolean khopTuKhoaCapSp = kwNorm.isEmpty() || chuanHoaTimKiem(String.join(" ",
                    sp.getTenSanPham() != null ? sp.getTenSanPham() : "",
                    sp.getMaSanPham() != null ? sp.getMaSanPham() : "",
                    dm != null && dm.getTenDanhMuc() != null ? dm.getTenDanhMuc() : "")).contains(kwNorm);

            List<Map<String, Object>> btDtos = new ArrayList<>();
            int tongTon = 0;
            int soHet = 0;
            int soSapHet = 0;

            for (BienTheSanPham bt : tatCaBtCuaSp) {
                if (maMauSacId != null && !maMauSacId.equals(bt.getMaMauSacId())) {
                    continue;
                }
                if (maKichThuocId != null && !maKichThuocId.equals(bt.getMaKichThuocId())) {
                    continue;
                }
                int sl = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                if (!khopBoLocTonKho(sl, tonKhoFilter)) {
                    continue;
                }
                MauSac ms = mapMs.get(bt.getMaMauSacId());
                KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
                if (!khopTuKhoaCapSp) {
                    String btSearch = String.join(" ",
                            bt.getMaSku() != null ? bt.getMaSku() : "",
                            bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "",
                            ms != null && ms.getTenMau() != null ? ms.getTenMau() : "",
                            kt != null && kt.getMaKichThuoc() != null ? kt.getMaKichThuoc() : "",
                            kt != null && kt.getTenKichThuoc() != null ? kt.getTenKichThuoc() : "");
                    if (!chuanHoaTimKiem(btSearch).contains(kwNorm)) {
                        continue;
                    }
                }

                tongTon += sl;
                if (sl <= 0) soHet++;
                else if (sl <= 10) soSapHet++;

                btDtos.add(taoDtoBienTheNhap(bt, sp, ms, kt, dm, cache));
            }

            if ((coBoLocBienTheRieng || !khopTuKhoaCapSp) && btDtos.isEmpty()) {
                continue;
            }
            if (tatCaBtCuaSp.isEmpty() && !kwNorm.isEmpty() && !khopTuKhoaCapSp) {
                continue;
            }

            btDtos.sort(Comparator
                    .comparingInt((Map<String, Object> m) -> ((Number) m.get("tonKhoHienTai")).intValue())
                    .thenComparing(m -> String.valueOf(m.get("tenMauSac")), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(m -> String.valueOf(m.get("maKichThuoc")), String.CASE_INSENSITIVE_ORDER));

            String anhSp = cache.anhTheoSanPham.get(sp.getId());
            if ((anhSp == null || anhSp.isBlank()) && sp.getAnhDaiDienUrl() != null && !sp.getAnhDaiDienUrl().isBlank()) {
                anhSp = sp.getAnhDaiDienUrl();
            }
            if ((anhSp == null || anhSp.isBlank()) && !btDtos.isEmpty()) {
                anhSp = String.valueOf(btDtos.get(0).get("anhUrl"));
            }

            Map<String, Object> spDto = new LinkedHashMap<>();
            spDto.put("sanPhamId", sp.getId());
            spDto.put("maSanPham", sp.getMaSanPham() != null ? sp.getMaSanPham() : "");
            spDto.put("tenSanPham", sp.getTenSanPham() != null ? sp.getTenSanPham() : "Sản phẩm #" + sp.getId());
            spDto.put("maDanhMucId", sp.getMaDanhMucId());
            spDto.put("tenDanhMuc", dm != null && dm.getTenDanhMuc() != null ? dm.getTenDanhMuc() : "");
            spDto.put("anhUrl", anhSp != null ? anhSp : "");
            spDto.put("giaCoBan", sp.getGiaCoBan() != null ? sp.getGiaCoBan() : BigDecimal.ZERO);
            spDto.put("tongTonKho", tongTon);
            spDto.put("soBienThe", btDtos.size());
            spDto.put("soBienTheHetHang", soHet);
            spDto.put("soBienTheSapHet", soSapHet);
            spDto.put("bienThes", btDtos);
            result.add(spDto);
        }

        // Ưu tiên sản phẩm có SKU hết hàng -> sắp hết -> còn biến thể -> mới nhất
        result.sort((a, b) -> {
            int emptyA = ((Number) a.get("soBienThe")).intValue() == 0 ? 1 : 0;
            int emptyB = ((Number) b.get("soBienThe")).intValue() == 0 ? 1 : 0;
            if (emptyA != emptyB) return Integer.compare(emptyA, emptyB);

            int hetA = ((Number) a.get("soBienTheHetHang")).intValue() > 0 ? 0 : 1;
            int hetB = ((Number) b.get("soBienTheHetHang")).intValue() > 0 ? 0 : 1;
            if (hetA != hetB) return Integer.compare(hetA, hetB);

            int sapHetA = ((Number) a.get("soBienTheSapHet")).intValue() > 0 ? 0 : 1;
            int sapHetB = ((Number) b.get("soBienTheSapHet")).intValue() > 0 ? 0 : 1;
            if (sapHetA != sapHetB) return Integer.compare(sapHetA, sapHetB);

            return Long.compare(((Number) b.get("sanPhamId")).longValue(), ((Number) a.get("sanPhamId")).longValue());
        });

        return result;
    }

    private Set<Long> moRongTapDanhMuc(Long maDanhMucId, List<DanhMuc> tatCaDm) {
        if (maDanhMucId == null) return null;
        Set<Long> dmFilter = new HashSet<>();
        dmFilter.add(maDanhMucId);
        boolean themMoi = true;
        while (themMoi) {
            themMoi = false;
            for (DanhMuc dm : tatCaDm) {
                if (dm.getId() != null && dm.getMaDanhMucCha() != null
                        && dmFilter.contains(dm.getMaDanhMucCha())
                        && dmFilter.add(dm.getId())) {
                    themMoi = true;
                }
            }
        }
        return dmFilter;
    }

    private boolean khopBoLocTonKho(int sl, String tonKhoFilter) {
        if ("HET_HANG".equals(tonKhoFilter)) return sl <= 0;
        if ("SAP_HET".equals(tonKhoFilter)) return sl > 0 && sl <= 10;
        if ("CON_HANG".equals(tonKhoFilter)) return sl > 0;
        return true;
    }

    private record AnhVaGiaNhapCache(
            Map<Long, String> anhTheoBienThe,
            Map<Long, String> anhTheoSanPham,
            Map<Long, BigDecimal> giaNhapGanNhat) {}

    private AnhVaGiaNhapCache napAnhVaGiaNhapCache() {
        List<HinhAnh> tatCaAnh = hinhAnhRepository.findAll();
        tatCaAnh.sort((a, b) -> {
            int ddCmp = Boolean.compare(Boolean.TRUE.equals(b.getLaAnhDaiDien()), Boolean.TRUE.equals(a.getLaAnhDaiDien()));
            if (ddCmp != 0) return ddCmp;
            int ttA = a.getThuTu() != null ? a.getThuTu() : Integer.MAX_VALUE;
            int ttB = b.getThuTu() != null ? b.getThuTu() : Integer.MAX_VALUE;
            int ttCmp = Integer.compare(ttA, ttB);
            if (ttCmp != 0) return ttCmp;
            return Long.compare(a.getId() != null ? a.getId() : 0L, b.getId() != null ? b.getId() : 0L);
        });
        Map<Long, String> mapAnhTheoBienThe = new HashMap<>();
        Map<Long, String> mapAnhTheoSanPham = new HashMap<>();
        for (HinhAnh ha : tatCaAnh) {
            if (ha.getDuongDanAnh() == null || ha.getDuongDanAnh().isBlank()) continue;
            if (ha.getMaBienTheId() != null) {
                mapAnhTheoBienThe.putIfAbsent(ha.getMaBienTheId(), ha.getDuongDanAnh());
            }
            if (ha.getMaSanPhamId() != null) {
                mapAnhTheoSanPham.putIfAbsent(ha.getMaSanPhamId(), ha.getDuongDanAnh());
            }
        }

        Map<Long, BigDecimal> mapGiaNhapGanNhat = new HashMap<>();
        for (Object[] row : chiTietPhieuNhapHangRepository.timTatCaLichSuGiaNhapHoanTat()) {
            if (row != null && row.length >= 2 && row[0] instanceof Long btId && row[1] instanceof BigDecimal gia) {
                if (gia.compareTo(BigDecimal.ZERO) >= 0) {
                    mapGiaNhapGanNhat.putIfAbsent(btId, gia);
                }
            }
        }
        return new AnhVaGiaNhapCache(mapAnhTheoBienThe, mapAnhTheoSanPham, mapGiaNhapGanNhat);
    }

    private Map<String, Object> taoDtoBienTheNhap(BienTheSanPham bt, SanPham sp, MauSac ms, KichThuoc kt, DanhMuc dm, AnhVaGiaNhapCache cache) {
        String anhUrl = cache.anhTheoBienThe().get(bt.getId());
        if (anhUrl == null || anhUrl.isBlank()) {
            if (bt.getAnhDaiDienUrl() != null && !bt.getAnhDaiDienUrl().isBlank()) {
                anhUrl = bt.getAnhDaiDienUrl();
            } else if (bt.getMaSanPhamId() != null) {
                anhUrl = cache.anhTheoSanPham().get(bt.getMaSanPhamId());
            }
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("bienTheId", bt.getId());
        item.put("maSanPhamId", bt.getMaSanPhamId());
        item.put("maSanPham", sp != null ? sp.getMaSanPham() : "");
        item.put("tenSanPham", sp != null ? sp.getTenSanPham() : "Sản phẩm");
        item.put("maDanhMucId", sp != null ? sp.getMaDanhMucId() : null);
        item.put("tenDanhMuc", dm != null ? dm.getTenDanhMuc() : "");
        item.put("maSku", bt.getMaSku());
        item.put("maVach", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "");
        item.put("maMauSacId", bt.getMaMauSacId());
        item.put("tenMauSac", ms != null ? ms.getTenMau() : "Màu #" + bt.getMaMauSacId());
        item.put("maMauHex", ms != null && ms.getMaMau() != null ? ms.getMaMau() : "#161615");
        item.put("maKichThuocId", bt.getMaKichThuocId());
        item.put("maKichThuoc", kt != null ? kt.getMaKichThuoc() : "Size #" + bt.getMaKichThuocId());
        item.put("tenKichThuoc", kt != null ? kt.getTenKichThuoc() : "");
        item.put("tonKhoHienTai", bt.getSoLuong() != null ? bt.getSoLuong() : 0);
        item.put("giaBan", bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO);
        item.put("giaNhapGoiY", tinhGiaNhapGoiYTuGia(bt, cache.giaNhapGanNhat().get(bt.getId())));
        item.put("anhUrl", anhUrl != null ? anhUrl : "");
        return item;
    }

    private String chuanHoaTimKiem(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String nfd = Normalizer.normalize(s.trim(), Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT);
    }

    /**
     * Quét hoặc tìm kiếm biến thể sản phẩm bằng Mã vạch Barcode hoặc SKU.
     */
    @Transactional(readOnly = true)
    public Optional<BienTheSanPham> quetMaVachBienThe(String maQuet) {
        if (maQuet == null || maQuet.isBlank()) {
            return Optional.empty();
        }
        String q = maQuet.trim();
        List<BienTheSanPham> list = bienTheSanPhamRepository.timKiemTheoMaQuet(q);
        if (!list.isEmpty()) {
            return Optional.of(list.get(0));
        }
        return Optional.empty();
    }

    // =========================================================================
    // 3. QUẢN LÝ PHIẾU NHẬP HÀNG & TỒN KHO
    // =========================================================================

    @Transactional(readOnly = true)
    public Page<PhieuNhapHang> layDanhSachPhieuNhap(String tuKhoa, Long maNhaCungCapId, String trangThai,
                                                    LocalDateTime tuNgay, LocalDateTime denNgay, Pageable pageable) {
        Page<PhieuNhapHang> page = phieuNhapHangRepository.timKiemPhanTrang(
                tuKhoa, maNhaCungCapId, trangThai, tuNgay, denNgay, pageable);

        // Bổ sung thông tin hiển thị
        page.getContent().forEach(p -> {
            if (p.getMaNhaCungCapId() != null) {
                nhaCungCapRepository.findById(p.getMaNhaCungCapId()).ifPresent(ncc -> {
                    p.setTenNhaCungCap(ncc.getTenNhaCungCap());
                    p.setNhaCungCapChinhHang(ncc.getChinhHang());
                });
            }
            if (p.getMaNhanVienId() != null) {
                nhanVienRepository.findById(p.getMaNhanVienId()).ifPresent(nv -> p.setTenNhanVien(nv.getHoTen()));
            }
        });
        return page;
    }

    @Transactional(readOnly = true)
    public Optional<PhieuNhapHang> layPhieuNhapTheoId(Long id) {
        Optional<PhieuNhapHang> opt = phieuNhapHangRepository.findById(id);
        if (opt.isPresent()) {
            PhieuNhapHang p = opt.get();
            if (p.getMaNhaCungCapId() != null) {
                nhaCungCapRepository.findById(p.getMaNhaCungCapId()).ifPresent(ncc -> {
                    p.setTenNhaCungCap(ncc.getTenNhaCungCap());
                    p.setNhaCungCapChinhHang(ncc.getChinhHang());
                });
            }
            if (p.getMaNhanVienId() != null) {
                nhanVienRepository.findById(p.getMaNhanVienId()).ifPresent(nv -> p.setTenNhanVien(nv.getHoTen()));
            }
            List<ChiTietPhieuNhapHang> chiTietList = chiTietPhieuNhapHangRepository.findByMaPhieuNhapId(p.getId());
            for (ChiTietPhieuNhapHang ct : chiTietList) {
                bienTheSanPhamRepository.findById(ct.getMaBienTheId()).ifPresent(bt -> {
                    ct.setMaSku(bt.getMaSku());
                    ct.setTonKhoHienTai(bt.getSoLuong());
                    
                    String tenMau = bt.getTenMauSac();
                    if (tenMau == null && bt.getMaMauSacId() != null) {
                        tenMau = mauSacRepository.findById(bt.getMaMauSacId())
                                .map(vn.fpoly.simplain.entity.MauSac::getTenMau)
                                .orElse("Màu #" + bt.getMaMauSacId());
                    }
                    ct.setTenMauSac(tenMau);

                    String tenSize = bt.getMaKichThuoc();
                    if (tenSize == null && bt.getMaKichThuocId() != null) {
                        tenSize = kichThuocRepository.findById(bt.getMaKichThuocId())
                                .map(vn.fpoly.simplain.entity.KichThuoc::getMaKichThuoc)
                                .orElse("Size #" + bt.getMaKichThuocId());
                    }
                    ct.setMaKichThuoc(tenSize);

                    sanPhamRepository.findById(bt.getMaSanPhamId()).ifPresent(sp -> {
                        ct.setTenSanPham(sp.getTenSanPham());
                        ct.setAnhUrl(layAnhDaiDienBienTheHoacSanPham(bt.getId(), sp.getId()));
                    });
                });
            }
            p.setDanhSachChiTiet(chiTietList);
        }
        return opt;
    }

    /**
     * Tạo mới Phiếu nhập hàng kèm danh sách chi tiết (quét mã vạch hoặc chọn SKU).
     */
    @Transactional
    public PhieuNhapHang taoPhieuNhap(PhieuNhapHang phieu, List<ChiTietPhieuNhapHang> chiTietList, boolean hoanTatNgay) {
        if (phieu.getMaNhaCungCapId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn Nhà cung cấp hàng hóa!");
        }

        NhaCungCap ncc = nhaCungCapRepository.findById(phieu.getMaNhaCungCapId())
                .orElseThrow(() -> new IllegalArgumentException("Nhà cung cấp không tồn tại trên hệ thống!"));
        if (!Boolean.TRUE.equals(ncc.getKichHoat())) {
            throw new IllegalStateException("Nhà cung cấp [" + ncc.getTenNhaCungCap() + "] đã NGƯNG HỢP TÁC, không thể tạo phiếu nhập hàng mới!");
        }

        if (chiTietList == null || chiTietList.isEmpty()) {
            throw new IllegalArgumentException("Phiếu nhập phải có ít nhất một mặt hàng sản phẩm!");
        }

        if (phieu.getMaPhieuNhap() == null || phieu.getMaPhieuNhap().isBlank()) {
            String timeCode = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));
            String candidate;
            do {
                candidate = "PN-" + timeCode + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
            } while (phieuNhapHangRepository.existsByMaPhieuNhap(candidate));
            phieu.setMaPhieuNhap(candidate);
        }

        if (phieu.getNgayNhap() == null) {
            phieu.setNgayNhap(LocalDateTime.now());
        }

        int tongSoLuong = 0;
        BigDecimal tongTien = BigDecimal.ZERO;
        Set<Long> seenBienTheIds = new HashSet<>();

        for (ChiTietPhieuNhapHang ct : chiTietList) {
            if (ct.getMaBienTheId() == null || !bienTheSanPhamRepository.existsById(ct.getMaBienTheId())) {
                throw new IllegalArgumentException("Biến thể sản phẩm không tồn tại trên hệ thống!");
            }
            if (!seenBienTheIds.add(ct.getMaBienTheId())) {
                throw new IllegalArgumentException("Biến thể SKU bị trùng lặp trong cùng phiếu nhập! Vui lòng gộp số lượng vào một dòng.");
            }
            if (ct.getSoLuongNhap() == null || ct.getSoLuongNhap() <= 0) {
                throw new IllegalArgumentException("Số lượng nhập của từng mặt hàng phải lớn hơn 0!");
            }
            if (ct.getGiaNhap() == null || ct.getGiaNhap().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Giá nhập không được âm!");
            }
            BigDecimal tt = ct.getGiaNhap().multiply(BigDecimal.valueOf(ct.getSoLuongNhap()));
            ct.setThanhTien(tt);

            tongSoLuong += ct.getSoLuongNhap();
            tongTien = tongTien.add(tt);
        }

        phieu.setTongSoLuong(tongSoLuong);
        phieu.setTongTien(tongTien);
        phieu.setTrangThai(hoanTatNgay ? "DA_NHAP" : "CHO_NHAP");

        PhieuNhapHang savedPhieu = phieuNhapHangRepository.save(phieu);

        for (ChiTietPhieuNhapHang ct : chiTietList) {
            ct.setMaPhieuNhapId(savedPhieu.getId());
            chiTietPhieuNhapHangRepository.save(ct);

            // Nếu người dùng chọn Hoàn tất nhập ngay -> Cộng tồn kho & tính lại giá vốn bình quân tức thì
            if (hoanTatNgay) {
                congTonKhoBienThe(ct.getMaBienTheId(), ct.getSoLuongNhap(), ct.getGiaNhap(), ct.getMaVachBarcode());
            }
        }

        log.info("Đã tạo phiếu nhập [{}]: {} sản phẩm, tổng tiền {} đ, trạng thái: {}",
                savedPhieu.getMaPhieuNhap(), tongSoLuong, tongTien, savedPhieu.getTrangThai());
        return savedPhieu;
    }

    /**
     * Lấy ảnh đại diện thực tế của biến thể (ưu tiên ảnh biến thể -> ảnh sản phẩm) từ bảng hinh_anh.
     */
    @Transactional(readOnly = true)
    public String layAnhDaiDienBienTheHoacSanPham(Long bienTheId, Long sanPhamId) {
        if (bienTheId != null) {
            List<HinhAnh> dsAnhBt = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bienTheId);
            if (!dsAnhBt.isEmpty() && dsAnhBt.get(0).getDuongDanAnh() != null && !dsAnhBt.get(0).getDuongDanAnh().isBlank()) {
                return dsAnhBt.get(0).getDuongDanAnh();
            }
        }
        if (sanPhamId != null) {
            List<HinhAnh> dsAnhSp = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
            if (!dsAnhSp.isEmpty() && dsAnhSp.get(0).getDuongDanAnh() != null && !dsAnhSp.get(0).getDuongDanAnh().isBlank()) {
                return dsAnhSp.get(0).getDuongDanAnh();
            }
            List<HinhAnh> dsTatCa = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
            if (!dsTatCa.isEmpty() && dsTatCa.get(0).getDuongDanAnh() != null && !dsTatCa.get(0).getDuongDanAnh().isBlank()) {
                return dsTatCa.get(0).getDuongDanAnh();
            }
        }
        return null;
    }

    /**
     * Tính giá nhập gợi ý an toàn cho biến thể:
     * 1. Ưu tiên lịch sử giá nhập đã hoàn tất (DA_NHAP) gần nhất.
     * 2. Nếu chưa từng nhập kho: chỉ dùng giaGoc nếu giaGoc <= giaBan (tránh lấy nhầm giá niêm yết bán lẻ 130%).
     * 3. Ngược lại gợi ý 60% giá bán lẻ (null-safe, không bao giờ NPE hay cao hơn giá bán).
     */
    @Transactional(readOnly = true)
    public BigDecimal tinhGiaNhapGoiY(BienTheSanPham bt) {
        BigDecimal giaLichSu = null;
        if (bt != null && bt.getId() != null) {
            List<BigDecimal> lichSu = chiTietPhieuNhapHangRepository.timLichSuGiaNhapHoanTat(bt.getId());
            if (!lichSu.isEmpty() && lichSu.get(0) != null && lichSu.get(0).compareTo(BigDecimal.ZERO) >= 0) {
                giaLichSu = lichSu.get(0);
            }
        }
        return tinhGiaNhapGoiYTuGia(bt, giaLichSu);
    }

    private BigDecimal tinhGiaNhapGoiYTuGia(BienTheSanPham bt, BigDecimal giaNhapLichSu) {
        if (bt == null) {
            return BigDecimal.valueOf(100000);
        }
        if (giaNhapLichSu != null && giaNhapLichSu.compareTo(BigDecimal.ZERO) >= 0) {
            return giaNhapLichSu;
        }
        BigDecimal giaBan = bt.getGiaBan();
        BigDecimal giaGoc = bt.getGiaGoc();
        if (giaGoc != null && giaGoc.compareTo(BigDecimal.ZERO) > 0
                && (giaBan == null || giaBan.compareTo(BigDecimal.ZERO) <= 0 || giaGoc.compareTo(giaBan) <= 0)) {
            return giaGoc;
        }
        if (giaBan != null && giaBan.compareTo(BigDecimal.ZERO) > 0) {
            return giaBan.multiply(new BigDecimal("0.6")).setScale(0, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(100000);
    }

    /**
     * Xác nhận Hoàn tất nhập kho cho phiếu đang ở trạng thái CHO_NHAP.
     * Sử dụng cập nhật trạng thái nguyên tử (CAS) để chống bấm đúp cộng tồn kho 2 lần.
     */
    @Transactional
    public PhieuNhapHang hoanTatPhieuNhap(Long phieuId) {
        PhieuNhapHang phieu = phieuNhapHangRepository.findById(phieuId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu nhập có ID: " + phieuId));

        if ("DA_NHAP".equalsIgnoreCase(phieu.getTrangThai())) {
            throw new IllegalStateException("Phiếu nhập [" + phieu.getMaPhieuNhap() + "] đã hoàn tất trước đó!");
        }
        if ("DA_HUY".equalsIgnoreCase(phieu.getTrangThai())) {
            throw new IllegalStateException("Không thể hoàn tất phiếu nhập đã bị hủy!");
        }

        if (phieuNhapHangRepository.chotHoanTatNguyenTu(phieuId) != 1) {
            throw new IllegalStateException("Phiếu nhập [" + phieu.getMaPhieuNhap() + "] đã được xử lý bởi thao tác khác!");
        }

        List<ChiTietPhieuNhapHang> chiTietList = chiTietPhieuNhapHangRepository.findByMaPhieuNhapId(phieuId);
        for (ChiTietPhieuNhapHang ct : chiTietList) {
            congTonKhoBienThe(ct.getMaBienTheId(), ct.getSoLuongNhap(), ct.getGiaNhap(), ct.getMaVachBarcode());
        }

        PhieuNhapHang ketQua = phieuNhapHangRepository.findById(phieuId).orElse(phieu);
        ketQua.setTrangThai("DA_NHAP");
        return ketQua;
    }

    /**
     * Hủy phiếu nhập hàng (chỉ hủy được khi đang ở trạng thái CHO_NHAP).
     */
    @Transactional
    public PhieuNhapHang huyPhieuNhap(Long phieuId, String lyDoHuy) {
        PhieuNhapHang phieu = phieuNhapHangRepository.findById(phieuId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu nhập có ID: " + phieuId));

        if ("DA_NHAP".equalsIgnoreCase(phieu.getTrangThai())) {
            throw new IllegalStateException("Phiếu nhập đã hoàn tất và cộng kho, không thể hủy trực tiếp! Vui lòng tạo phiếu xuất điều chỉnh nếu cần.");
        }
        if ("DA_HUY".equalsIgnoreCase(phieu.getTrangThai())) {
            throw new IllegalStateException("Phiếu nhập [" + phieu.getMaPhieuNhap() + "] đã bị hủy trước đó!");
        }

        int updated = phieuNhapHangRepository.chuyenTrangThaiHuyAtomic(phieuId);
        if (updated == 0) {
            throw new IllegalStateException("Phiếu nhập [" + phieu.getMaPhieuNhap() + "] đã thay đổi trạng thái, không thể hủy!");
        }

        PhieuNhapHang reloaded = phieuNhapHangRepository.findById(phieuId).orElse(phieu);
        if (lyDoHuy != null && !lyDoHuy.isBlank()) {
            reloaded.setGhiChu((reloaded.getGhiChu() != null ? reloaded.getGhiChu() + " | " : "") + "Lý do hủy: " + lyDoHuy.trim());
            reloaded = phieuNhapHangRepository.save(reloaded);
        }
        return reloaded;
    }

    private void congTonKhoBienThe(Long bienTheId, int soLuongNhap, BigDecimal giaNhap, String maVachBarcode) {
        bienTheSanPhamRepository.findById(bienTheId).ifPresent(bt -> {
            int tonCu = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
            BigDecimal giaBan = bt.getGiaBan();
            BigDecimal giaGocCu = bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO;

            // Xác định giá vốn cũ hợp lệ: KHÔNG trộn giá niêm yết bán lẻ (giaGoc > giaBan) vào giá vốn bình quân
            boolean giaGocLaGiaNiemYetBanLe = giaBan != null && giaBan.compareTo(BigDecimal.ZERO) > 0
                    && giaGocCu.compareTo(giaBan) > 0;
            BigDecimal giaVonCu = giaGocLaGiaNiemYetBanLe ? null : giaGocCu;

            // Tính giá vốn bình quân gia quyền di động (Moving Weighted Average Cost Method)
            // Công thức: Giá vốn mới = ((Tồn cũ * Giá vốn cũ) + (Số lượng nhập mới * Giá nhập mới)) / (Tồn cũ + Số lượng nhập mới)
            BigDecimal giaGocMoi;
            // Hàng tặng/khuyến mãi (giá nhập = 0) vẫn phải đưa vào bình quân, nếu không giá vốn bị phình lên
            if (giaNhap != null && giaNhap.compareTo(BigDecimal.ZERO) >= 0) {
                if (tonCu > 0 && giaVonCu != null && giaVonCu.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal tongGiaTriCu = giaVonCu.multiply(BigDecimal.valueOf(tonCu));
                    BigDecimal tongGiaTriNhap = giaNhap.multiply(BigDecimal.valueOf(soLuongNhap));
                    BigDecimal tongSoLuong = BigDecimal.valueOf(tonCu + soLuongNhap);
                    giaGocMoi = tongGiaTriCu.add(tongGiaTriNhap).divide(tongSoLuong, 0, RoundingMode.HALF_UP);
                } else {
                    giaGocMoi = giaNhap;
                }
            } else {
                giaGocMoi = giaVonCu != null ? giaVonCu : BigDecimal.ZERO;
            }

            // Cộng tồn kho + giá vốn bằng câu UPDATE nguyên tử (không ghi đè số lượng vừa bán song song)
            bienTheSanPhamRepository.nhapKhoAtomic(bienTheId, soLuongNhap, giaGocMoi);
            if (maVachBarcode != null && !maVachBarcode.isBlank()) {
                bienTheSanPhamRepository.ganBarcodeNeuTrong(bienTheId, maVachBarcode.trim());
            }
            log.info("Nhập kho SKU [{}]: Tồn cũ = {}, Nhập thêm = {}, Tồn mới = {} | Giá vốn cũ = {} đ, Giá nhập mới = {} đ -> Giá vốn BQ mới = {} đ",
                    bt.getMaSku(), tonCu, soLuongNhap, tonCu + soLuongNhap, giaGocCu, giaNhap, giaGocMoi);
        });
    }

    // =========================================================================
    // 4. THỐNG KÊ TỔNG QUAN NHẬP HÀNG
    // =========================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> layThongKeTongQuanNhapHang() {
        Map<String, Object> map = new HashMap<>();
        long tongPhieu = phieuNhapHangRepository.count();
        long phieuChoDuyet = phieuNhapHangRepository.countByTrangThai("CHO_NHAP");
        long phieuHoanTat = phieuNhapHangRepository.countByTrangThai("DA_NHAP");
        long phieuHuy = phieuNhapHangRepository.countByTrangThai("DA_HUY");
        BigDecimal tongTienNhap = phieuNhapHangRepository.tinhTongTienNhapKhoHoanTat();
        Long tongSoLuongNhap = phieuNhapHangRepository.tinhTongSoLuongNhapKhoHoanTat();

        map.put("tongPhieu", tongPhieu);
        map.put("tongPhieuNhap", tongPhieu);
        map.put("phieuChoDuyet", phieuChoDuyet);
        map.put("phieuHoanTat", phieuHoanTat);
        map.put("phieuHuy", phieuHuy);
        map.put("tongTienNhap", tongTienNhap != null ? tongTienNhap : BigDecimal.ZERO);
        map.put("tongSoLuongNhap", tongSoLuongNhap != null ? tongSoLuongNhap : 0L);
        map.put("tongNhaCungCap", nhaCungCapRepository.count());
        map.put("soSkuSapHetHang", bienTheSanPhamRepository.countBySoLuongLessThanEqual(10));
        return map;
    }
}
