package vn.fpoly.simplain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.entity.VoucherSoHuu;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.repository.VoucherSoHuuRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Hoàn lượt dùng voucher: đảo ngược đúng phần đã ghi nhận lúc đặt đơn.
 */
@ExtendWith(MockitoExtension.class)
class HoanLuotVoucherTest {

    @Mock
    private MaGiamGiaRepository maGiamGiaRepository;
    @Mock
    private VoucherSoHuuRepository voucherSoHuuRepository;
    @Mock
    private KhachHangRepository khachHangRepository;
    @Mock
    private DonHangRepository donHangRepository;

    @InjectMocks
    private VoucherKhachHangService voucherKhachHangService;

    @Test
    @DisplayName("Trừ 1 lượt đã dùng, trả lại ngân sách và đưa voucher trong ví về chưa sử dụng")
    void hoanLuotVaNganSachVaVi() {
        MaGiamGia voucher = MaGiamGia.builder().id(5L).maCode("GIAM50K")
                .soLuongDaDung(3).nganSachDaDung(new BigDecimal("120000")).build();
        VoucherSoHuu vsh = VoucherSoHuu.builder().id(40L).maKhachHangId(9L).maGiamGiaId(5L)
                .daSuDung(true).ngaySuDung(LocalDateTime.now()).build();

        when(maGiamGiaRepository.findById(5L)).thenReturn(Optional.of(voucher));
        when(voucherSoHuuRepository.findFirstByMaKhachHangIdAndMaGiamGiaIdAndDaSuDungTrueOrderByNgaySuDungDesc(9L, 5L))
                .thenReturn(Optional.of(vsh));

        voucherKhachHangService.hoanLuotSuDungVoucher(5L, 9L, new BigDecimal("50000"));

        assertEquals(2, voucher.getSoLuongDaDung());
        assertEquals(0, new BigDecimal("70000").compareTo(voucher.getNganSachDaDung()));
        assertFalse(vsh.getDaSuDung());
        assertNull(vsh.getNgaySuDung());
        verify(maGiamGiaRepository).saveAndFlush(voucher);
        verify(voucherSoHuuRepository).saveAndFlush(vsh);
    }

    @Test
    @DisplayName("Không để số lượt đã dùng và ngân sách đã dùng xuống âm")
    void khongXuongAm() {
        MaGiamGia voucher = MaGiamGia.builder().id(6L).maCode("GIAM10")
                .soLuongDaDung(0).nganSachDaDung(new BigDecimal("10000")).build();
        when(maGiamGiaRepository.findById(6L)).thenReturn(Optional.of(voucher));

        voucherKhachHangService.hoanLuotSuDungVoucher(6L, null, new BigDecimal("50000"));

        assertEquals(0, voucher.getSoLuongDaDung());
        assertEquals(0, BigDecimal.ZERO.compareTo(voucher.getNganSachDaDung()));
        verifyNoInteractions(voucherSoHuuRepository);
    }
}
