package vn.fpoly.simplain.controller;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import vn.fpoly.simplain.dto.BaoCaoDoanhThuResponse;
import vn.fpoly.simplain.dto.ChiTietNgayDoanhThuDto;
import vn.fpoly.simplain.service.ThongKeDoanhThuService;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/**
 * Controller MVC quản lý Báo cáo Thống kê Doanh thu chuyên sâu cho SIMPLAIN CMS.
 * Cung cấp giao diện trực quan, tinh gọn, dễ theo dõi cho chủ shop và kế toán.
 */
@Slf4j
@Controller
@RequestMapping("/admin/thong-ke-doanh-thu")
@RequiredArgsConstructor
public class ThongKeDoanhThuController {

    private final ThongKeDoanhThuService thongKeDoanhThuService;

    /**
     * Màn hình Thống kê doanh thu: lọc theo kỳ, kênh bán, khoảng ngày; giá vốn, lợi nhuận gộp,
     * cơ cấu thanh toán và bảng kê theo ngày. Trang Tổng quan chỉ giữ phần vận hành hằng ngày.
     */
    @GetMapping({"", "/", "/index"})
    public String hienThiBaoCao(
            @RequestParam(name = "kyThongKe", required = false, defaultValue = "30_NGAY") String kyThongKe,
            @RequestParam(name = "tuNgay", required = false) String tuNgay,
            @RequestParam(name = "denNgay", required = false) String denNgay,
            @RequestParam(name = "kenhBan", required = false, defaultValue = "ALL") String kenhBan,
            Model model) {

        BaoCaoDoanhThuResponse baoCao;
        try {
            baoCao = thongKeDoanhThuService.taoBaoCaoDoanhThu(kyThongKe, tuNgay, denNgay, kenhBan);
        } catch (IllegalArgumentException e) {
            model.addAttribute("thongBaoLoiBoLoc", e.getMessage());
            baoCao = thongKeDoanhThuService.taoBaoCaoDoanhThu("30_NGAY", null, null, kenhBan);
        }

        model.addAttribute("baoCao", baoCao);
        model.addAttribute("menuActive", "thong-ke-doanh-thu");
        return "admin/thong-ke-doanh-thu/index";
    }

    /**
     * Xuất dữ liệu bảng kê doanh thu ra định dạng CSV (Hỗ trợ mở trực tiếp trên Microsoft Excel tiếng Việt).
     */
    @GetMapping("/xuat-csv")
    public void xuatCsv(
            @RequestParam(name = "kyThongKe", required = false, defaultValue = "30_NGAY") String kyThongKe,
            @RequestParam(name = "tuNgay", required = false) String tuNgay,
            @RequestParam(name = "denNgay", required = false) String denNgay,
            @RequestParam(name = "kenhBan", required = false, defaultValue = "ALL") String kenhBan,
            HttpServletResponse response) throws IOException {

        BaoCaoDoanhThuResponse baoCao = thongKeDoanhThuService.taoBaoCaoDoanhThu(kyThongKe, tuNgay, denNgay, kenhBan);

        String fileName = "Bao-Cao-Doanh-Thu-SIMPLAIN-" + baoCao.getTuNgay() + "_den_" + baoCao.getDenNgay() + ".csv";
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");

        // Ghi UTF-8 BOM để Excel tự nhận diện đúng bảng mã tiếng Việt
        response.getOutputStream().write(0xEF);
        response.getOutputStream().write(0xBB);
        response.getOutputStream().write(0xBF);

        PrintWriter writer = new PrintWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8));

        writer.println("BÁO CÁO DOANH THU HỆ THỐNG SIMPLAIN MENSWEAR");
        writer.println("Khoảng thời gian," + baoCao.getTuNgay() + " đến " + baoCao.getDenNgay());
        writer.println("Kênh bán hàng," + ("ONLINE".equals(baoCao.getKenhBan()) ? "Online Website" : ("POS".equals(baoCao.getKenhBan()) ? "Tại quầy POS" : "Toàn bộ các kênh")));
        writer.println("Tổng doanh thu thực nhận (VNĐ)," + baoCao.getTongDoanhThu());
        writer.println("Tổng giá vốn (VNĐ)," + baoCao.getTongGiaVon());
        writer.println("Lợi nhuận gộp (VNĐ)," + baoCao.getLoiNhuanGop());
        writer.println("Tổng số đơn hàng," + baoCao.getTongDonHang());
        writer.println("Số đơn hoàn thành," + baoCao.getSoDonHoanThanh());
        writer.println("Số đơn hủy," + baoCao.getSoDonHuy());
        writer.println("Giá trị đơn trung bình (AOV)," + baoCao.getGiaTriTrungBinhDon());
        writer.println();

        writer.println("Ngày,Số đơn phát sinh,Số đơn hoàn thành,Số đơn hủy,Doanh thu Online (VNĐ),Doanh thu POS (VNĐ),Tổng doanh thu ngày (VNĐ),Tiền giảm giá (Voucher+Điểm),Giá vốn (VNĐ),Lợi nhuận gộp (VNĐ)");

        for (ChiTietNgayDoanhThuDto ct : baoCao.getChiTietCacNgay()) {
            writer.printf("\"%s\",%d,%d,%d,%s,%s,%s,%s,%s,%s\n",
                    ct.getNgay(),
                    ct.getSoDon(),
                    ct.getSoDonHoanThanh(),
                    ct.getSoDonHuy(),
                    ct.getDoanhThuOnline(),
                    ct.getDoanhThuPos(),
                    ct.getTongDoanhThu(),
                    ct.getTienGiamGia(),
                    ct.getGiaVon() != null ? ct.getGiaVon() : java.math.BigDecimal.ZERO,
                    ct.getLoiNhuanGop() != null ? ct.getLoiNhuanGop() : java.math.BigDecimal.ZERO
            );
        }

        writer.flush();
    }
}
