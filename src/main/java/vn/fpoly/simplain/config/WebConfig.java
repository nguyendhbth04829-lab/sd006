package vn.fpoly.simplain.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.fpoly.simplain.interceptor.KiemTraKhoaKhachHangInterceptor;
import vn.fpoly.simplain.interceptor.PhanQuyenAdminInterceptor;

import java.util.concurrent.TimeUnit;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final PhanQuyenAdminInterceptor phanQuyenAdminInterceptor;
    private final KiemTraKhoaKhachHangInterceptor kiemTraKhoaKhachHangInterceptor;

    @Autowired
    public WebConfig(PhanQuyenAdminInterceptor phanQuyenAdminInterceptor,
                     KiemTraKhoaKhachHangInterceptor kiemTraKhoaKhachHangInterceptor) {
        this.phanQuyenAdminInterceptor = phanQuyenAdminInterceptor;
        this.kiemTraKhoaKhachHangInterceptor = kiemTraKhoaKhachHangInterceptor;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/")
                // Ảnh tải lên có tên kèm thời điểm tải nên không bị trùng: cho trình duyệt giữ 7 ngày
                .setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(phanQuyenAdminInterceptor)
                // /api/don-hang/** là API nội bộ (tạo đơn, đổi trạng thái, tích điểm) nên chỉ nhân sự đã đăng nhập được gọi.
                // Tài liệu Swagger (/docs, /v3/api-docs) cũng chỉ mở cho nhân sự đã đăng nhập CMS.
                .addPathPatterns("/admin/**", "/api/don-hang/**",
                        "/docs", "/docs/**", "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                .excludePathPatterns("/admin/dang-nhap", "/admin/dang-xuat", "/admin/quen-mat-khau", "/admin/quen-mat-khau/**", "/uploads/**");

        registry.addInterceptor(kiemTraKhoaKhachHangInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/admin/**", "/api/don-hang/**",
                        "/uploads/**", "/css/**", "/js/**", "/images/**", "/favicon*",
                        "/docs", "/docs/**", "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                        "/khach-hang/dang-nhap", "/khach-hang/dang-xuat", "/khach-hang/dang-ky",
                        "/khach-hang/quen-mat-khau", "/khach-hang/quen-mat-khau/**"
                );
    }
}
