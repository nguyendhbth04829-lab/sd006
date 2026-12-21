package vn.fpoly.simplain.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@DisplayName("Kiểm thử Hoàn trả Voucher, Flash Sale và Gói Combo khi đơn hàng không hoàn thành (chuẩn Shopee)")
class HoanTraDonKhongHoanThanhIntegrationTest {

    @Autowired private DonHangService donHangService;
    @Autowired private QuanLyVanDonService quanLyVanDonService;
    @Autowired private DoiTraService doiTraService;
    @Autowired private VoucherKhachHangService voucherKhachHangService;

    @Autowired private DonHangRepository donHangRepository;
    @Autowired private ChiTietDonHangRepository chiTietDonHangRepository;
    @Autowired private TrangThaiDonHangRepository trangThaiDonHangRepository;
    @Autowired private KhachHangRepository khachHangRepository;
    @Autowired private NhanVienRepository nhanVienRepository;
    @Autowired private VaiTroRepository vaiTroRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private FlashSaleRepository flashSaleRepository;
    @Autowired private ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    @Autowired private GoiComboRepository goiComboRepository;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private VoucherSoHuuRepository voucherSoHuuRepository;
    @Autowired private EntityManager entityManager;

    private KhachHang khachHang;
    private NhanVien adminActor;
    private BienTheSanPham btFlashSale;
    private BienTheSanPham btComboMon1;
    private BienTheSanPham btComboMon2;
    private FlashSale flashSale;
    private ChiTietFlashSale ctFlashSale;
    private GoiCombo goiCombo;
    private MaGiamGia voucherFreeship;
    private VoucherSoHuu voucherTrongVi;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime();
        ensureTrangThai("CHO_XAC_NHAN", "Chờ xác nhận", "#F59E0B");
        ensureTrangThai("DANG_XU_LY", "Đang xử lý", "#3B82F6");
        ensureTrangThai("DANG_GIAO", "Đang giao", "#8B5CF6");
        ensureTrangThai("HOAN_THANH", "Hoàn thành", "#10B981");
        ensureTrangThai("DA_HUY", "Đã hủy", "#EF4444");
        ensureTrangThai("GIAO_THAT_BAI", "Giao thất bại", "#BE123C");
        ensureTrangThai("HANG_THAT_LAC", "Hàng thất lạc", "#DC2626");
        ensureTrangThai("DANG_DOI_TRA", "Đang đổi / trả", "#D97706");
        ensureTrangThai("DA_TRA_HANG", "Đã trả hàng (Hoàn tiền)", "#E11D48");
        ensureTrangThai("DA_DOI_HANG", "Đã đổi hàng", "#0EA5E9");

        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-HT-" + ts)
                .hoTen("Khách Hoàn Trả " + ts)
                .soDienThoai("09" + String.format("%08d", Math.abs(ts) % 100_000_000L))
                .email("hoantra_" + ts + "@example.com")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        VaiTro vt = vaiTroRepository.findByMaVaiTro("NHAN_VIEN").orElseGet(() ->
                vaiTroRepository.save(VaiTro.builder().maVaiTro("NHAN_VIEN").tenVaiTro("Nhân viên").trangThai(1).build()));
        adminActor = nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV-HT-" + ts)
                .hoTen("Admin Hoàn Trả")
                .tenDangNhap("nv_hoantra_" + ts)
                .soDienThoai("08" + String.format("%08d", Math.abs(ts) % 100_000_000L))
                .matKhauHash("secret")
                .vaiTro(vt)
                .trangThai(1)
                .build());

        MauSac mau = mauSacRepository.findAll().stream().findFirst().orElseGet(() ->
                mauSacRepository.save(MauSac.builder().tenMau("Đen").maMau("#000000").kichHoat(true).build()));
        KichThuoc size = kichThuocRepository.findAll().stream().findFirst().orElseGet(() ->
                kichThuocRepository.save(KichThuoc.builder().tenKichThuoc("L").maKichThuoc("L").kichHoat(true).build()));

        SanPham sp = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-HT-" + ts)
                .tenSanPham("Sản Phẩm Hoàn Trả " + ts)
                .duongDanSlug("sp-hoan-tra-" + ts)
                .chatLieu("Cotton").formDang("Regular Fit").moTaChiTiet("Mô tả test hoàn trả")
                .giaCoBan(new BigDecimal("300000"))
                .kichHoat(true)
                .build());

        btFlashSale = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-HT-FS-" + ts).maVachBarcode("BAR-HT-FS-" + ts)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("200000"))
                .soLuong(10).kichHoat(true).build());

        btComboMon1 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-HT-CB1-" + ts).maVachBarcode("BAR-HT-CB1-" + ts)
                .giaBan(new BigDecimal("250000")).giaGoc(new BigDecimal("180000"))
                .soLuong(10).kichHoat(true).build());

        btComboMon2 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-HT-CB2-" + ts).maVachBarcode("BAR-HT-CB2-" + ts)
                .giaBan(new BigDecimal("250000")).giaGoc(new BigDecimal("180000"))
                .soLuong(10).kichHoat(true).build());

        flashSale = flashSaleRepository.save(FlashSale.builder()
                .tieuDe("Flash Sale HT " + ts)
                .thoiGianBatDau(LocalDateTime.now().minusHours(2))
                .thoiGianKetThuc(LocalDateTime.now().plusHours(4))
                .kichHoat(true)
                .build());

        ctFlashSale = chiTietFlashSaleRepository.save(ChiTietFlashSale.builder()
                .maFlashSaleId(flashSale.getId())
                .maBienTheId(btFlashSale.getId())
                .giaFlashSale(new BigDecimal("150000"))
                .soLuongMoBan(10)
                .soLuongDaBan(2)
                .build());

        goiCombo = goiComboRepository.save(GoiCombo.builder()
                .maCombo("CB-HT-" + ts)
                .tenCombo("Combo 2 món Hoàn Trả")
                .duongDanSlug("combo-ht-" + ts)
                .giaCombo(new BigDecimal("299000"))
                .soMonQuyDinh(2)
                .kichHoat(true)
                .build());

        voucherFreeship = maGiamGiaRepository.save(MaGiamGia.builder()
                .maCode("FSHT" + Math.abs(ts % 100000))
                .tenVoucher("Freeship Test Hoàn Trả")
                .loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("30000"))
                .nganSach(new BigDecimal("500000"))
                .nganSachDaDung(new BigDecimal("30000"))
                .tongSoLuong(50)
                .soLuongDaDung(1)
                .gioiHanMoiUser(1)
                .ngayBatDau(LocalDateTime.now().minusDays(1))
                .ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true)
                .build());

        voucherTrongVi = voucherSoHuuRepository.save(VoucherSoHuu.builder()
                .maKhachHangId(khachHang.getId())
                .maGiamGiaId(voucherFreeship.getId())
                .daSuDung(true)
                .ngayNhan(LocalDateTime.now().minusHours(2))
                .ngaySuDung(LocalDateTime.now().minusMinutes(20))
                .build());
    }

    private void ensureTrangThai(String ma, String ten, String hex) {
        if (!trangThaiDonHangRepository.existsByMaTrangThai(ma)) {
            trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                    .maTrangThai(ma).tenTrangThai(ten).maMauHex(hex).build());
        }
    }

    private DonHang taoDonMauDayDu(String maDon, String maTrangThai) {
        TrangThaiDonHang tt = trangThaiDonHangRepository.findByMaTrangThai(maTrangThai).orElseThrow();
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDon)
                .khachHang(khachHang)
                .trangThaiDonHang(tt)
                .trangThaiThanhToan("HOAN_THANH".equals(maTrangThai) ? DonHang.TT_DA_THANH_TOAN : DonHang.TT_CHUA_THANH_TOAN)
                .maGiamGiaId(voucherFreeship.getId())
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("599000"))
                .tienGiamGia(new BigDecimal("30000"))
                .phiVanChuyen(new BigDecimal("30000"))
                .tongThanhToan(new BigDecimal("599000"))
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(15))
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(btFlashSale.getId())
                .maSku(btFlashSale.getMaSku())
                .tenSanPham("Sản phẩm Flash Sale")
                .donGia(new BigDecimal("150000"))
                .soLuong(2)
                .thanhTien(new BigDecimal("300000"))
                .build());

        String comboToken = "CB-TOKEN-" + maDon;
        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(btComboMon1.getId())
                .maComboId(goiCombo.getId())
                .nhomComboToken(comboToken)
                .maSku(btComboMon1.getMaSku())
                .tenSanPham("[Gói Combo] Món 1")
                .donGia(new BigDecimal("299000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("299000"))
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(btComboMon2.getId())
                .maComboId(goiCombo.getId())
                .nhomComboToken(comboToken)
                .maSku(btComboMon2.getMaSku())
                .tenSanPham("[Thành phần Combo] Món 2")
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        return dh;
    }

    @Test
    @DisplayName("1. Khách hủy đơn (DA_HUY) phải hoàn Voucher, suất Flash Sale (kể cả khi Flash Sale đã tắt) và toàn bộ tồn kho Combo")
    void testKhachHuyDon_HoanVoucherFlashSaleVaCombo() {
        DonHang dh = taoDonMauDayDu("DH-HUY-" + System.nanoTime(), "CHO_XAC_NHAN");

        // Giả lập Flash Sale vừa tạm ngưng sau khi khách đặt hàng -> vẫn phải hoàn đúng suất Flash Sale
        flashSale.setKichHoat(false);
        flashSaleRepository.saveAndFlush(flashSale);

        HuyDonHangRequest req = new HuyDonHangRequest();
        req.setLyDoHuy("Đổi ý không mua nữa");
        donHangService.khachHangHuyDonHang(dh.getMaDonHang(), khachHang.getId(), null, req);

        entityManager.flush();
        entityManager.clear();

        assertEquals(0, chiTietFlashSaleRepository.findById(ctFlashSale.getId()).orElseThrow().getSoLuongDaBan(),
                "Suất Flash Sale phải được hoàn lại (2 -> 0) ngay cả khi đợt Flash Sale vừa tạm ngưng");
        assertEquals(12, bienTheSanPhamRepository.findById(btFlashSale.getId()).orElseThrow().getSoLuong());
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon1.getId()).orElseThrow().getSoLuong(),
                "Món 1 trong gói Combo phải được hoàn kho");
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon2.getId()).orElseThrow().getSoLuong(),
                "Món 2 (đơn giá 0đ) trong gói Combo vẫn phải được hoàn kho");

        MaGiamGia vSau = maGiamGiaRepository.findById(voucherFreeship.getId()).orElseThrow();
        assertEquals(0, vSau.getSoLuongDaDung());
        assertEquals(0, BigDecimal.ZERO.compareTo(vSau.getNganSachDaDung()));
        assertFalse(Boolean.TRUE.equals(voucherSoHuuRepository.findById(voucherTrongVi.getId()).orElseThrow().getDaSuDung()));
        assertEquals(0, donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHang.getId(), voucherFreeship.getId()));
    }

    @Test
    @DisplayName("2. Giao thất bại (GIAO_THAT_BAI) phải hoàn Voucher (và cho dùng lại), suất Flash Sale (kể cả hết giờ) và tồn kho Combo")
    void testGiaoThatBai_HoanVoucherFlashSaleVaCombo() {
        DonHang dh = taoDonMauDayDu("DH-FAIL-" + System.nanoTime(), "DANG_GIAO");

        // Giả lập khung giờ Flash Sale đã kết thúc trước khi shipper báo giao thất bại
        flashSale.setThoiGianKetThuc(LocalDateTime.now().minusMinutes(5));
        flashSaleRepository.saveAndFlush(flashSale);

        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("GIAO_THAT_BAI")
                .ghiChu("Khách hẹn nhiều lần không nghe máy")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        assertEquals(0, chiTietFlashSaleRepository.findById(ctFlashSale.getId()).orElseThrow().getSoLuongDaBan());
        assertEquals(12, bienTheSanPhamRepository.findById(btFlashSale.getId()).orElseThrow().getSoLuong());
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon1.getId()).orElseThrow().getSoLuong());
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon2.getId()).orElseThrow().getSoLuong());

        MaGiamGia vSau = maGiamGiaRepository.findById(voucherFreeship.getId()).orElseThrow();
        assertEquals(0, vSau.getSoLuongDaDung());
        assertEquals(0, BigDecimal.ZERO.compareTo(vSau.getNganSachDaDung()));
        assertFalse(Boolean.TRUE.equals(voucherSoHuuRepository.findById(voucherTrongVi.getId()).orElseThrow().getDaSuDung()));
        assertEquals(0, donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHang.getId(), voucherFreeship.getId()));
    }

    @Test
    @DisplayName("3. Hàng thất lạc toàn đơn (HANG_THAT_LAC) phải hoàn Voucher nhưng KHÔNG cộng lại tồn kho vật lý")
    void testHangThatLacToanDon_HoanVoucherKhongHoanTonKho() {
        DonHang dh = taoDonMauDayDu("DH-LOST-" + System.nanoTime(), "DANG_GIAO");

        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("HANG_THAT_LAC")
                .hangBiThatLac(true)
                .ghiChu("ĐVVC làm mất toàn bộ kiện hàng")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        assertEquals(10, bienTheSanPhamRepository.findById(btFlashSale.getId()).orElseThrow().getSoLuong(),
                "Hàng thất lạc không được cộng lại tồn kho vật lý");
        assertEquals(10, bienTheSanPhamRepository.findById(btComboMon1.getId()).orElseThrow().getSoLuong());
        assertEquals(10, bienTheSanPhamRepository.findById(btComboMon2.getId()).orElseThrow().getSoLuong());

        MaGiamGia vSau = maGiamGiaRepository.findById(voucherFreeship.getId()).orElseThrow();
        assertEquals(0, vSau.getSoLuongDaDung(), "Đơn thất lạc không hoàn thành phải hoàn lại lượt voucher");
        assertEquals(0, BigDecimal.ZERO.compareTo(vSau.getNganSachDaDung()));
        assertFalse(Boolean.TRUE.equals(voucherSoHuuRepository.findById(voucherTrongVi.getId()).orElseThrow().getDaSuDung()));
        assertEquals(0, donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHang.getId(), voucherFreeship.getId()));
    }

    @Test
    @DisplayName("4. Trả hàng hoàn tiền sau HOAN_THANH (DA_TRA_HANG): vẫn hoàn Flash Sale & Combo, nhưng KHÔNG hoàn lượt Voucher 1 lần/khách")
    void testTraHangHoanTien_HoanFlashSaleVaCombo_KhongHoanVoucher() {
        DonHang dh = taoDonMauDayDu("DH-RMA-" + System.nanoTime(), "HOAN_THANH");
        List<ChiTietDonHang> items = chiTietDonHangRepository.findByMaDonHangId(dh.getId());

        List<ChiTietDoiTraItemRequest> itemReqs = items.stream()
                .map(i -> ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(i.getId())
                        .selected(true)
                        .soLuongTra(i.getSoLuong())
                        .loaiYeuCauItem("TRA_HANG_HOAN_TIEN")
                        .tinhTrangSanPham("Còn nguyên tem mác")
                        .build())
                .toList();

        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(dh.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Sản phẩm lỗi đường may")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("KHACH TEST")
                .tenNguoiNhan(khachHang.getHoTen()).soDienThoaiNhan(khachHang.getSoDienThoai()).diaChiNhanHang("123 Phố Huế")
                .items(itemReqs)
                .build(), khachHang.getId(), null);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Duyệt tiếp nhận").build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận hàng về kho").build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ketQuaKiemDinh("CON_DUNG_DUOC")
                .nhapLaiKho(true)
                .maGiaoDichNganHang("TXN-REF-HT-01")
                .hinhAnhBill("/uploads/bills/test-ht-1.jpg")
                .ghiChuAdmin("Kiểm định đạt chuẩn, hoàn tất trả hàng")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        // Flash Sale và Combo vẫn được hoàn lại khi kiểm định đạt chuẩn
        assertEquals(0, chiTietFlashSaleRepository.findById(ctFlashSale.getId()).orElseThrow().getSoLuongDaBan());
        assertEquals(12, bienTheSanPhamRepository.findById(btFlashSale.getId()).orElseThrow().getSoLuong());
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon1.getId()).orElseThrow().getSoLuong());
        assertEquals(11, bienTheSanPhamRepository.findById(btComboMon2.getId()).orElseThrow().getSoLuong());

        // Đơn đã HOAN_THANH mới trả hàng -> KHÔNG hoàn lại lượt/ngân sách Voucher
        MaGiamGia vSau = maGiamGiaRepository.findById(voucherFreeship.getId()).orElseThrow();
        assertEquals(1, vSau.getSoLuongDaDung(), "Đơn đã hoàn thành sau đó trả hàng không được hoàn lượt voucher");
        assertEquals(0, new BigDecimal("30000").compareTo(vSau.getNganSachDaDung()), "Không hoàn ngân sách voucher khi trả hàng sau hoàn thành");
        assertTrue(Boolean.TRUE.equals(voucherSoHuuRepository.findById(voucherTrongVi.getId()).orElseThrow().getDaSuDung()),
                "Voucher trong ví khách hàng phải giữ nguyên trạng thái đã sử dụng");
        assertEquals(1, donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHang.getId(), voucherFreeship.getId()),
                "Đơn DA_TRA_HANG vẫn phải được tính là đã sử dụng 1 lượt của khách hàng");

        // Khách hàng không thể dùng lại, thu thập lại hoặc nhìn thấy voucher 1 lượt trong ví/sàn khả dụng
        ValidateVoucherResultDto kqOnline = voucherKhachHangService.kiemTraVoucherOnline(
                voucherFreeship.getMaCode(), new BigDecimal("500000"), khachHang.getId(), true, new BigDecimal("30000"));
        assertFalse(kqOnline.isHopLe());
        assertTrue(kqOnline.getThongBao().contains("hết số lượt"));

        ValidateVoucherResultDto kqPos = voucherKhachHangService.kiemTraVoucherTaiQuay(
                voucherFreeship.getMaCode(), new BigDecimal("500000"), khachHang.getId(), true, new BigDecimal("30000"));
        assertFalse(kqPos.isHopLe());

        assertThrows(IllegalArgumentException.class,
                () -> voucherKhachHangService.luuVoucherVaoVi(khachHang.getId(), voucherFreeship.getId()));

        assertTrue(voucherKhachHangService.layDanhSachViVoucher(khachHang.getId(), "KHA_DUNG").stream()
                .noneMatch(v -> voucherFreeship.getId().equals(v.getVoucherId())));
        assertTrue(voucherKhachHangService.layDanhSachVoucherSanCoChoKhachHang(khachHang.getId()).stream()
                .noneMatch(v -> voucherFreeship.getId().equals(v.getVoucherId())));
    }

    @Test
    @DisplayName("5. Đổi hàng sau HOAN_THANH (DA_DOI_HANG): KHÔNG hoàn lượt Voucher và chặn khách dùng lại ở đơn sau")
    void testDoiHangSauHoanThanh_KhongHoanVoucher() {
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH").orElseThrow();
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-DOI-" + System.nanoTime())
                .khachHang(khachHang)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .maGiamGiaId(voucherFreeship.getId())
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("250000"))
                .tienGiamGia(new BigDecimal("30000"))
                .phiVanChuyen(new BigDecimal("30000"))
                .tongThanhToan(new BigDecimal("250000"))
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(15))
                .build());

        ChiTietDonHang itemThuong = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(btComboMon1.getId())
                .maSku(btComboMon1.getMaSku())
                .tenSanPham("Áo thường áp voucher")
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .build());

        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(dh.getMaDonHang())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Đổi sang sản phẩm mới không lỗi")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Phố Huế")
                .tenNganHang("Vietcombank")
                .soTaiKhoan("0123456789")
                .tenChuTaiKhoan("NGUYEN TEST")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(itemThuong.getId())
                        .selected(true)
                        .soLuongTra(1)
                        .maBienTheMoiId(btComboMon2.getId())
                        .tinhTrangSanPham("Còn nguyên tem mác")
                        .build()))
                .build(), khachHang.getId(), null);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Duyệt tiếp nhận đổi hàng").build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận hàng cũ về kho").build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI")
                .ketQuaKiemDinh("CON_DUNG_DUOC")
                .nhapLaiKho(true)
                .ghiChuAdmin("Kiểm định đạt chuẩn, xuất kho giao phân loại mới")
                .build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Hoàn tất đổi sang phân loại mới")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        DonHang dhSau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("DA_DOI_HANG", dhSau.getTrangThaiDonHang().getMaTrangThai());

        MaGiamGia vSau = maGiamGiaRepository.findById(voucherFreeship.getId()).orElseThrow();
        assertEquals(1, vSau.getSoLuongDaDung());
        assertTrue(Boolean.TRUE.equals(voucherSoHuuRepository.findById(voucherTrongVi.getId()).orElseThrow().getDaSuDung()));
        assertEquals(1, donHangRepository.demSoDonApDungVoucherCuaKhachHang(khachHang.getId(), voucherFreeship.getId()));

        ValidateVoucherResultDto kqOnline = voucherKhachHangService.kiemTraVoucherOnline(
                voucherFreeship.getMaCode(), new BigDecimal("500000"), khachHang.getId(), true, new BigDecimal("30000"));
        assertFalse(kqOnline.isHopLe());
        assertThrows(IllegalArgumentException.class,
                () -> voucherKhachHangService.luuVoucherVaoVi(khachHang.getId(), voucherFreeship.getId()));
    }
}
