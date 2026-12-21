package vn.fpoly.simplain.giaoca;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.BanHangTaiQuayService;
import vn.fpoly.simplain.service.GiaoCaService;
import vn.fpoly.simplain.service.LoyaltyHoiVienService;
import vn.fpoly.simplain.service.VoucherKhachHangService;
import vn.fpoly.simplain.util.LamTronTien;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Quy tắc tiền chẵn 1.000đ: tiền giảm % làm tròn HALF_UP về bội số 1.000đ ngay tại nguồn (trước khi chặn trần),
 * CoolCash / giảm tay tại quầy phải là bội số 1.000đ, nên mọi hóa đơn và tiền mặt cuối ca luôn chẵn 1.000đ.
 * Chạy trong transaction, rollback sau mỗi test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Làm tròn tiền giảm về bội số 1.000đ")
class LamTronNghinDongTest {

    private static final String URL_THANH_TOAN = "/admin/ban-hang-tai-quay/api/thanh-toan";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;
    @Autowired private GiaoCaService giaoCaService;
    @Autowired private BanHangTaiQuayService banHangTaiQuayService;
    @Autowired private VoucherKhachHangService voucherKhachHangService;
    @Autowired private vn.fpoly.simplain.service.DonHangService donHangService;
    @Autowired private LoyaltyHoiVienService loyaltyHoiVienService;
    @Autowired private CaLamViecRepository caLamViecRepository;
    @Autowired private DonHangRepository donHangRepository;
    @Autowired private ChiTietDonHangRepository chiTietDonHangRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;
    @Autowired private BienTheSanPhamRepository bienTheSanPhamRepository;
    @Autowired private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Autowired private MaGiamGiaRepository maGiamGiaRepository;
    @Autowired private KhachHangRepository khachHangRepository;
    @Autowired private HoSoHoiVienRepository hoSoHoiVienRepository;
    @Autowired private VaiTroRepository vaiTroRepository;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;
    @Autowired private NhanVienRepository nhanVienRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private NhanVien nv;
    private MockHttpSession session;
    private BienTheSanPham bt199k;
    private PhuongThucThanhToan ptTienMat;
    private KhachHang khachHang;

