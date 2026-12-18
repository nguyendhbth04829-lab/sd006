package vn.fpoly.simplain.giaoca;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.entity.VaiTroQuyenHan;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.VaiTroQuyenHanRepository;
import vn.fpoly.simplain.repository.VaiTroRepository;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Tiện ích test module Giao ca trên DB Simpl6 dùng chung.
 * - Nhân viên test luôn có mã NV-TEST-GC-..., trạng thái hoạt động, thuộc vai trò test được cấp
 *   BAN_HANG_POS ngay trong test (không giả định dữ liệu vai_tro_quyen_han có sẵn).
 * - tamDongCaThatTrongTransaction: chỉ dùng trong test @Transactional, tạm chuyển ca thật đang mở
 *   sang DA_DONG để test mở được ca riêng; rollback cuối test trả ca thật về DANG_MO.
 */
public final class GiaoCaTestHelper {

    public static final String TIEN_TO_NV_TEST = "NV-TEST-GC-";

    private GiaoCaTestHelper() {
    }

    private static String hauTo() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    /** CHỈ gọi trong test @Transactional (bị rollback). */
    public static void tamDongCaThatTrongTransaction(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("UPDATE ca_lam_viec SET trang_thai = 'DA_DONG' WHERE trang_thai = 'DANG_MO'");
    }

    /** Tạo vai trò test có quyền BAN_HANG_POS và 1 nhân viên hoạt động thuộc vai trò đó. */
    public static NhanVien taoNhanVienPos(VaiTroRepository vaiTroRepository,
                                          VaiTroQuyenHanRepository vaiTroQuyenHanRepository,
                                          NhanVienRepository nhanVienRepository) {
        String h = hauTo();
        VaiTro vt = vaiTroRepository.saveAndFlush(VaiTro.builder()
                .maVaiTro("VT_TEST_GC_" + h)
                .tenVaiTro("Thu ngân test giao ca " + h)
                .trangThai(1)
                .build());
        vaiTroQuyenHanRepository.saveAndFlush(VaiTroQuyenHan.builder()
                .maVaiTroId(vt.getId())
                .maQuyen("BAN_HANG_POS")
                .build());
        return taoNhanVien(nhanVienRepository, vt, h);
    }

    /** Nhân viên test thuộc vai trò ADMIN có sẵn. */
    public static NhanVien taoNhanVienAdmin(VaiTroRepository vaiTroRepository, NhanVienRepository nhanVienRepository) {
        VaiTro admin = vaiTroRepository.findByMaVaiTro("ADMIN")
                .orElseThrow(() -> new IllegalStateException("DB chưa có vai trò ADMIN"));
        return taoNhanVien(nhanVienRepository, admin, hauTo());
    }

    private static NhanVien taoNhanVien(NhanVienRepository nhanVienRepository, VaiTro vt, String h) {
        return nhanVienRepository.saveAndFlush(NhanVien.builder()
                .maNhanVien(TIEN_TO_NV_TEST + h)
                .hoTen("Nhân viên test giao ca " + h)
                .tenDangNhap("nv_test_gc_" + h.toLowerCase())
                .matKhauHash("khong-dung-de-dang-nhap")
                .email("nv_test_gc_" + h.toLowerCase() + "@test.simplain.vn")
                .vaiTro(vt)
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
    }

    /** Session đăng nhập giả lập: interceptor sẽ nạp lại nhân viên từ DB và kiểm quyền thật. */
    public static MockHttpSession session(NhanVien nv) {
        MockHttpSession s = new MockHttpSession();
        XacThucNhanVienResponse xt = new XacThucNhanVienResponse();
        xt.setId(nv.getId());
        xt.setMaNhanVien(nv.getMaNhanVien());
        xt.setHoTen(nv.getHoTen());
        xt.setTenDangNhap(nv.getTenDangNhap());
        xt.setMaVaiTro(nv.getVaiTro() != null ? nv.getVaiTro().getMaVaiTro() : null);
        s.setAttribute("nhanVienHienTai", xt);
        return s;
    }
}
