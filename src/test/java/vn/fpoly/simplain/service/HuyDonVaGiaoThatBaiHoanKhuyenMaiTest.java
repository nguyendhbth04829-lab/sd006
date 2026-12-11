package vn.fpoly.simplain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.HuyDonHangRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * US5.02 / US5.03:
 * - Giao thất bại: hoàn kho, hoàn Coolcash, hoàn lượt voucher và suất Flash Sale.
 * - Khách hủy đơn: xét "đã trả trước" theo TRẠNG THÁI THANH TOÁN, không theo phương thức.
 */
@ExtendWith(MockitoExtension.class)
class HuyDonVaGiaoThatBaiHoanKhuyenMaiTest {

    @Mock
    private DonHangRepository donHangRepository;
    @Mock
    private TrangThaiDonHangRepository trangThaiDonHangRepository;
    @Mock
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    @Mock
    private ChiTietDonHangRepository chiTietDonHangRepository;
    @Mock
    private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Mock
    private LoyaltyHoiVienService loyaltyHoiVienService;
    @Mock
    private HoanKhuyenMaiService hoanKhuyenMaiService;
    @Mock
    private YeuCauDoiTraRepository yeuCauDoiTraRepository;

    @InjectMocks
    private QuanLyVanDonService quanLyVanDonService;

    @InjectMocks
    private DonHangService donHangService;

    private static PhuongThucThanhToan vnpay() {
        return PhuongThucThanhToan.builder().id(2L).maPhuongThuc("VNPAY").tenPhuongThuc("VNPay").laTrucTuyen(true).build();
    }

    @Test
    @DisplayName("Giao thất bại: hoàn kho, hoàn Coolcash và gọi hoàn voucher + suất Flash Sale")
    void giaoThatBai_hoanDayDu() {
        TrangThaiDonHang ttDangGiao = TrangThaiDonHang.builder().id(3L).maTrangThai("DANG_GIAO").tenTrangThai("Đang giao").build();
        TrangThaiDonHang ttThatBai = TrangThaiDonHang.builder().id(6L).maTrangThai("GIAO_THAT_BAI").tenTrangThai("Giao thất bại").build();
        DonHang dh = DonHang.builder()
                .id(300L).maDonHang("DH300")
                .trangThaiDonHang(ttDangGiao)
                .khachHang(KhachHang.builder().id(9L).build())
                .maGiamGiaId(5L).tienGiamGia(new BigDecimal("30000"))
                .tienCoolcashDung(new BigDecimal("20000"))
                .tongThanhToan(new BigDecimal("250000"))
                .build();
        ChiTietDonHang item = ChiTietDonHang.builder().id(1L).maDonHangId(300L).maBienTheId(55L).soLuong(2).build();
        List<ChiTietDonHang> items = List.of(item);

        when(donHangRepository.findById(300L)).thenReturn(Optional.of(dh));
        when(trangThaiDonHangRepository.findByMaTrangThai("GIAO_THAT_BAI")).thenReturn(Optional.of(ttThatBai));
        when(chiTietDonHangRepository.findByMaDonHangId(300L)).thenReturn(items);
        when(donHangRepository.saveAndFlush(any(DonHang.class))).thenAnswer(i -> i.getArgument(0));

        CapNhatTrangThaiVanDonRequest req = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("GIAO_THAT_BAI").ghiChu("Khách không nghe máy").build();
        quanLyVanDonService.capNhatTrangThaiVanDon(300L, req, NhanVien.builder().id(1L).hoTen("Admin").build());

        assertEquals("GIAO_THAT_BAI", dh.getTrangThaiDonHang().getMaTrangThai());
        verify(bienTheSanPhamRepository).hoanTonKhoAtomic(55L, 2);
        verify(loyaltyHoiVienService).hoanDiemKhiHuyDon(9L, 300L, "DH300", new BigDecimal("20000"));
        verify(hoanKhuyenMaiService).hoanVoucherVaSuatFlashSale(dh, items);
    }

