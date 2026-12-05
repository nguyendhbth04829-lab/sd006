package vn.fpoly.simplain.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.entity.BoSuuTap;
import vn.fpoly.simplain.repository.BoSuuTapRepository;
import vn.fpoly.simplain.util.TepTaiLenAnToan;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Dịch vụ xử lý nghiệp vụ và Validate chuyên nghiệp cho Quản lý Bộ sưu tập kèm Banner (US06).
 *
 * <p>Đáp ứng tiêu chí US06:
 * 1. CRUD bo_suu_tap kèm tải lên hình ảnh Banner chiến dịch.
 * 2. Validate chặt chẽ tên bộ sưu tập, chuẩn URL slug, không trùng lặp dữ liệu.
 * 3. Validate file ảnh Banner tải lên (chỉ chấp nhận JPG, JPEG, PNG, WEBP, GIF và dung lượng tối đa 5MB).
 * 4. Quản lý gán / gỡ sản phẩm vào bộ sưu tập qua JdbcTemplate khi bảng san_pham đã được khởi tạo.
 * 5. Bảo vệ toàn vẹn dữ liệu khi xóa: Không cho xóa bộ sưu tập đang có sản phẩm gắn vào.
 */
@Service
public class BoSuuTapService {

    private static final long DUNG_LUONG_BANNER_TOI_DA = 5L * 1024 * 1024; // 5MB
    private static final String ANH_SAN_PHAM_MAC_DINH = "/images/tam/san-pham.jpg";

    private final BoSuuTapRepository boSuuTapRepository;
    private final JdbcTemplate jdbcTemplate;

