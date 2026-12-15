package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.ChatLieu;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.FormDang;
import vn.fpoly.simplain.entity.HinhAnh;
import vn.fpoly.simplain.entity.KichThuoc;
import vn.fpoly.simplain.entity.MauSac;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.ChatLieuRepository;
import vn.fpoly.simplain.repository.DanhMucRepository;
import vn.fpoly.simplain.repository.FormDangRepository;
import vn.fpoly.simplain.repository.HinhAnhRepository;
import vn.fpoly.simplain.repository.KichThuocRepository;
import vn.fpoly.simplain.repository.MauSacRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Kiểm thử trang Thêm sản phẩm (/admin/san-pham/them)")
class ThemSanPhamControllerTest {

    // PNG 1x1 hợp lệ
    private static final byte[] PNG_1X1 = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private static final String SLUG_DM_TEST = "dm-test-them-sp-2026";
    private static final String TEN_CL_TEST = "Chất liệu Test Thêm SP 2026";
    private static final String TEN_FD_TEST = "Form Test Thêm SP 2026";
    private static final String TEN_SP_TEST = "Áo Test Thêm SP Tự Động 2026";
    private static final String SLUG_SP_TEST = "ao-test-them-sp-tu-dong-2026";
    private static final String HEX_MAU_TEST = "#123456";
    private static final String SIZE_1_TEST = "TST1";
    private static final String SIZE_2_TEST = "TST2";

    @Autowired private MockMvc mockMvc;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private BienTheSanPhamRepository bienTheRepository;
    @Autowired private HinhAnhRepository hinhAnhRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private ChatLieuRepository chatLieuRepository;
    @Autowired private FormDangRepository formDangRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;

    private DanhMuc dmTest;
    private ChatLieu clTest;
    private FormDang fdTest;
    private MauSac mauTest;
    private KichThuoc size1;
    private KichThuoc size2;

