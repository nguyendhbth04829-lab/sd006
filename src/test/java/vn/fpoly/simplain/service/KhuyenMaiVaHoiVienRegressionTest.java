package vn.fpoly.simplain.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử hồi quy Nhóm 6: Flash Sale, Voucher, Combo & Hội viên")
class KhuyenMaiVaHoiVienRegressionTest {

    @Autowired private FlashSaleService flashSaleService;
    @Autowired private MaGiamGiaService maGiamGiaService;
    @Autowired private VoucherKhachHangService voucherKhachHangService;
    @Autowired private GoiComboService goiComboService;

    @Autowired private FlashSaleRepository flashSaleRepository;
    @Autowired private ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private VoucherSoHuuRepository voucherSoHuuRepository;
    @Autowired private BienTheSanPhamRepository bienTheRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;
    @Autowired private KhachHangRepository khachHangRepository;
    @Autowired private jakarta.persistence.EntityManager entityManager;
    @Autowired private MockMvc mockMvc;

    private String suffix;
    private DanhMuc dm;
    private SanPham spActive1;
    private SanPham spActive2;
    private SanPham spInactive;
    private BienTheSanPham bt1;
    private KhachHang khTest;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        // Tắt các Flash Sale hiện có trong transaction test để tránh xung đột khung giờ
        flashSaleRepository.findAll().forEach(fs -> {
            if (Boolean.TRUE.equals(fs.getKichHoat())) {
                fs.setKichHoat(false);
                flashSaleRepository.save(fs);
            }
        });
        flashSaleRepository.flush();

