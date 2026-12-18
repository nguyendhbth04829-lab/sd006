package vn.fpoly.simplain.giaoca;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.exception.GiaoCaException;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.BanHangTaiQuayService;
import vn.fpoly.simplain.service.DonHangService;
import vn.fpoly.simplain.service.GiaoCaService;
import vn.fpoly.simplain.service.GioHangService;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm thử module Giao ca (Phase 4). Chạy trong transaction, rollback sau mỗi test
 * nên không để lại dữ liệu trên Simpl6; ca thật đang mở (nếu có) được tạm đóng trong transaction.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Giao ca: mở/đóng ca, đếm mù, đối chiếu tiền mặt, phân quyền")
class GiaoCaTest {

    private static final String URL_THANH_TOAN = "/admin/ban-hang-tai-quay/api/thanh-toan";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;
    @Autowired private GiaoCaService giaoCaService;
    @Autowired private BanHangTaiQuayService banHangTaiQuayService;
    @Autowired private GioHangService gioHangService;
    @Autowired private DonHangService donHangService;
    @Autowired private CaLamViecRepository caLamViecRepository;
    @Autowired private DonHangRepository donHangRepository;
    @Autowired private HoaDonChoRepository hoaDonChoRepository;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Autowired private VaiTroRepository vaiTroRepository;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;
    @Autowired private NhanVienRepository nhanVienRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private NhanVien nvA;
    private NhanVien nvB;
    private NhanVien admin;
    private MockHttpSession sessionA;
    private MockHttpSession sessionB;
    private MockHttpSession sessionAdmin;
    private BienTheSanPham bienThe;
    private PhuongThucThanhToan ptTienMat;
    private PhuongThucThanhToan ptQr;
    private PhuongThucThanhToan ptCod;

    @BeforeEach
    void setUp() {
        GiaoCaTestHelper.tamDongCaThatTrongTransaction(jdbcTemplate);
        // Hóa đơn chờ thật (nếu có) không được làm hỏng test chặn đóng ca: tạm đổi trạng thái trong transaction
        jdbcTemplate.update("UPDATE hoa_don_cho SET trang_thai = 'DA_HUY' WHERE trang_thai = 'CHO_THANH_TOAN'");

        nvA = GiaoCaTestHelper.taoNhanVienPos(vaiTroRepository, vaiTroQuyenHanRepository, nhanVienRepository);
        nvB = GiaoCaTestHelper.taoNhanVienPos(vaiTroRepository, vaiTroQuyenHanRepository, nhanVienRepository);
        admin = GiaoCaTestHelper.taoNhanVienAdmin(vaiTroRepository, nhanVienRepository);
        sessionA = GiaoCaTestHelper.session(nvA);
        sessionB = GiaoCaTestHelper.session(nvB);
        sessionAdmin = GiaoCaTestHelper.session(admin);

        bienThe = bienTheSanPhamRepository.findAll().stream().findFirst().orElseThrow();
        bienThe.setSoLuong(100);
        bienThe.setGiaBan(new BigDecimal("100000"));
        bienThe.setKichHoat(true);
        bienTheSanPhamRepository.saveAndFlush(bienThe);

        ptTienMat = phuongThuc("TIEN_MAT", "COD", "Tiền mặt");
        ptQr = phuongThuc("CHUYEN_KHOAN", "VIETQR", "Chuyển khoản QR");
        ptCod = phuongThuc("COD", "COD", "Thanh toán khi nhận hàng");
    }

    private PhuongThucThanhToan phuongThuc(String ma, String loaiCong, String ten) {
        PhuongThucThanhToan pt = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase(ma)
                .orElseGet(() -> PhuongThucThanhToan.builder().maPhuongThuc(ma).tenPhuongThuc(ten).loaiCong(loaiCong).build());
        pt.setKichHoat(true);
        return phuongThucThanhToanRepository.saveAndFlush(pt);
    }

    // ============================ TIỆN ÍCH ============================

