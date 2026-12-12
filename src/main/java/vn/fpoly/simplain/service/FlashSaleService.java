package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.ChiTietFlashSaleFormItem;
import vn.fpoly.simplain.dto.TaoFlashSaleRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service xử lý nghiệp vụ Thiết lập khung giờ Flash Sale (US29 - Mod 6 / Bán hàng - Khoa).
 * - Tiêu chí 1: Đặt khung giờ Bắt đầu / Kết thúc.
 * - Tiêu chí 2: Gán giá sốc và giới hạn số lượng (so_luong_mo_ban) cho biến thể.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlashSaleService {

    private final FlashSaleRepository flashSaleRepository;
    private final ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    private final BienTheSanPhamRepository bienTheRepository;
    private final SanPhamRepository sanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final HinhAnhRepository hinhAnhRepository;
    private final DanhMucRepository danhMucRepository;

    /**
     * Lấy danh sách khung giờ Flash Sale có phân trang, tìm kiếm theo từ khóa và lọc trạng thái (US29).
     */
    @Transactional(readOnly = true)
    public Page<FlashSale> layDanhSachFlashSale(String tuKhoa, Boolean kichHoat, Pageable pageable) {
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        Page<FlashSale> page = flashSaleRepository.timKiemFlashSale(tuKhoaChuan, kichHoat, pageable);

        for (FlashSale fs : page.getContent()) {
            lamGiauThongTinFlashSale(fs);
        }
        return page;
    }

    /**
     * Lấy thông tin chi tiết một đợt Flash Sale theo ID kèm danh sách biến thể tham gia.
     */
    @Transactional(readOnly = true)
    public FlashSale layTheoId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID đợt Flash Sale không được để trống!");
        }
        FlashSale fs = flashSaleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt Flash Sale với ID: " + id));
        lamGiauThongTinFlashSale(fs);
        return fs;
    }

    /**
     * Chỉ lấy đợt Flash Sale thực sự ĐANG DIỄN RA trong khung giờ hiện tại (kichHoat = true và thoiGianBatDau <= now <= thoiGianKetThuc).
     * Tuyệt đối không fallback sang đợt đã hết hạn hoặc chưa đến giờ mở bán.
     */
    @Transactional(readOnly = true)
    public FlashSale layFlashSaleHienTai() {
        LocalDateTime now = LocalDateTime.now();
        List<FlashSale> dsDangChay = flashSaleRepository.timFlashSaleDangDienRa(now);
        if (!dsDangChay.isEmpty()) {
            FlashSale fs = dsDangChay.get(0);
            lamGiauThongTinFlashSale(fs);
            return fs;
        }
        return null;
    }

    /**
     * Tìm chi tiết Flash Sale đang áp dụng (trong khung giờ và còn suất mở bán) cho 1 biến thể SKU cụ thể (US29).
     */
    @Transactional(readOnly = true)
    public Optional<ChiTietFlashSale> timChiTietFlashSaleDangApDungCuaBienThe(Long bienTheId) {
        if (bienTheId == null) return Optional.empty();
        List<ChiTietFlashSale> list = chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, LocalDateTime.now());
        for (ChiTietFlashSale ct : list) {
            int daBan = ct.getSoLuongDaBan() != null ? ct.getSoLuongDaBan() : 0;
            int moBan = ct.getSoLuongMoBan() != null ? ct.getSoLuongMoBan() : 0;
            if (daBan >= moBan) {
                continue;
            }
            BienTheSanPham bt = bienTheRepository.findById(bienTheId).orElse(null);
            if (bt != null) {
                ct.setBienTheSanPham(bt);
                ct.setMaSku(bt.getMaSku());
                ct.setGiaBanGoc(bt.getGiaBan());
                ct.setMaSanPhamId(bt.getMaSanPhamId());
            }
            return Optional.of(ct);
        }

        // Giá Flash Sale chỉ áp dụng trong khung giờ đang diễn ra (không lấy đợt đã hết hạn / chưa bắt đầu)
        return Optional.empty();
    }

    /**
     * Lấy Map biến thể ID -> ChiTietFlashSale của các đợt Flash Sale ĐANG DIỄN RA trong khung giờ (US29).
     */
    @Transactional(readOnly = true)
    public Map<Long, ChiTietFlashSale> layMapFlashSaleHienTaiTheoBienTheId() {
        Map<Long, ChiTietFlashSale> map = new HashMap<>();
        List<ChiTietFlashSale> list = chiTietFlashSaleRepository.timTatCaChiTietFlashSaleDangApDung(LocalDateTime.now());
        if (list.isEmpty()) {
            return map;
        }
        Set<Long> btIds = list.stream().map(ChiTietFlashSale::getMaBienTheId).collect(Collectors.toSet());
        Map<Long, BienTheSanPham> mapBt = bienTheRepository.findAllById(btIds).stream()
                .collect(Collectors.toMap(BienTheSanPham::getId, bt -> bt, (a, b) -> a));
        for (ChiTietFlashSale ct : list) {
            BienTheSanPham bt = mapBt.get(ct.getMaBienTheId());
            if (bt != null) {
                ct.setBienTheSanPham(bt);
                ct.setMaSku(bt.getMaSku());
                ct.setGiaBanGoc(bt.getGiaBan());
                ct.setMaSanPhamId(bt.getMaSanPhamId());
            }
            map.putIfAbsent(ct.getMaBienTheId(), ct);
        }

        return map;
    }

    /**
     * Ghi nhận số lượng đã bán của biến thể trong đợt Flash Sale một cách nguyên tử, chặn vượt quá số lượng mở bán (US29).
     */
    @Transactional
    public void ghiNhanBanFlashSale(Long bienTheId, int soLuong) {
        if (bienTheId == null || soLuong <= 0) return;
        List<ChiTietFlashSale> list = chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, LocalDateTime.now());
        if (list.isEmpty()) {
            return;
        }
        ChiTietFlashSale ct = list.get(0);
        int updated = chiTietFlashSaleRepository.tangSoLuongDaBanAtomic(ct.getId(), soLuong);
        if (updated == 0) {
            int daBan = ct.getSoLuongDaBan() != null ? ct.getSoLuongDaBan() : 0;
            int moBan = ct.getSoLuongMoBan() != null ? ct.getSoLuongMoBan() : 0;
            int conLai = Math.max(0, moBan - daBan);
            throw new IllegalStateException("Sản phẩm Flash Sale chỉ còn " + conLai + " suất ưu đãi, không đủ cho số lượng " + soLuong + "!");
        }
        log.info("Đã cập nhật nguyên tử số lượng đã bán Flash Sale cho biến thể ID [{}]: +{}", bienTheId, soLuong);
    }

    /**
     * Hoàn lại suất mở bán Flash Sale (giảm soLuongDaBan) khi trả hàng về kho còn bán được.
     */
    @Transactional
    public boolean hoanSuatBanFlashSale(Long bienTheId, int soLuong, BigDecimal donGia, LocalDateTime thoiDiemDat) {
        if (bienTheId == null || soLuong <= 0) {
            return false;
        }

        ChiTietFlashSale target = null;

        if (thoiDiemDat != null) {
            target = chonChiTietFlashSalePhuHop(
                    chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, thoiDiemDat),
                    donGia, true);
        }

        if (target == null) {
            target = chonChiTietFlashSalePhuHop(
                    chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, LocalDateTime.now()),
                    donGia, true);
        }

        if (target == null) {
            List<ChiTietFlashSale> allEntries = chiTietFlashSaleRepository.findByMaBienTheId(bienTheId);
            if (!allEntries.isEmpty()) {
                List<ChiTietFlashSale> matchedByPrice = (donGia != null)
                        ? allEntries.stream()
                                .filter(c -> c.getGiaFlashSale() != null && c.getGiaFlashSale().compareTo(donGia) == 0)
                                .toList()
                        : Collections.emptyList();

                List<ChiTietFlashSale> candidates = !matchedByPrice.isEmpty() ? matchedByPrice : allEntries;
                if (thoiDiemDat != null) {
                    target = candidates.stream()
                            .filter(c -> {
                                FlashSale fs = c.getFlashSale();
                                return fs != null && fs.getThoiGianBatDau() != null && fs.getThoiGianKetThuc() != null
                                        && !thoiDiemDat.isBefore(fs.getThoiGianBatDau())
                                        && !thoiDiemDat.isAfter(fs.getThoiGianKetThuc());
                            })
                            .max(Comparator.comparing(ChiTietFlashSale::getId))
                            .orElse(null);
                }
                if (target == null) {
                    target = candidates.stream()
                            .filter(c -> c.getSoLuongDaBan() != null && c.getSoLuongDaBan() > 0)
                            .max(Comparator.comparing(ChiTietFlashSale::getId))
                            .orElse(null);
                }
                if (target == null && !matchedByPrice.isEmpty()) {
                    target = matchedByPrice.stream()
                            .max(Comparator.comparing(ChiTietFlashSale::getId))
                            .orElse(null);
                }
            }
        }

        if (target == null) {
            log.warn("Không tìm thấy chi tiết Flash Sale phù hợp để hoàn {} suất cho biến thể ID [{}]", soLuong, bienTheId);
            return false;
        }

        int updated = chiTietFlashSaleRepository.giamSoLuongDaBanAtomic(target.getId(), soLuong);
        if (updated > 0) {
            log.info("Đã hoàn nguyên tử {} suất Flash Sale cho chiTietFlashSale ID [{}], biến thể ID [{}]",
                    soLuong, target.getId(), bienTheId);
            return true;
        }
        return false;
    }

    /**
     * Hoàn lại suất mở bán Flash Sale khi hủy / giao thất bại đơn hàng, CHỈ khi đơn giá mua khớp đúng giá Flash Sale
     * (tránh trừ nhầm lượt bán Flash Sale đối với món mua theo giá thường hoặc trong gói combo).
     */
    @Transactional
    public boolean hoanSuatBanFlashSaleNeuKhopGia(Long bienTheId, int soLuong, BigDecimal donGia, LocalDateTime thoiDiemDat) {
        if (bienTheId == null || soLuong <= 0 || donGia == null) {
            return false;
        }

        ChiTietFlashSale target = null;

        if (thoiDiemDat != null) {
            target = chonChiTietFlashSalePhuHop(
                    chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, thoiDiemDat),
                    donGia, false);
        }

        if (target == null) {
            target = chonChiTietFlashSalePhuHop(
                    chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(bienTheId, LocalDateTime.now()),
                    donGia, false);
        }

        if (target == null) {
            List<ChiTietFlashSale> matchedByPrice = chiTietFlashSaleRepository.findByMaBienTheId(bienTheId).stream()
                    .filter(c -> c.getGiaFlashSale() != null && c.getGiaFlashSale().compareTo(donGia) == 0)
                    .toList();
            if (!matchedByPrice.isEmpty()) {
                if (thoiDiemDat != null) {
                    target = matchedByPrice.stream()
                            .filter(c -> {
                                FlashSale fs = c.getFlashSale();
                                return fs != null && fs.getThoiGianBatDau() != null && fs.getThoiGianKetThuc() != null
                                        && !thoiDiemDat.isBefore(fs.getThoiGianBatDau())
                                        && !thoiDiemDat.isAfter(fs.getThoiGianKetThuc());
                            })
                            .sorted(Comparator.comparingInt((ChiTietFlashSale c) -> (c.getSoLuongDaBan() != null && c.getSoLuongDaBan() > 0) ? 1 : 0)
                                    .reversed()
                                    .thenComparing(ChiTietFlashSale::getId, Comparator.reverseOrder()))
                            .findFirst()
                            .orElse(null);
                }
                if (target == null) {
                    target = matchedByPrice.stream()
                            .filter(c -> c.getSoLuongDaBan() != null && c.getSoLuongDaBan() > 0)
                            .max(Comparator.comparing(ChiTietFlashSale::getId))
                            .orElse(null);
                }
            }
        }

        if (target == null) {
            return false;
        }

        int updated = chiTietFlashSaleRepository.giamSoLuongDaBanAtomic(target.getId(), soLuong);
        if (updated > 0) {
            log.info("Đã hoàn nguyên tử {} suất Flash Sale (khớp giá {}) cho chiTietFlashSale ID [{}], biến thể ID [{}]",
                    soLuong, donGia, target.getId(), bienTheId);
            return true;
        }
        return false;
    }

    private ChiTietFlashSale chonChiTietFlashSalePhuHop(List<ChiTietFlashSale> ds, BigDecimal donGia, boolean fallbackFirst) {
        if (ds == null || ds.isEmpty()) {
            return null;
        }
        if (donGia != null) {
            Optional<ChiTietFlashSale> matched = ds.stream()
                    .filter(c -> c.getGiaFlashSale() != null && c.getGiaFlashSale().compareTo(donGia) == 0)
                    .findFirst();
            if (matched.isPresent()) {
                return matched.get();
            }
        }
        return fallbackFirst ? ds.get(0) : null;
    }

    /**
     * Tạo mới đợt Flash Sale và gán biến thể SKU (US29 - Tiêu chí 1 & 2).
     */
    @Transactional
    public FlashSale taoMoi(TaoFlashSaleRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu tạo Flash Sale không được để trống!");
        }
        chuanHoaDuLieu(req);
        validateNghiepVu(req, null, Collections.emptyMap());

        FlashSale fs = FlashSale.builder()
                .tieuDe(req.getTieuDe())
                .thoiGianBatDau(req.getThoiGianBatDau())
                .thoiGianKetThuc(req.getThoiGianKetThuc())
                .kichHoat(req.getKichHoat() != null ? req.getKichHoat() : true)
                .build();

        fs = flashSaleRepository.saveAndFlush(fs);

        luuDanhSachChiTietFlashSale(fs.getId(), req.getDanhSachChiTiet(), Collections.emptyMap());
        lamGiauThongTinFlashSale(fs);
        log.info("Admin đã tạo mới đợt Flash Sale ID [{}] - '{}' với {} biến thể thành công",
                fs.getId(), fs.getTieuDe(), fs.getDanhSachChiTiet().size());
        return fs;
    }

    /**
     * Cập nhật đợt Flash Sale và đồng bộ lại danh sách biến thể SKU (US29).
     */
    @Transactional
    public FlashSale capNhat(Long id, TaoFlashSaleRequest req) {
        if (id == null) {
            throw new IllegalArgumentException("ID đợt Flash Sale không được để trống!");
        }
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật Flash Sale không được để trống!");
        }
        chuanHoaDuLieu(req);
        req.setId(id);

        FlashSale fs = flashSaleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt Flash Sale ID: " + id));

        // Lưu giữ số lượng đã bán trước đó để kiểm tra soLuongMoBan >= soLuongDaBan
        Map<Long, Integer> mapSoLuongDaBan = chiTietFlashSaleRepository.findByMaFlashSaleId(id).stream()
                .collect(Collectors.toMap(ChiTietFlashSale::getMaBienTheId,
                        ct -> ct.getSoLuongDaBan() != null ? ct.getSoLuongDaBan() : 0,
                        (a, b) -> a));

        validateNghiepVu(req, id, mapSoLuongDaBan);

        fs.setTieuDe(req.getTieuDe());
        fs.setThoiGianBatDau(req.getThoiGianBatDau());
        fs.setThoiGianKetThuc(req.getThoiGianKetThuc());
        fs.setKichHoat(req.getKichHoat() != null ? req.getKichHoat() : true);
        fs = flashSaleRepository.saveAndFlush(fs);

        chiTietFlashSaleRepository.xoaTheoMaFlashSaleId(id);
        chiTietFlashSaleRepository.flush();

        luuDanhSachChiTietFlashSale(id, req.getDanhSachChiTiet(), mapSoLuongDaBan);
        log.info("Admin đã cập nhật thành công đợt Flash Sale ID [{}] - '{}'", id, fs.getTieuDe());
        return fs;
    }

    /**
     * Bật / Tắt trạng thái kích hoạt của đợt Flash Sale (kiểm tra chồng chéo khung giờ khi bật lại).
     */
    @Transactional
    public boolean toggleKichHoat(Long id) {
        FlashSale fs = layTheoId(id);
        boolean trangThaiMoi = !Boolean.TRUE.equals(fs.getKichHoat());
        if (trangThaiMoi) {
            List<FlashSale> chongCheo = flashSaleRepository.timKhungGioChongCheo(
                    fs.getThoiGianBatDau(), fs.getThoiGianKetThuc(), fs.getId());
            if (!chongCheo.isEmpty()) {
                FlashSale trung = chongCheo.get(0);
                throw new IllegalArgumentException("Không thể bật đợt Flash Sale này vì khung giờ bị chồng chéo với đợt ["
                        + trung.getTieuDe() + "] (" + trung.getThoiGianBatDau() + " ~ " + trung.getThoiGianKetThuc() + ") đang hoạt động!");
            }
        }
        fs.setKichHoat(trangThaiMoi);
        flashSaleRepository.save(fs);
        log.info("Đã đổi trạng thái kích hoạt Flash Sale ID [{}] sang: {}", id, trangThaiMoi);
        return trangThaiMoi;
    }

    /**
     * Xóa đợt Flash Sale và các biến thể tham gia.
     */
    @Transactional
    public void xoa(Long id) {
        FlashSale fs = layTheoId(id);
        chiTietFlashSaleRepository.xoaTheoMaFlashSaleId(id);
        flashSaleRepository.delete(fs);
        log.info("Đã xóa hoàn toàn đợt Flash Sale ID [{}] - '{}'", id, fs.getTieuDe());
    }

    /**
     * Lấy danh sách tất cả biến thể SKU khả dụng để Admin chọn đưa vào Flash Sale (tồn kho > 0, đang kích hoạt).
     */
    @Transactional(readOnly = true)
    public List<ChiTietFlashSaleFormItem> layDanhSachBienTheKhaDungChoFlashSale() {
        List<BienTheSanPham> danhSachBienThe = bienTheRepository.findAll().stream()
                .filter(b -> Boolean.TRUE.equals(b.getKichHoat()) && b.getSoLuong() != null && b.getSoLuong() > 0)
                .sorted(Comparator.comparing(BienTheSanPham::getId).reversed())
                .collect(Collectors.toList());

        Map<Long, SanPham> mapSanPham = sanPhamRepository.findAll().stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));
        Map<Long, MauSac> mapMauSac = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKichThuoc = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));

        List<ChiTietFlashSaleFormItem> result = new ArrayList<>();
        for (BienTheSanPham bt : danhSachBienThe) {
            SanPham sp = mapSanPham.get(bt.getMaSanPhamId());
            MauSac ms = mapMauSac.get(bt.getMaMauSacId());
            KichThuoc kt = mapKichThuoc.get(bt.getMaKichThuocId());

            String anhUrl = "/images/tam/san-pham.jpg";
            List<HinhAnh> anhBienThe = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt.getId());
            if (!anhBienThe.isEmpty() && anhBienThe.get(0).getDuongDanAnh() != null) {
                anhUrl = anhBienThe.get(0).getDuongDanAnh();
            } else if (sp != null) {
                List<HinhAnh> anhSp = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sp.getId());
                if (!anhSp.isEmpty() && anhSp.get(0).getDuongDanAnh() != null) {
                    anhUrl = anhSp.get(0).getDuongDanAnh();
                }
            }

            // Gợi ý giá sốc mặc định: giảm 20% so với giá bán
            BigDecimal giaBanGoc = bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO;
            BigDecimal giaGoiY = giaBanGoc.multiply(new BigDecimal("0.8")).setScale(0, java.math.RoundingMode.HALF_UP);
            if (giaGoiY.compareTo(new BigDecimal("1000")) < 0) {
                giaGoiY = giaBanGoc;
            }

            result.add(ChiTietFlashSaleFormItem.builder()
                    .maBienTheId(bt.getId())
                    .maSku(bt.getMaSku())
                    .tenSanPham(sp != null ? sp.getTenSanPham() : "Sản phẩm #" + bt.getMaSanPhamId())
                    .tenMauSac(ms != null ? ms.getTenMau() : "")
                    .maMauHex(ms != null ? ms.getMaMau() : "")
                    .tenKichThuoc(formatTenKichThuocNganGon(kt))
                    .giaBanGoc(giaBanGoc)
                    .giaVon(bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO)
                    .giaFlashSale(giaGoiY)
                    .tonKhoHienTai(bt.getSoLuong() != null ? bt.getSoLuong() : 0)
                    .soLuongMoBan(Math.min(bt.getSoLuong() != null ? bt.getSoLuong() : 0, 10))
                    .soLuongDaBan(0)
                    .anhDaiDienUrl(anhUrl)
                    .build());
        }
        return result;
    }

    /**
     * Lấy thông tin 1 biến thể SKU theo ID để phục vụ AJAX add row vào bảng Flash Sale.
     */
    @Transactional(readOnly = true)
    public ChiTietFlashSaleFormItem layThongTinBienTheItem(Long bienTheId) {
        BienTheSanPham bt = bienTheRepository.findById(bienTheId)
                .orElseThrow(() -> new IllegalArgumentException("Biến thể ID " + bienTheId + " không tồn tại!"));

        SanPham sp = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
        MauSac ms = mauSacRepository.findById(bt.getMaMauSacId()).orElse(null);
        KichThuoc kt = kichThuocRepository.findById(bt.getMaKichThuocId()).orElse(null);

        String anhUrl = "/images/tam/san-pham.jpg";
        List<HinhAnh> anhBienThe = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt.getId());
        if (!anhBienThe.isEmpty() && anhBienThe.get(0).getDuongDanAnh() != null) {
            anhUrl = anhBienThe.get(0).getDuongDanAnh();
        } else if (sp != null) {
            List<HinhAnh> anhSp = hinhAnhRepository.findByMaSanPhamIdAndMaBienTheIdIsNullOrderByLaAnhDaiDienDescThuTuAscIdAsc(sp.getId());
            if (!anhSp.isEmpty() && anhSp.get(0).getDuongDanAnh() != null) {
                anhUrl = anhSp.get(0).getDuongDanAnh();
            }
        }

        BigDecimal giaBanGoc = bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO;
        BigDecimal giaGoiY = giaBanGoc.multiply(new BigDecimal("0.8")).setScale(0, java.math.RoundingMode.HALF_UP);
        if (giaGoiY.compareTo(new BigDecimal("1000")) < 0) {
            giaGoiY = giaBanGoc;
        }

        return ChiTietFlashSaleFormItem.builder()
                .maBienTheId(bt.getId())
                .maSku(bt.getMaSku())
                .tenSanPham(sp != null ? sp.getTenSanPham() : "Sản phẩm #" + bt.getMaSanPhamId())
                .tenMauSac(ms != null ? ms.getTenMau() : "")
                .maMauHex(ms != null ? ms.getMaMau() : "")
                .tenKichThuoc(formatTenKichThuocNganGon(kt))
                .giaBanGoc(giaBanGoc)
                .giaVon(bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO)
                .giaFlashSale(giaGoiY)
                .tonKhoHienTai(bt.getSoLuong() != null ? bt.getSoLuong() : 0)
                .soLuongMoBan(Math.min(bt.getSoLuong() != null ? bt.getSoLuong() : 0, 10))
                .soLuongDaBan(0)
                .anhDaiDienUrl(anhUrl)
                .build();
    }

    /**
     * Tìm kiếm và lọc biến thể SKU kiểu POS cho màn hình Thiết lập Flash Sale.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> timKiemBienTheChoFlashSale(
            String tuKhoa,
            Long maDanhMucId,
            Long maMauSacId,
            Long maKichThuocId,
            BigDecimal giaTu,
            BigDecimal giaDen,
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

        Comparator<HinhAnh> thuTuAnh = Comparator
                .comparing(HinhAnh::getLaAnhDaiDien, Comparator.nullsLast(Comparator.<Boolean>reverseOrder()))
                .thenComparing(HinhAnh::getThuTu, Comparator.nullsFirst(Comparator.<Integer>naturalOrder()))
                .thenComparing(HinhAnh::getId, Comparator.nullsFirst(Comparator.<Long>naturalOrder()));
        Map<Long, String> mapAnhTheoBienThe = new HashMap<>();
        Map<Long, String> mapAnhTheoSanPham = new HashMap<>();
        hinhAnhRepository.findAll().stream().sorted(thuTuAnh)
                .filter(h -> h.getDuongDanAnh() != null && !h.getDuongDanAnh().isBlank())
                .forEach(h -> {
                    if (h.getMaBienTheId() != null) {
                        mapAnhTheoBienThe.putIfAbsent(h.getMaBienTheId(), h.getDuongDanAnh());
                    }
                    if (h.getMaSanPhamId() != null && h.getMaBienTheId() == null) {
                        mapAnhTheoSanPham.putIfAbsent(h.getMaSanPhamId(), h.getDuongDanAnh());
                    }
                });

        final Set<Long> finalDmFilter = dmFilter;
        List<BienTheSanPham> dsLoc = bienTheRepository.findAll().stream()
                .filter(bt -> Boolean.TRUE.equals(bt.getKichHoat()) && bt.getSoLuong() != null && bt.getSoLuong() > 0)
                .filter(bt -> {
                    SanPham sp = mapSp.get(bt.getMaSanPhamId());
                    if (sp == null || Boolean.FALSE.equals(sp.getKichHoat())) {
                        return false;
                    }
                    if (finalDmFilter != null && (sp.getMaDanhMucId() == null || !finalDmFilter.contains(sp.getMaDanhMucId()))) {
                        return false;
                    }
                    if (maMauSacId != null && !Objects.equals(bt.getMaMauSacId(), maMauSacId)) {
                        return false;
                    }
                    if (maKichThuocId != null && !Objects.equals(bt.getMaKichThuocId(), maKichThuocId)) {
                        return false;
                    }
                    BigDecimal giaBan = bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO;
                    if (giaTu != null && giaBan.compareTo(giaTu) < 0) {
                        return false;
                    }
                    if (giaDen != null && giaBan.compareTo(giaDen) > 0) {
                        return false;
                    }
                    int sl = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
                    switch (tonKhoFilter) {
                        case "SAP_HET":
                            if (sl <= 0 || sl > 10) return false;
                            break;
                        case "TU_10":
                            if (sl < 10) return false;
                            break;
                        case "CON_NHIEU":
                            if (sl < 20) return false;
                            break;
                        default:
                            break;
                    }
                    if (!kwNorm.isEmpty()) {
                        MauSac ms = mapMs.get(bt.getMaMauSacId());
                        KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
                        DanhMuc dm = sp.getMaDanhMucId() != null ? mapDm.get(sp.getMaDanhMucId()) : null;
                        String combined = String.join(" ",
                                sp.getTenSanPham() != null ? sp.getTenSanPham() : "",
                                sp.getMaSanPham() != null ? sp.getMaSanPham() : "",
                                bt.getMaSku() != null ? bt.getMaSku() : "",
                                bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : "",
                                dm != null && dm.getTenDanhMuc() != null ? dm.getTenDanhMuc() : "",
                                ms != null && ms.getTenMau() != null ? ms.getTenMau() : "",
                                kt != null && kt.getMaKichThuoc() != null ? kt.getMaKichThuoc() : "",
                                kt != null && kt.getTenKichThuoc() != null ? kt.getTenKichThuoc() : "");
                        if (!chuanHoaTimKiem(combined).contains(kwNorm)) {
                            return false;
                        }
                    }
                    return true;
                })
                .sorted(Comparator.comparing(BienTheSanPham::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        List<Map<String, Object>> result = new ArrayList<>(dsLoc.size());
        for (BienTheSanPham bt : dsLoc) {
            SanPham sp = mapSp.get(bt.getMaSanPhamId());
            MauSac ms = mapMs.get(bt.getMaMauSacId());
            KichThuoc kt = mapKt.get(bt.getMaKichThuocId());
            DanhMuc dm = (sp != null && sp.getMaDanhMucId() != null) ? mapDm.get(sp.getMaDanhMucId()) : null;

            String anhUrl = mapAnhTheoBienThe.get(bt.getId());
            if ((anhUrl == null || anhUrl.isBlank()) && sp != null) {
                anhUrl = mapAnhTheoSanPham.get(sp.getId());
            }
            if (anhUrl == null || anhUrl.isBlank()) {
                anhUrl = "/images/tam/san-pham.jpg";
            }

            BigDecimal giaBanGoc = bt.getGiaBan() != null ? bt.getGiaBan() : BigDecimal.ZERO;
            BigDecimal giaGoiY = giaBanGoc.multiply(new BigDecimal("0.8")).setScale(0, java.math.RoundingMode.HALF_UP);
            if (giaGoiY.compareTo(new BigDecimal("1000")) < 0) {
                giaGoiY = giaBanGoc;
            }
            int ton = bt.getSoLuong() != null ? bt.getSoLuong() : 0;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("maBienTheId", bt.getId());
            item.put("maSanPhamId", bt.getMaSanPhamId());
            item.put("maMauSacId", bt.getMaMauSacId());
            item.put("maKichThuocId", bt.getMaKichThuocId());
            item.put("maSku", bt.getMaSku());
            item.put("maVach", bt.getMaVachBarcode() != null ? bt.getMaVachBarcode() : bt.getMaSku());
            item.put("tenSanPham", sp != null ? sp.getTenSanPham() : "Sản phẩm #" + bt.getMaSanPhamId());
            item.put("maSanPham", sp != null ? sp.getMaSanPham() : "");
            item.put("tenDanhMuc", dm != null ? dm.getTenDanhMuc() : "");
            item.put("tenMauSac", ms != null ? ms.getTenMau() : "");
            item.put("maMauHex", ms != null ? ms.getMaMau() : "");
            item.put("tenKichThuoc", formatTenKichThuocNganGon(kt));
            item.put("giaBanGoc", giaBanGoc);
            item.put("giaVon", bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO);
            item.put("giaFlashSale", giaGoiY);
            item.put("tonKhoHienTai", ton);
            item.put("soLuongMoBan", Math.min(ton, 10));
            item.put("anhDaiDienUrl", anhUrl);
            result.add(item);
        }
        return result;
    }

    private String chuanHoaTimKiem(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    // =========================================================================
    // PRIVATE HELPER METHODS & BUSINESS VALIDATIONS
    // =========================================================================

    private void chuanHoaDuLieu(TaoFlashSaleRequest req) {
        if (req.getTieuDe() != null) {
            req.setTieuDe(req.getTieuDe().trim());
        }
    }

    private void validateNghiepVu(TaoFlashSaleRequest req, Long excludeId, Map<Long, Integer> mapSoLuongDaBan) {
        // 1. Tiêu chí 1: Đặt khung giờ Bắt đầu / Kết thúc
        if (req.getThoiGianBatDau() == null) {
            throw new IllegalArgumentException("Thời gian bắt đầu đợt Flash Sale không được để trống!");
        }
        if (req.getThoiGianKetThuc() == null) {
            throw new IllegalArgumentException("Thời gian kết thúc đợt Flash Sale không được để trống!");
        }
        if (!req.getThoiGianKetThuc().isAfter(req.getThoiGianBatDau())) {
            throw new IllegalArgumentException("Thời gian kết thúc đợt Flash Sale phải diễn ra sau thời gian bắt đầu!");
        }

        // Kiểm tra chồng chéo khung giờ Flash Sale
        if (Boolean.TRUE.equals(req.getKichHoat())) {
            List<FlashSale> chongCheo = flashSaleRepository.timKhungGioChongCheo(
                    req.getThoiGianBatDau(), req.getThoiGianKetThuc(), excludeId);
            if (!chongCheo.isEmpty()) {
                FlashSale trung = chongCheo.get(0);
                throw new IllegalArgumentException("Khung giờ Flash Sale bị chồng chéo với đợt ["
                        + trung.getTieuDe() + "] (" + trung.getThoiGianBatDau() + " ~ " + trung.getThoiGianKetThuc() + ") đang hoạt động!");
            }
        }

        // 2. Tiêu chí 2: Gán giá sốc và giới hạn số lượng (so_luong_mo_ban) cho biến thể
        if (req.getDanhSachChiTiet() == null || req.getDanhSachChiTiet().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 biến thể sản phẩm tham gia đợt Flash Sale!");
        }

        Set<Long> setBienTheId = new HashSet<>();
        for (ChiTietFlashSaleFormItem item : req.getDanhSachChiTiet()) {
            if (item.getMaBienTheId() == null) {
                throw new IllegalArgumentException("Biến thể sản phẩm không hợp lệ!");
            }
            if (!setBienTheId.add(item.getMaBienTheId())) {
                throw new IllegalArgumentException("Biến thể SKU ID [" + item.getMaBienTheId() + "] bị thêm lặp lại nhiều lần trong cùng một đợt Flash Sale!");
            }

            BienTheSanPham bt = bienTheRepository.findById(item.getMaBienTheId())
                    .orElseThrow(() -> new IllegalArgumentException("Biến thể SKU ID [" + item.getMaBienTheId() + "] không tồn tại trên hệ thống!"));

            // Kiểm tra giá sốc Flash Sale
            if (item.getGiaFlashSale() == null || item.getGiaFlashSale().compareTo(new BigDecimal("1000")) < 0) {
                throw new IllegalArgumentException("Giá Flash Sale của biến thể [" + bt.getMaSku() + "] phải từ 1.000 VNĐ trở lên!");
            }
            if (bt.getGiaBan() != null && item.getGiaFlashSale().compareTo(bt.getGiaBan()) >= 0) {
                throw new IllegalArgumentException("Giá sốc Flash Sale của biến thể [" + bt.getMaSku() + "] ("
                        + String.format("%,.0f", item.getGiaFlashSale()) + " đ) phải nhỏ hơn giá bán thường ("
                        + String.format("%,.0f", bt.getGiaBan()) + " đ)!");
            }

            // Kiểm tra giới hạn số lượng mở bán (so_luong_mo_ban)
            if (item.getSoLuongMoBan() == null || item.getSoLuongMoBan() < 1) {
                throw new IllegalArgumentException("Số lượng mở bán của biến thể [" + bt.getMaSku() + "] phải từ 1 sản phẩm trở lên!");
            }
            int daBanHienTai = mapSoLuongDaBan != null ? mapSoLuongDaBan.getOrDefault(item.getMaBienTheId(), 0) : 0;
            if (item.getSoLuongMoBan() < daBanHienTai) {
                throw new IllegalArgumentException("Số lượng mở bán của biến thể [" + bt.getMaSku() + "] ("
                        + item.getSoLuongMoBan() + ") không được nhỏ hơn số lượng đã bán (" + daBanHienTai + ")!");
            }
            int tonKho = bt.getSoLuong() != null ? bt.getSoLuong() : 0;
            if (item.getSoLuongMoBan() > tonKho + daBanHienTai) {
                throw new IllegalArgumentException("Số lượng mở bán của biến thể [" + bt.getMaSku() + "] ("
                        + item.getSoLuongMoBan() + ") không được vượt quá số lượng tồn kho khả dụng hiện tại (" + tonKho + ")!");
            }
        }
    }

    private void luuDanhSachChiTietFlashSale(Long flashSaleId, List<ChiTietFlashSaleFormItem> items, Map<Long, Integer> mapDaBan) {
        if (items == null || items.isEmpty()) return;

        for (ChiTietFlashSaleFormItem item : items) {
            int daBan = mapDaBan.getOrDefault(item.getMaBienTheId(), item.getSoLuongDaBan() != null ? item.getSoLuongDaBan() : 0);
            ChiTietFlashSale ct = ChiTietFlashSale.builder()
                    .maFlashSaleId(flashSaleId)
                    .maBienTheId(item.getMaBienTheId())
                    .giaFlashSale(item.getGiaFlashSale())
                    .soLuongMoBan(item.getSoLuongMoBan())
                    .soLuongDaBan(daBan)
                    .build();
            chiTietFlashSaleRepository.save(ct);
        }
        chiTietFlashSaleRepository.flush();
    }

    private void lamGiauThongTinFlashSale(FlashSale fs) {
        List<ChiTietFlashSale> chiTiets = chiTietFlashSaleRepository.findByMaFlashSaleId(fs.getId());

        if (chiTiets.isEmpty()) {
            fs.setDanhSachChiTiet(chiTiets);
            return;
        }

        Set<Long> bienTheIds = chiTiets.stream().map(ChiTietFlashSale::getMaBienTheId).collect(Collectors.toSet());
        Map<Long, BienTheSanPham> mapBienThe = bienTheRepository.findAllById(bienTheIds).stream()
                .collect(Collectors.toMap(BienTheSanPham::getId, bt -> bt, (a, b) -> a));

        Set<Long> sanPhamIds = mapBienThe.values().stream().map(BienTheSanPham::getMaSanPhamId).collect(Collectors.toSet());
        Map<Long, SanPham> mapSanPham = sanPhamRepository.findAllById(sanPhamIds).stream()
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));

        Map<Long, MauSac> mapMauSac = mauSacRepository.findAll().stream()
                .collect(Collectors.toMap(MauSac::getId, ms -> ms, (a, b) -> a));
        Map<Long, KichThuoc> mapKichThuoc = kichThuocRepository.findAll().stream()
                .collect(Collectors.toMap(KichThuoc::getId, kt -> kt, (a, b) -> a));

        // Ảnh của mọi biến thể / sản phẩm trong đợt: 2 truy vấn thay vì 1-2 truy vấn cho mỗi dòng
        Comparator<HinhAnh> thuTuAnh = Comparator
                .comparing(HinhAnh::getLaAnhDaiDien, Comparator.nullsLast(Comparator.<Boolean>reverseOrder()))
                .thenComparing(HinhAnh::getThuTu, Comparator.nullsFirst(Comparator.<Integer>naturalOrder()))
                .thenComparing(HinhAnh::getId, Comparator.nullsFirst(Comparator.<Long>naturalOrder()));
        Map<Long, String> anhDauTheoBienThe = new HashMap<>();
        hinhAnhRepository.findByMaBienTheIdIn(mapBienThe.keySet()).stream().sorted(thuTuAnh)
                .filter(h -> h.getDuongDanAnh() != null)
                .forEach(h -> anhDauTheoBienThe.putIfAbsent(h.getMaBienTheId(), h.getDuongDanAnh()));
        Map<Long, String> anhDauTheoSanPham = new HashMap<>();
        if (!sanPhamIds.isEmpty()) {
            hinhAnhRepository.findByMaSanPhamIdIn(sanPhamIds).stream()
                    .filter(h -> h.getMaBienTheId() == null)
                    .sorted(thuTuAnh)
                    .filter(h -> h.getDuongDanAnh() != null)
                    .forEach(h -> anhDauTheoSanPham.putIfAbsent(h.getMaSanPhamId(), h.getDuongDanAnh()));
        }

        for (ChiTietFlashSale ct : chiTiets) {
            BienTheSanPham bt = mapBienThe.get(ct.getMaBienTheId());
            if (bt != null) {
                ct.setBienTheSanPham(bt);
                ct.setMaSku(bt.getMaSku());
                ct.setGiaBanGoc(bt.getGiaBan());
                ct.setGiaVon(bt.getGiaGoc() != null ? bt.getGiaGoc() : BigDecimal.ZERO);
                ct.setTonKhoHienTai(bt.getSoLuong());
                ct.setMaSanPhamId(bt.getMaSanPhamId());

                SanPham sp = mapSanPham.get(bt.getMaSanPhamId());
                if (sp != null) {
                    ct.setTenSanPham(sp.getTenSanPham());
                }

                MauSac ms = mapMauSac.get(bt.getMaMauSacId());
                if (ms != null) {
                    ct.setTenMauSac(ms.getTenMau());
                    ct.setMaMauHex(ms.getMaMau());
                }

                KichThuoc kt = mapKichThuoc.get(bt.getMaKichThuocId());
                if (kt != null) {
                    ct.setTenKichThuoc(formatTenKichThuocNganGon(kt));
                }

                if (anhDauTheoBienThe.containsKey(bt.getId())) {
                    ct.setAnhDaiDienUrl(anhDauTheoBienThe.get(bt.getId()));
                } else if (sp != null && anhDauTheoSanPham.containsKey(sp.getId())) {
                    ct.setAnhDaiDienUrl(anhDauTheoSanPham.get(sp.getId()));
                }
            }
        }

        fs.setDanhSachChiTiet(chiTiets);
    }

    private String formatTenKichThuocNganGon(KichThuoc kt) {
        if (kt == null) return "";
        if (kt.getMaKichThuoc() != null && !kt.getMaKichThuoc().isBlank()) {
            return kt.getMaKichThuoc().trim();
        }
        if (kt.getTenKichThuoc() != null) {
            return kt.getTenKichThuoc().replaceAll("\\s*\\([^)]*\\)", "").replace("Size ", "").trim();
        }
        return "";
    }
}
