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
                        .maSku("SPCT-GOC-" + ts)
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
                .maSku("SPCT-DOI-" + ts)
                .maVachBarcode("BAR-DOI-" + ts)
                .giaBan(btGoc.getGiaBan() != null ? btGoc.getGiaBan() : new BigDecimal("200000"))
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
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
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
                .lyDo("Sản phẩm bị lỗi đường may")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNguoiNhan("Nguyễn Khách Test")
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiNhanHang("123 Cầu Giấy, Hà Nội")
                .tenNganHang("Vietcombank")
                .soTaiKhoan("0123456789")
                .tenChuTaiKhoan("NGUYEN KHACH TEST")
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
    @DisplayName("5b. Trả hàng hoàn tiền MỘT PHẦN (1/2 món): đơn giữ trạng thái Đã nhận hàng, không chuyển Đã trả hàng")
    void testCskhHoanTatTraMotPhan_DonGiuHoanThanh() {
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
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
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
        rma.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Hoàn tiền 1 món")
                .maGiaoDichNganHang("TXN-MB-MOTPHAN")
                .hinhAnhBill("/uploads/bills/test-bill-mot-phan.jpg")
                .build(), cskhActor);

        DonHang updatedDh = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals("HOAN_THANH", updatedDh.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    @DisplayName("5. Khi CSKH Duyệt hoàn tất Trả hàng hoàn tiền: Đơn hàng chuyển sang DA_TRA_HANG và khóa sửa đổi")
    void testCskhHoanTatTraHang_DonHangChuyenSangDaTraHang() {
        // Tạo RMA Trả hàng hoàn tiền
        ChiTietDoiTraItemRequest item = ChiTietDoiTraItemRequest.builder()
                .chiTietDonHangId(chiTietDonHang.getId())
                .selected(true)
                .soLuongTra(2) // trả hết 2 món của đơn: trả toàn bộ mới chuyển DA_TRA_HANG
                .tinhTrangSanPham("Hàng lỗi chỉ may")
                .build();

        TaoYeuCauDoiTraRequest req = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Hàng lỗi nhà sản xuất")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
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
                .hinhAnhBill("/uploads/bills/test-bill-1.jpg")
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

        // Tuân thủ State Machine: Kiện hàng đã về kho và đang kiểm định chất lượng (DANG_XU_LY)
        rma.setTrangThai("DANG_XU_LY");
        yeuCauDoiTraRepository.saveAndFlush(rma);

        // CSKH xuất kho giao hàng đổi (DANG_XU_LY -> DANG_GIAO_MOI) rồi xác nhận hoàn tất (HOAN_THANH)
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI")
                .ghiChuAdmin("Đã kiểm định hàng cũ đạt chuẩn, xuất kho giao hàng mới")
                .build(), cskhActor);

        XetDuyetRmaRequest xdReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Đã giao hàng mới thành công cho khách")
                .build();

        doiTraService.xetDuyetYeuCauRma(rma.getId(), xdReq, cskhActor);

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

        // CSKH xuất kho đổi kèm thẩm định "CON_DUNG_DUOC" (Đúng kịch bản bị lỗi proxy no-session trước đây)
        XetDuyetRmaRequest xdReq = XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI")
                .ketQuaKiemDinh("CON_DUNG_DUOC")
                .nhapLaiKho(true)
                .tinhTrangHangThucTe("Hàng còn nguyên tem mác, hộp đẹp")
                .ghiChuAdmin("Kiểm định kho đạt chuẩn 100%, đồng ý xuất hàng mới cho khách.")
                .build();

        assertDoesNotThrow(() -> doiTraService.xetDuyetYeuCauRma(rma.getId(), xdReq, cskhActor));
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH")
                .ghiChuAdmin("Đã giao hàng mới cho khách thành công.")
                .build(), cskhActor);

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
    @DisplayName("11. Phiếu RMA hỗn hợp (HON_HOP): bắt nhập mã GD ngân hàng, trừ kho SKU đổi, hoàn kho hàng tốt & giữ nguyên tổng đơn gốc")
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
                .lyDo("Vừa đổi hàng lỗi vừa trả bớt 1 món")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .items(List.of(i1, i2)).build(), khachHang.getId(), null);

        assertEquals("HON_HOP", rma.getLoaiDoiTra());
        assertEquals(0, new BigDecimal("200000").compareTo(rma.getSoTienHoan()));

        // Chuyển CHO_XU_LY -> DA_TIEP_NHAN -> DANG_XU_LY
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận đơn hỗn hợp").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận đủ 2 món tại kho").build(), cskhActor);

        // Bước 3 -> 4 (HON_HOP): thiếu mã GD ngân hàng khi hoàn tiền phần hàng trả -> bị chặn!
        assertThrows(IllegalArgumentException.class, () ->
                doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                        .trangThaiMoi("DANG_GIAO_MOI").ghiChuAdmin("Kiểm định đạt chuẩn, quên nhập mã GD")
                        .ketQuaKiemDinh("CON_DUNG_DUOC").build(), cskhActor));

        // Bước 3 -> 4: Kiểm định đạt chuẩn, nhập mã GD + ảnh bill phần trả hàng & xuất kho giao món đổi (DANG_GIAO_MOI)
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI").ghiChuAdmin("Kiểm định đạt chuẩn, đã hoàn 200k phần trả & xuất kho giao món đổi")
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-REF-HONHOP-01")
                .hinhAnhBill("/uploads/bills/test-honhop.jpg").build(), cskhActor);

        // Bước 4 -> 5: Giao đổi thành công -> đóng phiếu hoàn tất (không cần nhập lại mã GD)
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Giao đổi thành công cho khách")
                .build(), cskhActor);

        entityManager.flush();
        entityManager.clear();

        int tonGocSau = bienTheSanPhamRepository.findById(btGoc.getId()).orElseThrow().getSoLuong();
        int tonDoiSau = bienTheSanPhamRepository.findById(btDoi.getId()).orElseThrow().getSoLuong();
        assertEquals(tonGocTruoc + 2, tonGocSau, "Cả 2 món gửi trả đạt QC phải được cộng lại tồn kho");
        assertEquals(tonDoiTruoc - 1, tonDoiSau, "SKU đổi mới phải bị trừ đúng 1 cái tồn kho");
        DonHang dhSau = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("600000").compareTo(dhSau.getTongThanhToan()),
                "Chi tiết đơn hàng phải giữ nguyên tổng thanh toán gốc 600.000đ, không tự trừ phần hoàn RMA");
        assertEquals(0, new BigDecimal("400000").compareTo(ThongKeDoanhThuService.tinhDoanhThuThucNhan(dhSau, new BigDecimal("200000"))),
                "Doanh thu thực nhận sau khi trừ hoàn RMA 200.000đ phải là 400.000đ");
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
                .maSku("SPCT-DAT-RMA-" + ts).giaBan(new BigDecimal("1500000")).soLuong(10).kichHoat(true).build());

        // 1. Tráo sang sản phẩm khác -> bị chặn
        TaoYeuCauDoiTraRequest reqTrao = TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang()).loaiDoiTra("DOI_HANG").lyDo("Muốn đổi áo khoác")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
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
        assertTrue(exDup.getMessage().contains("trùng lặp"), exDup.getMessage());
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
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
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
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-REF-LOYALTY-01")
                .hinhAnhBill("/uploads/bills/test-loyalty.jpg").build(), cskhActor);

        HoSoHoiVien hsSauTra = hoSoHoiVienRepository.findByMaKhachHangId(khachHang.getId()).orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(hsSauTra.getSoDuCoolcash()), "Điểm Coolcash tích từ đơn trả phải bị thu hồi");
        assertEquals(0, BigDecimal.ZERO.compareTo(hsSauTra.getTongChiTieuNam()), "Chi tiêu năm tích từ đơn trả phải bị trừ lại");
    }

    @Test
    @DisplayName("14. Đổi/trả một phần (Partial Return): cho phép tạo tiếp cho số lượng còn lại và chặn trả vượt số lượng")
    void testDoiTraMotPhan_TaoTiepChoSoLuongConLai_VaChanVuotQua() {
        // chiTietDonHang ban đầu mua số lượng 2 (200k/cái, tổng 400k)
        // Phiếu RMA 1: Trả hàng 1 cái (giá 200k)
        YeuCauDoiTra rma1 = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("TRA_HANG_HOAN_TIEN")
                .lyDo("Trả trước 1 cái bị lỗi đường may")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                        .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Lỗi 1 cái").build()))
                .build(), khachHang.getId(), null);

        doiTraService.xetDuyetYeuCauRma(rma1.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận lần 1").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma1.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Đã nhận hàng lần 1").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma1.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Hoàn tiền phần 1 thành công")
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-PARTIAL-01")
                .hinhAnhBill("/uploads/bills/test-partial.jpg").build(), cskhActor);

        entityManager.flush();
        entityManager.clear();

        // Tổng thanh toán gốc của đơn phải giữ nguyên 400k (không tự trừ tiền hàng đã hoàn)
        DonHang dhSauRma1 = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("400000").compareTo(dhSauRma1.getTongThanhToan()),
                "Chi tiết đơn hàng phải giữ nguyên tổng thanh toán gốc 400.000đ");

        // Kiểm tra trần hoàn còn lại vẫn bị chặn đúng 200k (400k - 200k đã hoàn ở RMA 1)
        assertEquals(0, new BigDecimal("200000").compareTo(
                doiTraService.tinhTienHoanSauGiamGiaVaTranThanhToan(new BigDecimal("350000"), dhSauRma1, List.of(chiTietDonHang))),
                "Trần hoàn lần sau phải trừ phần 200.000đ đã hoàn trước đó");

        // Kiểm tra thông tin form đổi/trả: đã trả 1, còn lại 1, số tiền tối đa còn có thể hoàn 200k
        var info = doiTraService.layThongTinDonHangDeDoiTra(donHangHoanThanh.getMaDonHang(), khachHang.getId(), null);
        assertEquals(0, new BigDecimal("200000").compareTo(info.getSoTienConLaiCoTheHoan()));
        assertEquals(1, info.getDanhSachItem().get(0).getSoLuongDaDoiTra());
        assertEquals(1, info.getDanhSachItem().get(0).getSoLuongConLai());
        assertFalse(info.getDanhSachItem().get(0).isDaDoiTraHet());

        // Cố tình gửi tiếp 2 cái -> vượt số lượng còn lại (1) -> bị chặn!
        assertThrows(IllegalArgumentException.class, () -> doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("DOI_HANG").lyDo("Cố đòi đổi 2 cái")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN KHACH TEST")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(2)
                        .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btDoi.getId())
                        .tinhTrangSanPham("Đổi quá số lượng").build()))
                .build(), khachHang.getId(), null));

        // Đổi tiếp 1 cái còn lại -> hợp lệ!
        YeuCauDoiTra rma2 = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("DOI_HANG").lyDo("Đổi nốt 1 cái còn lại bị lỗi")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN KHACH TEST")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .items(List.of(ChiTietDoiTraItemRequest.builder()
                        .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                        .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btDoi.getId())
                        .tinhTrangSanPham("Đổi cái thứ 2").build()))
                .build(), khachHang.getId(), null);
        assertNotNull(rma2.getId());
    }

    @Test
    @DisplayName("15. Đơn 1tr áp Voucher 400k (còn 600k): hoàn SP 600k được 360k & SP 400k chỉ cho đổi ngang đúng 400k")
    void testDonHonHopVoucher_Hoan600k_Doi400k_VaChanDoiKhacGia() {
        long ts = System.nanoTime();
        SanPham spA = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult()).maSanPham("SP-A-" + ts).tenSanPham("Áo Khoác 600k")
                .duongDanSlug("ao-khoac-600k-" + ts).chatLieu("Kaki").formDang("Regular Fit")
                .moTaChiTiet("Sản phẩm A 600k test hoàn tỷ lệ voucher")
                .giaCoBan(new BigDecimal("600000")).kichHoat(true).build());
        SanPham spB = sanPhamRepository.save(SanPham.builder()
                .maDanhMucId(entityManager.createQuery("SELECT MIN(d.id) FROM DanhMuc d", Long.class).getSingleResult()).maSanPham("SP-B-" + ts).tenSanPham("Quần Jean 400k")
                .duongDanSlug("quan-jean-400k-" + ts).chatLieu("Denim").formDang("Slim Fit")
                .moTaChiTiet("Sản phẩm B 400k test đổi ngang đúng giá")
                .giaCoBan(new BigDecimal("400000")).kichHoat(true).build());

        BienTheSanPham btA = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spA.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SPCT-A-600-" + ts).maVachBarcode("BAR-A-600-" + ts)
                .giaBan(new BigDecimal("600000")).giaGoc(new BigDecimal("600000"))
                .soLuong(10).kichHoat(true).build());

        BienTheSanPham btB_goc = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spB.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SPCT-B-400-1-" + ts).maVachBarcode("BAR-B-400-1-" + ts)
                .giaBan(new BigDecimal("400000")).giaGoc(new BigDecimal("400000"))
                .soLuong(10).kichHoat(true).build());
        BienTheSanPham btB_cungGia = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spB.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SPCT-B-400-2-" + ts).maVachBarcode("BAR-B-400-2-" + ts)
                .giaBan(new BigDecimal("400000")).giaGoc(new BigDecimal("400000"))
                .soLuong(10).kichHoat(true).build());
        BienTheSanPham btB_reHon = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spB.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SPCT-B-300-" + ts).maVachBarcode("BAR-B-300-" + ts)
                .giaBan(new BigDecimal("300000")).giaGoc(new BigDecimal("300000"))
                .soLuong(10).kichHoat(true).build());
        BienTheSanPham btB_datHon = bienTheSanPhamRepository.save(BienTheSanPham.builder()
                .maSanPhamId(spB.getId()).maMauSacId(btGoc.getMaMauSacId()).maKichThuocId(btGoc.getMaKichThuocId())
                .maSku("SPCT-B-500-" + ts).maVachBarcode("BAR-B-500-" + ts)
                .giaBan(new BigDecimal("500000")).giaGoc(new BigDecimal("500000"))
                .soLuong(10).kichHoat(true).build());

        TrangThaiDonHang ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH").orElseThrow();
        DonHang dhHonHop = donHangRepository.save(DonHang.builder()
                .maDonHang("DH-HH-1TR-" + ts)
                .khachHang(khachHang)
                .tenNguoiNhan("Nguyễn Khách Test")
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Cầu Giấy, Hà Nội")
                .tongTienHang(new BigDecimal("1000000"))
                .tienGiamGia(new BigDecimal("400000"))
                .tongThanhToan(new BigDecimal("600000"))
                .trangThaiDonHang(ttHoanThanh)
                .trangThaiThanhToan(DonHang.TT_DA_THANH_TOAN)
                .ngayTao(LocalDateTime.now().minusDays(2))
                .build());

        ChiTietDonHang ctA = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhHonHop.getId()).maBienTheId(btA.getId())
                .tenSanPham("Áo Khoác 600k").maSku(btA.getMaSku())
                .donGia(new BigDecimal("600000")).soLuong(1).thanhTien(new BigDecimal("600000")).build());
        ChiTietDonHang ctB = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dhHonHop.getId()).maBienTheId(btB_goc.getId())
                .tenSanPham("Quần Jean 400k").maSku(btB_goc.getMaSku())
                .donGia(new BigDecimal("400000")).soLuong(1).thanhTien(new BigDecimal("400000")).build());

        // 1. Danh sách biến thể đổi của SP B trả đủ cả 3 biến thể (dropdown hiển thị tất cả phân loại còn hàng và disable biến thể đắt hơn ở UI)
        var info = doiTraService.layThongTinDonHangDeDoiTra(dhHonHop.getMaDonHang(), khachHang.getId(), null);
        var itemBInfo = info.getDanhSachItem().stream()
                .filter(i -> i.getChiTietDonHangId().equals(ctB.getId()))
                .findFirst().orElseThrow();
        List<Long> idsChoDoi = itemBInfo.getDanhSachBienTheDoi().stream().map(b -> b.getId()).toList();
        assertTrue(idsChoDoi.contains(btB_cungGia.getId()), "Biến thể cùng giá 400k phải được hiển thị để đổi");
        assertTrue(idsChoDoi.contains(btB_reHon.getId()), "Biến thể rẻ hơn 300k phải có mặt trong dropdown đổi hàng");
        assertTrue(idsChoDoi.contains(btB_datHon.getId()), "Biến thể đắt hơn 500k phải có mặt để UI khóa chọn và giải thích");

        // 2. Backend phải chặn đổi sang biến thể đắt hơn (500k), và chặn thiếu minh chứng lỗi
        IllegalArgumentException exDat = assertThrows(IllegalArgumentException.class, () ->
                doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                        .maDonHang(dhHonHop.getMaDonHang()).loaiDoiTra("DOI_HANG").lyDo("Thử đổi đắt hơn")
                        .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                        .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                        .items(List.of(ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctB.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btB_datHon.getId())
                                .tinhTrangSanPham("Đổi hàng lỗi").build()))
                        .build(), khachHang.getId(), null));
        assertTrue(exDat.getMessage().contains("cao hơn"));

        IllegalArgumentException exThieuMinhChung = assertThrows(IllegalArgumentException.class, () ->
                doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                        .maDonHang(dhHonHop.getMaDonHang()).loaiDoiTra("DOI_HANG").lyDo("Thiếu ảnh minh chứng")
                        .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                        .items(List.of(ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctB.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btB_cungGia.getId())
                                .tinhTrangSanPham("Lỗi chỉ").build()))
                        .build(), khachHang.getId(), null));
        assertTrue(exThieuMinhChung.getMessage().contains("minh chứng"));

        // 3. Tạo phiếu RMA hỗn hợp: Hoàn SP A (600k) + Đổi ngang SP B (400k -> 400k)
        YeuCauDoiTra rmaHonHop = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(dhHonHop.getMaDonHang())
                .loaiDoiTra("HON_HOP")
                .lyDo("Hoàn áo khoác 600k và đổi hàng lỗi quần 400k")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .items(List.of(
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctA.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("TRA_HANG_HOAN_TIEN").tinhTrangSanPham("Không ưng áo A").build(),
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctB.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btB_cungGia.getId())
                                .tinhTrangSanPham("Đổi size quần B").build()))
                .build(), khachHang.getId(), null);

        // Tiền hoàn SP A (600k * (1 - 400k/1000k)) = 360.000đ
        assertEquals(0, new BigDecimal("360000").compareTo(rmaHonHop.getSoTienHoan()),
                "Tiền hoàn SP 600k trên đơn 1tr giảm voucher 400k phải đúng 360.000đ");

        // Admin duyệt 5 bước -> doanh thu thực nhận còn lại của đơn = 600k - 360k = 240.000đ
        doiTraService.xetDuyetYeuCauRma(rmaHonHop.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rmaHonHop.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Kiểm định kho").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rmaHonHop.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI").ghiChuAdmin("Kiểm định đạt chuẩn, đã hoàn 360k phần trả & xuất kho giao món đổi")
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-REF-360K")
                .hinhAnhBill("/uploads/bills/test-360k.jpg").build(), cskhActor);

        // Ở Bước 4 (DANG_GIAO_MOI), nếu chuyển sang hoàn tiền phần đổi thất bại thì chỉ còn hoàn phần còn lại (240k = 600k - 360k)
        var dtoBuoc4 = doiTraService.layChiTietRmaTheoIdChoAdmin(rmaHonHop.getId());
        // Tổng thanh toán gốc giữ nguyên 600k; phần còn hoàn được tính từ đối soát phiếu (600k - 360k)
        assertEquals(0, new BigDecimal("600000").compareTo(dtoBuoc4.getDonHang().getTongThanhToan()));
        assertNull(dtoBuoc4.getVietQrHoanTienUrl(), "Không tạo lại QR cho 360k đã chuyển");
        assertTrue(dtoBuoc4.getVietQrChuyenHoanUrl().contains("amount=240000&"));
        assertEquals(0, new BigDecimal("240000").compareTo(dtoBuoc4.getSoTienHoanDuKienNeuChuyenHoan()),
                "Phần tiền hoàn bổ sung ở Bước 4 của HON_HOP phải loại trừ 360k đã hoàn ở Bước 3, chỉ còn 240.000đ");

        doiTraService.xetDuyetYeuCauRma(rmaHonHop.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").ghiChuAdmin("Hoàn tất hỗn hợp").build(), cskhActor);

        entityManager.flush();
        entityManager.clear();

        DonHang dhSau = donHangRepository.findById(dhHonHop.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("600000").compareTo(dhSau.getTongThanhToan()),
                "Chi tiết đơn hàng phải giữ nguyên tổng thanh toán gốc 600.000đ sau khi hoàn 360k cho SP A");
        assertEquals(0, new BigDecimal("240000").compareTo(ThongKeDoanhThuService.tinhDoanhThuThucNhan(dhSau, new BigDecimal("360000"))),
                "Doanh thu thực nhận còn lại sau khi hoàn 360k phải là 240.000đ");
    }

    @Test
    @DisplayName("16. Phiếu HON_HOP giao đổi thất bại upload bill lần 2 phải GIỮ NGUYÊN cả bill lần 1 và bill lần 2")
    void testRmaHonHop_GiaoDoiThatBai_GiuNguyenCaHaiBienLai() {
        ChiTietDonHang ctSp2 = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId())
                .maBienTheId(btGoc.getId())
                .tenSanPham("Áo Thun Lỗi Cần Hoàn Tiền")
                .maSku(btGoc.getMaSku())
                .donGia(new BigDecimal("200000"))
                .soLuong(1)
                .thanhTien(new BigDecimal("200000"))
                .build());
        donHangHoanThanh.setTongTienHang(new BigDecimal("600000"));
        donHangHoanThanh.setTongThanhToan(new BigDecimal("600000"));
        donHangRepository.saveAndFlush(donHangHoanThanh);

        YeuCauDoiTra rma = doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang())
                .loaiDoiTra("HON_HOP")
                .lyDo("1 món đổi size, 1 món hoàn tiền")
                .tenNganHang("VCB").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test-loi.jpg")
                .items(List.of(
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(chiTietDonHang.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("DOI_HANG").maBienTheMoiId(btDoi.getId())
                                .tinhTrangSanPham("Đổi size").build(),
                        ChiTietDoiTraItemRequest.builder()
                                .chiTietDonHangId(ctSp2.getId()).selected(true).soLuongTra(1)
                                .loaiYeuCauItem("TRA_HANG_HOAN_TIEN")
                                .tinhTrangSanPham("Hoàn tiền").build()))
                .build(), khachHang.getId(), null);

        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DA_TIEP_NHAN").ghiChuAdmin("Tiếp nhận").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_XU_LY").ghiChuAdmin("Kiểm định").build(), cskhActor);
        doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("DANG_GIAO_MOI").ghiChuAdmin("Hoàn lần 1 và xuất đổi")
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TXN-BILL-1")
                .hinhAnhBill("/uploads/bills/bill-lan-1.jpg").build(), cskhActor);

        // Bước 4: Giao đổi thất bại -> chuyển hoàn tiền bổ sung kèm bill lần 2
        YeuCauDoiTra ketQua = doiTraService.xetDuyetYeuCauRma(rma.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").chuyenSangHoanTien(true)
                .ghiChuAdmin("Giao đổi thất bại, hoàn bổ sung")
                .maGiaoDichNganHang("TXN-BILL-2")
                .thongTinNganHang("VCB - 0123456789 - NGUYEN TEST")
                .hinhAnhBill("/uploads/bills/bill-lan-2.jpg").build(), cskhActor);

        entityManager.flush();
        entityManager.clear();

        YeuCauDoiTra reloaded = yeuCauDoiTraRepository.findById(ketQua.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("400000").compareTo(reloaded.getSoTienHoan()));
        DonHang dhSauHaiLanChi = donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("600000").compareTo(dhSauHaiLanChi.getTongThanhToan()),
                "Tổng thanh toán gốc giữ nguyên khi hoàn tiền");
        assertEquals(0, new BigDecimal("200000").compareTo(RmaSettlement.of(dhSauHaiLanChi,
                yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(dhSauHaiLanChi.getId())).net()));
        var cacKhoanChi = lichSuTrangThaiDonHangRepository.layLichSuTheoDonHangIdAsc(donHangHoanThanh.getId())
                .stream().map(LichSuTrangThaiDonHang::getGhiChu).filter(gc -> gc.contains("Số tiền hoàn:")).toList();
        assertEquals(2, cacKhoanChi.size());
        assertTrue(cacKhoanChi.get(0).contains("Số tiền hoàn: 200000 đ") && cacKhoanChi.get(0).contains("TXN-BILL-1"));
        assertTrue(cacKhoanChi.get(1).contains("Số tiền hoàn: 200000 đ") && cacKhoanChi.get(1).contains("TXN-BILL-2"));
        List<String> bills = reloaded.getDanhSachHinhAnhBill();
        assertEquals(2, bills.size(), "Phải giữ lại cả 2 ảnh biên lai đã gửi khách");
        assertTrue(bills.contains("/uploads/bills/bill-lan-1.jpg"), "Không được làm mất bill lần 1");
        assertTrue(bills.contains("/uploads/bills/bill-lan-2.jpg"), "Phải lưu thêm bill lần 2");
    }

    private YeuCauDoiTra taoPhieu(Long dongId, String loai) {
        return doiTraService.taoYeuCauDoiTra(TaoYeuCauDoiTraRequest.builder()
                .maDonHang(donHangHoanThanh.getMaDonHang()).loaiDoiTra(loai).lyDo("Sản phẩm lỗi đường may")
                .tenNganHang("Vietcombank").soTaiKhoan("0123456789").tenChuTaiKhoan("NGUYEN TEST")
                .hinhAnhMinhChung("/uploads/rma/test.jpg")
                .items(List.of(ChiTietDoiTraItemRequest.builder().chiTietDonHangId(dongId)
                        .selected(true).soLuongTra(1).loaiYeuCauItem(loai)
                        .maBienTheMoiId("DOI_HANG".equals(loai) ? btDoi.getId() : null).build()))
                .build(), khachHang.getId(), null);
    }

    private void xuLy(YeuCauDoiTra phieu, String trangThai) {
        doiTraService.xetDuyetYeuCauRma(phieu.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi(trangThai).ghiChuAdmin("Xử lý kiểm thử")
                .ketQuaKiemDinh("CON_DUNG_DUOC").build(), cskhActor);
    }

    private void kiemDinh(YeuCauDoiTra phieu) {
        xuLy(phieu, "DA_TIEP_NHAN");
        xuLy(phieu, "DANG_XU_LY");
    }

    private void chiTien(YeuCauDoiTra phieu, boolean chuyenHoan) {
        doiTraService.xetDuyetYeuCauRma(phieu.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").chuyenSangHoanTien(chuyenHoan)
                .ketQuaKiemDinh("CON_DUNG_DUOC").maGiaoDichNganHang("TX-" + phieu.getId())
                .hinhAnhBill("/uploads/bills/test-" + phieu.getId() + ".jpg").build(), cskhActor);
    }

    private DonHang docLaiDon() {
        entityManager.flush();
        entityManager.clear();
        return donHangRepository.findById(donHangHoanThanh.getId()).orElseThrow();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"false,false,409000,DA_DOI_HANG", "true,false,409000,DA_DOI_HANG",
            "false,true,10000,DA_TRA_HANG", "true,true,10000,DA_TRA_HANG"})
    @DisplayName("COD 858.000, hai phiếu 399.000 và 449.000 đóng theo hai thứ tự, giao đổi thành công hoặc thất bại")
    void doiVaTraHaiPhieu(boolean doiTruoc, boolean doiThatBai, int thucTra, String trangThai) {
        chiTietDonHang.setSoLuong(1);
        chiTietDonHang.setDonGia(BigDecimal.valueOf(399000));
        chiTietDonHang.setThanhTien(BigDecimal.valueOf(399000));
        var aoKhoac = chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(donHangHoanThanh.getId()).maBienTheId(btGoc.getId()).maSku(btGoc.getMaSku())
                .tenSanPham("Áo khoác").soLuong(1).donGia(BigDecimal.valueOf(449000))
                .thanhTien(BigDecimal.valueOf(449000)).build());
        donHangHoanThanh.setTongTienHang(BigDecimal.valueOf(848000));
        donHangHoanThanh.setPhiVanChuyen(BigDecimal.valueOf(10000));
        donHangHoanThanh.setPhiThuHoCod(BigDecimal.valueOf(10000));
        donHangHoanThanh.setTongThanhToan(BigDecimal.valueOf(858000));
        loyaltyHoiVienService.xuLyTichDiemVaThangHang(donHangHoanThanh.getId());

        BigDecimal truocDoiTra = doanhThuThucNhanToanHeThong();
        var doi = taoPhieu(chiTietDonHang.getId(), "DOI_HANG");
        var tra = taoPhieu(aoKhoac.getId(), "TRA_HANG_HOAN_TIEN");
        kiemDinh(tra);
        kiemDinh(doi);
        xuLy(doi, "DANG_GIAO_MOI");
        assertEquals(0, BigDecimal.valueOf(858000).compareTo(docLaiDon().getTongThanhToan()));
        assertEquals(0, truocDoiTra.compareTo(doanhThuThucNhanToanHeThong()));
        if (!doiTruoc) chiTien(tra, false);
        assertEquals("DANG_DOI_TRA", docLaiDon().getTrangThaiDonHang().getMaTrangThai());
        if (doiThatBai) chiTien(doi, true);
        else xuLy(doi, "HOAN_THANH");
        if (doiTruoc) chiTien(tra, false);

        var don = docLaiDon();
        assertEquals(trangThai, don.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(0, BigDecimal.valueOf(858000).compareTo(don.getTongThanhToan()), "Giữ nguyên tổng thanh toán gốc");
        var ketQua = RmaSettlement.of(don, yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(don.getId()));
        assertEquals(0, BigDecimal.valueOf(thucTra).compareTo(ketQua.net()));
        assertEquals(0, BigDecimal.valueOf(858000).compareTo(ketQua.original()));
        assertEquals(0, BigDecimal.valueOf(858000 - thucTra).compareTo(ketQua.refunded()));
        BigDecimal giamDoanhThu = truocDoiTra.subtract(doanhThuThucNhanToanHeThong());
        assertEquals(0, BigDecimal.valueOf(doiThatBai ? 858000 : 449000).compareTo(giamDoanhThu));
        var top = chiTietDonHangRepository.findTopSanPhamTheoDoanhThu(don.getNgayTao().minusSeconds(1),
                don.getNgayTao().plusSeconds(1), "ONLINE", org.springframework.data.domain.PageRequest.of(0, 10));
        assertTrue(top.stream().noneMatch(row -> "Áo khoác".equals(row[0])));
        if (!doiThatBai) {
            var giuLai = top.stream().filter(row -> "Áo Thun RMA Test".equals(row[0])).findFirst().orElseThrow();
            assertEquals(1L, giuLai[1]);
            assertEquals(0, BigDecimal.valueOf(399000).compareTo((BigDecimal) giuLai[2]));
        }
        assertNull(don.getTrangThaiHoanTien());
        var hoSo = hoSoHoiVienRepository.findByMaKhachHangId(khachHang.getId()).orElseThrow();
        assertEquals(0, BigDecimal.valueOf(thucTra).compareTo(hoSo.getTongChiTieuNam()));
        assertNull(doiTraService.layChiTietRmaTheoIdChoAdmin(tra.getId()).getVietQrHoanTienUrl());
        assertThrows(IllegalStateException.class, () -> chiTien(tra, false));
    }

    @Test
    @DisplayName("Trả ba lần hết 300.000 sau giảm 10.000 phải hoàn đủ 290.000 và giữ đúng 30.000 phí giao")
    void traNhieuLanKhongLechDongNao() {
        chiTietDonHang.setSoLuong(3);
        chiTietDonHang.setDonGia(BigDecimal.valueOf(100000));
        chiTietDonHang.setThanhTien(BigDecimal.valueOf(300000));
        donHangHoanThanh.setTongTienHang(BigDecimal.valueOf(300000));
        donHangHoanThanh.setTienCoolcashDung(BigDecimal.valueOf(10000));
        donHangHoanThanh.setPhiVanChuyen(BigDecimal.valueOf(30000));
        donHangHoanThanh.setTongThanhToan(BigDecimal.valueOf(320000));
        for (int amount : List.of(96666, 96667, 96667)) {
            var phieu = taoPhieu(chiTietDonHang.getId(), "TRA_HANG_HOAN_TIEN");
            assertEquals(0, BigDecimal.valueOf(amount).compareTo(phieu.getSoTienHoan()));
            kiemDinh(phieu);
            chiTien(phieu, false);
        }
        var don = docLaiDon();
        assertEquals(0, BigDecimal.valueOf(320000).compareTo(don.getTongThanhToan()), "Giữ nguyên tổng thanh toán gốc");
        assertEquals(0, BigDecimal.valueOf(30000).compareTo(RmaSettlement.of(don,
                yeuCauDoiTraRepository.findByMaDonHangIdOrderByIdDesc(don.getId())).net()));
        assertEquals("DA_TRA_HANG", don.getTrangThaiDonHang().getMaTrangThai());
    }

    @Test
    void doiThatBaiKhiGiamHetTienHangKhongCanChungTuChiTienGia() {
        donHangHoanThanh.setTienGiamGia(donHangHoanThanh.getTongTienHang());
        donHangHoanThanh.setPhiVanChuyen(BigDecimal.valueOf(30000));
        donHangHoanThanh.setTongThanhToan(BigDecimal.valueOf(30000));
        var doi = taoPhieu(chiTietDonHang.getId(), "DOI_HANG");
        kiemDinh(doi);
        var ketQua = doiTraService.xetDuyetYeuCauRma(doi.getId(), XetDuyetRmaRequest.builder()
                .trangThaiMoi("HOAN_THANH").chuyenSangHoanTien(true)
                .ketQuaKiemDinh("CON_DUNG_DUOC").build(), cskhActor);
        assertFalse(ketQua.isDaChiTien());
        assertEquals(0, BigDecimal.valueOf(30000).compareTo(docLaiDon().getTongThanhToan()));
    }

    @Test
    void khongHoanChoDonChuaThanhToan() {
        donHangHoanThanh.setTrangThaiThanhToan(DonHang.TT_CHUA_THANH_TOAN);
        assertThrows(IllegalStateException.class, () -> taoPhieu(chiTietDonHang.getId(), "TRA_HANG_HOAN_TIEN"));
    }

    @Test
    void phieuTuChoiVaDaHuyKhongLamGiamTien() {
        var tuChoi = taoPhieu(chiTietDonHang.getId(), "TRA_HANG_HOAN_TIEN");
        var huy = taoPhieu(chiTietDonHang.getId(), "TRA_HANG_HOAN_TIEN");
        xuLy(tuChoi, "TU_CHOI");
        doiTraService.huyYeuCauDoiTraCuaKhach(huy.getMaYeuCauRma(), khachHang.getId(), "Không cần nữa");
        var don = docLaiDon();
        assertEquals("HOAN_THANH", don.getTrangThaiDonHang().getMaTrangThai());
        assertEquals(0, BigDecimal.valueOf(400000).compareTo(don.getTongThanhToan()));
        assertNull(doiTraService.layChiTietRmaTheoIdChoAdmin(tuChoi.getId()).getVietQrHoanTienUrl());
    }

    /** Doanh thu như Dashboard: tổng tongThanhToan các đơn tính doanh thu trừ phần đã hoàn RMA. */
    private BigDecimal doanhThuThucNhanToanHeThong() {
        return donHangRepository.tinhTongDoanhThuToanHeThong().subtract(
                ThongKeDoanhThuService.tinhTongKhauTruHoanRma(yeuCauDoiTraRepository.layDonHangCoHoanRmaToanHeThong()));
    }
}
