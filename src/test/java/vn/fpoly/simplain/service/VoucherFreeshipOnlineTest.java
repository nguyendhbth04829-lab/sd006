package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.fpoly.simplain.dto.CheckoutTinhTienResponse;
import vn.fpoly.simplain.dto.HoiVienResponse;
import vn.fpoly.simplain.dto.PhiVanChuyenDto;
import vn.fpoly.simplain.dto.ValidateVoucherResultDto;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.repository.VoucherSoHuuRepository;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Mã freeship khi đặt hàng online: chỉ trừ vào phí vận chuyển, không trừ vào tiền hàng,
 * không vượt quá phí ship, và chưa có địa chỉ (chưa có phí ship) thì không áp dụng được.
 * Kiểm tra cả API áp mã (kiemTraVoucherOnline) lẫn công thức tính tiền dùng khi tạo đơn (DonHangService.tinhToanChiPhi).
 * Không cần CSDL.
 */
@DisplayName("Voucher freeship khi đặt hàng online")
class VoucherFreeshipOnlineTest {

    private static final BigDecimal TIEN_HANG = new BigDecimal("350000");

    private MaGiamGiaRepository maGiamGiaRepository;
    private VoucherKhachHangService voucherService;
    private PhiVanChuyenService phiVanChuyenService;
    private LoyaltyHoiVienService loyaltyHoiVienService;
    private DonHangService donHangService;

    @BeforeEach
    void setUp() throws Exception {
        maGiamGiaRepository = mock(MaGiamGiaRepository.class);
        voucherService = new VoucherKhachHangService(maGiamGiaRepository, mock(VoucherSoHuuRepository.class),
                mock(KhachHangRepository.class), mock(DonHangRepository.class));
        phiVanChuyenService = mock(PhiVanChuyenService.class);
        loyaltyHoiVienService = mock(LoyaltyHoiVienService.class);
        donHangService = taoDonHangService();

        // Chưa có tỉnh/thành: chưa có phí ship
        when(phiVanChuyenService.tinhPhi(isNull(), anyBoolean(), any())).thenReturn(PhiVanChuyenDto.builder()
                .daCoDiaChi(false).phiGiaoHang(BigDecimal.ZERO).phiThuHoCod(BigDecimal.ZERO).tongPhi(BigDecimal.ZERO).build());
        coPhiShip("Hà Nội", "20000");
        coPhiShip("TP. Hồ Chí Minh", "40000");
    }

