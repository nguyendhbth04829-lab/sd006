package vn.fpoly.simplain.controller;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.util.JwtUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Kiểm thử tích hợp Web MVC cho chức năng Khách hàng tạo Yêu cầu Đổi/Trả (RMA) Online (US24).
 * - Tiêu chí 1: Form tick chọn sản phẩm lỗi trong đơn cũ.
 * - Tiêu chí 2: Chọn SKU mới muốn đổi hoặc Nhập STK nếu muốn hoàn tiền.
 * - Form Validation & Bảo mật: Chống IDOR, kiểm tra tính hợp lệ trạng thái HOAN_THANH,
 *   kiểm tra tồn kho SKU mới, tính toán tiền hoàn và chặn trùng lặp yêu cầu.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Web MVC Khách hàng tạo Yêu cầu Đổi/Trả Online (US24)")
class DoiTraKhachHangControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private YeuCauDoiTraRepository yeuCauDoiTraRepository;

    @Autowired
    private ChiTietSanPhamDoiTraRepository chiTietSanPhamDoiTraRepository;

    @Autowired
    private DanhGiaSanPhamRepository danhGiaSanPhamRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private EntityManager entityManager;

    private KhachHang khachHangA;
    private KhachHang khachHangB;
    private Cookie cookieKhachA;
    private Cookie cookieKhachB;
    private DonHang donHangHoanThanh;
    private DonHang donHangChuaHoanThanh;
    private ChiTietDonHang chiTiet1;
    private BienTheSanPham bienTheCu;
    private BienTheSanPham bienTheMoi1;

    @BeforeEach
    void setUp() {
        long timestamp = System.currentTimeMillis();

        // 1. Tạo khách hàng A (chính) và khách hàng B (test IDOR)
        String sdtA = String.format("0981%06d", (timestamp % 1000000));
        khachHangA = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-RMA-A-" + timestamp)
                .hoTen("Nguyễn Văn Test RMA A")
                .soDienThoai(sdtA)
                .email(sdtA + "@simplain.vn")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
        cookieKhachA = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHangA));

        String sdtB = String.format("0982%06d", (timestamp % 1000000));
        khachHangB = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-RMA-B-" + timestamp)
                .hoTen("Trần Thị Test RMA B")
                .soDienThoai(sdtB)
                .email(sdtB + "@simplain.vn")
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build());
        cookieKhachB = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHangB));

        // 2. Lấy trạng thái đơn hàng
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());
        TrangThaiDonHang ttChoXacNhan = trangThaiDonHangRepository.findByMaTrangThai("CHO_XAC_NHAN")
                .orElseGet(() -> trangThaiDonHangRepository.findById(1L).orElseThrow());

        // 3. Biến thể sản phẩm test
        // Lấy 1 biến thể thật đang bán, còn hàng, giá không vượt đơn giá dòng đơn test (250.000đ)
        // để form đổi hàng mặc định chọn lại đúng SKU khách đã mua.
        BienTheSanPham btCu = bienTheSanPhamRepository.findAll().stream()
                .filter(b -> Boolean.TRUE.equals(b.getKichHoat()) && b.getMaSanPhamId() != null
                        && b.getSoLuong() != null && b.getSoLuong() >= 10
                        && b.getGiaBan() != null && b.getGiaBan().compareTo(new BigDecimal("250000")) <= 0)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "CSDL test cần ít nhất 1 biến thể đang bán, tồn >= 10, giá <= 250.000đ"));

        bienTheCu = btCu;

        bienTheMoi1 = bienTheSanPhamRepository.findByMaSkuIgnoreCase("SPCT-NEW-" + timestamp).orElseGet(() -> {
            BienTheSanPham b = BienTheSanPham.builder()
                    .maSanPhamId(btCu.getMaSanPhamId())
                    .maMauSacId(btCu.getMaMauSacId() != null ? btCu.getMaMauSacId() : 1L)
                    .maKichThuocId(btCu.getMaKichThuocId() != null ? btCu.getMaKichThuocId() : 1L)
                    .maSku("SPCT-NEW-" + timestamp)
                    .soLuong(100)
                    .giaBan(btCu.getGiaBan() != null ? btCu.getGiaBan() : new BigDecimal("250000"))
                    .giaGoc(new BigDecimal("300000"))
                    .kichHoat(true)
                    .build();
            return bienTheSanPhamRepository.save(b);
        });

        // 4. Tạo đơn hàng đã HOAN_THANH của khách A
        String maDonHt = "SMPL-RMA-HT-" + timestamp;
        donHangHoanThanh = DonHang.builder()
                .maDonHang(maDonHt)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("500000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("500000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(sdtA)
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .maVanDon("SMPL-VD-TEST-999")
                .ngayTao(LocalDateTime.now().minusDays(2))
                .build();
        donHangHoanThanh = donHangRepository.save(donHangHoanThanh);

        chiTiet1 = ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId())
                .maBienTheId(btCu.getId())
                .tenSanPham("Áo Polo Simplain Cotton")
                .maSku(btCu.getMaSku())
                .donGia(new BigDecimal("250000"))
                .soLuong(2)
                .thanhTien(new BigDecimal("500000"))
                .build();
        chiTiet1 = chiTietDonHangRepository.save(chiTiet1);

        // 5. Tạo đơn hàng CHO_XAC_NHAN của khách A (test chặn đơn chưa hoàn thành)
        String maDonChuaHt = "SMPL-RMA-CXN-" + timestamp;
        donHangChuaHoanThanh = DonHang.builder()
                .maDonHang(maDonChuaHt)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttChoXacNhan)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("250000"))
                .phiVanChuyen(new BigDecimal("30000"))
                .tongThanhToan(new BigDecimal("280000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(sdtA)
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .build();
        donHangChuaHoanThanh = donHangRepository.save(donHangChuaHoanThanh);

        ChiTietDonHang chiTiet2 = ChiTietDonHang.builder()
                .maDonHangId(donHangChuaHoanThanh.getId())
                .maBienTheId(btCu.getId())
                .tenSanPham("Áo Polo Simplain Cotton")
                .maSku(btCu.getMaSku())
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .build();
        chiTietDonHangRepository.save(chiTiet2);
    }

    @Test
    @DisplayName("TC1: Khách chưa đăng nhập cố gắng mở form tạo Đổi/Trả -> Chuyển hướng đến đăng nhập")
    void testMoFormDoiTra_ChuaDangNhap_ChuyenHuongLogin() throws Exception {
        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/khach-hang/dang-nhap?redirect=")));
    }

    @Test
    @DisplayName("TC2: Khách đã đăng nhập mở form Đổi/Trả cho đơn HOÀN THÀNH -> Hiển thị form kèm danh sách sản phẩm và mặc định đúng SKU đã mua")
    void testMoFormDoiTra_ThanhCong() throws Exception {
        MvcResult res = mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("donHangInfo", "taoYeuCauRequest"))
                .andExpect(model().attribute("donHangInfo", hasProperty("danhSachItem", not(empty()))))
                .andReturn();

        DonHangDoiTraInfoDto info = (DonHangDoiTraInfoDto) res.getModelAndView().getModel().get("donHangInfo");
        TaoYeuCauDoiTraRequest formReq = (TaoYeuCauDoiTraRequest) res.getModelAndView().getModel().get("taoYeuCauRequest");
        ItemDoiTraFormDto item0 = info.getDanhSachItem().get(0);
        boolean coSkuCuTrongDs = item0.getDanhSachBienTheDoi().stream()
                .anyMatch(b -> b.getId().equals(chiTiet1.getMaBienTheId()));
        if (coSkuCuTrongDs) {
            assertEquals(chiTiet1.getMaBienTheId(), formReq.getItems().get(0).getMaBienTheMoiId(),
                    "Mặc định phải chọn đúng SKU khách đã mua khi còn hàng");
        }
    }

    @Test
    @DisplayName("TC3: Bảo mật chống IDOR - Khách B cố tình tạo Đổi/Trả cho đơn hàng của Khách A -> Bị từ chối")
    void testMoFormDoiTra_IDOR_BiChan() throws Exception {
        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachB))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("loiTruyCap"));
    }

    @Test
    @DisplayName("TC4: Chặn tạo Đổi/Trả khi đơn hàng chưa giao thành công (chưa HOÀN THÀNH)")
    void testMoFormDoiTra_DonChuaHoanThanh_BiChan() throws Exception {
        mockMvc.perform(get("/khach-hang/don-hang/" + donHangChuaHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("loiTruyCap"));
    }

    @Test
    @DisplayName("TC5: Validate Form - Gửi yêu cầu nhưng không tick chọn sản phẩm nào -> Trả về lỗi validation")
    void testValidateForm_KhongTickChonSanPham_BaoLoi() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm bị lỗi kỹ thuật đường chỉ may")
                        .param("items[0].selected", "false")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiValidation"));
    }

    @Test
    @DisplayName("TC6: Validate Form - Chọn ĐỔI HÀNG nhưng không chọn SKU mới muốn đổi sang -> Báo lỗi validation")
    void testValidateForm_DoiHangThieuSkuMoi_BaoLoi() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm bị lỗi đường may nên muốn đổi")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Rách đường chỉ may cổ áo")
                        // Thiếu maBienTheMoiId
                        .param("items[0].maBienTheMoiId", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiValidation"));
    }

    @Test
    @DisplayName("TC7: Validate Form - Chọn HOÀN TIỀN nhưng STK ngân hàng không hợp lệ -> Báo lỗi validation")
    void testValidateForm_HoanTienStkSai_BaoLoi() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Sản phẩm không vừa người, muốn hoàn tiền")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "ABC1234") // STK chứa chữ -> Không hợp lệ
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Mặc bị chật không vừa"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiValidation"));
    }

    @Test
    @DisplayName("TC7b: Validate Form - Thiếu ảnh/video minh chứng lỗi -> Báo lỗi validation trường hinhAnhMinhChung")
    void testValidateForm_ThieuAnhVideoMinhChung_BaoLoi() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm bị rách đường may cổ áo")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "098111223399")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST RMA A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiValidation"))
                .andExpect(model().attributeHasFieldErrors("taoYeuCauRequest", "hinhAnhMinhChung"));
    }

    @Test
    @DisplayName("TC8: Tạo yêu cầu ĐỔI HÀNG hợp lệ (Tiêu chí 1 & 2) -> Lưu RMA, lưu chi tiết SKU mới, chuyển hướng thành công")
    void testTaoYeuCauDoiTra_DoiHang_ThanhCong() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm bị bung đường may, tôi muốn đổi sản phẩm mới")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "098111223399")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST RMA A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Rách đường may sườn áo")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        entityManager.clear();

        List<YeuCauDoiTra> dsa = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId());
        assertFalse(dsa.isEmpty(), "Phải tạo thành công bản ghi YeuCauDoiTra");

        YeuCauDoiTra rma = dsa.get(0);
        assertEquals("DOI_HANG", rma.getLoaiDoiTra());
        assertEquals("CHO_XU_LY", rma.getTrangThai());
        assertTrue(rma.getMaYeuCauRma().startsWith("RMA-"));

        List<ChiTietSanPhamDoiTra> dsCt = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rma.getId());
        assertEquals(1, dsCt.size());
        assertEquals(bienTheMoi1.getId(), dsCt.get(0).getMaBienTheMoiId());
        assertEquals(1, dsCt.get(0).getSoLuongTra());
    }

    @Test
    @DisplayName("TC9: Tạo yêu cầu TRẢ HÀNG & HOÀN TIỀN hợp lệ (Tiêu chí 1 & 2) -> Tính chính xác số tiền hoàn & lưu STK")
    void testTaoYeuCauDoiTra_HoanTien_ThanhCong() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Giao sai màu sắc so với mô tả, tôi muốn trả hàng hoàn lại tiền")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "MB Bank")
                        .param("soTaiKhoan", "098111223399")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST RMA A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "2") // Trả 2 cái * 250k = 500k
                        .param("items[0].tinhTrangSanPham", "Sai màu sắc hoàn toàn"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        entityManager.clear();

        List<YeuCauDoiTra> dsa = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId());
        assertFalse(dsa.isEmpty());

        YeuCauDoiTra rma = dsa.get(0);
        assertEquals("TRA_HANG_HOAN_TIEN", rma.getLoaiDoiTra());
        assertEquals(0, new BigDecimal("500000").compareTo(rma.getSoTienHoan()), "Tiền hoàn phải đúng 500.000 đ");
        assertTrue(rma.getThongTinNganHang().contains("098111223399"));
        assertTrue(rma.getThongTinNganHang().contains("MB Bank"));
    }

    @Test
    @DisplayName("TC10: Xem danh sách và chi tiết phiếu RMA của cá nhân -> Hiển thị đầy đủ thông tin")
    void testXemDanhSachVaChiTietRma() throws Exception {
        // Tạo trước 1 phiếu RMA
        YeuCauDoiTra rma = YeuCauDoiTra.builder()
                .maYeuCauRma("RMA-TEST-VIEW-01")
                .maDonHangId(donHangHoanThanh.getId())
                .maKhachHangId(khachHangA.getId())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Lỗi sản phẩm kiểm thử")
                .trangThai("CHO_XU_LY")
                .ngayTao(LocalDateTime.now())
                .build();
        rma = yeuCauDoiTraRepository.save(rma);

        ChiTietSanPhamDoiTra ct = ChiTietSanPhamDoiTra.builder()
                .maYeuCauDoiTraId(rma.getId())
                .maChiTietDonHangId(chiTiet1.getId())
                .soLuongTra(1)
                .maBienTheMoiId(bienTheMoi1.getId())
                .tinhTrangSanPham("Lỗi vải xước")
                .build();
        chiTietSanPhamDoiTraRepository.save(ct);

        // 1. Xem danh sách
        mockMvc.perform(get("/khach-hang/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/danh-sach"))
                .andExpect(model().attributeExists("danhSachRma"));

        // 2. Xem chi tiết
        mockMvc.perform(get("/khach-hang/doi-tra/" + rma.getMaYeuCauRma())
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/chi-tiet"))
                .andExpect(model().attributeExists("rmaDetail"))
                .andExpect(model().attribute("rmaDetail", hasProperty("danhSachSanPhamDoiTra", not(empty()))));
    }

    @Test
    @DisplayName("TC11: Tải ảnh minh chứng từ máy (Multipart) và nhập địa chỉ nhận hàng -> Lưu file vào uploads/rma và lưu thông tin nhận hàng")
    void testTaoYeuCauDoiTra_TaiAnhTuMayVaDiaChiNhanHang_ThanhCong() throws Exception {
        MockMultipartFile file1 = new MockMultipartFile(
                "hinhAnhFiles",
                "loi_duong_chi_01.jpg",
                "image/jpeg",
                "fake image content 1".getBytes()
        );

        MockMultipartFile file2 = new MockMultipartFile(
                "hinhAnhFiles",
                "loi_vai_rach_02.png",
                "image/png",
                "fake image content 2".getBytes()
        );

        mockMvc.perform(multipart("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .file(file1)
                        .file(file2)
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm bị bung rách đường may tại phần vai áo")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "098111223399")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST RMA A")
                        .param("tenNguoiNhan", "Trần Thị Nhận Hàng Mới")
                        .param("soDienThoaiNhan", "0912345678")
                        .param("diaChiNhanHang", "Số 99 Phố Cầu Giấy, Phường Dịch Vọng, Quận Cầu Giấy, Hà Nội")
                        .param("ghiChuGiaoHang", "Giao trong giờ hành chính, gọi trước khi đến")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Rách chỉ vai")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        entityManager.clear();

        List<YeuCauDoiTra> dsa = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId());
        assertFalse(dsa.isEmpty());

        YeuCauDoiTra rma = dsa.get(0);
        assertEquals("Trần Thị Nhận Hàng Mới", rma.getTenNguoiNhan());
        assertEquals("0912345678", rma.getSoDienThoaiNhan());
        assertEquals("Số 99 Phố Cầu Giấy, Phường Dịch Vọng, Quận Cầu Giấy, Hà Nội", rma.getDiaChiNhanHang());
        assertEquals("Giao trong giờ hành chính, gọi trước khi đến", rma.getGhiChuGiaoHang());

        assertNotNull(rma.getHinhAnhMinhChung());
        assertTrue(rma.getHinhAnhMinhChung().contains("/uploads/rma/rma_"));
        List<String> listAnh = rma.getDanhSachHinhAnh();
        assertEquals(2, listAnh.size(), "Phải lưu đủ 2 ảnh minh chứng tải từ máy");
    }

    @Test
    @DisplayName("TC13: Tạo yêu cầu Đổi/Trả với địa chỉ nhận hàng từ 3 combobox Tỉnh/Huyện/Xã + Số nhà tự động ghép")
    void testTaoYeuCauDoiTra_DiaChiDropdownCascaded() throws Exception {
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Lỗi đường may cần đổi sản phẩm mới")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "098111223399")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST RMA A")
                        .param("tenNguoiNhan", "Lê Văn Nhận")
                        .param("soDienThoaiNhan", "0988776655")
                        .param("diaChiChiTiet", "Số 15 ngõ 180 đường Duy Tân")
                        .param("phuongXa", "Dịch Vọng Hậu")
                        .param("quanHuyen", "Cầu Giấy")
                        .param("tinhThanh", "Hà Nội")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Rộng eo")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        entityManager.clear();

        List<YeuCauDoiTra> dsa = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId());
        assertFalse(dsa.isEmpty());

        YeuCauDoiTra rma = dsa.get(0);
        assertEquals("Lê Văn Nhận", rma.getTenNguoiNhan());
        assertEquals("0988776655", rma.getSoDienThoaiNhan());
        assertEquals("Số 15 ngõ 180 đường Duy Tân, Dịch Vọng Hậu, Cầu Giấy, Hà Nội", rma.getDiaChiNhanHang());
    }

    @Test
    @DisplayName("TC14: Đơn hàng Combo - Trả hàng hoàn tiền thiếu món trong gói Combo bị từ chối với thông báo bắt buộc trả trọn bộ")
    void testDoiTra_Combo_ChonThieuMon_BaoLoi() throws Exception {
        long ts = System.currentTimeMillis();
        String comboToken = "COMBO-TOK-" + ts;
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhCombo = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-COMBO-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("499000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("499000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang mon1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(bienTheMoi1.getId())
                .tenSanPham("[Gói Combo: Outfit Hè] Áo Polo Coolmax")
                .maSku(bienTheMoi1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(new BigDecimal("499000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("499000"))
                .build());

        ChiTietDonHang mon2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Outfit Hè] Quần Short Kaki")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        // Gửi yêu cầu hoàn tiền chỉ chọn món 1 (selected=true), món 2 không chọn (selected=false)
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Sản phẩm Combo bị lỗi đường chỉ")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank (VCB)")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Lỗi chỉ may")
                        .param("items[1].selected", "false")
                        .param("items[1].chiTietDonHangId", String.valueOf(mon2.getId()))
                        .param("items[1].soLuongTra", "1")
                        .param("items[1].tinhTrangSanPham", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiNghiepVu"))
                .andExpect(model().attribute("loiNghiepVu", containsString("trả trọn bộ tất cả các món trong Combo")));
    }

    @Test
    @DisplayName("TC15: Đơn hàng Combo - Tick chọn đủ tất cả các món trong Combo thành công")
    void testDoiTra_Combo_ChonDuTatCaCacMon_ThanhCong() throws Exception {
        long ts = System.currentTimeMillis();
        String comboToken = "COMBO-TOK2-" + ts;
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhCombo = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-COMBO2-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("499000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("499000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang mon1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(bienTheMoi1.getId())
                .tenSanPham("[Gói Combo: Outfit Hè] Áo Polo Coolmax")
                .maSku(bienTheMoi1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(new BigDecimal("499000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("499000"))
                .build());

        ChiTietDonHang mon2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Outfit Hè] Quần Short Kaki")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        // Gửi yêu cầu chọn cả 2 món (selected=true)
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Sản phẩm Combo bị lỗi đường chỉ")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank (VCB)")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Lỗi chỉ may")
                        .param("items[1].selected", "true")
                        .param("items[1].chiTietDonHangId", String.valueOf(mon2.getId()))
                        .param("items[1].soLuongTra", "1")
                        .param("items[1].tinhTrangSanPham", "Rách đùi"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
    }

    @Test
    @DisplayName("TC16: Đơn hàng Flash Sale - Chọn đổi sang sản phẩm/biến thể khác bị từ chối")
    void testDoiTra_FlashSale_DoiSangBienTheKhongFlashSale_BaoLoi() throws Exception {
        long ts = System.currentTimeMillis();
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        // Đơn hàng mua sản phẩm Flash Sale (đơn giá 99.000 < giá bán 250.000)
        DonHang dhFs = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-FS-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("99000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("99000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang monFs = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhFs.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("Áo Polo Flash Sale Siêu Rẻ")
                .maSku(chiTiet1.getMaSku())
                .donGia(new BigDecimal("99000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("99000"))
                .build());

        // Sản phẩm Flash Sale không được phép đổi sang sản phẩm/biến thể khác -> Bị từ chối
        mockMvc.perform(post("/khach-hang/don-hang/" + dhFs.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhFs.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Sản phẩm lỗi muốn đổi sang màu khác")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(monFs.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Chật vai")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiNghiepVu"))
                .andExpect(model().attribute("loiNghiepVu", containsString("không cho phép đổi sang sản phẩm/phân loại khác")));
    }

    @Test
    @DisplayName("TC17: Đơn hàng Flash Sale - Chọn Trả hàng & Hoàn tiền được xử lý thành công")
    void testDoiTra_FlashSale_ChonHoanTien_ThanhCong() throws Exception {
        long ts = System.currentTimeMillis();
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhFs = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-FS2-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("99000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("99000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang monFs = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhFs.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("Áo Polo Flash Sale Siêu Rẻ")
                .maSku(chiTiet1.getMaSku())
                .donGia(new BigDecimal("99000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("99000"))
                .build());

        // Chọn Trả hàng & Hoàn tiền
        mockMvc.perform(post("/khach-hang/don-hang/" + dhFs.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhFs.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Sản phẩm bị lỗi đường may")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Techcombank (TCB)")
                        .param("soTaiKhoan", "19034567890123")
                        .param("tenChuTaiKhoan", "NGUYEN VAN A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(monFs.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].tinhTrangSanPham", "Chật vai"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
    }

    @Test
    @DisplayName("Cho phép mở form Đổi/Trả ngay cả khi tất cả sản phẩm trong đơn đã được đánh giá (US15 & US24)")
    void testHienThiFormDoiTra_ThanhCong_KhiTatCaSanPhamDaDanhGia() throws Exception {
        // 3. Trang lỗi nếu DOI_HANG thiếu STK ngân hàng dự phòng
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Hàng lỗi thiếu tài khoản ngân hàng")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Còn mới nguyên"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiValidation"));

        // Tạo đánh giá cho chiTiet1
        danhGiaSanPhamRepository.save(DanhGiaSanPham.builder()
                .maSanPhamId(bienTheCu.getMaSanPhamId())
                .maKhachHangId(khachHangA.getId())
                .maChiTietDonHangId(chiTiet1.getId())
                .soSao(5)
                .noiDung("Sản phẩm mặc rất êm và vừa vặn!")
                .ngayTao(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attribute("donHangInfo", hasProperty("hopLeDeDoiTra", is(true))));
    }

    @Test
    @DisplayName("Cho phép gửi yêu cầu Đổi/Trả ngay cả khi sản phẩm được chọn đã được đánh giá chất lượng (US15 & US24)")
    void testTaoYeuCauDoiTra_ThanhCong_KhiSanPhamDaDanhGia() throws Exception {
        // Tạo đánh giá cho chiTiet1
        danhGiaSanPhamRepository.save(DanhGiaSanPham.builder()
                .maSanPhamId(bienTheCu.getMaSanPhamId())
                .maKhachHangId(khachHangA.getId())
                .maChiTietDonHangId(chiTiet1.getId())
                .soSao(5)
                .noiDung("Áo rất đẹp nhưng muốn đổi size vừa hơn")
                .ngayTao(LocalDateTime.now())
                .build());

        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Hàng lỗi đổi sau khi đã đánh giá")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Còn mới nguyên"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
    }

    @Autowired
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepositoryForRmaTest;

    @Test
    @DisplayName("Giới hạn thời gian đổi trả hàng lỗi: thống nhất 7 ngày cho cả Đổi hàng lỗi & Hoàn tiền")
    void testThoiHanDoiTra_7NgayThongNhat() throws Exception {
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        // Mốc 5 ngày sau hoàn thành: vẫn trong hạn 7 ngày -> cho phép cả Đổi hàng lỗi và Hoàn tiền
        LichSuTrangThaiDonHang logHoanThanh = lichSuTrangThaiDonHangRepositoryForRmaTest.save(LichSuTrangThaiDonHang.builder()
                .donHang(donHangHoanThanh)
                .trangThaiMoi(ttHoanThanh)
                .ghiChu("Hoàn thành test 5 ngày")
                .ngayChuyen(LocalDateTime.now().minusDays(5))
                .build());

        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("donHangInfo", allOf(
                        hasProperty("coTheHoanTien", is(true)),
                        hasProperty("coTheDoiHang", is(true))
                )));

        // Mốc 8 ngày sau hoàn thành: quá hạn 7 ngày -> chặn mở form
        logHoanThanh.setNgayChuyen(LocalDateTime.now().minusDays(8));
        lichSuTrangThaiDonHangRepositoryForRmaTest.saveAndFlush(logHoanThanh);

        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang()))
                .andExpect(flash().attribute("loiTruyCap", containsString("7 ngày")));
    }

    @Test
    @DisplayName("Chặn tự gửi bưu cục và đổi tại quầy; render chi tiết RMA không lỗi với Timeline; khách tự hủy ở CHO_XU_LY & bị chặn khi DANG_XU_LY")
    void testChanGuiBuuCuc_RenderChiTietKhongLoi_VaKhachTuHuyRma() throws Exception {
        // 1. Gửi với phương thức TU_GUI_BUU_CUC hoặc DOI_TAI_CUA_HANG -> đều bị từ chối
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("phuongThucGuiTra", "TU_GUI_BUU_CUC")
                        .param("lyDo", "Sản phẩm bị lỗi đường may")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Lỗi chỉ may"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attribute("loiNghiepVu", containsString("bưu cục")));

        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("phuongThucGuiTra", "DOI_TAI_CUA_HANG")
                        .param("lyDo", "Muốn mang ra quầy đổi hàng lỗi")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Lỗi chỉ may"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attribute("loiNghiepVu", containsString("thu hồi & giao đổi tận nơi")));

        // 2. Tạo RMA CHO_XU_LY hợp lệ (SHIPPER_LAY_HANG) -> redirect & render trang chi tiết không lỗi 500
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("nhomLyDo", "NHU_CAU_CA_NHAN")
                        .param("phuongThucGuiTra", "SHIPPER_LAY_HANG")
                        .param("lyDo", "Sản phẩm bị lỗi đường may cần đổi mới")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Nguyên tem mác"))
                .andExpect(status().is3xxRedirection());

        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);
        assertEquals("NHU_CAU_CA_NHAN", rma.getNhomLyDo());
        assertEquals("SHIPPER_LAY_HANG", rma.getPhuongThucGuiTra());

        // Kiểm tra render chi tiết RMA phía khách (kèm danhSachLichSu không rỗng -> không lỗi trắng màn hình)
        mockMvc.perform(get("/khach-hang/doi-tra/" + rma.getMaYeuCauRma())
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/chi-tiet"))
                .andExpect(content().string(containsString("Khách hàng gửi yêu cầu Đổi/Trả")))
                .andExpect(content().string(containsString(rma.getMaYeuCauRma())));

        // 3. Khách hủy yêu cầu khi đang CHO_XU_LY -> chuyển DA_HUY và mở khóa đơn hàng về HOAN_THANH
        mockMvc.perform(post("/khach-hang/doi-tra/" + rma.getMaYeuCauRma() + "/huy")
                        .cookie(cookieKhachA)
                        .param("lyDoHuy", "Mình giữ lại mặc không đổi nữa"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/doi-tra/" + rma.getMaYeuCauRma()))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        YeuCauDoiTra sauHuy = yeuCauDoiTraRepository.findById(rma.getId()).orElseThrow();
        assertEquals("DA_HUY", sauHuy.getTrangThai());
        DonHang dhSauHuy = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("HOAN_THANH", dhSauHuy.getTrangThaiDonHang().getMaTrangThai());

        List<LichSuTrangThaiDonHang> lichSu = lichSuTrangThaiDonHangRepositoryForRmaTest
                .layLichSuTheoDonHangIdAsc(donHangHoanThanh.getId()).stream()
                .filter(ls -> ls.getGhiChu() != null && ls.getGhiChu().contains(rma.getMaYeuCauRma()))
                .toList();
        assertTrue(lichSu.size() >= 2, "Phải ghi đầy đủ timeline TAO_RMA và KHACH_HUY trong lich_su_trang_thai_don_hang");

        mockMvc.perform(get("/khach-hang/doi-tra/" + sauHuy.getMaYeuCauRma())
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/chi-tiet"))
                .andExpect(content().string(containsString("Khách hàng tự hủy yêu cầu")))
                .andExpect(content().string(containsString(sauHuy.getMaYeuCauRma())));

        // 4. Khi phiếu đang DANG_XU_LY (kho đã nhận) -> chặn khách tự hủy
        sauHuy.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(sauHuy);

        mockMvc.perform(post("/khach-hang/doi-tra/" + sauHuy.getMaYeuCauRma() + "/huy")
                        .cookie(cookieKhachA))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("thongBaoLoi", containsString("Chỉ có thể hủy yêu cầu")));
    }

    @Test
    @DisplayName("TC18: Đơn hàng Combo 3 món - Đổi lẻ 1 món sang biến thể cùng sản phẩm cùng giá thành công")
    void testDoiTra_Combo3Mon_DoiLe1Mon_ThanhCong() throws Exception {
        long ts = System.currentTimeMillis();
        String comboToken = "COMBO-3M-DOI-" + ts;
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhCombo = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-CB3-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("599000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("599000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang mon1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: 3 Món Tiết Kiệm] Áo Polo Món 1")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(new BigDecimal("599000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("599000"))
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(bienTheMoi1.getId())
                .tenSanPham("[Gói Combo: 3 Món Tiết Kiệm] Áo Polo Món 2")
                .maSku(bienTheMoi1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: 3 Món Tiết Kiệm] Áo Polo Món 3")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        // Chỉ tick chọn món 1 để đổi size/màu lẻ sang bienTheMoi1 (cùng sản phẩm, cùng giá)
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Món 1 bị lỗi chỉ may, cần đổi mới")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Còn nguyên tem mác"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));

        List<YeuCauDoiTra> rmas = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(dhCombo.getId());
        assertEquals(1, rmas.size());
        assertEquals("DOI_HANG", rmas.get(0).getLoaiDoiTra());
        List<ChiTietSanPhamDoiTra> details = chiTietSanPhamDoiTraRepository.findByMaYeuCauDoiTraId(rmas.get(0).getId());
        assertEquals(1, details.size());
        assertEquals(mon1.getId(), details.get(0).getMaChiTietDonHangId());
        assertEquals(bienTheMoi1.getId(), details.get(0).getMaBienTheMoiId());
    }

    @Test
    @DisplayName("TC19: Đơn hàng Combo - Trộn Đổi hàng 1 món và Hoàn tiền 1 món trong cùng gói bị từ chối")
    void testDoiTra_Combo_TronDoiVaHoanTrongCungGoi_BaoLoi() throws Exception {
        long ts = System.currentTimeMillis();
        String comboToken = "COMBO-MIX-" + ts;
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhCombo = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-CBMIX-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("499000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("499000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());

        ChiTietDonHang mon1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Outfit] Áo Món 1")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(new BigDecimal("499000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("499000"))
                .build());

        ChiTietDonHang mon2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Outfit] Áo Món 2")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "HON_HOP")
                        .param("lyDo", "Đổi món 1 và hoàn tiền món 2")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank (VCB)")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[1].selected", "true")
                        .param("items[1].chiTietDonHangId", String.valueOf(mon2.getId()))
                        .param("items[1].soLuongTra", "1")
                        .param("items[1].loaiYeuCauItem", "TRA_HANG_HOAN_TIEN"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attributeExists("loiNghiepVu"))
                .andExpect(model().attribute("loiNghiepVu", containsString("không thể vừa đổi hàng món này vừa trả hàng hoàn tiền món khác")));
    }

    @Test
    @DisplayName("TC20: Đơn hàng Combo đã từng đổi lẻ 1 món -> Khóa Hoàn tiền trọn gói, vẫn cho đổi lẻ món còn lại")
    void testDoiTra_ComboDaDoiLe1Mon_KhoaHoanTienNhungChoDoiMonConLai() throws Exception {
        long ts = System.currentTimeMillis();
        String comboToken = "COMBO-LOCK-" + ts;
        TrangThaiDonHang ttDaDoi = trangThaiDonHangRepository.findByMaTrangThai("DA_DOI_HANG")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("DA_DOI_HANG").tenTrangThai("Đã đổi hàng").maMauHex("#0EA5E9").build()));

        DonHang dhCombo = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-CBLCK-" + ts)
                .khachHang(khachHangA)
                .trangThaiDonHang(ttDaDoi)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("499000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("499000"))
                .tenNguoiNhan("Nguyễn Văn Test RMA A")
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hà Nội")
                .ngayTao(LocalDateTime.now().minusDays(2))
                .build());

        ChiTietDonHang mon1 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Bộ Đôi] Áo Món 1")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(new BigDecimal("499000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("499000"))
                .build());

        ChiTietDonHang mon2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhCombo.getId())
                .maBienTheId(chiTiet1.getMaBienTheId())
                .tenSanPham("[Gói Combo: Bộ Đôi] Áo Món 2")
                .maSku(chiTiet1.getMaSku())
                .nhomComboToken(comboToken)
                .donGia(BigDecimal.ZERO)
                .soLuong(1)
                .thanhTien(BigDecimal.ZERO)
                .build());

        // Giả lập món 1 đã hoàn tất 1 phiếu RMA ĐỔI HÀNG trước đó
        YeuCauDoiTra rmaTruoc = yeuCauDoiTraRepository.save(YeuCauDoiTra.builder()
                .maYeuCauRma("RMA-OLD-" + ts)
                .maDonHangId(dhCombo.getId())
                .maKhachHangId(khachHangA.getId())
                .loaiDoiTra("DOI_HANG")
                .trangThai("HOAN_THANH")
                .lyDo("Đổi size món 1")
                .ngayTao(LocalDateTime.now().minusDays(1))
                .build());
        chiTietSanPhamDoiTraRepository.save(ChiTietSanPhamDoiTra.builder()
                .maYeuCauDoiTraId(rmaTruoc.getId())
                .maChiTietDonHangId(mon1.getId())
                .maBienTheMoiId(bienTheMoi1.getId())
                .soLuongTra(1)
                .loaiYeuCauItem("DOI_HANG")
                .tinhTrangSanPham("Đổi size")
                .build());

        // 1. Mở form GET: hiển thị bình thường, đánh dấu khóa hoàn tiền gói combo
        mockMvc.perform(get("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(content().string(containsString("không áp dụng Trả hàng &amp; Hoàn tiền trọn gói")));

        // 2. Gửi yêu cầu Trả hàng & Hoàn tiền cho món 2 -> Bị chặn vì gói Combo đã từng đổi lẻ món 1
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Muốn hoàn tiền món 2 bị lỗi")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank (VCB)")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN A")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon2.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "TRA_HANG_HOAN_TIEN"))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(model().attribute("loiNghiepVu", containsString("không còn đủ điều kiện Trả hàng & Hoàn tiền trọn gói")));

        // 3. Gửi yêu cầu Đổi hàng lẻ cho món 2 -> Thành công
        mockMvc.perform(post("/khach-hang/don-hang/" + dhCombo.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhCombo.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Đổi tiếp món 2 bị lỗi trong gói")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(mon2.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"))
                .andExpect(flash().attributeExists("thongBaoThanhCong"));
    }

    @Test
    @DisplayName("Chặn đổi/trả online đối với đơn hàng mua trực tiếp tại quầy (TAI_QUAY)")
    void testChanDoiTraOnline_VoiDonHangMuaTaiQuay() throws Exception {
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        DonHang dhTaiQuay = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-POS-TEST-" + System.nanoTime())
                .khachHang(khachHangA)
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .tenNguoiNhan(khachHangA.getHoTen())
                .soDienThoaiNhan(khachHangA.getSoDienThoai())
                .diaChiGiaoHang("Mua và nhận hàng trực tiếp tại quầy SIMPLAIN STORE")
                .tongTienHang(new BigDecimal("250000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("250000"))
                .loaiDonHang("TAI_QUAY")
                .ngayTao(LocalDateTime.now())
                .build());

        ChiTietDonHang ctTaiQuay = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhTaiQuay.getId())
                .maBienTheId(bienTheCu.getId())
                .tenSanPham("Áo Thun Mua Tại Quầy")
                .maSku(bienTheCu.getMaSku())
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .build());

        // 1. Trang chi tiết đơn hàng báo không cho đổi/trả online
        mockMvc.perform(get("/khach-hang/don-hang/" + dhTaiQuay.getMaDonHang())
                        .cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("donHangDto", hasProperty("coTheDoiTra", is(false))))
                .andExpect(content().string(containsString("Đổi / Trả tại quầy")))
                .andExpect(content().string(containsString("không hỗ trợ đổi/trả online")));

        // 2. Truy cập trực tiếp form đổi/trả online -> chuyển hướng về chi tiết đơn và báo mang ra quầy
        mockMvc.perform(get("/khach-hang/don-hang/" + dhTaiQuay.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + dhTaiQuay.getMaDonHang()))
                .andExpect(flash().attribute("loiTruyCap", containsString("tại quầy")));

        // 3. Cố tình gửi POST yêu cầu đổi/trả online -> bị chặn và không tạo bản ghi RMA
        long countBefore = yeuCauDoiTraRepository.count();
        mockMvc.perform(post("/khach-hang/don-hang/" + dhTaiQuay.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", dhTaiQuay.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Thử gửi đổi trả online cho đơn tại quầy")
                        .param("hinhAnhMinhChung", "/uploads/rma/test-loi.jpg")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(ctTaiQuay.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId()))
                        .param("items[0].tinhTrangSanPham", "Còn mới nguyên"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang/" + dhTaiQuay.getMaDonHang()))
                .andExpect(flash().attribute("loiTruyCap", containsString("tại quầy")));

        assertEquals(countBefore, yeuCauDoiTraRepository.count());
    }

    @Test
    @DisplayName("Đơn 2 SP: gửi đổi trả 1 SP vẫn hiện nút đổi trả & gửi tiếp SP còn lại; hiển thị đủ 2 bill ở cả Admin và Khách")
    void testDon2Sp_DoiTraTiepSpConLai_VaHienThiDu2BienLai() throws Exception {
        // Điều chỉnh đơn thành 2 dòng sản phẩm riêng biệt (chiTiet1 SL 1, ctSp2 SL 1)
        chiTiet1.setSoLuong(1);
        chiTiet1.setThanhTien(new BigDecimal("250000"));
        chiTietDonHangRepository.saveAndFlush(chiTiet1);

        ChiTietDonHang ctSp2 = chiTietDonHangRepository.saveAndFlush(ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId())
                .maBienTheId(bienTheCu.getId())
                .tenSanPham("Quần Kaki Simplain Slim")
                .maSku(bienTheCu.getMaSku())
                .donGia(new BigDecimal("250000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("250000"))
                .build());

        // 1. Gửi yêu cầu đổi trả SP 1 -> đơn chuyển DANG_DOI_TRA
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "DOI_HANG")
                        .param("lyDo", "Đổi SP 1 bị lỗi đường may")
                        .param("hinhAnhMinhChung", "/uploads/rma/sp1.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(chiTiet1.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "DOI_HANG")
                        .param("items[0].maBienTheMoiId", String.valueOf(bienTheMoi1.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"));

        // 2. Trang danh sách đơn & chi tiết đơn VẪN hiển thị nút đổi trả cho SP còn lại
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")));

        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("donHangDto", hasProperty("coTheDoiTra", is(true))))
                .andExpect(content().string(containsString("Yêu cầu đổi trả")));

        // 3. Mở form đổi trả tiếp: SP 1 bị khóa (daDoiTraHet=true), SP 2 vẫn chọn được
        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra").cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(view().name("khach-hang/doi-tra/tao-yeu-cau"))
                .andExpect(content().string(containsString("Đã gửi / hoàn tất đổi trả")));

        // 4. Gửi yêu cầu đổi trả cho SP 2 -> thành công!
        mockMvc.perform(post("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang() + "/doi-tra")
                        .cookie(cookieKhachA)
                        .param("maDonHang", donHangHoanThanh.getMaDonHang())
                        .param("loaiDoiTra", "TRA_HANG_HOAN_TIEN")
                        .param("lyDo", "Trả SP 2 không vừa")
                        .param("hinhAnhMinhChung", "/uploads/rma/sp2.jpg")
                        .param("tenNguoiNhan", "Nguyễn Văn Test RMA A")
                        .param("soDienThoaiNhan", khachHangA.getSoDienThoai())
                        .param("diaChiNhanHang", "123 Phố Huế, Hà Nội")
                        .param("tenNganHang", "Vietcombank")
                        .param("soTaiKhoan", "0123456789")
                        .param("tenChuTaiKhoan", "NGUYEN VAN TEST")
                        .param("items[0].selected", "true")
                        .param("items[0].chiTietDonHangId", String.valueOf(ctSp2.getId()))
                        .param("items[0].soLuongTra", "1")
                        .param("items[0].loaiYeuCauItem", "TRA_HANG_HOAN_TIEN"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/khach-hang/doi-tra/RMA-*"));

        // 5. Khi cả 2 SP đều đã có yêu cầu đổi/trả -> nút đổi trả bị ẩn/khóa
        mockMvc.perform(get("/khach-hang/don-hang/" + donHangHoanThanh.getMaDonHang()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("donHangDto", hasProperty("coTheDoiTra", is(false))));

        // 6. Kiểm tra hiển thị đủ 2 ảnh biên lai trên cả màn Admin và Khách hàng
        YeuCauDoiTra rma2Bill = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);
        rma2Bill.themHinhAnhBill("/uploads/bills/render-bill-1.jpg");
        rma2Bill.themHinhAnhBill("/uploads/bills/render-bill-2.jpg");
        yeuCauDoiTraRepository.saveAndFlush(rma2Bill);

        mockMvc.perform(get("/khach-hang/doi-tra/" + rma2Bill.getMaYeuCauRma()).cookie(cookieKhachA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/uploads/bills/render-bill-1.jpg")))
                .andExpect(content().string(containsString("/uploads/bills/render-bill-2.jpg")));

        mockMvc.perform(get("/admin/doi-tra/chi-tiet/" + rma2Bill.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/uploads/bills/render-bill-1.jpg")))
                .andExpect(content().string(containsString("/uploads/bills/render-bill-2.jpg")))
                .andExpect(content().string(containsString("Đã có 2 bill")));
    }
}
