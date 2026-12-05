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

    @BeforeEach
    void setUp() {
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
                        .maSku("SKU-POS-" + System.currentTimeMillis())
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

        String resCheckoutStr = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan")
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
        assertEquals(new BigDecimal("750000.00"), dhDb.getTongThanhToan());
        assertEquals(new BigDecimal("1000000.00"), dhDb.getTienKhachDua());
        assertEquals(new BigDecimal("250000.00"), dhDb.getTienThuaTraKhach());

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

        mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ttReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.message", containsString("chưa đủ")));

        // Cleanup tab
        mockMvc.perform(delete("/admin/ban-hang-tai-quay/api/hoa-don-cho/" + hdcId));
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

            mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan")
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

            String resPay = mockMvc.perform(post("/admin/ban-hang-tai-quay/api/thanh-toan")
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

}
