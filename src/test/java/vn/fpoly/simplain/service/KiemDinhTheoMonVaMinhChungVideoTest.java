package vn.fpoly.simplain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.XetDuyetRmaRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * US5.05: kiểm định chất lượng hàng đổi/trả theo TỪNG MÓN.
 * US5.04: minh chứng đổi/trả nhận cả ảnh và video, mỗi tệp tối đa 50MB.
 */
@ExtendWith(MockitoExtension.class)
class KiemDinhTheoMonVaMinhChungVideoTest {

    @Mock
    private DonHangRepository donHangRepository;
    @Mock
    private TrangThaiDonHangRepository trangThaiDonHangRepository;
    @Mock
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    @Mock
    private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Mock
    private ChiTietDonHangRepository chiTietDonHangRepository;
    @Mock
    private YeuCauDoiTraRepository yeuCauDoiTraRepository;
    @Mock
    private ChiTietSanPhamDoiTraRepository chiTietSanPhamDoiTraRepository;

    @InjectMocks
    private DoiTraService doiTraService;

    private YeuCauDoiTra taoPhieu(Long id) {
        return YeuCauDoiTra.builder()
                .id(id)
                .maYeuCauRma("RMA" + id)
                .trangThai("DANG_XU_LY")
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .donHang(DonHang.builder().id(900L).maDonHang("DH900").build())
                .khachHang(KhachHang.builder().id(1L).hoTen("Khach Hang QC").build())
                .build();
    }

    private ChiTietSanPhamDoiTra taoMon(Long id, Long ctdhId, Long bienTheId, String sku, Long rmaId) {
        return ChiTietSanPhamDoiTra.builder()
                .id(id)
                .maYeuCauDoiTraId(rmaId)
                .maChiTietDonHangId(ctdhId)
                .soLuongTra(1)
                .chiTietDonHang(ChiTietDonHang.builder().id(ctdhId).maBienTheId(bienTheId).maSku(sku).build())
                .build();
    }

    @Test
    @DisplayName("Một phiếu 2 món: món còn dùng được thì nhập lại kho, món hỏng thì không, mỗi món lưu kết quả riêng")
    void kiemDinhTungMon() {
        YeuCauDoiTra rma = taoPhieu(60L);
        ChiTietSanPhamDoiTra monTot = taoMon(10L, 101L, 55L, "SPCT-AO-L", 60L);
        ChiTietSanPhamDoiTra monHong = taoMon(11L, 102L, 77L, "SPCT-QUAN-32", 60L);

        when(yeuCauDoiTraRepository.findById(60L)).thenReturn(Optional.of(rma));
        when(chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(60L)).thenReturn(List.of(monTot, monHong));
        when(yeuCauDoiTraRepository.saveAndFlush(any(YeuCauDoiTra.class))).thenReturn(rma);

        Map<Long, String> ketQua = new HashMap<>();
        ketQua.put(10L, "CON_DUNG_DUOC");
        ketQua.put(11L, "PHE_PHAM_HONG");
        XetDuyetRmaRequest req = XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ketQuaKiemDinhTheoMon(ketQua)
                .maGiaoDichNganHang("TXN-QC-001")
                .hinhAnhBill("https://example.test/bill-qc-001.jpg")
                .tinhTrangHangThucTe("Áo còn nguyên tem, quần rách đường may")
                .ghiChuAdmin("Hoàn tất kiểm định từng món")
                .build();

        doiTraService.xetDuyetYeuCauRma(60L, req, null, NhanVien.builder().id(1L).hoTen("Admin QC").build());

        verify(bienTheSanPhamRepository, times(1)).hoanTonKhoAtomic(55L, 1);
        verify(bienTheSanPhamRepository, never()).hoanTonKhoAtomic(eq(77L), anyInt());
        assertEquals("CON_DUNG_DUOC", monTot.getKetQuaKiemDinh());
        assertEquals("PHE_PHAM_HONG", monHong.getKetQuaKiemDinh());
        verify(chiTietSanPhamDoiTraRepository).saveAll(List.of(monTot, monHong));
        assertEquals("HOAN_THANH", rma.getTrangThai());
    }

