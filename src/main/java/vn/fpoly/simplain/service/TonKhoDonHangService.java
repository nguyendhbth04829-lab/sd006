package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.ChiTietDonHang;
import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.ChiTietDonHangRepository;
import vn.fpoly.simplain.repository.LichSuTrangThaiDonHangRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tồn kho của đơn đặt online: chỉ trừ kho khi đơn được xác nhận (rời trạng thái Chờ xác nhận).
 *
 * Không thêm cột CSDL: đơn online tạo theo cách mới có dòng lịch sử khởi tạo chứa {@link #GHI_CHU_CHUA_TRU_KHO}.
 * Đơn đó còn ở CHO_XAC_NHAN nghĩa là kho chưa bị trừ. Đơn cũ (không có ghi chú này) đã trừ kho lúc đặt như trước.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TonKhoDonHangService {

    public static final String GHI_CHU_CHUA_TRU_KHO = "chưa trừ kho, kho chỉ trừ khi nhân viên xác nhận đơn";

    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;

    /** Đơn online đang chờ xác nhận và chưa trừ kho (hủy đơn này thì KHÔNG hoàn kho). */
    public boolean chuaTruKho(DonHang donHang) {
        if (donHang == null || donHang.getId() == null) return false;
        if ("TAI_QUAY".equalsIgnoreCase(donHang.getLoaiDonHang())) return false;
        String maTt = donHang.getTrangThaiDonHang() != null ? donHang.getTrangThaiDonHang().getMaTrangThai() : "";
        if (!"CHO_XAC_NHAN".equalsIgnoreCase(maTt)) return false;
        return lichSuTrangThaiDonHangRepository.existsByDonHang_IdAndGhiChuContaining(donHang.getId(), GHI_CHU_CHUA_TRU_KHO);
    }

    /**
     * Gọi TRƯỚC KHI đổi đơn từ Chờ xác nhận sang trạng thái đã xác nhận.
     *
     * @param nghiemNgat true: thiếu hàng thì báo lỗi (nhân viên bấm xác nhận).
     *                   false: thiếu hàng thì trả về false, không trừ gì (xác nhận tự động sau thanh toán).
     * @return true nếu kho đã được trừ (hoặc không cần trừ), false nếu không đủ hàng.
     */
    @Transactional
    public boolean truKhoKhiXacNhan(DonHang donHang, boolean nghiemNgat) {
        if (!chuaTruKho(donHang)) return true;

        // Gộp số lượng theo biến thể (combo có thể chứa cùng biến thể với món lẻ)
        Map<Long, Integer> canTru = new LinkedHashMap<>();
        Map<Long, String> skuTheoBienThe = new LinkedHashMap<>();
        for (ChiTietDonHang ct : chiTietDonHangRepository.findByMaDonHangId(donHang.getId())) {
            if (ct.getMaBienTheId() == null || ct.getSoLuong() == null || ct.getSoLuong() <= 0) continue;
            canTru.merge(ct.getMaBienTheId(), ct.getSoLuong(), Integer::sum);
            skuTheoBienThe.putIfAbsent(ct.getMaBienTheId(), ct.getMaSku());
        }

        List<Map.Entry<Long, Integer>> daTru = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : canTru.entrySet()) {
            int rows = bienTheSanPhamRepository.truTonKhoGiuNguCanh(e.getKey(), e.getValue());
            if (rows == 1) {
                daTru.add(e);
                continue;
            }
            // Không đủ hàng: trả lại phần vừa trừ để kho không lệch
            for (Map.Entry<Long, Integer> d : daTru) {
                bienTheSanPhamRepository.hoanTonKhoGiuNguCanh(d.getKey(), d.getValue());
            }
            Integer conLai = bienTheSanPhamRepository.findById(e.getKey()).map(BienTheSanPham::getSoLuong).orElse(0);
            String sku = skuTheoBienThe.get(e.getKey());
            log.warn("Không đủ hàng để xác nhận đơn #{}: SKU {} cần {}, còn {}",
                    donHang.getMaDonHang(), sku, e.getValue(), conLai);
            if (nghiemNgat) {
                throw new IllegalStateException("Không đủ hàng để xác nhận đơn #" + donHang.getMaDonHang()
                        + ": SKU [" + sku + "] cần " + e.getValue() + " cái, trong kho chỉ còn "
                        + (conLai != null ? conLai : 0) + " cái.");
            }
            return false;
        }
        log.info("Đã trừ kho khi xác nhận đơn online #{} ({} biến thể)", donHang.getMaDonHang(), daTru.size());
        return true;
    }
}
