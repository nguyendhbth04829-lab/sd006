package vn.fpoly.simplain.service;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.controller.KhachHangController;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;
import vn.fpoly.simplain.util.JwtUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Khóa tài khoản thông minh (Chế độ Hạn chế hậu mãi)")
class KhoaKhachHangHauMaiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KhachHangRepository khachHangRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private TrangThaiDonHangRepository trangThaiDonHangRepository;

    @Autowired
    private BienTheSanPhamRepository bienTheSanPhamRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private KhachHang khachHang;
    private TrangThaiDonHang ttDangGiao;
    private TrangThaiDonHang ttHoanThanh;
    private BienTheSanPham bienTheMau;
    private String rawEmail;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime();
        String sdt = String.format("0977%06d", Math.abs((int) (ts % 1000000)));
        rawEmail = "haumai." + ts + "@simplain.vn";

        khachHang = khachHangRepository.save(KhachHang.builder()
                .maKhachHang("KH-HM-" + ts)
                .hoTen("Khách Hậu Mãi Test")
                .soDienThoai(sdt)
                .email(rawEmail)
                .matKhauHash(passwordEncoder.encode("Pass123@"))
                .trangThai(0) // Bị Admin khóa
                .ngayTao(LocalDateTime.now())
                .build());

        ttDangGiao = trangThaiDonHangRepository.findByMaTrangThai("DANG_GIAO")
                .orElseGet(() -> trangThaiDonHangRepository.findById(3L).orElseThrow());
        ttHoanThanh = trangThaiDonHangRepository.findByMaTrangThai("HOAN_THANH")
                .orElseGet(() -> trangThaiDonHangRepository.findById(4L).orElseThrow());

        bienTheMau = bienTheSanPhamRepository.findAll().stream().findFirst().orElseThrow();
    }

    private DonHang taoDonHang(String maDon, TrangThaiDonHang trangThai) {
        DonHang dh = donHangRepository.save(DonHang.builder()
                .maDonHang(maDon)
                .khachHang(khachHang)
                .trangThaiDonHang(trangThai)
                .trangThaiThanhToan(trangThai == ttHoanThanh ? DonHang.TT_DA_THANH_TOAN : DonHang.TT_CHUA_THANH_TOAN)
                .loaiDonHang("ONLINE")
                .tongTienHang(new BigDecimal("300000"))
                .phiVanChuyen(BigDecimal.ZERO)
                .tongThanhToan(new BigDecimal("300000"))
                .tenNguoiNhan(khachHang.getHoTen())
                .soDienThoaiNhan(khachHang.getSoDienThoai())
                .diaChiGiaoHang("123 Phố Huế, Hai Bà Trưng, Hà Nội")
                .ngayTao(LocalDateTime.now())
                .ngayCapNhat(LocalDateTime.now())
                .build());

        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .maDonHangId(dh.getId())
                .maBienTheId(bienTheMau.getId())
                .tenSanPham("Sản phẩm Hậu Mãi Test")
                .maSku(bienTheMau.getMaSku())
                .soLuong(1)
                .donGia(new BigDecimal("300000"))
                .thanhTien(new BigDecimal("300000"))
                .build());
        entityManager.flush();
        entityManager.clear();
        return dh;
    }

    @Test
    @DisplayName("1. Bị khóa nhưng có đơn DANG_GIAO -> Vào được Chế độ Hạn chế hậu mãi, xem được đơn & bị chặn mua hàng mới")
    void biKhoaNhungCoDonDangGiao_DuocXemDonVaBiChanMuaMoi() throws Exception {
        DonHang dhDangGiao = taoDonHang("DH-HM-DG-" + System.nanoTime(), ttDangGiao);

        // Đăng nhập vẫn thành công và đẩy thẳng về /khach-hang/don-hang
        MvcResult loginRes = mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", rawEmail)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang"))
                .andReturn();

        Cookie cookie = loginRes.getResponse().getCookie(KhachHangController.COOKIE_TOKEN);

        // Xem danh sách & chi tiết đơn hàng thành công + hiện banner cảnh báo
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chế độ hạn chế hậu mãi")))
                .andExpect(content().string(containsString(dhDangGiao.getMaDonHang())));

        mockMvc.perform(get("/khach-hang/don-hang/" + dhDangGiao.getMaDonHang()).cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(dhDangGiao.getMaDonHang())));

        // Truy cập trang cửa hàng / trang chủ -> chuyển hướng về /khach-hang/don-hang?hanChe=true (không đá đăng xuất)
        mockMvc.perform(get("/cua-hang").cookie(cookie))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/don-hang?hanChe=true"));

        // Gọi API giỏ hàng -> bị chặn 403 JSON
        mockMvc.perform(get("/gio-hang/api/dem-so-luong")
                        .cookie(cookie)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.biKhoaHanChe").value(true));
    }

    @Test
    @DisplayName("2. Bị khóa có đơn HOAN_THANH trong 7 ngày -> Vẫn mở được form tạo & danh sách Đổi/Trả")
    void biKhoaCoDonMoiHoanThanh_DuocTaoVaTheoDoiDoiTra() throws Exception {
        DonHang dhHoanThanh = taoDonHang("DH-HM-HT-" + System.nanoTime(), ttHoanThanh);
        Cookie cookie = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHang));

        mockMvc.perform(get("/khach-hang/doi-tra").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chế độ hạn chế hậu mãi")));

        mockMvc.perform(get("/khach-hang/don-hang/" + dhHoanThanh.getMaDonHang() + "/doi-tra").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(dhHoanThanh.getMaDonHang())));
    }

    @Test
    @DisplayName("3. Đơn đã quá hạn 7 ngày (không còn quyền hậu mãi) -> Bị khóa cứng hoàn toàn như mặc định")
    void biKhoaVaDonQuaHanDoiTra_KhoaCungHoanToan() throws Exception {
        DonHang dhCu = taoDonHang("DH-HM-OLD-" + System.nanoTime(), ttHoanThanh);
        LocalDateTime tamNgayTruoc = LocalDateTime.now().minusDays(8);
        jdbcTemplate.update("UPDATE don_hang SET ngay_tao = ?, ngay_cap_nhat = ? WHERE id = ?",
                tamNgayTruoc, tamNgayTruoc, dhCu.getId());

        // Đăng nhập bị từ chối
        mockMvc.perform(post("/khach-hang/dang-nhap")
                        .param("taiKhoan", rawEmail)
                        .param("matKhau", "Pass123@"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("loiDangNhap", containsString("tạm khóa")));

        // Cookie cũ khi truy cập đơn hàng bị xóa cookie & đẩy về đăng nhập?biKhoa=true
        Cookie cookie = new Cookie(KhachHangController.COOKIE_TOKEN, jwtUtil.generateToken(khachHang));
        mockMvc.perform(get("/khach-hang/don-hang").cookie(cookie))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/khach-hang/dang-nhap?biKhoa=true"))
                .andExpect(cookie().maxAge(KhachHangController.COOKIE_TOKEN, 0));
    }

    @Test
    @DisplayName("4. Admin khóa khách đang có đơn DANG_GIAO -> Cảnh báo rõ Chế độ Hạn chế hậu mãi ở danh sách khách hàng")
    void adminKhoaKhachCoDonDangGiao_HienThiThongBaoVaNhanHanCheHauMai() throws Exception {
        khachHang.setTrangThai(1);
        khachHangRepository.save(khachHang);
        taoDonHang("DH-HM-ADM-" + System.nanoTime(), ttDangGiao);

        MvcResult adminLogin = mockMvc.perform(post("/admin/dang-nhap")
                        .param("tenDangNhap", "superadmin")
                        .param("matKhau", "hashed_pass_123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Cookie cookieAdmin = adminLogin.getResponse().getCookie("jwt_admin_token");

        mockMvc.perform(post("/admin/khach-hang/doi-trang-thai/" + khachHang.getId())
                        .cookie(cookieAdmin))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/khach-hang/hien-thi"))
                .andExpect(flash().attribute("thongBaoThanhCong", containsString("Chế độ Hạn chế hậu mãi")));

        mockMvc.perform(get("/admin/khach-hang/hien-thi")
                        .cookie(cookieAdmin)
                        .param("tuKhoa", khachHang.getSoDienThoai()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Còn hậu mãi")));
    }
}