    @BeforeEach
    void setUp() {
        donDepDuLieuTest();
        dmTest = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Danh mục Test Thêm SP")
                .duongDanSlug(SLUG_DM_TEST)
                .thuTuHienThi(98)
                .kichHoat(true)
                .build());
        clTest = chatLieuRepository.save(ChatLieu.builder()
                .tenChatLieu(TEN_CL_TEST)
                .kichHoat(true)
                .build());
        fdTest = formDangRepository.save(FormDang.builder()
                .tenFormDang(TEN_FD_TEST)
                .kichHoat(true)
                .build());
        mauTest = mauSacRepository.save(MauSac.builder()
                .tenMau("Màu Test 2026")
                .maMau(HEX_MAU_TEST)
                .kichHoat(true)
                .build());
        size1 = kichThuocRepository.save(KichThuoc.builder()
                .maKichThuoc(SIZE_1_TEST)
                .tenKichThuoc("Test S")
                .kichHoat(true)
                .build());
        size2 = kichThuocRepository.save(KichThuoc.builder()
                .maKichThuoc(SIZE_2_TEST)
                .tenKichThuoc("Test M")
                .kichHoat(true)
                .build());
    }

    @AfterEach
    void tearDown() {
        donDepDuLieuTest();
    }

    private void donDepDuLieuTest() {
        sanPhamRepository.findAll().stream()
                .filter(sp -> TEN_SP_TEST.equals(sp.getTenSanPham()) || SLUG_SP_TEST.equals(sp.getDuongDanSlug()))
                .forEach(sp -> {
                    List<HinhAnh> dsAnh = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sp.getId());
                    for (HinhAnh ha : dsAnh) {
                        xoaFileUploadNeuTonTai(ha.getDuongDanAnh());
                    }
                    hinhAnhRepository.deleteAll(dsAnh);
                    List<BienTheSanPham> dsBt = bienTheRepository.findByMaSanPhamId(sp.getId());
                    bienTheRepository.deleteAll(dsBt);
                    sanPhamRepository.delete(sp);
                });
        danhMucRepository.findByDuongDanSlug(SLUG_DM_TEST).ifPresent(danhMucRepository::delete);
        chatLieuRepository.findByTenChatLieu(TEN_CL_TEST).ifPresent(chatLieuRepository::delete);
        formDangRepository.findByTenFormDang(TEN_FD_TEST).ifPresent(formDangRepository::delete);
        mauSacRepository.findByMaMauIgnoreCase(HEX_MAU_TEST).ifPresent(mauSacRepository::delete);
        kichThuocRepository.findByMaKichThuocIgnoreCase(SIZE_1_TEST).ifPresent(kichThuocRepository::delete);
        kichThuocRepository.findByMaKichThuocIgnoreCase(SIZE_2_TEST).ifPresent(kichThuocRepository::delete);
    }

    private void xoaFileUploadNeuTonTai(String url) {
        if (url != null && url.startsWith("/uploads/")) {
            try {
                Path p = Paths.get(url.substring(1));
                Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
    }

    @Test
    @DisplayName("GET /admin/san-pham/them ẩn Nổi bật, bỏ Ảnh phụ, khóa sửa Mã SP và có Ảnh theo màu sắc")
    void trangThemSanPham_HienThiDungCauTrucMoi() throws Exception {
        mockMvc.perform(get("/admin/san-pham/them"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/san-pham/them"))
                .andExpect(content().string(containsString("id=\"maSanPham\"")))
                .andExpect(content().string(containsString("readonly")))
                .andExpect(content().string(containsString("id=\"khuAnhTheoMau\"")))
                .andExpect(content().string(not(containsString("id=\"noiBat\""))))
                .andExpect(content().string(not(containsString("id=\"luoiAnhPhu\""))));
    }

    @Test
    @DisplayName("POST /admin/san-pham/them tự sinh Mã SP, tắt nổi bật, lưu giá riêng từng biến thể và ảnh theo màu")
    void luuTrangThemSanPham_TuSinhMaGiaRiengVaAnhTheoMau() throws Exception {
        MockMultipartFile anhChinh = new MockMultipartFile("anhChinh", "chinh.png", "image/png", PNG_1X1);
        MockMultipartFile anhMau = new MockMultipartFile("anhMau_" + mauTest.getId(), "mau.png", "image/png", PNG_1X1);

        mockMvc.perform(multipart("/admin/san-pham/them")
                        .file(anhChinh)
                        .file(anhMau)
                        .param("tenSanPham", TEN_SP_TEST)
                        .param("maSanPham", "HACK999")
                        .param("moTaChiTiet", "Mô tả chi tiết sản phẩm test tự động sinh mã và ảnh theo màu.")
                        .param("maDanhMucId", String.valueOf(dmTest.getId()))
                        .param("maChatLieuId", String.valueOf(clTest.getId()))
                        .param("maFormDangId", String.valueOf(fdTest.getId()))
                        .param("kichHoat", "true")
                        .param("noiBat", "true")
                        .param("btMau", String.valueOf(mauTest.getId()), String.valueOf(mauTest.getId()))
                        .param("btSize", String.valueOf(size1.getId()), String.valueOf(size2.getId()))
                        .param("btSku", "", "")
                        .param("btGia", "250000", "290000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        SanPham saved = sanPhamRepository.findByDuongDanSlug(SLUG_SP_TEST).orElseThrow();
        assertNotEquals("HACK999", saved.getMaSanPham(), "Server phải tự sinh mã sản phẩm, không nhận mã sửa tay");
        assertTrue(saved.getMaSanPham().startsWith("SP"), "Mã tự sinh phải theo định dạng SP...");
        assertFalse(Boolean.TRUE.equals(saved.getNoiBat()), "Sản phẩm thêm mới không được bật nổi bật");
        assertEquals(0, new BigDecimal("250000").compareTo(saved.getGiaCoBan()), "Giá cơ bản phải bằng giá biến thể thấp nhất");

        List<BienTheSanPham> dsBt = bienTheRepository.findByMaSanPhamId(saved.getId());
        assertEquals(2, dsBt.size());
        BienTheSanPham bt1 = dsBt.stream().filter(b -> size1.getId().equals(b.getMaKichThuocId())).findFirst().orElseThrow();
        BienTheSanPham bt2 = dsBt.stream().filter(b -> size2.getId().equals(b.getMaKichThuocId())).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("250000").compareTo(bt1.getGiaBan()));
        assertEquals(0, new BigDecimal("290000").compareTo(bt2.getGiaBan()));

        List<HinhAnh> anhBt1 = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt1.getId());
        List<HinhAnh> anhBt2 = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt2.getId());
        assertFalse(anhBt1.isEmpty(), "Biến thể 1 phải có ảnh gán theo màu");
        assertFalse(anhBt2.isEmpty(), "Biến thể 2 cùng màu phải được gán chung ảnh");
        assertTrue(Boolean.TRUE.equals(anhBt1.get(0).getLaAnhDaiDien()));
        assertEquals(anhBt1.get(0).getDuongDanAnh(), anhBt2.get(0).getDuongDanAnh());
    }

    @Test
    @DisplayName("POST /admin/san-pham/them liệt kê đủ các thuộc tính vừa bị tắt (400 JSON) và không lưu sản phẩm")
    void luuTrangThemSanPham_BaoLoiKhiNhieuThuocTinhBiTat() throws Exception {
        clTest.setKichHoat(false);
        chatLieuRepository.save(clTest);
        mauTest.setKichHoat(false);
        mauSacRepository.save(mauTest);

        MockMultipartFile anhChinh = new MockMultipartFile("anhChinh", "chinh.png", "image/png", PNG_1X1);

        mockMvc.perform(multipart("/admin/san-pham/them")
                        .file(anhChinh)
                        .param("tenSanPham", TEN_SP_TEST)
                        .param("moTaChiTiet", "Mô tả chi tiết sản phẩm test thuộc tính bị tắt.")
                        .param("maDanhMucId", String.valueOf(dmTest.getId()))
                        .param("maChatLieuId", String.valueOf(clTest.getId()))
                        .param("maFormDangId", String.valueOf(fdTest.getId()))
                        .param("kichHoat", "true")
                        .param("btMau", String.valueOf(mauTest.getId()))
                        .param("btSize", String.valueOf(size1.getId()))
                        .param("btSku", "")
                        .param("btGia", "250000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", allOf(
                        containsString(clTest.getTenChatLieu()),
                        containsString(mauTest.getTenMau())
                )));

        assertTrue(sanPhamRepository.findByDuongDanSlug(SLUG_SP_TEST).isEmpty());
    }
}
