package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import vn.fpoly.simplain.dto.PhiVanChuyenDto;
import vn.fpoly.simplain.repository.PhiVanChuyenTinhThanhRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm thử tính phí vận chuyển theo tỉnh/thành + phụ phí thu hộ COD (góp ý giảng viên).
 * Dùng bảng phí mặc định trong mã nguồn (repository rỗng), không cần CSDL.
 */
@DisplayName("Phí vận chuyển theo tỉnh/thành và COD")
class PhiVanChuyenServiceTest {

    private PhiVanChuyenService service;

    @BeforeEach
    void setUp() {
        PhiVanChuyenTinhThanhRepository repo = Mockito.mock(PhiVanChuyenTinhThanhRepository.class);
        Mockito.when(repo.findAll()).thenReturn(List.of());
        service = new PhiVanChuyenService(repo);
    }

    @Test
    @DisplayName("Chưa nhập địa chỉ thì chưa tính phí")
    void chuaCoDiaChi() {
        PhiVanChuyenDto dto = service.tinhPhi("  ", true);
        assertFalse(dto.isDaCoDiaChi());
        assertEquals(0, dto.getTongPhi().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Phí theo vùng: nội thành, miền Bắc, miền Trung, miền Nam")
    void phiTheoVung() {
        assertEquals(0, service.tinhPhi("Hà Nội", false).getTongPhi().compareTo(new BigDecimal("20000")));
        assertEquals(0, service.tinhPhi("Hải Phòng", false).getTongPhi().compareTo(new BigDecimal("30000")));
        assertEquals(0, service.tinhPhi("Đà Nẵng", false).getTongPhi().compareTo(new BigDecimal("35000")));
        assertEquals(0, service.tinhPhi("Cần Thơ", false).getTongPhi().compareTo(new BigDecimal("40000")));
    }

    @Test
    @DisplayName("Thanh toán COD cộng thêm phí thu hộ 10.000đ")
    void congPhiCod() {
        PhiVanChuyenDto dto = service.tinhPhi("Đà Nẵng", true);
        assertEquals(0, dto.getPhiGiaoHang().compareTo(new BigDecimal("35000")));
        assertEquals(0, dto.getPhiThuHoCod().compareTo(new BigDecimal("10000")));
        assertEquals(0, dto.getTongPhi().compareTo(new BigDecimal("45000")));
    }

    @Test
    @DisplayName("Nhận diện tên viết khác: không dấu, viết tắt, có tiền tố Thành phố / Tỉnh")
    void chuanHoaTenTinh() {
        assertEquals("MIEN_NAM", service.tinhPhi("TP HCM", false).getVung());
        assertEquals("MIEN_NAM", service.tinhPhi("Thành phố Hồ Chí Minh", false).getVung());
        assertEquals("NOI_THANH", service.tinhPhi("ha noi", false).getVung());
        assertEquals("MIEN_TRUNG", service.tinhPhi("Tỉnh Thừa Thiên Huế", false).getVung());
    }

    @Test
    @DisplayName("Lấy tỉnh/thành từ cuối chuỗi địa chỉ")
    void timTinhTrongDiaChi() {
        assertEquals("Đà Nẵng", service.timTinhThanhTrongDiaChi("12 Bạch Đằng, Hải Châu, Đà Nẵng"));
        assertNull(service.timTinhThanhTrongDiaChi("Số 5 ngõ 10"));
    }

    @Test
    @DisplayName("Đơn 499.000 đ vẫn tính phí giao; đơn 500.000 đ được miễn phí cả phí giao hàng và phụ phí thu hộ COD")
    void nguongMienPhiGiaoHang500k() {
        PhiVanChuyenDto duoiNguong = service.tinhPhi("Cần Thơ", false, new BigDecimal("499000"));
        assertFalse(duoiNguong.isMienPhiGiaoHang());
        assertEquals(0, new BigDecimal("40000").compareTo(duoiNguong.getTongPhi()));

        PhiVanChuyenDto datNguong = service.tinhPhi("Cần Thơ", false, new BigDecimal("500000"));
        assertTrue(datNguong.isMienPhiGiaoHang());
        assertEquals(0, BigDecimal.ZERO.compareTo(datNguong.getPhiGiaoHang()));
        assertEquals(0, new BigDecimal("40000").compareTo(datNguong.getPhiGiaoHangGoc()));
        assertEquals(0, BigDecimal.ZERO.compareTo(datNguong.getTongPhi()));

        PhiVanChuyenDto codDatNguong = service.tinhPhi("Cần Thơ", true, new BigDecimal("500000"));
        assertTrue(codDatNguong.isMienPhiGiaoHang());
        assertEquals(0, BigDecimal.ZERO.compareTo(codDatNguong.getPhiGiaoHang()));
        assertEquals(0, BigDecimal.ZERO.compareTo(codDatNguong.getPhiThuHoCod()), "Đơn miễn phí ship không thu phí thu hộ COD 10.000đ");
        assertEquals(0, BigDecimal.ZERO.compareTo(codDatNguong.getTongPhi()), "Tổng phí vận chuyển = 0 đ");

        // Không truyền tiền hàng (tra bảng phí) thì không áp dụng miễn phí
        assertEquals(0, new BigDecimal("40000").compareTo(service.tinhPhi("Cần Thơ", false).getTongPhi()));
    }
}
