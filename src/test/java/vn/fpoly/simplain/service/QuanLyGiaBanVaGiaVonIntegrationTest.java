package vn.fpoly.simplain.service;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.controller.NhanVienController;
import vn.fpoly.simplain.dto.VaiTroRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tích hợp cho mô hình Giá bán & Giá vốn (AVCO) chuyên nghiệp:
 * 1. Tạo biến thể không nhập giá vốn -> giaGoc = 0 (không lấy theo giá bán) & đồng bộ giaCoBan.
 * 2. Sửa biến thể qua các API/Form thông thường -> bảo vệ giá vốn AVCO không bị ghi đè, đồng thời cập nhật giaCoBan.
 * 3. Cập nhật sản phẩm cha với tùy chọn apDungGiaChoBienThe=true -> đồng bộ giá bán xuống toàn bộ SKU, giữ nguyên giá vốn.
 * 4. Phân quyền xem Giá vốn (ADMIN / NHAP_HANG / THONG_KE_DOANH_THU) và điều chỉnh Giá vốn thủ công (chỉ ADMIN).
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Kiểm thử Tích hợp Quản lý Giá bán & Giá vốn AVCO")
class QuanLyGiaBanVaGiaVonIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SanPhamRepository sanPhamRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheRepository;

    @Autowired
    private DanhMucRepository danhMucRepository;

    @Autowired
    private MauSacRepository mauSacRepository;

    @Autowired
    private KichThuocRepository kichThuocRepository;

    @Autowired
    private HinhAnhRepository hinhAnhRepository;

    @Autowired
    private VaiTroService vaiTroService;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private VaiTroQuyenHanRepository vaiTroQuyenHanRepository;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SLUG_DM = "dm-price-avco-test";
    private static final String MA_SP = "SP-PRICE-TEST-01";
    private static final String SLUG_SP = "ao-polo-price-avco-test";
    private static final String HEX_1 = "#102030";
    private static final String HEX_2 = "#405060";
    private static final String SIZE_1 = "M_PR";
    private static final String SIZE_2 = "L_PR";
    private static final String ROLE_NO_COST = "ROLE_PRICE_NO_COST";
    private static final String ROLE_VIEW_COST = "ROLE_PRICE_VIEW_COST";
    private static final String USER_NO_COST = "nv_price_no_cost";
    private static final String USER_VIEW_COST = "nv_price_view_cost";

    private DanhMuc dmTest;
    private SanPham spTest;
    private MauSac mau1;
    private MauSac mau2;
    private KichThuoc size1;
    private KichThuoc size2;

    @BeforeEach
    void setUp() {
        donDepDuLieu();

        dmTest = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Danh mục Price AVCO Test")
                .duongDanSlug(SLUG_DM)
                .thuTuHienThi(98)
                .kichHoat(true)
                .build());

        spTest = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(dmTest.getId())
                .maSanPham(MA_SP)
                .tenSanPham("Áo Polo Price AVCO Test")
                .duongDanSlug(SLUG_SP)
                .chatLieu("Cotton Compact")
                .formDang("Regular Fit")
                .moTaChiTiet("Sản phẩm kiểm thử quản lý giá bán và giá vốn AVCO.")
                .giaCoBan(new BigDecimal("350000"))
                .noiBat(false)
                .kichHoat(true)
                .build());

        mau1 = mauSacRepository.save(MauSac.builder().maMau(HEX_1).tenMau("Xanh Đêm PR").kichHoat(true).build());
        mau2 = mauSacRepository.save(MauSac.builder().maMau(HEX_2).tenMau("Ghi Sáng PR").kichHoat(true).build());
        size1 = kichThuocRepository.save(KichThuoc.builder().maKichThuoc(SIZE_1).tenKichThuoc("Size M PR").kichHoat(true).build());
        size2 = kichThuocRepository.save(KichThuoc.builder().maKichThuoc(SIZE_2).tenKichThuoc("Size L PR").kichHoat(true).build());
    }

    @AfterEach
    void tearDown() {
        donDepDuLieu();
    }

    private void donDepDuLieu() {
        nhanVienRepository.findByTenDangNhap(USER_NO_COST).ifPresent(nhanVienRepository::delete);
        nhanVienRepository.findByTenDangNhap(USER_VIEW_COST).ifPresent(nhanVienRepository::delete);

        for (String roleCode : List.of(ROLE_NO_COST, ROLE_VIEW_COST)) {
            vaiTroRepository.findByMaVaiTro(roleCode).ifPresent(vt -> {
                vaiTroQuyenHanRepository.deleteAll(vaiTroQuyenHanRepository.findByMaVaiTroId(vt.getId()));
                vaiTroRepository.delete(vt);
            });
        }

        for (String maSp : List.of(MA_SP, "SP-PRICE-BLANK-01")) {
            sanPhamRepository.findByMaSanPhamIgnoreCase(maSp).ifPresent(sp -> {
                hinhAnhRepository.deleteAll(hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sp.getId()));
                List<BienTheSanPham> dsBt = bienTheRepository.findByMaSanPhamIdOrderByIdDesc(sp.getId());
                for (BienTheSanPham bt : dsBt) {
                    jdbcTemplate.update("DELETE FROM chi_tiet_gio_hang WHERE ma_bien_the_id = ?", bt.getId());
                    jdbcTemplate.update("DELETE FROM chi_tiet_flash_sale WHERE ma_bien_the_id = ?", bt.getId());
                    hinhAnhRepository.deleteAll(hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt.getId()));
                    bienTheRepository.delete(bt);
                }
                sanPhamRepository.delete(sp);
            });
        }

        danhMucRepository.findByDuongDanSlug(SLUG_DM).ifPresent(danhMucRepository::delete);
        mauSacRepository.findByMaMauIgnoreCase(HEX_1).ifPresent(mauSacRepository::delete);
        mauSacRepository.findByMaMauIgnoreCase(HEX_2).ifPresent(mauSacRepository::delete);
        kichThuocRepository.findByMaKichThuocIgnoreCase(SIZE_1).ifPresent(kichThuocRepository::delete);
        kichThuocRepository.findByMaKichThuocIgnoreCase(SIZE_2).ifPresent(kichThuocRepository::delete);
    }

    private Cookie dangNhapAdmin(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", username)
                        .param("matKhau", password))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie cookie = res.getResponse().getCookie(NhanVienController.COOKIE_ADMIN_TOKEN);
        assertNotNull(cookie, "Phải nhận được cookie đăng nhập cho " + username);
        return cookie;
    }

    @Test
    @DisplayName("1. Tạo biến thể không nhập giá vốn -> giaGoc = 0 (không gán = giaBan) & đồng bộ giaCoBan")
    void taoBienTheKhongNhapGiaVon_MacDinhBangKhongVaDongBoGiaCoBan() throws Exception {
        // 1a. Thêm biến thể trực tiếp không truyền giaGoc, giá bán = 290.000 (< 350.000 hiện tại)
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("giaBan", "290000")
                        .param("soLuongTon", "0")
                        .param("maSku", "SKU-PR-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt1 = bienTheRepository.findByMaSkuIgnoreCase("SKU-PR-01").orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(bt1.getGiaGoc()),
                "Giá vốn khởi tạo khi bỏ trống phải là 0, tuyệt đối không lấy bằng giá bán");
        assertEquals(0, BigDecimal.ZERO.compareTo(
                BigDecimal.valueOf(bt1.getSoLuong() != null ? bt1.getSoLuong() : 0)));

        SanPham spSau1 = sanPhamRepository.findById(spTest.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("290000").compareTo(spSau1.getGiaCoBan()),
                "Giá cơ bản sản phẩm phải đồng bộ về giá bán thấp nhất của biến thể (290.000)");

        // 1b. Thêm biến thể nhanh không truyền giaGoc, giá bán = 250.000 (< 290.000)
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-nhanh")
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "250000")
                        .param("maSku", "SKU-PR-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt2 = bienTheRepository.findByMaSkuIgnoreCase("SKU-PR-02").orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(bt2.getGiaGoc()));
        assertEquals(0, bt2.getSoLuong());
        assertEquals(0, new BigDecimal("250000").compareTo(
                sanPhamRepository.findById(spTest.getId()).orElseThrow().getGiaCoBan()));

        // 1c. Thêm hàng loạt JSON không truyền giaGoc, giá bán = 220.000
        String jsonMatrix = """
                {
                  "maSanPhamId": %d,
                  "danhSachBienThe": [
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "maSku": "SKU-PR-03",
                      "giaBan": 220000,
                      "soLuong": 0
                    }
                  ]
                }
                """.formatted(spTest.getId(), mau2.getId(), size1.getId());
        mockMvc.perform(post("/admin/san-pham/api/them-hang-loat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMatrix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt3 = bienTheRepository.findByMaSkuIgnoreCase("SKU-PR-03").orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(bt3.getGiaGoc()));
        assertEquals(0, new BigDecimal("220000").compareTo(
                sanPhamRepository.findById(spTest.getId()).orElseThrow().getGiaCoBan()));
    }

    @Test
    @DisplayName("2. Bảo vệ giá vốn AVCO khi sửa biến thể thông thường & tự đồng bộ giá cơ bản")
    void suaBienTheThongThuong_KhongGhiDeGiaVonAvcoVaDongBoGiaCoBan() throws Exception {
        BienTheSanPham bt = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId())
                .maMauSacId(mau1.getId())
                .maKichThuocId(size1.getId())
                .maSku("SKU-PR-LOCK-01")
                .maVachBarcode("BC-SKU-PR-LOCK-01")
                .giaBan(new BigDecimal("300000"))
                .giaGoc(new BigDecimal("150000")) // Giá vốn AVCO đã tính từ phiếu nhập
                .soLuong(25)
                .kichHoat(true)
                .build());

        // 2a. Gọi API sửa biến thể trực tiếp (kể cả cố tình truyền giaGoc=999000, soLuongTon=99) -> giaGoc vẫn 150.000, soLuong vẫn 25
        mockMvc.perform(post("/admin/san-pham/api/sua-bien-the-truc-tiep")
                        .param("id", String.valueOf(bt.getId()))
                        .param("soLuongTon", "99")
                        .param("giaBan", "320000")
                        .param("giaGoc", "999000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Gọi không truyền soLuongTon vẫn thành công (chỉ sửa giá bán / mã vạch)
        mockMvc.perform(post("/admin/san-pham/api/sua-bien-the-truc-tiep")
                        .param("id", String.valueOf(bt.getId()))
                        .param("giaBan", "320000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham sauApi = bienTheRepository.findById(bt.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("320000").compareTo(sauApi.getGiaBan()));
        assertEquals(25, sauApi.getSoLuong(),
                "API sửa biến thể trực tiếp không được phép sửa tay số lượng tồn kho");
        assertEquals(0, new BigDecimal("150000").compareTo(sauApi.getGiaGoc()),
                "API sửa biến thể không được phép ghi đè giá vốn AVCO");
        assertEquals(0, new BigDecimal("320000").compareTo(
                sanPhamRepository.findById(spTest.getId()).orElseThrow().getGiaCoBan()));

        // 2b. Gọi /admin/bien-the/cap-nhat-ton-kho với giaGoc=888000 -> giaGoc vẫn giữ 150.000
        mockMvc.perform(post("/admin/bien-the/cap-nhat-ton-kho")
                        .param("id", String.valueOf(bt.getId()))
                        .param("soLuong", "20")
                        .param("giaBan", "310000")
                        .param("giaGoc", "888000"))
                .andExpect(status().is3xxRedirection());

        BienTheSanPham sauCapNhatNhanh = bienTheRepository.findById(bt.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("310000").compareTo(sauCapNhatNhanh.getGiaBan()));
        assertEquals(0, new BigDecimal("150000").compareTo(sauCapNhatNhanh.getGiaGoc()));

        // 2c. Gọi /admin/bien-the/update với giaGoc=777000 -> giaGoc vẫn giữ 150.000
        mockMvc.perform(post("/admin/bien-the/update")
                        .param("id", String.valueOf(bt.getId()))
                        .param("maSanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("maSku", "SKU-PR-LOCK-01")
                        .param("maVachBarcode", "BC-SKU-PR-LOCK-01")
                        .param("soLuong", "18")
                        .param("giaBan", "305000")
                        .param("giaGoc", "777000")
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection());

        BienTheSanPham sauUpdateForm = bienTheRepository.findById(bt.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("305000").compareTo(sauUpdateForm.getGiaBan()));
        assertEquals(0, new BigDecimal("150000").compareTo(sauUpdateForm.getGiaGoc()));

        // 2d. Gọi ma trận với biến thể đã tồn tại -> bị chặn, trả 400 và giữ nguyên hoàn toàn giaBan, giaGoc, tồn kho của biến thể cũ
        String jsonUpdateMatrix = """
                {
                  "maSanPhamId": %d,
                  "danhSachBienThe": [
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "giaBan": 280000,
                      "giaGoc": 666000,
                      "soLuong": 15
                    }
                  ]
                }
                """.formatted(spTest.getId(), mau1.getId(), size1.getId());
        mockMvc.perform(post("/admin/san-pham/api/them-hang-loat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonUpdateMatrix))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")));

        BienTheSanPham sauMatrix = bienTheRepository.findById(bt.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("305000").compareTo(sauMatrix.getGiaBan()));
        assertEquals(sauUpdateForm.getSoLuong(), sauMatrix.getSoLuong(),
                "Cố thêm biến thể đã tồn tại qua ma trận không được ghi đè số lượng tồn kho");
        assertEquals(0, new BigDecimal("150000").compareTo(sauMatrix.getGiaGoc()));
        assertEquals(0, new BigDecimal("305000").compareTo(
                sanPhamRepository.findById(spTest.getId()).orElseThrow().getGiaCoBan()));
    }

    @Test
    @DisplayName("3. Cập nhật sản phẩm cha với apDungGiaChoBienThe=true -> đồng bộ giá bán cho mọi SKU, giữ nguyên giá vốn")
    void capNhatSanPhamCha_ApDungGiaChoTatCaBienThe_GiuNguyenGiaVon() throws Exception {
        BienTheSanPham bt1 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-SYNC-01").maVachBarcode("BC-SKU-SYNC-01")
                .giaBan(new BigDecimal("280000")).giaGoc(new BigDecimal("140000"))
                .soLuong(10).kichHoat(true).build());
        BienTheSanPham bt2 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau2.getId()).maKichThuocId(size2.getId())
                .maSku("SKU-SYNC-02").maVachBarcode("BC-SKU-SYNC-02")
                .giaBan(new BigDecimal("310000")).giaGoc(new BigDecimal("160000"))
                .soLuong(12).kichHoat(true).build());

        mockMvc.perform(post("/admin/san-pham/update")
                        .param("id", String.valueOf(spTest.getId()))
                        .param("maDanhMucId", String.valueOf(dmTest.getId()))
                        .param("maSanPham", MA_SP)
                        .param("tenSanPham", "Áo Polo Price AVCO Test")
                        .param("duongDanSlug", SLUG_SP)
                        .param("chatLieu", "Cotton Compact")
                        .param("formDang", "Regular Fit")
                        .param("moTaChiTiet", "Sản phẩm kiểm thử đồng bộ giá bán sang tất cả biến thể.")
                        .param("giaCoBan", "330000")
                        .param("apDungGiaChoBienThe", "true")
                        .param("noiBat", "false")
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("đồng bộ giá bán")));

        BienTheSanPham bt1Sau = bienTheRepository.findById(bt1.getId()).orElseThrow();
        BienTheSanPham bt2Sau = bienTheRepository.findById(bt2.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("330000").compareTo(bt1Sau.getGiaBan()));
        assertEquals(0, new BigDecimal("330000").compareTo(bt2Sau.getGiaBan()));
        assertEquals(0, new BigDecimal("140000").compareTo(bt1Sau.getGiaGoc()));
        assertEquals(0, new BigDecimal("160000").compareTo(bt2Sau.getGiaGoc()));
    }

    @Test
    @DisplayName("4. Phân quyền Giá vốn: Ẩn với nhân viên bán hàng, cho xem với kho/báo cáo, chỉ ADMIN được điều chỉnh")
    void phanQuyenXemVaDieuChinhGiaVon_HoatDongChinhXac() throws Exception {
        BienTheSanPham bt = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-RBAC-01").maVachBarcode("BC-SKU-RBAC-01")
                .giaBan(new BigDecimal("299000")).giaGoc(new BigDecimal("165000"))
                .soLuong(30).kichHoat(true).build());

        VaiTro roleNoCost = vaiTroService.them(VaiTroRequest.builder()
                .maVaiTro(ROLE_NO_COST)
                .tenVaiTro("Nhân viên chỉ quản lý SP & Flash Sale")
                .trangThai(1)
                .danhSachQuyen(Arrays.asList("SAN_PHAM", "FLASH_SALE"))
                .build());
        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_PR_01")
                .hoTen("NV Không Xem Giá Vốn")
                .tenDangNhap(USER_NO_COST)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .vaiTro(roleNoCost)
                .trangThai(1)
                .build());

        VaiTro roleViewCost = vaiTroService.them(VaiTroRequest.builder()
                .maVaiTro(ROLE_VIEW_COST)
                .tenVaiTro("Nhân viên Kho & Sản phẩm")
                .trangThai(1)
                .danhSachQuyen(Arrays.asList("SAN_PHAM", "NHAP_HANG"))
                .build());
        nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV_PR_02")
                .hoTen("NV Xem Giá Vốn")
                .tenDangNhap(USER_VIEW_COST)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .vaiTro(roleViewCost)
                .trangThai(1)
                .build());

        // 4a. Nhân viên chỉ có SAN_PHAM + FLASH_SALE -> ẩn giaGoc / giaVon, bị chặn 403 khi điều chỉnh giá vốn
        Cookie cookieNoCost = dangNhapAdmin(USER_NO_COST, "Pass123@");
        mockMvc.perform(get("/admin/san-pham/api/chi-tiet-day-du")
                        .cookie(cookieNoCost)
                        .param("sanPhamId", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coQuyenXemGiaVon").value(false))
                .andExpect(jsonPath("$.coQuyenDieuChinhGiaVon").value(false))
                .andExpect(jsonPath("$.sanPham.giaGoc").doesNotExist())
                .andExpect(jsonPath("$.danhSachBienThe[0].giaGoc").value(nullValue()));

        mockMvc.perform(get("/admin/flash-sale/api/bien-the/" + bt.getId()).cookie(cookieNoCost))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.giaVon").value(nullValue()));

        mockMvc.perform(post("/admin/san-pham/api/dieu-chinh-gia-von")
                        .cookie(cookieNoCost)
                        .param("id", String.valueOf(bt.getId()))
                        .param("giaVonMoi", "190000"))
                .andExpect(status().isForbidden());

        // 4b. Nhân viên có SAN_PHAM + NHAP_HANG -> xem được giaGoc, nhưng vẫn bị chặn 403 khi điều chỉnh thủ công
        Cookie cookieViewCost = dangNhapAdmin(USER_VIEW_COST, "Pass123@");
        mockMvc.perform(get("/admin/san-pham/api/bien-the-theo-san-pham")
                        .cookie(cookieViewCost)
                        .param("sanPhamId", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coQuyenXemGiaVon").value(true))
                .andExpect(jsonPath("$.coQuyenDieuChinhGiaVon").value(false))
                .andExpect(jsonPath("$.danhSachBienThe[0].giaGoc").value(165000));

        mockMvc.perform(post("/admin/san-pham/api/dieu-chinh-gia-von")
                        .cookie(cookieViewCost)
                        .param("id", String.valueOf(bt.getId()))
                        .param("giaVonMoi", "190000"))
                .andExpect(status().isForbidden());

        // 4c. ADMIN (superadmin) -> xem được và điều chỉnh giá vốn thành công
        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");
        mockMvc.perform(get("/admin/flash-sale/api/bien-the/" + bt.getId()).cookie(cookieAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.giaVon").value(165000));

        mockMvc.perform(post("/admin/san-pham/api/dieu-chinh-gia-von")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(bt.getId()))
                        .param("giaVonMoi", "172000")
                        .param("lyDo", "Cân lại giá vốn tồn đầu kỳ kiểm thử"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.giaGoc").value(172000));

        BienTheSanPham btSauDieuChinh = bienTheRepository.findById(bt.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("172000").compareTo(btSauDieuChinh.getGiaGoc()));
    }

    @Test
    @DisplayName("5. Phân biệt trạng thái tồn kho: 0 là Đã hết (hetHang=true), 1..10 là Sắp hết (sapHetHang=true)")
    void trangThaiTonKho_PhanBietDaHetVaSapHet() throws Exception {
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-ZERO-01").maVachBarcode("BC-SKU-ZERO-01")
                .giaBan(new BigDecimal("250000")).giaGoc(new BigDecimal("140000"))
                .soLuong(0).kichHoat(true).build());
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau2.getId()).maKichThuocId(size2.getId())
                .maSku("SKU-LOW-01").maVachBarcode("BC-SKU-LOW-01")
                .giaBan(new BigDecimal("260000")).giaGoc(new BigDecimal("145000"))
                .soLuong(5).kichHoat(true).build());

        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        mockMvc.perform(get("/admin/san-pham/api/bien-the-theo-san-pham")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-ZERO-01')].hetHang").value(hasItem(true)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-ZERO-01')].sapHetHang").value(hasItem(false)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-LOW-01')].hetHang").value(hasItem(false)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-LOW-01')].sapHetHang").value(hasItem(true)));

        mockMvc.perform(get("/admin/san-pham/api/chi-tiet-day-du")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-ZERO-01')].hetHang").value(hasItem(true)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-ZERO-01')].sapHetHang").value(hasItem(false)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-LOW-01')].hetHang").value(hasItem(false)))
                .andExpect(jsonPath("$.danhSachBienThe[?(@.maSku=='SKU-LOW-01')].sapHetHang").value(hasItem(true)));

        mockMvc.perform(get("/admin/san-pham/hien-thi")
                        .cookie(cookieAdmin)
                        .param("tuKhoa", MA_SP))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SKU đã hết")))
                .andExpect(content().string(containsString("SKU sắp hết")))
                .andExpect(content().string(containsString("/admin/nhap-hang/tao-phieu?sku=")))
                .andExpect(content().string(not(containsString("moModalDieuChinhGiaVon(${bt.id}"))))
                .andExpect(content().string(not(containsString("id=\"soLuong-bt-"))));
    }

    @Test
    @DisplayName("6. Tạo sản phẩm mới bỏ trống Giá bán mặc định -> lưu thành công với giaCoBan = 0")
    void taoSanPhamBoTrongGiaCoBan_MacDinhBangKhong() throws Exception {
        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        mockMvc.perform(post("/admin/san-pham/add")
                        .cookie(cookieAdmin)
                        .param("maDanhMucId", String.valueOf(dmTest.getId()))
                        .param("maSanPham", "SP-PRICE-BLANK-01")
                        .param("tenSanPham", "Áo Sơ Mi Giá Linh Hoạt Theo SKU")
                        .param("duongDanSlug", "ao-so-mi-gia-linh-hoat-theo-sku")
                        .param("chatLieu", "Cotton Lụa")
                        .param("formDang", "Regular Fit")
                        .param("moTaChiTiet", "Sản phẩm cho phép bỏ trống giá mặc định khi chưa tạo SKU.")
                        .param("giaCoBan", "")
                        .param("noiBat", "false")
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        SanPham created = sanPhamRepository.findByMaSanPhamIgnoreCase("SP-PRICE-BLANK-01").orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(created.getGiaCoBan()));
    }

    @Test
    @DisplayName("7. Single Source of Truth: Đã có SKU thì sửa SP cha không làm lệch giaCoBan và màn hình view khóa ô nhập giaCoBan")
    void daCoSku_SuaSanPhamChaKhongLamLechGiaCoBan() throws Exception {
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-SSOT-01").maVachBarcode("BC-SKU-SSOT-01")
                .giaBan(new BigDecimal("280000")).giaGoc(new BigDecimal("140000"))
                .soLuong(8).kichHoat(true).build());
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau2.getId()).maKichThuocId(size2.getId())
                .maSku("SKU-SSOT-02").maVachBarcode("BC-SKU-SSOT-02")
                .giaBan(new BigDecimal("310000")).giaGoc(new BigDecimal("160000"))
                .soLuong(12).kichHoat(true).build());

        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        mockMvc.perform(post("/admin/san-pham/update")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(spTest.getId()))
                        .param("maDanhMucId", String.valueOf(dmTest.getId()))
                        .param("maSanPham", MA_SP)
                        .param("tenSanPham", "Áo Polo SSOT Updated")
                        .param("duongDanSlug", SLUG_SP)
                        .param("chatLieu", "Cotton Compact")
                        .param("formDang", "Regular Fit")
                        .param("moTaChiTiet", "Cập nhật thông tin mô tả sản phẩm đã có biến thể SKU.")
                        .param("giaCoBan", "500000")
                        .param("noiBat", "false")
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        SanPham spSau = sanPhamRepository.findById(spTest.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("280000").compareTo(spSau.getGiaCoBan()),
                "Đã có SKU mà không áp đồng giá thì gia_co_ban phải giữ đúng MIN(gia_ban) của SKU!");

        mockMvc.perform(get("/admin/san-pham/view")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("280.000 – 310.000 đ")))
                .andExpect(content().string(containsString("Đặt đồng giá tất cả SKU")))
                .andExpect(content().string(not(containsString("chkApDungGiaChoBienThe"))));
    }

    @Test
    @DisplayName("8. API /admin/san-pham/api/dat-dong-gia-tat-ca-bien-the -> cập nhật toàn bộ SKU, đồng bộ giaCoBan và giữ nguyên giá vốn")
    void apiDatDongGiaTatCaBienThe_DongBoGiaBanVaGiuNguyenGiaVon() throws Exception {
        BienTheSanPham bt1 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-BULK-01").maVachBarcode("BC-SKU-BULK-01")
                .giaBan(new BigDecimal("280000")).giaGoc(new BigDecimal("140000"))
                .soLuong(10).kichHoat(true).build());
        BienTheSanPham bt2 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau2.getId()).maKichThuocId(size2.getId())
                .maSku("SKU-BULK-02").maVachBarcode("BC-SKU-BULK-02")
                .giaBan(new BigDecimal("310000")).giaGoc(new BigDecimal("160000"))
                .soLuong(15).kichHoat(true).build());

        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        mockMvc.perform(post("/admin/san-pham/api/dat-dong-gia-tat-ca-bien-the")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("giaBanMoi", "345000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.soBienTheCapNhat").value(2));

        BienTheSanPham bt1Sau = bienTheRepository.findById(bt1.getId()).orElseThrow();
        BienTheSanPham bt2Sau = bienTheRepository.findById(bt2.getId()).orElseThrow();
        SanPham spSau = sanPhamRepository.findById(spTest.getId()).orElseThrow();

        assertEquals(0, new BigDecimal("345000").compareTo(bt1Sau.getGiaBan()));
        assertEquals(0, new BigDecimal("345000").compareTo(bt2Sau.getGiaBan()));
        assertEquals(0, new BigDecimal("345000").compareTo(spSau.getGiaCoBan()));
        assertEquals(0, new BigDecimal("140000").compareTo(bt1Sau.getGiaGoc()));
        assertEquals(0, new BigDecimal("160000").compareTo(bt2Sau.getGiaGoc()));
    }

    @Test
    @DisplayName("9. Lọc khoảng giá theo giá biến thể SKU và hiển thị nút Lưu thay đổi / bộ lọc giá SKU ở quản lý SP & biến thể")
    void locKhoangGiaTheoSkuVaHienThiLuuThayDoiXacNhan() throws Exception {
        spTest.setGiaCoBan(new BigDecimal("280000"));
        sanPhamRepository.save(spTest);

        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SKU-FILTER-01").maVachBarcode("BC-SKU-FILTER-01")
                .giaBan(new BigDecimal("280000")).giaGoc(new BigDecimal("140000"))
                .soLuong(10).kichHoat(true).build());
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId()).maMauSacId(mau2.getId()).maKichThuocId(size2.getId())
                .maSku("SKU-FILTER-02").maVachBarcode("BC-SKU-FILTER-02")
                .giaBan(new BigDecimal("310000")).giaGoc(new BigDecimal("160000"))
                .soLuong(15).kichHoat(true).build());

        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        // Dù giaCoBan = 280000 nằm ngoài [300000, 320000] nhưng có SKU 310000 khớp khoảng giá -> vẫn tìm thấy sản phẩm
        mockMvc.perform(get("/admin/san-pham/hien-thi")
                        .cookie(cookieAdmin)
                        .param("giaTu", "300000")
                        .param("giaDen", "320000"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(MA_SP)))
                .andExpect(content().string(containsString("Khoảng giá bán (đ)")))
                .andExpect(content().string(containsString("locBienTheTheoKhoangGiaInline")))
                .andExpect(content().string(containsString("datDongGiaTatCaBienTheInline")))
                .andExpect(content().string(containsString("luuTatCaBienThe")));

        // Kiểm tra màn hình chi tiết sản phẩm có bộ lọc khoảng giá biến thể + nút Lưu thay đổi
        mockMvc.perform(get("/admin/san-pham/view")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("locGiaTuSkuView")))
                .andExpect(content().string(containsString("locGiaDenSkuView")))
                .andExpect(content().string(containsString("btnLuuTatCaSkuView")))
                .andExpect(content().string(containsString("luuTatCaGiaSkuView")));
    }

    @Test
    @DisplayName("10. Tạo biến thể luôn khởi tạo tồn kho = 0 & giá vốn = 0 đ (bỏ nhập tồn kho ban đầu trên UI, khóa sửa tay tồn kho)")
    void taoBienTheMoi_LuonKhoiTaoTonKhoBangKhongVaAnInputTonKhoBanDau() throws Exception {
        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        // 10a. API thêm biến thể trực tiếp: dù truyền soLuongTon=99, giaGoc=120000 -> DB vẫn phải lưu soLuong=0, giaGoc=0
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("giaBan", "290000")
                        .param("giaGoc", "120000")
                        .param("soLuongTon", "99")
                        .param("maSku", "SKU-ZERO-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt1 = bienTheRepository.findByMaSkuIgnoreCase("SKU-ZERO-01").orElseThrow();
        assertEquals(0, bt1.getSoLuong(), "Thêm biến thể trực tiếp phải luôn khởi tạo tồn kho = 0");
        assertEquals(0, BigDecimal.ZERO.compareTo(bt1.getGiaGoc()), "Thêm biến thể trực tiếp phải luôn khởi tạo giá vốn = 0");

        // 10b. API thêm biến thể nhanh: dù truyền soLuong=88, soLuongTon=88, giaGoc=120000 -> DB vẫn lưu soLuong=0, giaGoc=0
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-nhanh")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "260000")
                        .param("giaGoc", "120000")
                        .param("soLuong", "88")
                        .param("soLuongTon", "88")
                        .param("maSku", "SKU-ZERO-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt2 = bienTheRepository.findByMaSkuIgnoreCase("SKU-ZERO-02").orElseThrow();
        assertEquals(0, bt2.getSoLuong(), "Thêm biến thể nhanh phải luôn khởi tạo tồn kho = 0");
        assertEquals(0, BigDecimal.ZERO.compareTo(bt2.getGiaGoc()), "Thêm biến thể nhanh phải luôn khởi tạo giá vốn = 0");

        // 10c. API thêm hàng loạt JSON: dù truyền soLuong=77, giaGoc=120000 -> DB vẫn lưu soLuong=0, giaGoc=0
        String jsonMatrix = """
                {
                  "maSanPhamId": %d,
                  "danhSachBienThe": [
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "maSku": "SKU-ZERO-03",
                      "giaBan": 240000,
                      "giaGoc": 120000,
                      "soLuong": 77
                    }
                  ]
                }
                """.formatted(spTest.getId(), mau2.getId(), size1.getId());
        mockMvc.perform(post("/admin/san-pham/api/them-hang-loat")
                        .cookie(cookieAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMatrix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        BienTheSanPham bt3 = bienTheRepository.findByMaSkuIgnoreCase("SKU-ZERO-03").orElseThrow();
        assertEquals(0, bt3.getSoLuong(), "Thêm hàng loạt phải luôn khởi tạo tồn kho = 0");
        assertEquals(0, BigDecimal.ZERO.compareTo(bt3.getGiaGoc()), "Thêm hàng loạt phải luôn khởi tạo giá vốn = 0");

        // 10d. Vẫn chặn tồn kho âm với HTTP 400
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-nhanh")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau2.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "240000")
                        .param("soLuongTon", "-1")
                        .param("maSku", "SKU-ZERO-NEG"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // 10e. Giao diện hien-thi & view không còn ô nhập tồn kho ban đầu và có hướng dẫn Phiếu nhập kho
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(cookieAdmin))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("qlbtInputSoLuongTon"))))
                .andExpect(content().string(not(containsString("themNhanhInputSoLuongTon"))))
                .andExpect(content().string(not(containsString("maTranInputSoLuongTon"))))
                .andExpect(content().string(not(containsString("row-soluong"))))
                .andExpect(content().string(containsString("Phiếu nhập kho")));

        mockMvc.perform(get("/admin/san-pham/view")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("themNhanhInputSoLuongTon"))))
                .andExpect(content().string(not(containsString("maTranInputSoLuongTon"))))
                .andExpect(content().string(not(containsString("row-soluong"))))
                .andExpect(content().string(containsString("Phiếu nhập kho")));

        // 10f. Trang chi tiết biến thể hiển thị tồn kho chỉ đọc và POST /admin/bien-the/update không cho sửa tay tồn kho
        bt1.setSoLuong(15);
        bienTheRepository.save(bt1);

        mockMvc.perform(get("/admin/bien-the/view")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(bt1.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("inputSoLuongReadonlyView")))
                .andExpect(content().string(containsString("readonly")));

        mockMvc.perform(post("/admin/bien-the/update")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(bt1.getId()))
                        .param("maSanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("maSku", "SKU-ZERO-01")
                        .param("maVachBarcode", bt1.getMaVachBarcode())
                        .param("soLuong", "999")
                        .param("giaBan", "295000")
                        .param("kichHoat", "true"))
                .andExpect(status().is3xxRedirection());

        BienTheSanPham bt1SauUpdate = bienTheRepository.findById(bt1.getId()).orElseThrow();
        assertEquals(15, bt1SauUpdate.getSoLuong(),
                "Cập nhật biến thể ở /admin/bien-the/update không được phép sửa tay số lượng tồn kho");
    }

    @Test
    @DisplayName("11. Thêm biến thể đã tồn tại hoặc trùng SKU đều bị chặn & trả thông báo lỗi rõ ràng trên cả 3 luồng")
    void themBienTheDaCo_ChanVaTraThongBaoLoiRoRangTrenCa3Luong() throws Exception {
        Cookie cookieAdmin = dangNhapAdmin("superadmin", "hashed_pass_123");

        // Tạo sẵn 1 biến thể (spTest + mau1 + size1)
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTest.getId())
                .maMauSacId(mau1.getId())
                .maKichThuocId(size1.getId())
                .maSku("SKU-EXIST-01")
                .maVachBarcode("BC-SKU-EXIST-01")
                .giaBan(new BigDecimal("290000"))
                .giaGoc(BigDecimal.ZERO)
                .soLuong(0)
                .kichHoat(true)
                .build());

        // 11a. Luồng Thêm trực tiếp trùng màu + size -> 400 + báo rõ tên màu & size
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("giaBan", "310000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")))
                .andExpect(jsonPath("$.message").value(containsString("Xanh Đêm PR")));

        // 11b. Luồng Thêm trực tiếp khác màu+size nhưng nhập tay trùng mã SKU -> 400 + báo lỗi SKU
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau2.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "310000")
                        .param("maSku", "SKU-EXIST-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("SKU-EXIST-01")))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")));

        // 11c. Luồng Thêm 1 SKU nhanh trùng màu + size -> 400 + báo lỗi rõ ràng (không có tiền tố lỗi thừa)
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-nhanh")
                        .cookie(cookieAdmin)
                        .param("sanPhamId", String.valueOf(spTest.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("giaBan", "310000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")));

        // 11d. Luồng Ma trận hàng loạt chứa 1 dòng mới (mau2+size2) + 1 dòng đã có (mau1+size1) -> 400 & rollback toàn bộ (không lưu dòng mới nửa vời)
        String jsonMixedBatch = """
                {
                  "maSanPhamId": %d,
                  "danhSachBienThe": [
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "maSku": "SKU-MIXED-NEW-02",
                      "giaBan": 250000
                    },
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "giaBan": 290000
                    }
                  ]
                }
                """.formatted(spTest.getId(), mau2.getId(), size2.getId(), mau1.getId(), size1.getId());
        mockMvc.perform(post("/admin/san-pham/api/them-hang-loat")
                        .cookie(cookieAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMixedBatch))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")))
                .andExpect(jsonPath("$.message").value(containsString("Xanh Đêm PR")));

        assertTrue(bienTheRepository.findByMaSkuIgnoreCase("SKU-MIXED-NEW-02").isEmpty(),
                "Khi lô thêm hàng loạt có biến thể đã tồn tại phải chặn toàn bộ lô, không lưu biến thể mới nửa vời");

        // 11e. Ma trận hàng loạt nhập tay trùng mã SKU với SKU-EXIST-01 -> 400 + báo lỗi SKU
        String jsonDupSku = """
                {
                  "maSanPhamId": %d,
                  "danhSachBienThe": [
                    {
                      "maMauSacId": %d,
                      "maKichThuocId": %d,
                      "maSku": "SKU-EXIST-01",
                      "giaBan": 250000
                    }
                  ]
                }
                """.formatted(spTest.getId(), mau2.getId(), size2.getId());
        mockMvc.perform(post("/admin/san-pham/api/them-hang-loat")
                        .cookie(cookieAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonDupSku))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("SKU-EXIST-01")))
                .andExpect(jsonPath("$.message").value(containsString("đã tồn tại")));

        // 11f. Giao diện hien-thi & view có đầy đủ khung thông báo lỗi & nút bỏ nhanh biến thể đã có
        mockMvc.perform(get("/admin/san-pham/hien-thi").cookie(cookieAdmin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("maTranAlertBox")))
                .andExpect(content().string(containsString("boTatCaDongDaCoMaTran")))
                .andExpect(content().string(containsString("themNhanhAlertBox")));

        mockMvc.perform(get("/admin/san-pham/view")
                        .cookie(cookieAdmin)
                        .param("id", String.valueOf(spTest.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("maTranAlertBox")))
                .andExpect(content().string(containsString("boTatCaDongDaCoMaTran")))
                .andExpect(content().string(containsString("themNhanhAlertBox")));
    }
}
