package vn.fpoly.simplain.util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Tiện ích kiểm tra file tải lên: chỉ nhận ảnh raster (không nhận .svg/.html vì có thể chứa mã JS),
 * sinh tên file an toàn và chặn đường dẫn kiểu "../" khi xóa file.
 */
public final class TepTaiLenAnToan {

    public static final Set<String> DUOI_ANH_HOP_LE = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");

    private TepTaiLenAnToan() {
    }

    /** Lấy đuôi file (chữ thường, có dấu chấm) nếu là ảnh hợp lệ, ngược lại ném lỗi. */
    public static String layDuoiAnhHopLe(String tenGoc, String contentType) {
        String duoi = "";
        if (tenGoc != null && tenGoc.contains(".")) {
            duoi = tenGoc.substring(tenGoc.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        }
        if (!DUOI_ANH_HOP_LE.contains(duoi)) {
            throw new IllegalArgumentException("Chỉ chấp nhận ảnh JPG, PNG, GIF, WEBP.");
        }
        if (contentType != null && !contentType.isBlank() && !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("File tải lên không phải là ảnh.");
        }
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("svg")) {
            throw new IllegalArgumentException("Không chấp nhận ảnh SVG.");
        }
        return duoi;
    }

    /** Tên file mới không phụ thuộc tên gốc người dùng gửi lên. */
    public static String taoTenTep(String tienTo, String duoi) {
        return tienTo + "_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + duoi;
    }

    /**
     * Chuyển URL "/uploads/..." thành đường dẫn file thật, chỉ khi nó nằm TRONG thư mục uploads.
     * Trả về null nếu là đường dẫn ra ngoài (vd "/uploads/../pom.xml").
     */
    public static Path duongDanTrongUploads(String url) {
        if (url == null || !url.startsWith("/uploads/")) return null;
        Path goc = Paths.get("uploads").toAbsolutePath().normalize();
        Path dich = goc.resolve(url.substring("/uploads/".length())).normalize();
        return dich.startsWith(goc) && !dich.equals(goc) ? dich : null;
    }
}
