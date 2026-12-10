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
}