    /** DonHangService có nhiều phụ thuộc: chỉ cần voucher, phí ship và Coolcash thật/giả lập, còn lại để mock. */
    private DonHangService taoDonHangService() throws Exception {
        Constructor<?> ctor = DonHangService.class.getDeclaredConstructors()[0];
        Object[] args = new Object[ctor.getParameterCount()];
        Class<?>[] types = ctor.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            if (types[i] == VoucherKhachHangService.class) args[i] = voucherService;
            else if (types[i] == PhiVanChuyenService.class) args[i] = phiVanChuyenService;
            else if (types[i] == LoyaltyHoiVienService.class) args[i] = loyaltyHoiVienService;
            else args[i] = mock(types[i]);
        }
        return (DonHangService) ctor.newInstance(args);
    }

    private void coPhiShip(String tinh, String phi) {
        when(phiVanChuyenService.tinhPhi(eq(tinh), anyBoolean(), any())).thenReturn(PhiVanChuyenDto.builder()
                .daCoDiaChi(true).tinhThanh(tinh).phiGiaoHang(new BigDecimal(phi)).phiThuHoCod(BigDecimal.ZERO)
                .tongPhi(new BigDecimal(phi)).build());
    }

    private void coVoucher(String ma, String ten, String loai, String giaTri, String giamToiDa) {
        MaGiamGia v = MaGiamGia.builder().id(99L).maCode(ma).tenVoucher(ten).loaiGiamGia(loai)
                .giaTriGiam(new BigDecimal(giaTri)).giamToiDa(giamToiDa == null ? null : new BigDecimal(giamToiDa))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(1))
                .kichHoat(true).build();
        when(maGiamGiaRepository.findByMaCodeIgnoreCase(anyString())).thenReturn(Optional.of(v));
    }

    private void coFreeship30k() {
        coVoucher("FREESHIP30K", "Miễn phí vận chuyển 30K", "FIXED_AMOUNT", "30000", "30000");
    }

    // ---------------- API áp mã ----------------

    @Test
    @DisplayName("API: chưa có địa chỉ -> từ chối mã freeship, báo chọn địa chỉ, tiền giảm = 0")
    void api_chuaCoDiaChi_tuChoi() {
        coFreeship30k();
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("FREESHIP30K", TIEN_HANG, 7L, false, BigDecimal.ZERO);
        assertFalse(kq.isHopLe());
        assertEquals(0, kq.getTienGiam().signum());
        assertTrue(kq.getThongBao().contains("Vui lòng chọn địa chỉ giao hàng trước khi dùng mã freeship"));
    }

    @Test
    @DisplayName("API: phí ship nhỏ hơn mức giảm -> chỉ giảm bằng phí ship")
    void api_phiShipNhoHonMucGiam() {
        coVoucher("FREESHIP50K", "Miễn phí vận chuyển 50K", "FIXED_AMOUNT", "50000", "50000");
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("FREESHIP50K", TIEN_HANG, 7L, true, new BigDecimal("20000"));
        assertTrue(kq.isHopLe());
        assertEquals(0, new BigDecimal("20000").compareTo(kq.getTienGiam()));
        // Tổng = hàng + ship - giảm ship = 350.000 (tiền hàng không bị trừ)
        assertEquals(0, TIEN_HANG.compareTo(kq.getTongThanhToanMoi()));
    }

    @Test
    @DisplayName("API: đã có địa chỉ, phí ship lớn hơn mức giảm -> giảm đúng giá trị mã")
    void api_daCoDiaChi() {
        coFreeship30k();
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("FREESHIP30K", TIEN_HANG, 7L, true, new BigDecimal("40000"));
        assertTrue(kq.isHopLe());
        assertTrue(kq.isVoucherVanChuyen());
        assertEquals(0, new BigDecimal("30000").compareTo(kq.getTienGiam()));
        assertEquals(0, new BigDecimal("360000").compareTo(kq.getTongThanhToanMoi()));
    }

    @Test
    @DisplayName("API: mã freeship theo % tính trên phí ship, không tính trên tiền hàng")
    void api_freeshipPhanTramTinhTrenPhiShip() {
        coVoucher("FREESHIP50", "Giảm 50% phí vận chuyển", "PERCENT", "50", "15000");
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("FREESHIP50", TIEN_HANG, 7L, true, new BigDecimal("20000"));
        assertTrue(kq.isHopLe());
        assertEquals(0, new BigDecimal("10000").compareTo(kq.getTienGiam()));
    }

    @Test
    @DisplayName("API: mã giảm tiền hàng thường không phụ thuộc địa chỉ")
    void api_maThuongKhongCanDiaChi() {
        coVoucher("COOL20", "Giảm 20% tối đa 40K", "PERCENT", "20", "40000");
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("COOL20", TIEN_HANG, 7L, false, BigDecimal.ZERO);
        assertTrue(kq.isHopLe());
        assertFalse(kq.isVoucherVanChuyen());
        assertEquals(0, new BigDecimal("40000").compareTo(kq.getTienGiam()));
    }

    @Test
    @DisplayName("API: khách chưa đăng nhập -> từ chối áp voucher")
    void api_chuaDangNhap_tuChoi() {
        coVoucher("COOL20", "Giảm 20% tối đa 40K", "PERCENT", "20", "40000");
        ValidateVoucherResultDto kq = voucherService.kiemTraVoucherOnline("COOL20", TIEN_HANG, null, false, BigDecimal.ZERO);
        assertFalse(kq.isHopLe());
        assertEquals(0, kq.getTienGiam().signum());
        assertTrue(kq.getThongBao().contains("khách hàng có tài khoản"));
    }

    // ---------------- Tính tiền ở bước tạo đơn ----------------

    @Test
    @DisplayName("Tạo đơn: chưa có địa chỉ -> mã freeship không hợp lệ, tổng giữ nguyên 350.000 (không thành 320.000)")
    void tinhTien_chuaCoDiaChi() {
        coFreeship30k();
        CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP30K", BigDecimal.ZERO, 7L, null, true);
        assertFalse(r.isHopLe());
        assertFalse(r.isVoucherVanChuyen());
        assertEquals(0, r.getTienGiamGia().signum());
        assertEquals(0, TIEN_HANG.compareTo(r.getTongThanhToan()));
        assertTrue(r.getThongBao().contains("Vui lòng chọn địa chỉ giao hàng"));
    }

    @Test
    @DisplayName("Tạo đơn: phí ship 20.000 < mã 30.000 -> chỉ giảm 20.000, tổng = tiền hàng")
    void tinhTien_phiShipNhoHonMucGiam() {
        coFreeship30k();
        CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP30K", BigDecimal.ZERO, 7L, "Hà Nội", true);
        assertTrue(r.isHopLe());
        assertTrue(r.isVoucherVanChuyen());
        assertEquals(0, new BigDecimal("20000").compareTo(r.getTienGiamGia()));
        assertEquals(0, new BigDecimal("20000").compareTo(r.getPhiVanChuyen()));
        assertEquals(0, TIEN_HANG.compareTo(r.getTongThanhToan()));
    }

    @Test
    @DisplayName("Tạo đơn: phí ship 40.000, mã 30.000 -> Tổng = 350.000 - 30.000 + 40.000 = 360.000")
    void tinhTien_daCoDiaChi() {
        coFreeship30k();
        CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP30K", BigDecimal.ZERO, 7L, "TP. Hồ Chí Minh", true);
        assertTrue(r.isHopLe());
        assertEquals(0, new BigDecimal("30000").compareTo(r.getTienGiamGia()));
        assertEquals(0, new BigDecimal("40000").compareTo(r.getPhiVanChuyen()));
        assertEquals(0, new BigDecimal("360000").compareTo(r.getTongThanhToan()));
    }

    @Test
    @DisplayName("Tạo đơn: mã freeship không làm giảm hạn mức Coolcash trên tiền hàng")
    void tinhTien_freeshipVaCoolcash() {
        coFreeship30k();
        HoiVienResponse hv = new HoiVienResponse();
        hv.setSoDuCoolcash(new BigDecimal("1000000"));
        when(loyaltyHoiVienService.layThongTinHoiVien(7L)).thenReturn(hv);
        CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP30K", new BigDecimal("1000000"), 7L, "TP. Hồ Chí Minh", true);
        // Coolcash dùng tối đa bằng tiền hàng (350.000), freeship trừ 30.000 trên phí ship 40.000 -> còn 10.000
        assertEquals(0, TIEN_HANG.compareTo(r.getTienCoolcashDung()));
        assertEquals(0, new BigDecimal("10000").compareTo(r.getTongThanhToan()));
    }

    @Test
    @DisplayName("Tạo đơn: mã FREESHIP cũ cũng cần địa chỉ, và chỉ trừ một lần")
    void tinhTien_maFreeshipCu() {
        when(maGiamGiaRepository.findByMaCodeIgnoreCase(anyString())).thenReturn(Optional.empty());
        CheckoutTinhTienResponse chuaCo = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP", BigDecimal.ZERO, null, null, true);
        assertFalse(chuaCo.isHopLe());
        assertEquals(0, TIEN_HANG.compareTo(chuaCo.getTongThanhToan()));

        CheckoutTinhTienResponse daCo = donHangService.tinhToanChiPhi(TIEN_HANG, "FREESHIP", BigDecimal.ZERO, null, "Hà Nội", true);
        assertTrue(daCo.isHopLe());
        assertEquals(0, new BigDecimal("20000").compareTo(daCo.getTienGiamGia()));
        assertEquals(0, TIEN_HANG.compareTo(daCo.getTongThanhToan()));
    }
}
