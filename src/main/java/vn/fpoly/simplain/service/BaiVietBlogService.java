package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.TaoBaiVietBlogRequest;
import vn.fpoly.simplain.entity.BaiVietBlog;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.repository.BaiVietBlogRepository;
import vn.fpoly.simplain.repository.NhanVienRepository;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Service xử lý nghiệp vụ Quản lý Bài viết Blog (US30 - Mod 6 / Nội dung - Khoa).
 * - Tiêu chí 1: CRUD bai_viet_blog (SEO friendly).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BaiVietBlogService {

    private static final String THU_MUC_UPLOAD_BLOG = "uploads/blog";
    private static final Pattern DIACRITICAL_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private final BaiVietBlogRepository baiVietBlogRepository;
    private final NhanVienRepository nhanVienRepository;

    private static final Pattern SCRIPT_BLOCK = Pattern.compile("<\\s*(script|iframe|object|embed|style|form)[^>]*>.*?<\\s*/\\s*\\1\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern DANGEROUS_SELF_TAG = Pattern.compile("<\\s*/?\\s*(script|iframe|object|embed|meta|link|base|form)[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT_HANDLER_ATTR = Pattern.compile("\\s+on[a-z]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DANGEROUS_URI = Pattern.compile("(href|src)\\s*=\\s*([\"']?)\\s*(?:javascript|vbscript|data\\s*:\\s*text/html):", Pattern.CASE_INSENSITIVE);

    /**
     * Lọc bỏ mã độc HTML/JS (script, iframe, event handler on*, javascript: URI) trước khi lưu hoặc hiển thị qua th:utext.
     */
    public String lamSachHtmlAnToan(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        String cleaned = SCRIPT_BLOCK.matcher(html).replaceAll("");
        cleaned = DANGEROUS_SELF_TAG.matcher(cleaned).replaceAll("");
        cleaned = EVENT_HANDLER_ATTR.matcher(cleaned).replaceAll("");
        cleaned = DANGEROUS_URI.matcher(cleaned).replaceAll("$1=$2#");
        return cleaned;
    }

    private void napTenTacGia(BaiVietBlog b) {
        if (b == null) return;
        if (b.getTacGia() != null && b.getTacGia().getHoTen() != null && !b.getTacGia().getHoTen().isBlank()) {
            b.setTenTacGia(b.getTacGia().getHoTen());
        } else if (b.getMaTacGiaId() != null) {
            nhanVienRepository.findById(b.getMaTacGiaId()).ifPresent(nv -> b.setTenTacGia(nv.getHoTen()));
        }
        if (b.getTenTacGia() == null || b.getTenTacGia().isBlank()) {
            b.setTenTacGia("Admin Hệ thống");
        }
    }

    /**
     * Lấy danh sách bài viết blog có tìm kiếm từ khóa, lọc chuyên mục và phân trang (Admin thấy cả bài hẹn lịch).
     */
    @Transactional(readOnly = true)
    public Page<BaiVietBlog> layDanhSachBaiViet(String tuKhoa, String chuyenMuc, Pageable pageable) {
        String tk = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String cm = (chuyenMuc != null && !chuyenMuc.isBlank() && !"TAT_CA".equalsIgnoreCase(chuyenMuc)) ? chuyenMuc.trim() : null;
        Page<BaiVietBlog> page = baiVietBlogRepository.timKiemBaiViet(tk, cm, pageable);
        page.forEach(this::napTenTacGia);
        return page;
    }

    /**
     * Lấy danh sách bài viết blog công khai trên Storefront (chỉ hiển thị bài có ngayXuatBan <= NOW()).
     */
    @Transactional(readOnly = true)
    public Page<BaiVietBlog> layDanhSachBaiVietCongKhai(String tuKhoa, String chuyenMuc, Pageable pageable) {
        String tk = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String cm = (chuyenMuc != null && !chuyenMuc.isBlank() && !"TAT_CA".equalsIgnoreCase(chuyenMuc)) ? chuyenMuc.trim() : null;
        Page<BaiVietBlog> page = baiVietBlogRepository.timKiemBaiVietDaXuatBan(tk, cm, LocalDateTime.now(), pageable);
        page.forEach(this::napTenTacGia);
        return page;
    }

    /**
     * Lấy danh sách tất cả chuyên mục blog hiện có.
     */
    @Transactional(readOnly = true)
    public List<String> layDanhSachChuyenMuc() {
        return baiVietBlogRepository.layDanhSachChuyenMuc();
    }

    /**
     * Lấy danh sách chuyên mục công khai (chỉ của bài đã xuất bản).
     */
    @Transactional(readOnly = true)
    public List<String> layDanhSachChuyenMucCongKhai() {
        return baiVietBlogRepository.layDanhSachChuyenMucDaXuatBan(LocalDateTime.now());
    }

    /**
     * Lấy chi tiết bài viết blog theo ID.
     */
    @Transactional(readOnly = true)
    public BaiVietBlog layTheoId(Long id) {
        BaiVietBlog blog = baiVietBlogRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bài viết blog với ID: " + id));
        napTenTacGia(blog);
        return blog;
    }

    /**
     * Lấy chi tiết bài viết blog theo Slug SEO (nạp tên tác giả).
     */
    @Transactional(readOnly = true)
    public BaiVietBlog layTheoSlug(String slug) {
        BaiVietBlog blog = baiVietBlogRepository.findByDuongDanSlug(slug)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bài viết blog với Slug: " + slug));
        napTenTacGia(blog);
        return blog;
    }

    /**
     * Lấy chi tiết bài viết công khai theo Slug SEO (chặn xem bài hẹn lịch tương lai, nạp tác giả & lọc HTML an toàn).
     */
    @Transactional(readOnly = true)
    public BaiVietBlog layTheoSlugCongKhai(String slug) {
        BaiVietBlog blog = layTheoSlug(slug);
        if (blog.getNgayXuatBan() != null && blog.getNgayXuatBan().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Bài viết [" + slug + "] chưa tới thời điểm xuất bản!");
        }
        return BaiVietBlog.builder()
                .id(blog.getId())
                .maTacGiaId(blog.getMaTacGiaId())
                .tacGia(blog.getTacGia())
                .tenTacGia(blog.getTenTacGia())
                .chuyenMuc(blog.getChuyenMuc())
                .tieuDe(blog.getTieuDe())
                .duongDanSlug(blog.getDuongDanSlug())
                .moTaNgan(blog.getMoTaNgan())
                .noiDungHtml(lamSachHtmlAnToan(blog.getNoiDungHtml()))
                .anhDaiDienUrl(blog.getAnhDaiDienUrl())
                .ngayXuatBan(blog.getNgayXuatBan())
                .build();
    }

    /**
     * Tạo mới bài viết blog (SEO friendly).
     */
    @Transactional
    public BaiVietBlog taoMoi(TaoBaiVietBlogRequest request, MultipartFile fileAnh, Long maTacGiaId) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu bài viết không được để trống!");
        }

        // 1. Chuẩn hóa & kiểm tra slug SEO
        String slug = chuanHoaVaTaoSlug(request.getDuongDanSlug(), request.getTieuDe());
        if (baiVietBlogRepository.existsByDuongDanSlugIgnoreCase(slug)) {
            throw new IllegalArgumentException("Đường dẫn slug [" + slug + "] đã tồn tại trong hệ thống. Vui lòng chọn slug khác!");
        }

        // 2. Xác định tác giả
        Long tacGiaId = request.getMaTacGiaId();
        if (tacGiaId == null) {
            tacGiaId = maTacGiaId;
        }
        if (tacGiaId == null) {
            NhanVien defaultAdmin = nhanVienRepository.findAll().stream().findFirst().orElse(null);
            if (defaultAdmin != null) {
                tacGiaId = defaultAdmin.getId();
            } else {
                throw new IllegalStateException("Không tìm thấy tài khoản nhân viên / admin tác giả trong hệ thống!");
            }
        }

        // 3. Xử lý ảnh đại diện
        String urlAnh = request.getAnhDaiDienUrl();
        if (fileAnh != null && !fileAnh.isEmpty()) {
            urlAnh = luuFileAnh(fileAnh);
        }

        // 4. Ngày xuất bản
        LocalDateTime ngayXuatBan = request.getNgayXuatBan();
        if (ngayXuatBan == null) {
            ngayXuatBan = LocalDateTime.now();
        }

        BaiVietBlog blog = BaiVietBlog.builder()
                .maTacGiaId(tacGiaId)
                .chuyenMuc(request.getChuyenMuc().trim())
                .tieuDe(request.getTieuDe().trim())
                .duongDanSlug(slug)
                .moTaNgan(request.getMoTaNgan() != null ? request.getMoTaNgan().trim() : null)
                .noiDungHtml(lamSachHtmlAnToan(request.getNoiDungHtml()))
                .anhDaiDienUrl(urlAnh)
                .ngayXuatBan(ngayXuatBan)
                .build();

        return baiVietBlogRepository.save(blog);
    }

    /**
     * Cập nhật bài viết blog.
     */
    @Transactional
    public BaiVietBlog capNhat(Long id, TaoBaiVietBlogRequest request, MultipartFile fileAnh) {
        BaiVietBlog existing = layTheoId(id);

        // 1. Chuẩn hóa & kiểm tra slug SEO tránh trùng bài khác
        String slug = chuanHoaVaTaoSlug(request.getDuongDanSlug(), request.getTieuDe());
        if (baiVietBlogRepository.existsByDuongDanSlugIgnoreCaseAndIdNot(slug, id)) {
            throw new IllegalArgumentException("Đường dẫn slug [" + slug + "] đã được sử dụng bởi một bài viết khác!");
        }

        // 2. Xử lý ảnh đại diện
        String urlAnh = existing.getAnhDaiDienUrl();
        if (fileAnh != null && !fileAnh.isEmpty()) {
            urlAnh = luuFileAnh(fileAnh);
        } else if (request.getAnhDaiDienUrl() != null && !request.getAnhDaiDienUrl().isBlank()) {
            urlAnh = request.getAnhDaiDienUrl().trim();
        }

        // 3. Cập nhật dữ liệu
        existing.setChuyenMuc(request.getChuyenMuc().trim());
        existing.setTieuDe(request.getTieuDe().trim());
        existing.setDuongDanSlug(slug);
        existing.setMoTaNgan(request.getMoTaNgan() != null ? request.getMoTaNgan().trim() : null);
        existing.setNoiDungHtml(lamSachHtmlAnToan(request.getNoiDungHtml()));
        existing.setAnhDaiDienUrl(urlAnh);
        if (request.getNgayXuatBan() != null) {
            existing.setNgayXuatBan(request.getNgayXuatBan());
        }

        return baiVietBlogRepository.save(existing);
    }

    /**
     * Xóa bài viết blog.
     */
    @Transactional
    public void xoa(Long id) {
        BaiVietBlog existing = layTheoId(id);
        baiVietBlogRepository.delete(existing);
        log.info("Đã xóa bài viết blog ID [{}] thành công", id);
    }

    /**
     * Tiện ích sinh đường dẫn slug SEO chuẩn tiếng Việt không dấu.
     */
    public String taoSlugSeo(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String text = input.trim().toLowerCase(Locale.ROOT);
        // Thay ký tự đặc thù tiếng Việt
        text = text.replace("đ", "d").replace("Đ", "d");
        // Bỏ dấu thanh NFD
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD);
        String noAccent = DIACRITICAL_MARKS.matcher(normalized).replaceAll("");
        // Chỉ giữ chữ thường và số, thay thế ký tự còn lại bằng gạch ngang
        String slug = noAccent.replaceAll("[^a-z0-9]+", "-");
        // Xóa gạch ngang đầu/cuối và thu gọn gạch ngang kép
        slug = slug.replaceAll("^-+|-+$", "").replaceAll("-{2,}", "-");
        return slug;
    }

    /**
     * Chuẩn hóa slug nếu người dùng nhập hoặc tự sinh từ tiêu đề.
     */
    public String chuanHoaVaTaoSlug(String inputSlug, String tieuDe) {
        if (inputSlug != null && !inputSlug.isBlank()) {
            String slug = taoSlugSeo(inputSlug);
            if (!slug.isBlank()) {
                return slug;
            }
        }
        String slugFromTitle = taoSlugSeo(tieuDe);
        if (slugFromTitle.isBlank()) {
            slugFromTitle = "bai-viet-" + System.currentTimeMillis();
        }
        return slugFromTitle;
    }

    /**
     * Lưu file ảnh tải lên vào thư mục tĩnh uploads/blog.
     */
    private String luuFileAnh(MultipartFile file) {
        try {
            String tenGoc = file.getOriginalFilename();
            String duoiFile = "";
            if (tenGoc != null && tenGoc.contains(".")) {
                duoiFile = tenGoc.substring(tenGoc.lastIndexOf(".")).toLowerCase();
            }
            if (!duoiFile.matches("\\.(jpg|jpeg|png|webp|gif)$")) {
                duoiFile = ".png";
            }

            Path thuMucUpload = Paths.get(THU_MUC_UPLOAD_BLOG);
            if (!Files.exists(thuMucUpload)) {
                Files.createDirectories(thuMucUpload);
            }

            String tenFileMoi = UUID.randomUUID() + duoiFile;
            Path duongDanLuu = thuMucUpload.resolve(tenFileMoi);
            Files.copy(file.getInputStream(), duongDanLuu);

            return "/" + THU_MUC_UPLOAD_BLOG + "/" + tenFileMoi;
        } catch (IOException e) {
            log.error("Lỗi khi lưu file ảnh blog: {}", e.getMessage(), e);
            throw new RuntimeException("Không thể lưu file ảnh tải lên: " + e.getMessage());
        }
    }
}
