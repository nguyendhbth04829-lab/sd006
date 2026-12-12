package vn.fpoly.simplain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatTrangThaiVanDonRequest;
import vn.fpoly.simplain.dto.ChiTietDoiTraItemRequest;
import vn.fpoly.simplain.dto.TaoYeuCauDoiTraRequest;
import vn.fpoly.simplain.dto.XetDuyetRmaRequest;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm thử tích hợp nghiệp vụ Validate Chuyển Đổi Trạng Thái Đơn Hàng Khi Đổi/Trả Hàng (RMA).
 * - Tự động đồng bộ trạng thái đơn hàng khi khách gửi yêu cầu RMA: HOAN_THANH -> DANG_DOI_TRA.
 * - Chặn Admin/Nhân viên can thiệp đổi trạng thái khi đơn hàng đang có RMA hoặc đã kết thúc RMA.
 * - Chặn chọn thủ công các trạng thái Đổi/Trả từ quy trình vận đơn thông thường.
 * - Tự động phục hồi về HOAN_THANH khi CSKH từ chối RMA.
 * - Tự động chuyển sang DA_TRA_HANG hoặc DA_DOI_HANG khi CSKH duyệt hoàn tất RMA.
 * - Ghi nhận lịch sử chi tiết đầy đủ (Audit Log).
 */
@SpringBootTest
@Transactional
@DisplayName("Kiểm thử Tích hợp Validate Chuyển Đổi Trạng Thái Đơn Hàng Khi Đổi Trả (RMA)")
class ChuyenDoiTrangThaiDoiTraTest {

    @Autowired
    private DoiTraService doiTraService;

    @Autowired
    private QuanLyVanDonService quanLyVanDonService;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private SanPhamRepository sanPhamRepository;

    @Autowired
    private MauSacRepository mauSacRepository;

    @Autowired
    private KichThuocRepository kichThuocRepository;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;

    @Autowired
    private YeuCauDoiTraRepository yeuCauDoiTraRepository;

    @Autowired
    private LoyaltyHoiVienService loyaltyHoiVienService;

    @Autowired
    private HoSoHoiVienRepository hoSoHoiVienRepository;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    private KhachHang khachHang;
    private NhanVien cskhActor;
    private BienTheSanPham btGoc;
    private BienTheSanPham btDoi;
    private DonHang donHangHoanThanh;
    private ChiTietDonHang chiTietDonHang;

    @BeforeEach
    void setUp() {
        long ts = System.currentTimeMillis();

        // 1. Tạo hoặc lấy các trạng thái đơn hàng cần thiết
        ensureTrangThai("HOAN_THANH", "Hoàn thành", "#10B981");
        ensureTrangThai("DANG_DOI_TRA", "Đang đổi / trả", "#D97706");
        ensureTrangThai("DA_TRA_HANG", "Đã trả hàng (Hoàn tiền)", "#E11D48");
        ensureTrangThai("DA_DOI_HANG", "Đã đổi hàng", "#2563EB");
        ensureTrangThai("CHO_XAC_NHAN", "Chờ xác nhận", "#6B7280");

        // 2. Tạo khách hàng
        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-RMA-" + ts)
                .hoTen("Nguyễn Khách Test")
                .soDienThoai(String.format("0988%06d", (ts % 1000000)))
                .email("rma_test_" + ts + "@example.com")
                .matKhauHash("secret123")
                .trangThai(1)
                .build());

        // 3. Tạo nhân viên CSKH
        VaiTro vt = vaiTroRepository.findByMaVaiTro("NHAN_VIEN").orElseGet(() ->
                vaiTroRepository.save(VaiTro.builder().maVaiTro("NHAN_VIEN").tenVaiTro("Nhân viên").trangThai(1).build())
        );
        cskhActor = nhanVienRepository.save(NhanVien.builder()
                .maNhanVien("NV-RMA-" + ts)
                .hoTen("Trần CSKH Test")
                .tenDangNhap("cskh_" + ts)
                .soDienThoai(String.format("0977%06d", (ts % 1000000)))
                .matKhauHash("secret123")
                .vaiTro(vt)
                .trangThai(1)
                .build());

