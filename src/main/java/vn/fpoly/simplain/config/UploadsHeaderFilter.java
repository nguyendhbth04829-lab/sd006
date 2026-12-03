package vn.fpoly.simplain.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;

/**
 * Lớp bảo vệ thêm cho file người dùng tải lên (/uploads/**):
 * - nosniff: trình duyệt không tự đoán kiểu file;
 * - CSP sandbox: kể cả khi lọt file .html/.svg cũ, mở trực tiếp cũng không chạy được JavaScript
 *   cùng nguồn với trang quản trị (chặn đánh cắp phiên đăng nhập);
 * - file không phải ảnh/video thì bắt tải xuống thay vì hiển thị.
 */
@Component
public class UploadsHeaderFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/uploads/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Security-Policy", "sandbox; default-src 'none'; img-src 'self'; media-src 'self'");
        String uri = request.getRequestURI().toLowerCase(Locale.ROOT);
        boolean laAnhHoacVideo = uri.matches(".*\\.(jpg|jpeg|png|gif|webp|mp4|webm|mov|m4v|ogg)$");
        if (!laAnhHoacVideo) {
            response.setHeader("Content-Disposition", "attachment");
        }
        chain.doFilter(request, response);
    }
}
