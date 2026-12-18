package vn.fpoly.simplain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Lập phiếu thu/chi tiền mặt trong ca đang mở. loai = THU hoặc CHI. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PhieuThuChiRequest {
    private String loai;
    private BigDecimal soTien;
    private String lyDo;
}
