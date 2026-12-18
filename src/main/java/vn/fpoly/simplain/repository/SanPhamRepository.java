package vn.fpoly.simplain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.fpoly.simplain.entity.SanPham;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Kho dữ liệu cho thực thể Sản phẩm [san_pham] (US08, US10).
 */
@Repository
public interface SanPhamRepository extends JpaRepository<SanPham, Long> {
//
    /**
     * Tìm kiếm phân trang sản phẩm theo từ khóa (mã SP, tên SP, slug, chất liệu, form dáng),
     * lọc theo danh mục, bộ sưu tập, form dáng, chất liệu, khoảng giá và trạng thái kinh doanh.
     */
    @Query("SELECT sp FROM SanPham sp WHERE " +
           "(:tuKhoa IS NULL OR :tuKhoa = '' OR " +
           " LOWER(sp.maSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " LOWER(sp.tenSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " LOWER(sp.duongDanSlug) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " (sp.chatLieu IS NOT NULL AND LOWER(sp.chatLieu) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))) OR " +
           " (sp.formDang IS NOT NULL AND LOWER(sp.formDang) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btTk WHERE btTk.maSanPhamId = sp.id AND (" +
           "   LOWER(btTk.maSku) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           "   (btTk.maVachBarcode IS NOT NULL AND LOWER(btTk.maVachBarcode) LIKE LOWER(CONCAT('%', :tuKhoa, '%')))" +
           " ))) AND " +
           "(:maDanhMucId IS NULL OR sp.maDanhMucId = :maDanhMucId) AND " +
           "(:maBoSuuTapId IS NULL OR sp.maBoSuuTapId = :maBoSuuTapId) AND " +
           "(:formDang IS NULL OR :formDang = '' OR LOWER(sp.formDang) = LOWER(:formDang)) AND " +
           "(:chatLieu IS NULL OR :chatLieu = '' OR LOWER(sp.chatLieu) LIKE LOWER(CONCAT('%', :chatLieu, '%'))) AND " +
           "(:maChatLieuId IS NULL OR sp.maChatLieuId = :maChatLieuId) AND " +
           "((:giaTu IS NULL AND :giaDen IS NULL) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btGia WHERE btGia.maSanPhamId = sp.id AND (:giaTu IS NULL OR btGia.giaBan >= :giaTu) AND (:giaDen IS NULL OR btGia.giaBan <= :giaDen)) OR " +
           " (NOT EXISTS (SELECT 1 FROM BienTheSanPham btAny WHERE btAny.maSanPhamId = sp.id) AND (:giaTu IS NULL OR sp.giaCoBan >= :giaTu) AND (:giaDen IS NULL OR sp.giaCoBan <= :giaDen))) AND " +
           "(:kichHoat IS NULL OR sp.kichHoat = :kichHoat)")
    Page<SanPham> timKiemPhanTrang(@Param("tuKhoa") String tuKhoa,
                                   @Param("maDanhMucId") Long maDanhMucId,
                                   @Param("maBoSuuTapId") Long maBoSuuTapId,
                                   @Param("formDang") String formDang,
                                   @Param("chatLieu") String chatLieu,
                                   @Param("maChatLieuId") Long maChatLieuId,
                                   @Param("giaTu") BigDecimal giaTu,
                                   @Param("giaDen") BigDecimal giaDen,
                                   @Param("kichHoat") Boolean kichHoat,
                                   Pageable pageable);

    default Page<SanPham> timKiemPhanTrang(String tuKhoa, Long maDanhMucId, Long maBoSuuTapId, String formDang, Boolean kichHoat, Pageable pageable) {
        return timKiemPhanTrang(tuKhoa, maDanhMucId, maBoSuuTapId, formDang, null, null, null, null, kichHoat, pageable);
    }

    /**
     * Danh sách sản phẩm ở trang quản trị.
     * - Danh mục: lọc theo cả danh mục con cháu (dsDanhMucId đã gồm id gốc và con cháu; locDanhMuc = false thì bỏ qua).
     * - tinhTrangKho: "het-hang" = không còn biến thể đang bán nào có hàng;
     *   "sap-het" = vẫn còn hàng nhưng có biến thể đang bán tồn &lt;= nguong.
     */
    @Query("SELECT sp FROM SanPham sp WHERE " +
           "(:tuKhoa IS NULL OR " +
           " LOWER(sp.maSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " LOWER(sp.tenSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btTk WHERE btTk.maSanPhamId = sp.id AND (" +
           "   LOWER(btTk.maSku) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           "   (btTk.maVachBarcode IS NOT NULL AND LOWER(btTk.maVachBarcode) LIKE LOWER(CONCAT('%', :tuKhoa, '%')))" +
           " ))) AND " +
           "(:locDanhMuc = false OR sp.maDanhMucId IN :dsDanhMucId) AND " +
           "(:maBoSuuTapId IS NULL OR sp.maBoSuuTapId = :maBoSuuTapId) AND " +
           "(:formDang IS NULL OR LOWER(sp.formDang) = LOWER(:formDang)) AND " +
           "(:maChatLieuId IS NULL OR sp.maChatLieuId = :maChatLieuId) AND " +
           // Khoảng giá: khớp khi có ít nhất một biến thể có giá bán trong khoảng (sản phẩm chưa có biến thể thì xét giá cơ bản)
           "((:giaTu IS NULL AND :giaDen IS NULL) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btGia WHERE btGia.maSanPhamId = sp.id AND (:giaTu IS NULL OR btGia.giaBan >= :giaTu) AND (:giaDen IS NULL OR btGia.giaBan <= :giaDen)) OR " +
           " (NOT EXISTS (SELECT 1 FROM BienTheSanPham btAny WHERE btAny.maSanPhamId = sp.id) AND (:giaTu IS NULL OR sp.giaCoBan >= :giaTu) AND (:giaDen IS NULL OR sp.giaCoBan <= :giaDen))) AND " +
           "(:kichHoat IS NULL OR sp.kichHoat = :kichHoat) AND " +
           "(:tinhTrangKho IS NULL OR " +
           " (:tinhTrangKho = 'het-hang' AND NOT EXISTS (SELECT 1 FROM BienTheSanPham b1 WHERE b1.maSanPhamId = sp.id AND b1.kichHoat = true AND b1.soLuong > 0)) OR " +
           " (:tinhTrangKho = 'sap-het' AND EXISTS (SELECT 1 FROM BienTheSanPham b2 WHERE b2.maSanPhamId = sp.id AND b2.kichHoat = true AND b2.soLuong > 0) " +
           "   AND EXISTS (SELECT 1 FROM BienTheSanPham b3 WHERE b3.maSanPhamId = sp.id AND b3.kichHoat = true AND b3.soLuong <= :nguong)))")
    Page<SanPham> timKiemQuanTri(@Param("tuKhoa") String tuKhoa,
                                 @Param("locDanhMuc") boolean locDanhMuc,
                                 @Param("dsDanhMucId") java.util.Collection<Long> dsDanhMucId,
                                 @Param("maBoSuuTapId") Long maBoSuuTapId,
                                 @Param("formDang") String formDang,
                                 @Param("maChatLieuId") Long maChatLieuId,
                                 @Param("giaTu") BigDecimal giaTu,
                                 @Param("giaDen") BigDecimal giaDen,
                                 @Param("kichHoat") Boolean kichHoat,
                                 @Param("tinhTrangKho") String tinhTrangKho,
                                 @Param("nguong") int nguong,
                                 Pageable pageable);

    /**
     * Tìm kiếm và lọc danh sách sản phẩm trên Storefront cho Khách hàng (US10):
     * - Chỉ hiển thị sản phẩm đang mở bán (kichHoat = true) và đã có ít nhất 1 biến thể đang kích hoạt.
     * - Tìm kiếm text (tuKhoa): khớp mã SP, tên SP, slug, chất liệu, form dáng, mô tả hoặc mã SKU.
     * - Bộ lọc theo Danh mục (hỗ trợ cả danh mục cha và danh mục con thông qua danhSachDanhMucId).
     * - Bộ lọc theo Bộ sưu tập (maBoSuuTapId).
     * - Bộ lọc theo Khoảng giá (giaTu, giaDen) kiểm tra trên giá cơ bản và giá bán biến thể.
     * - Bộ lọc theo Màu sắc (maMauSacId) và Kích thước/Size (maKichThuocId) từ bảng biến thể SKU.
     */
    @Query("SELECT sp FROM SanPham sp WHERE sp.kichHoat = true AND " +
           "EXISTS (SELECT 1 FROM BienTheSanPham btTonTai WHERE btTonTai.maSanPhamId = sp.id AND btTonTai.kichHoat = true) AND " +
           "(:tuKhoa IS NULL OR :tuKhoa = '' OR " +
           " LOWER(sp.maSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " LOWER(sp.tenSanPham) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " LOWER(sp.duongDanSlug) LIKE LOWER(CONCAT('%', :tuKhoa, '%')) OR " +
           " (sp.chatLieu IS NOT NULL AND LOWER(sp.chatLieu) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))) OR " +
           " (sp.formDang IS NOT NULL AND LOWER(sp.formDang) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))) OR " +
           " (sp.moTaChiTiet IS NOT NULL AND sp.moTaChiTiet LIKE CONCAT('%', :tuKhoa, '%')) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btTk WHERE btTk.maSanPhamId = sp.id AND btTk.kichHoat = true AND LOWER(btTk.maSku) LIKE LOWER(CONCAT('%', :tuKhoa, '%')))) AND " +
           "(:locTheoDanhMuc = false OR sp.maDanhMucId IN :danhSachDanhMucId) AND " +
           "(:maBoSuuTapId IS NULL OR sp.maBoSuuTapId = :maBoSuuTapId) AND " +
           "((:giaTu IS NULL AND :giaDen IS NULL) OR " +
           " EXISTS (SELECT 1 FROM BienTheSanPham btGia WHERE btGia.maSanPhamId = sp.id AND btGia.kichHoat = true AND (:giaTu IS NULL OR btGia.giaBan >= :giaTu) AND (:giaDen IS NULL OR btGia.giaBan <= :giaDen)) OR " +
           " (NOT EXISTS (SELECT 1 FROM BienTheSanPham btAny WHERE btAny.maSanPhamId = sp.id AND btAny.kichHoat = true) AND (:giaTu IS NULL OR sp.giaCoBan >= :giaTu) AND (:giaDen IS NULL OR sp.giaCoBan <= :giaDen))) AND " +
           "(:maMauSacId IS NULL OR EXISTS (SELECT 1 FROM BienTheSanPham btMau WHERE btMau.maSanPhamId = sp.id AND btMau.kichHoat = true AND btMau.maMauSacId = :maMauSacId)) AND " +
           "(:maKichThuocId IS NULL OR EXISTS (SELECT 1 FROM BienTheSanPham btSize WHERE btSize.maSanPhamId = sp.id AND btSize.kichHoat = true AND btSize.maKichThuocId = :maKichThuocId)) AND " +
           "(:gioiTinh IS NULL OR sp.gioiTinh IN :danhSachGioiTinh)")
    Page<SanPham> timKiemStorefront(@Param("tuKhoa") String tuKhoa,
                                    @Param("locTheoDanhMuc") boolean locTheoDanhMuc,
                                    @Param("danhSachDanhMucId") List<Long> danhSachDanhMucId,
                                    @Param("maBoSuuTapId") Long maBoSuuTapId,
                                    @Param("giaTu") BigDecimal giaTu,
                                    @Param("giaDen") BigDecimal giaDen,
                                    @Param("maMauSacId") Long maMauSacId,
                                    @Param("maKichThuocId") Long maKichThuocId,
                                    @Param("gioiTinh") String gioiTinh,
                                    @Param("danhSachGioiTinh") List<String> danhSachGioiTinh,
                                    Pageable pageable);

    /**
     * Lấy danh sách sản phẩm hiển thị trên Trang chủ:
     * chỉ lấy sản phẩm đang mở bán (kichHoat = true) và có ít nhất 1 biến thể đang bật còn tồn kho > 0.
     */
    @Query("SELECT sp FROM SanPham sp WHERE sp.kichHoat = true AND EXISTS (" +
           "SELECT 1 FROM BienTheSanPham bt WHERE bt.maSanPhamId = sp.id AND bt.kichHoat = true AND bt.soLuong > 0)")
    Page<SanPham> timSanPhamTrangChuConHang(Pageable pageable);

    /**
     * Tìm sản phẩm theo mã sản phẩm (không phân biệt hoa thường).
     */
    Optional<SanPham> findByMaSanPhamIgnoreCase(String maSanPham);

    /**
     * Tìm sản phẩm theo đường dẫn slug.
     */
    Optional<SanPham> findByDuongDanSlug(String duongDanSlug);

    /**
     * Tìm sản phẩm theo mã sản phẩm.
     */
    Optional<SanPham> findByMaSanPham(String maSanPham);

    /**
     * Kiểm tra mã sản phẩm đã tồn tại hay chưa.
     */
    boolean existsByMaSanPhamIgnoreCase(String maSanPham);

    /**
     * Kiểm tra mã sản phẩm đã tồn tại hay chưa (loại trừ chính ID đang cập nhật).
     */
    boolean existsByMaSanPhamIgnoreCaseAndIdNot(String maSanPham, Long id);

    /**
     * Kiểm tra tên sản phẩm đã tồn tại hay chưa.
     */
    boolean existsByTenSanPhamIgnoreCase(String tenSanPham);

    /**
     * Kiểm tra tên sản phẩm đã tồn tại hay chưa (loại trừ chính ID đang cập nhật).
     */
    boolean existsByTenSanPhamIgnoreCaseAndIdNot(String tenSanPham, Long id);

    /**
     * Kiểm tra đường dẫn slug đã tồn tại hay chưa.
     */
    boolean existsByDuongDanSlugIgnoreCase(String duongDanSlug);

    /**
     * Kiểm tra đường dẫn slug đã tồn tại hay chưa (loại trừ chính ID đang cập nhật).
     */
    boolean existsByDuongDanSlugIgnoreCaseAndIdNot(String duongDanSlug, Long id);

    /**
     * Đếm số lượng sản phẩm thuộc một danh mục.
     */
    long countByMaDanhMucId(Long maDanhMucId);

    /**
     * Đếm số lượng sản phẩm thuộc một bộ sưu tập.
     */
    long countByMaBoSuuTapId(Long maBoSuuTapId);

    /**
     * Tìm danh sách sản phẩm thuộc một bộ sưu tập.
     */
    List<SanPham> findByMaBoSuuTapIdOrderByIdDesc(Long maBoSuuTapId);

    /**
     * Tìm danh sách sản phẩm thuộc một bộ sưu tập và đang kích hoạt.
     */
    List<SanPham> findByMaBoSuuTapIdAndKichHoatTrueOrderByIdDesc(Long maBoSuuTapId);

    /**
     * Đếm số lượng sản phẩm đang kích hoạt kinh doanh.
     */
    long countByKichHoatTrue();

    /**
     * Đếm số lượng sản phẩm sử dụng một chất liệu vải.
     */
    long countByMaChatLieuId(Long maChatLieuId);

    /**
     * Đếm số lượng sản phẩm sử dụng một form dáng.
     */
    long countByMaFormDangId(Long maFormDangId);

    /**
     * Đếm số lượng sản phẩm được đánh dấu nổi bật (Best Seller).
     */
    long countByNoiBatTrue();

    /** Sản phẩm liên quan: đang bán, khác sản phẩm hiện tại; cùng danh mục xếp trước, mới nhất trước (có giới hạn số dòng). */
    @org.springframework.data.jpa.repository.Query("SELECT sp FROM SanPham sp WHERE sp.kichHoat = true AND sp.id <> :idHienTai " +
           "ORDER BY CASE WHEN sp.maDanhMucId = :maDanhMucId THEN 0 ELSE 1 END, sp.id DESC")
    java.util.List<SanPham> timSanPhamLienQuan(@org.springframework.data.repository.query.Param("idHienTai") Long idHienTai,
                                               @org.springframework.data.repository.query.Param("maDanhMucId") Long maDanhMucId,
                                               org.springframework.data.domain.Pageable pageable);

    /** Sản phẩm liên quan cùng nhóm giới tính (vd. đồ Nam chỉ gợi ý NAM/UNISEX); cùng danh mục xếp trước. */
    @org.springframework.data.jpa.repository.Query("SELECT sp FROM SanPham sp WHERE sp.kichHoat = true AND sp.id <> :idHienTai " +
           "AND sp.gioiTinh IN :danhSachGioiTinh " +
           "ORDER BY CASE WHEN sp.maDanhMucId = :maDanhMucId THEN 0 ELSE 1 END, sp.id DESC")
    java.util.List<SanPham> timSanPhamLienQuanTheoGioiTinh(@org.springframework.data.repository.query.Param("idHienTai") Long idHienTai,
                                                           @org.springframework.data.repository.query.Param("maDanhMucId") Long maDanhMucId,
                                                           @org.springframework.data.repository.query.Param("danhSachGioiTinh") java.util.List<String> danhSachGioiTinh,
                                                           org.springframework.data.domain.Pageable pageable);
}
