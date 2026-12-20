package vn.fpoly.simplain.controller;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử Web MVC Storefront cho Bộ sưu tập (US2.16).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Storefront Bộ sưu tập (US2.16)")
class BoSuuTapStorefrontTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BoSuuTapRepository boSuuTapRepository;

    @Autowired
    private DanhMucRepository danhMucRepository;

    @Autowired
    private SanPhamRepository sanPhamRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheRepository;

    @Autowired
    private MauSacRepository mauSacRepository;

    @Autowired
    private KichThuocRepository kichThuocRepository;

    @Autowired
    private EntityManager entityManager;

    private String slugBat;
    private String slugTat;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime() % 1_000_000L;
        slugBat = "bst-us216-bat-" + ts;
        slugTat = "bst-us216-tat-" + ts;

        DanhMuc dm = danhMucRepository.findAll().stream().findFirst().orElseGet(() ->
                danhMucRepository.saveAndFlush(DanhMuc.builder()
                        .tenDanhMuc("Danh Mục Test US216")
                        .duongDanSlug("dm-test-us216-" + ts)
                        .kichHoat(true)
                        .build()));

        BoSuuTap bstBat = boSuuTapRepository.saveAndFlush(BoSuuTap.builder()
                .tenBoSuuTap("Bộ Sưu Tập Mở Bán " + ts)
                .duongDanSlug(slugBat)
                .kichHoat(true)
                .build());

        boSuuTapRepository.saveAndFlush(BoSuuTap.builder()
                .tenBoSuuTap("Bộ Sưu Tập Đã Ẩn " + ts)
                .duongDanSlug(slugTat)
                .kichHoat(false)
                .build());

        SanPham sp = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maDanhMucId(dm.getId())
                .maBoSuuTapId(bstBat.getId())
                .maSanPham("SP-BST-" + ts)
                .tenSanPham("Áo Thun Bộ Sưu Tập " + ts)
                .duongDanSlug("ao-thun-bst-" + ts)
                .chatLieu("Cotton")
                .formDang("Regular Fit")
                .moTaChiTiet("Mô tả chi tiết sản phẩm bộ sưu tập test US2.16")
                .giaCoBan(BigDecimal.valueOf(249000))
                .kichHoat(true)
                .build());

        MauSac ms = mauSacRepository.findAll().stream().findFirst().orElseGet(() ->
                mauSacRepository.saveAndFlush(MauSac.builder()
                        .maMau("#111827")
                        .tenMau("Đen US216")
                        .kichHoat(true)
                        .build()));

        KichThuoc kt = kichThuocRepository.findAll().stream().findFirst().orElseGet(() ->
                kichThuocRepository.saveAndFlush(KichThuoc.builder()
                        .maKichThuoc("M216-" + ts)
                        .tenKichThuoc("Size M")
                        .kichHoat(true)
                        .build()));

        bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(sp.getId())
                .maMauSacId(ms.getId())
                .maKichThuocId(kt.getId())
                .maSku("SPCT-BST-" + ts)
                .giaBan(BigDecimal.valueOf(249000))
                .soLuong(10)
                .kichHoat(true)
                .build());

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Danh sách /bo-suu-tap chỉ hiển thị bộ sưu tập đang bật")
    void danhSachBoSuuTap_ChiHienThiDangBat() throws Exception {
        mockMvc.perform(get("/bo-suu-tap"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/bo-suu-tap-danh-sach"))
                .andExpect(content().string(containsString(slugBat)))
                .andExpect(content().string(not(containsString(slugTat))));
    }

    @Test
    @DisplayName("Chi tiết /bo-suu-tap/{slug} hiển thị sản phẩm thuộc BST đang bật và chặn BST đã tắt")
    void chiTietBoSuuTap_VaChanBoSuuTapTat() throws Exception {
        mockMvc.perform(get("/bo-suu-tap/" + slugBat))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/bo-suu-tap-chi-tiet"))
                .andExpect(model().attributeExists("boSuuTap", "danhSachSanPham"))
                .andExpect(content().string(containsString("Áo Thun Bộ Sưu Tập")));

        mockMvc.perform(get("/bo-suu-tap/" + slugTat))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cua-hang"));
    }
}
