package vn.fpoly.simplain.giaoca;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.fpoly.simplain.dto.DongCaRequest;
import vn.fpoly.simplain.dto.MoCaRequest;
import vn.fpoly.simplain.entity.CaLamViec;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.exception.GiaoCaException;
import vn.fpoly.simplain.exception.ThieuLyDoChenhLechException;
import vn.fpoly.simplain.repository.CaLamViecRepository;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.VaiTroQuyenHanRepository;
import vn.fpoly.simplain.repository.VaiTroRepository;
import vn.fpoly.simplain.service.GiaoCaService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test KHÔNG chạy trong transaction (dữ liệu commit thật lên Simpl6) cho:
 * - 2 luồng mở ca cùng lúc: chỉ 1 thành công.
 * - 2 cột chống dò số được lưu thật dù đóng ca bị từ chối vì thiếu lý do chênh lệch.
 * An toàn: bỏ qua nếu Simpl6 đang có ca DANG_MO hoặc hóa đơn chờ có hàng; chỉ dọn đúng dữ liệu
 * của 2 nhân viên test NV-TEST-GC-... tạo trong test, không đụng ca thật.
 */
@SpringBootTest
@DisplayName("Giao ca: đồng thời và lưu chống dò số (không transaction)")
class GiaoCaDongThoiTest {

    @Autowired private GiaoCaService giaoCaService;
    @Autowired private CaLamViecRepository caLamViecRepository;
    @Autowired private VaiTroRepository vaiTroRepository;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;
    @Autowired private NhanVienRepository nhanVienRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<NhanVien> nhanVienTest = new ArrayList<>();

    @BeforeEach
    void kiemTraAnToan() {
        Assumptions.assumeFalse(caLamViecRepository.existsByTrangThai(CaLamViec.DANG_MO),
                "Simpl6 đang có ca DANG_MO thật: bỏ qua để không đụng ca thật đang mở.");
        Assumptions.assumeTrue(giaoCaService.layHoaDonChoConHang().isEmpty(),
                "Simpl6 đang có hóa đơn chờ có hàng: bỏ qua để không đụng giỏ chờ thật.");
        nhanVienTest.add(GiaoCaTestHelper.taoNhanVienPos(vaiTroRepository, vaiTroQuyenHanRepository, nhanVienRepository));
        nhanVienTest.add(GiaoCaTestHelper.taoNhanVienPos(vaiTroRepository, vaiTroQuyenHanRepository, nhanVienRepository));
    }

    @AfterEach
    void donDuLieuTest() {
        for (NhanVien nv : nhanVienTest) {
            Long id = nv.getId();
            Long vaiTroId = nv.getVaiTro().getId();
            jdbcTemplate.update("DELETE FROM phieu_thu_chi_ca WHERE ma_ca_lam_viec_id IN (SELECT id FROM ca_lam_viec WHERE ma_nhan_vien_mo_id = ?)", id);
            jdbcTemplate.update("DELETE FROM ca_lam_viec WHERE ma_nhan_vien_mo_id = ?", id);
            jdbcTemplate.update("DELETE FROM nhan_vien WHERE id = ? AND ma_nhan_vien LIKE 'NV-TEST-GC-%'", id);
            jdbcTemplate.update("DELETE FROM vai_tro_quyen_han WHERE ma_vai_tro_id = ?", vaiTroId);
            jdbcTemplate.update("DELETE FROM vai_tro WHERE id = ? AND ma_vai_tro LIKE 'VT_TEST_GC_%'", vaiTroId);
        }
        nhanVienTest.clear();
    }

    @Test
    @DisplayName("2 thiết bị bấm Mở ca cùng lúc: đúng 1 thành công, bên kia nhận CA_DA_MO")
    void moCaSongSong_ChiMotThanhCong() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch batDau = new CountDownLatch(1);
        try {
            List<Future<String>> kq = new ArrayList<>();
            for (NhanVien nv : nhanVienTest) {
                kq.add(pool.submit(() -> {
                    batDau.await();
                    try {
                        giaoCaService.moCa(nv, MoCaRequest.builder().tienDauCa(BigDecimal.ZERO).ghiChu("Test song song").build());
                        return "OK";
                    } catch (GiaoCaException e) {
                        return e.getMaLoi();
                    }
                }));
            }
            batDau.countDown();
            List<String> ketQua = new ArrayList<>();
            for (Future<String> f : kq) {
                ketQua.add(f.get(30, TimeUnit.SECONDS));
            }
            assertEquals(1, ketQua.stream().filter("OK"::equals).count(), "Chỉ 1 luồng mở được ca: " + ketQua);
            assertEquals(1, ketQua.stream().filter("CA_DA_MO"::equals).count(), "Luồng còn lại nhận CA_DA_MO: " + ketQua);
            Integer soCaMo = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ca_lam_viec WHERE trang_thai = 'DANG_MO'", Integer.class);
            assertEquals(1, soCaMo);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Đóng ca lệch mà thiếu lý do: 400 nhưng so_lan_nop_dem và tien_mat_dem_lan_dau vẫn được lưu thật")
    void chongDoSo_DuocLuuDuBiTuChoi() {
        NhanVien nv = nhanVienTest.get(0);
        Long caId = giaoCaService.moCa(nv, MoCaRequest.builder().tienDauCa(new BigDecimal("100000")).ghiChu("Test").build()).getId();

        DongCaRequest lan1 = DongCaRequest.builder().caId(caId).menhGia(Map.of("50000", 1)).tienDeLaiKet(BigDecimal.ZERO).build();
        assertThrows(ThieuLyDoChenhLechException.class, () -> giaoCaService.dongCa(nv, lan1));
        CaLamViec sau1 = caLamViecRepository.findById(caId).orElseThrow();
        assertEquals(1, sau1.getSoLanNopDem(), "so_lan_nop_dem phải được commit");
        assertEquals(0, new BigDecimal("50000").compareTo(sau1.getTienMatDemLanDau()), "tien_mat_dem_lan_dau phải được commit");
        assertEquals(CaLamViec.DANG_MO, sau1.getTrangThai(), "Ca vẫn mở");
        assertNull(sau1.getTienMatKyVong(), "Chưa ghi cột snapshot nào");
        assertNull(sau1.getChenhLech());

        DongCaRequest lan2 = DongCaRequest.builder().caId(caId).menhGia(Map.of("20000", 1)).tienDeLaiKet(BigDecimal.ZERO).build();
        assertThrows(ThieuLyDoChenhLechException.class, () -> giaoCaService.dongCa(nv, lan2));
        CaLamViec sau2 = caLamViecRepository.findById(caId).orElseThrow();
        assertEquals(2, sau2.getSoLanNopDem());
        assertEquals(0, new BigDecimal("50000").compareTo(sau2.getTienMatDemLanDau()), "Giữ số đếm lần đầu");

        DongCaRequest lan3 = DongCaRequest.builder().caId(caId).menhGia(Map.of("100000", 1)).tienDeLaiKet(BigDecimal.ZERO).build();
        assertEquals(CaLamViec.DA_DONG, giaoCaService.dongCa(nv, lan3).getTrangThai());
        assertEquals(2, caLamViecRepository.findById(caId).orElseThrow().getSoLanNopDem());
    }
}