    @Test
    @DisplayName("Khách hủy đơn VNPay CHƯA thanh toán: không đánh dấu chờ hoàn tiền, vẫn hoàn voucher + suất Flash Sale")
    void khachHuyDonVnpayChuaThanhToan_khongChoHoanTien() {
        TrangThaiDonHang ttCho = TrangThaiDonHang.builder().id(1L).maTrangThai("CHO_XAC_NHAN").tenTrangThai("Chờ xác nhận").build();
        TrangThaiDonHang ttHuy = TrangThaiDonHang.builder().id(5L).maTrangThai("DA_HUY").tenTrangThai("Đã hủy").build();
        DonHang dh = DonHang.builder()
                .id(400L).maDonHang("DH400")
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(vnpay())
                .trangThaiThanhToan("CHUA_THANH_TOAN")
                .build();
        List<ChiTietDonHang> items = List.of(ChiTietDonHang.builder().id(2L).maDonHangId(400L).maBienTheId(66L).soLuong(1).build());

        when(donHangRepository.timTheoMaDonVaKhachHang("DH400", 9L, "0900000000")).thenReturn(Optional.of(dh));
        when(trangThaiDonHangRepository.findByMaTrangThai("DA_HUY")).thenReturn(Optional.of(ttHuy));
        when(donHangRepository.saveAndFlush(any(DonHang.class))).thenAnswer(i -> i.getArgument(0));
        when(chiTietDonHangRepository.findByMaDonHangId(400L)).thenReturn(items);

        HuyDonHangRequest req = HuyDonHangRequest.builder().lyDoHuy("Tôi muốn đổi phương thức thanh toán")
                .nganHangHoanTien("Vietcombank (VCB)").soTaiKhoanHoanTien("0123456789").build();
        donHangService.khachHangHuyDonHang("DH400", 9L, "0900000000", req);

        assertEquals("DA_HUY", dh.getTrangThaiDonHang().getMaTrangThai());
        assertNull(dh.getTrangThaiHoanTien(), "Đơn chưa trả tiền thì không có gì để hoàn");
        assertNull(dh.getSoTaiKhoanHoanTien());
        verify(hoanKhuyenMaiService).hoanVoucherVaSuatFlashSale(dh, items);
    }

    @Test
    @DisplayName("Khách hủy đơn VNPay ĐÃ thanh toán: đánh dấu chờ hoàn tiền và lưu tài khoản nhận hoàn")
    void khachHuyDonDaThanhToan_choHoanTien() {
        TrangThaiDonHang ttCho = TrangThaiDonHang.builder().id(1L).maTrangThai("CHO_XAC_NHAN").tenTrangThai("Chờ xác nhận").build();
        TrangThaiDonHang ttHuy = TrangThaiDonHang.builder().id(5L).maTrangThai("DA_HUY").tenTrangThai("Đã hủy").build();
        DonHang dh = DonHang.builder()
                .id(401L).maDonHang("DH401")
                .trangThaiDonHang(ttCho)
                .phuongThucThanhToan(vnpay())
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .build();

        when(donHangRepository.timTheoMaDonVaKhachHang("DH401", 9L, "0900000000")).thenReturn(Optional.of(dh));
        when(trangThaiDonHangRepository.findByMaTrangThai("DA_HUY")).thenReturn(Optional.of(ttHuy));
        when(donHangRepository.saveAndFlush(any(DonHang.class))).thenAnswer(i -> i.getArgument(0));
        when(chiTietDonHangRepository.findByMaDonHangId(401L)).thenReturn(List.of());

        HuyDonHangRequest req = HuyDonHangRequest.builder().lyDoHuy("Tôi không còn nhu cầu")
                .nganHangHoanTien("Vietcombank (VCB)").soTaiKhoanHoanTien("0123456789").chuTaiKhoanHoanTien("nguyen van a").build();
        donHangService.khachHangHuyDonHang("DH401", 9L, "0900000000", req);

        assertEquals("CHO_HOAN_TIEN", dh.getTrangThaiHoanTien());
        assertEquals("0123456789", dh.getSoTaiKhoanHoanTien());
        assertEquals("NGUYEN VAN A", dh.getChuTaiKhoanHoanTien());
    }
}
