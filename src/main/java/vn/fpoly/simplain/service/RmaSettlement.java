package vn.fpoly.simplain.service;

import vn.fpoly.simplain.entity.DonHang;
import vn.fpoly.simplain.entity.YeuCauDoiTra;

import java.math.BigDecimal;
import java.util.List;

/** Đối soát từ hóa đơn và từng phiếu đã chi, kể cả đơn cũ có tổng thanh toán chưa trừ lần hoàn cuối. */
public record RmaSettlement(BigDecimal original, BigDecimal refunded, BigDecimal net,
                            boolean exchanged, List<Refund> refunds) {

    public record Refund(String code, BigDecimal amount) {}

    public static RmaSettlement of(DonHang order, List<YeuCauDoiTra> requests) {
        List<Refund> refunds = requests.stream()
                .filter(YeuCauDoiTra::isDaChiTien)
                .map(r -> new Refund(r.getMaYeuCauRma(), r.getSoTienHoan()))
                .toList();
        BigDecimal total = refunds.stream().map(Refund::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean exchanged = requests.stream().anyMatch(r -> "HOAN_THANH".equals(r.getTrangThai())
                && ("DOI_HANG".equals(r.getLoaiDoiTra()) || "HON_HOP".equals(r.getLoaiDoiTra())));
        BigDecimal original = refunds.isEmpty() ? money(order.getTongThanhToan()) : order.getTongHoaDonBanDau();
        return new RmaSettlement(original, total, original.subtract(total).max(BigDecimal.ZERO), exchanged, refunds);
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
