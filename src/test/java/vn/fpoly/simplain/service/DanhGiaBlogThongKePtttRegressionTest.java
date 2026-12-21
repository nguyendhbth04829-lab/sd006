package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
@DisplayName("Kiểm thử hồi quy Nhóm 8: Đánh giá, Blog, Khách hàng, Thống kê & PTTT")
class DanhGiaBlogThongKePtttRegressionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DanhGiaSanPhamService danhGiaSanPhamService;
    @Autowired private BaiVietBlogService baiVietBlogService;
    @Autowired private ThongKeDoanhThuService thongKeDoanhThuService;
    @Autowired private DashboardService dashboardService;
    @Autowired private PhuongThucThanhToanService phuongThucThanhToanService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private DonHangRepository donHangRepository;
    @Autowired private ChiTietDonHangRepository chiTietDonHangRepository;
    @Autowired private TrangThaiDonHangRepository trangThaiDonHangRepository;
    @Autowired private PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    @Autowired private KhachHangRepository khachHangRepository;
    @Autowired private NhanVienRepository nhanVienRepository;
    @Autowired private SanPhamRepository sanPhamRepository;
    @Autowired private BienTheSanPhamRepository bienTheRepository;
    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private MauSacRepository mauSacRepository;
    @Autowired private KichThuocRepository kichThuocRepository;

    private String suffix;
    private TrangThaiDonHang ttHoanThanh;
    private TrangThaiDonHang ttChoXacNhan;
    private KhachHang khTest;
    private SanPham sp;
    private BienTheSanPham bt1;
    private BienTheSanPham bt2;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());
        ttChoXacNhan = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());

        DanhMuc dm = danhMucRepository.saveAndFlush(DanhMuc.builder()
                .tenDanhMuc("DM G8 " + suffix).duongDanSlug("dm-g8-" + suffix.toLowerCase())
                .thuTuHienThi(970).kichHoat(true).build());
        MauSac mau = mauSacRepository.findAll().get(0);
        List<KichThuoc> dsSize = kichThuocRepository.findAll();

        sp = sanPhamRepository.saveAndFlush(SanPham.builder()
                .maSanPham("SPG8-" + suffix).tenSanPham("San Pham G8 " + suffix)
                .duongDanSlug("sp-g8-" + suffix.toLowerCase()).maDanhMucId(dm.getId())
                .giaCoBan(new BigDecimal("250000")).chatLieu("Cotton").formDang("Regular Fit")
                .moTaChiTiet("Mo ta san pham kiem thu nhom 8").kichHoat(true).build());

        bt1 = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(dsSize.get(0).getId())
                .maSku("SPCTG8A-" + suffix).maVachBarcode("BCG8A-" + suffix)
                .giaBan(new BigDecimal("250000")).giaGoc(new BigDecimal("300000")).soLuong(10).kichHoat(true).build());

        bt2 = bienTheRepository.saveAndFlush(BienTheSanPham.builder()
                .maSanPhamId(sp.getId()).maMauSacId(mau.getId()).maKichThuocId(dsSize.get(1).getId())
                .maSku("SPCTG8B-" + suffix).maVachBarcode("BCG8B-" + suffix)
                .giaBan(new BigDecimal("250000")).giaGoc(new BigDecimal("300000")).soLuong(10).kichHoat(true).build());

        khTest = khachHangRepository.saveAndFlush(KhachHang.builder()
                .maKhachHang("KHG8-" + suffix).hoTen("Khach G8 " + suffix)
                .email("khg8." + suffix.toLowerCase() + "@test.com")
                .soDienThoai("0977" + String.format("%06d", Math.abs(suffix.hashCode()) % 1000000))
                .matKhauHash(passwordEncoder.encode("123456"))
                .trangThai(1).build());
    }

    @Test
    @DisplayName("1. Đánh giá: route /admin/don-hang/chi-tiet/{id} không 404, chặn upload HTML/SVG XSS & chặn đánh giá 2 biến thể cùng 1 SP")
    void kiemTraDanhGiaLinkUploadVaChongTrung() throws Exception {
        // Chặn upload HTML / SVG XSS
        MockMultipartFile htmlFile = new MockMultipartFile("anh", "xss.html", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> danhGiaSanPhamService.luuAnhDanhGia(htmlFile));

        MockMultipartFile svgFile = new MockMultipartFile("anh", "xss.svg", "image/svg+xml", "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> danhGiaSanPhamService.luuAnhDanhGia(svgFile));

        // Tạo đơn HOAN_THANH mua 2 biến thể khác nhau của cùng 1 sản phẩm
        DonHang dh = donHangRepository.saveAndFlush(DonHang.builder()
                .maDonHang("DH-G8-DG-" + suffix)
                .khachHang(khTest)
                .trangThaiDonHang(ttHoanThanh)
                .tenNguoiNhan(khTest.getHoTen()).soDienThoaiNhan(khTest.getSoDienThoai())
                .diaChiGiaoHang("Ha Noi")
                .tongTienHang(new BigDecimal("500000")).tongThanhToan(new BigDecimal("500000"))
                .ngayTao(LocalDateTime.now())
                .build());

        // Route /admin/don-hang/chi-tiet/{id} phải redirect an toàn thay vì 404
        mockMvc.perform(get("/admin/don-hang/chi-tiet/" + dh.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/don-hang/hien-thi?tuKhoa=" + dh.getMaDonHang()));

        ChiTietDonHang ct1 = chiTietDonHangRepository.saveAndFlush(ChiTietDonHang.builder()
                .maDonHangId(dh.getId()).maBienTheId(bt1.getId()).tenSanPham(sp.getTenSanPham()).maSku(bt1.getMaSku())
                .soLuong(1).donGia(new BigDecimal("250000")).thanhTien(new BigDecimal("250000")).build());
        ChiTietDonHang ct2 = chiTietDonHangRepository.saveAndFlush(ChiTietDonHang.builder()
                .maDonHangId(dh.getId()).maBienTheId(bt2.getId()).tenSanPham(sp.getTenSanPham()).maSku(bt2.getMaSku())
                .soLuong(1).donGia(new BigDecimal("250000")).thanhTien(new BigDecimal("250000")).build());

        // Đánh giá biến thể 1 thành công
        DanhGiaRequest req1 = new DanhGiaRequest();
        req1.setMaSanPhamId(sp.getId());
        req1.setMaChiTietDonHangId(ct1.getId());
        req1.setSoSao(5);
        req1.setNoiDung("San pham rat dep va mat me");
        assertNotNull(danhGiaSanPhamService.themDanhGia(khTest.getId(), req1, null));

        // Đánh giá biến thể 2 của CÙNG sản phẩm -> phải bị chặn
        DanhGiaRequest req2 = new DanhGiaRequest();
        req2.setMaSanPhamId(sp.getId());
        req2.setMaChiTietDonHangId(ct2.getId());
        req2.setSoSao(4);
        req2.setNoiDung("Co tinh danh gia them lan 2");
        assertThrows(IllegalArgumentException.class, () -> danhGiaSanPhamService.themDanhGia(khTest.getId(), req2, null));
    }

    @Test
    @DisplayName("2. Blog: ẩn bài hẹn lịch tương lai ngoài Storefront, hiển thị đúng tên tác giả & lọc sạch XSS")
    void kiemTraBlogLichXuatBanTacGiaVaXss() throws Exception {
        NhanVien tacGia = nhanVienRepository.findAll().stream().findFirst().orElseThrow();

        // Bài viết hẹn lịch tuần sau
        String slugTuongLai = "blog-future-" + suffix.toLowerCase();
        baiVietBlogService.taoMoi(TaoBaiVietBlogRequest.builder()
                .chuyenMuc("Thoi trang")
                .tieuDe("Bai Viet Hen Lich " + suffix)
                .duongDanSlug(slugTuongLai)
                .moTaNgan("Mo ta hen lich")
                .noiDungHtml("<p>Noi dung tuong lai</p>")
                .ngayXuatBan(LocalDateTime.now().plusDays(7))
                .build(), null, tacGia.getId());

        Page<BaiVietBlog> congKhai = baiVietBlogService.layDanhSachBaiVietCongKhai(suffix, null, PageRequest.of(0, 10));
        assertTrue(congKhai.getContent().stream().noneMatch(b -> slugTuongLai.equals(b.getDuongDanSlug())),
                "Bài viết hẹn lịch tương lai KHÔNG được hiện ngoài danh sách /blog");

        mockMvc.perform(get("/blog/" + slugTuongLai))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/blog"));

        // Bài viết đã xuất bản kèm mã XSS
        String slugXss = "blog-xss-" + suffix.toLowerCase();
        baiVietBlogService.taoMoi(TaoBaiVietBlogRequest.builder()
                .chuyenMuc("Thoi trang")
                .tieuDe("Bai Viet Da Xuat Ban " + suffix)
                .duongDanSlug(slugXss)
                .moTaNgan("Mo ta ngan")
                .noiDungHtml("<p onclick=\"alert(1)\">Noi dung an toan</p><script>alert('xss')</script><a href=\"javascript:alert(2)\">Link</a>")
                .ngayXuatBan(LocalDateTime.now().minusMinutes(5))
                .build(), null, tacGia.getId());

        mockMvc.perform(get("/blog/" + slugXss))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(tacGia.getHoTen())))
                .andExpect(content().string(containsString("Noi dung an toan")))
                .andExpect(content().string(not(containsString("alert('xss')"))))
                .andExpect(content().string(not(containsString("onclick=\"alert(1)\""))))
                .andExpect(content().string(not(containsString("javascript:alert(2)"))));
    }

    @Test
    @DisplayName("3. Thêm nhanh khách hàng Online trong Admin tạo matKhauHash hợp lệ (không biến thành Khách tại quầy)")
    void kiemTraThemNhanhKhachHangOnline() throws Exception {
        String sdtMoi = "0933" + String.format("%06d", Math.abs(("KH" + suffix).hashCode()) % 1000000);
        String emailMoi = "online." + suffix.toLowerCase() + "@test.com";

        mockMvc.perform(post("/admin/khach-hang/them-nhanh")
                        .param("hoTen", "Khach Online G8 " + suffix)
                        .param("soDienThoai", sdtMoi)
                        .param("email", emailMoi)
                        .param("laTaiQuay", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("Mật khẩu đăng nhập tạm thời")));

        KhachHang saved = khachHangRepository.findByEmail(emailMoi).orElseThrow();
        assertNotNull(saved.getMatKhauHash(), "Khách hàng Online phải được khởi tạo matKhauHash");
        assertFalse(saved.isTaiQuay(), "Khách hàng Online không được bị biến thành Khách tại quầy");
    }

    @Test
    @DisplayName("4. Báo cáo Doanh thu lọc theo kênh POS đồng bộ PTTT/Top SP (<=100%) & Dashboard AOV chỉ chia đơn tính doanh thu")
    void kiemTraThongKeTheoKenhVaDashboardAov() {
        PhuongThucThanhToan ptttCod = phuongThucThanhToanRepository.findAll().get(0);
        LocalDate homNay = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        // Đơn POS hoàn thành: 200k
        DonHang dhPos = donHangRepository.saveAndFlush(DonHang.builder()
                .maDonHang("DH-G8-POS-" + suffix).khachHang(khTest).trangThaiDonHang(ttHoanThanh)
                .phuongThucThanhToan(ptttCod).loaiDonHang("TAI_QUAY")
                .tenNguoiNhan("A").soDienThoaiNhan("0901234567").diaChiGiaoHang("Tai quay")
                .tongTienHang(new BigDecimal("200000")).tongThanhToan(new BigDecimal("200000"))
                .ngayTao(now).build());
        chiTietDonHangRepository.saveAndFlush(ChiTietDonHang.builder()
                .maDonHangId(dhPos.getId()).maBienTheId(bt1.getId()).tenSanPham("SP POS Only " + suffix).maSku(bt1.getMaSku())
                .soLuong(1).donGia(new BigDecimal("200000")).thanhTien(new BigDecimal("200000")).build());

        // Đơn ONLINE hoàn thành: 800k
        DonHang dhOnline = donHangRepository.saveAndFlush(DonHang.builder()
                .maDonHang("DH-G8-ONL-" + suffix).khachHang(khTest).trangThaiDonHang(ttHoanThanh)
                .phuongThucThanhToan(ptttCod).loaiDonHang("ONLINE")
                .tenNguoiNhan("B").soDienThoaiNhan("0901234568").diaChiGiaoHang("Ha Noi")
                .tongTienHang(new BigDecimal("800000")).tongThanhToan(new BigDecimal("800000"))
                .ngayTao(now).build());
        chiTietDonHangRepository.saveAndFlush(ChiTietDonHang.builder()
                .maDonHangId(dhOnline.getId()).maBienTheId(bt2.getId()).tenSanPham("SP Online Only " + suffix).maSku(bt2.getMaSku())
                .soLuong(2).donGia(new BigDecimal("400000")).thanhTien(new BigDecimal("800000")).build());

        // Đơn đang chờ xác nhận (không tính doanh thu)
        donHangRepository.saveAndFlush(DonHang.builder()
                .maDonHang("DH-G8-CHO-" + suffix).khachHang(khTest).trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(ptttCod).loaiDonHang("ONLINE")
                .tenNguoiNhan("C").soDienThoaiNhan("0901234569").diaChiGiaoHang("Ha Noi")
                .tongTienHang(new BigDecimal("500000")).tongThanhToan(new BigDecimal("500000"))
                .ngayTao(now).build());

        BaoCaoDoanhThuResponse bcPos = thongKeDoanhThuService.taoBaoCaoDoanhThu("HOM_NAY", null, null, "POS");
        assertTrue(bcPos.getTopSanPham().stream().noneMatch(t -> ("SP Online Only " + suffix).equals(t.getTenSanPham())),
                "Top sản phẩm khi lọc kênh POS không được lẫn sản phẩm chỉ bán ở kênh ONLINE");
        for (TopSanPhamDoanhThuDto top : bcPos.getTopSanPham()) {
            assertTrue(top.getTyLeDongGop() <= 100.0, "Tỷ trọng sản phẩm không được vượt quá 100%: " + top.getTyLeDongGop());
        }

        // Dashboard AOV hôm nay phải đúng = doanhThuTrongNgay / soDonTinhDoanhThuHomNay (không chia cho đơn CHO_XAC_NHAN)
        ThongKeDashboardResponse dash = dashboardService.layThongKeDashboard(homNay, 7);
        long soDonTinhDt = donHangRepository.demDonTinhDoanhThuTrongKhoang(homNay.atStartOfDay(), homNay.atTime(23, 59, 59, 999_999_999));
        BigDecimal expectedAov = dash.getDoanhThuTrongNgay().divide(BigDecimal.valueOf(soDonTinhDt), 0, java.math.RoundingMode.HALF_UP);
        assertEquals(0, expectedAov.compareTo(dash.getGiaTriDonTrungBinhHomNay()),
                "AOV trên Dashboard phải chia cho đúng số đơn tính doanh thu");
    }

    @Test
    @DisplayName("5. PTTT: API chi tiết trả về qrCodeUrl, sửa không làm mất ảnh QR & chặn xóa khi đã có đơn hàng COD tham chiếu")
    void kiemTraPtttGiuQrVaChanXoaKhiCoDonHang() throws Exception {
        PhuongThucThanhToanRequest createReq = PhuongThucThanhToanRequest.builder()
                .maPhuongThuc("VQR_G8_" + suffix)
                .tenPhuongThuc("VietQR Test G8 " + suffix)
                .loaiCong("VIETQR")
                .laTrucTuyen(true)
                .kichHoat(true)
                .maNganHang("MB")
                .tenNganHang("MB Bank")
                .soTaiKhoan("0123456789")
                .tenChuTaiKhoan("SIMPLAIN TEST")
                .qrCodeUrl("/uploads/qr_g8_" + suffix + ".png")
                .build();
        PhuongThucThanhToan saved = phuongThucThanhToanService.them(createReq);

        // API chi tiết phải trả về qrCodeUrl
        mockMvc.perform(get("/admin/phuong-thuc-thanh-toan/api/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qrCodeUrl").value("/uploads/qr_g8_" + suffix + ".png"));

        // Sửa tên/mô tả mà không gửi lại qrCodeUrl -> phải giữ nguyên ảnh QR cũ
        mockMvc.perform(post("/admin/phuong-thuc-thanh-toan/sua/" + saved.getId())
                        .param("tenPhuongThuc", "VietQR Da Sua Ten " + suffix)
                        .param("moTa", "Mo ta moi")
                        .param("laTrucTuyen", "true")
                        .param("kichHoat", "true")
                        .param("maNganHang", "MB")
                        .param("tenNganHang", "MB Bank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "SIMPLAIN TEST"))
                .andExpect(status().is3xxRedirection());

        PhuongThucThanhToanRequest afterEdit = phuongThucThanhToanService.layDtoTheoId(saved.getId());
        assertEquals("/uploads/qr_g8_" + suffix + ".png", afterEdit.getQrCodeUrl(),
                "Sửa PTTT mà không tải QR mới phải giữ nguyên ảnh QR cũ");

        // Tạo 1 đơn hàng tham chiếu tới PTTT này (không tạo giao_dich_thanh_toan) -> xóa phải báo lỗi nghiệp vụ IllegalStateException thay vì crash FK
        donHangRepository.saveAndFlush(DonHang.builder()
                .maDonHang("DH-G8-PTTT-" + suffix).khachHang(khTest).trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(saved).loaiDonHang("ONLINE")
                .tenNguoiNhan("D").soDienThoaiNhan("0901234570").diaChiGiaoHang("Ha Noi")
                .tongTienHang(new BigDecimal("100000")).tongThanhToan(new BigDecimal("100000"))
                .ngayTao(LocalDateTime.now()).build());

        assertThrows(IllegalStateException.class, () -> phuongThucThanhToanService.xoa(saved.getId()));
    }
}
