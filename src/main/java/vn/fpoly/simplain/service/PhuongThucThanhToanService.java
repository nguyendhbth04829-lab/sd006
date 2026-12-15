package vn.fpoly.simplain.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.PhuongThucThanhToanRequest;
import vn.fpoly.simplain.entity.PhuongThucThanhToan;
import vn.fpoly.simplain.repository.PhuongThucThanhToanRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Dịch vụ Quản lý Cổng thanh toán (US18).
 * - Tiêu chí 1: CRUD bảng phuong_thuc_thanh_toan (COD, VNPay, MoMo).
 * - Tính năng cốt lõi: Bật/Tắt cấu hình cổng thanh toán (đơn lẻ và hàng loạt).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PhuongThucThanhToanService {

    private static final long DUNG_LUONG_BIEU_TUONG_TOI_DA = 5L * 1024 * 1024; // 5MB
    private static final List<String> DUOI_ANH_HOP_LE = Arrays.asList(".jpg", ".jpeg", ".png", ".webp", ".gif");

    private final PhuongThucThanhToanRepository repository;
    private final JdbcTemplate jdbcTemplate;

    /**
     * Kiểm tra định dạng, dung lượng và lưu file ảnh biểu tượng vào thư mục uploads/.
     */
    public String luuVaValidateFileBieuTuong(MultipartFile fileBieuTuong) {
        if (fileBieuTuong == null || fileBieuTuong.isEmpty()) {
            return null;
        }

        if (fileBieuTuong.getSize() > DUNG_LUONG_BIEU_TUONG_TOI_DA) {
            throw new IllegalArgumentException("Kích thước file ảnh biểu tượng không được vượt quá 5MB!");
        }

        String tenGoc = fileBieuTuong.getOriginalFilename();
        if (tenGoc == null || tenGoc.isBlank() || !tenGoc.contains(".")) {
            throw new IllegalArgumentException("File biểu tượng tải lên không hợp lệ!");
        }

        String duoiFile = tenGoc.substring(tenGoc.lastIndexOf('.')).toLowerCase();
        if (!DUOI_ANH_HOP_LE.contains(duoiFile)) {
            throw new IllegalArgumentException(
                    "File biểu tượng tải lên phải là định dạng hình ảnh hợp lệ (JPG, PNG, WEBP, GIF, SVG)!"
            );
        }

        String contentType = fileBieuTuong.getContentType();
        if (contentType != null && !contentType.isBlank() && !contentType.toLowerCase().startsWith("image/")) {
            throw new IllegalArgumentException(
                    "Nội dung file tải lên không phải là hình ảnh hợp lệ (Content-Type: " + contentType + ")!"
            );
        }

        try {
            String tenFileAnToan = "payment_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + duoiFile;
            Path thuMucUpload = Paths.get("uploads");
            if (!Files.exists(thuMucUpload)) {
                Files.createDirectories(thuMucUpload);
            }
            Files.copy(fileBieuTuong.getInputStream(), thuMucUpload.resolve(tenFileAnToan), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + tenFileAnToan;
        } catch (IOException e) {
            throw new IllegalStateException("Lỗi khi lưu file ảnh biểu tượng lên máy chủ: " + e.getMessage());
        }
    }

    /**
     * Lấy danh sách phân trang có tìm kiếm và bộ lọc đa tiêu chí (loại cổng, từ khóa, hình thức, trạng thái).
     */
    @Transactional(readOnly = true)
    public Page<PhuongThucThanhToan> layDanhSachPhanTrang(
            String tuKhoa, String loaiCong, Boolean laTrucTuyen, Boolean kichHoat, Pageable pageable) {
        String keyword = (tuKhoa != null && !tuKhoa.trim().isEmpty()) ? tuKhoa.trim() : null;
        String provider = (loaiCong != null && !loaiCong.trim().isEmpty()) ? loaiCong.trim() : null;
        return repository.timKiemPhanTrang(keyword, provider, laTrucTuyen, kichHoat, pageable);
    }

    @Transactional(readOnly = true)
    public Page<PhuongThucThanhToan> layDanhSachPhanTrang(
            String tuKhoa, Boolean laTrucTuyen, Boolean kichHoat, Pageable pageable) {
        return layDanhSachPhanTrang(tuKhoa, null, laTrucTuyen, kichHoat, pageable);
    }

    /**
     * Lấy tất cả phương thức thanh toán.
     */
    @Transactional(readOnly = true)
    public List<PhuongThucThanhToan> layTatCa() {
        return repository.findAll();
    }

    /**
     * Lấy danh sách phương thức đang được Bật kích hoạt (phục vụ Storefront Checkout).
     */
    @Transactional(readOnly = true)
    public List<PhuongThucThanhToan> layDanhSachDangKichHoat() {
        return repository.findByKichHoatTrueOrderByIdAsc();
    }

    /**
     * Lấy thông tin chi tiết theo ID.
     */
    @Transactional(readOnly = true)
    public PhuongThucThanhToan layTheoId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID phương thức thanh toán không hợp lệ!");
        }
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phương thức thanh toán ID: " + id));
    }

    /**
     * Xác thực dữ liệu cấu hình chuyên sâu theo từng loại cổng thanh toán (US18).
     */
    public void validateCauHinhTheoLoaiCong(PhuongThucThanhToanRequest request) {
        if (request == null) return;
        String loai = request.getLoaiCong() != null ? request.getLoaiCong().trim().toUpperCase() : "KHAC";

        switch (loai) {
            case "VNPAY" -> {
                if (request.getVnpTmnCode() == null || request.getVnpTmnCode().trim().length() < 3) {
                    throw new IllegalArgumentException("Mã TMN Code của VNPay không được để trống (tối thiểu 3 ký tự)!");
                }
                if (request.getVnpHashSecret() == null || request.getVnpHashSecret().trim().length() < 8) {
                    throw new IllegalArgumentException("Chuỗi bí mật Hash Secret của VNPay không được để trống (tối thiểu 8 ký tự)!");
                }
                if (request.getVnpUrl() != null && !request.getVnpUrl().isBlank()
                        && !request.getVnpUrl().startsWith("http://") && !request.getVnpUrl().startsWith("https://")) {
                    throw new IllegalArgumentException("Địa chỉ URL cổng VNPay phải bắt đầu bằng http:// hoặc https://");
                }
            }
            case "MOMO" -> {
                if (request.getMomoPartnerCode() == null || request.getMomoPartnerCode().trim().isBlank()) {
                    throw new IllegalArgumentException("Mã đối tác (Partner Code) của Ví MoMo không được để trống!");
                }
                if (request.getMomoAccessKey() == null || request.getMomoAccessKey().trim().isBlank()) {
                    throw new IllegalArgumentException("Khóa truy cập (Access Key) của Ví MoMo không được để trống!");
                }
                if (request.getMomoSecretKey() == null || request.getMomoSecretKey().trim().isBlank()) {
                    throw new IllegalArgumentException("Khóa bảo mật (Secret Key) của Ví MoMo không được để trống!");
                }
            }
            case "VIETQR" -> {
                if (request.getSoTaiKhoan() == null || request.getSoTaiKhoan().trim().isBlank()) {
                    throw new IllegalArgumentException("Số tài khoản nhận tiền qua VietQR không được để trống!");
                }
                String stk = request.getSoTaiKhoan().trim();
                if (!stk.matches("^[0-9A-Za-z]{6,25}$")) {
                    throw new IllegalArgumentException("Số tài khoản ngân hàng không hợp lệ (từ 6 đến 25 ký tự)!");
                }
                if (request.getTenChuTaiKhoan() == null || request.getTenChuTaiKhoan().trim().isBlank()) {
                    throw new IllegalArgumentException("Tên chủ tài khoản thụ hưởng không được để trống!");
                }
                if (request.getMaNganHang() == null || request.getMaNganHang().trim().isBlank()) {
                    throw new IllegalArgumentException("Vui lòng chọn ngân hàng thụ hưởng cho VietQR!");
                }
            }
            case "COD" -> {
                if (request.getPhiThuHo() != null && request.getPhiThuHo().compareTo(java.math.BigDecimal.ZERO) < 0) {
                    throw new IllegalArgumentException("Phí thu hộ COD không thể là số âm!");
                }
                if (request.getHanMucCodToiDa() != null && request.getHanMucCodToiDa().compareTo(java.math.BigDecimal.ZERO) < 0) {
                    throw new IllegalArgumentException("Hạn mức tối đa cho phép ship COD không thể là số âm!");
                }
            }
            case "ZALOPAY" -> {
                if (request.getZaloAppId() == null || request.getZaloAppId().trim().isBlank()) {
                    throw new IllegalArgumentException("App ID của ZaloPay không được để trống!");
                }
                if (request.getZaloKey1() == null || request.getZaloKey1().trim().isBlank()) {
                    throw new IllegalArgumentException("Key 1 (Mac Key) của ZaloPay không được để trống!");
                }
            }
            case "SHOPEEPAY" -> {
                if (request.getShopeeClientId() == null || request.getShopeeClientId().trim().isBlank()) {
                    throw new IllegalArgumentException("Client ID của ShopeePay không được để trống!");
                }
                if (request.getShopeeSecretKey() == null || request.getShopeeSecretKey().trim().isBlank()) {
                    throw new IllegalArgumentException("Secret Key của ShopeePay không được để trống!");
                }
            }
            default -> {
                if (request.getCauHinh() != null && !request.getCauHinh().isBlank()) {
                    try {
                        JsonNode node = new ObjectMapper().readTree(request.getCauHinh().trim());
                        if (node == null || !node.isObject()) {
                            throw new IllegalArgumentException(
                                    "Cấu hình JSON tùy chỉnh phải là một JSON Object (VD: {\"apiKey\": \"...\", \"secretKey\": \"...\"}).");
                        }
                    } catch (IllegalArgumentException e) {
                        throw e;
                    } catch (Exception e) {
                        throw new IllegalArgumentException(
                                "Chuỗi cấu hình JSON tùy chỉnh không hợp lệ! Vui lòng nhập đúng định dạng JSON (VD: {\"apiKey\": \"...\", \"secretKey\": \"...\"}).");
                    }
                }
            }
        }
    }

    /**
     * Lấy thông tin chi tiết dưới dạng DTO có giải mã cấu hình JSON.
     */
    @Transactional(readOnly = true)
    public PhuongThucThanhToanRequest layDtoTheoId(Long id) {
        PhuongThucThanhToan entity = layTheoId(id);
        PhuongThucThanhToanRequest dto = PhuongThucThanhToanRequest.builder()
                .id(entity.getId())
                .maPhuongThuc(entity.getMaPhuongThuc())
                .tenPhuongThuc(entity.getTenPhuongThuc())
                .loaiCong(entity.getLoaiCong() != null ? entity.getLoaiCong() : "KHAC")
                .laTrucTuyen(entity.getLaTrucTuyen())
                .kichHoat(entity.getKichHoat())
                .moTa(entity.getMoTa())
                .bieuTuong(entity.getBieuTuong())
                .cauHinh(entity.getCauHinh())
                .build();
        dto.giaiMaCauHinhJson(entity.getCauHinh(), entity.getLoaiCong());
        return dto;
    }

    /**
     * Thêm mới phương thức thanh toán (C trong CRUD).
     */
    @Transactional
    public PhuongThucThanhToan them(PhuongThucThanhToanRequest request) {
        return them(request, null);
    }

    /**
     * Thêm mới phương thức thanh toán kèm tải lên file ảnh biểu tượng từ máy tính (US18).
     */
    @Transactional
    public PhuongThucThanhToan them(PhuongThucThanhToanRequest request, MultipartFile fileBieuTuong) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu phương thức thanh toán không được để trống!");
        }

        validateCauHinhTheoLoaiCong(request);

        String maChuan = request.getMaPhuongThuc() != null ? request.getMaPhuongThuc().trim().toUpperCase() : "";
        if (repository.existsByMaPhuongThucIgnoreCase(maChuan)) {
            throw new IllegalArgumentException("Mã phương thức thanh toán [" + maChuan + "] đã tồn tại trên hệ thống!");
        }

        String loaiCong = request.getLoaiCong() != null && !request.getLoaiCong().isBlank()
                ? request.getLoaiCong().trim().toUpperCase()
                : "KHAC";

        String cauHinhJson = request.dongGoiCauHinhJson();

        String bieuTuong = null;
        if (fileBieuTuong != null && !fileBieuTuong.isEmpty()) {
            bieuTuong = luuVaValidateFileBieuTuong(fileBieuTuong);
        } else if (request.getBieuTuong() != null && !request.getBieuTuong().isBlank()) {
            bieuTuong = request.getBieuTuong().trim();
        } else {
            bieuTuong = Boolean.TRUE.equals(request.getLaTrucTuyen())
                    ? "fa-solid fa-credit-card text-blue-600"
                    : "fa-solid fa-money-bill-wave text-emerald-600";
        }

        PhuongThucThanhToan entity = PhuongThucThanhToan.builder()
                .maPhuongThuc(maChuan)
                .tenPhuongThuc(request.getTenPhuongThuc().trim())
                .loaiCong(loaiCong)
                .laTrucTuyen(Boolean.TRUE.equals(request.getLaTrucTuyen()))
                .kichHoat(request.getKichHoat() == null || request.getKichHoat())
                .moTa(request.getMoTa() != null ? request.getMoTa().trim() : null)
                .bieuTuong(bieuTuong != null ? bieuTuong.trim() : null)
                .cauHinh(cauHinhJson)
                .build();

        return repository.save(entity);
    }

    /**
     * Cập nhật phương thức thanh toán (U trong CRUD).
     */
    @Transactional
    public PhuongThucThanhToan sua(Long id, PhuongThucThanhToanRequest request) {
        return sua(id, request, null);
    }

    /**
     * Cập nhật phương thức thanh toán kèm cập nhật ảnh biểu tượng mới (US18).
     */
    @Transactional
    public PhuongThucThanhToan sua(Long id, PhuongThucThanhToanRequest request, MultipartFile fileBieuTuong) {
        PhuongThucThanhToan entity = layTheoId(id);

        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật không được để trống!");
        }

        validateCauHinhTheoLoaiCong(request);

        String maChuan = request.getMaPhuongThuc() != null ? request.getMaPhuongThuc().trim().toUpperCase() : "";
        if (repository.existsByMaPhuongThucIgnoreCaseAndIdNot(maChuan, id)) {
            throw new IllegalArgumentException("Mã phương thức thanh toán [" + maChuan + "] đã được sử dụng bởi cổng khác!");
        }

        String loaiCong = request.getLoaiCong() != null && !request.getLoaiCong().isBlank()
                ? request.getLoaiCong().trim().toUpperCase()
                : (entity.getLoaiCong() != null ? entity.getLoaiCong() : "KHAC");

        String cauHinhJson = request.dongGoiCauHinhJson();

        entity.setMaPhuongThuc(maChuan);
        entity.setTenPhuongThuc(request.getTenPhuongThuc().trim());
        entity.setLoaiCong(loaiCong);
        entity.setLaTrucTuyen(Boolean.TRUE.equals(request.getLaTrucTuyen()));
        if (request.getKichHoat() != null) {
            entity.setKichHoat(request.getKichHoat());
        }
        entity.setMoTa(request.getMoTa() != null ? request.getMoTa().trim() : null);

        if (fileBieuTuong != null && !fileBieuTuong.isEmpty()) {
            String duongDanAnh = luuVaValidateFileBieuTuong(fileBieuTuong);
            entity.setBieuTuong(duongDanAnh);
        } else if (request.getBieuTuong() != null && !request.getBieuTuong().isBlank()) {
            entity.setBieuTuong(request.getBieuTuong().trim());
        }

        entity.setCauHinh(cauHinhJson);

        return repository.save(entity);
    }

    /**
     * Bật/Tắt kích hoạt cổng thanh toán (Tính năng cốt lõi US18).
     * @return trạng thái kích hoạt mới sau khi đảo
     */
    @Transactional
    public boolean batTatKichHoat(Long id) {
        return batTatKichHoat(id, null);
    }

    /**
     * Bật/Tắt kích hoạt cổng thanh toán theo trạng thái đích rõ ràng (nếu null thì đảo trạng thái).
     */
    @Transactional
    public boolean batTatKichHoat(Long id, Boolean kichHoatMucTieu) {
        PhuongThucThanhToan entity = layTheoId(id);
        boolean trangThaiMoi = (kichHoatMucTieu != null)
                ? kichHoatMucTieu
                : !Boolean.TRUE.equals(entity.getKichHoat());
        entity.setKichHoat(trangThaiMoi);
        repository.save(entity);
        log.info("Admin đã {} cổng thanh toán [{} - {}]",
                trangThaiMoi ? "BẬT" : "TẮT", entity.getMaPhuongThuc(), entity.getTenPhuongThuc());
        return trangThaiMoi;
    }

    /**
     * Thao tác hàng loạt: Bật hoặc Tắt kích hoạt nhiều cổng thanh toán.
     */
    @Transactional
    public int capNhatKichHoatHangLoat(List<Long> ids, boolean kichHoat) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Long id : ids) {
            if (id != null && repository.existsById(id)) {
                PhuongThucThanhToan entity = repository.findById(id).orElse(null);
                if (entity != null) {
                    entity.setKichHoat(kichHoat);
                    repository.save(entity);
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Xóa phương thức thanh toán (D trong CRUD).
     * Chặn xóa an toàn nếu đã phát sinh dữ liệu trong giao_dich_thanh_toan.
     */
    @Transactional
    public void xoa(Long id) {
        PhuongThucThanhToan entity = layTheoId(id);

        long soGiaoDich = demGiaoDichPhatSinh(id);
        long soDonHang = demDonHangThamChieu(id);
        if (soGiaoDich > 0 || soDonHang > 0) {
            throw new IllegalStateException("Không thể xóa cổng thanh toán [" + entity.getTenPhuongThuc()
                    + "] vì đã có " + Math.max(soDonHang, soGiaoDich)
                    + " đơn hàng / giao dịch lịch sử tham chiếu! Bạn có thể chọn [Tắt kích hoạt] thay vì xóa.");
        }

        repository.delete(entity);
        log.info("Admin đã xóa cổng thanh toán ID: {}, Mã: {}", id, entity.getMaPhuongThuc());
    }

    /**
     * Thao tác hàng loạt: Xóa nhiều phương thức thanh toán được chọn.
     */
    @Transactional
    public List<String> xoaHangLoat(List<Long> ids) {
        List<String> thongBaoLoi = new ArrayList<>();
        if (ids == null || ids.isEmpty()) {
            return thongBaoLoi;
        }

        for (Long id : ids) {
            try {
                xoa(id);
            } catch (Exception e) {
                thongBaoLoi.add("Mục ID " + id + ": " + e.getMessage());
            }
        }
        return thongBaoLoi;
    }

    /**
     * Đếm số lượng giao dịch đã phát sinh tham chiếu đến cổng thanh toán.
     */
    private long demGiaoDichPhatSinh(Long phuongThucId) {
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM giao_dich_thanh_toan WHERE ma_phuong_thuc_id = ?",
                    Long.class, phuongThucId);
            return count != null ? count : 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * Đếm số lượng đơn hàng tham chiếu đến phương thức thanh toán (kể cả đơn COD/Tiền mặt không qua bảng giao_dich_thanh_toan).
     */
    private long demDonHangThamChieu(Long phuongThucId) {
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM don_hang WHERE ma_phuong_thuc_id = ?",
                    Long.class, phuongThucId);
            return count != null ? count : 0L;
        } catch (Exception e) {
            return 0L;
        }
    }
}
