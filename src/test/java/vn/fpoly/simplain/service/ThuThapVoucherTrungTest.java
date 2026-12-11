package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.entity.VoucherSoHuu;
import vn.fpoly.simplain.repository.DonHangRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.repository.VoucherSoHuuRepository;
import vn.fpoly.simplain.util.ThongBaoLoiAnToan;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Thu thập voucher trùng (đã có trong ví / đã dùng / bấm 2 lần): không lỗi SQL, thông báo thân thiện. */
@DisplayName("Thu thập voucher trùng")
class ThuThapVoucherTrungTest {

    private static final long KH = 2L, VC = 14L;
    private MaGiamGiaRepository maGiamGiaRepository;
    private VoucherSoHuuRepository voucherSoHuuRepository;
    private DonHangRepository donHangRepository;
    private VoucherKhachHangService service;

    @BeforeEach
    void setUp() {
        maGiamGiaRepository = mock(MaGiamGiaRepository.class);
        voucherSoHuuRepository = mock(VoucherSoHuuRepository.class);
        donHangRepository = mock(DonHangRepository.class);
        KhachHangRepository khachHangRepository = mock(KhachHangRepository.class);
        service = new VoucherKhachHangService(maGiamGiaRepository, voucherSoHuuRepository, khachHangRepository, donHangRepository);

        KhachHang kh = new KhachHang();
        kh.setId(KH);
        when(khachHangRepository.findById(KH)).thenReturn(Optional.of(kh));
        when(maGiamGiaRepository.findById(VC)).thenReturn(Optional.of(MaGiamGia.builder().id(VC).maCode("FREESHIP30K")
                .tenVoucher("Miễn phí vận chuyển 30K").loaiGiamGia("FIXED_AMOUNT").giaTriGiam(new BigDecimal("30000"))
                .tongSoLuong(100).soLuongDaDung(5).gioiHanMoiUser(3).nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(10))
                .kichHoat(true).build()));
        when(voucherSoHuuRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Đã có trong ví chưa dùng: báo đã thu thập, không ghi CSDL")
    void daCoTrongVi() {
        when(voucherSoHuuRepository.existsByMaKhachHangIdAndMaGiamGiaIdAndDaSuDung(KH, VC, false)).thenReturn(true);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.luuVoucherVaoVi(KH, VC));
        assertTrue(e.getMessage().contains("đã thu thập"));
        verify(voucherSoHuuRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Đã dùng nhưng còn lượt: nạp lại dòng cũ thay vì thêm dòng trùng khóa")
    void daDungConLuotThiNapLai() {
        VoucherSoHuu cu = VoucherSoHuu.builder().id(40L).maKhachHangId(KH).maGiamGiaId(VC)
                .daSuDung(true).ngaySuDung(LocalDateTime.now().minusDays(3)).build();
        when(voucherSoHuuRepository.findFirstByMaKhachHangIdAndMaGiamGiaId(KH, VC)).thenReturn(Optional.of(cu));
        when(donHangRepository.demSoDonApDungVoucherCuaKhachHang(KH, VC)).thenReturn(1L);

        VoucherSoHuu kq = service.luuVoucherVaoVi(KH, VC);
        assertEquals(40L, kq.getId(), "dùng lại đúng dòng cũ");
        assertFalse(kq.getDaSuDung());
        assertNull(kq.getNgaySuDung());
    }

    @Test
    @DisplayName("Đã dùng hết lượt: báo hết lượt, không ghi CSDL")
    void daDungHetLuot() {
        when(donHangRepository.demSoDonApDungVoucherCuaKhachHang(KH, VC)).thenReturn(3L);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.luuVoucherVaoVi(KH, VC));
        assertTrue(e.getMessage().contains("dùng hết lượt"));
        verify(voucherSoHuuRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Bấm 2 lần cùng lúc (trùng khóa): thông báo thân thiện, không lộ SQL")
    void trungKhoaDoBamHaiLan() {
        when(voucherSoHuuRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException(
                "could not execute statement [Cannot insert duplicate key row in object 'dbo.voucher_so_huu']"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.luuVoucherVaoVi(KH, VC));
        assertTrue(e.getMessage().contains("đã thu thập"));
        assertFalse(e.getMessage().toLowerCase().contains("sql") || e.getMessage().contains("dbo."));
    }

    @Test
    @DisplayName("Thông báo lỗi an toàn: lỗi hệ thống không lộ SQL, lỗi nghiệp vụ giữ nguyên")
    void thongBaoLoiAnToan() {
        assertEquals("Lỗi chung", ThongBaoLoiAnToan.tu(new DataIntegrityViolationException("insert into voucher_so_huu ..."), "Lỗi chung"));
        assertEquals("Lỗi chung", ThongBaoLoiAnToan.tu(new IllegalArgumentException("could not execute statement; SQL [x]"), "Lỗi chung"));
        assertEquals("Hết hàng rồi", ThongBaoLoiAnToan.tu(new IllegalArgumentException("Hết hàng rồi"), "Lỗi chung"));
    }
}