        dm = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM G6 " + suffix)
                .duongDanSlug("dm-g6-" + suffix.toLowerCase())
                .thuTuHienThi(950)
                .kichHoat(true)
                .build());

        MauSac mau = mauSacRepository.findAll().get(0);
        KichThuoc size = kichThuocRepository.findAll().get(0);

        spActive1 = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPG6A1-" + suffix).tenSanPham("SP G6 Active 1 " + suffix)
                .duongDanSlug("sp-g6-a1-" + suffix.toLowerCase()).maDanhMucId(dm.getId())
                .giaCoBan(new BigDecimal("300000")).chatLieu("Cotton").formDang("Regular Fit")
                .moTaChiTiet("Mo ta san pham active 1 cho test nhom 6").kichHoat(true).build());

        spActive2 = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPG6A2-" + suffix).tenSanPham("SP G6 Active 2 " + suffix)
                .duongDanSlug("sp-g6-a2-" + suffix.toLowerCase()).maDanhMucId(dm.getId())
                .giaCoBan(new BigDecimal("350000")).chatLieu("Cotton").formDang("Regular Fit")
                .moTaChiTiet("Mo ta san pham active 2 cho test nhom 6").kichHoat(true).build());

        spInactive = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPG6OFF-" + suffix).tenSanPham("SP G6 Inactive " + suffix)
                .duongDanSlug("sp-g6-off-" + suffix.toLowerCase()).maDanhMucId(dm.getId())
                .giaCoBan(new BigDecimal("250000")).chatLieu("Cotton").formDang("Regular Fit")
                .moTaChiTiet("Mo ta san pham dang an cho test nhom 6").kichHoat(false).build());

        bt1 = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(spActive1.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCTG6-" + suffix).maVachBarcode("BCG6-" + suffix)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("380000"))
                .soLuong(20).kichHoat(true).build());

        khTest = khachHangRepository.saveAndFlush(KhachHang.builder()
                .maKhachHang("KHG6-" + suffix)
                .hoTen("Khach G6 " + suffix)
                .email("khg6." + suffix.toLowerCase() + "@test.com")
                .soDienThoai("0988" + String.format("%06d", Math.abs(suffix.hashCode()) % 1000000))
                .matKhauHash("$2a$10$abcdefghijklmnopqrstuvwxyz123456")
                .trangThai(1)
                .build());
    }

    @AfterEach
    void tearDown() {
        // @Transactional tự rollback toàn bộ dữ liệu test
    }

    @Test
    @DisplayName("1. Flash Sale hết hạn hoặc chưa đến giờ KHÔNG được rò rỉ ra Storefront; chặn vượt số lượng mở bán")
    void kiemTraFlashSaleHetHanVaGioiHanSoLuong() {
        LocalDateTime now = LocalDateTime.now();

        // Tạo 1 Flash Sale ĐÃ HẾT HẠN nhưng vẫn kichHoat = true
        FlashSale fsHetHan = flashSaleRepository.saveAndFlush(FlashSale.builder()
                .tieuDe("FS Het Han " + suffix)
                .thoiGianBatDau(now.minusHours(5))
                .thoiGianKetThuc(now.minusHours(1))
                .kichHoat(true)
                .build());
        chiTietFlashSaleRepository.saveAndFlush(ChiTietFlashSale.builder()
                .maFlashSaleId(fsHetHan.getId()).maBienTheId(bt1.getId())
                .giaFlashSale(new BigDecimal("150000")).soLuongMoBan(5).soLuongDaBan(0).build());

        assertNull(flashSaleService.layFlashSaleHienTai(), "Flash Sale đã hết hạn KHÔNG được trả về bởi layFlashSaleHienTai()");
        assertTrue(flashSaleService.timChiTietFlashSaleDangApDungCuaBienThe(bt1.getId()).isEmpty());
        assertFalse(flashSaleService.layMapFlashSaleHienTaiTheoBienTheId().containsKey(bt1.getId()));

        // Tạo 1 Flash Sale CHƯA TỚI GIỜ nhưng kichHoat = true
        FlashSale fsTuongLai = flashSaleRepository.saveAndFlush(FlashSale.builder()
                .tieuDe("FS Tuong Lai " + suffix)
                .thoiGianBatDau(now.plusDays(2))
                .thoiGianKetThuc(now.plusDays(3))
                .kichHoat(true)
                .build());
        chiTietFlashSaleRepository.saveAndFlush(ChiTietFlashSale.builder()
                .maFlashSaleId(fsTuongLai.getId()).maBienTheId(bt1.getId())
                .giaFlashSale(new BigDecimal("150000")).soLuongMoBan(5).soLuongDaBan(0).build());

        assertNull(flashSaleService.layFlashSaleHienTai(), "Flash Sale chưa đến giờ KHÔNG được trả về bởi layFlashSaleHienTai()");

        // Tạo 1 Flash Sale ĐANG CHẠY với 2 suất mở bán qua taoMoi() -> phải trả về đúng số lượng chi tiết (không phải 0)
        TaoFlashSaleRequest req = TaoFlashSaleRequest.builder()
                .tieuDe("FS Dang Chay " + suffix)
                .thoiGianBatDau(now.minusMinutes(10))
                .thoiGianKetThuc(now.plusHours(1))
                .kichHoat(true)
                .danhSachChiTiet(List.of(ChiTietFlashSaleFormItem.builder()
                        .maBienTheId(bt1.getId())
                        .giaFlashSale(new BigDecimal("199000"))
                        .soLuongMoBan(2)
                        .build()))
                .build();
        FlashSale fsActive = flashSaleService.taoMoi(req);
        assertNotNull(fsActive.getDanhSachChiTiet());
        assertEquals(1, fsActive.getDanhSachChiTiet().size(), "taoMoi() phải gán lại danhSachChiTiet để thông báo hiển thị đúng số biến thể");

        // Mua đúng 2 suất -> thành công; mua thêm 1 suất -> ném IllegalStateException chặn vượt soLuongMoBan
        flashSaleService.ghiNhanBanFlashSale(bt1.getId(), 2);
        assertThrows(IllegalStateException.class, () -> flashSaleService.ghiNhanBanFlashSale(bt1.getId(), 1));
        assertTrue(flashSaleService.timChiTietFlashSaleDangApDungCuaBienThe(bt1.getId()).isEmpty(),
                "Khi đã bán hết 2/2 suất, biến thể không còn hưởng giá Flash Sale");

        // Sửa soLuongMoBan xuống 1 (< soLuongDaBan = 2) -> phải bị chặn
        TaoFlashSaleRequest reqGiamLo = TaoFlashSaleRequest.builder()
                .tieuDe("FS Dang Chay " + suffix)
                .thoiGianBatDau(now.minusMinutes(10))
                .thoiGianKetThuc(now.plusHours(1))
                .kichHoat(true)
                .danhSachChiTiet(List.of(ChiTietFlashSaleFormItem.builder()
                        .maBienTheId(bt1.getId())
                        .giaFlashSale(new BigDecimal("199000"))
                        .soLuongMoBan(1)
                        .build()))
                .build();
        assertThrows(IllegalArgumentException.class, () -> flashSaleService.capNhat(fsActive.getId(), reqGiamLo));

        // Tạo 1 đợt Flash Sale trùng giờ ở trạng thái TẮT rồi toggleKichHoat() -> phải bị chặn vì trùng khung giờ
        FlashSale fsTrungTat = flashSaleService.taoMoi(TaoFlashSaleRequest.builder()
                .tieuDe("FS Trung Gio Tat " + suffix)
                .thoiGianBatDau(now.minusMinutes(5))
                .thoiGianKetThuc(now.plusMinutes(30))
                .kichHoat(false)
                .danhSachChiTiet(List.of(ChiTietFlashSaleFormItem.builder()
                        .maBienTheId(bt1.getId())
                        .giaFlashSale(new BigDecimal("180000"))
                        .soLuongMoBan(3)
                        .build()))
                .build());
        assertThrows(IllegalArgumentException.class, () -> flashSaleService.toggleKichHoat(fsTrungTat.getId()));
    }

    @Test
    @DisplayName("2. Voucher chặn vượt ngân sách tối đa, phân trang DB đúng khi lọc trạng thái, xóa an toàn khi đã lưu ví & đúng nhãn Tạm ngưng")
    void kiemTraVoucherNganSachPhanTrangXoaVaVi() {
        LocalDateTime now = LocalDateTime.now();

        // 2a. Ngân sách tối đa 100k, đã dùng 90k (còn 10k), voucher giảm 50k -> KHÔNG được cho giảm 50k (lố lên 140k)
        MaGiamGia vNganSach = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("VNS-" + suffix)
                .tenVoucher("Voucher Ngan Sach " + suffix)
                .loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("50000"))
                .giaTriDonToiThieu(new BigDecimal("100000"))
                .tongSoLuong(100)
                .soLuongDaDung(2)
                .gioiHanMoiUser(5)
                .nganSach(new BigDecimal("100000"))
                .nganSachDaDung(new BigDecimal("90000"))
                .ngayBatDau(now.minusDays(1))
                .ngayKetThuc(now.plusDays(5))
                .kichHoat(true)
                .build());

        ValidateVoucherResultDto kq = voucherKhachHangService.kiemTraVaApDungVoucher(
                vNganSach.getMaCode(), new BigDecimal("200000"), khTest.getId());
        assertFalse(kq.isHopLe(), "Không được cho áp dụng voucher khi nganSachDaDung + tienGiam > nganSach");
        assertThrows(IllegalStateException.class,
                () -> voucherKhachHangService.ghiNhanSuDungVoucher(vNganSach.getId(), khTest.getId(), new BigDecimal("50000")));

        // 2b. Xóa voucher chưa ai dùng (soLuongDaDung = 0) nhưng đã có khách bấm lưu vào ví -> xóa sạch không lỗi FK
        MaGiamGia vDaLuu = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("VDEL-" + suffix)
                .tenVoucher("Voucher Xoa An Toan " + suffix)
                .loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("20000"))
                .giaTriDonToiThieu(new BigDecimal("100000"))
                .tongSoLuong(50)
                .soLuongDaDung(0)
                .ngayBatDau(now.minusDays(1))
                .ngayKetThuc(now.plusDays(10))
                .kichHoat(true)
                .build());
        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder()
                .maKhachHangId(khTest.getId())
                .maGiamGiaId(vDaLuu.getId())
                .daSuDung(false)
                .ngayNhan(now)
                .build());
        assertDoesNotThrow(() -> maGiamGiaService.xoaMaGiamGia(vDaLuu.getId()));
        assertFalse(maGiamGiaRepository.existsById(vDaLuu.getId()));

        // 2c. Voucher bị Admin tạm tắt trong ví khách hàng ở tab TAT_CA phải mang nhãn TAM_NGUNG (không dán nhãn KHA_DUNG)
        MaGiamGia vTamTat = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("VOFF-" + suffix)
                .tenVoucher("Voucher Tam Tat " + suffix)
                .loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("15000"))
                .giaTriDonToiThieu(new BigDecimal("50000"))
                .tongSoLuong(50)
                .soLuongDaDung(0)
                .ngayBatDau(now.minusDays(1))
                .ngayKetThuc(now.plusDays(10))
                .kichHoat(false)
                .build());
        voucherSoHuuRepository.saveAndFlush(VoucherSoHuu.builder()
                .maKhachHangId(khTest.getId())
                .maGiamGiaId(vTamTat.getId())
                .daSuDung(false)
                .ngayNhan(now)
                .build());
        entityManager.clear();

        List<VoucherKhachHangDto> viTatCa = voucherKhachHangService.layDanhSachViVoucher(khTest.getId(), "TAT_CA");
        VoucherKhachHangDto dtoTamTat = viTatCa.stream()
                .filter(d -> vTamTat.getMaCode().equals(d.getMaCode()))
                .findFirst().orElseThrow();
        assertEquals("TAM_NGUNG", dtoTamTat.getTrangThaiHienThi());
        assertEquals("Tạm ngưng", dtoTamTat.getTrangThaiLabel());
        assertFalse(dtoTamTat.isKhaDung());

        // 2d. Phân trang DB khi lọc theo trạng thái DA_KET_THUC: tạo 1 voucher đã kết thúc trước, rồi 3 voucher đang chạy mới hơn
        MaGiamGia vKetThuc = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("VEND-" + suffix)
                .tenVoucher("Voucher Ket Thuc " + suffix)
                .loaiGiamGia("FIXED_AMOUNT")
                .giaTriGiam(new BigDecimal("10000"))
                .giaTriDonToiThieu(new BigDecimal("50000"))
                .tongSoLuong(10).soLuongDaDung(0)
                .ngayBatDau(now.minusDays(10)).ngayKetThuc(now.minusDays(2))
                .kichHoat(true).build());
        for (int i = 1; i <= 3; i++) {
            maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                    .maCode("VACT" + i + "-" + suffix)
                    .tenVoucher("Voucher Active " + i + " " + suffix)
                    .loaiGiamGia("FIXED_AMOUNT")
                    .giaTriGiam(new BigDecimal("10000"))
                    .giaTriDonToiThieu(new BigDecimal("50000"))
                    .tongSoLuong(10).soLuongDaDung(0)
                    .ngayBatDau(now.minusDays(1)).ngayKetThuc(now.plusDays(10))
                    .kichHoat(true).build());
        }

        // Page size = 2: nếu lọc trên RAM sau khi phân trang 2 dòng mới nhất sẽ trả về 0 dòng; lọc DB phải trả về đúng 1 dòng vKetThuc
        Page<MaGiamGia> pageKetThuc = maGiamGiaService.layDanhSachPhanTrang(
                suffix, null, "DA_KET_THUC", PageRequest.of(0, 2));
        assertEquals(1, pageKetThuc.getTotalElements());
        assertEquals(vKetThuc.getId(), pageKetThuc.getContent().get(0).getId());
    }

    @Test
    @DisplayName("3. Tạo gói Combo chặn sản phẩm đang tạm ẩn/ngừng bán")
    void kiemTraComboChanSanPhamDangAn() {
        TaoGoiComboRequest req = TaoGoiComboRequest.builder()
                .maCombo("COMBO-G6-" + suffix)
                .tenCombo("Combo Test G6 " + suffix)
                .duongDanSlug("combo-test-g6-" + suffix.toLowerCase())
                .soMonQuyDinh(2)
                .giaCombo(new BigDecimal("399000"))
                .kichHoat(true)
                .danhSachSanPhamIds(List.of(spActive1.getId(), spInactive.getId()))
                .build();

        assertThrows(IllegalArgumentException.class, () -> goiComboService.taoMoi(req),
                "Không được phép đưa sản phẩm đang tạm ẩn (kichHoat=false) vào gói Combo");

        // Danh sách sản phẩm khả dụng cho Combo cũng không được chứa sản phẩm đang ẩn
        List<SanPham> dsKhaDung = goiComboService.layTatCaSanPhamKhaDungChoCombo();
        assertFalse(dsKhaDung.stream().anyMatch(p -> spInactive.getId().equals(p.getId())));
        assertTrue(dsKhaDung.stream().anyMatch(p -> spActive1.getId().equals(p.getId())));
    }
}
