package vn.fpoly.simplain.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Tham số phân trang ?page= âm (vd page=-1 từ link "Trang trước" ở trang đầu) được đưa về 0,
 * tránh lỗi 500 khi controller gọi PageRequest.of(page, ...).
 */
@Component
public class ChuanHoaThamSoTrangFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String page = request.getParameter("page");
        if (page == null || !page.trim().startsWith("-")) {
            chain.doFilter(request, response);
            return;
        }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public String getParameter(String name) {
                return "page".equals(name) ? "0" : super.getParameter(name);
            }

            @Override
            public String[] getParameterValues(String name) {
                return "page".equals(name) ? new String[]{"0"} : super.getParameterValues(name);
            }

            @Override
            public Map<String, String[]> getParameterMap() {
                Map<String, String[]> m = new HashMap<>(super.getParameterMap());
                m.put("page", new String[]{"0"});
                return m;
            }
        }, response);
    }
}