    private static void assertTien(long mongDoi, BigDecimal thucTe, String moTa) {
        assertNotNull(thucTe, moTa);
        assertEquals(0, BigDecimal.valueOf(mongDoi).compareTo(thucTe), moTa + ": mong đợi " + mongDoi + " nhưng là " + thucTe);
    }

    private CaLamViec moCa(NhanVien nv, long tienDau) {
        CaHienTaiDto dto = giaoCaService.moCa(nv, MoCaRequest.builder().tienDauCa(BigDecimal.valueOf(tienDau)).ghiChu("Test").build());
        return caLamViecRepository.findById(dto.getId()).orElseThrow();
    }

    private Long taoHoaDonCho(NhanVien nv, int soLuong) {
        PosHoaDonChoDto hdc = banHangTaiQuayService.taoHoaDonChoMoi(nv);
        if (soLuong > 0) {
            banHangTaiQuayService.themMatHangVaoHoaDonCho(PosThemMatHangRequest.builder()
                    .maHoaDonChoId(hdc.getId()).maBienTheId(bienThe.getId()).soLuong(soLuong).build());
        }
        return hdc.getId();
    }

    private MvcResult thanhToan(MockHttpSession s, Long hdcId, PhuongThucThanhToan pt, long khachDua) throws Exception {
        PosThanhToanRequest req = PosThanhToanRequest.builder()
                .maHoaDonChoId(hdcId).maPhuongThucId(pt.getId())
                .tienKhachDua(BigDecimal.valueOf(khachDua)).build();
        return mockMvc.perform(post(URL_THANH_TOAN).session(s)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();
    }

    private DonHang banPos(MockHttpSession s, NhanVien nv, PhuongThucThanhToan pt, int soLuong, long khachDua) throws Exception {
        MvcResult r = thanhToan(s, taoHoaDonCho(nv, soLuong), pt, khachDua);
        assertEquals(200, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        String ma = objectMapper.readTree(r.getResponse().getContentAsString()).get("maDonHang").asText();
        return donHangRepository.findByMaDonHang(ma).orElseThrow();
    }

    private JsonNode json(MvcResult r) throws Exception {
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    private static Map<String, Integer> menhGia(long... capMenhGiaSoTo) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < capMenhGiaSoTo.length; i += 2) {
            m.put(String.valueOf(capMenhGiaSoTo[i]), (int) capMenhGiaSoTo[i + 1]);
        }
        return m;
    }

    private DongCaRequest dong(CaLamViec ca, Map<String, Integer> mg, long deLai, String lyDo) {
        return DongCaRequest.builder().caId(ca.getId()).menhGia(mg).tienDeLaiKet(BigDecimal.valueOf(deLai)).lyDoChenhLech(lyDo).build();
    }

    private static String maLoi(Runnable r) {
        GiaoCaException ex = assertThrows(GiaoCaException.class, r::run);
        return ex.getMaLoi();
    }

    // ============================ TEST ============================

    @Test
    @DisplayName("1. Không có ca mở: thanh toán POS bị từ chối 409, đặt đơn online vẫn thành công")
    void khongCoCa_ChanPos_KhongAnhHuongOnline() throws Exception {
        MvcResult r = thanhToan(sessionA, taoHoaDonCho(nvA, 1), ptTienMat, 100000);
        assertEquals(409, r.getResponse().getStatus());
        assertEquals("CA_CHUA_MO", json(r).get("maLoi").asText());

        GioHang gio = gioHangService.layHoacTaoGioHang(null, null);
        ThemGioHangRequest them = new ThemGioHangRequest();
        them.setMaBienTheId(bienThe.getId());
        them.setSoLuong(1);
        gioHangService.themBienTheVaoGio(null, gio.getId(), them);
        DatHangRequest dat = new DatHangRequest();
        dat.setTenNguoiNhan("Khách online test giao ca");
        dat.setSoDienThoaiNhan("09" + String.format("%08d", Math.abs(System.nanoTime()) % 100_000_000L));
        dat.setDiaChiGiaoHang("123 Đường Test, Quận 1, TP HCM");
        dat.setPhuongThucThanhToanId(ptCod.getId());
        DonHang online = donHangService.taoDonHangTuGioHang(null, gio.getId(), dat);
        assertNotNull(online.getId());
        assertNull(online.getMaCaLamViecId(), "Đơn online không gắn ca");
    }

    @Test
    @DisplayName("2. Mở ca lần 2 (cùng hoặc khác nhân viên) bị từ chối; DB chặn ca DANG_MO thứ hai bằng unique index")
    void moCaLanHai_BiTuChoi() {
        moCa(nvA, 0);
        assertEquals("CA_DA_MO", maLoi(() -> giaoCaService.moCa(nvB, MoCaRequest.builder().tienDauCa(BigDecimal.ZERO).build())));
        assertEquals("CA_DA_MO", maLoi(() -> giaoCaService.moCa(nvA, MoCaRequest.builder().tienDauCa(BigDecimal.ZERO).build())));
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO ca_lam_viec (ma_ca, trang_thai, ma_nhan_vien_mo_id, thoi_gian_mo, tien_dau_ca, la_dong_ho, so_lan_nop_dem) "
                        + "VALUES ('CA-TEST-TRUNG', 'DANG_MO', ?, SYSDATETIME(), 0, 0, 0)", nvB.getId()));
        assertTrue(String.valueOf(ex.getMessage()).contains(GiaoCaService.TEN_INDEX_CA_DANG_MO));
    }

    @Test
    @DisplayName("2b. Mở ca khác tiền ca trước để lại mà không ghi chú thì bị chặn")
    void moCa_KhacTienCaTruoc_BatBuocGhiChu() {
        CaLamViec ca = moCa(nvA, 0);
        giaoCaService.dongCa(nvA, dong(ca, menhGia(), 0, null));
        // ca trước để lại 0đ, mở với 100.000đ mà không ghi chú
        assertEquals("THIEU_GHI_CHU_MO_CA", maLoi(() -> giaoCaService.moCa(nvB,
                MoCaRequest.builder().tienDauCa(new BigDecimal("100000")).build())));
        assertNotNull(giaoCaService.moCa(nvB, MoCaRequest.builder().tienDauCa(new BigDecimal("100000")).ghiChu("Bổ sung tiền lẻ").build()).getId());
    }

    @Test
    @DisplayName("3. Tiền mặt kỳ vọng đúng với: tiền thối, QR (ép khách đưa = tổng), phiếu thu/chi; doanh thu theo phương thức")
    void tienMatKyVong_DungTungDong() throws Exception {
        CaLamViec ca = moCa(nvA, 500000);
        DonHang donTienMat = banPos(sessionA, nvA, ptTienMat, 2, 500000);   // 200k, thối 300k
        DonHang donQr = banPos(sessionA, nvA, ptQr, 1, 50000);              // 100k, client gửi sai 50k
        assertTien(100000, donQr.getTienKhachDua(), "QR: tiền khách đưa bị ép bằng tổng thanh toán");
        assertTien(0, donQr.getTienThuaTraKhach(), "QR: không có tiền thối");
        assertTien(300000, donTienMat.getTienThuaTraKhach(), "Tiền thối đơn tiền mặt");
        assertEquals(ca.getId(), donTienMat.getMaCaLamViecId());
        assertEquals(ca.getId(), donQr.getMaCaLamViecId());

        giaoCaService.taoPhieuThuChi(nvA, PhieuThuChiRequest.builder().loai("THU").soTien(new BigDecimal("100000")).lyDo("Bổ sung tiền lẻ").build());
        giaoCaService.taoPhieuThuChi(nvA, PhieuThuChiRequest.builder().loai("CHI").soTien(new BigDecimal("30000")).lyDo("Mua nước").build());

        // Kỳ vọng = 500k + 200k + 100k − 30k = 770k
        DoiChieuCaDto d = giaoCaService.dongCa(nvA, dong(ca, menhGia(500000, 1, 200000, 1, 50000, 1, 20000, 1), 500000, null));
        assertTien(770000, d.getTienMatThucDem(), "Thực đếm do server cộng từ mệnh giá");
        assertTien(200000, d.getTongTienMatDon(), "Tiền mặt thu từ đơn");
        assertTien(100000, d.getTongPhieuThu(), "Phiếu thu");
        assertTien(30000, d.getTongPhieuChi(), "Phiếu chi");
        assertTien(770000, d.getTienMatKyVong(), "Kỳ vọng");
        assertTien(0, d.getChenhLech(), "Chênh lệch");
        assertTien(200000, d.getDtTienMat(), "DT tiền mặt");
        assertTien(100000, d.getDtQrChuyenKhoan(), "DT QR");
        assertTien(0, d.getDtShopeepay(), "DT ShopeePay");
        assertTien(0, d.getDtKhac(), "DT khác");
        assertTien(300000, d.getTongDoanhThuPos(), "Tổng DT = tổng các nhóm");
        assertEquals(2, d.getSoDonPos());
        assertTien(500000, d.getTienDeLaiKet(), "Để lại két");
        assertTien(270000, d.getTienNopQuy(), "Nộp quỹ = thực đếm − để lại");
    }

    @Test
    @DisplayName("4+8. Đơn ở ca A không chạy sang ca B; snapshot ca A không đổi khi đơn bị đổi trả/đổi trạng thái sau khi đóng; ma_ca không sửa được")
    void donCaA_KhongAnhHuongCaB_VaSnapshotBatBien() throws Exception {
        CaLamViec caA = moCa(nvA, 0);
        DonHang don = banPos(sessionA, nvA, ptTienMat, 3, 300000);
        DoiChieuCaDto dA = giaoCaService.dongCa(nvA, dong(caA, menhGia(100000, 3), 0, null));
        assertTien(300000, dA.getTongDoanhThuPos(), "DT ca A");

        CaLamViec caB = moCa(nvB, 0);
        // Sau khi đóng ca A: đơn bị trả hàng một phần (giảm tong_thanh_toan) và đổi trạng thái
        don.setTongThanhToan(new BigDecimal("100000"));
        don.setMaCaLamViecId(caB.getId()); // cố sửa ca của đơn: cột updatable=false nên không được ghi
        donHangRepository.saveAndFlush(don);
        jdbcTemplate.update("UPDATE don_hang SET ma_trang_thai_id = (SELECT TOP 1 id FROM trang_thai_don_hang WHERE ma_trang_thai = 'DA_TRA_HANG') WHERE id = ? AND EXISTS (SELECT 1 FROM trang_thai_don_hang WHERE ma_trang_thai = 'DA_TRA_HANG')", don.getId());
        entityManager.clear();

        assertEquals(caA.getId(), donHangRepository.findById(don.getId()).orElseThrow().getMaCaLamViecId(), "ma_ca_lam_viec_id bất biến");
        DoiChieuCaDto dA2 = giaoCaService.layDoiChieuCaDaDong(nvA, caA.getId());
        assertTien(300000, dA2.getTongDoanhThuPos(), "Snapshot ca A giữ nguyên");
        assertTien(300000, dA2.getTongTienMatDon(), "Snapshot tiền mặt ca A giữ nguyên");
        assertEquals(dA.getThoiGianDong(), dA2.getThoiGianDong());

        DoiChieuCaDto dB = giaoCaService.dongCa(nvB, dong(caB, menhGia(), 0, null));
        assertEquals(0, dB.getSoDonPos(), "Ca B không nhận đơn của ca A");
        assertTien(0, dB.getTienMatKyVong(), "Ca B không bị cộng/trừ tiền của ca A");
    }

    @Test
    @DisplayName("5+9. Ca đã đóng: không gắn đơn, không lập phiếu; đóng lần 2 trả snapshot cũ (idempotent)")
    void caDaDong_BatBien_VaDongLaiIdempotent() throws Exception {
        CaLamViec ca = moCa(nvA, 0);
        DoiChieuCaDto lan1 = giaoCaService.dongCa(nvA, dong(ca, menhGia(), 0, null));

        MvcResult r = thanhToan(sessionA, taoHoaDonCho(nvA, 1), ptTienMat, 100000);
        assertEquals(409, r.getResponse().getStatus());
        assertEquals("CA_CHUA_MO", json(r).get("maLoi").asText());
        assertEquals("CA_CHUA_MO", maLoi(() -> giaoCaService.taoPhieuThuChi(nvA,
                PhieuThuChiRequest.builder().loai("THU").soTien(BigDecimal.TEN).lyDo("x").build())));

        // Đóng lần 2 với số liệu khác: không đổi gì, trả snapshot cũ
        DoiChieuCaDto lan2 = giaoCaService.dongCa(nvA, dong(ca, menhGia(500000, 9), 0, "khác"));
        assertTrue(lan2.isDaDongTruocDo());
        assertEquals(lan1.getThoiGianDong(), lan2.getThoiGianDong());
        assertTien(0, lan2.getTienMatThucDem(), "Thực đếm giữ nguyên lần 1");
        assertNull(lan2.getLyDoChenhLech());

        // Gửi lặp qua HTTP cũng 200 + daDongTruocDo
        MvcResult http = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/ca/dong").session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dong(ca, menhGia(), 0, null))))
                .andExpect(status().isOk()).andReturn();
        assertTrue(json(http).get("data").get("daDongTruocDo").asBoolean());
    }

    @Test
    @DisplayName("6. Đóng ca bị chặn khi còn hóa đơn chờ có hàng; tab rỗng không chặn")
    void dongCa_ChanKhiConHoaDonChoCoHang() throws Exception {
        CaLamViec ca = moCa(nvA, 0);
        taoHoaDonCho(nvA, 0); // tab rỗng
        Long hdcCoHang = taoHoaDonCho(nvA, 2);
        String ma = hoaDonChoRepository.findById(hdcCoHang).orElseThrow().getMaHoaDon();

        GiaoCaException ex = assertThrows(GiaoCaException.class, () -> giaoCaService.dongCa(nvA, dong(ca, menhGia(), 0, null)));
        assertEquals("CON_HOA_DON_CHO", ex.getMaLoi());
        assertEquals(1, ex.getDuLieu().size(), "Chỉ liệt kê hóa đơn chờ có hàng");
        assertTrue(ex.getMessage().contains(ma));
        assertTrue(caLamViecRepository.findById(ca.getId()).orElseThrow().isDangMo());

        banHangTaiQuayService.dongHoaDonCho(hdcCoHang); // hủy tab có hàng (hoàn kho)
        DoiChieuCaDto d = giaoCaService.dongCa(nvA, dong(ca, menhGia(), 0, null));
        assertEquals(CaLamViec.DA_DONG, d.getTrangThai());
    }

    @Test
    @DisplayName("7. Lệch vượt ngưỡng mà không lý do: 400 không lộ số tiền, đếm số lần nộp; có lý do thì đóng được")
    void lechKhongLyDo_BiChan() throws Exception {
        CaLamViec ca = moCa(nvA, 100000);
        MvcResult r = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/ca/dong").session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dong(ca, menhGia(50000, 1), 0, null))))
                .andReturn();
        assertEquals(400, r.getResponse().getStatus());
        JsonNode body = json(r);
        assertEquals("THIEU_LY_DO_CHENH_LECH", body.get("maLoi").asText());
        assertFalse(body.get("message").asText().matches(".*\\d.*"), "Thông báo lệch không được chứa số tiền");
        assertFalse(body.has("data"));

        DoiChieuCaDto d = giaoCaService.dongCa(nvA, dong(ca, menhGia(50000, 1), 0, "Thiếu 50.000đ, đã báo quản lý"));
        assertTien(-50000, d.getChenhLech(), "Chênh lệch âm");
        assertEquals(1, d.getSoLanNopDem());
        assertTien(50000, d.getTienMatDemLanDau(), "Số đếm lần đầu");
        assertEquals("Thiếu 50.000đ, đã báo quản lý", d.getLyDoChenhLech());
    }

    @Test
    @DisplayName("7b. Tiền để lại két vượt số đếm hoặc mệnh giá lạ bị chặn")
    void dongCa_ValidateDeLaiVaMenhGia() {
        CaLamViec ca = moCa(nvA, 0);
        assertEquals("TIEN_DE_LAI_KHONG_HOP_LE", maLoi(() -> giaoCaService.dongCa(nvA, dong(ca, menhGia(10000, 1), 20000, null))));
        assertEquals("MENH_GIA_KHONG_HOP_LE", maLoi(() -> giaoCaService.dongCa(nvA, dong(ca, menhGia(300000, 1), 0, null))));
        assertEquals("MENH_GIA_KHONG_HOP_LE", maLoi(() -> giaoCaService.dongCa(nvA, dong(ca, menhGia(10000, -1), 0, null))));
    }

    @Test
    @DisplayName("10. Nhân viên khác và ADMIN không bán/đóng/xem được ca người khác; ADMIN đóng hộ được và có lưu lý do")
    void phanQuyen_ChuCa_VaDongHo() throws Exception {
        CaLamViec ca = moCa(nvA, 0);

        MvcResult rB = thanhToan(sessionB, taoHoaDonCho(nvB, 1), ptTienMat, 100000);
        assertEquals(409, rB.getResponse().getStatus());
        assertEquals("CA_CUA_NGUOI_KHAC", json(rB).get("maLoi").asText());
        MvcResult rAdmin = thanhToan(sessionAdmin, taoHoaDonCho(admin, 1), ptTienMat, 100000);
        assertEquals(409, rAdmin.getResponse().getStatus(), "ADMIN cũng không được bán trên ca của người khác");
        // dọn 2 tab vừa tạo để không chặn đóng hộ
        hoaDonChoRepository.findByTrangThaiOrderByNgayTaoAsc("CHO_THANH_TOAN").forEach(h -> banHangTaiQuayService.dongHoaDonCho(h.getId()));

        assertEquals("CA_CUA_NGUOI_KHAC", maLoi(() -> giaoCaService.dongCa(nvB, dong(ca, menhGia(), 0, null))));
        assertEquals("CA_CUA_NGUOI_KHAC", maLoi(() -> giaoCaService.taoPhieuThuChi(nvB,
                PhieuThuChiRequest.builder().loai("CHI").soTien(BigDecimal.TEN).lyDo("x").build())));
        assertEquals("KHONG_CO_QUYEN_XEM_CA", maLoi(() -> giaoCaService.layCaDuocXem(nvB, ca.getId())));
        assertTrue(giaoCaService.danhSachCa(nvB, null, null, null, null).stream()
                .noneMatch(m -> ca.getId().equals(m.get("id"))), "Nhân viên B không thấy ca của A trong lịch sử");
        assertEquals("KHONG_PHAI_ADMIN", maLoi(() -> giaoCaService.dongHo(nvB, ca.getId(), dong(ca, menhGia(), 0, null))));

        mockMvc.perform(post("/admin/giao-ca/api/" + ca.getId() + "/dong-ho").session(sessionB)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        DongCaRequest thieuLyDo = dong(ca, menhGia(), 0, null);
        assertEquals("THIEU_LY_DO_DONG_HO", maLoi(() -> giaoCaService.dongHo(admin, ca.getId(), thieuLyDo)));

        DongCaRequest req = dong(ca, menhGia(), 0, null);
        req.setLyDoDongHo("Nhân viên quên đóng ca");
        DoiChieuCaDto d = giaoCaService.dongHo(admin, ca.getId(), req);
        assertTrue(d.isLaDongHo());
        CaLamViec sau = caLamViecRepository.findById(ca.getId()).orElseThrow();
        assertEquals(CaLamViec.DA_DONG, sau.getTrangThai());
        assertEquals("Nhân viên quên đóng ca", sau.getLyDoDongHo());
        assertEquals(admin.getId(), sau.getMaNhanVienDongId());
        assertNotNull(giaoCaService.layCaDuocXem(admin, ca.getId()), "ADMIN xem được mọi ca");

        // Trang chi tiết ca của người khác: quay về danh sách kèm thông báo, không render trang rỗng
        MvcResult trang = mockMvc.perform(get("/admin/giao-ca/" + ca.getId()).session(sessionB))
                .andExpect(status().is3xxRedirection()).andReturn();
        assertEquals("/admin/giao-ca", trang.getResponse().getRedirectedUrl());
        assertNotNull(trang.getFlashMap().get("thongBaoLoi"));
    }

    @Test
    @DisplayName("10b. API ca hiện tại không có nhân viên đăng nhập trả 401")
    void caHienTai_KhongDangNhap_401() throws Exception {
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/ca/hien-tai"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("11. Đếm mù: API và trang khi ca DANG_MO không trả số tiền/số đơn của ca")
    void demMu_KhongLoSoLieuKhiCaDangMo() throws Exception {
        CaLamViec ca = moCa(nvA, 200000);
        banPos(sessionA, nvA, ptTienMat, 1, 100000);

        String body = mockMvc.perform(get("/admin/ban-hang-tai-quay/api/ca/hien-tai").session(sessionA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (String cam : List.of("tienMatKyVong", "tongTienMatDon", "tongDoanhThuPos", "soDonPos", "chenhLech", "dtTienMat")) {
            assertFalse(body.contains(cam), "API ca hiện tại không được có " + cam);
        }
        assertTrue(body.contains(ca.getMaCa()));

        MvcResult trang = mockMvc.perform(get("/admin/giao-ca/" + ca.getId()).session(sessionA))
                .andExpect(status().isOk()).andReturn();
        assertNull(trang.getModelAndView().getModel().get("doiChieu"), "Trang chi tiết ca đang mở không có bảng đối chiếu");
        assertFalse(trang.getResponse().getContentAsString().contains("Tiền mặt kỳ vọng"));

        // Trang lịch sử phải render được khi có ca DANG_MO (map không có key tiền), cho cả chủ ca và ADMIN
        for (MockHttpSession s : List.of(sessionA, sessionAdmin)) {
            String html = mockMvc.perform(get("/admin/giao-ca").session(s))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertTrue(html.contains(ca.getMaCa()), "Danh sách ca phải hiện ca đang mở");
            assertTrue(html.contains("Đang mở"));
        }

        Map<String, Object> dong = giaoCaService.danhSachCa(nvA, null, null, null, null).stream()
                .filter(m -> ca.getId().equals(m.get("id"))).findFirst().orElseThrow();
        assertFalse(dong.containsKey("tongDoanhThuPos"));
        assertFalse(dong.containsKey("chenhLech"));
    }

    @Test
    @DisplayName("12. Chặn thanh toán POS bằng cổng online (COD)")
    void chanPhuongThucNgoaiPos() throws Exception {
        moCa(nvA, 0);
        MvcResult r = thanhToan(sessionA, taoHoaDonCho(nvA, 1), ptCod, 100000);
        assertEquals(400, r.getResponse().getStatus());
        assertEquals("PHUONG_THUC_KHONG_HOP_LE_POS", json(r).get("maLoi").asText());
    }

    @Test
    @DisplayName("13. Đăng nhập CMS khi đang có ca mở KHÔNG xóa hóa đơn chờ")
    void dangNhap_KhiCoCaMo_KhongXoaHoaDonCho() throws Exception {
        moCa(nvA, 0);
        Long hdcId = taoHoaDonCho(nvA, 1);
        mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", nvB.getTenDangNhap())
                        .param("matKhau", "khong-dung-de-dang-nhap"))
                .andExpect(status().is3xxRedirection());
        assertTrue(hoaDonChoRepository.findById(hdcId).isPresent(), "Hóa đơn chờ của ca đang mở phải được giữ nguyên");
    }
}
