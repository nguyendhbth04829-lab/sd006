package vn.fpoly.simplain.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.ChiTietDonHangItemRequest;
import vn.fpoly.simplain.dto.DonHangItemDto;
import vn.fpoly.simplain.dto.DonHangKhachHangDto;
import vn.fpoly.simplain.dto.TaoDonHangMod4Request;
import vn.fpoly.simplain.dto.TaoDonHangResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Khóa các bất biến tiền / tồn kho / hóa đơn:
 * - Tổng thanh toán khớp công thức đến từng đồng, sai 1 đồng là bị từ chối.
 * - Hủy / giao thất bại hoàn kho đúng một lần; món thất lạc không hoàn kho.
 * - Hóa đơn đã tạo không đổi khi sửa giá / tên sản phẩm sau đó.
 * - Thất lạc một phần: tiền hoàn không vượt số khách đã trả.
 * - Hoàn tiền đổi/trả từng phần không bao giờ cộng dồn vượt số khách đã trả.
 */
@SpringBootTest
@Transactional
@DisplayName("Bất biến tiền, tồn kho và hóa đơn")
class BatBienTienKhoHoaDonTest {

    @Autowired private TaoDonHangService taoDonHangService;
    @Autowired private QuanLyVanDonService quanLyVanDonService;
    @Autowired private DonHangService donHangService;
    @Autowired private DoiTraService doiTraService;

    @Autowired private DonHangRepository donHangRepository;
    @Autowired private ChiTietDonHangRepository chiTietDonHangRepository;
    @Autowired private TrangThaiDonHangRepository trangThaiDonHangRepository;
    @Autowired private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    @Autowired private EntityManager entityManager;

