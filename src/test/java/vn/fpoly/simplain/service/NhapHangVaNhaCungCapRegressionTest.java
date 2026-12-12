package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử hồi quy Nhóm 7: Nhập hàng & Nhà cung cấp")
class NhapHangVaNhaCungCapRegressionTest {

    @Autowired private NhapHangService nhapHangService;
    @Autowired private NhaCungCapRepository nhaCungCapRepository;
    @Autowired private PhieuNhapHangRepository phieuNhapHangRepository;
    @Autowired private BienTheSanPhamRepository bienTheRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private HinhAnhRepository hinhAnhRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;
    @Autowired private NhanVienRepository nhanVienRepository;
    @Autowired private MockMvc mockMvc;

    private String suffix;
    private SanPham sp;
    private BienTheSanPham btSeed130;
    private NhaCungCap nccActive;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        DanhMuc dm = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM G7 " + suffix)
                .duongDanSlug("dm-g7-" + suffix.toLowerCase())
                .thuTuHienThi(960)
                .kichHoat(true)
                .build());

        MauSac mau = mauSacRepository.findAll().get(0);
        KichThuoc size = kichThuocRepository.findAll().get(0);

        sp = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPG7-" + suffix)
                .tenSanPham("San Pham Nhap Hang G7 " + suffix)
                .duongDanSlug("sp-g7-" + suffix.toLowerCase())
                .maDanhMucId(dm.getId())
                .giaCoBan(new BigDecimal("300000"))
                .chatLieu("Cotton")
                .formDang("Regular Fit")
                .moTaChiTiet("Mo ta san pham kiem thu nhap hang nhom 7")
                .kichHoat(true)
                .build());

        // Mô phỏng đúng dữ liệu seeder: giaBan = 300k, giaGoc = 390k (130% giá bán)
        btSeed130 = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(sp.getId())
                .maMauSacId(mau.getId())
                .maKichThuocId(size.getId())
                .maSku("SKUG7-" + suffix)
                .maVachBarcode("BCG7-" + suffix)
                .giaBan(new BigDecimal("300000"))
                .giaGoc(new BigDecimal("390000"))
                .soLuong(10)
                .kichHoat(true)
                .build());

        hinhAnhRepository.saveAndFlush(HinhAnh.builder()
                .maSanPhamId(sp.getId())
                .maBienTheId(btSeed130.getId())
                .duongDanAnh("/uploads/thumb_g7_" + suffix + ".jpg")
                .laAnhDaiDien(true)
                .thuTu(1)
                .build());

        nccActive = nhaCungCapRepository.saveAndFlush(NhaCungCap.builder()
                .maNhaCungCap("NCC-G7A-" + suffix)
                .tenNhaCungCap("NCC Chinh Hang G7 " + suffix)
                .maSoThue("01099" + suffix)
                .chinhHang(true)
                .kichHoat(true)
                .build());
    }

    @Test
    @DisplayName("1. Giá nhập gợi ý không lấy giá bán lẻ 130%, giá vốn bình quân xử lý đúng cả giá nhập 0đ & null-safe")
    void kiemTraGiaNhapGoiYVaGiaVonBinhQuan() {
        // Biến thể seed giaGoc=390k > giaBan=300k -> phải gợi ý 60% giá bán = 180.000đ (không phải 390k!)
        BigDecimal goiY = nhapHangService.tinhGiaNhapGoiY(btSeed130);
        assertEquals(0, new BigDecimal("180000").compareTo(goiY),
                "Giá nhập gợi ý không được lấy giaGoc=390k (giá niêm yết bán lẻ 130%)");

        // Null-safe khi cả giaBan và giaGoc đều null
        BienTheSanPham btNull = BienTheSanPham.builder().giaBan(null).giaGoc(null).build();
        assertDoesNotThrow(() -> nhapHangService.tinhGiaNhapGoiY(btNull));

        // Lần nhập 1: 10 cái giá 150.000đ (hoàn tất ngay) -> không trộn 390.000đ vào, giá vốn = 150.000đ, tồn = 20
        PhieuNhapHang p1 = nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).ghiChu("Nhap lan 1").build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(btSeed130.getId())
                        .soLuongNhap(10)
                        .giaNhap(new BigDecimal("150000"))
                        .build()),
                true
        );
        assertEquals("DA_NHAP", p1.getTrangThai());
        BienTheSanPham sauLan1 = bienTheRepository.findById(btSeed130.getId()).orElseThrow();
        assertEquals(20, sauLan1.getSoLuong());
        assertEquals(0, new BigDecimal("150000").compareTo(sauLan1.getGiaGoc()),
                "Lần nhập đầu không được trộn giá bán lẻ 390k vào giá vốn bình quân");

        // Lần nhập 2: 20 cái hàng tặng khuyến mãi giá 0đ -> giá vốn bình quân = (20*150k + 20*0)/40 = 75.000đ
        nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).ghiChu("Nhap KM 0d").build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(btSeed130.getId())
                        .soLuongNhap(20)
                        .giaNhap(BigDecimal.ZERO)
                        .build()),
                true
        );
        BienTheSanPham sauLan2 = bienTheRepository.findById(btSeed130.getId()).orElseThrow();
        assertEquals(40, sauLan2.getSoLuong());
        assertEquals(0, new BigDecimal("75000").compareTo(sauLan2.getGiaGoc()),
                "Hàng nhập khuyến mãi giá 0đ phải được đưa vào công thức bình quân gia quyền");
    }

    @Test
    @DisplayName("2. Chống hoàn tất phiếu nhập 2 lần, chặn hủy lại phiếu đã hủy & validate mảng tham số")
    void kiemTraChongHoanTat2LanHuyLapVaValidateMang() throws Exception {
        PhieuNhapHang phieuCho = nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).ghiChu("Phieu cho nhap").build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(btSeed130.getId())
                        .soLuongNhap(5)
                        .giaNhap(new BigDecimal("160000"))
                        .build()),
                false
        );

        // Hoàn tất lần 1 thành công -> tồn kho từ 10 -> 15
        nhapHangService.hoanTatPhieuNhap(phieuCho.getId());
        assertEquals(15, bienTheRepository.findById(btSeed130.getId()).orElseThrow().getSoLuong());

        // Hoàn tất lần 2 -> phải ném IllegalStateException và KHÔNG cộng kho thêm
        assertThrows(IllegalStateException.class, () -> nhapHangService.hoanTatPhieuNhap(phieuCho.getId()));
        assertEquals(15, bienTheRepository.findById(btSeed130.getId()).orElseThrow().getSoLuong());

        // Tạo phiếu khác để hủy -> hủy lần 1 thành công, hủy lần 2 bị chặn
        PhieuNhapHang phieuDeHuy = nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).ghiChu("Phieu se huy").build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(btSeed130.getId())
                        .soLuongNhap(3)
                        .giaNhap(new BigDecimal("160000"))
                        .build()),
                false
        );
        nhapHangService.huyPhieuNhap(phieuDeHuy.getId(), "Doi nha cung cap");
        assertThrows(IllegalStateException.class, () -> nhapHangService.huyPhieuNhap(phieuDeHuy.getId(), "Huy lan 2"));

        // Mảng tham số không khớp độ dài ở POST /admin/nhap-hang/luu-phieu -> không 500, redirect kèm thongBaoLoi
        mockMvc.perform(post("/admin/nhap-hang/luu-phieu")
                        .param("maNhaCungCapId", String.valueOf(nccActive.getId()))
                        .param("bienTheIds", String.valueOf(btSeed130.getId()), String.valueOf(btSeed130.getId()))
                        .param("soLuongs", "5")
                        .param("giaNhaps", "150000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/nhap-hang/tao-phieu"))
                .andExpect(flash().attribute("thongBaoLoi", containsString("không đồng bộ")));
    }

    @Test
    @DisplayName("3. Nhà cung cấp: tạo loại Phổ thông (chinhHang=false), tìm theo MST, chặn sửa trùng mã/rỗng tên & ảnh thumbnail nhập hàng")
    void kiemTraNhaCungCapVaAnhThumbnailNhapHang() throws Exception {
        // Tạo NCC phổ thông (checkbox bỏ tích -> chinhHang = null)
        NhaCungCap nccPhoThong = nhapHangService.luuNhaCungCap(NhaCungCap.builder()
                .maNhaCungCap("NCC-PT-" + suffix)
                .tenNhaCungCap("Xuong May Pho Thong " + suffix)
                .maSoThue("MST-9988-" + suffix)
                .chinhHang(null)
                .kichHoat(true)
                .build());
        assertFalse(Boolean.TRUE.equals(nccPhoThong.getChinhHang()),
                "Bỏ tích Chính hãng khi tạo mới NCC phải lưu chinhHang = false (Phổ thông)");

        // Tìm kiếm theo MST phải tìm ra NCC này
        List<NhaCungCap> kqTimMst = nhapHangService.timKiemNhaCungCap("MST-9988-" + suffix, "TAT_CA");
        assertEquals(1, kqTimMst.size());
        assertEquals(nccPhoThong.getId(), kqTimMst.get(0).getId());

        // Sửa NCC trùng mã với NCC khác -> ném IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> nhapHangService.luuNhaCungCap(NhaCungCap.builder()
                .id(nccPhoThong.getId())
                .maNhaCungCap(nccActive.getMaNhaCungCap())
                .tenNhaCungCap("Ten Hop Le")
                .chinhHang(false)
                .kichHoat(true)
                .build()));

        // Sửa NCC với tên rỗng -> ném IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> nhapHangService.luuNhaCungCap(NhaCungCap.builder()
                .id(nccPhoThong.getId())
                .maNhaCungCap(nccPhoThong.getMaNhaCungCap())
                .tenNhaCungCap("   ")
                .chinhHang(false)
                .kichHoat(true)
                .build()));

        // Kiểm tra ảnh thumbnail sản phẩm trên màn hình Nhập hàng (API quét barcode, API biến thể & chi tiết phiếu)
        String expectedThumb = "/uploads/thumb_g7_" + suffix + ".jpg";
        mockMvc.perform(get("/admin/nhap-hang/api/quet-barcode").param("maQuet", btSeed130.getMaVachBarcode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.anhUrl").value(expectedThumb))
                .andExpect(jsonPath("$.giaGocGoiY").value(180000));

        mockMvc.perform(get("/admin/nhap-hang/api/bien-the-theo-san-pham").param("sanPhamId", String.valueOf(sp.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].anhUrl").value(expectedThumb))
                .andExpect(jsonPath("$[0].giaNhapGoiY").value(180000));

        PhieuNhapHang p = nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(btSeed130.getId()).soLuongNhap(2).giaNhap(new BigDecimal("150000")).build()),
                false
        );
        PhieuNhapHang chiTiet = nhapHangService.layPhieuNhapTheoId(p.getId()).orElseThrow();
        assertEquals(expectedThumb, chiTiet.getDanhSachChiTiet().get(0).getAnhUrl(),
                "Ảnh thumbnail chi tiết phiếu nhập phải lấy từ bảng hinh_anh, không bị null");
    }

    @Test
    @DisplayName("4. Lưu người lập phiếu nhập, chặn biến thể lỗi/trùng, validate SĐT NCC & đổi trạng thái NCC qua POST")
    void kiemTraNguoiLapPhieuTrungBienTheVaDoiTrangThaiPost() throws Exception {
        // Chặn biến thể không tồn tại & trùng biến thể trong cùng phiếu nhập
        assertThrows(IllegalArgumentException.class, () -> nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).build(),
                List.of(ChiTietPhieuNhapHang.builder()
                        .maBienTheId(-999999L).soLuongNhap(1).giaNhap(new BigDecimal("100000")).build()),
                false
        ));
        assertThrows(IllegalArgumentException.class, () -> nhapHangService.taoPhieuNhap(
                PhieuNhapHang.builder().maNhaCungCapId(nccActive.getId()).build(),
                List.of(
                        ChiTietPhieuNhapHang.builder().maBienTheId(btSeed130.getId()).soLuongNhap(2).giaNhap(new BigDecimal("100000")).build(),
                        ChiTietPhieuNhapHang.builder().maBienTheId(btSeed130.getId()).soLuongNhap(3).giaNhap(new BigDecimal("100000")).build()
                ),
                false
        ));

        // Validate SĐT nhà cung cấp thân thiện trước khi chạm Hibernate Bean Validation
        assertThrows(IllegalArgumentException.class, () -> nhapHangService.luuNhaCungCap(NhaCungCap.builder()
                .maNhaCungCap("NCC-SDT-" + suffix)
                .tenNhaCungCap("NCC Sai SDT")
                .soDienThoai("abc123")
                .build()));

        // Lưu phiếu nhập phải ghi nhận maNhanVienId từ nhân viên đăng nhập
        NhanVien nv = nhanVienRepository.findAll().stream()
                .filter(n -> Integer.valueOf(1).equals(n.getTrangThai())
                        && "ADMIN".equalsIgnoreCase(n.getMaVaiTro()))
                .findFirst()
                .orElseGet(() -> nhanVienRepository.findAll().stream()
                        .filter(n -> Integer.valueOf(1).equals(n.getTrangThai()))
                        .findFirst()
                        .orElseThrow());
        XacThucNhanVienResponse auth = XacThucNhanVienResponse.builder()
                .id(nv.getId())
                .hoTen(nv.getHoTen())
                .email(nv.getEmail())
                .build();

        String ghiChuUnique = "Ghi chu nguoi lap " + suffix;
        mockMvc.perform(post("/admin/nhap-hang/luu-phieu")
                        .sessionAttr("nhanVienHienTai", auth)
                        .param("maNhaCungCapId", String.valueOf(nccActive.getId()))
                        .param("ghiChu", ghiChuUnique)
                        .param("bienTheIds", String.valueOf(btSeed130.getId()))
                        .param("soLuongs", "4")
                        .param("giaNhaps", "150000"))
                .andExpect(status().is3xxRedirection());

        PhieuNhapHang saved = phieuNhapHangRepository.findAll().stream()
                .filter(p -> ghiChuUnique.equals(p.getGhiChu()))
                .findFirst()
                .orElseThrow();
        assertEquals(nv.getId(), saved.getMaNhanVienId());
        assertEquals(nv.getHoTen(), nhapHangService.layPhieuNhapTheoId(saved.getId()).orElseThrow().getTenNhanVien());

        // Đổi trạng thái NCC chỉ chấp nhận POST (GET bị 405)
        mockMvc.perform(get("/admin/nhap-hang/nha-cung-cap/doi-trang-thai")
                        .param("id", String.valueOf(nccActive.getId())))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/admin/nhap-hang/nha-cung-cap/doi-trang-thai")
                        .param("id", String.valueOf(nccActive.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/nhap-hang/nha-cung-cap"));
        assertFalse(Boolean.TRUE.equals(nhaCungCapRepository.findById(nccActive.getId()).orElseThrow().getKichHoat()));
    }

    @Test
    @DisplayName("5. Chọn nhanh sản phẩm kiểu POS khi tạo phiếu nhập: lọc danh mục cha/con, màu, size, tồn kho & tìm không dấu")
    void kiemTraChonNhanhSanPhamKieuPosChoPhieuNhap() throws Exception {
        DanhMuc dmCha = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM Cha Nhập " + suffix)
                .duongDanSlug("dm-cha-nhap-" + suffix.toLowerCase())
                .thuTuHienThi(951)
                .kichHoat(true)
                .build());

        DanhMuc dmCon = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM Con Nhập " + suffix)
                .duongDanSlug("dm-con-nhap-" + suffix.toLowerCase())
                .maDanhMucCha(dmCha.getId())
                .thuTuHienThi(952)
                .kichHoat(true)
                .build());

        MauSac mau1 = mauSacRepository.saveAndFlush(MauSac.builder()
                .tenMau("Xanh Test " + suffix)
                .maMau("#1D4ED8")
                .kichHoat(true)
                .build());
        MauSac mau2 = mauSacRepository.saveAndFlush(MauSac.builder()
                .tenMau("Vàng Test " + suffix)
                .maMau("#F59E0B")
                .kichHoat(true)
                .build());

        KichThuoc size1 = kichThuocRepository.saveAndFlush(KichThuoc.builder()
                .maKichThuoc("S-" + suffix)
                .tenKichThuoc("Size S " + suffix)
                .kichHoat(true)
                .build());
        KichThuoc size2 = kichThuocRepository.saveAndFlush(KichThuoc.builder()
                .maKichThuoc("XL-" + suffix)
                .tenKichThuoc("Size XL " + suffix)
                .kichHoat(true)
                .build());

        SanPham spTrongDmCon = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPPOS-" + suffix)
                .tenSanPham("Áo Khoác Gió Thể Thao " + suffix)
                .duongDanSlug("ao-khoac-gio-" + suffix.toLowerCase())
                .maDanhMucId(dmCon.getId())
                .giaCoBan(new BigDecimal("400000"))
                .chatLieu("Poly")
                .formDang("Regular")
                .moTaChiTiet("Mô tả test chọn nhanh phiếu nhập")
                .kichHoat(true)
                .build());

        BienTheSanPham btHetHang = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(spTrongDmCon.getId())
                .maMauSacId(mau1.getId())
                .maKichThuocId(size1.getId())
                .maSku("SKU-HET-" + suffix)
                .maVachBarcode("BC-HET-" + suffix)
                .giaBan(new BigDecimal("400000"))
                .giaGoc(new BigDecimal("220000"))
                .soLuong(0)
                .kichHoat(true)
                .build());

        BienTheSanPham btConHang = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(spTrongDmCon.getId())
                .maMauSacId(mau2.getId())
                .maKichThuocId(size2.getId())
                .maSku("SKU-CON-" + suffix)
                .maVachBarcode("BC-CON-" + suffix)
                .giaBan(new BigDecimal("400000"))
                .giaGoc(new BigDecimal("250000"))
                .soLuong(25)
                .kichHoat(true)
                .build());

        SanPham spNgungBan = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPSTOP-" + suffix)
                .tenSanPham("Sản Phẩm Ngưng Bán " + suffix)
                .duongDanSlug("sp-ngung-" + suffix.toLowerCase())
                .maDanhMucId(dmCon.getId())
                .giaCoBan(new BigDecimal("300000"))
                .chatLieu("Cotton")
                .formDang("Regular")
                .moTaChiTiet("Đã ngừng kinh doanh")
                .kichHoat(false)
                .build());

        bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(spNgungBan.getId())
                .maMauSacId(mau1.getId())
                .maKichThuocId(size1.getId())
                .maSku("SKU-STOP-" + suffix)
                .maVachBarcode("BC-STOP-" + suffix)
                .giaBan(new BigDecimal("300000"))
                .giaGoc(new BigDecimal("180000"))
                .soLuong(5)
                .kichHoat(true)
                .build());

        // 1. Màn hình /admin/nhap-hang/tao-phieu có đủ metadata bộ lọc, popup Mở kho 3 bước Sản phẩm -> Màu -> Size và nút chỉnh giá nhập chung
        mockMvc.perform(get("/admin/nhap-hang/tao-phieu"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("danhSachDanhMucCha", "danhSachDanhMuc", "danhSachMauSac", "danhSachKichThuoc"))
                .andExpect(content().string(containsString("modalKhoSanPhamNhap")))
                .andExpect(content().string(containsString("boxKhoSanPhamNhap")))
                .andExpect(content().string(containsString("listSanPhamChinhNhap")))
                .andExpect(content().string(containsString("gridMauSacCuaSpNhap")))
                .andExpect(content().string(containsString("headerSizeCuaMauNhap")))
                .andExpect(content().string(containsString("listBienTheCuaSpNhap")))
                .andExpect(content().string(containsString("filterDanhMucInlineNhap")))
                .andExpect(content().string(containsString("inputGiaNhapChungSp")))
                .andExpect(content().string(containsString("btnApDungGiaSp")))
                .andExpect(content().string(containsString("inputGiaNhapChungMau")))
                .andExpect(content().string(containsString("btnApDungGiaMau")))
                .andExpect(content().string(containsString("Mở kho chọn sản phẩm")))
                .andExpect(content().string(not(containsString("modalChonSanPhamNhap"))));

        // 2. Lọc theo danh mục CHA -> tự gom biến thể thuộc danh mục CON, loại bỏ SP ngừng bán
        mockMvc.perform(get("/admin/nhap-hang/api/tim-kiem-bien-the")
                        .param("maDanhMucId", String.valueOf(dmCha.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].maSku").value(btHetHang.getMaSku()))
                .andExpect(jsonPath("$[0].giaNhapGoiY").value(220000))
                .andExpect(jsonPath("$[1].maSku").value(btConHang.getMaSku()));

        // 3. Tìm kiếm không dấu tiếng Việt ("ao khoac gio the thao")
        mockMvc.perform(get("/admin/nhap-hang/api/tim-kiem-bien-the")
                        .param("q", "ao khoac gio the thao " + suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 4. Lọc kết hợp Màu sắc + Kích thước + Tình trạng HẾT HÀNG (vẫn chọn được để nhập thêm)
        mockMvc.perform(get("/admin/nhap-hang/api/tim-kiem-bien-the")
                        .param("maDanhMucId", String.valueOf(dmCon.getId()))
                        .param("maMauSacId", String.valueOf(mau1.getId()))
                        .param("maKichThuocId", String.valueOf(size1.getId()))
                        .param("tonKho", "HET_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bienTheId").value(btHetHang.getId()));

        // 5. Lọc tình trạng CÒN HÀNG trong danh mục cha -> chỉ ra btConHang
        mockMvc.perform(get("/admin/nhap-hang/api/tim-kiem-bien-the")
                        .param("maDanhMucId", String.valueOf(dmCha.getId()))
                        .param("tonKho", "CON_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bienTheId").value(btConHang.getId()));

        // 6. API gom nhóm theo Sản phẩm chính -> Biến thể hoạt động đầy đủ cho khung Chọn sản phẩm chung
        mockMvc.perform(get("/admin/nhap-hang/api/san-pham-nhap-hang")
                        .param("maDanhMucId", String.valueOf(dmCha.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].sanPhamId").value(spTrongDmCon.getId()))
                .andExpect(jsonPath("$[0].soBienThe").value(2))
                .andExpect(jsonPath("$[0].soBienTheHetHang").value(1))
                .andExpect(jsonPath("$[0].tongTonKho").value(25))
                .andExpect(jsonPath("$[0].bienThes.length()").value(2))
                .andExpect(jsonPath("$[0].bienThes[0].maSku").value(btHetHang.getMaSku()))
                .andExpect(jsonPath("$[0].bienThes[1].maSku").value(btConHang.getMaSku()));

        mockMvc.perform(get("/admin/nhap-hang/api/san-pham-nhap-hang")
                        .param("q", "ao khoac gio the thao " + suffix)
                        .param("tonKho", "HET_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bienThes.length()").value(1))
                .andExpect(jsonPath("$[0].bienThes[0].bienTheId").value(btHetHang.getId()));

        mockMvc.perform(get("/admin/nhap-hang/api/san-pham-nhap-hang")
                        .param("maDanhMucId", String.valueOf(dmCha.getId()))
                        .param("tonKho", "CON_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bienThes.length()").value(1))
                .andExpect(jsonPath("$[0].bienThes[0].bienTheId").value(btConHang.getId()));
    }
}
