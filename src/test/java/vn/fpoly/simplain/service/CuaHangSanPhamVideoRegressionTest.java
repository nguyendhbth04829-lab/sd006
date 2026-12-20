package vn.fpoly.simplain.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.fpoly.simplain.dto.BienTheHangLoatItemRequest;
import vn.fpoly.simplain.dto.ThemNhanhBienTheRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Kiểm thử hồi quy Nhóm 5: Cửa hàng, Sản phẩm, Biến thể, Danh mục & Video")
class CuaHangSanPhamVideoRegressionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private VideoSanPhamService videoSanPhamService;
    @Autowired private SanPhamService sanPhamService;
    @Autowired private BienTheSanPhamService bienTheSanPhamService;
    @Autowired private DanhMucService danhMucService;

    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private BienTheSanPhamRepository bienTheRepository;
    @Autowired private HinhAnhRepository hinhAnhRepository;
    @Autowired private VideoSanPhamRepository videoSanPhamRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;

    private final List<Long> createdSpIds = new ArrayList<>();
    private final List<Long> createdDmIds = new ArrayList<>();
    private final List<Path> createdFiles = new ArrayList<>();

    private DanhMuc dmRoot;
    private MauSac mau1;
    private KichThuoc size1;
    private KichThuoc size2;
    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        dmRoot = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("DM G5 " + suffix)
                .duongDanSlug("dm-g5-" + suffix.toLowerCase())
                .thuTuHienThi(900)
                .kichHoat(true)
                .build());
        createdDmIds.add(dmRoot.getId());

        List<MauSac> dsMau = mauSacRepository.findAll();
        assertFalse(dsMau.isEmpty(), "Cần có ít nhất 1 màu sắc trong DB");
        mau1 = dsMau.get(0);

        List<KichThuoc> dsSize = kichThuocRepository.findAll();
        assertTrue(dsSize.size() >= 2, "Cần có ít nhất 2 kích thước trong DB");
        size1 = dsSize.get(0);
        size2 = dsSize.get(1);
    }

    @AfterEach
    void tearDown() {
        for (Long spId : createdSpIds) {
            videoSanPhamRepository.findByMaSanPhamId(spId).ifPresent(videoSanPhamRepository::delete);
            List<HinhAnh> anhs = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(spId);
            for (HinhAnh ha : anhs) {
                if (ha.getDuongDanAnh() != null && ha.getDuongDanAnh().startsWith("/uploads/sku_color_")) {
                    createdFiles.add(Paths.get("uploads").resolve(ha.getDuongDanAnh().substring("/uploads/".length())));
                }
            }
            hinhAnhRepository.deleteAll(anhs);
            List<BienTheSanPham> bts = bienTheRepository.findByMaSanPhamIdOrderByIdDesc(spId);
            bienTheRepository.deleteAll(bts);
            sanPhamRepository.findById(spId).ifPresent(sanPhamRepository::delete);
        }
        // Xóa danh mục con trước, cha sau
        for (int i = createdDmIds.size() - 1; i >= 0; i--) {
            Long dmId = createdDmIds.get(i);
            danhMucRepository.findById(dmId).ifPresent(danhMucRepository::delete);
        }
        for (Path p : createdFiles) {
            try {
                Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
    }

    private SanPham taoSanPhamMau(String codeSuffix, Long danhMucId, BigDecimal giaCoBan, String huongDanSize) {
        SanPham sp = sanPhamRepository.save(SanPham.builder()
                .maSanPham("SPG5-" + suffix + "-" + codeSuffix)
                .tenSanPham("San Pham G5 " + suffix + " " + codeSuffix)
                .duongDanSlug("sp-g5-" + suffix.toLowerCase() + "-" + codeSuffix.toLowerCase())
                .maDanhMucId(danhMucId)
                .giaCoBan(giaCoBan)
                .chatLieu("Cotton 100%")
                .formDang("Regular Fit")
                .moTaChiTiet("Mo ta chi tiet day du cho kiem thu nhom 5 " + codeSuffix)
                .huongDanChonSize(huongDanSize)
                .kichHoat(true)
                .noiBat(false)
                .build());
        createdSpIds.add(sp.getId());
        return sp;
    }

    @Test
    @DisplayName("1. Tắt video đồng bộ xóa san_pham.video_url, ẩn ngoài cửa hàng, bỏ tích kichHoat lưu false & chặn upload file nguy hiểm")
    void kiemTraVideoAnHienCheckboxVaValidateUpload() throws Exception {
        SanPham sp = taoSanPhamMau("VID", dmRoot.getId(), new BigDecimal("250000"), null);

        // Chặn file độc hại .html / .exe / .svg
        MockMultipartFile htmlFile = new MockMultipartFile("fileVideo", "xss.html", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> videoSanPhamService.luuVideoTuFile(htmlFile));

        MockMultipartFile exeFile = new MockMultipartFile("fileVideo", "malware.exe", "application/octet-stream", "MZ".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> videoSanPhamService.luuVideoTuFile(exeFile));

        // Thêm video đang bật -> san_pham.video_url phải có giá trị
        VideoSanPham v = videoSanPhamService.them(VideoSanPham.builder()
                .maSanPhamId(sp.getId())
                .tieuDe("Video Test G5")
                .videoUrl("https://cdn.example.com/demo.mp4")
                .kichHoat(true)
                .build(), null);
        assertEquals("https://cdn.example.com/demo.mp4", sanPhamRepository.findById(sp.getId()).orElseThrow().getVideoUrl());

        // Tắt video -> san_pham.video_url phải về null và trang chi tiết sản phẩm không hiển thị video
        videoSanPhamService.doiTrangThai(v.getId());
        assertNull(sanPhamRepository.findById(sp.getId()).orElseThrow().getVideoUrl());

        mockMvc.perform(get("/cua-hang/san-pham/" + sp.getId()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("videoUrlHienThi", org.hamcrest.Matchers.nullValue()));

        // Bật lại -> khôi phục san_pham.video_url
        videoSanPhamService.doiTrangThai(v.getId());
        assertEquals("https://cdn.example.com/demo.mp4", sanPhamRepository.findById(sp.getId()).orElseThrow().getVideoUrl());

        // Lưu từ /admin/san-pham/luu-video khi bỏ chọn checkbox kichHoat (không truyền param kichHoat) -> phải lưu false
        mockMvc.perform(post("/admin/san-pham/luu-video")
                        .param("sanPhamId", String.valueOf(sp.getId()))
                        .param("tieuDe", "Video Sau Khi Bo Tich")
                        .param("videoUrl", "https://cdn.example.com/demo.mp4"))
                .andExpect(status().is3xxRedirection());

        VideoSanPham sauLuu = videoSanPhamRepository.findByMaSanPhamId(sp.getId()).orElseThrow();
        assertFalse(Boolean.TRUE.equals(sauLuu.getKichHoat()), "Bỏ chọn checkbox Hiển thị ngay phải lưu kichHoat = false");
        assertNull(sanPhamRepository.findById(sp.getId()).orElseThrow().getVideoUrl());
    }

    @Test
    @DisplayName("2. Lọc khoảng giá Storefront loại bỏ sản phẩm có biến thể nằm ngoài hai đầu khoảng giá")
    void kiemTraLocKhoangGiaChinhXac() {
        SanPham spNgoaiKhoang = taoSanPhamMau("OUT", dmRoot.getId(), new BigDecimal("250000"), null);
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spNgoaiKhoang.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-OUT1-" + suffix).maVachBarcode("BC-OUT1-" + suffix)
                .giaBan(new BigDecimal("100000")).giaGoc(new BigDecimal("120000")).soLuong(10).kichHoat(true).build());
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spNgoaiKhoang.getId()).maMauSacId(mau1.getId()).maKichThuocId(size2.getId())
                .maSku("SPCT-OUT2-" + suffix).maVachBarcode("BC-OUT2-" + suffix)
                .giaBan(new BigDecimal("500000")).giaGoc(new BigDecimal("550000")).soLuong(10).kichHoat(true).build());

        SanPham spTrongKhoang = taoSanPhamMau("IN", dmRoot.getId(), new BigDecimal("280000"), null);
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spTrongKhoang.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-IN1-" + suffix).maVachBarcode("BC-IN1-" + suffix)
                .giaBan(new BigDecimal("280000")).giaGoc(new BigDecimal("350000")).soLuong(10).kichHoat(true).build());

        Page<SanPham> page = sanPhamService.timKiemVaLocStorefront(
                suffix, dmRoot.getId(), null,
                null, null, null,
                new BigDecimal("200000"), new BigDecimal("350000"),
                "moi-nhat", 0, 20
        );
        List<Long> ids = page.getContent().stream().map(SanPham::getId).toList();
        assertTrue(ids.contains(spTrongKhoang.getId()), "Sản phẩm có biến thể 280k phải nằm trong kết quả [200k, 350k]");
        assertFalse(ids.contains(spNgoaiKhoang.getId()), "Sản phẩm chỉ có biến thể 100k và 500k KHÔNG được lọt vào [200k, 350k]");
    }

    @Test
    @DisplayName("3. Cây danh mục không rò rỉ danh mục cha đã tắt, xử lý đúng cấp 3 và lọc Storefront bao gồm danh mục cháu")
    void kiemTraCayDanhMucVaLocDaCap() {
        // Danh mục cha đang TẮT nhưng có con đang BẬT
        DanhMuc dmChaTat = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Cha Tat " + suffix)
                .duongDanSlug("cha-tat-" + suffix.toLowerCase())
                .thuTuHienThi(901)
                .kichHoat(false)
                .build());
        createdDmIds.add(dmChaTat.getId());

        DanhMuc dmConCuaChaTat = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Con Cua Cha Tat " + suffix)
                .duongDanSlug("con-cha-tat-" + suffix.toLowerCase())
                .maDanhMucCha(dmChaTat.getId())
                .thuTuHienThi(902)
                .kichHoat(true)
                .build());
        createdDmIds.add(dmConCuaChaTat.getId());

        // Hệ thống 3 cấp: dmRoot (Cấp 1) -> dmCap2 -> dmCap3
        DanhMuc dmCap2 = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Cap 2 " + suffix)
                .duongDanSlug("cap-2-" + suffix.toLowerCase())
                .maDanhMucCha(dmRoot.getId())
                .thuTuHienThi(903)
                .kichHoat(true)
                .build());
        createdDmIds.add(dmCap2.getId());

        DanhMuc dmCap3 = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Cap 3 " + suffix)
                .duongDanSlug("cap-3-" + suffix.toLowerCase())
                .maDanhMucCha(dmCap2.getId())
                .thuTuHienThi(904)
                .kichHoat(true)
                .build());
        createdDmIds.add(dmCap3.getId());

        SanPham spCap3 = taoSanPhamMau("LV3", dmCap3.getId(), new BigDecimal("299000"), null);
        bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spCap3.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-LV3-" + suffix).maVachBarcode("BC-LV3-" + suffix)
                .giaBan(new BigDecimal("299000")).giaGoc(new BigDecimal("350000")).soLuong(10).kichHoat(true).build());

        List<DanhMuc> cayActive = danhMucService.layCayDanhMuc(null, true);
        assertFalse(cayActive.stream().anyMatch(d -> dmChaTat.getId().equals(d.getId())),
                "Danh mục cha đã tắt không được xuất hiện trên cây Storefront (kichHoat=true)");
        assertFalse(cayActive.stream().anyMatch(d -> Long.valueOf(-1L).equals(d.getId())
                        && d.getDanhMucConList() != null
                        && d.getDanhMucConList().stream().anyMatch(c -> dmCap3.getId().equals(c.getId()))),
                "Danh mục cấp 3 không được rơi vào nhóm mồ côi id=-1");

        DanhMuc gocTrongCay = cayActive.stream().filter(d -> dmRoot.getId().equals(d.getId())).findFirst().orElseThrow();
        assertTrue(gocTrongCay.getDanhMucConList().stream().anyMatch(c -> dmCap3.getId().equals(c.getId())),
                "Danh mục cấp 3 phải nằm dưới đúng danh mục gốc");

        // Lọc sản phẩm theo danh mục gốc cấp 1 phải trả về cả sản phẩm ở danh mục cấp 3
        Page<SanPham> page = sanPhamService.timKiemVaLocStorefront(
                suffix, dmRoot.getId(), null, null, null, null, null, null, "moi-nhat", 0, 20);
        assertTrue(page.getContent().stream().anyMatch(p -> spCap3.getId().equals(p.getId())),
                "Lọc theo danh mục cha cấp 1 phải bao gồm cả sản phẩm ở danh mục cháu cấp 3");
    }

    @Test
    @DisplayName("4. Gán ảnh theo màu dùng đúng ảnh mới không chèn trùng & Xóa ảnh SP dùng chung giữ nguyên file vật lý")
    void kiemTraGanAnhTheoMauVaXoaAnhDungChung() throws Exception {
        SanPham sp = taoSanPhamMau("IMG", dmRoot.getId(), new BigDecimal("300000"), null);
        BienTheSanPham bt1 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-IMG1-" + suffix).maVachBarcode("BC-IMG1-" + suffix)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("350000")).soLuong(5).kichHoat(true).build());
        BienTheSanPham bt2 = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau1.getId()).maKichThuocId(size2.getId())
                .maSku("SPCT-IMG2-" + suffix).maVachBarcode("BC-IMG2-" + suffix)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("350000")).soLuong(5).kichHoat(true).build());

        // Tạo ảnh cũ làm đại diện cho bt1
        hinhAnhRepository.save(HinhAnh.builder()
                .maSanPhamId(sp.getId()).maBienTheId(bt1.getId())
                .duongDanAnh("/uploads/old_cover.jpg").laAnhDaiDien(true).thuTu(1).build());

        // Upload ảnh mới gán cho toàn bộ màu
        MockMultipartFile fileMoi = new MockMultipartFile("fileAnh", "new_color.png", "image/png", new byte[]{1, 2, 3, 4});
        int updatedCount = bienTheSanPhamService.ganAnhTheoMauSac(sp.getId(), mau1.getId(), null, fileMoi, null);
        assertEquals(2, updatedCount);

        List<HinhAnh> anhBt1 = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt1.getId());
        List<HinhAnh> anhBt2 = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(bt2.getId());
        assertEquals(2, anhBt1.size(), "bt1 chỉ nên có 1 ảnh cũ + 1 ảnh mới (không bị chèn trùng 2 dòng mới)");
        assertEquals(1, anhBt2.size());
        assertNotEquals("/uploads/old_cover.jpg", anhBt1.get(0).getDuongDanAnh(), "Ảnh đại diện mới không được bị lấy nhầm thành ảnh cũ");
        assertEquals(anhBt1.get(0).getDuongDanAnh(), anhBt2.get(0).getDuongDanAnh());
        assertTrue(anhBt1.get(0).getDuongDanAnh().startsWith("/uploads/sku_color_"));

        // Kiểm tra xóa ảnh sản phẩm dùng chung đường dẫn với biến thể KHÔNG xóa mất file vật lý
        Path uploadsDir = Paths.get("uploads");
        Files.createDirectories(uploadsDir);
        String sharedFileName = "shared_g5_" + suffix + ".png";
        Path sharedFilePath = uploadsDir.resolve(sharedFileName);
        Files.write(sharedFilePath, new byte[]{10, 20, 30});
        createdFiles.add(sharedFilePath);
        String sharedUrl = "/uploads/" + sharedFileName;

        HinhAnh haSanPham = hinhAnhRepository.save(HinhAnh.builder()
                .maSanPhamId(sp.getId()).maBienTheId(null)
                .duongDanAnh(sharedUrl).laAnhDaiDien(false).thuTu(2).build());
        hinhAnhRepository.save(HinhAnh.builder()
                .maSanPhamId(sp.getId()).maBienTheId(bt2.getId())
                .duongDanAnh(sharedUrl).laAnhDaiDien(false).thuTu(3).build());

        sanPhamService.xoaHinhAnhSanPham(sp.getId(), haSanPham.getId());
        assertTrue(Files.exists(sharedFilePath), "File vật lý đang được biến thể dùng chung KHÔNG được bị xóa!");
    }

    @Test
    @DisplayName("5. Chặn giá/tồn âm & trùng barcode ở API biến thể trực tiếp, themHangLoat và rollback SP mồ côi khi upload lỗi")
    void kiemTraValidateBienTheVaRollbackTaoSanPham() throws Exception {
        SanPham sp = taoSanPhamMau("VAL", dmRoot.getId(), new BigDecimal("200000"), "Cao 1m70-1m75 nang 65kg mac size L");
        BienTheSanPham bt = bienTheRepository.save(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau1.getId()).maKichThuocId(size1.getId())
                .maSku("SPCT-VAL1-" + suffix).maVachBarcode("BC-DUP-" + suffix)
                .giaBan(new BigDecimal("200000")).giaGoc(new BigDecimal("320000")).soLuong(12).kichHoat(true).build());

        // Chặn giá bán âm khi thêm biến thể trực tiếp
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .param("sanPhamId", String.valueOf(sp.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "-50000")
                        .param("soLuongTon", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Chặn trùng barcode khi thêm biến thể trực tiếp
        mockMvc.perform(post("/admin/san-pham/api/them-bien-the-truc-tiep")
                        .param("sanPhamId", String.valueOf(sp.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size2.getId()))
                        .param("giaBan", "210000")
                        .param("soLuongTon", "5")
                        .param("maVachBarcode", "BC-DUP-" + suffix))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Chặn tồn kho âm khi sửa biến thể trực tiếp
        mockMvc.perform(post("/admin/san-pham/api/sua-bien-the-truc-tiep")
                        .param("id", String.valueOf(bt.getId()))
                        .param("giaBan", "200000")
                        .param("soLuongTon", "-3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Chặn giá âm ở themHangLoat
        ThemNhanhBienTheRequest batchReq = new ThemNhanhBienTheRequest();
        batchReq.setMaSanPhamId(sp.getId());
        BienTheHangLoatItemRequest badItem = new BienTheHangLoatItemRequest();
        badItem.setMaMauSacId(mau1.getId());
        badItem.setMaKichThuocId(size2.getId());
        badItem.setGiaBan(new BigDecimal("-1000"));
        badItem.setSoLuong(5);
        batchReq.setDanhSachBienThe(List.of(badItem));
        assertThrows(IllegalArgumentException.class, () -> bienTheSanPhamService.themHangLoat(batchReq));

        // Rollback sản phẩm mồ côi khi upload video không hợp lệ trong POST /admin/san-pham/add
        String maSpLoi = "SP-ORPHAN-" + suffix;
        MockMultipartFile badVideo = new MockMultipartFile("fileVideoQuangCao", "evil.exe", "application/octet-stream", "BAD".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/admin/san-pham/add")
                        .file(badVideo)
                        .param("maSanPham", maSpLoi)
                        .param("tenSanPham", "San Pham Upload Video Loi " + suffix)
                        .param("maDanhMucId", String.valueOf(dmRoot.getId()))
                        .param("giaCoBan", "250000")
                        .param("chatLieu", "Cotton")
                        .param("formDang", "Regular Fit")
                        .param("moTaChiTiet", "Mo ta san pham kiem tra rollback khi upload video loi"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("thongBaoLoi"));

        assertTrue(sanPhamRepository.findByMaSanPhamIgnoreCase(maSpLoi).isEmpty(),
                "Khi upload video lỗi phải dọn sạch sản phẩm mới tạo để không để lại bản ghi mồ côi trong DB");

        // Kiểm tra trang chi tiết sản phẩm ngoài cửa hàng: ngoài Flash Sale không lộ gia_goc (giá vốn AVCO), chỉ hiển thị giá bán và hướng dẫn chọn size riêng
        MvcResult spDetailRes = mockMvc.perform(get("/cua-hang/san-pham/" + sp.getId()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("giaGocHienThi", new BigDecimal("200000.00")))
                .andExpect(content().string(containsString("Cao 1m70-1m75 nang 65kg mac size L")))
                .andExpect(content().string(containsString("id=\"lightboxMainImg\"")))
                .andReturn();
        String detailHtml = spDetailRes.getResponse().getContentAsString();
        assertFalse(detailHtml.contains("id=\"lightboxMainImg\"\r\n                 src=\"\"")
                        || detailHtml.contains("id=\"lightboxMainImg\" src=\"\""),
                "Ảnh lightbox không được gắn src=\"\" lúc tải trang để tránh bị anh-du-phong.js ẩn mất");
    }
}
