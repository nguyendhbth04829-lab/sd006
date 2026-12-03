package vn.fpoly.simplain.util;

/**
 * Chuyển lỗi thành câu thông báo hiển thị cho người dùng mà không lộ chi tiết kỹ thuật
 * (câu lệnh SQL, tên bảng/ràng buộc, stack...). Lỗi nghiệp vụ (IllegalArgumentException/IllegalStateException)
 * vốn là câu tiếng Việt viết cho người dùng nên giữ nguyên; lỗi hệ thống thì thay bằng câu chung.
 */
public final class ThongBaoLoiAnToan {

    private ThongBaoLoiAnToan() {
    }

    public static String tu(Throwable e, String macDinh) {
        if (e == null) return macDinh;
        String msg = e.getMessage();
        boolean laLoiNghiepVu = e instanceof IllegalArgumentException || e instanceof IllegalStateException
                || e.getClass().getName().startsWith("vn.fpoly.simplain."); // ngoại lệ nghiệp vụ riêng (vd. KhongDuTonKhoException)
        if (!laLoiNghiepVu || msg == null || msg.isBlank() || coVeLoiKyThuat(msg)) return macDinh;
        return msg;
    }

    static boolean coVeLoiKyThuat(String msg) {
        String s = msg.toLowerCase(java.util.Locale.ROOT);
        return s.contains("sql") || s.contains("insert into") || s.contains("could not execute")
                || s.contains("constraint") || s.contains("duplicate key") || s.contains("jdbc")
                || s.contains("exception") || s.contains("dbo.");
    }
}
