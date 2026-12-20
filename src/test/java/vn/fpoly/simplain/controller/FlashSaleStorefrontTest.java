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
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử hiển thị giá Flash Sale và hoàn giá thường khi hết giờ / hết suất trên Storefront (US6.05).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Storefront Flash Sale (US6.05)")
class FlashSaleStorefrontTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FlashSaleRepository flashSaleRepository;

    @Autowired
    private ChiTietFlashSaleRepository chiTietFlashSaleRepository;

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

    private SanPham sp;
    private BienTheSanPham bt;
    private FlashSale flashSale;
    private ChiTietFlashSale chiTietFlashSale;

    @BeforeEach
    void setUp() {
        // Vô hiệu hóa đợt cũ tránh chồng chéo trong phạm vi test
        flashSaleRepository.findAll().forEach(fs -> {
            if (Boolean.TRUE.equals(fs.getKichHoat())) {
                fs.setKichHoat(false);
                flashSaleRepository.save(fs);
            }
        });
        flashSaleRepository.flush();

        long ts = System.nanoTime() % 1_000_000L;
        DanhMuc dm = danhMucRepository.findAll().stream().findFirst().orElseGet(() ->
                danhMucRepository.saveAndFlush(DanhMuc.builder()
                        .tenDanhMuc("Danh Mục FS " + ts)
                        .duongDanSlug("dm-fs-" + ts)
                        .kichHoat(true)
                        .build()));

        sp = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maDanhMucId(dm.getId())
                .maSanPham("SP-FS-SF-" + ts)
                .tenSanPham("Áo Polo Flash Sale " + ts)
                .duongDanSlug("ao-polo-fs-sf-" + ts)
                .chatLieu("Cotton")
                .formDang("Regular Fit")
                .moTaChiTiet("Mô tả chi tiết sản phẩm Flash Sale test US6.05")
                .giaCoBan(BigDecimal.valueOf(300000))
                .kichHoat(true)
                .build());

        MauSac ms = mauSacRepository.findAll().stream().findFirst().orElseGet(() ->
                mauSacRepository.saveAndFlush(MauSac.builder()
                        .maMau("#0F172A")
                        .tenMau("Than Chì")
                        .kichHoat(true)
                        .build()));

        KichThuoc kt = kichThuocRepository.findAll().stream().findFirst().orElseGet(() ->
                kichThuocRepository.saveAndFlush(KichThuoc.builder()
                        .maKichThuoc("L-FS-" + ts)
                        .tenKichThuoc("Size L")
                        .kichHoat(true)
                        .build()));

        bt = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(sp.getId())
                .maMauSacId(ms.getId())
                .maKichThuocId(kt.getId())
                .maSku("SPCT-FS-SF-" + ts)
                .giaBan(BigDecimal.valueOf(300000))
                .soLuong(30)
                .kichHoat(true)
                .build());

        flashSale = flashSaleRepository.saveAndFlush(FlashSale.builder()
                .tieuDe("Flash Sale Đang Diễn Ra " + ts)
                .thoiGianBatDau(LocalDateTime.now().minusHours(1))
                .thoiGianKetThuc(LocalDateTime.now().plusHours(2))
                .kichHoat(true)
                .build());

        chiTietFlashSale = chiTietFlashSaleRepository.saveAndFlush(ChiTietFlashSale.builder()
                .maFlashSaleId(flashSale.getId())
                .maBienTheId(bt.getId())
                .giaFlashSale(BigDecimal.valueOf(195000))
                .soLuongMoBan(10)
                .soLuongDaBan(2)
                .build());

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Khi Flash Sale đang chạy và còn suất: hiển thị giá sốc, giá gốc và banner Flash Sale")
    void chiTietSanPham_HienThiGiaFlashSaleKhiConSuat() throws Exception {
        mockMvc.perform(get("/cua-hang/san-pham/" + sp.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/chi-tiet-san-pham"))
                .andExpect(model().attribute("chiTietFlashSaleDangChon", notNullValue()))
                .andExpect(model().attribute("giaBanHienThi", comparesEqualTo(BigDecimal.valueOf(195000))))
                .andExpect(model().attribute("giaGocHienThi", comparesEqualTo(BigDecimal.valueOf(300000))));
    }

    @Test
    @DisplayName("Khi Flash Sale hết suất: hoàn về giá bán thường của biến thể")
    void chiTietSanPham_HetSuatVeGiaThuong() throws Exception {
        chiTietFlashSale.setSoLuongDaBan(10);
        chiTietFlashSaleRepository.saveAndFlush(chiTietFlashSale);
        entityManager.clear();

        mockMvc.perform(get("/cua-hang/san-pham/" + sp.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/chi-tiet-san-pham"))
                .andExpect(model().attribute("chiTietFlashSaleDangChon", nullValue()))
                .andExpect(model().attribute("giaBanHienThi", comparesEqualTo(BigDecimal.valueOf(300000))));
    }
}
