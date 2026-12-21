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
@DisplayName("Kiểm thử Nghiệp vụ Đổi/Trả Đơn hàng có sản phẩm Flash Sale")
class FlashSaleDoiTraIntegrationTest {

    @Autowired
    private DoiTraService doiTraService;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private SanPhamRepository sanPhamRepository;

    @Autowired
    private MauSacRepository mauSacRepository;

    @Autowired
    private KichThuocRepository kichThuocRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private FlashSaleRepository flashSaleRepository;

    @Autowired
    private ChiTietFlashSaleRepository chiTietFlashSaleRepository;

    @Autowired
    private EntityManager entityManager;

    private KhachHang khachHang;
    private NhanVien adminActor;
    private BienTheSanPham btFs1;
    private BienTheSanPham btFs2;
    private BienTheSanPham btThuong1;
    private BienTheSanPham btThuong2;
    private ChiTietFlashSale ctFs1;
    private DonHang donHangFs;
    private ChiTietDonHang ctDonFs;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime();
        ensureTrangThai("HOAN_THANH", "Hoàn thành", "#10B981");
        ensureTrangThai("DANG_DOI_TRA", "Đang đổi / trả", "#D97706");
        ensureTrangThai("DA_TRA_HANG", "Đã trả hàng (Hoàn tiền)", "#E11D48");
        ensureTrangThai("DA_DOI_HANG", "Đã đổi hàng", "#2563EB");

        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-FS-RMA-" + ts)
                .hoTen("Khách Hàng Flash Sale")
                .soDienThoai("09" + String.format("%08d", Math.abs(ts) % 100_000_000L))
                .email("fs_rma_" + ts + "@example.com")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());

        VaiTro vt = vaiTroRepository.findByMaVaiTro("NHAN_VIEN").orElseGet(() ->
                vaiTroRepository.save(VaiTro.builder().maVaiTro("NHAN_VIEN").tenVaiTro("Nhân viên").trangThai(1).build()));
        adminActor = nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV-FS-RMA-" + ts)
                .hoTen("Admin Kho Flash Sale")
                .tenDangNhap("admin_fs_" + ts)
                .soDienThoai("08" + String.format("%08d", Math.abs(ts) % 100_000_000L))
                .matKhauHash("secret")
                .vaiTro(vt)
                .trangThai(1)
                .build());

        MauSac mau1 = mauSacRepository.findAll().stream().findFirst().orElseGet(() ->
                mauSacRepository.save(MauSac.builder().tenMau("Đen").maMau("#000000").kichHoat(true).build()));
        KichThuoc size1 = kichThuocRepository.findAll().stream().findFirst().orElseGet(() ->
                kichThuocRepository.save(KichThuoc.builder().tenKichThuoc("L").maKichThuoc("L").kichHoat(true).build()));

        SanPham spFs = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-FS-RMA-" + ts)
                .tenSanPham("Áo Thun Flash Sale RMA")
                .duongDanSlug("ao-thun-fs-rma-" + ts)
                .chatLieu("Cotton").formDang("Regular Fit").moTaChiTiet("Mô tả test FS RMA")
                .giaCoBan(new BigDecimal("300000"))
                .kichHoat(true)
                .build());

        btFs1 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spFs.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-FS-1-" + ts).maVachBarcode("BAR-FS-1-" + ts)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("200000"))
                .soLuong(18) // Giả lập đã trừ 2 cái khi đặt đơn từ 20 xuống 18
                .kichHoat(true).build());

        btFs2 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spFs.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-FS-2-" + ts).maVachBarcode("BAR-FS-2-" + ts)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("200000"))
                .soLuong(25)
                .kichHoat(true).build());

        SanPham spThuong = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-NOR-RMA-" + ts)
                .tenSanPham("Quần Kaki Thường RMA")
                .duongDanSlug("quan-kaki-nor-rma-" + ts)
                .chatLieu("Kaki").formDang("Regular Fit").moTaChiTiet("Mô tả test thường RMA")
                .giaCoBan(new BigDecimal("400000"))
                .kichHoat(true)
                .build());

        btThuong1 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spThuong.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-NOR-1-" + ts).maVachBarcode("BAR-NOR-1-" + ts)
                .giaBan(new BigDecimal("400000")).giaGoc(new BigDecimal("250000"))
                .soLuong(30).kichHoat(true).build());

        btThuong2 = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spThuong.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-NOR-2-" + ts).maVachBarcode("BAR-NOR-2-" + ts)
                .giaBan(new BigDecimal("400000")).giaGoc(new BigDecimal("250000"))
                .soLuong(20).kichHoat(true).build());

        FlashSale fs = flashSaleRepository.save(FlashSale.builder()
                .tieuDe("Flash Sale Đang Chạy " + ts)
                .thoiGianBatDau(LocalDateTime.now().minusHours(2))
                .thoiGianKetThuc(LocalDateTime.now().plusHours(4))
                .kichHoat(true)
                .build());

        ctFs1 = chiTietFlashSaleRepository.save(ChiTietFlashSale.builder()
                .maFlashSaleId(fs.getId())
                .maBienTheId(btFs1.getId())
                .giaFlashSale(new BigDecimal("150000"))
                .soLuongMoBan(10)
                .soLuongDaBan(5) // Giả lập đã bán 5 suất (trong đó đơn này mua 2 suất)
                .build());

        // Biến thể btFs2 cũng nằm trong cùng đợt Flash Sale để chứng minh dù có biến thể Flash Sale khác vẫn KHÔNG cho đổi
        chiTietFlashSaleRepository.save(ChiTietFlashSale.builder()
                .maFlashSaleId(fs.getId())
                .maBienTheId(btFs2.getId())
                .giaFlashSale(new BigDecimal("150000"))
                .soLuongMoBan(10)
                .soLuongDaBan(1)
                .build());

        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH").orElseThrow();
        donHangFs = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-FS-RMA-" + ts)
                .khachHang(khachHang)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusMinutes(30))
                .build());

        // Lưu ý: tên sản phẩm KHÔNG chứa chữ "flash sale" để kiểm chứng logic nhận diện theo giá & chi tiết Flash Sale
        ctDonFs = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangFs.getId())
                .maBienTheId(btFs1.getId())
                .maSku(btFs1.getMaSku())
                .tenSanPham("Áo Thun Phối Màu")
                .donGia(new BigDecimal("150000"))
                .soLuong(2)
                .thanhTien(new BigDecimal("300000"))
                .build());
    }

    private void ensureTrangThai(String ma, String ten, String hex) {
        if (!trangThaiDonHangRepository.existsByMaTrangThai(ma)) {
            trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                    .maTrangThai(ma)
                    .tenTrangThai(ten)
                    .maMauHex(hex)
                    .build());
        }
    }

    @Test
    @DisplayName("1. Sản phẩm Flash Sale không cho đổi sang sản phẩm/biến thể khác ngay cả khi biến thể khác đang trong Flash Sale")
    void testFlashSaleKhongChoPhepDoiHang_KeCaCoBienTheFlashSaleKhac() {
        DonHangDoiTraInfoDto formInfo = doiTraService.layThongTinDonHangDeDoiTra(
                donHangFs.getMaDonHang(), khachHang.getId(), null);

        assertEquals(1, formInfo.getDanhSachItem().size());
        ItemDoiTraFormDto itemDto = formInfo.getDanhSachItem().get(0);
        assertEquals("FLASH_SALE", itemDto.getLoaiHang());
        assertFalse(itemDto.isCoBienTheFlashSaleKhaDung());
        assertTrue(itemDto.getDanhSachBienTheDoi().isEmpty(), "Không được gợi ý SKU đổi cho món Flash Sale");

        // Cố tình gửi yêu cầu DOI_HANG sang btFs2 (dù btFs2 cũng đang trong Flash Sale) -> phải bị chặn
        TaoYeuCauDoiTraRequest reqDoi = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangFs.getMaDonHang())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Muốn đổi sang biến thể khác")
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Phố Huế, Hà Nội")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(ctDonFs.getId())
                        .selected(true)
                        .loaiYeuCauItem("DOI_HANG")
                        .maBienTheMoiId(btFs2.getId())
                        .soLuongTra(1)
                        .tinhTrangSanPham("Mặc hơi rộng")
                        .build()))
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> doiTraService.taoYeuCauDoiTra(reqDoi, khachHang.getId(), null));
        assertTrue(ex.getMessage().contains("không cho phép đổi sang sản phẩm/phân loại khác"));
    }

    @Test
    @DisplayName("2. Đơn hỗn hợp (món thường + món Flash Sale): món thường được đổi, món Flash Sale chỉ được hoàn tiền")
    void testDonHonHop_MonThuongDuocDoi_MonFsChiHoanTien() {
        ChiTietDonHang ctDonThuong = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangFs.getId())
                .maBienTheId(btThuong1.getId())
                .maSku(btThuong1.getMaSku())
                .tenSanPham("Quần Kaki Thường RMA")
                .donGia(new BigDecimal("400000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("400000"))
                .build());
        donHangFs.setTongTienHang(new BigDecimal("700000"));
        donHangFs.setTongThanhToan(new BigDecimal("700000"));
        donHangRepository.saveAndFlush(donHangFs);

        // Nếu chọn đổi món Flash Sale trong đơn hỗn hợp -> bị chặn
        TaoYeuCauDoiTraRequest reqSai = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangFs.getMaDonHang())
                .loaiDoiTra("HON_HOP")
                .lyDo("Đổi đồ")
                .items(List.of(
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctDonThuong.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btThuong2.getId()).tinhTrangSanPham("Đổi size").build(),
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctDonFs.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btFs2.getId()).tinhTrangSanPham("Đổi màu").build()
                ))
                .build();
        assertThrows(IllegalArgumentException.class,
                () -> doiTraService.taoYeuCauDoiTra(reqSai, khachHang.getId(), null));

        // Đổi món thường + Trả hoàn tiền món Flash Sale -> hợp lệ (HON_HOP)
        TaoYeuCauDoiTraRequest reqHopLe = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangFs.getMaDonHang())
                .loaiDoiTra("HON_HOP")
                .lyDo("Đổi quần lỗi và trả áo Flash Sale")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("KHACH TEST")
                .tenNguoiNhan(khachHang.getHoTen()).soDienThoaiNhan(khachHang.getSoDienThoai()).diaChiNhanHang("123 Phố Huế")
                .items(List.of(
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctDonThuong.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btThuong2.getId()).tinhTrangSanPham("Chật cạp").build(),
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctDonFs.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Không hợp dáng").build()
                ))
                .build();

        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(reqHopLe, khachHang.getId(), null);
        assertEquals("HON_HOP", rma.getLoaiDoiTra());
        assertEquals(0, new BigDecimal("150000").compareTo(rma.getSoTienHoan()));

        YeuCauDoiTraDetailDto detail = doiTraService.layChiTietRmaTheoIdChoAdmin(rma.getId());
        assertTrue(detail.isCoSanPhamFlashSale());
        assertEquals(1, detail.getDanhSachSanPhamDoiTra().stream().filter(ChiTietSanPhamDoiTraDto::isLaSanPhamFlashSale).count());
    }

    @Test
    @DisplayName("3. Admin xác nhận hàng Flash Sale còn bán được (CON_DUNG_DUOC) -> cộng lại tồn kho VÀ cộng lại suất Flash Sale")
    void testAdminXacNhanConBanDuoc_CongTonKhoVaCongLaiFlashSale() {
        int tonKhoBanDau = btFs1.getSoLuong(); // 18
        int daBanFsBanDau = ctFs1.getSoLuongDaBan(); // 5 (tức còn lại 10 - 5 = 5)

        YeuCauDoiTra rma = taoVaDuaRmaFsToiDangXuLy(2);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ketQuaKiemDinh("CON_DUNG_DUOC")
                .nhapLaiKho(true)
                .maGiaoDichNganHang("TXN-REF-FS-001")
                .hinhAnhBill("/uploads/bills/test-fs-1.jpg")
                .ghiChuAdmin("Kiểm định hàng còn nguyên tem mác, nhập kho bán tiếp")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        BienTheSanPham btSau = bienTheSanPhamRepository.findById(btFs1.getId()).orElseThrow();
        ChiTietFlashSale ctFsSau = chiTietFlashSaleRepository.findById(ctFs1.getId()).orElseThrow();
        YeuCauDoiTra rmaSau = doiTraService.layChiTietRmaTheoIdChoAdmin(rma.getId()).getYeuCauDoiTra();

        assertEquals(tonKhoBanDau + 2, btSau.getSoLuong(), "Tồn kho biến thể phải được cộng lại +2");
        assertEquals(daBanFsBanDau - 2, ctFsSau.getSoLuongDaBan(), "Số lượng đã bán Flash Sale phải giảm -2 để cộng lại suất Flash Sale");
        assertTrue(rmaSau.getGhiChuAdmin().contains("cộng lại 2 suất Flash Sale"));
    }

    @Test
    @DisplayName("4. Admin xác nhận hàng Flash Sale không còn bán được (PHE_PHAM_HONG) -> giữ nguyên mức đã trừ, không cộng lại kho & Flash Sale")
    void testAdminXacNhanKhongBanDuoc_KhongCongLaiTonKhoVaFlashSale() {
        int tonKhoBanDau = btFs1.getSoLuong(); // 18
        int daBanFsBanDau = ctFs1.getSoLuongDaBan(); // 5

        YeuCauDoiTra rma = taoVaDuaRmaFsToiDangXuLy(2);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ketQuaKiemDinh("PHE_PHAM_HONG")
                .nhapLaiKho(false)
                .maGiaoDichNganHang("TXN-REF-FS-002")
                .hinhAnhBill("/uploads/bills/test-fs-2.jpg")
                .ghiChuAdmin("Hàng bị rách hỏng nặng không thể bán tiếp, lập biên bản xuất hủy")
                .build(), adminActor);

        entityManager.flush();
        entityManager.clear();

        BienTheSanPham btSau = bienTheSanPhamRepository.findById(btFs1.getId()).orElseThrow();
        ChiTietFlashSale ctFsSau = chiTietFlashSaleRepository.findById(ctFs1.getId()).orElseThrow();
        YeuCauDoiTra rmaSau = doiTraService.layChiTietRmaTheoIdChoAdmin(rma.getId()).getYeuCauDoiTra();

        assertEquals(tonKhoBanDau, btSau.getSoLuong(), "Hàng hỏng không được cộng lại tồn kho (và không trừ thêm lần 2)");
        assertEquals(daBanFsBanDau, ctFsSau.getSoLuongDaBan(), "Hàng hỏng không được hoàn lại suất Flash Sale (giữ nguyên số lượng đã trừ)");
        assertTrue(rmaSau.getGhiChuAdmin().contains("Giữ nguyên mức đã trừ tồn kho & suất Flash Sale"));
    }

    @Test
    @DisplayName("5. Detail DTO gán đúng cờ laSanPhamFlashSale=true cho món Flash Sale và false cho món thường")
    void testDetailDtoFlagFlashSale() {
        YeuCauDoiTra rmaFs = taoVaDuaRmaFsToiDangXuLy(1);
        YeuCauDoiTraDetailDto detailFs = doiTraService.layChiTietRmaTheoIdChoAdmin(rmaFs.getId());
        assertTrue(detailFs.isCoSanPhamFlashSale());
        assertTrue(detailFs.getDanhSachSanPhamDoiTra().get(0).isLaSanPhamFlashSale());

        // Tạo đơn thường & RMA thường
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH").orElseThrow();
        DonHang dhThuong = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-NOR-ONLY-" + System.nanoTime())
                .khachHang(khachHang)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("400000"))
                .tongThanhToan(new BigDecimal("400000"))
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế")
                .ngayTao(LocalDateTime.now().minusMinutes(10))
                .build());
        ChiTietDonHang ctdhThuong = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhThuong.getId())
                .maBienTheId(btThuong1.getId())
                .maSku(btThuong1.getMaSku())
                .tenSanPham("Quần Kaki Thường RMA")
                .donGia(new BigDecimal("400000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("400000"))
                .build());

        YeuCauDoiTra rmaThuong = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(dhThuong.getMaDonHang())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Đổi quần lỗi")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("KHACH TEST")
                .tenNguoiNhan(khachHang.getHoTen()).soDienThoaiNhan(khachHang.getSoDienThoai()).diaChiNhanHang("123 Phố Huế")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(ctdhThuong.getId()).selected(true).soLuongTra(1)
                        .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btThuong2.getId()).tinhTrangSanPham("Rộng").build()))
                .build(), khachHang.getId(), null);

        YeuCauDoiTraDetailDto detailThuong = doiTraService.layChiTietRmaTheoIdChoAdmin(rmaThuong.getId());
        assertFalse(detailThuong.isCoSanPhamFlashSale());
        assertFalse(detailThuong.getDanhSachSanPhamDoiTra().get(0).isLaSanPhamFlashSale());
    }

    private YeuCauDoiTra taoVaDuaRmaFsToiDangXuLy(int soLuongTra) {
        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangFs.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Sản phẩm bị lỗi chỉ may, muốn trả hàng hoàn tiền")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("KHACH TEST")
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Phố Huế, Hà Nội")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(ctDonFs.getId())
                        .selected(true)
                        .loaiYeuCauItem("TRA_HANG_HOAN_TIEN")
                        .soLuongTra(soLuongTra)
                        .tinhTrangSanPham("Bị lỗi chỉ may")
                        .build()))
                .build(), khachHang.getId(), null);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận đơn trả Flash Sale").build(), adminActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận hàng hoàn về kho").build(), adminActor);
        return rma;
    }
}
