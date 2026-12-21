package vn.fpoly.simplain.controller;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.ChiTietDoiTraItemRequest;
import vn.fpoly.simplain.dto.TaoYeuCauDoiTraRequest;
import vn.fpoly.simplain.dto.XetDuyetRmaRequest;
import vn.fpoly.simplain.service.DoiTraService;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.service.LoyaltyHoiVienService;
import vn.fpoly.simplain.service.QuanLyVanDonService;
import vn.fpoly.simplain.util.JwtUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tự động Web MVC cho chức năng Khách hàng theo dõi Lịch sử đơn hàng cá nhân (US23).
 * - Tiêu chí 1: Liệt kê danh sách đơn hàng cá nhân, lọc tab trạng thái, tìm kiếm.
 * - Tiêu chí 2: Xem chi tiết trạng thái đơn hàng, mã vận đơn, hành trình vận chuyển.
 * - Form Validation & Bảo mật: Chống IDOR, kiểm tra tính hợp lệ của form hủy đơn và hoàn kho.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Web MVC Theo dõi Lịch sử đơn hàng cá nhân (US23)")
class DonHangKhachHangControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private PhuongThucThanhToanRepository phuongThucThanhToanRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;

    @Autowired
    private HoSoHoiVienRepository hoSoHoiVienRepository;

    @Autowired
    private LoyaltyHoiVienService loyaltyHoiVienService;

    @Autowired
    private QuanLyVanDonService quanLyVanDonService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    private KhachHang khachHangA;
    private KhachHang khachHangB;
    private Cookie cookieKhachA;
    private Cookie cookieKhachB;
    private TrangThaiDonHang ttChoXacNhan;
    private TrangThaiDonHang ttDangGiao;
    private TrangThaiDonHang ttHoanThanh;
    private TrangThaiDonHang ttDaHuy;
    private PhuongThucThanhToan ptttTest;
    private BienTheSanPham bienTheTest;

    @BeforeEach
    void setUp() {
        long timestamp = System.currentTimeMillis();

        // 1. Khởi tạo trạng thái đơn hàng
        ttChoXacNhan = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("CHO_XAC_NHAN").tenTrangThai("Chờ xác nhận").maMauHex("#F59E0B").build()));

        ttDangGiao = trangThaiDonHangRepository.findByMaTrangThai("DANG_GIAO")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("DANG_GIAO").tenTrangThai("Đang giao hàng").maMauHex("#8B5CF6").build()));

        ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("HOAN_THANH").tenTrangThai("Hoàn thành").maMauHex("#10B981").build()));

        ttDaHuy = trangThaiDonHangRepository.findByMaTrangThai("DA_HUY")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("DA_HUY").tenTrangThai("Đã hủy").maMauHex("#EF4444").build()));

        // 2. Phương thức thanh toán
        ptttTest = phuongThucThanhToanRepository.findAll().stream().findFirst()
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("COD").tenPhuongThuc("Thanh toán khi nhận hàng").kichHoat(true).laTrucTuyen(false).build()));

        // 3. Biến thể sản phẩm test
        bienTheTest = bienTheSanPhamRepository.findAll().stream().findFirst()
                .orElseGet(() -> bienTheSanPhamRepository.save(BienTheSanPham.builder()
                        .maSanPhamId(1L).maMauSacId(1L).maKichThuocId(1L)
                        .maSku("SPCT-US23-" + timestamp)
                        .giaBan(new BigDecimal("300000"))
                        .giaGoc(new BigDecimal("350000"))
                        .soLuong(100)
                        .build()));

        // 4. Khách hàng A (chính) và Khách hàng B (để test IDOR)
        String sdtA = String.format("0981%06d", (timestamp % 1000000));
        khachHangA = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KHA" + timestamp)
                .hoTen("Nguyễn Khách Hàng A")
                .soDienThoai(sdtA)
                .email(sdtA + "@gmail.com")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
        cookieKhachA = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHangA));

        String sdtB = String.format("0982%06d", (timestamp % 1000000));
        khachHangB = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KHB" + timestamp)
                .hoTen("Trần Khách Hàng B")
                .soDienThoai(sdtB)
                .email(sdtB + "@gmail.com")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
        cookieKhachB = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHangB));
    }

    private DonHang taoDonHangTest(KhachHang kh, TrangThaiDonHang tt, String maVanDon, BigDecimal coolcash) {
        String maDh = "DH" + System.currentTimeMillis() + (int) (Math.random() * 900 + 100);
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDh)
                .khachHang(kh)
                .trangThaiDonHang(tt)
                .phuongThucThanhToan(ptttTest)
                .maVanDon(maVanDon)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("300000"))
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(coolcash != null ? coolcash : BigDecimal.ZERO)
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000").subtract(coolcash != null ? coolcash : BigDecimal.ZERO))
                .tenNguoiNhan(kh.getHoTen())
                .soDienThoaiNhan(kh.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .ghiChu("Giao giờ hành chính")
                .ngayTao(LocalDateTime.now())
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Áo Thun Nam Cao Cấp US23")
                .maSku(bienTheTest.getMaSku())
                .donGia(new BigDecimal("300000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("300000"))
                .build());

        return dh;
    }

    @Test
    @DisplayName("TC1: Chưa đăng nhập truy cập /khach-hang/don-hang chuyển hướng về trang đăng nhập")
    void testKhongDangNhap_ChuyenHuongDangNhap() throws Exception {
        mockMvc.perform(get("/khach-hang/don-hang"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/dang-nhap?redirect=/khach-hang/don-hang"));
    }

    @Test
    @DisplayName("TC2: Khách hàng đăng nhập xem danh sách đơn hàng cá nhân thành công")
    void testXemDanhSachDonHang_DangNhapThanhCong() throws Exception {
        taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);
        taoDonHangTest(khachHangA, ttDangGiao, "SMPL-VD-TEST123", BigDecimal.ZERO);

        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/danh-sach"))
                .andExpect(model().attributeExists("danhSachDonHang"))
                .andExpect(model().attributeExists("demTrangThai"))
                .andExpect(model().attributeExists("thongTin"));
    }

    @Test
    @DisplayName("TC3: Lọc đơn hàng theo Tab trạng thái (Chờ xác nhận, Đang giao, Hoàn thành)")
    void testLocDonHang_TheoTrangThai() throws Exception {
        taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);
        taoDonHangTest(khachHangA, ttDangGiao, "SMPL-VD-TEST456", BigDecimal.ZERO);

        mockMvc.perform(get("/khach-hang/don-hang")
                        .cookie(cookieKhachA)
                        .param("trangThai", "CHO_XAC_NHAN"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/danh-sach"))
                .andExpect(model().attribute("trangThaiHienTai", is("CHO_XAC_NHAN")));
    }

    @Test
    @DisplayName("TC4: Tìm kiếm đơn hàng theo Mã đơn hoặc từ khóa")
    void testTimKiemDonHang_TheoTuKhoa() throws Exception {
        DonHang dh = taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);

        mockMvc.perform(get("/khach-hang/don-hang")
                        .cookie(cookieKhachA)
                        .param("q", dh.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/danh-sach"))
                .andExpect(model().attribute("tuKhoaHienTai", is(dh.getMaDonHang())));
    }

    @Test
    @DisplayName("TC5: Xem chi tiết trạng thái đơn hàng & mã vận đơn (US23 - Tiêu chí 2)")
    void testXemChiTietDonHang_CoMaVanDonVaHanhTrinh() throws Exception {
        String maVanDon = "SMPL-VD-TRACKING-999";
        DonHang dh = taoDonHangTest(khachHangA, ttDangGiao, maVanDon, BigDecimal.ZERO);

        // Ghi log lịch sử trạng thái
        lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                .donHang(dh)
                .trangThaiMoi(ttDangGiao)
                .ghiChu("Đã giao cho đơn vị vận chuyển GHTK")
                .ngayChuyen(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/khach-hang/don-hang/" + dh.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/chi-tiet"))
                .andExpect(model().attributeExists("donHangDto"))
                .andExpect(model().attribute("donHangDto", hasProperty("tenDonViVanChuyen", notNullValue())));
    }

    @Test
    @DisplayName("TC6: Bảo mật IDOR - Khách hàng B không thể xem đơn hàng của Khách hàng A")
    void testBaoMatIDOR_KhachBKhongXemDuocDonKhachA() throws Exception {
        DonHang dhCuaA = taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);

        // Khách B cố tình truy cập vào mã đơn của Khách A
        mockMvc.perform(get("/khach-hang/don-hang/" + dhCuaA.getMaDonHang()).cookie(cookieKhachB))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang"))
                .andExpect(flash().attributeExists("loiTruyCap"));
    }

    @Test
    @DisplayName("TC7: Form Validate hủy đơn hàng - Bắt buộc chọn lý do hủy")
    void testValidateFormHuyDon_LoiKhiChuaChonLyDo() throws Exception {
        DonHang dh = taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);

        // Gửi form rỗng không có lyDoHuy
        mockMvc.perform(post("/khach-hang/don-hang/" + dh.getMaDonHang() + "/huy")
                        .cookie(cookieKhachA)
                        .param("lyDoHuy", "")
                        .param("ghiChuChiTiet", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/chi-tiet"))
                .andExpect(model().attributeExists("loiFormHuy"));
    }

    @Test
    @DisplayName("TC8: Khách hàng hủy đơn hàng hợp lệ khi ở trạng thái Chờ xác nhận - Hoàn tồn kho và điểm Coolcash")
    void testKhachHangHuyDon_ThanhCongVaHoanTonKhoCoolcash() throws Exception {
        // Nạp sẵn 50.000 điểm cho khách A
        HoSoHoiVien hs = loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khachHangA.getId());
        hs.setSoDuCoolcash(new BigDecimal("50000"));
        hoSoHoiVienRepository.save(hs);

        // Đơn hàng đã xác nhận (đã trừ kho), có dùng 20.000 điểm Coolcash
        TrangThaiDonHang ttDangXuLy = trangThaiDonHangRepository.findByMaTrangThai("DANG_XU_LY").orElseThrow();
        DonHang dh = taoDonHangTest(khachHangA, ttDangXuLy, null, new BigDecimal("20000"));

        int tonKhoTruoc = bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow().getSoLuong();

        // Gửi form hủy đơn hợp lệ
        mockMvc.perform(post("/khach-hang/don-hang/" + dh.getMaDonHang() + "/huy")
                        .cookie(cookieKhachA)
                        .param("lyDoHuy", "Tôi muốn thay đổi địa chỉ nhận hàng")
                        .param("ghiChuChiTiet", "Đổi sang địa chỉ văn phòng"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + dh.getMaDonHang()))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        // Làm sạch L1 Cache của EntityManager để đọc dữ liệu mới nhất từ DB
        entityManager.clear();

        // Kiểm tra trạng thái đơn đã đổi sang DA_HUY
        DonHang dhSau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("DA_HUY", dhSau.getTrangThaiDonHang().getMaTrangThai());

        // Kiểm tra tồn kho đã được hoàn lại 1 cái
        int tonKhoSau = bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow().getSoLuong();
        assertEquals(tonKhoTruoc + 1, tonKhoSau);

        // Kiểm tra điểm Coolcash đã được hoàn trả lại ví hội viên
        HoSoHoiVien hsSau = hoSoHoiVienRepository.findByMaKhachHangId(khachHangA.getId()).orElseThrow();
        assertTrue(hsSau.getSoDuCoolcash().compareTo(new BigDecimal("50000")) >= 0);
    }

    @Test
    @DisplayName("TC9: Không thể hủy đơn hàng khi đơn đã ở trạng thái Đang giao hàng")
    void testKhongTheHuyDon_KhiDangGiaoHang() throws Exception {
        DonHang dh = taoDonHangTest(khachHangA, ttDangGiao, "SMPL-VD-FAIL-CANCEL", BigDecimal.ZERO);

        mockMvc.perform(post("/khach-hang/don-hang/" + dh.getMaDonHang() + "/huy")
                        .cookie(cookieKhachA)
                        .param("lyDoHuy", "Tôi không có nhu cầu mua nữa")
                        .param("ghiChuChiTiet", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + dh.getMaDonHang()))
                .andExpect(flash().attributeExists("loiHuyDon"));

        // Đơn hàng vẫn giữ nguyên trạng thái DANG_GIAO
        DonHang dhSau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("DANG_GIAO", dhSau.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("TC10: Đơn hàng có nhiều sản phẩm - Danh sách hiển thị sản phẩm chính & số lượng rõ ràng, Chi tiết hiển thị toàn bộ sản phẩm")
    void testDonHangNhieuSanPham_DanhSachHienThiSanPhamChinhVaSoLuong() throws Exception {
        String maDh = "DH" + System.currentTimeMillis() + (int) (Math.random() * 900 + 100);
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDh)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(ptttTest)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("850000"))
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("850000"))
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .ghiChu("Đơn gồm nhiều sản phẩm")
                .ngayTao(LocalDateTime.now())
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Áo Thun Polo Simplain")
                .maSku("POLO-001")
                .donGia(new BigDecimal("300000"))
                .soLuong(2)
                .thanhTien(new BigDecimal("600000"))
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Quần Short Kaki Nam")
                .maSku("SHORT-002")
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .build());

        // 1. Kiểm tra màn hình danh sách đơn hàng:
        // Đơn hàng hiển thị sản phẩm chính, số lượng món và thông báo gồm 2 loại sản phẩm
        mockMvc.perform(get("/khach-hang/don-hang")
                        .cookie(cookieKhachA)
                        .param("q", maDh))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/danh-sach"))
                .andExpect(content().string(containsString("Áo Thun Polo Simplain")))
                .andExpect(content().string(containsString("Đơn hàng gồm")))
                // Danh sách đơn hiện ĐỦ mọi dòng sản phẩm (không còn chỉ hiện dòng đầu + "Xem thêm")
                .andExpect(content().string(containsString("Quần Short Kaki Nam")))
                .andExpect(content().string(containsString("3 món")));

        // 2. Kiểm tra màn hình chi tiết đơn hàng:
        // Phải hiển thị đầy đủ cả 2 sản phẩm và chi tiết số lượng
        mockMvc.perform(get("/khach-hang/don-hang/" + maDh).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/chi-tiet"))
                .andExpect(content().string(containsString("Mặt hàng đã đặt")))
                .andExpect(content().string(containsString("Áo Thun Polo Simplain")))
                .andExpect(content().string(containsString("Quần Short Kaki Nam")))
                .andExpect(content().string(containsString("2 loại sản phẩm")))
                .andExpect(content().string(containsString("Tổng 3 món")));
    }

    @Test
    @DisplayName("Kiểm tra đơn hàng Thất lạc một phần: hiển thị đúng tiến trình stepper, phân loại món mất/giữ nguyên và form hoàn tiền")
    void testXemChiTietDonHangThatLacMotPhanVaFormHoanTien() throws Exception {
        long ts = System.currentTimeMillis();
        String maDh = "DH_TEST_LOST_" + ts;

        TrangThaiDonHang ttThatLacMotPhan = trangThaiDonHangRepository.findByMaTrangThai("THAT_LAC_MOT_PHAN")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("THAT_LAC_MOT_PHAN").tenTrangThai("Thất lạc một phần hàng").maMauHex("#EA580C").build()));

        PhuongThucThanhToan ptOnline = phuongThucThanhToanRepository.findByMaPhuongThuc("ZALOPAY")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("ZALOPAY").tenPhuongThuc("Ví điện tử ZaloPay").kichHoat(true).laTrucTuyen(true).build()));

        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDh)
                .khachHang(khachHangA)
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .tenNguoiNhan(khachHangA.getHoTen())
                .diaChiGiaoHang("123 Phố Huế, Hai Bà Trưng, Hà Nội")
                .trangThaiDonHang(ttThatLacMotPhan)
                .phuongThucThanhToan(ptOnline)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .tongTienHang(new BigDecimal("550000"))
                .tongThanhToan(new BigDecimal("550000"))
                .ngayTao(LocalDateTime.now())
                .loaiDonHang("ONLINE")
                .trangThaiHoanTien("CHO_HOAN_TIEN")
                .ghiChuHoanTien("Thất lạc 1/2 món. Số tiền hoàn trả cho sản phẩm bị mất: 300000 đ.")
                .build());

        // Món 1: Bị mất hàng
        ChiTietDonHang itemMat = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Áo Sơ Mi Oxford Nam")
                .maSku("SOMI-LOST-01")
                .donGia(new BigDecimal("300000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("300000"))
                .trangThaiItem("MAT_HANG")
                .ghiChuItem("Bị mất trên đường giao")
                .build());

        // Món 2: Giữ nguyên
        ChiTietDonHang itemGiu = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Quần Jean Nam Regular Fit")
                .maSku("JEAN-KEEP-02")
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .trangThaiItem("BINH_THUONG")
                .build());

        // 1. Kiểm tra màn hình chi tiết: Không bị quay về Đặt hàng (stepperIndex = 3), có banner sự cố, form hoàn tiền mở sẵn
        mockMvc.perform(get("/khach-hang/don-hang/" + maDh).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/chi-tiet"))
                .andExpect(model().attribute("donHangDto", hasProperty("stepperIndex", is(3))))
                .andExpect(content().string(containsString("Đơn hàng bị thất lạc một phần sản phẩm")))
                .andExpect(content().string(containsString("Thất lạc khi giao (đang hoàn tiền)")))
                .andExpect(content().string(containsString("Giữ nguyên (đang giao)")))
                .andExpect(content().string(containsString("Thất lạc 1/2 món")));

        // 2. Khách hàng gửi thông tin tài khoản ngân hàng để nhận hoàn tiền
        mockMvc.perform(post("/khach-hang/don-hang/" + maDh + "/gui-thong-tin-hoan-tien")
                        .cookie(cookieKhachA)
                        .param("nganHang", "Vietcombank (VCB)")
                        .param("soTaiKhoan", "0123456789")
                        .param("chuTaiKhoan", "NGUYEN VAN A")
                        .param("ghiChu", "Hoàn sớm giúp em ạ"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + maDh));

        // 3. Kiểm tra thông tin đã lưu vào DB
        DonHang updatedDh = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("Vietcombank (VCB)", updatedDh.getNganHangHoanTien());
        assertEquals("0123456789", updatedDh.getSoTaiKhoanHoanTien());
        assertEquals("NGUYEN VAN A", updatedDh.getChuTaiKhoanHoanTien());

        // 4. Màn hình chi tiết sau khi đã gửi thông tin: Hiển thị banner đã tiếp nhận thông tin và số tài khoản
        mockMvc.perform(get("/khach-hang/don-hang/" + maDh).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đã nhận thông tin, đang chờ hoàn tiền")))
                .andExpect(content().string(containsString("0123456789")))
                .andExpect(content().string(containsString("Vietcombank (VCB)")));
    }

    @Test
    @DisplayName("Kiểm tra Combo đóng gói chung: khi chọn 1 món combo bị mất, tự động cascade mất TOÀN BỘ combo, không cộng kho và hoàn tiền đúng gói")
    void testComboDongGoiChungMatHangToanBoCombo() throws Exception {
        long ts = System.currentTimeMillis();
        String maDh = "DH_COMBO_LOST_" + ts;

        TrangThaiDonHang ttDangGiaoLoc = trangThaiDonHangRepository.findByMaTrangThai("DANG_GIAO")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("DANG_GIAO").tenTrangThai("Đang giao hàng").maMauHex("#3B82F6").build()));

        TrangThaiDonHang ttThatLacMotPhan = trangThaiDonHangRepository.findByMaTrangThai("THAT_LAC_MOT_PHAN")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("THAT_LAC_MOT_PHAN").tenTrangThai("Thất lạc một phần hàng").maMauHex("#EA580C").build()));

        PhuongThucThanhToan ptOnline = phuongThucThanhToanRepository.findByMaPhuongThuc("VNPAY")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("VNPAY").tenPhuongThuc("Cổng VNPAY").kichHoat(true).laTrucTuyen(true).build()));

        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDh)
                .khachHang(khachHangA)
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .tenNguoiNhan(khachHangA.getHoTen())
                .diaChiGiaoHang("456 Lê Lợi, Quận 1, TP HCM")
                .trangThaiDonHang(ttDangGiaoLoc)
                .phuongThucThanhToan(ptOnline)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .tongTienHang(new BigDecimal("1000000"))
                .tongThanhToan(new BigDecimal("1000000"))
                .ngayTao(LocalDateTime.now())
                .loaiDonHang("ONLINE")
                .build());

        String comboToken = "COMBO-TEST-" + ts;
        // Món 1 thuộc Combo (Master: giữ giá combo 800k)
        ChiTietDonHang itemCombo1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Gói Combo Công Sở: Áo Sơ Mi Cao Cấp")
                .maSku("CB-SOMI-" + ts)
                .donGia(new BigDecimal("800000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("800000"))
                .nhomComboToken(comboToken)
                .trangThaiItem("BINH_THUONG")
                .build());

        // Món 2 thuộc Combo (Thành phần kèm theo: đơn giá 0đ)
        ChiTietDonHang itemCombo2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Quần Tây Âu May Đo Kèm Combo")
                .maSku("CB-QUAN-" + ts)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .nhomComboToken(comboToken)
                .trangThaiItem("BINH_THUONG")
                .build());

        // Món 3 Đơn lẻ (Không thuộc combo: 200k)
        ChiTietDonHang itemDonLe = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Cà Vạt Lụa Đơn Lẻ")
                .maSku("CAVAT-SING-" + ts)
                .donGia(new BigDecimal("200000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("200000"))
                .nhomComboToken(null)
                .maComboId(null)
                .trangThaiItem("BINH_THUONG")
                .build());

        int tonKhoTruocKhiBaoMat = bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow().getSoLuong();

        // Admin chỉ chọn 1 item (itemCombo2) báo mất, hệ thống phải tự động cascade toàn bộ gói Combo (cả itemCombo1)
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN")
                .ghiChu("Kiện hàng combo bị rách, thất lạc toàn bộ gói đóng gói chung")
                .chiTietBiMatIds(List.of(itemCombo2.getId())) // CHỈ TRUYỀN 1 ID CỦA COMBO
                .build(), null);

        // 1. Kiểm tra database chi tiết đơn hàng
        ChiTietDonHang item1SauBao = chiTietDonHangRepository.findById(itemCombo1.getId()).orElseThrow();
        ChiTietDonHang item2SauBao = chiTietDonHangRepository.findById(itemCombo2.getId()).orElseThrow();
        ChiTietDonHang donLeSauBao = chiTietDonHangRepository.findById(itemDonLe.getId()).orElseThrow();

        // Cả 2 item của Combo đều phải chuyển sang MAT_HANG
        assertEquals("MAT_HANG", item1SauBao.getTrangThaiItem());
        assertTrue(item1SauBao.getGhiChuItem().contains("Đóng gói chung theo gói Combo"));

        assertEquals("MAT_HANG", item2SauBao.getTrangThaiItem());
        assertTrue(item2SauBao.getGhiChuItem().contains("Đóng gói chung theo gói Combo"));

        // Sản phẩm đơn lẻ không bị ảnh hưởng, vẫn là BINH_THUONG
        assertEquals("BINH_THUONG", donLeSauBao.getTrangThaiItem());

        // 2. Tồn kho tuyệt đối không được cộng lại vì hàng đã thất lạc
        int tonKhoSauKhiBaoMat = bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow().getSoLuong();
        assertEquals(tonKhoTruocKhiBaoMat, tonKhoSauKhiBaoMat, "Hàng thất lạc tuyệt đối KHÔNG được cộng lại tồn kho!");

        // 3. Đơn hàng cập nhật trạng thái THAT_LAC_MOT_PHAN và ghi nhận đúng tổng tiền hoàn gói combo (800.000đ)
        DonHang dhSauBao = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("THAT_LAC_MOT_PHAN", dhSauBao.getTrangThaiDonHang().getMaTrangThai());
        assertEquals("CHO_HOAN_TIEN", dhSauBao.getTrangThaiHoanTien());
        assertTrue(dhSauBao.getGhiChuHoanTien().contains("800000"));

        // 4. Màn hình phía khách hàng: hiển thị banner Đóng gói chung theo combo bị mất và form hoàn tiền
        mockMvc.perform(get("/khach-hang/don-hang/" + maDh).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/don-hang/chi-tiet"))
                .andExpect(model().attribute("donHangDto", hasProperty("stepperIndex", is(3))))
                .andExpect(content().string(containsString("Đơn hàng bị thất lạc một phần sản phẩm")))
                .andExpect(content().string(containsString("Đóng gói chung theo gói Combo - Mất toàn bộ combo")))
                .andExpect(content().string(containsString("Giữ nguyên (đang giao)")))
                .andExpect(content().string(containsString("Cà Vạt Lụa Đơn Lẻ")));
    }

    @Test
    @DisplayName("TC13: Hủy đơn Online CHƯA thanh toán không được đánh dấu CHO_HOAN_TIEN và không hiện 'Đã thanh toán'")
    void testHuyDonOnlineChuaThanhToan_KhongChoHoanTien() throws Exception {
        PhuongThucThanhToan ptVnpay = phuongThucThanhToanRepository.findByMaPhuongThuc("VNPAY")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("VNPAY").tenPhuongThuc("Cổng VNPAY").kichHoat(true).laTrucTuyen(true).build()));

        DonHang dhUnpaid = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_UNPAID_VNP_" + System.nanoTime())
                .khachHang(khachHangA)
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(ptVnpay)
                .trangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN)
                .tongTienHang(new BigDecimal("300000"))
                .tongThanhToan(new BigDecimal("300000"))
                .ngayTao(LocalDateTime.now())
                .loaiDonHang("ONLINE")
                .build());

        mockMvc.perform(post("/khach-hang/don-hang/" + dhUnpaid.getMaDonHang() + "/huy")
                        .cookie(cookieKhachA)
                        .param("lyDoHuy", "Đổi ý không mua nữa"))
                .andExpect(status().is3xxRedirection());

        DonHang dhSau = donHangRepository.findById(dhUnpaid.getId()).orElseThrow();
        assertEquals("DA_HUY", dhSau.getTrangThaiDonHang().getMaTrangThai());
        assertNull(dhSau.getTrangThaiHoanTien(), "Đơn VNPay chưa thanh toán bị hủy KHÔNG được đánh dấu CHO_HOAN_TIEN");

        // Kiểm tra giao diện không hiện 'Đã thanh toán' mâu thuẫn
        mockMvc.perform(get("/khach-hang/don-hang/" + dhUnpaid.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<span>Đã thanh toán</span>"))));
    }

    @Test
    @DisplayName("TC14: Chặn khách hàng gửi yêu cầu hoàn tiền cho đơn COD chưa thanh toán, đơn đã giao hoặc đơn đã hoàn tiền")
    void testChanGuiThongTinHoanTienKhongHopLe() throws Exception {
        // 1. Đơn COD chưa thanh toán
        DonHang dhCod = taoDonHangTest(khachHangA, ttChoXacNhan, null, BigDecimal.ZERO);
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCod.getMaDonHang() + "/gui-thong-tin-hoan-tien")
                        .cookie(cookieKhachA)
                        .param("nganHang", "VCB")
                        .param("soTaiKhoan", "9999999999")
                        .param("chuTaiKhoan", "FAKE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("loiTruyCap"));
        assertNull(donHangRepository.findById(dhCod.getId()).orElseThrow().getTrangThaiHoanTien());

        // 2. Đơn đã hoàn tiền xong (DA_HOAN_TIEN) không bị ghi đè về CHO_HOAN_TIEN
        dhCod.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        dhCod.setTrangThaiHoanTien("DA_HOAN_TIEN");
        donHangRepository.save(dhCod);

        mockMvc.perform(post("/khach-hang/don-hang/" + dhCod.getMaDonHang() + "/gui-thong-tin-hoan-tien")
                        .cookie(cookieKhachA)
                        .param("nganHang", "MB")
                        .param("soTaiKhoan", "8888888888")
                        .param("chuTaiKhoan", "FAKE2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("loiTruyCap"));
        assertEquals("DA_HOAN_TIEN", donHangRepository.findById(dhCod.getId()).orElseThrow().getTrangThaiHoanTien());
    }

    @Test
    @DisplayName("TC15: Admin hủy đơn hoàn điểm Coolcash & cập nhật THAT_LAC_MOT_PHAN lần 2 không trừ tiền 2 lần")
    void testAdminHuyHoanDiem_vaThatLacMotPhanKhongTruLap() {
        // 1. Admin hủy đơn có dùng 25.000 điểm Coolcash -> khách được hoàn đủ 25.000 điểm
        HoSoHoiVien hs = loyaltyHoiVienService.layHoacTaoHoSoHoiVien(khachHangA.getId());
        hs.setSoDuCoolcash(new BigDecimal("10000"));
        hoSoHoiVienRepository.save(hs);

        DonHang dhAdminHuy = taoDonHangTest(khachHangA, ttChoXacNhan, null, new BigDecimal("25000"));
        quanLyVanDonService.capNhatTrangThaiVanDon(dhAdminHuy.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("DA_HUY")
                .ghiChu("Hết hàng kho")
                .build(), null);

        BigDecimal diemSauHuy = hoSoHoiVienRepository.findByMaKhachHangId(khachHangA.getId()).orElseThrow().getSoDuCoolcash();
        assertEquals(0, new BigDecimal("35000").compareTo(diemSauHuy), "Admin hủy đơn phải hoàn lại 25.000 điểm Coolcash");

        // 2. Cập nhật THAT_LAC_MOT_PHAN 2 lần liên tiếp không được trừ tiền món 1 hai lần
        TrangThaiDonHang ttDangGiaoLoc = trangThaiDonHangRepository.findByMaTrangThai("DANG_GIAO").orElseThrow();
        DonHang dhLoss = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_DOUBLE_LOSS_" + System.nanoTime())
                .khachHang(khachHangA)
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy")
                .trangThaiDonHang(ttDangGiaoLoc)
                .phuongThucThanhToan(ptttTest)
                .tongTienHang(new BigDecimal("600000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("600000"))
                .ngayTao(LocalDateTime.now())
                .loaiDonHang("ONLINE")
                .build());

        ChiTietDonHang it1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhLoss.getId()).maBienTheId(bienTheTest.getId())
                .tenSanPham("Món 1").maSku("SPCT-1").donGia(new BigDecimal("200000")).soLuong(1)
                .thanhTien(new BigDecimal("200000")).trangThaiItem("BINH_THUONG").build());
        ChiTietDonHang it2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhLoss.getId()).maBienTheId(bienTheTest.getId())
                .tenSanPham("Món 2").maSku("SPCT-2").donGia(new BigDecimal("200000")).soLuong(1)
                .thanhTien(new BigDecimal("200000")).trangThaiItem("BINH_THUONG").build());
        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhLoss.getId()).maBienTheId(bienTheTest.getId())
                .tenSanPham("Món 3").maSku("SPCT-3").donGia(new BigDecimal("200000")).soLuong(1)
                .thanhTien(new BigDecimal("200000")).trangThaiItem("BINH_THUONG").build());

        // Lần 1: báo mất Món 1 -> còn 400.000đ
        quanLyVanDonService.capNhatTrangThaiVanDon(dhLoss.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(it1.getId())).build(), null);
        assertEquals(0, new BigDecimal("400000").compareTo(donHangRepository.findById(dhLoss.getId()).orElseThrow().getTongThanhToan()));

        // Lần 2: cập nhật lại vẫn chọn Món 1 -> PHẢI vẫn là 400.000đ (không trừ thành 200.000đ!)
        quanLyVanDonService.capNhatTrangThaiVanDon(dhLoss.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(it1.getId())).build(), null);
        assertEquals(0, new BigDecimal("400000").compareTo(donHangRepository.findById(dhLoss.getId()).orElseThrow().getTongThanhToan()));

        // Lần 3: báo mất thêm Món 2 -> còn 200.000đ
        quanLyVanDonService.capNhatTrangThaiVanDon(dhLoss.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(it2.getId())).build(), null);
        assertEquals(0, new BigDecimal("200000").compareTo(donHangRepository.findById(dhLoss.getId()).orElseThrow().getTongThanhToan()));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("Chỉ cho phép lọc các phương thức thanh toán đang được Admin kích hoạt trên /khach-hang/don-hang")
    void testLocPhuongThucThanhToan_ChiChoPhepDangKichHoat() throws Exception {
        long ts = System.nanoTime();
        String activeCode = "TEST_ON_" + ts;
        String disabledCode = "TEST_OFF_" + ts;

        PhuongThucThanhToan ptActive = phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                .maPhuongThuc(activeCode)
                .tenPhuongThuc("Cổng Kích Hoạt " + ts)
                .kichHoat(true)
                .laTrucTuyen(true)
                .build());

        PhuongThucThanhToan ptDisabled = phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                .maPhuongThuc(disabledCode)
                .tenPhuongThuc("Cổng Tạm Tắt " + ts)
                .kichHoat(false)
                .laTrucTuyen(true)
                .build());

        DonHang dhActive = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_PT_ON_" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(ptActive)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());

        DonHang dhDisabled = donHangRepository.save(DonHang.builder()
                .maDonHang("DH_PT_OFF_" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttChoXacNhan)
                .phuongThucThanhToan(ptDisabled)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());

        // 1. Dropdown dsPhuongThuc chỉ chứa các phương thức đang kích hoạt, không chứa phương thức đã tắt
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("dsPhuongThuc", hasItem(hasProperty("maPhuongThuc", is(activeCode)))))
                .andExpect(model().attribute("dsPhuongThuc", not(hasItem(hasProperty("maPhuongThuc", is(disabledCode))))))
                .andExpect(model().attribute("dsPhuongThuc", everyItem(hasProperty("kichHoat", is(true)))));

        // 2. Truyền mã phương thức đang bị tắt -> bị bỏ qua (maPhuongThucHienTai = "")
        mockMvc.perform(get("/khach-hang/don-hang")
                        .cookie(cookieKhachA)
                        .param("maPhuongThuc", disabledCode))
                .andExpect(status().isOk())
                .andExpect(model().attribute("maPhuongThucHienTai", is("")))
                .andExpect(model().attribute("totalElements", is(2L)));

        // 3. Truyền mã phương thức đang kích hoạt -> lọc đúng các đơn thuộc phương thức đó
        mockMvc.perform(get("/khach-hang/don-hang")
                        .cookie(cookieKhachA)
                        .param("maPhuongThuc", activeCode))
                .andExpect(status().isOk())
                .andExpect(model().attribute("maPhuongThucHienTai", is(activeCode)))
                .andExpect(model().attribute("totalElements", is(1L)))
                .andExpect(model().attribute("danhSachDonHang",
                        hasProperty("content", contains(hasProperty("donHang", hasProperty("maDonHang", is(dhActive.getMaDonHang())))))));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("Đơn hàng mua tại quầy (TAI_QUAY) không hiển thị các bước trạng thái đơn, chỉ hiển thị Đã hoàn thành")
    void testDonHangTaiQuay_ChiHienThiDaHoanThanhVaAnCacBuocTrangThai() throws Exception {
        long ts = System.nanoTime();
        String maPos = "DH-POS-" + ts;
        String maOnline = "DH-ONL-" + ts;

        DonHang dhPos = donHangRepository.save(DonHang.builder()
                .maDonHang(maPos)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .phuongThucThanhToan(ptttTest)
                .loaiDonHang("TAI_QUAY")
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("Mua và nhận hàng trực tiếp tại quầy SIMPLAIN STORE")
                .ngayTao(LocalDateTime.now())
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhPos.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Áo Sơ Mi Mua Tại Quầy")
                .maSku(bienTheTest.getMaSku())
                .soLuong(1)
                .donGia(new BigDecimal("300000"))
                .thanhTien(new BigDecimal("300000"))
                .build());

        lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                .donHang(dhPos)
                .trangThaiMoi(ttHoanThanh)
                .ngayChuyen(LocalDateTime.now())
                .ghiChu("Bán hàng tại quầy thu ngân")
                .build());

        DonHang dhOnline = donHangRepository.save(DonHang.builder()
                .maDonHang(maOnline)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .phuongThucThanhToan(ptttTest)
                .loaiDonHang("ONLINE")
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tienGiamGia(BigDecimal.ZERO)
                .tienCoolcashDung(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhOnline.getId())
                .maBienTheId(bienTheTest.getId())
                .tenSanPham("Áo Sơ Mi Giao Hàng Online")
                .maSku(bienTheTest.getMaSku())
                .soLuong(1)
                .donGia(new BigDecimal("300000"))
                .thanhTien(new BigDecimal("300000"))
                .build());

        // 1. Chi tiết đơn TAI_QUAY: ẩn hoàn toàn 4 bước & lịch sử trạng thái, chỉ hiện "Đã hoàn thành"
        mockMvc.perform(get("/khach-hang/don-hang/" + maPos).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mua tại quầy")))
                .andExpect(content().string(containsString("Đã hoàn thành")))
                .andExpect(content().string(not(containsString("Chuẩn bị hàng"))))
                .andExpect(content().string(not(containsString("Đang giao hàng"))))
                .andExpect(content().string(not(containsString("Lịch sử trạng thái đơn hàng"))))
                .andExpect(content().string(not(containsString("Bạn đã nhận hàng"))));

        // 2. Danh sách đơn hàng hiển thị "Đã hoàn thành" cho đơn mua tại quầy
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(maPos)))
                .andExpect(content().string(containsString("Đã hoàn thành")));

        // 3. Đơn ONLINE vẫn giữ nguyên thanh tiến trình 4 bước và lịch sử trạng thái
        mockMvc.perform(get("/khach-hang/don-hang/" + maOnline).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chuẩn bị hàng")))
                .andExpect(content().string(containsString("Đang giao hàng")))
                .andExpect(content().string(containsString("Lịch sử trạng thái đơn hàng")));
    }

    @Autowired
    private YeuCauDoiTraRepository phieuRepository;

    @Autowired
    private DoiTraService doiTraService;

    private DonHang taoDonHaiMon(TrangThaiDonHang tt) {
        var dh = taoDonHangTest(khachHangA, tt, null, BigDecimal.ZERO);
        dh.setTrangThaiThanhToan(DonHang.TT_DA_THANH_TOAN);
        dh.setTongTienHang(BigDecimal.valueOf(848000));
        dh.setPhiVanChuyen(BigDecimal.valueOf(10000));
        dh.setPhiThuHoCod(BigDecimal.valueOf(10000));
        dh.setTongThanhToan(BigDecimal.valueOf(858000));
        dh.setPhuongThucThanhToan(phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("COD").orElseThrow());
        // Lấy đúng hai SKU nếu chạy trên bộ reset demo. Giá chốt tại thời điểm mua.
        var aoMu = bienTheSanPhamRepository.findByMaSkuIgnoreCase("SP-TL-055-TRG-S").orElse(bienTheTest);
        var aoKhoac = bienTheSanPhamRepository.findByMaSkuIgnoreCase("SP-TL-022-REU-S").orElse(bienTheTest);
        var hoodie = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).get(0);
        hoodie.setMaBienTheId(aoMu.getId());
        hoodie.setMaSku(aoMu.getMaSku());
        hoodie.setTenSanPham("Áo hoodie");
        hoodie.setDonGia(BigDecimal.valueOf(399000));
        hoodie.setThanhTien(BigDecimal.valueOf(399000));
        chiTietDonHangRepository.save(ChiTietDonHang.builder().maDonHangId(dh.getId())
                .maBienTheId(aoKhoac.getId()).tenSanPham("Áo khoác").maSku(aoKhoac.getMaSku())
                .soLuong(1).donGia(BigDecimal.valueOf(449000)).thanhTien(BigDecimal.valueOf(449000)).build());
        return dh;
    }

    @Test
    @DisplayName("Đơn COD hai món, chỉ trả áo khoác. Chi tiết khách và hóa đơn quản trị vẫn có cả hai món")
    void donHaiMonChiHoanAoKhoac() throws Exception {
        var dh = taoDonHaiMon(ttHoanThanh);
        var tra = chiTietDonHangRepository.findByMaDonHangId(dh.getId()).stream()
                .filter(ct -> "Áo khoác".equals(ct.getTenSanPham())).findFirst().orElseThrow();
        var phieu = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(dh.getMaDonHang()).loaiDoiTra("TRA_HANG_HOAN_TIEN").lyDo("Sản phẩm lỗi đường may")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test.jpg")
                .items(List.of(ChiTietDoiTraItemRequest.builder().chiTietDonHangId(tra.getId())
                        .selected(true).soLuongTra(1).loaiYeuCauItem("TRA_HANG_HOAN_TIEN").build()))
                .build(), khachHangA.getId(), null);
        for (String ma : List.of("DA_TIEP_NHAN", "DANG_XU_LY")) {
            doiTraService.xetDuyetYeuCauRma(phieu.getId(), XetDuyetRmaRequest.builder()
                    .trangThaiMoi(ma).ghiChuAdmin("Kiểm định").build(), null);
        }
        doiTraService.xetDuyetYeuCauRma(phieu.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ketQuaKiemDinh("CON_DUNG_DUOC")
                .maGiaoDichNganHang("TX-TEST-" + phieu.getId()).hinhAnhBill("/uploads/bills/test.jpg").build(), null);
        entityManager.flush();
        entityManager.clear();
        var don = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("HOAN_THANH", don.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(2, chiTietDonHangRepository.findByMaDonHangId(dh.getId()).size());
        assertEquals(0, BigDecimal.valueOf(858000).compareTo(don.getTongHoaDonBanDau()));
        // Tổng thanh toán gốc giữ nguyên; thực trả 409.000 đ hiển thị từ đối soát phiếu đổi/trả
        assertEquals(0, BigDecimal.valueOf(858000).compareTo(don.getTongThanhToan()));
        mockMvc.perform(get("/khach-hang/don-hang/" + dh.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Áo hoodie")))
                .andExpect(content().string(containsString("Áo khoác")))
                .andExpect(content().string(containsString(">848.000 đ<")))
                .andExpect(content().string(containsString(">858.000 đ<")))
                .andExpect(content().string(containsString("− 449.000 đ")))
                .andExpect(content().string(containsString(">409.000 đ<")))
                .andExpect(content().string(not(containsString("Cung cấp tài khoản ngân hàng"))));
        mockMvc.perform(get("/admin/don-hang/hien-thi").param("tuKhoa", dh.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-total=\"858.000 đ\"")))
                .andExpect(content().string(containsString("data-rma-refund=\"449000")))
                .andExpect(content().string(containsString("data-rma-net=\"409000")));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    @DisplayName("Hóa đơn hai món giữ nguyên 858.000 khi hoàn một món hoặc cả hai, kể cả dữ liệu cũ")
    void hienThiDoiSoatVaChanHoanTrung(boolean traHet) throws Exception {
        var tt = trangThaiDonHangRepository.findByMaTrangThai("DA_TRA_HANG").orElseThrow();
        var dh = taoDonHaiMon(tt);
        dh.setTongThanhToan(BigDecimal.valueOf(409000));
        // Dữ liệu cũ có thể đã gửi nhầm tài khoản từ form hoàn theo vận đơn.
        dh.setTrangThaiHoanTien("CHO_HOAN_TIEN");
        dh.setNganHangHoanTien("Vietcombank");
        dh.setSoTaiKhoanHoanTien("0123456789");
        dh.setChuTaiKhoanHoanTien("KHACH TEST");
        for (int amount : traHet ? List.of(449000, 399000) : List.of(449000)) {
            phieuRepository.save(YeuCauDoiTra.builder().maYeuCauRma("RMA-" + dh.getId() + "-" + amount)
                    .maDonHangId(dh.getId()).maKhachHangId(khachHangA.getId()).lyDo("Lỗi đường may")
                    .loaiDoiTra("TRA_HANG_HOAN_TIEN").soTienHoan(BigDecimal.valueOf(amount))
                    .trangThai("HOAN_THANH").build());
        }
        entityManager.flush();
        entityManager.clear();
        String path = "/khach-hang/don-hang/" + dh.getMaDonHang();
        mockMvc.perform(get(path).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("858.000 đ")))
                .andExpect(content().string(containsString("− 449.000 đ")))
                .andExpect(content().string(containsString("Tổng hóa đơn ban đầu")))
                .andExpect(content().string(traHet ? containsString("− 399.000 đ") : not(containsString("− 399.000 đ"))))
                .andExpect(content().string(containsString("Thực trả sau hoàn tiền")))
                .andExpect(content().string(containsString(traHet ? ">10.000 đ<" : ">409.000 đ<")))
                .andExpect(content().string(traHet ? not(containsString("409.000 đ")) : containsString("409.000 đ")))
                .andExpect(content().string(not(containsString("Cung cấp tài khoản ngân hàng"))))
                .andExpect(content().string(not(containsString("name=\"nganHangHoanTien\""))));
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookieKhachA)
                        .param("minGia", "858000").param("maxGia", "858000"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(dh.getMaDonHang())))
                .andExpect(content().string(containsString("858.000 đ")))
                .andExpect(content().string(containsString(traHet ? "Thực trả 10.000 đ" : "Thực trả 409.000 đ")));
        mockMvc.perform(get("/admin/don-hang/hien-thi").param("tuKhoa", dh.getMaDonHang()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("soTienHoanMap", anEmptyMap()))
                .andExpect(model().attribute("vietQrHoanTienMap", anEmptyMap()))
                .andExpect(content().string(containsString(traHet ? "data-rma-net=\"10000" : "data-rma-net=\"409000")))
                .andExpect(content().string(containsString("data-total=\"858.000 đ\"")));
        mockMvc.perform(post(path + "/gui-thong-tin-hoan-tien").cookie(cookieKhachA)
                        .param("nganHang", "MB").param("soTaiKhoan", "987654321").param("chuTaiKhoan", "TEST"))
                .andExpect(flash().attributeExists("loiTruyCap"));
        mockMvc.perform(post("/admin/don-hang/xac-nhan-hoan-tien/" + dh.getId())
                        .param("maGiaoDichHoanTien", "TX-TRUNG").param("anhBillUrl", "/uploads/test.jpg"))
                .andExpect(flash().attributeExists("thongBaoLoi"));
        var sau = donHangRepository.findById(dh.getId()).orElseThrow();
        assertEquals("0123456789", sau.getSoTaiKhoanHoanTien());
        assertNull(sau.getNgayHoanTien());
    }

    @Test
    void codDaTruMonMatKhiGiaoKhongDuocHoanLaiSauKhiThuTien() throws Exception {
        var dh = taoDonHangTest(khachHangA, ttDangGiao, "VD-COD", BigDecimal.ZERO);
        dh.setTongTienHang(BigDecimal.valueOf(400000));
        dh.setTongThanhToan(BigDecimal.valueOf(400000));
        var lost = chiTietDonHangRepository.save(ChiTietDonHang.builder().maDonHangId(dh.getId())
                .maBienTheId(bienTheTest.getId()).tenSanPham("Hàng thất lạc").maSku(bienTheTest.getMaSku())
                .soLuong(1).donGia(BigDecimal.valueOf(100000)).thanhTien(BigDecimal.valueOf(100000)).build());
        quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("THAT_LAC_MOT_PHAN").chiTietBiMatIds(List.of(lost.getId())).build(), null);
        var sau = quanLyVanDonService.capNhatTrangThaiVanDon(dh.getId(), CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("HOAN_THANH").build(), null);
        assertTrue(sau.isDaThanhToan());
        assertEquals(0, BigDecimal.valueOf(300000).compareTo(sau.getTongThanhToan()));
        assertNull(sau.getTrangThaiHoanTien());
        mockMvc.perform(get("/khach-hang/don-hang/" + dh.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Cung cấp tài khoản ngân hàng"))))
                .andExpect(content().string(not(containsString("Thất lạc khi giao (đang hoàn tiền)"))));
    }
}
