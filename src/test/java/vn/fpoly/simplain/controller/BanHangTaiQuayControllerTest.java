package vn.fpoly.simplain.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tự động tích hợp cho Chức năng Bán hàng trực tiếp tại quầy (POS).
 * 1. Khởi tạo và quản lý đa tab Hóa đơn chờ (Multi-tab POS bills).
 * 2. Thêm mặt hàng vào giỏ hàng tại quầy và cập nhật số lượng.
 * 3. Tìm kiếm biến thể sản phẩm theo SKU / Barcode.
 * 4. Thanh toán tại quầy: trừ tồn kho thật, hoàn thành đơn ngay lập tức,
 *    ghi log trạng thái, lưu giao dịch thanh toán và tính toán tiền thừa trả khách.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Tích hợp Bán hàng trực tiếp tại quầy (POS)")
class BanHangTaiQuayControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private PhuongThucThanhToanRepository phuongThucThanhToanRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private HoaDonChoRepository hoaDonChoRepository;

    @Autowired
    private ChiTietHoaDonChoRepository chiTietHoaDonChoRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private HoSoHoiVienRepository hoSoHoiVienRepository;

    private BienTheSanPham bienTheTest;
    private PhuongThucThanhToan ptttTienMat;

    // Thu ngân test có quyền BAN_HANG_POS để qua kiểm tra phân quyền API thanh toán
    @Autowired private VaiTroRepository vaiTroRepositoryPos;
    @Autowired private VaiTroQuyenHanRepository vaiTroQuyenHanRepositoryPos;
    @Autowired private NhanVienRepository nhanVienRepositoryPos;
    private org.springframework.mock.web.MockHttpSession sessionCa;

    private static org.springframework.mock.web.MockHttpSession taoSessionPos(
            VaiTroRepository vaiTroRepo, VaiTroQuyenHanRepository quyenRepo, NhanVienRepository nvRepo) {
        String h = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        VaiTro vt = vaiTroRepo.saveAndFlush(VaiTro.builder()
                .maVaiTro("VT_TEST_POS_" + h)
                .tenVaiTro("Thu ngân test POS " + h)
                .trangThai(1)
                .build());
        quyenRepo.saveAndFlush(VaiTroQuyenHan.builder()
                .maVaiTroId(vt.getId())
                .maQuyen("BAN_HANG_POS")
                .build());
        NhanVien nv = nvRepo.saveAndFlush(NhanVien.builder()
                .maNhanVien("NV-TEST-POS-" + h)
                .hoTen("Nhân viên test POS " + h)
                .tenDangNhap("nv_test_pos_" + h.toLowerCase())
                .matKhauHash("khong-dung-de-dang-nhap")
                .email("nv_test_pos_" + h.toLowerCase() + "@test.simplain.vn")
                .vaiTro(vt)
                .trangThai(1)
                .ngayTao(java.time.LocalDateTime.now())
                .build());
        org.springframework.mock.web.MockHttpSession s = new org.springframework.mock.web.MockHttpSession();
        XacThucNhanVienResponse xt = new XacThucNhanVienResponse();
        xt.setId(nv.getId());
        xt.setMaNhanVien(nv.getMaNhanVien());
        xt.setHoTen(nv.getHoTen());
        xt.setTenDangNhap(nv.getTenDangNhap());
        xt.setMaVaiTro(vt.getMaVaiTro());
        s.setAttribute("nhanVienHienTai", xt);
        return s;
    }

    @BeforeEach
    void setUp() {
        sessionCa = taoSessionPos(vaiTroRepositoryPos, vaiTroQuyenHanRepositoryPos, nhanVienRepositoryPos);

        // Đảm bảo có phương thức thanh toán TIEN_MAT
        ptttTienMat = phuongThucThanhToanRepository.findByMaPhuongThucIgnoreCase("TIEN_MAT")
                .orElseGet(() -> phuongThucThanhToanRepository.save(PhuongThucThanhToan.builder()
                        .maPhuongThuc("TIEN_MAT")
                        .tenPhuongThuc("Tiền mặt tại quầy")
                        .laTrucTuyen(false)
                        .kichHoat(true)
                        .build()));

        // Đảm bảo có trạng thái HOAN_THANH
        trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                        .maTrangThai("HOAN_THANH")
                        .tenTrangThai("Hoàn thành")
                        .build()));

        // Chuẩn bị biến thể test có tồn kho 50 cái
        bienTheTest = bienTheSanPhamRepository.findAll().stream()
                .filter(b -> b.getId() != null)
                .findFirst()
                .orElseGet(() -> bienTheSanPhamRepository.save(BienTheSanPham.builder()
                        .maSanPhamId(1L)
                        .maMauSacId(1L)
                        .maKichThuocId(1L)
                        .maSku("SPCT-POS-" + System.currentTimeMillis())
                        .giaBan(new BigDecimal("250000"))
                        .giaGoc(new BigDecimal("300000"))
                        .soLuong(50)
                        .kichHoat(true)
                        .build()));

        bienTheTest.setSoLuong(50);
        bienTheTest.setGiaBan(new BigDecimal("250000"));
        bienTheSanPhamRepository.save(bienTheTest);
    }

    @Test
    @DisplayName("TC1: Hiển thị giao diện màn hình bán hàng tại quầy (POS) kèm ID PTTT động từ DB")
    void testHienThiManHinhPos() throws Exception {
        mockMvc.perform(get("/admin/ban-hang-tai-quay"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/ban-hang-tai-quay/index"))
                .andExpect(model().attributeExists("dsHoaDonCho", "dsPttt", "ptttTienMatId", "menuActive"))
                .andExpect(model().attribute("ptttTienMatId", is(ptttTienMat.getId())))
                .andExpect(content().string(containsString("data-pttt-id=\"" + ptttTienMat.getId() + "\"")))
                .andExpect(content().string(not(containsString("? 226 : 227"))));
    }

    @Test
    @DisplayName("TC2: API lấy danh sách hóa đơn chờ tự động tạo tab đầu tiên nếu chưa có")
    void testLayDanhSachHoaDonCho_TuDongTaoTab() throws Exception {
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/hoa-don-cho"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].maHoaDon", notNullValue()));
    }

    @Test
    @DisplayName("TC3: Thêm mặt hàng vào tab hóa đơn chờ, kiểm tra tồn kho và thành tiền")
    void testThemMatHangVaoHoaDonCho() throws Exception {
        // 1. Tạo tab mới
        String resTabStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn().getResponse().getContentAsString();

        Long hdcId = objectMapper.readTree(resTabStr).get("id").asLong();

        // 2. Thêm 2 sản phẩm vào tab
        PosThemMatHangRequest themReq = PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdcId)
                .maBienTheId(bienTheTest.getId())
                .soLuong(2)
                .build();

        String resThemStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(themReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tongSoLuong", is(2)))
                .andExpect(jsonPath("$.danhSachMatHang", hasSize(1)))
                .andExpect(jsonPath("$.danhSachMatHang[0].soLuong", is(2)))
                .andReturn().getResponse().getContentAsString();

        assertEquals(500000.0, objectMapper.readTree(resThemStr).get("danhSachMatHang").get(0).get("thanhTien").asDouble());

        // 3. Đóng tab
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC4: Thanh toán tại quầy thành công: Tạo đơn hàng hoàn thành, trừ tồn kho và tính tiền thừa chuẩn xác")
    void testThanhToanTaiQuay_ThanhCongVaTruKho() throws Exception {
        int tonKhoTruoc = bienTheTest.getSoLuong(); // 50

        // 1. Tạo tab hóa đơn
        String resTabStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId = objectMapper.readTree(resTabStr).get("id").asLong();

        // 2. Thêm 3 sản phẩm vào hóa đơn (Đơn giá 250k -> Tổng 750k)
        PosThemMatHangRequest themReq = PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdcId)
                .maBienTheId(bienTheTest.getId())
                .soLuong(3)
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(themReq)))
                .andExpect(status().isOk());

        // 3. Thực hiện thanh toán: Client gửi tienGiamGia = 50k nhưng KHÔNG có maVoucher -> server bỏ qua giảm giá tùy ý!
        // Tổng tiền hàng 750k -> Khách cần trả đủ 750k. Khách đưa 1.000.000đ -> Tiền thối 250.000đ
        PosThanhToanRequest ttReq = PosThanhToanRequest.builder()
                .maHoaDonChoId(hdcId)
                .tenKhachHang("Anh Hoàng Bán Lẻ")
                .soDienThoaiKhach("0977889900")
                .maPhuongThucId(ptttTienMat.getId())
                .tienGiamGia(new BigDecimal("50000"))
                .tienKhachDua(new BigDecimal("1000000"))
                .ghiChu("Khách mua trực tiếp tại quầy")
                .build();

        String resCheckoutStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ttReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.loaiDonHang", is("TAI_QUAY")))
                .andReturn().getResponse().getContentAsString();

        com.fasterxml.jackson.databind.JsonNode resJson = objectMapper.readTree(resCheckoutStr);
        assertEquals(750000.0, resJson.get("tongTienHang").asDouble());
        assertEquals(0.0, resJson.get("tienGiamGia").asDouble(), "Không có voucher hợp lệ thì server phải bỏ qua tienGiamGia từ client");
        assertEquals(750000.0, resJson.get("tongThanhToan").asDouble());
        assertEquals(1000000.0, resJson.get("tienKhachDua").asDouble());
        assertEquals(250000.0, resJson.get("tienThuaTraKhach").asDouble());

        Long donHangId = resJson.get("donHangId").asLong();

        // 4. Kiểm tra DonHang trong Database
        DonHang dhDb = donHangRepository.findById(donHangId).orElseThrow();
        assertEquals("TAI_QUAY", dhDb.getLoaiDonHang());
        assertEquals("HOAN_THANH", dhDb.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(0, new BigDecimal("750000").compareTo(dhDb.getTongThanhToan()));
        assertEquals(0, new BigDecimal("1000000").compareTo(dhDb.getTienKhachDua()));
        assertEquals(0, new BigDecimal("250000").compareTo(dhDb.getTienThuaTraKhach()));

        // 5. Kiểm tra Tồn kho đã được trừ đúng 3 cái
        BienTheSanPham btSau = bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow();
        assertEquals(tonKhoTruoc - 3, btSau.getSoLuong(), "Tồn kho phải được trừ đúng 3 sản phẩm sau khi bán tại quầy");

        // 6. Kiểm tra Hóa đơn chờ đã được dọn dẹp sau khi thanh toán
        assertFalse(hoaDonChoRepository.findById(hdcId).isPresent(), "Tab hóa đơn chờ phải được xóa sau khi thanh toán");
    }

    @Test
    @DisplayName("TC5: Chặn thanh toán tiền mặt khi tiền khách đưa nhỏ hơn tổng tiền phải trả")
    void testThanhToan_TienKhachDuaKhongDu_BiChan() throws Exception {
        // Tạo tab và thêm 1 sản phẩm (250k)
        String resTabStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId = objectMapper.readTree(resTabStr).get("id").asLong();

        PosThemMatHangRequest themReq = PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdcId)
                .maBienTheId(bienTheTest.getId())
                .soLuong(1)
                .build();
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(themReq)));

        // Cố tình đưa 100k khi tổng là 250k
        PosThanhToanRequest ttReq = PosThanhToanRequest.builder()
                .maHoaDonChoId(hdcId)
                .maPhuongThucId(ptttTienMat.getId())
                .tienKhachDua(new BigDecimal("100000"))
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ttReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.message", containsString("chưa đủ")));

        // Cleanup tab
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
    }

    @Test
    @DisplayName("TC6: Thanh toán tại quầy tự động lưu khách hàng, tích điểm Loyalty và trừ điểm khi dùng Coolcash")
    void testThanhToan_LuuKhachHangVaDungDiemLoyalty() throws Exception {
        String sdtTest = "0966" + (System.currentTimeMillis() % 1000000);
        String tenKhTest = "Khách Test Loyalty";

        // Bước 1: Khách mới mua hàng tại quầy lần đầu -> Hệ thống tự động tạo KhachHang và HoSoHoiVien
        String resTab1Str = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId1 = objectMapper.readTree(resTab1Str).get("id").asLong();

        PosThemMatHangRequest themReq1 = PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdcId1)
                .maBienTheId(bienTheTest.getId())
                .soLuong(1)
                .build();
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(themReq1)))
                .andExpect(status().isOk());

        PosThanhToanRequest ttReq1 = PosThanhToanRequest.builder()
                .maHoaDonChoId(hdcId1)
                .tenKhachHang(tenKhTest)
                .soDienThoaiKhach(sdtTest)
                .maPhuongThucId(ptttTienMat.getId())
                .tienKhachDua(new BigDecimal("250000"))
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ttReq1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // Kiểm tra khách hàng đã được lưu tự động
        KhachHang khDb = khachHangRepository.findBySoDienThoai(sdtTest).orElseThrow();
        assertEquals(tenKhTest, khDb.getHoTen());

        // Kiểm tra API lấy thông tin điểm hội viên
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/khach-hang/" + khDb.getId() + "/diem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maKhachHangId", is(khDb.getId().intValue())))
                .andExpect(jsonPath("$.tenHang", notNullValue()));

        // Bước 2: Nạp thêm 50,000 điểm cho khách để test áp dụng giảm giá điểm tích lũy
        HoSoHoiVien hs = hoSoHoiVienRepository.findByMaKhachHangId(khDb.getId()).orElseThrow();
        hs.setSoDuCoolcash(new BigDecimal("50000"));
        hoSoHoiVienRepository.save(hs);

        // Bước 3: Mua đơn thứ 2, dùng 20,000 điểm Coolcash để giảm trừ
        String resTab2Str = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId2 = objectMapper.readTree(resTab2Str).get("id").asLong();

        PosThemMatHangRequest themReq2 = PosThemMatHangRequest.builder()
                .maHoaDonChoId(hdcId2)
                .maBienTheId(bienTheTest.getId())
                .soLuong(1)
                .build();
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(themReq2)))
                .andExpect(status().isOk());

        PosThanhToanRequest ttReq2 = PosThanhToanRequest.builder()
                .maHoaDonChoId(hdcId2)
                .maKhachHangId(khDb.getId())
                .tenKhachHang(tenKhTest)
                .soDienThoaiKhach(sdtTest)
                .maPhuongThucId(ptttTienMat.getId())
                .tienCoolcashDung(new BigDecimal("20000"))
                .tienKhachDua(new BigDecimal("230000")) // 250k - 20k = 230k
                .build();

        String resCheckout2 = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ttReq2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andReturn().getResponse().getContentAsString();

        com.fasterxml.jackson.databind.JsonNode json2 = objectMapper.readTree(resCheckout2);
        assertEquals(250000.0, json2.get("tongTienHang").asDouble());
        assertEquals(20000.0, json2.get("tienCoolcashDung").asDouble());
        assertEquals(230000.0, json2.get("tongThanhToan").asDouble());
        assertEquals(0.0, json2.get("tienThuaTraKhach").asDouble());

        // Kiểm tra số dư điểm trong DB đã trừ 20,000 điểm và cộng điểm tích mới
        HoSoHoiVien hsSau = hoSoHoiVienRepository.findByMaKhachHangId(khDb.getId()).orElseThrow();
        assertTrue(hsSau.getSoDuCoolcash().compareTo(new BigDecimal("30000")) >= 0,
                "Số dư phải còn ít nhất 30,000 điểm (50k - 20k + điểm tích mới)");
    }

    @Test
    @DisplayName("TC7: Tìm kiếm khách hàng bằng số điện thoại (hỗ trợ cả định dạng có dấu cách) và tìm ngay sau khi tạo nhanh")
    void testTimKiemKhachHang_TheoSoDienThoaiVaTaoNhanh() throws Exception {
        String sdtGoc = String.format("0355%06d", (System.currentTimeMillis() % 1000000));
        String sdtCoDauCach = sdtGoc.substring(0, 4) + " " + sdtGoc.substring(4);
        String tenKh = "Khách Hàng Tìm Kiếm Test";

        // 1. Tạo nhanh khách hàng tại quầy với số điện thoại có dấu cách
        PosTaoKhachHangNhanhRequest taoReq = PosTaoKhachHangNhanhRequest.builder()
                .hoTen(tenKh)
                .soDienThoai(sdtCoDauCach)
                .email("")
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taoReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.hoTen", is(tenKh)));

        // 2. Tìm kiếm bằng số điện thoại liền mạch (không dấu cách)
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/khach-hang?q=" + sdtGoc))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].hoTen", is(tenKh)));

        // 3. Tìm kiếm bằng số điện thoại có dấu cách
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/khach-hang?q=" + sdtCoDauCach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].hoTen", is(tenKh)));

        // 4. Tìm kiếm bằng tên khách hàng
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/khach-hang?q=" + tenKh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].hoTen", is(tenKh)));
    }

    @Test
    @DisplayName("TC8: Báo lỗi khi tạo khách hàng với số điện thoại sai định dạng (không đủ 10 số hoặc sai đầu số)")
    void testTaoKhachHang_SaiDinhDangSoDienThoai() throws Exception {
        // Test SĐT không đủ 10 chữ số
        PosTaoKhachHangNhanhRequest reqNgan = PosTaoKhachHangNhanhRequest.builder()
                .hoTen("Khách SĐT Ngắn")
                .soDienThoai("0912345")
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqNgan)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error", containsString("không đúng định dạng")));

        // Test SĐT sai đầu số mạng Việt Nam (ví dụ 012...)
        PosTaoKhachHangNhanhRequest reqDauSoSai = PosTaoKhachHangNhanhRequest.builder()
                .hoTen("Khách Sai Đầu Số")
                .soDienThoai("0123456789")
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqDauSoSai)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error", containsString("không đúng định dạng")));
    }

    @Test
    @DisplayName("TC9: Validate chuyên nghiệp không cho trùng số điện thoại đã có trong hệ thống và báo lỗi kèm thông tin khách cũ")
    void testTaoKhachHang_BaoLoiTrungSoDienThoai() throws Exception {
        String sdtTonTai = String.format("0988%06d", (System.currentTimeMillis() % 1000000));
        String tenKhCu = "Khách Hàng Đã Đăng Ký";

        // 1. Tạo trước khách hàng đầu tiên
        PosTaoKhachHangNhanhRequest req1 = PosTaoKhachHangNhanhRequest.builder()
                .hoTen(tenKhCu)
                .soDienThoai(sdtTonTai)
                .build();

        String resKh1 = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn().getResponse().getContentAsString();

        Long khCuId = objectMapper.readTree(resKh1).get("id").asLong();

        // 2. Thử tạo khách hàng thứ hai với CÙNG SỐ ĐIỆN THOẠI (kể cả có thêm khoảng trắng hoặc tiền tố +84)
        String sdtCoKhoangTrang = "+84 " + sdtTonTai.substring(1, 4) + " " + sdtTonTai.substring(4);
        PosTaoKhachHangNhanhRequest req2 = PosTaoKhachHangNhanhRequest.builder()
                .hoTen("Khách Hàng Thứ Hai Cố Tình Trùng")
                .soDienThoai(sdtCoKhoangTrang)
                .build();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.trungSoDienThoai", is(true)))
                .andExpect(jsonPath("$.khachHangTonTai.id", is(khCuId.intValue())))
                .andExpect(jsonPath("$.khachHangTonTai.hoTen", is(tenKhCu)))
                .andExpect(jsonPath("$.error", containsString(sdtTonTai)))
                .andExpect(jsonPath("$.error", containsString(tenKhCu)));
    }

    @Test
    @DisplayName("TC10: Hóa đơn chờ tự cập nhật theo giá bán mới nhất và chặn biến thể đã ngừng kinh doanh khi thanh toán")
    void testHoaDonCho_CapNhatGiaMoiVaChanBienTheNgungBan() throws Exception {
        String resTabStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId = objectMapper.readTree(resTabStr).get("id").asLong();

        // Thêm 2 sản phẩm khi giá đang 250k
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThemMatHangRequest.builder()
                                .maHoaDonChoId(hdcId).maBienTheId(bienTheTest.getId()).soLuong(2).build())))
                .andExpect(status().isOk());

        try {
            // Admin tắt bán biến thể sau khi đã thêm vào hóa đơn chờ -> thanh toán phải bị chặn
            bienTheTest.setKichHoat(false);
            bienTheSanPhamRepository.save(bienTheTest);

            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                    .maHoaDonChoId(hdcId).maPhuongThucId(ptttTienMat.getId())
                                    .tienKhachDua(new BigDecimal("1000000")).build())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("ngừng kinh doanh")));

            // Admin bật lại và tăng giá lên 300k -> thanh toán phải tính theo giá 300k x 2 = 600k
            bienTheTest.setKichHoat(true);
            bienTheTest.setGiaBan(new BigDecimal("300000"));
            bienTheSanPhamRepository.save(bienTheTest);

            String resPay = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                    .maHoaDonChoId(hdcId).maPhuongThucId(ptttTienMat.getId())
                                    .tienKhachDua(new BigDecimal("600000")).build())))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(resPay);
            assertEquals(600000.0, json.get("tongTienHang").asDouble());
            assertEquals(600000.0, json.get("tongThanhToan").asDouble());
            assertEquals(300000.0, json.get("danhSachMatHang").get(0).get("donGia").asDouble());
        } finally {
            bienTheTest.setKichHoat(true);
            bienTheTest.setGiaBan(new BigDecimal("250000"));
            bienTheSanPhamRepository.save(bienTheTest);
        }
    }

    @Test
    @DisplayName("TC11: Đơn POS nhận tại quầy của hội viên hiển thị đúng hạng thành viên, số dư Coolcash; từ chối GIAO_HANG")
    void testDonPosGiaoHang_HienThiHangVaDiemHoiVien() throws Exception {
        String sdt = String.format("0933%06d", (System.currentTimeMillis() % 1000000));
        String resKh = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/khach-hang/tao-nhanh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosTaoKhachHangNhanhRequest.builder()
                                .hoTen("Khách Giao Hàng Hội Viên").soDienThoai(sdt).build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long khId = objectMapper.readTree(resKh).get("id").asLong();

        HoSoHoiVien hs = hoSoHoiVienRepository.findByMaKhachHangId(khId).orElseThrow();
        hs.setSoDuCoolcash(new BigDecimal("40000"));
        hoSoHoiVienRepository.save(hs);

        String resTabStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long hdcId = objectMapper.readTree(resTabStr).get("id").asLong();

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThemMatHangRequest.builder()
                                .maHoaDonChoId(hdcId).maBienTheId(bienTheTest.getId()).soLuong(1).build())))
                .andExpect(status().isOk());

        // Chặn hình thức GIAO_HANG ở backend POS (chỉ nhận tại quầy)
        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId)
                                .maKhachHangId(khId)
                                .maPhuongThucId(ptttTienMat.getId())
                                .hinhThucNhanHang("GIAO_HANG")
                                .tinhThanh("Hà Nội")
                                .diaChiGiaoHang("100 Cầu Giấy")
                                .tienCoolcashDung(new BigDecimal("10000"))
                                .tienKhachDua(new BigDecimal("300000"))
                                .build())))
                .andExpect(status().isBadRequest());

        String resPay = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan").session(sessionCa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PosThanhToanRequest.builder()
                                .maHoaDonChoId(hdcId)
                                .maKhachHangId(khId)
                                .maPhuongThucId(ptttTienMat.getId())
                                .hinhThucNhanHang("NHAN_TAI_QUAY")
                                .tienCoolcashDung(new BigDecimal("10000"))
                                .tienKhachDua(new BigDecimal("300000"))
                                .build())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        com.fasterxml.jackson.databind.JsonNode json = objectMapper.readTree(resPay);
        assertNotEquals("Khách lẻ", json.get("tenHangThanhVien").asText(), "Đơn POS của hội viên không được hiện hạng Khách lẻ");
        assertTrue(json.get("soDuCoolcashConLai").asDouble() >= 30000.0,
                "Sau khi dùng 10k điểm (và có thể được cộng hoàn tiền đơn mới), số dư phải >= 30.000đ");
    }

    private int tonKhoHienTai() {
        return bienTheSanPhamRepository.findById(bienTheTest.getId()).orElseThrow().getSoLuong();
    }

    @Test
    @DisplayName("TC12: Bán tại quầy trừ kho ngay khi thêm vào giỏ, hoàn kho khi giảm số lượng, bỏ khỏi giỏ hoặc hủy hóa đơn chờ")
    void testTruKhoNgayKhiThemVaoGio() throws Exception {
        int tonBanDau = tonKhoHienTai(); // 50
        Long hdcId = objectMapper.readTree(mockMvc.perform(post("/admin/ban-hang-tai-quay/api/hoa-don-cho/tao"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        try {
            String res = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosThemMatHangRequest.builder()
                                    .maHoaDonChoId(hdcId).maBienTheId(bienTheTest.getId()).soLuong(3).build())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.maHoaDon", startsWith("HDQ-")))
                    .andReturn().getResponse().getContentAsString();
            assertEquals(tonBanDau - 3, tonKhoHienTai(), "Thêm 3 vào giỏ phải trừ kho 3 ngay");
            Long chiTietId = objectMapper.readTree(res).get("danhSachMatHang").get(0).get("id").asLong();

            // Tăng lên 5 -> trừ thêm 2; giảm còn 1 -> hoàn 4
            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/cap-nhat-so-luong")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosCapNhatSoLuongRequest.builder()
                                    .maChiTietId(chiTietId).soLuong(5).build())))
                    .andExpect(status().isOk());
            assertEquals(tonBanDau - 5, tonKhoHienTai());
            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/cap-nhat-so-luong")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosCapNhatSoLuongRequest.builder()
                                    .maChiTietId(chiTietId).soLuong(1).build())))
                    .andExpect(status().isOk());
            assertEquals(tonBanDau - 1, tonKhoHienTai());

            // Không cho đặt vượt quá số đang giữ + số còn trong kho
            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/cap-nhat-so-luong")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosCapNhatSoLuongRequest.builder()
                                    .maChiTietId(chiTietId).soLuong(tonBanDau + 1).build())))
                    .andExpect(status().is4xxClientError());
            assertEquals(tonBanDau - 1, tonKhoHienTai());

            // Bỏ khỏi giỏ -> hoàn kho
            mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/chi-tiet/" + chiTietId)).andExpect(status().isOk());
            assertEquals(tonBanDau, tonKhoHienTai(), "Bỏ khỏi giỏ phải trả lại kho");

            // Thêm 4 rồi hủy hóa đơn chờ -> hoàn kho
            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/them-mat-hang")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(PosThemMatHangRequest.builder()
                                    .maHoaDonChoId(hdcId).maBienTheId(bienTheTest.getId()).soLuong(4).build())))
                    .andExpect(status().isOk());
            assertEquals(tonBanDau - 4, tonKhoHienTai());
        } finally {
            mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId)).andExpect(status().isOk());
        }
        assertEquals(tonBanDau, tonKhoHienTai(), "Hủy hóa đơn chờ phải trả lại kho");
    }

    @Test
    @DisplayName("TC13: API tìm sản phẩm POS hỗ trợ lọc màu/size/tồn kho")
    void testApiSanPhamPosLocMauSizeTonKho() throws Exception {
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/san-pham")
                        .param("q", bienTheTest.getMaSku())
                        .param("maMauSacId", String.valueOf(bienTheTest.getMaMauSacId()))
                        .param("maKichThuocId", String.valueOf(bienTheTest.getMaKichThuocId()))
                        .param("tonKho", "CON_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].maBienTheId", hasItem(bienTheTest.getId().intValue())))
                .andExpect(jsonPath("$[0].maSanPhamId", notNullValue()))
                .andExpect(jsonPath("$[0].maMauSacId", notNullValue()));

        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/san-pham")
                        .param("q", bienTheTest.getMaSku())
                        .param("tonKho", "HET_HANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].maBienTheId", not(hasItem(bienTheTest.getId().intValue()))));
    }
}
