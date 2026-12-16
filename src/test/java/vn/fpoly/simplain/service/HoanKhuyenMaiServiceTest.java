package vn.fpoly.simplain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.fpoly.simplain.entity.ChiTietDonHang;
import vn.fpoly.simplain.entity.ChiTietFlashSale;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.ChiTietFlashSaleRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * US5.02 / US5.03: hủy đơn hoặc giao thất bại thì trả lại lượt voucher và suất Flash Sale.
 */
@ExtendWith(MockitoExtension.class)
class HoanKhuyenMaiServiceTest {

    @Mock
    private VoucherKhachHangService voucherKhachHangService;

    @Mock
    private ChiTietFlashSaleRepository chiTietFlashSaleRepository;

    @InjectMocks
    private HoanKhuyenMaiService hoanKhuyenMaiService;

    private static final LocalDateTime NGAY_DAT = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Test
    @DisplayName("Đơn có voucher và món Flash Sale: hoàn 1 lượt voucher, trả đúng số suất, bỏ qua món combo và món giá thường")
    void hoanVoucherVaSuatFlashSale() {
        DonHang dh = DonHang.builder()
                .id(1L).maDonHang("DH001")
                .maGiamGiaId(5L).tienGiamGia(new BigDecimal("50000"))
                .khachHang(KhachHang.builder().id(9L).build())
                .ngayTao(NGAY_DAT)
                .build();

        ChiTietDonHang monFlash = ChiTietDonHang.builder().id(11L).maBienTheId(101L)
                .donGia(new BigDecimal("99000")).soLuong(2).build();
        ChiTietDonHang monThuong = ChiTietDonHang.builder().id(12L).maBienTheId(102L)
                .donGia(new BigDecimal("200000")).soLuong(1).build();
        ChiTietDonHang monCombo = ChiTietDonHang.builder().id(13L).maBienTheId(103L)
                .donGia(new BigDecimal("150000")).soLuong(1).nhomComboToken("COMBO-ABC").build();

        ChiTietFlashSale suat = ChiTietFlashSale.builder().id(77L).maBienTheId(101L)
                .giaFlashSale(new BigDecimal("99000")).soLuongDaBan(10).build();

        when(chiTietFlashSaleRepository.timSuatFlashSaleCuaDonHang(101L, new BigDecimal("99000"), NGAY_DAT))
                .thenReturn(List.of(suat));
        when(chiTietFlashSaleRepository.timSuatFlashSaleCuaDonHang(102L, new BigDecimal("200000"), NGAY_DAT))
                .thenReturn(List.of());
        when(chiTietFlashSaleRepository.hoanSuatFlashSaleAtomic(77L, 2)).thenReturn(1);

        hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(dh, List.of(monFlash, monThuong, monCombo));

        verify(voucherKhachHangService).hoanLuotSuDungVoucher(5L, 9L, new BigDecimal("50000"));
        verify(chiTietFlashSaleRepository).hoanSuatFlashSaleAtomic(77L, 2);
        verify(chiTietFlashSaleRepository, never()).datSuatFlashSaleDaBanVeKhong(anyLong(), anyInt());
        verify(chiTietFlashSaleRepository, never()).timSuatFlashSaleCuaDonHang(eq(103L), any(), any());
    }

    @Test
    @DisplayName("Đơn không dùng voucher: không đụng tới voucher; suất đã bán ít hơn số cần trả thì đưa về 0")
    void khongCoVoucher_suatKhongDuThiVeKhong() {
        DonHang dh = DonHang.builder()
                .id(2L).maDonHang("DH002")
                .maGiamGiaId(5L).tienGiamGia(BigDecimal.ZERO)
                .ngayTao(NGAY_DAT)
                .build();
        ChiTietDonHang monFlash = ChiTietDonHang.builder().id(21L).maBienTheId(201L)
                .donGia(new BigDecimal("79000")).soLuong(3).build();
        ChiTietFlashSale suat = ChiTietFlashSale.builder().id(88L).maBienTheId(201L)
                .giaFlashSale(new BigDecimal("79000")).soLuongDaBan(1).build();

        when(chiTietFlashSaleRepository.timSuatFlashSaleCuaDonHang(201L, new BigDecimal("79000"), NGAY_DAT))
                .thenReturn(List.of(suat));
        when(chiTietFlashSaleRepository.hoanSuatFlashSaleAtomic(88L, 3)).thenReturn(0);

        hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(dh, List.of(monFlash));

        verifyNoInteractions(voucherKhachHangService);
        verify(chiTietFlashSaleRepository).datSuatFlashSaleDaBanVeKhong(88L, 3);
    }

    @Test
    @DisplayName("Trùng nhiều đợt Flash Sale cùng giá: bỏ qua bản ghi đã bán = 0, trừ đúng bản ghi đang có lượt bán")
    void trungNhieuDotFlashSale_boQuaBanGhiBangKhong() {
        DonHang dh = DonHang.builder().id(3L).maDonHang("DH003").ngayTao(NGAY_DAT).build();
        ChiTietDonHang monFlash = ChiTietDonHang.builder().id(31L).maBienTheId(301L)
                .donGia(new BigDecimal("120000")).soLuong(1).build();

        ChiTietFlashSale dotCuTat = ChiTietFlashSale.builder().id(10L).maBienTheId(301L)
                .giaFlashSale(new BigDecimal("120000")).soLuongDaBan(0).build();
        ChiTietFlashSale dotMoiBat = ChiTietFlashSale.builder().id(99L).maBienTheId(301L)
                .giaFlashSale(new BigDecimal("120000")).soLuongDaBan(3).build();

        when(chiTietFlashSaleRepository.timSuatFlashSaleCuaDonHang(301L, new BigDecimal("120000"), NGAY_DAT))
                .thenReturn(List.of(dotCuTat, dotMoiBat));
        when(chiTietFlashSaleRepository.hoanSuatFlashSaleAtomic(10L, 1)).thenReturn(0);
        when(chiTietFlashSaleRepository.hoanSuatFlashSaleAtomic(99L, 1)).thenReturn(1);

        hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(dh, List.of(monFlash));

        verify(chiTietFlashSaleRepository).hoanSuatFlashSaleAtomic(10L, 1);
        verify(chiTietFlashSaleRepository).hoanSuatFlashSaleAtomic(99L, 1);
        verify(chiTietFlashSaleRepository, never()).datSuatFlashSaleDaBanVeKhong(anyLong(), anyInt());
    }
}
