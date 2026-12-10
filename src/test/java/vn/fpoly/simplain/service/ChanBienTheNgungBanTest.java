package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.fpoly.simplain.dto.ThemGioHangRequest;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.repository.ChiTietFlashSaleRepository;
import vn.fpoly.simplain.repository.ChiTietGioHangRepository;
import vn.fpoly.simplain.repository.GioHangRepository;
import vn.fpoly.simplain.repository.GoiComboRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;
import vn.fpoly.simplain.repository.SanPhamTrongComboRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Biến thể / sản phẩm đã ngưng bán thì không thêm được vào giỏ, kể cả khi còn tồn kho. */
@DisplayName("Chặn thêm giỏ biến thể ngưng bán")
class ChanBienTheNgungBanTest {

    private static final long BT = 4577L, SP = 2843L;
    private BienTheSanPhamService bienTheSanPhamService;
    private SanPhamRepository sanPhamRepository;
    private ChiTietGioHangRepository chiTietGioHangRepository;
    private GioHangService service;

    @BeforeEach
    void setUp() {
        bienTheSanPhamService = mock(BienTheSanPhamService.class);
        sanPhamRepository = mock(SanPhamRepository.class);
        chiTietGioHangRepository = mock(ChiTietGioHangRepository.class);
        service = new GioHangService(mock(GioHangRepository.class), chiTietGioHangRepository, mock(GoiComboRepository.class),
                bienTheSanPhamService, mock(ChiTietFlashSaleRepository.class), mock(FlashSaleService.class),
                sanPhamRepository, mock(SanPhamTrongComboRepository.class));
    }

    private ThemGioHangRequest yeuCau() {
        ThemGioHangRequest req = new ThemGioHangRequest();
        req.setMaBienTheId(BT);
        req.setSoLuong(1);
        return req;
    }

    @Test
    @DisplayName("Biến thể kich_hoat = false: báo ngừng kinh doanh, không ghi giỏ")
    void bienTheNgungBan() {
        BienTheSanPham bt = BienTheSanPham.builder().id(BT).maSanPhamId(SP).soLuong(22).kichHoat(false).build();
        when(bienTheSanPhamService.layTheoId(BT)).thenReturn(bt);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.themBienTheVaoGio(2L, null, yeuCau()));
        assertTrue(e.getMessage().contains("ngừng kinh doanh"));
        verify(chiTietGioHangRepository, never()).save(any());
    }

    @Test
    @DisplayName("Sản phẩm cha ngưng bán: báo ngừng kinh doanh kèm tên sản phẩm, không ghi giỏ")
    void sanPhamNgungBan() {
        BienTheSanPham bt = BienTheSanPham.builder().id(BT).maSanPhamId(SP).soLuong(22).kichHoat(true).build();
        when(bienTheSanPhamService.layTheoId(BT)).thenReturn(bt);
        SanPham sp = new SanPham();
        sp.setId(SP);
        sp.setTenSanPham("Kính Mát Wayfarer Đen");
        sp.setKichHoat(false);
        when(sanPhamRepository.findById(SP)).thenReturn(Optional.of(sp));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.themBienTheVaoGio(2L, null, yeuCau()));
        assertTrue(e.getMessage().contains("Kính Mát Wayfarer Đen"));
        assertTrue(e.getMessage().contains("ngừng kinh doanh"));
        verify(chiTietGioHangRepository, never()).save(any());
    }
}