    private SanPham sanPham;
    private BienTheSanPham btA;
    private BienTheSanPham btB;
    private PhuongThucThanhToan cod;
    private String tenMau;
    private String tenSize;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime();
        for (String[] tt : new String[][]{
                {"CHO_XAC_NHAN", "Chờ xác nhận"}, {"DANG_XU_LY", "Đang xử lý"}, {"DANG_GIAO", "Đang giao"},
                {"HOAN_THANH", "Hoàn thành"}, {"DA_HUY", "Đã hủy"}, {"GIAO_THAT_BAI", "Giao thất bại"},
                {"HANG_THAT_LAC", "Hàng thất lạc"}, {"THAT_LAC_MOT_PHAN", "Thất lạc một phần"}}) {
            if (!trangThaiDonHangRepository.existsByMaTrangThai(tt[0])) {
                trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai(tt[0]).tenTrangThai(tt[1]).maMauHex("#999999").build());
            }
        }
        cod = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("COD").orElseThrow();

        MauSac mau = mauSacRepository.findAll().stream().findFirst().orElseGet(() ->
                mauSacRepository.save(MauSac.builder().tenMau("Đen").maMau("#000000").kichHoat(true).build()));
        KichThuoc size = kichThuocRepository.findAll().stream().findFirst().orElseGet(() ->
                kichThuocRepository.save(KichThuoc.builder().tenKichThuoc("L").maKichThuoc("L").kichHoat(true).build()));
        tenMau = mau.getTenMau();
        tenSize = size.getTenKichThuoc();

        sanPham = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-BB-" + ts)
                .tenSanPham("Áo Bất Biến " + ts)
                .duongDanSlug("ao-bat-bien-" + ts)
                .chatLieu("Cotton").formDang("Regular Fit").moTaChiTiet("Test bất biến")
                .giaCoBan(new BigDecimal("199000"))
                .kichHoat(true)
                .build());
        btA = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sanPham.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-BB-A-" + ts).maVachBarcode("BAR-BB-A-" + ts)
                .giaBan(new BigDecimal("199000")).giaGoc(BigDecimal.ZERO)
                .soLuong(10).kichHoat(true).build());
        btB = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sanPham.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-BB-B-" + ts).maVachBarcode("BAR-BB-B-" + ts)
                .giaBan(new BigDecimal("301000")).giaGoc(BigDecimal.ZERO)
                .soLuong(10).kichHoat(true).build());
    }

    // ------------------------------------------------------------------ tiện ích

    private ChiTietDonHangItemRequest dong(BienTheSanPham bt, int sl) {
        return ChiTietDonHangItemRequest.builder()
                .maBienTheId(bt.getId()).soLuong(sl)
                .donGia(bt.getGiaBan()).thanhTien(bt.getGiaBan().multiply(BigDecimal.valueOf(sl)))
                .tenSanPham(sanPham.getTenSanPham() + " (" + tenMau + " / " + tenSize + ")")
                .maSku(bt.getMaSku())
                .build();
    }

    private TaoDonHangMod4Request yeuCau(List<ChiTietDonHangItemRequest> ds, String giam, String coolcash, String ship, String phiCod) {
        BigDecimal hang = ds.stream().map(ChiTietDonHangItemRequest::getThanhTien).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tong = hang.subtract(new BigDecimal(giam)).subtract(new BigDecimal(coolcash)).add(new BigDecimal(ship)).max(BigDecimal.ZERO);
        return TaoDonHangMod4Request.builder()
                .tenNguoiNhan("Khách Bất Biến").soDienThoaiNhan("0900000000").diaChiGiaoHang("1 Phố Test, Hà Nội")
                .maPhuongThucId(cod.getId()).maTrangThai("CHO_XAC_NHAN")
                .tongTienHang(hang).tienGiamGia(new BigDecimal(giam)).tienCoolcashDung(new BigDecimal(coolcash))
                .phiVanChuyen(new BigDecimal(ship)).phiThuHoCod(new BigDecimal(phiCod))
                .tongThanhToan(tong)
                .danhSachChiTiet(new ArrayList<>(ds))
                .build();
    }

    private DonHang taoDon(TaoDonHangMod4Request req) {
        TaoDonHangResponse res = taoDonHangService.taoDonHangVaTruTonKho(req);
        entityManager.flush();
        return donHangRepository.findById(res.getDonHangId()).orElseThrow();
    }

    private int ton(BienTheSanPham bt) {
        entityManager.flush();
        entityManager.clear();
        return bienTheSanPhamRepository.findById(bt.getId()).orElseThrow().getSoLuong();
    }

    private void chuyen(DonHang dh, String ma) {
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(),
                CapNhatTrangThaiVanDonRequest.builder().maTrangThai(ma).ghiChu("test").build(), null);
        entityManager.flush();
    }

    // ------------------------------------------------------------------ 1. công thức tiền

    @Test
    @DisplayName("1. Tổng thanh toán = hàng - giảm - CoolCash + phí ship (đã gồm COD); lệch 1 đồng bị từ chối")
    void congThucTongThanhToanChinhXacTungDong() {
        TaoDonHangMod4Request dung = yeuCau(List.of(dong(btA, 2), dong(btB, 1)), "20000", "5000", "40000", "10000");
        // 2 x 199.000 + 301.000 = 699.000; 699.000 - 20.000 - 5.000 + 40.000 = 714.000
        assertEquals(0, new BigDecimal("714000").compareTo(dung.getTongThanhToan()));
        assertDoesNotThrow(() -> TaoDonHangService.kiemTraTienHoaDon(dung));

        TaoDonHangMod4Request lech1Dong = yeuCau(List.of(dong(btA, 1)), "0", "0", "30000", "0");
        lech1Dong.setTongThanhToan(lech1Dong.getTongThanhToan().add(BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> TaoDonHangService.kiemTraTienHoaDon(lech1Dong));

        TaoDonHangMod4Request sai = yeuCau(List.of(dong(btA, 2)), "0", "0", "30000", "0");
        sai.getDanhSachChiTiet().get(0).setThanhTien(new BigDecimal("398001"));
        assertThrows(IllegalArgumentException.class, () -> TaoDonHangService.kiemTraTienHoaDon(sai),
                "thanh_tien phải đúng bằng don_gia x so_luong");

        TaoDonHangMod4Request codVuotShip = yeuCau(List.of(dong(btA, 1)), "0", "0", "5000", "10000");
        assertThrows(IllegalArgumentException.class, () -> TaoDonHangService.kiemTraTienHoaDon(codVuotShip),
                "phí COD nằm trong phí vận chuyển nên không thể lớn hơn");

        TaoDonHangMod4Request giamAm = yeuCau(List.of(dong(btA, 1)), "-1000", "0", "0", "0");
        assertThrows(IllegalArgumentException.class, () -> TaoDonHangService.kiemTraTienHoaDon(giamAm));

        // Giảm vượt tổng: tổng thanh toán chặn ở 0, không âm
        TaoDonHangMod4Request giamHet = yeuCau(List.of(dong(btA, 1)), "199000", "0", "0", "0");
        assertEquals(0, BigDecimal.ZERO.compareTo(giamHet.getTongThanhToan()));
        assertDoesNotThrow(() -> TaoDonHangService.kiemTraTienHoaDon(giamHet));
    }

    @Test
    @DisplayName("2. Combo: dòng đại diện mang giá gói, các dòng thành phần 0đ, tổng các dòng = giá combo x số gói")
    void comboTongDongBangGiaCombo() {
        BigDecimal giaCombo = new BigDecimal("399000");
        List<ChiTietDonHangItemRequest> ds = List.of(
                ChiTietDonHangItemRequest.builder().maBienTheId(btA.getId()).soLuong(2)
                        .donGia(giaCombo).thanhTien(giaCombo.multiply(BigDecimal.valueOf(2)))
                        .tenSanPham("[Gói Combo: Test] A").nhomComboToken("COMBO-T").build(),
                ChiTietDonHangItemRequest.builder().maBienTheId(btB.getId()).soLuong(2)
                        .donGia(BigDecimal.ZERO).thanhTien(BigDecimal.ZERO)
                        .tenSanPham("[Thành phần Combo: Test] B").nhomComboToken("COMBO-T").build());
        TaoDonHangMod4Request req = yeuCau(ds, "0", "0", "30000", "0");
        assertEquals(0, new BigDecimal("798000").compareTo(req.getTongTienHang()));
        DonHang dh = taoDon(req);
        BigDecimal tongDong = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).stream()
                .map(ChiTietDonHang::getThanhTien).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, dh.getTongTienHang().compareTo(tongDong));
        assertEquals(0, new BigDecimal("828000").compareTo(dh.getTongThanhToan()));
    }

    // ------------------------------------------------------------------ 2. tồn kho

    @Test
    @DisplayName("3. COD chỉ trừ kho khi xác nhận (hủy từ CHO_XAC_NHAN không hoàn kho); đơn trả trước giữ kho ngay và tự hoàn sau 5 phút")
    void huyDonHoanKhoMotLan() {
        // 3a. COD: đặt chưa trừ kho, hủy từ CHO_XAC_NHAN không cộng khống tồn kho
        DonHang dhCodHuySom = taoDon(yeuCau(List.of(dong(btA, 3)), "0", "0", "30000", "10000"));
        assertEquals(10, ton(btA), "Đơn COD chờ xác nhận chưa được trừ kho");
        chuyen(dhCodHuySom, "DA_HUY");
        assertEquals(10, ton(btA), "Hủy đơn COD từ CHO_XAC_NHAN không được cộng khống kho");
        assertThrows(Exception.class, () -> chuyen(dhCodHuySom, "DA_HUY"));
        assertEquals(10, ton(btA));

        // 3b. COD: xác nhận (DANG_XU_LY) mới trừ kho, hủy từ DANG_XU_LY hoàn kho đúng 1 lần
        DonHang dhCod = taoDon(yeuCau(List.of(dong(btA, 3)), "0", "0", "30000", "10000"));
        assertEquals(10, ton(btA));
        chuyen(dhCod, "DANG_XU_LY");
        assertEquals(7, ton(btA), "Xác nhận đơn COD phải trừ kho");
        chuyen(dhCod, "DA_HUY");
        assertEquals(10, ton(btA), "Hủy đơn COD đã xác nhận phải hoàn đủ 3 cái");

        // 3c. COD thiếu hàng khi xác nhận (món đầu đủ, món sau thiếu): rollback toàn bộ, giữ CHO_XAC_NHAN
        DonHang dh1 = taoDon(yeuCau(List.of(dong(btA, 2), dong(btB, 8)), "0", "0", "30000", "10000"));
        DonHang dh2 = taoDon(yeuCau(List.of(dong(btA, 2), dong(btB, 8)), "0", "0", "30000", "10000"));
        chuyen(dh1, "DANG_XU_LY");
        assertEquals(8, ton(btA));
        assertEquals(2, ton(btB));
        assertThrows(vn.fpoly.simplain.exception.KhongDuTonKhoException.class, () -> chuyen(dh2, "DANG_XU_LY"));
        entityManager.clear();
        assertEquals(8, ton(btA), "Rollback không được trừ món đầu khi món sau hết hàng");
        assertEquals(2, ton(btB));
        assertEquals("CHO_XAC_NHAN", donHangRepository.findById(dh2.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());

        // 3d. Đơn trả trước (chuyển khoản/ví): trừ kho giữ chỗ ngay và tự hoàn khi quá 5 phút chưa thanh toán
        PhuongThucThanhToan ptOnline = phuongThucThanhToanRepository.findAll().stream()
                .filter(QuanLyVanDonService::laPhuongThucThanhToanTruoc)
                .filter(p -> Boolean.TRUE.equals(p.getKichHoat()))
                .findFirst().orElseThrow();
        TaoDonHangMod4Request reqOnline = yeuCau(List.of(dong(btA, 3)), "0", "0", "30000", "0");
        reqOnline.setMaPhuongThucId(ptOnline.getId());
        DonHang dhOnline = taoDon(reqOnline);
        assertEquals(5, ton(btA), "Đơn trả trước phải giữ kho ngay lúc đặt");
        dhOnline.setNgayTao(java.time.LocalDateTime.now().minusMinutes(6));
        donHangRepository.saveAndFlush(dhOnline);
        assertTrue(quanLyVanDonService.huyDonThanhToanTruocQuaHanNeuCan(dhOnline.getId()));
        assertEquals(8, ton(btA), "Tự hủy sau 5 phút phải hoàn lại kho cho đơn trả trước");
    }

    @Test
    @DisplayName("4. Giao thất bại hoàn kho một lần; xác nhận đơn không trừ kho thêm")
    void giaoThatBaiHoanKhoMotLan() {
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 2), dong(btB, 1)), "0", "0", "30000", "10000"));
        chuyen(dh, "DANG_XU_LY");
        chuyen(dh, "DANG_GIAO");
        assertEquals(8, ton(btA), "Xác nhận / giao không trừ kho lần hai");
        assertEquals(9, ton(btB));

        chuyen(dh, "GIAO_THAT_BAI");
        assertEquals(10, ton(btA));
        assertEquals(10, ton(btB));
        assertThrows(Exception.class, () -> chuyen(dh, "DA_HUY"));
        assertEquals(10, ton(btA), "Giao thất bại là trạng thái kết thúc, không hoàn kho thêm");
    }

    @Test
    @DisplayName("5. Thất lạc một phần trên đơn đã trả tiền: món mất không hoàn kho, số hoàn không vượt số đã trả")
    void thatLacMotPhanHoanKhongVuotSoDaTra() {
        // Hàng 199.000 + 301.000 = 500.000, giảm 450.000, ship 30.000 -> khách trả 80.000
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 1), dong(btB, 1)), "450000", "0", "30000", "0"));
        assertEquals(0, new BigDecimal("80000").compareTo(dh.getTongThanhToan()));
        dh.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        donHangRepository.saveAndFlush(dh);
        chuyen(dh, "DANG_XU_LY");
        chuyen(dh, "DANG_GIAO");

        ChiTietDonHang dongB = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).stream()
                .filter(c -> c.getMaBienTheId().equals(btB.getId())).findFirst().orElseThrow();
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(dongB.getId())).ghiChu("mất 1 món").build(), null);
        entityManager.flush();
        entityManager.clear();

        DonHang sau = donHangRepository.findById(dh.getId()).orElseThrow();
        // Còn 199.000 + 30.000 - 450.000 < 0 -> 0; hoàn đúng 80.000 (không phải 301.000 giá trị món mất)
        assertEquals(0, BigDecimal.ZERO.compareTo(sau.getTongThanhToan()));
        assertEquals("CHO_HOAN_TIEN", sau.getTrangThaiHoanTien());
        assertTrue(sau.getGhiChuHoanTien().contains("80000"), sau.getGhiChuHoanTien());
        assertFalse(sau.getGhiChuHoanTien().contains("301000"), sau.getGhiChuHoanTien());
        assertEquals(9, ton(btB), "Món thất lạc không được cộng lại kho");

        // Hủy phần còn lại: chỉ hoàn kho món còn nguyên
        chuyen(sau, "DA_HUY");
        assertEquals(10, ton(btA));
        assertEquals(9, ton(btB));
    }

    @Test
    @DisplayName("5b. Mất toàn bộ sau khi đã mất một phần: hóa đơn trở về đúng số gốc, hoàn đúng số đã trả, kho món mất không cộng")
    void matToanBoGiuHoaDonGoc() {
        // Hàng 2 x 199.000 + 301.000 = 699.000, giảm 50.000, CoolCash 0, ship 30.000 -> khách trả 679.000
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 2), dong(btB, 1)), "50000", "0", "30000", "0"));
        dh.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        donHangRepository.saveAndFlush(dh);
        chuyen(dh, "DANG_XU_LY");
        chuyen(dh, "DANG_GIAO");

        ChiTietDonHang dongB = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).stream()
                .filter(c -> c.getMaBienTheId().equals(btB.getId())).findFirst().orElseThrow();
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(dongB.getId())).build(), null);
        entityManager.flush();
        entityManager.clear();
        DonHang motPhan = donHangRepository.findById(dh.getId()).orElseThrow();
        // Còn 398.000 + 30.000 - 50.000 = 378.000 -> hoàn 679.000 - 378.000 = 301.000
        assertEquals(0, new BigDecimal("378000").compareTo(motPhan.getTongThanhToan()));
        assertTrue(motPhan.getGhiChuHoanTien().contains("301000"), motPhan.getGhiChuHoanTien());

        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("HANG_THAT_LAC").hangBiThatLac(true).build(), null);
        entityManager.flush();
        entityManager.clear();
        DonHang sau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("HANG_THAT_LAC", sau.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(0, new BigDecimal("699000").compareTo(sau.getTongTienHang()), "Không ghi đè hóa đơn về 0");
        assertEquals(0, new BigDecimal("679000").compareTo(sau.getTongThanhToan()), "Giữ đúng số khách đã trả");
        assertTrue(sau.getGhiChuHoanTien().contains("679000"), sau.getGhiChuHoanTien());
        assertEquals(0, new BigDecimal("679000").compareTo(QuanLyVanDonService.tinhSoTienCanHoan(
                sau, chiTietDonHangRepository.findByMaDonHangId(dh.getId()), "HANG_THAT_LAC")));
        assertEquals(8, ton(btA), "Món mất không được cộng lại kho");
        assertEquals(9, ton(btB));
    }

    // ------------------------------------------------------------------ 3. hóa đơn bất biến

    @Test
    @DisplayName("6. Sửa giá bán / tên sản phẩm sau khi đặt không làm đổi hóa đơn cũ")
    void hoaDonKhongDoiKhiSuaSanPham() {
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 2)), "0", "0", "30000", "0"));
        BigDecimal tongTruoc = dh.getTongThanhToan();
        String tenHoaDon = sanPham.getTenSanPham();

        btA.setGiaBan(new BigDecimal("999000"));
        bienTheSanPhamRepository.saveAndFlush(btA);
        sanPham.setTenSanPham("Tên đã đổi sau khi bán");
        sanPhamRepository.saveAndFlush(sanPham);
        entityManager.clear();

        DonHang sau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals(0, tongTruoc.compareTo(sau.getTongThanhToan()));
        ChiTietDonHang ct = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).get(0);
        assertEquals(0, new BigDecimal("199000").compareTo(ct.getDonGia()));
        assertEquals(0, new BigDecimal("398000").compareTo(ct.getThanhTien()));

        DonHangKhachHangDto dto = donHangService.chuyenDoiDonHangSangDto(sau);
        DonHangItemDto item = dto.getDanhSachItem().get(0);
        assertEquals(tenHoaDon, item.getTenSanPham(), "Khách thấy đúng tên lúc mua");
        assertEquals(tenMau, item.getTenMau());
        assertEquals(tenSize, item.getTenKichThuoc());
        assertEquals(0, new BigDecimal("199000").compareTo(item.getDonGia()));
    }

    @Test
    @DisplayName("7. Tách màu / size từ tên đã chụp trong hóa đơn")
    void tachPhanLoaiSnapshot() {
        assertArrayEquals(new String[]{"Áo thun", "Đen", "XL"}, DonHangService.tachPhanLoaiSnapshot("Áo thun (Đen / XL)"));
        assertArrayEquals(new String[]{"Quần (lửng) kaki", "Be nhạt", "M"},
                DonHangService.tachPhanLoaiSnapshot("Quần (lửng) kaki (Be nhạt / M)"));
        assertNull(DonHangService.tachPhanLoaiSnapshot("Áo khoác hoodie"));
        assertNull(DonHangService.tachPhanLoaiSnapshot("Áo (null / null)"));
    }

    // ------------------------------------------------------------------ 4. hoàn tiền đổi / trả

    @Test
    @DisplayName("8. Trả từng món: tổng các lần hoàn không vượt số đã trả; trả cả đơn một lần thì khớp từng đồng")
    void hoanTienDoiTraKhongVuotSoDaTra() {
        DonHang dh = DonHang.builder()
                .tongTienHang(new BigDecimal("300000")).tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(new BigDecimal("10000")).phiVanChuyen(new BigDecimal("30000"))
                .tongThanhToan(new BigDecimal("320000")).build();
        BigDecimal mon = new BigDecimal("100000");
        BigDecimal tongHoan = BigDecimal.ZERO;
        for (int i = 0; i < 3; i++) {
            tongHoan = tongHoan.add(doiTraService.tinhTienHoanSauGiamGiaVaTranThanhToan(mon, dh, List.of()));
        }
        assertTrue(tongHoan.compareTo(new BigDecimal("290000")) <= 0,
                "3 lần hoàn từng món không được vượt 290.000 khách trả cho hàng, thực tế: " + tongHoan);
        assertEquals(0, new BigDecimal("290000").compareTo(
                doiTraService.tinhTienHoanSauGiamGiaVaTranThanhToan(new BigDecimal("300000"), dh, List.of())));

        // Mã freeship giảm vào phí ship, không được trừ vào tiền hoàn của món
        MaGiamGia freeship = maGiamGiaRepository.save(MaGiamGia.builder()
                .maCode("FREESHIPBB" + (System.nanoTime() % 100000)).tenVoucher("Miễn phí vận chuyển test")
                .loaiGiamGia("FIXED_AMOUNT").giaTriGiam(new BigDecimal("30000"))
                .tongSoLuong(10).soLuongDaDung(1).gioiHanMoiUser(1)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(1))
                .kichHoat(true).build());
        DonHang dhFreeship = DonHang.builder()
                .maGiamGiaId(freeship.getId())
                .tongTienHang(new BigDecimal("300000")).tienGiamGia(new BigDecimal("30000"))
                .tienCoolcashDung(BigDecimal.ZERO).phiVanChuyen(new BigDecimal("30000"))
                .tongThanhToan(new BigDecimal("300000")).build();
        assertEquals(0, mon.compareTo(doiTraService.tinhTienHoanSauGiamGiaVaTranThanhToan(mon, dhFreeship, List.of())));
    }

    // ------------------------------------------------------------------ 5. hủy / giao thất bại có lý do, chọn hoàn kho

    private String lichSuMoiNhat(DonHang dh) {
        entityManager.flush();
        return lichSuTrangThaiDonHangRepository.findByDonHangIdOrderByNgayChuyenDesc(dh.getId()).get(0).getGhiChu();
    }

    @Test
    @DisplayName("9. Giao thất bại: có hoàn kho thì cộng lại, bỏ tích (hàng hỏng) thì không cộng; lịch sử ghi rõ")
    void giaoThatBaiCoVaKhongHoanKho() {
        DonHang coHoan = taoDon(yeuCau(List.of(dong(btA, 2)), "0", "0", "30000", "10000"));
        chuyen(coHoan, "DANG_XU_LY");
        chuyen(coHoan, "DANG_GIAO");
        quanLyVanDonService.capNhatTrangThaiVanDon(coHoan.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("GIAO_THAT_BAI").ghiChu("Khách từ chối nhận hàng").hoanKho(true).build(), null);
        assertEquals(10, ton(btA));
        String lsCo = lichSuMoiNhat(coHoan);
        assertTrue(lsCo.contains("Khách từ chối nhận hàng") && lsCo.contains("[Đã hoàn kho]"), lsCo);

        DonHang khongHoan = taoDon(yeuCau(List.of(dong(btB, 3)), "0", "0", "30000", "10000"));
        assertEquals(10, ton(btB), "Đơn COD chờ xác nhận chưa trừ kho");
        chuyen(khongHoan, "DANG_XU_LY");
        assertEquals(7, ton(btB), "Xác nhận đơn COD mới trừ kho");
        chuyen(khongHoan, "DANG_GIAO");
        quanLyVanDonService.capNhatTrangThaiVanDon(khongHoan.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("GIAO_THAT_BAI").ghiChu("Kiện hàng bị ướt, rách").hoanKho(false).build(), null);
        assertEquals(7, ton(btB), "Hàng hỏng không được cộng lại tồn kho");
        DonHang sau = donHangRepository.findById(khongHoan.getId()).orElseThrow();
        assertEquals("GIAO_THAT_BAI", sau.getTrangThaiDonHang().getMaTrangThai());
        String lsKhong = lichSuMoiNhat(khongHoan);
        assertTrue(lsKhong.contains("Kiện hàng bị ướt, rách") && lsKhong.contains("[Không hoàn kho - hàng hỏng/không đạt]"), lsKhong);

        // Hủy đơn đã xác nhận (chưa giao) bỏ tích hoàn kho cũng không cộng kho
        DonHang huy = taoDon(yeuCau(List.of(dong(btA, 1)), "0", "0", "30000", "10000"));
        chuyen(huy, "DANG_XU_LY");
        assertEquals(9, ton(btA));
        quanLyVanDonService.capNhatTrangThaiVanDon(huy.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("DA_HUY").ghiChu("Hàng lỗi phát hiện khi đóng gói").hoanKho(false).build(), null);
        assertEquals(9, ton(btA));
    }

    @Test
    @DisplayName("10. Hủy / Giao thất bại thiếu lý do bị từ chối, đơn và kho giữ nguyên")
    void huyVaGiaoThatBaiThieuLyDoBiTuChoi() {
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 2)), "0", "0", "30000", "10000"));
        assertThrows(IllegalArgumentException.class, () -> quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(),
                CapNhatTrangThaiVanDonRequest.builder().maTrangThai("DA_HUY").ghiChu("   ").build(), null));
        assertEquals(10, ton(btA));
        assertEquals("CHO_XAC_NHAN", donHangRepository.findById(dh.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());

        chuyen(dh, "DANG_XU_LY");
        chuyen(dh, "DANG_GIAO");
        assertThrows(IllegalArgumentException.class, () -> quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(),
                CapNhatTrangThaiVanDonRequest.builder().maTrangThai("GIAO_THAT_BAI").build(), null));
        assertEquals(8, ton(btA));
        assertEquals("DANG_GIAO", donHangRepository.findById(dh.getId()).orElseThrow().getTrangThaiDonHang().getMaTrangThai());
    }

    // ------------------------------------------------------------------ 6. ngưỡng miễn phí giao hàng

    @Test
    @DisplayName("11. Đơn 499.000 đ tính phí giao; đơn 500.000 đ miễn phí giao, tổng thanh toán khớp từng đồng")
    void nguongMienPhiGiaoHangKhopTongThanhToan() {
        var duoi = donHangService.tinhToanChiPhi(new BigDecimal("499000"), null, null, null, "Cần Thơ", false);
        assertFalse(duoi.isMienPhiGiaoHang());
        assertEquals(0, new BigDecimal("40000").compareTo(duoi.getPhiVanChuyen()));
        assertEquals(0, new BigDecimal("539000").compareTo(duoi.getTongThanhToan()));

        var dat = donHangService.tinhToanChiPhi(new BigDecimal("500000"), null, null, null, "Cần Thơ", false);
        assertTrue(dat.isMienPhiGiaoHang());
        assertEquals(0, BigDecimal.ZERO.compareTo(dat.getPhiVanChuyen()));
        assertEquals(0, new BigDecimal("500000").compareTo(dat.getTongThanhToan()));

        var datCod = donHangService.tinhToanChiPhi(new BigDecimal("500000"), null, null, null, "Cần Thơ", true);
        assertEquals(0, BigDecimal.ZERO.compareTo(datCod.getPhiVanChuyen()), "Miễn phí cả giao hàng lẫn thu hộ COD");
        assertEquals(0, BigDecimal.ZERO.compareTo(datCod.getPhiThuHoCod()), "Phí thu hộ COD phải bằng 0 khi miễn phí ship");
        assertEquals(0, new BigDecimal("500000").compareTo(datCod.getTongThanhToan()));

        // Đơn lưu với các số này qua bộ chặn tiền hóa đơn không lệch đồng nào
        assertDoesNotThrow(() -> TaoDonHangService.kiemTraTienHoaDon(
                yeuCau(List.of(dong(btA, 1), dong(btB, 1)), "0", "0", "0", "0")));
        assertDoesNotThrow(() -> TaoDonHangService.kiemTraTienHoaDon(
                yeuCau(List.of(dong(btA, 1), dong(btB, 1)), "0", "0", "10000", "10000")));
    }

    @Test
    @DisplayName("Đã hoàn 301.000 hàng mất, hủy phần còn lại chỉ hoàn thêm 378.000")
    void huySauKhiDaHoanMotPhan() {
        DonHang dh = taoDon(yeuCau(List.of(dong(btA, 2), dong(btB, 1)), "50000", "0", "30000", "0"));
        dh.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        dh.setNganHangHoanTien("VCB");
        dh.setSoTaiKhoanHoanTien("123456789");
        dh.setChuTaiKhoanHoanTien("KHACH TEST");
        donHangRepository.saveAndFlush(dh);
        chuyen(dh, "DANG_XU_LY");
        chuyen(dh, "DANG_GIAO");
        var items = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
        Long matId = items.stream().filter(c -> c.getMaBienTheId().equals(btB.getId()))
                .findFirst().orElseThrow().getId();
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(matId)).build(), null);
        var lanMot = donHangService.xacNhanHoanVanDon(dh.getId(), "GD-01", "/uploads/01.jpg", null);
        assertEquals(0, BigDecimal.valueOf(301000).compareTo(lanMot.getTienDaHoanVanDon()));
        chuyen(lanMot, "DA_HUY");
        var choHoan = donHangRepository.findById(dh.getId()).orElseThrow();
        assertNull(choHoan.getAnhBillHoanTien());
        assertEquals(0, BigDecimal.valueOf(378000).compareTo(QuanLyVanDonService.tienChoHoanVanDon(choHoan, items)));
        var lanHai = donHangService.xacNhanHoanVanDon(dh.getId(), "GD-02", "/uploads/02.jpg", null);
        assertEquals(0, BigDecimal.valueOf(679000).compareTo(lanHai.getTienDaHoanVanDon()));
        assertThrows(IllegalStateException.class, () ->
                donHangService.xacNhanHoanVanDon(dh.getId(), "GD-03", "/uploads/03.jpg", null));
    }
}
