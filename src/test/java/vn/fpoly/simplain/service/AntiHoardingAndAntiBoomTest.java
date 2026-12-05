package vn.fpoly.simplain.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import vn.fpoly.simplain.dto.ThemGioHangRequest;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.KhachHangRepository;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm thử nghiệp vụ chống gom hàng / đầu cơ / ôm hàng cả kho.
 * - Tiêu chí 1: Giới hạn số lượng mua lẻ tối đa 5 cái / SKU, Flash Sale tối đa 2 cái / SKU.
 */
@SpringBootTest
@DisplayName("Kiểm thử Nghiệp vụ Chống gom hàng")
class AntiHoardingAndAntiBoomTest {

    @Autowired
    private GioHangService gioHangService;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    private KhachHang khachTest;
    private BienTheSanPham bienTheGiaRe;

    @BeforeEach
    void setUp() {
        // Khách hàng test với SĐT duy nhất
        String phone = "09" + String.format("%08d", (System.nanoTime() % 100000000));
        khachTest = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-ANTIBOOM-" + System.currentTimeMillis() + "-" + (System.nanoTime() % 1000))
                .hoTen("Khách Hàng Anti-Fraud Test")
                .soDienThoai(phone)
                .email("antifraud_" + System.nanoTime() + "@test.com")
                .matKhauHash("dummy")
                .trangThai(1)
                .build());

        // Dùng biến thể có sẵn để giữ đủ ràng buộc màu/size.
        bienTheGiaRe = bienTheSanPhamRepository.findAll().stream()
                .filter(b -> Boolean.TRUE.equals(b.getKichHoat()) && b.getSoLuong() != null && b.getSoLuong() >= 10)
                .findFirst()
                .orElse(null);
    }

    @AfterEach
    void tearDown() {
        try {
            gioHangService.xoaHetGioHang(khachTest.getId(), null);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("TC1: Chặn thêm vào giỏ quá 5 sản phẩm cho cùng một SKU lẻ (Chống gom hàng)")
    void kiemTraChanThemVaoGioQua5SanPham() {
        ThemGioHangRequest req = ThemGioHangRequest.builder()
                .maBienTheId(bienTheGiaRe.getId())
                .soLuong(6) // Vượt quá 5 cái
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            gioHangService.themBienTheVaoGio(khachTest.getId(), null, req);
        });

        assertTrue(ex.getMessage().contains("tối đa 5 sản phẩm") || ex.getMessage().contains("gom hàng"));
    }

}
