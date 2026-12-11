package vn.fpoly.simplain.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.MaGiamGia;
import vn.fpoly.simplain.repository.MaGiamGiaRepository;
import vn.fpoly.simplain.service.VoucherKhachHangService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Admin chọn "Voucher áp dụng cho: Giảm tiền hàng / Giảm phí vận chuyển" (không thêm cột CSDL):
 * mã ship được nhận biết qua chữ SHIP trong mã, nên mã/tên phải khớp với lựa chọn.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử Admin phân loại voucher tiền hàng / phí vận chuyển")
class VoucherPhiVanChuyenAdminTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MaGiamGiaRepository maGiamGiaRepository;

    private MockHttpServletRequestBuilder formVoucher(String doiTuong, String maCode, String ten) {
        LocalDateTime start = LocalDateTime.now();
        return post("/admin/voucher/tao-moi")
                .param("doiTuongApDung", doiTuong)
                .param("maCode", maCode)
                .param("tenVoucher", ten)
                .param("loaiGiamGia", "FIXED_AMOUNT")
                .param("giaTriGiam", "30000")
                .param("giaTriDonToiThieu", "0")
                .param("gioiHanMoiUser", "1")
                .param("ngayBatDau", start.format(ISO))
                .param("ngayKetThuc", start.plusDays(10).format(ISO))
                .param("kichHoat", "true");
    }

    @Test
    @DisplayName("Tạo voucher phí vận chuyển có chữ SHIP: lưu được và được nhận biết là mã ship")
    void taoVoucherShipHopLe() throws Exception {
        mockMvc.perform(formVoucher("VAN_CHUYEN", "FREESHIP30K-TST1", "Giảm 30K phí vận chuyển"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/voucher/hien-thi"));

        MaGiamGia v = maGiamGiaRepository.findByMaCodeIgnoreCase("FREESHIP30K-TST1").orElseThrow();
        assertTrue(VoucherKhachHangService.laVoucherVanChuyen(v.getMaCode(), v.getTenVoucher()));
    }

    @Test
    @DisplayName("Chọn phí vận chuyển nhưng mã không có chữ SHIP: báo lỗi ở ô mã")
    void chanVoucherShipThieuChuShip() throws Exception {
        mockMvc.perform(formVoucher("VAN_CHUYEN", "GIAM30K-TST2", "Giảm 30K phí vận chuyển"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/voucher/tao-moi"))
                .andExpect(model().attributeHasFieldErrors("taoRequest", "maCode"));
        assertFalse(maGiamGiaRepository.existsByMaCodeIgnoreCase("GIAM30K-TST2"));
    }

    @Test
    @DisplayName("Chọn tiền hàng nhưng mã có chữ SHIP (vd. SHIPPER10): báo lỗi, tránh bị hiểu nhầm là mã ship")
    void chanVoucherTienHangCoChuShip() throws Exception {
        mockMvc.perform(formVoucher("TIEN_HANG", "SHIPPER10-TST3", "Ưu đãi cho shipper"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("taoRequest", "maCode"));
        assertFalse(maGiamGiaRepository.existsByMaCodeIgnoreCase("SHIPPER10-TST3"));
    }

    @Test
    @DisplayName("Chọn tiền hàng nhưng tên có chữ 'vận chuyển': báo lỗi ở ô tên")
    void chanVoucherTienHangTenVanChuyen() throws Exception {
        mockMvc.perform(formVoucher("TIEN_HANG", "GIAM30K-TST4", "Giảm 30K phí vận chuyển"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("taoRequest", "tenVoucher"));
    }

    @Test
    @DisplayName("Sinh mã tự động cho voucher phí vận chuyển dùng tiền tố FREESHIP")
    void sinhMaVoucherShip() throws Exception {
        mockMvc.perform(get("/admin/voucher/api/sinh-ma")
                        .param("loaiGiamGia", "FIXED_AMOUNT")
                        .param("giaTriGiam", "30000")
                        .param("doiTuongApDung", "VAN_CHUYEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maCode", startsWith("FREESHIP30K-")));
    }
}