    @Test
    @DisplayName("Kết quả kiểm định của một món sai giá trị thì báo lỗi, không cộng kho")
    void ketQuaKhongHopLe() {
        YeuCauDoiTra rma = taoPhieu(61L);
        ChiTietSanPhamDoiTra mon = taoMon(12L, 103L, 88L, "SPCT-AO-M", 61L);

        when(yeuCauDoiTraRepository.findById(61L)).thenReturn(Optional.of(rma));
        when(chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(61L)).thenReturn(List.of(mon));

        Map<Long, String> ketQua = new HashMap<>();
        ketQua.put(12L, "TOT_LAM");
        XetDuyetRmaRequest req = XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ketQuaKiemDinhTheoMon(ketQua)
                .maGiaoDichNganHang("TXN-QC-002")
                .hinhAnhBill("https://example.test/bill-qc-002.jpg")
                .tinhTrangHangThucTe("Kiểm tra hàng")
                .ghiChuAdmin("Hoàn tất kiểm định")
                .build();

        assertThrows(IllegalArgumentException.class,
                () -> doiTraService.xetDuyetYeuCauRma(61L, req, null, NhanVien.builder().id(1L).build()));
        verify(bienTheSanPhamRepository, never()).hoanTonKhoAtomic(anyLong(), anyInt());
    }

    @Test
    @DisplayName("Minh chứng nhận được video MP4 cùng ảnh PNG")
    void nhanVideoVaAnh() throws Exception {
        MultipartFile video = new MockMultipartFile("hinhAnhFiles", "loi-duong-may.mp4", "video/mp4", new byte[]{0, 0, 0, 24});
        MultipartFile anh = new MockMultipartFile("hinhAnhFiles", "anh-loi.PNG", "image/png", new byte[]{1, 2, 3});

        List<String> duongDan = doiTraService.luuAnhMinhChung(new MultipartFile[]{video, anh});
        try {
            assertEquals(2, duongDan.size());
            assertTrue(duongDan.get(0).startsWith("/uploads/rma/rma_") && duongDan.get(0).endsWith(".mp4"));
            assertTrue(duongDan.get(1).endsWith(".png"));
        } finally {
            for (String p : duongDan) {
                Files.deleteIfExists(Paths.get(p.substring(1)));
            }
        }
    }

    @Test
    @DisplayName("Tệp sai định dạng thì báo lỗi rõ, không bỏ qua im lặng")
    void tuChoiSaiDinhDang() {
        MultipartFile tep = new MockMultipartFile("hinhAnhFiles", "virus.exe", "application/octet-stream", new byte[]{1});
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> doiTraService.luuAnhMinhChung(new MultipartFile[]{tep}));
        assertTrue(ex.getMessage().contains("virus.exe"));
    }

    @Test
    @DisplayName("Video vượt 50MB thì báo lỗi")
    void tuChoiQua50MB() {
        MultipartFile tep = mock(MultipartFile.class);
        when(tep.isEmpty()).thenReturn(false);
        when(tep.getOriginalFilename()).thenReturn("video-dai.mov");
        when(tep.getSize()).thenReturn(50L * 1024 * 1024 + 1);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> doiTraService.luuAnhMinhChung(new MultipartFile[]{tep}));
        assertTrue(ex.getMessage().contains("50MB"));
    }

    @Test
    @DisplayName("Quá 5 tệp minh chứng thì báo lỗi")
    void tuChoiQua5Tep() {
        MultipartFile[] files = new MultipartFile[6];
        for (int i = 0; i < 6; i++) {
            files[i] = new MockMultipartFile("hinhAnhFiles", "anh" + i + ".jpg", "image/jpeg", new byte[]{1});
        }
        assertThrows(IllegalArgumentException.class, () -> doiTraService.luuAnhMinhChung(files));
    }
}
