package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.ChiTietDonHang;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.TrangThaiDonHang;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.ChiTietDonHangRepository;
import vn.fpoly.simplain.repository.LichSuTrangThaiDonHangRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Đơn online chỉ trừ kho khi xác nhận đơn (không cần CSDL). */
@DisplayName("Tồn kho đơn online: trừ khi xác nhận")
class TonKhoDonHangServiceTest {

    private LichSuTrangThaiDonHangRepository lichSuRepo;
    private ChiTietDonHangRepository chiTietRepo;
    private BienTheSanPhamRepository bienTheRepo;
    private TonKhoDonHangService service;

    @BeforeEach
    void setUp() {
        lichSuRepo = mock(LichSuTrangThaiDonHangRepository.class);
        chiTietRepo = mock(ChiTietDonHangRepository.class);
        bienTheRepo = mock(BienTheSanPhamRepository.class);
        service = new TonKhoDonHangService(lichSuRepo, chiTietRepo, bienTheRepo);
    }

    private DonHang don(String maTrangThai) {
        return DonHang.builder().id(7L).maDonHang("DH7").loaiDonHang("ONLINE")
                .trangThaiDonHang(TrangThaiDonHang.builder().maTrangThai(maTrangThai).build())
                .build();
    }

    private void coDanhDauChuaTru(boolean co) {
        when(lichSuRepo.existsByDonHang_IdAndGhiChuContaining(7L, TonKhoDonHangService.GHI_CHU_CHUA_TRU_KHO)).thenReturn(co);
    }

    @Test
    @DisplayName("Đơn mới chờ xác nhận chưa trừ kho; đơn cũ (không có đánh dấu) coi như đã trừ")
    void nhanBietChuaTruKho() {
        coDanhDauChuaTru(true);
        assertTrue(service.chuaTruKho(don("CHO_XAC_NHAN")));
        assertFalse(service.chuaTruKho(don("DANG_XU_LY")), "Đã xác nhận thì kho đã trừ");

        coDanhDauChuaTru(false);
        assertFalse(service.chuaTruKho(don("CHO_XAC_NHAN")), "Đơn cũ đã trừ kho lúc đặt");
    }

    @Test
    @DisplayName("Xác nhận đơn: trừ kho gộp theo biến thể")
    void xacNhanTruKho() {
        coDanhDauChuaTru(true);
        when(chiTietRepo.findByMaDonHangId(7L)).thenReturn(List.of(
                ChiTietDonHang.builder().maBienTheId(1L).maSku("A").soLuong(2).build(),
                ChiTietDonHang.builder().maBienTheId(1L).maSku("A").soLuong(1).build(),
                ChiTietDonHang.builder().maBienTheId(2L).maSku("B").soLuong(4).build()));
        when(bienTheRepo.truTonKhoGiuNguCanh(anyLong(), anyInt())).thenReturn(1);

        assertTrue(service.truKhoKhiXacNhan(don("CHO_XAC_NHAN"), true));
        verify(bienTheRepo).truTonKhoGiuNguCanh(1L, 3);
        verify(bienTheRepo).truTonKhoGiuNguCanh(2L, 4);
    }

    @Test
    @DisplayName("Thiếu hàng khi xác nhận: hoàn phần đã trừ và báo lỗi")
    void thieuHangBaoLoi() {
        coDanhDauChuaTru(true);
        when(chiTietRepo.findByMaDonHangId(7L)).thenReturn(List.of(
                ChiTietDonHang.builder().maBienTheId(1L).maSku("A").soLuong(2).build(),
                ChiTietDonHang.builder().maBienTheId(2L).maSku("B").soLuong(5).build()));
        when(bienTheRepo.truTonKhoGiuNguCanh(1L, 2)).thenReturn(1);
        when(bienTheRepo.truTonKhoGiuNguCanh(2L, 5)).thenReturn(0);
        when(bienTheRepo.findById(2L)).thenReturn(Optional.of(BienTheSanPham.builder().id(2L).soLuong(3).build()));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.truKhoKhiXacNhan(don("CHO_XAC_NHAN"), true));
        assertTrue(ex.getMessage().contains("chỉ còn 3"));
        verify(bienTheRepo).hoanTonKhoGiuNguCanh(1L, 2);

        // Xác nhận tự động sau thanh toán: không báo lỗi, trả về false để giữ đơn chờ xác nhận
        assertFalse(service.truKhoKhiXacNhan(don("CHO_XAC_NHAN"), false));
    }

    @Test
    @DisplayName("Đơn đã trừ kho thì xác nhận không trừ lần nữa")
    void khongTruLaiLan2() {
        coDanhDauChuaTru(false);
        assertTrue(service.truKhoKhiXacNhan(don("CHO_XAC_NHAN"), true));
        verify(bienTheRepo, never()).truTonKhoGiuNguCanh(anyLong(), anyInt());
        verifyNoInteractions(chiTietRepo);
        verify(bienTheRepo, never()).hoanTonKhoGiuNguCanh(eq(1L), anyInt());
    }
}