        // 4. Lấy dữ liệu biến thể sản phẩm có sẵn
        btGoc = bienTheSanPhamRepository.findAll().stream().findFirst().orElseGet(() ->
                bienTheSanPhamRepository.save(BienTheSanPham.builder()
                        .maSanPhamId(1L)
                        .maMauSacId(1L)
                        .maKichThuocId(1L)
                        .maSku("SKU-GOC-" + ts)
                        .maVachBarcode("BAR-GOC-" + ts)
                        .giaBan(new BigDecimal("200000"))
                        .giaGoc(new BigDecimal("200000"))
                        .soLuong(20)
                        .kichHoat(true)
                        .build())
        );

        btDoi = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(btGoc.getMaSanPhamId() != null ? btGoc.getMaSanPhamId() : 1L)
                .maMauSacId(btGoc.getMaMauSacId() != null ? btGoc.getMaMauSacId() : 1L)
                .maKichThuocId(btGoc.getMaKichThuocId() != null ? btGoc.getMaKichThuocId() : 1L)
                .maSku("SKU-DOI-" + ts)
                .maVachBarcode("BAR-DOI-" + ts)
                .giaBan(new BigDecimal("200000"))
                .giaGoc(new BigDecimal("200000"))
                .soLuong(15)
                .kichHoat(true)
                .build());

        // 5. Tạo đơn hàng đã HOAN_THANH
        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH").orElseThrow();
        donHangHoanThanh = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-RMA-TEST-" + ts)
                .khachHang(khachHang)
                .tenNguoiNhan("Nguyễn Khách Test")
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .tongTienHang(new BigDecimal("400000"))
                .tongThanhToan(new BigDecimal("400000"))
                .trangThaiDonHang(ttHoanThanh)
                .ngayTao(LocalDateTime.now().minusDays(2))
                .build());

        chiTietDonHang = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId())
                .maBienTheId(btGoc.getId())
                .maSku(btGoc.getMaSku())
                .tenSanPham("Áo Thun RMA Test")
                .soLuong(2)
                .donGia(new BigDecimal("200000"))
                .thanhTien(new BigDecimal("400000"))
                .build());
    }

    private void ensureTrangThai(String ma, String ten, String hex) {
        if (!trangThaiDonHangRepository.existsByMaTrangThai(ma)) {
            trangThaiDonHangRepository.save(TrangThaiDonHang.builder()
                    .maTrangThai(ma)
                    .tenTrangThai(ten)
                    .maMauHex(hex)
                    .build());
        }
    }

    @Test
    @DisplayName("1. Khi khách tạo RMA: Đơn hàng tự động chuyển sang DANG_DOI_TRA và ghi log lịch sử")
    void testKhachTaoRma_DonHangChuyenSangDangDoiTra() {
        ChiTietDoiTraItemRequest item = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId())
                .selected(true)
                .soLuongTra(1)
                .maBienTheMoiId(btDoi.getId())
                .tinhTrangSanPham("Áo bị chật, muốn đổi size")
                .build();

        TaoYeuCauDoiTraRequest req = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Không vừa kích cỡ")
                .tenNganHang("MB Bank")
                .soTaiKhoan("0988888888")
                .tenChuTaiKhoan("NGUYEN KHACH TEST")
                .tenNguoiNhan("Nguyễn Khách Test")
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Cầu Giấy, Hà Nội")
                .items(List.of(item))
                .build();

        var rma = doiTraService.taoYeuCauDoiTra(req, khachHang.getId(), null);

        assertNotNull(rma);
        assertNotNull(rma.getMaYeuCauRma());

        // Kiểm tra trạng thái đơn hàng đã chuyển sang DANG_DOI_TRA
        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("DANG_DOI_TRA", updatedDh.getTrangThaiDonHang().getMaTrangThai());

        // Kiểm tra log lịch sử
        List<LichSuTrangThaiDonHang> logs = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(updatedDh.getId());
        assertFalse(logs.isEmpty());
        LichSuTrangThaiDonHang latestLog = logs.get(logs.size() - 1);
        assertEquals("DANG_DOI_TRA", latestLog.getTrangThaiMoi().getMaTrangThai());
        assertTrue(latestLog.getGhiChu().contains("Đang đổi / trả"));
    }

    @Test
    @DisplayName("2. Chặn nhân viên tự ý đổi trạng thái đơn hàng khi đơn hàng đang có RMA (DANG_DOI_TRA)")
    void testChanNhanVienDoiTrangThai_KhiDonHangDangCoRma() {
        // Trước tiên tạo 1 RMA để đơn chuyển sang DANG_DOI_TRA
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();

        // Nhân viên cố gắng cập nhật trạng thái đơn hàng sang CHO_XAC_NHAN hoặc HOAN_THANH
        CapNhatTrangThaiVanDonRequest updateReq = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("CHO_XAC_NHAN")
                .ghiChu("Cố tình can thiệp")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                quanLyVanDonService.capNhatTrangThaiVanDon(donHangHoanThanh.getId(), updateReq, cskhActor)
        );

        assertTrue(ex.getMessage().contains("tiến trình Đổi / Trả (RMA)"));
    }

    @Test
    @DisplayName("3. Chặn nhân viên chọn thủ công các trạng thái Đổi/Trả từ dropdown cập nhật vận đơn thông thường")
    void testChanChonThuCongTrangThaiDoiTra() {
        CapNhatTrangThaiVanDonRequest updateReq = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("DANG_DOI_TRA")
                .ghiChu("Cố tình chọn trạng thái RMA")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                quanLyVanDonService.capNhatTrangThaiVanDon(donHangHoanThanh.getId(), updateReq, cskhActor)
        );

        assertTrue(ex.getMessage().contains("nghiệp vụ Đổi/Trả (RMA)"));
    }

    @Test
    @DisplayName("4. Khi CSKH Từ chối RMA: Đơn hàng tự động phục hồi về HOAN_THANH và ghi log lý do")
    void testCskhTuChoiRma_DonHangPhucHoiHoanThanh() {
        // Tạo RMA
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);

        // CSKH từ chối
        XetDuyetRmaRequest xdReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("TU_CHOI")
                .ghiChuAdmin("Sản phẩm đã bị giặt rách, không đủ điều kiện đổi trả theo chính sách")
                .build();

        doiTraService.xetDuyetYeuCauRma(rma.getId(), xdReq, cskhActor);

        // Đơn hàng được khôi phục về HOAN_THANH
        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("HOAN_THANH", updatedDh.getTrangThaiDonHang().getMaTrangThai());

        // Kiểm tra log ghi nhận lý do từ chối
        List<LichSuTrangThaiDonHang> logs = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(updatedDh.getId());
        LichSuTrangThaiDonHang latestLog = logs.get(logs.size() - 1);
        assertEquals("HOAN_THANH", latestLog.getTrangThaiMoi().getMaTrangThai());
        assertTrue(latestLog.getGhiChu().contains("TỪ CHỐI"));
        assertTrue(latestLog.getGhiChu().contains("Sản phẩm đã bị giặt rách"));
    }

    @Test
    @DisplayName("5. Khi CSKH Duyệt hoàn tất Trả hàng hoàn tiền: Đơn hàng chuyển sang DA_TRA_HANG và khóa sửa đổi")
    void testCskhHoanTatTraHang_DonHangChuyenSangDaTraHang() {
        // Tạo RMA Trả hàng hoàn tiền
        ChiTietDoiTraItemRequest item = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId())
                .selected(true)
                .soLuongTra(1)
                .tinhTrangSanPham("Hàng lỗi chỉ may")
                .build();

        TaoYeuCauDoiTraRequest req = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Hàng lỗi nhà sản xuất")
                .tenNganHang("MB Bank")
                .soTaiKhoan("0988888888")
                .tenChuTaiKhoan("NGUYEN KHACH TEST")
                .tenNguoiNhan("Nguyễn Khách Test")
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Cầu Giấy, Hà Nội")
                .items(List.of(item))
                .build();

        var rmaResponse = doiTraService.taoYeuCauDoiTra(req, khachHang.getId(), null);
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaYeuCauRma(rmaResponse.getMaYeuCauRma()).orElseThrow();

        // Tuân thủ State Machine: Đặt rma đã qua tiếp nhận và đang thẩm định kho (DANG_XU_LY) trước khi hoàn tất
        rma.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        // CSKH duyệt hoàn tất
        XetDuyetRmaRequest xdReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Đã nhận lại hàng và chuyển khoản hoàn tiền thành công")
                .maGiaoDichNganHang("TXN-MB-99998888")
                .build();

        doiTraService.xetDuyetYeuCauRma(rma.getId(), xdReq, cskhActor);

        // Đơn hàng chuyển sang DA_TRA_HANG
        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("DA_TRA_HANG", updatedDh.getTrangThaiDonHang().getMaTrangThai());

        // Chặn nhân viên can thiệp sau khi đơn hàng đã kết thúc hoàn tiền
        CapNhatTrangThaiVanDonRequest updateReq = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("HOAN_THANH")
                .ghiChu("Cố tình đổi lại")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                quanLyVanDonService.capNhatTrangThaiVanDon(donHangHoanThanh.getId(), updateReq, cskhActor)
        );
        assertTrue(ex.getMessage().contains("Trả hàng") || ex.getMessage().contains("kết thúc"));
    }

    @Test
    @DisplayName("6. Khi CSKH Duyệt hoàn tất Đổi hàng: Đơn hàng chuyển sang DA_DOI_HANG và trừ kho SKU mới")
    void testCskhHoanTatDoiHang_DonHangChuyenSangDaDoiHang() {
        int tonKhoMoiBanDau = btDoi.getSoLuong();

        // Tạo RMA Đổi hàng
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);

        // Tuân thủ State Machine: DANG_XU_LY -> DANG_GIAO_MOI (trừ kho) -> HOAN_THANH
        rma.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI")
                .ghiChuAdmin("Đã kiểm định hàng cũ đạt chuẩn, xuất kho giao hàng mới cho khách")
                .build(), cskhActor);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Khách hàng đã nhận hàng đổi thành công")
                .build(), cskhActor);

        // Đơn hàng chuyển sang DA_DOI_HANG
        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("DA_DOI_HANG", updatedDh.getTrangThaiDonHang().getMaTrangThai());

        // Kiểm tra tồn kho SKU mới bị trừ đi 1
        BienTheSanPham btMoiSauDoi = bienTheSanPhamRepository.findById(btDoi.getId()).orElseThrow();
        assertEquals(tonKhoMoiBanDau - 1, btMoiSauDoi.getSoLuong());

        // Chặn nhân viên can thiệp sau khi đơn hàng đã kết thúc đổi hàng
        CapNhatTrangThaiVanDonRequest updateReq = CapNhatTrangThaiVanDonRequest.builder()
                .maTrangThai("HOAN_THANH")
                .ghiChu("Cố tình đổi lại")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                quanLyVanDonService.capNhatTrangThaiVanDon(donHangHoanThanh.getId(), updateReq, cskhActor)
        );
        assertTrue(ex.getMessage().contains("Đã đổi hàng") || ex.getMessage().contains("kết thúc"), "MSG=" + ex.getMessage());
    }

    @Test
    @DisplayName("7. Chặn nhảy cóc từ CHO_XU_LY sang DANG_XU_LY (từ 1 sang 3 luôn) khi duyệt RMA")
    void testChanNhayCocRma_TuChoXuLySangDangXuLy() {
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);
        assertEquals("CHO_XU_LY", rma.getTrangThai());

        XetDuyetRmaRequest jumpReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY")
                .ghiChuAdmin("Cố tình nhảy từ 1 sang 3 luôn")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                doiTraService.xetDuyetYeuCauRma(rma.getId(), jumpReq, cskhActor)
        );
        assertTrue(ex.getMessage().contains("nhảy cóc") && ex.getMessage().contains("Đang xử lý / Kiểm định kho"));
    }

    @Test
    @DisplayName("8. Chặn nhảy cóc từ CHO_XU_LY sang HOAN_THANH khi duyệt RMA")
    void testChanNhayCocRma_TuChoXuLySangHoanThanh() {
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);

        XetDuyetRmaRequest jumpReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Cố tình hoàn tất luôn khi chưa có hàng về kho")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                doiTraService.xetDuyetYeuCauRma(rma.getId(), jumpReq, cskhActor)
        );
        assertTrue(ex.getMessage().contains("nhảy cóc") && ex.getMessage().contains("Hoàn thành"));
    }

    @Test
    @DisplayName("9. Khi CSKH Duyệt hoàn tất Đổi hàng kèm Hàng còn dùng được (CON_DUNG_DUOC): Không bị LazyInitializationException và cộng lại tồn kho SKU cũ")
    void testCskhHoanTatDoiHang_ConDungDuoc_CongTonKho_KhongLoiLazyProxy() {
        int tonKhoCuBanDau = btGoc.getSoLuong();
        int tonKhoMoiBanDau = btDoi.getSoLuong();

        // Tạo RMA Đổi hàng
        testKhachTaoRma_DonHangChuyenSangDangDoiTra();
        YeuCauDoiTra rma = yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(donHangHoanThanh.getId()).get(0);

        rma.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        // CSKH xuất kho giao đổi (DANG_GIAO_MOI) kèm thẩm định "CON_DUNG_DUOC" -> Hoàn tất (HOAN_THANH)
        assertDoesNotThrow(() -> {
            doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                    .trangThaiMoi("DANG_GIAO_MOI")
                    .ketQuaKiemDinh("CON_DUNG_DUOC")
                    .nhapLaiKho(true)
                    .tinhTrangHangThucTe("Hàng còn nguyên tem mác, hộp đẹp")
                    .ghiChuAdmin("Kiểm định kho đạt chuẩn 100%, xuất hàng mới giao cho khách.")
                    .build(), cskhActor);
            doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                    .trangThaiMoi("HOAN_THANH")
                    .ghiChuAdmin("Khách hàng đã nhận hàng đổi thành công.")
                    .build(), cskhActor);
        });

        // Kiểm tra tồn kho SKU mới bị trừ đi 1 và tồn kho SKU cũ được cộng lại 1
        BienTheSanPham btMoiSauDoi = bienTheSanPhamRepository.findById(btDoi.getId()).orElseThrow();
        assertEquals(tonKhoMoiBanDau - 1, btMoiSauDoi.getSoLuong());

        BienTheSanPham btCuSauDoi = bienTheSanPhamRepository.findById(btGoc.getId()).orElseThrow();
        assertEquals(tonKhoCuBanDau + 1, btCuSauDoi.getSoLuong());

        // Đơn hàng chuyển sang DA_DOI_HANG
        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("DA_DOI_HANG", updatedDh.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("10. Chặn tạo yêu cầu Đổi/Trả đối với sản phẩm đã bị thất lạc khi giao (MAT_HANG)")
    void testChanDoiTra_KhiSanPhamBiThatLac() {
        // Đánh dấu sản phẩm trong đơn là MAT_HANG
        chiTietDonHang.setTrangThaiItem("MAT_HANG");
        chiTietDonHangRepository.saveAndFlush(chiTietDonHang);

        // Thử lấy thông tin đơn để tạo RMA -> Bị chặn vì đơn toàn bộ hàng đã mất
        IllegalStateException ex1 = assertThrows(IllegalStateException.class, () ->
                doiTraService.layThongTinDonHangDeDoiTra(donHangHoanThanh.getMaDonHang(), khachHang.getId(), null)
        );
        assertTrue(ex1.getMessage().contains("thất lạc"));

        // Thử cố tình submit form với sản phẩm MAT_HANG -> Bị chặn ngay
        ChiTietDoiTraItemRequest item = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId())
                .selected(true)
                .soLuongTra(1)
                .tinhTrangSanPham("Hàng bị mất")
                .build();

        TaoYeuCauDoiTraRequest req = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Đơn hàng bị mất sản phẩm")
                .items(List.of(item))
                .build();

        IllegalArgumentException ex2 = assertThrows(IllegalArgumentException.class, () ->
                doiTraService.taoYeuCauDoiTra(req, khachHang.getId(), null)
        );
        assertTrue(ex2.getMessage().contains("thất lạc"));
    }

    @Test
    @DisplayName("11. Phiếu RMA hỗn hợp (HON_HOP): bắt nhập mã GD ngân hàng, trừ kho SKU đổi, hoàn kho hàng tốt & trừ doanh thu phần hoàn")
    void testRmaHonHop_TruKhoHoanKhoVaBatMaGiaoDich() {
        // Bổ sung món 2 vào đơn hàng (tổng 600k: Món 1 400k, Món 2 200k)
        ChiTietDonHang ct2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId())
                .maBienTheId(btGoc.getId())
                .maSku(btGoc.getMaSku())
                .tenSanPham("Áo Thun RMA Test Món 2")
                .soLuong(1)
                .donGia(new BigDecimal("200000"))
                .thanhTien(new BigDecimal("200000"))
                .build());
        donHangHoanThanh.setTongTienHang(new BigDecimal("600000"));
        donHangHoanThanh.setTongThanhToan(new BigDecimal("600000"));
        donHangRepository.save(donHangHoanThanh);

        int tonGocTruoc = bienTheSanPhamRepository.findById(btGoc.getId()).orElseThrow().getSoLuong();
        int tonDoiTruoc = bienTheSanPhamRepository.findById(btDoi.getId()).orElseThrow().getSoLuong();

        // Món 1: Đổi 1 cái sang btDoi; Món 2: Trả hàng hoàn tiền 1 cái (200k)
        ChiTietDoiTraItemRequest i1 = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btDoi.getId()).tinhTrangSanPham("Rộng cần đổi size").build();
        ChiTietDoiTraItemRequest i2 = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(ct2.getId()).selected(true).soLuongTra(1)
                .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Không ưng màu muốn trả").build();

        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("DOI_HANG")
                .lyDo("Vừa đổi size vừa trả bớt 1 món")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .items(List.of(i1, i2)).build(), khachHang.getId(), null);

        assertEquals("HON_HOP", rma.getLoaiDoiTra());
        assertEquals(0, new BigDecimal("200000").compareTo(rma.getSoTienHoan()));

        // Chuyển CHO_XU_LY -> DA_TIEP_NHAN -> DANG_XU_LY
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận đơn hỗn hợp").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận đủ 2 món tại kho").build(), cskhActor);

        // Chuyển sang DANG_GIAO_MOI với QC đạt chuẩn (trừ 1 cái btDoi, cộng 2 cái btGoc)
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI").ghiChuAdmin("Kiểm định đạt chuẩn, xuất kho giao đổi")
                .ketQuaKiemDinh("CON_DUNG_DUOC").build(), cskhActor);

        // Hoàn tất HON_HOP thiếu mã GD ngân hàng -> bị chặn!
        assertThrows(IllegalArgumentException.class, () ->
                doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                        .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Hoàn tất đơn hỗn hợp").build(), cskhActor));

        // Hoàn tất HON_HOP có mã GD ngân hàng -> trừ 200k vào tongThanhToan
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Khách đã nhận hàng đổi, đã hoàn tiền 200k")
                .maGiaoDichNganHang("TXN-REF-HONHOP-01").build(), cskhActor);

        entityManager.flush();
        entityManager.clear();

        int tonGocSau = bienTheSanPhamRepository.findById(btGoc.getId()).orElseThrow().getSoLuong();
        int tonDoiSau = bienTheSanPhamRepository.findById(btDoi.getId()).orElseThrow().getSoLuong();
        assertEquals(tonGocTruoc + 2, tonGocSau, "Cả 2 món gửi trả đạt QC phải được cộng lại tồn kho");
        assertEquals(tonDoiTruoc - 1, tonDoiSau, "SKU đổi mới phải bị trừ đúng 1 cái tồn kho");
        assertEquals(0, new BigDecimal("400000").compareTo(donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow().getTongThanhToan()));
    }

    @Test
    @DisplayName("12. Chặn tráo đổi sang sản phẩm khác đắt tiền hơn & chặn gửi trùng chiTietDonHangId")
    void testChanTraoSanPhamKhacVaTrungDongRma() {
        long ts = System.nanoTime();
        SanPham spDat = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult())
                .maSanPham("SP-DAT-RMA-" + ts).tenSanPham("Áo Khoác Đắt Tiền").duongDanSlug("ao-khoac-dat-rma-" + ts)
                .chatLieu("Da thật").formDang("Regular Fit").moTaChiTiet("Mô tả chi tiết áo khoác đắt tiền test chống tráo RMA")
                .giaCoBan(new BigDecimal("1500000")).kichHoat(true).build());
        BienTheSanPham btDat = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spDat.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SKU-DAT-RMA-" + ts).giaBan(new BigDecimal("1500000")).soLuong(10).kichHoat(true).build());

        // 1. Tráo sang sản phẩm khác -> bị chặn
        TaoYeuCauDoiTraRequest reqTrao = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang()).loaiDoiTra("DOI_HANG").lyDo("Muốn đổi áo khoác")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                        .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btDat.getId()).tinhTrangSanPham("Đổi hàng").build()))
                .build();
        IllegalArgumentException exSwap = assertThrows(IllegalArgumentException.class,
                () -> doiTraService.taoYeuCauDoiTra(reqTrao, khachHang.getId(), null));
        assertTrue(exSwap.getMessage().contains("CÙNG một sản phẩm"));

        // 2. Gửi trùng cùng chiTietDonHangId 2 lần -> bị chặn
        ChiTietDoiTraItemRequest dupItem = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Trùng dòng").build();
        TaoYeuCauDoiTraRequest reqDup = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang()).loaiDoiTra("TRA_HANG_HOAN_TIEN").lyDo("Hoàn tiền trùng")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .items(List.of(dupItem, dupItem)).build();
        IllegalArgumentException exDup = assertThrows(IllegalArgumentException.class,
                () -> doiTraService.taoYeuCauDoiTra(reqDup, khachHang.getId(), null));
        assertTrue(exDup.getMessage().contains("một lần"), exDup.getMessage());
    }

    @Test
    @DisplayName("13. Tiền hoàn RMA trừ tỷ lệ Voucher/Coolcash (không hoàn quá số tiền thực trả) & thu hồi điểm/chi tiêu VIP khi trả hàng")
    void testHoanTienTruGiamGiaVaThuHoiDiemLoyalty() {
        // Đơn 500k, áp Voucher 100k + Coolcash 50k -> thực trả 350k
        chiTietDonHang.setDonGia(new BigDecimal("250000"));
        chiTietDonHang.setSoLuong(2);
        chiTietDonHang.setThanhTien(new BigDecimal("500000"));
        chiTietDonHangRepository.save(chiTietDonHang);

        donHangHoanThanh.setTongTienHang(new BigDecimal("500000"));
        donHangHoanThanh.setTienGiamGia(new BigDecimal("100000"));
        donHangHoanThanh.setTienCoolcashDung(new BigDecimal("50000"));
        donHangHoanThanh.setTongThanhToan(new BigDecimal("350000"));
        donHangRepository.save(donHangHoanThanh);

        // Tích điểm Loyalty khi đơn hoàn thành
        HoSoHoiVien hsSauHoanThanh = loyaltyHoiVienService.xuLyTichDiemVaThangHang(donHangHoanThanh.getId());
        assertNotNull(hsSauHoanThanh);
        assertTrue(hsSauHoanThanh.getSoDuCoolcash().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(0, new BigDecimal("350000").compareTo(hsSauHoanThanh.getTongChiTieuNam()));

        // Khách tạo phiếu Trả hàng toàn bộ 2 món -> số tiền hoàn PHẢI là 350.000đ (KHÔNG phải 500.000đ!)
        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang()).loaiDoiTra("TRA_HANG_HOAN_TIEN").lyDo("Trả toàn bộ đơn")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(2)
                        .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Không vừa ý").build()))
                .build(), khachHang.getId(), null);

        assertEquals(0, new BigDecimal("350000").compareTo(rma.getSoTienHoan()),
                "Tiền hoàn RMA không được vượt quá số tiền thực trả 350.000đ sau khi trừ Voucher + Coolcash");

        // Admin hoàn tất trả hàng -> điểm & chi tiêu năm đã tích phải được thu hồi về 0
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đang kiểm tra kho").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Hoàn tất trả hàng hoàn tiền")
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-REF-LOYALTY-01").build(), cskhActor);

        HoSoHoiVien hsSauTra = hoSoHoiVienRepository.findByMaKhachHangId(khachHang.getId()).orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(hsSauTra.getSoDuCoolcash()), "Điểm Coolcash tích từ đơn trả phải bị thu hồi");
        assertEquals(0, BigDecimal.ZERO.compareTo(hsSauTra.getTongChiTieuNam()), "Chi tiêu năm tích từ đơn trả phải bị trừ lại");
    }
}
