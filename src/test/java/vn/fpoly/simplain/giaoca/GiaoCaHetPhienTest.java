package vn.fpoly.simplain.giaoca;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Hết phiên đăng nhập: API giao ca luôn trả JSON 401 (kể cả khi fetch() không gửi Accept: application/json),
 * không redirect 302 sang trang HTML đăng nhập.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "simplain.admin.yeu-cau-dang-nhap=true")
@DisplayName("Giao ca: hết phiên trả JSON 401")
class GiaoCaHetPhienTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void apiPosCa_HetPhien_Tra401Json() throws Exception {
        mockMvc.perform(get("/admin/ban-hang-tai-quay/api/ca/hien-tai"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void apiDongHo_HetPhien_Tra401Json() throws Exception {
        mockMvc.perform(post("/admin/giao-ca/api/1/dong-ho"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void trangGiaoCa_HetPhien_ChuyenVeDangNhap() throws Exception {
        mockMvc.perform(get("/admin/giao-ca"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/admin/dang-nhap")));
    }
}
