package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.fpoly.simplain.dto.ValidateVoucherResultDto;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.repository.VoucherSoHuuRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Mã miễn phí vận chuyển ở bán tại quầy: chỉ cho đơn giao hàng, chỉ giảm tối đa bằng phí ship (không cần CSDL). */
@DisplayName("Voucher freeship tại quầy")
class VoucherFreeshipTaiQuayTest {

    private MaGiamGiaRepository maGiamGiaRepository;
    private VoucherKhachHangService service;

    @BeforeEach
    void setUp() {
        maGiamGiaRepository = mock(MaGiamGiaRepository.class);
        service = new VoucherKhachHangService(maGiamGiaRepository, mock(VoucherSoHuuRepository.class),
                mock(KhachHangRepository.class), mock(DonHangRepository.class));
    }

    private void coVoucher(String ma, String ten, String loai, String giaTri) {
        MaGiamGia v = MaGiamGia.builder().id(99L).maCode(ma).tenVoucher(ten).loaiGiamGia(loai)
                .giaTriGiam(new BigDecimal(giaTri)).giamToiDa(new BigDecimal(giaTri))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(1))
                .kichHoat(true).build();
        when(maGiamGiaRepository.findByMaCodeIgnoreCase(anyString())).thenReturn(Optional.of(v));
    }

    @Test
    @DisplayName("Nhận tại quầy: mã freeship bị từ chối, tiền giảm = 0")
    void nhanTaiQuayTuChoi() {
        coVoucher("FREESHIP30K", "Miễn phí vận chuyển 30K", "FIXED_AMOUNT", "30000");
        ValidateVoucherResultDto kq = service.kiemTraVoucherTaiQuay("FREESHIP30K", new BigDecimal("750000"), 1L, false, BigDecimal.ZERO);
        assertFalse(kq.isHopLe());
        assertEquals(0, kq.getTienGiam().signum());
        assertTrue(kq.getThongBao().contains("chỉ áp dụng cho đơn giao hàng"));
    }

    @Test
    @DisplayName("Giao hàng chưa có phí ship: chưa áp dụng được")
    void giaoHangChuaCoPhiShip() {
        coVoucher("FREESHIP30K", "Miễn phí vận chuyển 30K", "FIXED_AMOUNT", "30000");
        assertFalse(service.kiemTraVoucherTaiQuay("FREESHIP30K", new BigDecimal("750000"), 1L, true, BigDecimal.ZERO).isHopLe());
    }

    @Test
    @DisplayName("Giao hàng: giảm đúng giá trị mã khi phí ship lớn hơn")
    void giaoHangGiamDungGiaTri() {
        coVoucher("FREESHIP30K", "Miễn phí vận chuyển 30K", "FIXED_AMOUNT", "30000");
        ValidateVoucherResultDto kq = service.kiemTraVoucherTaiQuay("FREESHIP30K", new BigDecimal("750000"), 1L, true, new BigDecimal("35000"));
        assertTrue(kq.isHopLe());
        assertTrue(kq.isVoucherVanChuyen());
        assertEquals(0, kq.getTienGiam().compareTo(new BigDecimal("30000")));
    }

    @Test
    @DisplayName("Giao hàng: mức giảm không vượt quá phí ship thực tế")
    void giaoHangKhongVuotPhiShip() {
        coVoucher("FREESHIP50K", "Miễn phí vận chuyển 50K", "FIXED_AMOUNT", "50000");
        ValidateVoucherResultDto kq = service.kiemTraVoucherTaiQuay("FREESHIP50K", new BigDecimal("750000"), 1L, true, new BigDecimal("25000"));
        assertTrue(kq.isHopLe());
        assertEquals(0, kq.getTienGiam().compareTo(new BigDecimal("25000")));
    }

    @Test
    @DisplayName("Mã giảm tiền hàng thường vẫn dùng được khi nhận tại quầy")
    void maThuongVanDungDuoc() {
        coVoucher("COOL20", "Giảm 20% tối đa 40K", "PERCENT", "20");
        ValidateVoucherResultDto kq = service.kiemTraVoucherTaiQuay("COOL20", new BigDecimal("750000"), 1L, false, BigDecimal.ZERO);
        assertTrue(kq.isHopLe());
        assertFalse(kq.isVoucherVanChuyen());
    }

    @Test
    @DisplayName("Khách vãng lai (chưa chọn khách hàng): từ chối áp voucher")
    void khachVangLaiBiTuChoi() {
        coVoucher("COOL20", "Giảm 20% tối đa 40K", "PERCENT", "20");
        ValidateVoucherResultDto kq = service.kiemTraVoucherTaiQuay("COOL20", new BigDecimal("750000"), null, false, BigDecimal.ZERO);
        assertFalse(kq.isHopLe());
        assertEquals(0, kq.getTienGiam().signum());
        assertTrue(kq.getThongBao().contains("khách hàng có tài khoản"));
    }

    @Test
    @DisplayName("Nhận biết mã freeship theo mã hoặc tên")
    void nhanBietMaFreeship() {
        assertTrue(VoucherKhachHangService.laVoucherVanChuyen("FREESHIP30K", "Miễn phí vận chuyển 30K"));
        assertTrue(VoucherKhachHangService.laVoucherVanChuyen("GIAO0D", "Miễn phí vận chuyển toàn quốc"));
        assertTrue(VoucherKhachHangService.laVoucherVanChuyen("SMPL10-5SLX", "Giảm 40K ship"));
        assertFalse(VoucherKhachHangService.laVoucherVanChuyen("COOL20", "Giảm 20% tối đa 40K"));
        assertFalse(VoucherKhachHangService.laVoucherVanChuyen("SIMPLAIN15", "Giảm 15% cho đơn từ 250k mừng tuần lễ mua sắm"));
    }
}