    @BeforeEach
    void setUp() {
        GiaoCaTestHelper.tamDongCaThatTrongTransaction(jdbcTemplate);
        jdbcTemplate.update("UPDATE hoa_don_cho SET trang_thai = 'DA_HUY' WHERE trang_thai = 'CHO_THANH_TOAN'");
        nv = GiaoCaTestHelper.taoNhanVienPos(vaiTroRepository, vaiTroQuyenHanRepository, nhanVienRepository);
        session = GiaoCaTestHelper.session(nv);

        long ts = System.nanoTime();
        MauSac mau = mauSacRepository.findAll().stream().findFirst().orElseThrow();
        KichThuoc size = kichThuocRepository.findAll().stream().findFirst().orElseThrow();
        SanPham sp = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-LT-" + ts).tenSanPham("Áo Làm Tròn " + ts).duongDanSlug("ao-lam-tron-" + ts)
                .chatLieu("Cotton").formDang("Regular Fit").moTaChiTiet("Test làm tròn 1.000đ")
                .giaCoBan(new BigDecimal("199000")).kichHoat(true).build());
        bt199k = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(size.getId())
                .maSku("SPCT-LT-" + ts).maVachBarcode("BAR-LT-" + ts)
                .giaBan(new BigDecimal("199000")).giaGoc(BigDecimal.ZERO)
                .soLuong(50).kichHoat(true).build());

        ptTienMat = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("TIEN_MAT")
                .orElseGet(() -> PhuongThucThanhToan.builder().maPhuongThuc("TIEN_MAT").tenPhuongThuc("Tiền mặt").loaiCong("COD").build());
        ptTienMat.setKichHoat(true);
        ptTienMat = phuongThucThanhToanRepository.saveAndFlush(ptTienMat);

        long so = ts % 1_000_000;
        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-LT-" + so).hoTen("Khách Test Làm Tròn")
                .soDienThoai(String.format("0955%06d", so)).email("kh.lt." + so + "@simplain.vn")
                .trangThai(1).ngayTao(LocalDateTime.now()).build());
    }

    // ------------------------------------------------------------------ tiện ích

    private static void assertTien(long mongDoi, BigDecimal thucTe, String moTa) {
        assertNotNull(thucTe, moTa);
        assertEquals(0, BigDecimal.valueOf(mongDoi).compareTo(thucTe), moTa + ": mong đợi " + mongDoi + " nhưng là " + thucTe);
    }

    private MaGiamGia voucherPhanTram(String tienTo, String phanTram, String giamToiDa) {
        return maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode(tienTo + (System.nanoTime() % 1_000_000)).tenVoucher("Giảm " + phanTram + "% test làm tròn")
                .loaiGiamGia("PERCENT").giaTriGiam(new BigDecimal(phanTram))
                .giamToiDa(giamToiDa != null ? new BigDecimal(giamToiDa) : null)
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());
    }

    private Long hoaDonCho(int soLuong) {
        PosHoaDonChoDto hdc = banHangTaiQuayService.taoHoaDonChoMoi(nv);
        banHangTaiQuayService.themMatHangVaoHoaDonCho(PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdc.getId()).maBienTheId(bt199k.getId()).soLuong(soLuong).build());
        return hdc.getId();
    }

    private MvcResult thanhToan(PosThanhToanRequest req) throws Exception {
        return mockMvc.perform(post(URL_THANH_TOAN).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();
    }

    private DonHang donTuKetQua(MvcResult r) throws Exception {
        assertEquals(200, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        JsonNode j = objectMapper.readTree(r.getResponse().getContentAsString());
        return donHangRepository.findByMaDonHang(j.get("maDonHang").asText()).orElseThrow();
    }

    private void moCa() {
        CaHienTaiDto dto = giaoCaService.moCa(nv, MoCaRequest.builder().tienDauCa(BigDecimal.ZERO).ghiChu("Test làm tròn").build());
        assertNotNull(caLamViecRepository.findById(dto.getId()).orElseThrow());
    }

    // ------------------------------------------------------------------ test

    @Test
    @DisplayName("1. Hàm làm tròn: HALF_UP về bội số 1.000đ (29.850 -> 30.000; 10.500 -> 11.000; 159.200 -> 159.000)")
    void hamLamTron() {
        assertTien(30000, LamTronTien.lamTronNghin(new BigDecimal("29850")), "15% của 199.000");
        assertTien(11000, LamTronTien.lamTronNghin(new BigDecimal("10500")), "đúng 500đ làm tròn lên");
        assertTien(10000, LamTronTien.lamTronNghin(new BigDecimal("10499")), "dưới 500đ làm tròn xuống");
        assertTien(159000, LamTronTien.lamTronNghin(new BigDecimal("199000").multiply(new BigDecimal("0.8"))), "Gợi ý Flash Sale 80% của 199.000");
        assertTien(15000, LamTronTien.lamTronXuongNghin(new BigDecimal("15430")), "CoolCash làm tròn xuống");
        assertTrue(LamTronTien.laBoiSoNghin(new BigDecimal("1000")));
        assertFalse(LamTronTien.laBoiSoNghin(new BigDecimal("1500")));
    }

    @Test
    @DisplayName("2. Đơn 199.000đ áp voucher 15% (29.850đ) -> giảm 30.000đ, tổng 169.000đ")
    void voucher15PhanTramTren199k() throws Exception {
        moCa();
        MaGiamGia v = voucherPhanTram("LT15-", "15", null);
        var kq = voucherKhachHangService.kiemTraVoucherTaiQuay(v.getMaCode(), new BigDecimal("199000"), khachHang.getId(), false, BigDecimal.ZERO);
        assertTrue(kq.isHopLe(), kq.getThongBao());
        assertTien(30000, kq.getTienGiam(), "Tiền giảm xem trước (cũng là tienGiamDuKien ở ví voucher POS)");

        DonHang don = donTuKetQua(thanhToan(PosThanhToanRequest.builder()
                .maHoaDonChoId(hoaDonCho(1)).maKhachHangId(khachHang.getId()).maPhuongThucId(ptTienMat.getId())
                .maVoucher(v.getMaCode()).tienKhachDua(new BigDecimal("200000")).build()));
        assertTien(199000, don.getTongTienHang(), "Tiền hàng");
        assertTien(30000, don.getTienGiamGia(), "Tiền giảm lưu vào hóa đơn");
        assertTien(169000, don.getTongThanhToan(), "Tổng thanh toán");
        assertTien(31000, don.getTienThuaTraKhach(), "Tiền thối");

        // Hóa đơn POS chụp màu / size vào tên dòng giống đơn online: "Tên (Màu / Size)"
        MauSac mau = mauSacRepository.findById(bt199k.getMaMauSacId()).orElseThrow();
        KichThuoc size = kichThuocRepository.findById(bt199k.getMaKichThuocId()).orElseThrow();
        var dong = chiTietDonHangRepository.findByMaDonHangId(don.getId());
        assertEquals(1, dong.size());
        assertTrue(dong.get(0).getTenSanPham().endsWith(" (" + mau.getTenMau().trim() + " / " + size.getTenKichThuoc().trim() + ")"),
                dong.get(0).getTenSanPham());
    }

    @Test
    @DisplayName("3. Voucher % ra đúng 10.500đ -> 11.000đ; có trần 10.000đ thì chặn về 10.000đ (làm tròn trước, chặn trần sau)")
    void lamTronTruocKhiChanTran() {
        // 7% x 150.000 = 10.500
        MaGiamGia khongTran = voucherPhanTram("LT7A-", "7", null);
        MaGiamGia coTran = voucherPhanTram("LT7B-", "7", "10000");
        var a = voucherKhachHangService.kiemTraVoucherTaiQuay(khongTran.getMaCode(), new BigDecimal("150000"), khachHang.getId(), false, BigDecimal.ZERO);
        var b = voucherKhachHangService.kiemTraVoucherTaiQuay(coTran.getMaCode(), new BigDecimal("150000"), khachHang.getId(), false, BigDecimal.ZERO);
        assertTrue(a.isHopLe(), a.getThongBao());
        assertTrue(b.isHopLe(), b.getThongBao());
        assertTien(11000, a.getTienGiam(), "Không trần: 10.500 -> 11.000");
        assertTien(10000, b.getTienGiam(), "Có trần 10.000: không vượt trần");

        // Freeship %: 15% x 30.000 = 4.500 -> 5.000, không vượt phí ship
        MaGiamGia ship = maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("LTSHIP" + (System.nanoTime() % 1_000_000)).tenVoucher("Giảm 15% phí vận chuyển test")
                .loaiGiamGia("PERCENT").giaTriGiam(new BigDecimal("15")).giamToiDa(null)
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());
        var c = voucherKhachHangService.kiemTraVoucherTaiQuay(ship.getMaCode(), new BigDecimal("150000"), khachHang.getId(), true, new BigDecimal("30000"));
        assertTrue(c.isHopLe(), c.getThongBao());
        assertTien(5000, c.getTienGiam(), "Freeship 15% của 30.000 = 4.500 -> 5.000");
    }

    @Test
    @DisplayName("4. POS dùng CoolCash lẻ 1.500đ -> 400; 1.000đ -> thành công, tổng chẵn 1.000đ")
    void coolcashTaiQuayPhaiChanNghin() throws Exception {
        moCa();
        HoSoHoiVien hs = loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khachHang.getId());
        hs.setSoDuCoolcash(new BigDecimal("15430"));
        hoSoHoiVienRepository.saveAndFlush(hs);

        MvcResult le = thanhToan(PosThanhToanRequest.builder()
                .maHoaDonChoId(hoaDonCho(1)).maKhachHangId(khachHang.getId()).maPhuongThucId(ptTienMat.getId())
                .tienCoolcashDung(new BigDecimal("1500")).tienKhachDua(new BigDecimal("200000")).build());
        assertEquals(400, le.getResponse().getStatus(), le.getResponse().getContentAsString());
        assertTrue(le.getResponse().getContentAsString().contains("Điểm CoolCash sử dụng tại quầy phải là bội số 1.000đ."));

        MvcResult giamTayLe = thanhToan(PosThanhToanRequest.builder()
                .maHoaDonChoId(hoaDonCho(1)).maPhuongThucId(ptTienMat.getId())
                .tienGiamGia(new BigDecimal("2500")).tienKhachDua(new BigDecimal("200000")).build());
        assertEquals(400, giamTayLe.getResponse().getStatus());
        assertTrue(giamTayLe.getResponse().getContentAsString().contains("Giảm giá tay tại quầy phải là bội số 1.000đ."));

        DonHang don = donTuKetQua(thanhToan(PosThanhToanRequest.builder()
                .maHoaDonChoId(hoaDonCho(1)).maKhachHangId(khachHang.getId()).maPhuongThucId(ptTienMat.getId())
                .tienCoolcashDung(new BigDecimal("1000")).tienKhachDua(new BigDecimal("200000")).build()));
        assertTien(1000, don.getTienCoolcashDung(), "CoolCash đã dùng");
        assertTien(198000, don.getTongThanhToan(), "Tổng thanh toán");
        assertTrue(LamTronTien.laBoiSoNghin(don.getTongThanhToan()));
    }

    @Test
    @DisplayName("5. Khép kín giao ca: bán tiền mặt có voucher %, đếm đúng tiền mặt -> chênh lệch 0đ")
    void giaoCaVoucherPhanTramChenhLech0() throws Exception {
        CaHienTaiDto ca = giaoCaService.moCa(nv, MoCaRequest.builder().tienDauCa(BigDecimal.ZERO).ghiChu("Test làm tròn").build());
        MaGiamGia v = voucherPhanTram("LTCA-", "15", null);
        DonHang don = donTuKetQua(thanhToan(PosThanhToanRequest.builder()
                .maHoaDonChoId(hoaDonCho(1)).maKhachHangId(khachHang.getId()).maPhuongThucId(ptTienMat.getId())
                .maVoucher(v.getMaCode()).tienKhachDua(new BigDecimal("200000")).build()));
        assertTien(169000, don.getTongThanhToan(), "Tổng đơn chẵn 1.000đ");

        // Két: 169.000 = 100k + 50k + 10k + 5k + 2k x 2 (đếm được bằng 9 mệnh giá)
        Map<String, Integer> menhGia = new LinkedHashMap<>();
        menhGia.put("100000", 1);
        menhGia.put("50000", 1);
        menhGia.put("10000", 1);
        menhGia.put("5000", 1);
        menhGia.put("2000", 2);
        DoiChieuCaDto d = giaoCaService.dongCa(nv, DongCaRequest.builder()
                .caId(ca.getId()).menhGia(menhGia).tienDeLaiKet(BigDecimal.ZERO).build());
        assertTien(169000, d.getTienMatKyVong(), "Tiền mặt kỳ vọng");
        assertTien(169000, d.getTienMatThucDem(), "Thực đếm");
        assertTien(0, d.getChenhLech(), "Chênh lệch");
    }

    private MaGiamGia voucherFreeshipDb(String giaTri) {
        return maGiamGiaRepository.saveAndFlush(MaGiamGia.builder()
                .maCode("LTFSHIP" + (System.nanoTime() % 1_000_000)).tenVoucher("Miễn phí vận chuyển test COD")
                .loaiGiamGia("FIXED_AMOUNT").giaTriGiam(new BigDecimal(giaTri)).giamToiDa(new BigDecimal(giaTri))
                .giaTriDonToiThieu(BigDecimal.ZERO).tongSoLuong(10).soLuongDaDung(0).gioiHanMoiUser(5)
                .nganSachDaDung(BigDecimal.ZERO)
                .ngayBatDau(LocalDateTime.now().minusDays(1)).ngayKetThuc(LocalDateTime.now().plusDays(5))
                .kichHoat(true).build());
    }

    @Test
    @DisplayName("6. COD >= 500k: phí giao 0, phí thu hộ 10k; FREESHIP / voucher freeship DB không áp dụng, tổng vẫn giữ 10k COD")
    void freeshipKhongTruPhiThuHoCodKhiDaMienPhiGiao() {
        MaGiamGia v = voucherFreeshipDb("30000");
        BigDecimal hang = new BigDecimal("500000");
        for (String ma : new String[]{"FREESHIP", v.getMaCode()}) {
            CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(hang, ma, null, khachHang.getId(), "Cần Thơ", true);
            assertFalse(r.isHopLe(), ma + ": " + r.getThongBao());
            assertTien(0, r.getPhiGiaoHang(), ma + " phí giao");
            assertTien(10000, r.getPhiThuHoCod(), ma + " phí thu hộ COD");
            assertTien(0, r.getTienGiamGia(), ma + " tiền giảm");
            assertTien(10000, r.getPhiVanChuyen(), ma + " phí vận chuyển (gồm COD)");
            assertTien(510000, r.getTongThanhToan(), ma + " tổng thanh toán");
        }
    }

    @Test
    @DisplayName("7. COD < 500k: FREESHIP / voucher freeship chỉ trừ phí giao, không trừ 10k COD")
    void freeshipChiTruPhiGiaoHang() {
        MaGiamGia v = voucherFreeshipDb("50000");
        BigDecimal hang = new BigDecimal("499000");
        for (String ma : new String[]{"FREESHIP", v.getMaCode()}) {
            CheckoutTinhTienResponse r = donHangService.tinhToanChiPhi(hang, ma, null, khachHang.getId(), "Cần Thơ", true);
            assertTrue(r.isHopLe(), ma + ": " + r.getThongBao());
            assertTrue(r.isVoucherVanChuyen(), ma);
            assertTien(40000, r.getPhiGiaoHang(), ma + " phí giao");
            assertTien(10000, r.getPhiThuHoCod(), ma + " phí thu hộ COD");
            assertTien(40000, r.getTienGiamGia(), ma + " chỉ giảm bằng phí giao (mã 50k bị chặn ở 40k)");
            assertTien(50000, r.getPhiVanChuyen(), ma + " phí vận chuyển (gồm COD)");
            assertTien(509000, r.getTongThanhToan(), ma + " tổng = 499k + 50k - 40k");
        }
    }
}