    /**
     * DTO gọn nhẹ đại diện thông tin sản phẩm hiển thị trên trang chi tiết/gán sản phẩm của Bộ sưu tập,
     * giúp module Bộ sưu tập hoạt động độc lập trước khi module Sản phẩm hoàn tất.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SanPhamTomTat {
        private Long id;
        private String maSanPham;
        private String tenSanPham;
        private String anhDaiDienUrl;
        private Long maDanhMucId;
        private String tenDanhMuc;
        private String tenBoSuuTap;
        private BigDecimal giaCoBan;
        private long tongTonKho;
        private Boolean kichHoat;
    }

    @Autowired
    public BoSuuTapService(BoSuuTapRepository boSuuTapRepository, JdbcTemplate jdbcTemplate) {
        this.boSuuTapRepository = boSuuTapRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Thống kê tổng số lượng bộ sưu tập, số BST có banner, đang hoạt động và tổng số sản phẩm trong BST.
     */
    @Transactional(readOnly = true)
    public Map<String, Long> demThongKe() {
        Map<String, Long> stats = new HashMap<>();
        List<BoSuuTap> all = boSuuTapRepository.findAll();
        long tongSo = all.size();
        long soDangHoatDong = all.stream()
                .filter(b -> Boolean.TRUE.equals(b.getKichHoat()))
                .count();
        long soCoBanner = all.stream()
                .filter(b -> b.getHinhBannerUrl() != null && !b.getHinhBannerUrl().isBlank())
                .count();
        Long tongSp = 0L;
        if (coCot("san_pham", "ma_bo_suu_tap_id")) {
            try {
                tongSp = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM [san_pham] WHERE [ma_bo_suu_tap_id] IS NOT NULL",
                        Long.class
                );
            } catch (Exception ignored) {
            }
        }
        stats.put("tongSo", tongSo);
        stats.put("soDangHoatDong", soDangHoatDong);
        stats.put("soCoBanner", soCoBanner);
        stats.put("tongSanPhamTrongBST", tongSp != null ? tongSp : 0L);
        return stats;
    }

    /**
     * Đếm số lượng sản phẩm nhóm theo từng bộ sưu tập (SQL đơn gom nhóm tối ưu).
     */
    public Map<Long, Long> demSoSanPhamTheoBoSuuTap() {
        Map<Long, Long> map = new HashMap<>();
        if (!coCot("san_pham", "ma_bo_suu_tap_id")) {
            return map;
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT [ma_bo_suu_tap_id], COUNT(*) as cnt FROM [san_pham] WHERE [ma_bo_suu_tap_id] IS NOT NULL GROUP BY [ma_bo_suu_tap_id]"
            );
            for (Map<String, Object> row : rows) {
                Long bstId = ((Number) row.get("ma_bo_suu_tap_id")).longValue();
                Long cnt = ((Number) row.get("cnt")).longValue();
                map.put(bstId, cnt);
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    /**
     * Lấy danh sách bộ sưu tập có phân trang, tìm kiếm theo từ khóa và lọc theo trạng thái.
     */
    @Transactional(readOnly = true)
    public Page<BoSuuTap> layDanhSachPhanTrang(String tuKhoa, Boolean kichHoat, Pageable pageable) {
        String tuKhoaChuan = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        Page<BoSuuTap> page = boSuuTapRepository.timKiemPhanTrang(tuKhoaChuan, kichHoat, pageable);
        Map<Long, Long> countMap = demSoSanPhamTheoBoSuuTap();
        page.getContent().forEach(b -> b.setSoSanPham(countMap.getOrDefault(b.getId(), 0L)));
        return page;
    }

    /**
     * Lấy danh sách tất cả các bộ sưu tập.
     */
    @Transactional(readOnly = true)
    public List<BoSuuTap> layTatCa() {
        List<BoSuuTap> list = boSuuTapRepository.findAll();
        Map<Long, Long> countMap = demSoSanPhamTheoBoSuuTap();
        list.forEach(b -> b.setSoSanPham(countMap.getOrDefault(b.getId(), 0L)));
        return list;
    }

    /**
     * Lấy thông tin bộ sưu tập theo ID.
     */
    @Transactional(readOnly = true)
    public BoSuuTap layTheoId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID bộ sưu tập không được để trống!");
        }
        BoSuuTap bst = boSuuTapRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bộ sưu tập với ID: " + id));
        bst.setSoSanPham(demSoSanPhamThuocBoSuuTap(id));
        return bst;
    }

    /**
     * Lấy thông tin bộ sưu tập theo đường dẫn slug.
     */
    @Transactional(readOnly = true)
    public BoSuuTap layTheoSlug(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new IllegalArgumentException("Đường dẫn slug không được để trống!");
        }
        BoSuuTap bst = boSuuTapRepository.findByDuongDanSlug(slug.trim())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bộ sưu tập với slug: " + slug));
        bst.setSoSanPham(demSoSanPhamThuocBoSuuTap(bst.getId()));
        return bst;
    }

    /**
     * Lấy danh sách các sản phẩm đang thuộc một bộ sưu tập.
     */
    @Transactional(readOnly = true)
    public List<SanPhamTomTat> layDanhSachSanPhamTrongBST(Long boSuuTapId) {
        if (boSuuTapId == null || !coCot("san_pham", "ma_bo_suu_tap_id")) {
            return Collections.emptyList();
        }
        return truyVanSanPhamTomTat("sp.[ma_bo_suu_tap_id] = ?", List.of(boSuuTapId));
    }

    /**
     * Lấy danh sách sản phẩm khả dụng để thêm vào bộ sưu tập (chưa thuộc BST này, lọc tùy chọn theo từ khóa/danh mục).
     */
    @Transactional(readOnly = true)
    public List<SanPhamTomTat> layDanhSachSanPhamKhaDung(Long boSuuTapIdHienTai, String tuKhoa, Long maDanhMucId) {
        if (!coCot("san_pham", "ma_bo_suu_tap_id")) {
            return Collections.emptyList();
        }
        StringBuilder where = new StringBuilder("sp.[kich_hoat] = 1");
        List<Object> params = new ArrayList<>();
        if (boSuuTapIdHienTai != null) {
            where.append(" AND (sp.[ma_bo_suu_tap_id] IS NULL OR sp.[ma_bo_suu_tap_id] <> ?)");
            params.add(boSuuTapIdHienTai);
        }
        if (maDanhMucId != null) {
            where.append(" AND sp.[ma_danh_muc_id] = ?");
            params.add(maDanhMucId);
        }
        if (tuKhoa != null && !tuKhoa.isBlank()) {
            String pattern = "%" + tuKhoa.trim().toLowerCase(Locale.ROOT) + "%";
            where.append(" AND (LOWER(sp.[ten_san_pham]) LIKE ? OR LOWER(sp.[ma_san_pham]) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
        }
        return truyVanSanPhamTomTat(where.toString(), params);
    }

    private List<SanPhamTomTat> truyVanSanPhamTomTat(String whereClause, List<Object> params) {
        String anhExpr = coBang("hinh_anh")
                ? "(SELECT TOP 1 ha.[duong_dan_anh] FROM [hinh_anh] ha WHERE ha.[ma_san_pham_id] = sp.[id] ORDER BY ha.[la_anh_dai_dien] DESC, ha.[thu_tu] ASC, ha.[id] ASC)"
                : "NULL";
        String tonKhoExpr = coBang("bien_the_san_pham")
                ? "COALESCE((SELECT SUM(CAST(bt.[so_luong] AS BIGINT)) FROM [bien_the_san_pham] bt WHERE bt.[ma_san_pham_id] = sp.[id] AND (bt.[kich_hoat] = 1 OR bt.[kich_hoat] IS NULL)), 0)"
                : "0";
        String sql = "SELECT sp.[id], sp.[ma_san_pham], sp.[ten_san_pham], " + anhExpr + " AS anh_dai_dien_url, " +
                "sp.[ma_danh_muc_id], dm.[ten_danh_muc], bst.[ten_bo_suu_tap], " +
                "COALESCE(sp.[gia_co_ban], 0) AS gia_co_ban, " + tonKhoExpr + " AS tong_ton_kho, " +
                "COALESCE(sp.[kich_hoat], 1) AS kich_hoat " +
                "FROM [san_pham] sp " +
                "LEFT JOIN [danh_muc] dm ON dm.[id] = sp.[ma_danh_muc_id] " +
                "LEFT JOIN [bo_suu_tap] bst ON bst.[id] = sp.[ma_bo_suu_tap_id] " +
                "WHERE " + whereClause + " ORDER BY sp.[id] DESC";
        try {
            return jdbcTemplate.query(sql, (rs, rowNum) -> {
                String anh = rs.getString("anh_dai_dien_url");
                BigDecimal gia = rs.getBigDecimal("gia_co_ban");
                return SanPhamTomTat.builder()
                        .id(rs.getLong("id"))
                        .maSanPham(rs.getString("ma_san_pham"))
                        .tenSanPham(rs.getString("ten_san_pham"))
                        .anhDaiDienUrl((anh != null && !anh.isBlank()) ? anh : ANH_SAN_PHAM_MAC_DINH)
                        .maDanhMucId((Long) rs.getObject("ma_danh_muc_id"))
                        .tenDanhMuc(rs.getString("ten_danh_muc"))
                        .tenBoSuuTap(rs.getString("ten_bo_suu_tap"))
                        .giaCoBan(gia != null ? gia : BigDecimal.ZERO)
                        .tongTonKho(rs.getLong("tong_ton_kho"))
                        .kichHoat(rs.getBoolean("kich_hoat"))
                        .build();
            }, params.toArray());
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    /**
     * Thêm hàng loạt sản phẩm vào bộ sưu tập.
     */
    @Transactional
    public int themSanPhamVaoBoSuuTap(Long boSuuTapId, List<Long> sanPhamIds) {
        BoSuuTap bst = layTheoId(boSuuTapId);
        if (sanPhamIds == null || sanPhamIds.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng tích chọn ít nhất 1 sản phẩm để thêm vào bộ sưu tập!");
        }
        if (!coCot("san_pham", "ma_bo_suu_tap_id")) {
            throw new IllegalStateException("Bảng sản phẩm chưa sẵn sàng để gán vào bộ sưu tập!");
        }
        int updated = 0;
        for (Long spId : sanPhamIds) {
            if (spId != null) {
                updated += jdbcTemplate.update(
                        "UPDATE [san_pham] SET [ma_bo_suu_tap_id] = ? WHERE [id] = ?",
                        bst.getId(), spId);
            }
        }
        return updated;
    }

    /**
     * Gỡ bỏ một sản phẩm khỏi bộ sưu tập (trả về trạng thái chưa gán BST).
     */
    @Transactional
    public void xoaSanPhamKhoiBoSuuTap(Long boSuuTapId, Long sanPhamId) {
        if (sanPhamId == null) {
            throw new IllegalArgumentException("ID sản phẩm không được để trống!");
        }
        if (!coCot("san_pham", "ma_bo_suu_tap_id")) {
            return;
        }
        jdbcTemplate.update(
                "UPDATE [san_pham] SET [ma_bo_suu_tap_id] = NULL WHERE [id] = ? AND [ma_bo_suu_tap_id] = ?",
                sanPhamId, boSuuTapId);
    }

    /**
     * Thêm mới bộ sưu tập kèm upload ảnh Banner.
     */
    @Transactional
    public BoSuuTap them(BoSuuTap boSuuTap, MultipartFile fileBanner) {
        chuanHoaVaValidateCoBan(boSuuTap);

        if (boSuuTapRepository.existsByTenBoSuuTapIgnoreCase(boSuuTap.getTenBoSuuTap())) {
            throw new IllegalArgumentException("Tên bộ sưu tập [" + boSuuTap.getTenBoSuuTap() + "] đã tồn tại trên hệ thống!");
        }

        if (boSuuTapRepository.existsByDuongDanSlugIgnoreCase(boSuuTap.getDuongDanSlug())) {
            throw new IllegalArgumentException("Đường dẫn slug [" + boSuuTap.getDuongDanSlug() + "] đã được sử dụng!");
        }

        if (fileBanner != null && !fileBanner.isEmpty()) {
            String duongDanBanner = luuVaValidateFileBanner(fileBanner);
            boSuuTap.setHinhBannerUrl(duongDanBanner);
        } else if (boSuuTap.getHinhBannerUrl() != null && !boSuuTap.getHinhBannerUrl().isBlank()) {
            boSuuTap.setHinhBannerUrl(boSuuTap.getHinhBannerUrl().trim());
        }

        return boSuuTapRepository.save(boSuuTap);
    }

    /**
     * Cập nhật bộ sưu tập kèm thay đổi hoặc giữ nguyên ảnh Banner.
     */
    @Transactional
    public BoSuuTap sua(Long id, BoSuuTap duLieuMoi, MultipartFile fileBanner) {
        BoSuuTap hienTai = layTheoId(id);
        chuanHoaVaValidateCoBan(duLieuMoi);

        if (boSuuTapRepository.existsByTenBoSuuTapIgnoreCaseAndIdNot(duLieuMoi.getTenBoSuuTap(), id)) {
            throw new IllegalArgumentException("Tên bộ sưu tập [" + duLieuMoi.getTenBoSuuTap() + "] đã tồn tại ở bộ sưu tập khác!");
        }

        if (boSuuTapRepository.existsByDuongDanSlugIgnoreCaseAndIdNot(duLieuMoi.getDuongDanSlug(), id)) {
            throw new IllegalArgumentException("Đường dẫn slug [" + duLieuMoi.getDuongDanSlug() + "] đã được sử dụng ở bộ sưu tập khác!");
        }

        if (fileBanner != null && !fileBanner.isEmpty()) {
            String duongDanBannerMoi = luuVaValidateFileBanner(fileBanner);
            hienTai.setHinhBannerUrl(duongDanBannerMoi);
        } else if (duLieuMoi.getHinhBannerUrl() != null && !duLieuMoi.getHinhBannerUrl().isBlank()) {
            hienTai.setHinhBannerUrl(duLieuMoi.getHinhBannerUrl().trim());
        }

        hienTai.setTenBoSuuTap(duLieuMoi.getTenBoSuuTap());
        hienTai.setDuongDanSlug(duLieuMoi.getDuongDanSlug());
        hienTai.setKichHoat(duLieuMoi.getKichHoat());

        return boSuuTapRepository.save(hienTai);
    }

    /**
     * Đổi nhanh trạng thái Kích hoạt / Đã ẩn của bộ sưu tập.
     */
    @Transactional
    public BoSuuTap doiTrangThai(Long id) {
        BoSuuTap bst = layTheoId(id);
        boolean trangThaiMoi = (bst.getKichHoat() == null || !bst.getKichHoat());
        bst.setKichHoat(trangThaiMoi);
        return boSuuTapRepository.save(bst);
    }

    /**
     * Xóa bộ sưu tập có kiểm tra ràng buộc sản phẩm đang sử dụng.
     */
    @Transactional
    public void xoa(Long id) {
        BoSuuTap bst = layTheoId(id);

        long soSanPham = demSoSanPhamThuocBoSuuTap(id);
        if (soSanPham > 0) {
            throw new IllegalStateException(
                    "Không thể xóa bộ sưu tập [" + bst.getTenBoSuuTap() + "] vì đang có " + soSanPham + " sản phẩm thuộc bộ sưu tập này!"
            );
        }

        try {
            boSuuTapRepository.delete(bst);
            boSuuTapRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException(
                    "Không thể xóa bộ sưu tập [" + bst.getTenBoSuuTap() + "] do đang có sản phẩm tham chiếu trên hệ thống!"
            );
        }
    }

    /**
     * Kiểm tra định dạng, dung lượng và lưu file ảnh Banner vào thư mục uploads/.
     */
    public String luuVaValidateFileBanner(MultipartFile fileBanner) {
        if (fileBanner.getSize() > DUNG_LUONG_BANNER_TOI_DA) {
            throw new IllegalArgumentException("Kích thước file ảnh banner không được vượt quá 5MB!");
        }

        String tenGoc = fileBanner.getOriginalFilename();
        if (tenGoc == null || tenGoc.isBlank() || !tenGoc.contains(".")) {
            throw new IllegalArgumentException("File banner tải lên không hợp lệ!");
        }

        String duoiFile = tenGoc.substring(tenGoc.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        if (!TepTaiLenAnToan.DUOI_ANH_HOP_LE.contains(duoiFile)) {
            throw new IllegalArgumentException(
                    "File banner tải lên phải là định dạng hình ảnh hợp lệ (JPG, PNG, WEBP, GIF)!"
            );
        }

        String contentType = fileBanner.getContentType();
        if (contentType != null && !contentType.isBlank() && !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException(
                    "Nội dung file tải lên không phải là hình ảnh hợp lệ (Content-Type: " + contentType + ")!"
            );
        }
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("svg")) {
            throw new IllegalArgumentException("File banner tải lên phải là định dạng hình ảnh hợp lệ (JPG, PNG, WEBP, GIF)!");
        }

        try {
            String tenFileAnToan = TepTaiLenAnToan.taoTenTep("banner", duoiFile);
            Path thuMucUpload = Paths.get("uploads");
            if (!Files.exists(thuMucUpload)) {
                Files.createDirectories(thuMucUpload);
            }
            Files.copy(fileBanner.getInputStream(), thuMucUpload.resolve(tenFileAnToan), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + tenFileAnToan;
        } catch (IOException e) {
            throw new IllegalStateException("Lỗi khi lưu file ảnh banner lên máy chủ: " + e.getMessage());
        }
    }

    private void chuanHoaVaValidateCoBan(BoSuuTap bst) {
        if (bst == null) {
            throw new IllegalArgumentException("Dữ liệu bộ sưu tập không được để trống!");
        }

        String ten = bst.getTenBoSuuTap() != null ? bst.getTenBoSuuTap().trim() : "";
        if (ten.isEmpty()) {
            throw new IllegalArgumentException("Tên bộ sưu tập không được để trống!");
        }
        if (ten.length() < 2 || ten.length() > 150) {
            throw new IllegalArgumentException("Tên bộ sưu tập phải từ 2 đến 150 ký tự!");
        }
        bst.setTenBoSuuTap(ten);

        String slug = bst.getDuongDanSlug() != null ? bst.getDuongDanSlug().trim().toLowerCase() : "";
        if (slug.isEmpty()) {
            throw new IllegalArgumentException("Đường dẫn slug không được để trống!");
        }
        if (!slug.matches("^[a-z0-9]+(-[a-z0-9]+)*$")) {
            throw new IllegalArgumentException("Slug chỉ gồm chữ thường không dấu, chữ số và dấu gạch ngang (VD: bst-thu-dong-2026)!");
        }
        bst.setDuongDanSlug(slug);

        if (bst.getKichHoat() == null) {
            bst.setKichHoat(true);
        }
    }

    public long demSoSanPhamThuocBoSuuTap(Long boSuuTapId) {
        if (!coCot("san_pham", "ma_bo_suu_tap_id")) {
            return 0L;
        }
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM [san_pham] WHERE [ma_bo_suu_tap_id] = ?",
                    Long.class,
                    boSuuTapId
            );
            return count != null ? count : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private boolean coBang(String tenBang) {
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = LOWER(?)",
                    Long.class, tenBang);
            return cnt != null && cnt > 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean coCot(String tenBang, String tenCot) {
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE LOWER(TABLE_NAME) = LOWER(?) AND LOWER(COLUMN_NAME) = LOWER(?)",
                    Long.class, tenBang, tenCot);
            return cnt != null && cnt > 0;
        } catch (Exception ignored) {
            return false;
        }
    }
}
