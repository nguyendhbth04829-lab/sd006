package vn.fpoly.simplain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import vn.fpoly.simplain.entity.PhuongThucThanhToan;

/** Tên ngắn phương thức thanh toán trên biểu đồ Thống kê doanh thu (gộp 2 loại VietQR). */
class ThongKeTenPhuongThucTest {

    private static PhuongThucThanhToan pt(String ma, String cong, String ten) {
        PhuongThucThanhToan p = new PhuongThucThanhToan();
        p.setMaPhuongThuc(ma);
        p.setLoaiCong(cong);
        p.setTenPhuongThuc(ten);
        return p;
    }

    @Test
    void tenNganTheoMaVaCong() {
        assertEquals("COD", ThongKeDoanhThuService.tenNganPhuongThuc(pt("COD", "COD", "Thanh toán khi nhận hàng (COD)")));
        assertEquals("Tiền mặt", ThongKeDoanhThuService.tenNganPhuongThuc(pt("TIEN_MAT", "COD", "Tiền mặt tại quầy")));
        assertEquals("VNPay", ThongKeDoanhThuService.tenNganPhuongThuc(pt("VNPAY_QR", "VNPAY", "Cổng thanh toán VNPay (VNPAY-QR)")));
        assertEquals("MoMo", ThongKeDoanhThuService.tenNganPhuongThuc(pt("MOMO_WALLET", "MOMO", "Ví điện tử MoMo")));
        assertEquals("ZaloPay", ThongKeDoanhThuService.tenNganPhuongThuc(pt("ZALOPAY", "ZALOPAY", "Ví điện tử ZaloPay")));
        // Hai phương thức chuyển khoản cùng cổng VietQR gộp chung một cột
        assertEquals("VietQR", ThongKeDoanhThuService.tenNganPhuongThuc(pt("CHUYEN_KHOAN", "VIETQR", "Chuyển khoản ngân hàng (VietQR)")));
        assertEquals("VietQR", ThongKeDoanhThuService.tenNganPhuongThuc(pt("QR_PAY", "VIETQR", "QR Pay - Chuyển khoản VietQR (VietinBank)")));
        assertEquals("Khác", ThongKeDoanhThuService.tenNganPhuongThuc(null));
    }
}
