package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.*;
import vn.fpoly.simplain.entity.*;
import vn.fpoly.simplain.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Service xử lý nghiệp vụ Đơn hàng & Checkout thanh toán (US19).
 * - Tiêu chí 1: Tính Tổng tiền = Hàng - Voucher - Điểm + Ship.
 * - Tiêu chí 2: Xác nhận địa chỉ và phương thức thanh toán.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DonHangService {

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    /** Đọc lại đơn hàng và khóa dòng tới hết transaction (chặn 2 yêu cầu hủy song song hoàn kho 2 lần). */
    private void khoaDonHang(DonHang dh) {
        if (entityManager != null && dh != null && entityManager.contains(dh)) {
            entityManager.flush(); // ghi các thay đổi đang chờ trước, refresh không được làm mất chúng
            entityManager.refresh(dh, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
    }


    // --- HẰNG SỐ CHỐNG GOM HÀNG / ĐẦU CƠ VÀ CHỐNG BOM HÀNG COD ---
    public static final BigDecimal GIOI_HAN_TIEN_COD_TOI_DA = new BigDecimal("3000000"); // Tối đa 3.000.000 đ cho COD
    public static final int MAX_DON_COD_DANG_XU_LY = 2; // Tối đa 2 đơn COD đang xử lý/giao
    public static final int MAX_LAN_BOM_HANG_CHO_PHEP = 2; // Tối đa 2 lần bom hàng trước khi chặn COD
    public static final int MAX_SO_LUONG_MUA_LE_MOI_SKU = 5;
    public static final int MAX_SO_LUONG_FLASH_SALE_MOI_SKU = 2;
    public static final int MAX_SO_LUONG_COMBO_MOI_LOAI = 3;
    public static final int MAX_TONG_SO_LUONG_DON_HANG = 20;

    private final DonHangRepository donHangRepository;
    private final YeuCauDoiTraRepository yeuCauDoiTraRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final TrangThaiDonHangRepository trangThaiDonHangRepository;
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository;
    private final KhachHangRepository khachHangRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final GioHangService gioHangService;
    private final LoyaltyHoiVienService loyaltyHoiVienService;
    private final TaoDonHangService taoDonHangService;
    private final HinhAnhRepository hinhAnhRepository;
    private final LichSuTrangThaiDonHangRepository lichSuTrangThaiDonHangRepository;
    private final QuanLyVanDonService quanLyVanDonService;
    private final SanPhamRepository sanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final VoucherKhachHangService voucherKhachHangService;
    private final ChiTietFlashSaleRepository chiTietFlashSaleRepository;
    private final FlashSaleService flashSaleService;
    private final GiaoDichThanhToanRepository giaoDichThanhToanRepository;
    private final DanhGiaSanPhamRepository danhGiaSanPhamRepository;
    private final PhiVanChuyenService phiVanChuyenService;
    private final HoanKhuyenMaiService hoanKhuyenMaiService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GoiComboRepository goiComboRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ChiTietSanPhamDoiTraRepository chiTietSanPhamDoiTraRepository;

    /**
     * Tính toán chi phí đơn hàng động: Tổng = Hàng - Voucher - Điểm + Ship (US19 - Tiêu chí 1 & US27).
     */
    public CheckoutTinhTienResponse tinhToanChiPhi(BigDecimal tongTienHang, String maVoucher, BigDecimal soDiemCoolcash, Long khachHangId) {
        return tinhToanChiPhi(tongTienHang, maVoucher, soDiemCoolcash, khachHangId, null, false);
    }

    /**
     * Tính chi phí đơn hàng có phí vận chuyển theo tỉnh/thành.
     * Chưa có tỉnh/thành thì chưa cộng phí ship (hiển thị "Nhập địa chỉ để tính phí").
     * Thanh toán COD cộng thêm phí thu hộ, trừ đơn có tiền hàng từ 500.000 đ (miễn cả phí giao lẫn thu hộ COD).
     */
    public CheckoutTinhTienResponse tinhToanChiPhi(BigDecimal tongTienHang, String maVoucher, BigDecimal soDiemCoolcash,
                                                   Long khachHangId, String tinhThanh, boolean laCod) {
        if (tongTienHang == null || tongTienHang.compareTo(BigDecimal.ZERO) < 0) {
            tongTienHang = BigDecimal.ZERO;
        }

        // 1. Phí vận chuyển theo tỉnh/thành (+ phí thu hộ nếu COD). Chưa có địa chỉ thì chưa tính.
        PhiVanChuyenDto phiShip = phiVanChuyenService.tinhPhi(tinhThanh, laCod, tongTienHang);
        // phiVanChuyen = tổng phí cộng vào hóa đơn (gồm phí thu hộ COD);
        // phiGiaoHang = riêng phí giao hàng: mã freeship chỉ được trừ vào phần này, KHÔNG trừ phí thu hộ COD
        BigDecimal phiVanChuyen = phiShip.getTongPhi();
        BigDecimal phiGiaoHang = phiShip.getPhiGiaoHang() != null ? phiShip.getPhiGiaoHang().max(BigDecimal.ZERO) : BigDecimal.ZERO;

        // 2. Tính tiền Voucher giảm giá với hệ thống Voucher thật (US26 & US27)
        BigDecimal tienGiamGia = BigDecimal.ZERO;
        String thongBaoVoucher = "";
        Long maGiamGiaId = null;
        BigDecimal soTienConThieu = null;
        boolean hopLe = false;
        // Mã freeship: tiền giảm chỉ trừ vào phí ship (không trừ tiền hàng), tối đa bằng phí ship
        boolean laVoucherVanChuyen = false;
        String maChuan = (maVoucher != null) ? maVoucher.trim().toUpperCase() : "";

        if (!maChuan.isEmpty()) {
            ValidateVoucherResultDto vResult = voucherKhachHangService.kiemTraVoucherOnline(
                    maChuan, tongTienHang, khachHangId, phiShip.isDaCoDiaChi(), phiGiaoHang);
            if (vResult.getVoucherId() != null) {
                // Áp dụng voucher từ cơ sở dữ liệu (US26 / US27)
                hopLe = vResult.isHopLe();
                laVoucherVanChuyen = hopLe && vResult.isVoucherVanChuyen();
                tienGiamGia = vResult.getTienGiam();
                thongBaoVoucher = vResult.getThongBao();
                maGiamGiaId = vResult.getVoucherId();
                soTienConThieu = vResult.getSoTienConThieu();
            } else {
                // Hỗ trợ mã dự phòng cũ (Legacy demo codes)
                switch (maChuan) {
                    case "SIMPLAIN10":
                        tienGiamGia = vn.fpoly.simplain.util.LamTronTien.lamTronNghin(tongTienHang.multiply(new BigDecimal("0.10")));
                        if (tienGiamGia.compareTo(new BigDecimal("100000")) > 0) {
                            tienGiamGia = new BigDecimal("100000");
                        }
                        thongBaoVoucher = "Áp dụng thành công mã SIMPLAIN10 (Giảm 10%)";
                        hopLe = true;
                        break;

                    case "FREESHIP":
                        // Miễn phí ship: giảm đúng bằng phí ship, phí ship vẫn cộng vào tổng nên chỉ trừ một lần.
                        if (!phiShip.isDaCoDiaChi()) {
                            thongBaoVoucher = VoucherKhachHangService.THONG_BAO_CAN_DIA_CHI_FREESHIP + " 'FREESHIP'.";
                        } else if (phiGiaoHang.compareTo(BigDecimal.ZERO) <= 0) {
                            thongBaoVoucher = "Đơn hàng này không có phí vận chuyển nên không cần dùng mã freeship 'FREESHIP'.";
                        } else {
                            tienGiamGia = phiGiaoHang;
                            laVoucherVanChuyen = true;
                            thongBaoVoucher = "Áp dụng thành công mã FREESHIP (Miễn phí vận chuyển)";
                            hopLe = true;
                        }
                        break;

                    case "SIMPLAIN50K":
                        if (tongTienHang.compareTo(new BigDecimal("200000")) >= 0) {
                            tienGiamGia = new BigDecimal("50000");
                            thongBaoVoucher = "Áp dụng thành công mã SIMPLAIN50K (Giảm 50.000đ)";
                            hopLe = true;
                        } else {
                            soTienConThieu = new BigDecimal("200000").subtract(tongTienHang);
                            thongBaoVoucher = "Mã SIMPLAIN50K chỉ áp dụng cho đơn hàng từ 200.000đ!";
                        }
                        break;

                    case "WELCOME20":
                        if (tongTienHang.compareTo(new BigDecimal("100000")) >= 0) {
                            tienGiamGia = new BigDecimal("20000");
                            thongBaoVoucher = "Áp dụng thành công mã WELCOME20 (Giảm 20.000đ)";
                            hopLe = true;
                        } else {
                            soTienConThieu = new BigDecimal("100000").subtract(tongTienHang);
                            thongBaoVoucher = "Mã WELCOME20 chỉ áp dụng cho đơn hàng từ 100.000đ!";
                        }
                        break;

                    default:
                        thongBaoVoucher = vResult.getThongBao();
                        hopLe = false;
                        break;
                }
            }
        }

        if (tienGiamGia == null) tienGiamGia = BigDecimal.ZERO;
        if (laVoucherVanChuyen) {
            // Mã freeship không bao giờ giảm quá phí giao hàng (không đụng phí thu hộ COD)
            tienGiamGia = tienGiamGia.min(phiGiaoHang).max(BigDecimal.ZERO);
        } else if (tienGiamGia.compareTo(tongTienHang) > 0) {
            // Không cho giảm vượt quá tổng tiền hàng
            tienGiamGia = tongTienHang;
        }
        // Phần voucher trừ vào tiền hàng (mã freeship = 0 vì chỉ trừ vào phí ship)
        BigDecimal giamTrenTienHang = laVoucherVanChuyen ? BigDecimal.ZERO : tienGiamGia;

        // 3. Tính tiền điểm Coolcash sử dụng (1 điểm = 1 VNĐ)
        BigDecimal tienCoolcashDung = BigDecimal.ZERO;
        BigDecimal soDiemYeuCau = (soDiemCoolcash != null && soDiemCoolcash.compareTo(BigDecimal.ZERO) > 0) ? soDiemCoolcash : BigDecimal.ZERO;

        if (soDiemYeuCau.compareTo(BigDecimal.ZERO) > 0 && khachHangId != null) {
            try {
                HoiVienResponse hoiVien = loyaltyHoiVienService.layThongTinHoiVien(khachHangId);
                BigDecimal soDuHienCo = (hoiVien != null && hoiVien.getSoDuCoolcash() != null)
                        ? hoiVien.getSoDuCoolcash()
                        : BigDecimal.ZERO;

                // Điểm dùng tối đa không quá số dư hiện có
                BigDecimal diemKhaDung = soDiemYeuCau.min(soDuHienCo);

                // Điểm dùng tối đa không vượt quá số tiền hàng còn lại sau khi trừ voucher
                BigDecimal tienHangSauVoucher = tongTienHang.subtract(giamTrenTienHang);
                diemKhaDung = diemKhaDung.min(tienHangSauVoucher);

                // Điểm dùng làm tròn XUỐNG bội số 1.000đ để tổng đơn luôn chẵn (không bao giờ dùng quá số dư)
                tienCoolcashDung = vn.fpoly.simplain.util.LamTronTien.lamTronXuongNghin(diemKhaDung.max(BigDecimal.ZERO));
            } catch (Exception e) {
                log.warn("Không thể lấy số dư Coolcash của khách hàng {}: {}", khachHangId, e.getMessage());
            }
        }

        // 4. CÔNG THỨC AC 1: Tổng thanh toán = Hàng - Voucher - Điểm + Ship
        BigDecimal tongThanhToan = tongTienHang
                .subtract(tienGiamGia)
                .subtract(tienCoolcashDung)
                .add(phiVanChuyen);

        if (tongThanhToan.compareTo(BigDecimal.ZERO) < 0) {
            tongThanhToan = BigDecimal.ZERO;
        }

        boolean choPhepCod = tongThanhToan.compareTo(GIOI_HAN_TIEN_COD_TOI_DA) <= 0;
        String lyDoChanCod = null;
        if (!choPhepCod) {
            lyDoChanCod = "Đơn hàng từ 3.000.000 đ trở lên chỉ áp dụng thanh toán trực tuyến (VNPay / Ví MoMo) để đảm bảo an toàn giao dịch.";
        }

        return CheckoutTinhTienResponse.builder()
                .hopLe(hopLe)
                .thongBao(thongBaoVoucher)
                .tongTienHang(tongTienHang)
                .tienGiamGia(tienGiamGia)
                .voucherVanChuyen(laVoucherVanChuyen)
                .tienCoolcashDung(tienCoolcashDung)
                .phiVanChuyen(phiVanChuyen)
                .daTinhPhiVanChuyen(phiShip.isDaCoDiaChi())
                .phiGiaoHang(phiShip.getPhiGiaoHang())
                .phiGiaoHangGoc(phiShip.getPhiGiaoHangGoc())
                .mienPhiGiaoHang(phiShip.isMienPhiGiaoHang())
                .phiThuHoCod(phiShip.getPhiThuHoCod())
                .tenVungGiaoHang(phiShip.getTenVung())
                .thoiGianGiaoDuKien(phiShip.getThoiGianDuKien())
                .tongThanhToan(tongThanhToan)
                .maVoucher(maChuan)
                .maGiamGiaId(maGiamGiaId)
                .soTienConThieu(soTienConThieu)
                .soDiemCoolcash(tienCoolcashDung)
                .choPhepCod(choPhepCod)
                .lyDoChanCod(lyDoChanCod)
                .build();
    }

    /**
     * Kiểm tra điều kiện áp dụng phương thức thanh toán COD cho đơn hàng (Anti-Fraud / Anti-Boom / Chống ôm hàng).
     */
    public KiemTraCodResult kiemTraDieuKienApDungCod(Long khachHangId, String soDienThoai, BigDecimal tongThanhToan) {
        if (tongThanhToan != null && tongThanhToan.compareTo(GIOI_HAN_TIEN_COD_TOI_DA) > 0) {
            return new KiemTraCodResult(false,
                    "Đơn hàng có giá trị cao từ 3.000.000 đ trở lên không hỗ trợ hình thức thanh toán khi nhận hàng (COD). Vui lòng thanh toán trực tuyến qua VNPay hoặc Ví MoMo để đặt hàng và đảm bảo an toàn giao dịch!",
                    0, 0);
        }

        String sdt = (soDienThoai != null) ? soDienThoai.trim() : "";
        if (khachHangId != null || !sdt.isEmpty()) {
            long soDonDangGiao = donHangRepository.demDonHangCodDangXuLy(khachHangId, sdt);
            if (soDonDangGiao >= MAX_DON_COD_DANG_XU_LY) {
                return new KiemTraCodResult(false,
                        "Số điện thoại / Tài khoản của bạn hiện đang có " + soDonDangGiao
                                + " đơn hàng COD chưa hoàn tất giao hàng. Để phòng ngừa rủi ro giao vận và chống quá tải, vui lòng thanh toán trực tuyến qua VNPay/Ví MoMo hoặc đợi các đơn hàng trước được giao thành công!",
                        soDonDangGiao, 0);
            }

            long soLanBomHang = donHangRepository.demDonHangCodGiaoThatBai(khachHangId, sdt);
            if (soLanBomHang >= MAX_LAN_BOM_HANG_CHO_PHEP) {
                return new KiemTraCodResult(false,
                        "Số điện thoại này đã có từ " + soLanBomHang
                                + " lần giao hàng thất bại (từ chối nhận hàng COD) trước đây. Theo quy định bảo vệ vận hành của Simplain Store, phương thức COD tạm thời bị khóa. Vui lòng thanh toán trực tuyến qua VNPay hoặc Ví MoMo!",
                        soDonDangGiao, soLanBomHang);
            }
            return new KiemTraCodResult(true, null, soDonDangGiao, soLanBomHang);
        }

        return new KiemTraCodResult(true, null, 0, 0);
    }

    /** Định dạng tiền kiểu Việt Nam cho thông báo lỗi (vd 1.250.000). */
    private static String dinhDangTienVnd(BigDecimal soTien) {
        return String.format(java.util.Locale.US, "%,.0f", soTien != null ? soTien : BigDecimal.ZERO).replace(',', '.');
    }

    /**
     * Tiến hành Checkout đặt hàng từ Giỏ hàng (US19).
     * - Tiêu chí 1: Tính Tổng tiền = Hàng - Voucher - Điểm + Ship.
     * - Tiêu chí 2: Xác nhận địa chỉ và phương thức thanh toán.
     */
    @Transactional
    public DonHang taoDonHangTuGioHang(Long khachHangId, Long cartIdVangLai, DatHangRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu đặt hàng không hợp lệ!");
        }

        // 1. Kiểm tra giỏ hàng hoặc thông tin Mua ngay 1 sản phẩm
        GioHangResponse gioHang;
        if (req.getBienTheId() != null) {
            gioHang = gioHangService.layThongTinMuaNgay(req.getBienTheId(), req.getSoLuong());
            if (gioHang == null || Boolean.TRUE.equals(gioHang.getGioHangRong())) {
                throw new IllegalArgumentException("Sản phẩm bạn chọn không hợp lệ!");
            }
        } else {
            gioHang = gioHangService.layThongTinGioHang(khachHangId, cartIdVangLai);
            if (gioHang == null || Boolean.TRUE.equals(gioHang.getGioHangRong())) {
                throw new IllegalArgumentException("Giỏ hàng của bạn đang trống! Vui lòng chọn sản phẩm vào giỏ trước khi thanh toán.");
            }
        }

        // 1.1. Validate trạng thái sản phẩm: Cấm đặt hàng nếu có sản phẩm tạm ngưng kinh doanh
        if (gioHang.getDanhSachItemLe() != null) {
            for (ItemGioHangDto item : gioHang.getDanhSachItemLe()) {
                BienTheSanPham bt = bienTheSanPhamRepository.findById(item.getMaBienTheId()).orElse(null);
                if (bt != null) {
                    if (bt.getKichHoat() != null && !bt.getKichHoat()) {
                        throw new IllegalArgumentException("Sản phẩm [" + item.getTenSanPham() + "] hiện đang tạm ngừng kinh doanh! Vui lòng xóa khỏi giỏ trước khi đặt hàng.");
                    }
                    if (bt.getMaSanPhamId() != null) {
                        SanPham sp = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
                        if (sp != null && sp.getKichHoat() != null && !sp.getKichHoat()) {
                            throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] hiện đang tạm ngừng kinh doanh! Vui lòng xóa khỏi giỏ trước khi đặt hàng.");
                        }
                    }
                }
            }
        }
        if (gioHang.getDanhSachBocCombo() != null) {
            for (BocComboDto combo : gioHang.getDanhSachBocCombo()) {
                if (goiComboRepository != null && combo.getMaComboId() != null) {
                    GoiCombo cb = goiComboRepository.findById(combo.getMaComboId()).orElse(null);
                    if (cb == null || !Boolean.TRUE.equals(cb.getKichHoat())) {
                        throw new IllegalArgumentException("Gói Combo [" + combo.getTenCombo() + "] hiện đã tạm ngừng áp dụng!");
                    }
                }
                if (combo.getDanhSachMonCon() != null) {
                    for (ItemGioHangDto monCon : combo.getDanhSachMonCon()) {
                        BienTheSanPham bt = bienTheSanPhamRepository.findById(monCon.getMaBienTheId()).orElse(null);
                        if (bt != null) {
                            if (bt.getKichHoat() != null && !bt.getKichHoat()) {
                                throw new IllegalArgumentException("Sản phẩm [" + monCon.getTenSanPham() + "] trong combo đang tạm ngừng kinh doanh!");
                            }
                            if (bt.getMaSanPhamId() != null) {
                                SanPham sp = sanPhamRepository.findById(bt.getMaSanPhamId()).orElse(null);
                                if (sp != null && sp.getKichHoat() != null && !sp.getKichHoat()) {
                                    throw new IllegalArgumentException("Sản phẩm [" + sp.getTenSanPham() + "] trong combo đang tạm ngừng kinh doanh!");
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1.2. Validate giới hạn số lượng mua hàng bán lẻ (Chống gom hàng / đầu cơ / ôm hàng cả kho)
        int tongSoLuongDonHang = 0;
        if (gioHang.getDanhSachItemLe() != null) {
            for (ItemGioHangDto item : gioHang.getDanhSachItemLe()) {
                int sl = (item.getSoLuong() != null) ? item.getSoLuong() : 1;
                int maxChoPhep = Boolean.TRUE.equals(item.getLaFlashSale()) ? MAX_SO_LUONG_FLASH_SALE_MOI_SKU : MAX_SO_LUONG_MUA_LE_MOI_SKU;
                if (sl > maxChoPhep) {
                    throw new IllegalArgumentException("Sản phẩm [" + item.getTenSanPham() + "] có số lượng mua (" + sl
                            + ") vượt quá giới hạn tối đa cho phép (" + maxChoPhep + " cái/phân loại) của đơn bán lẻ!");
                }
                tongSoLuongDonHang += sl;
            }
        }
        if (gioHang.getDanhSachBocCombo() != null) {
            for (BocComboDto combo : gioHang.getDanhSachBocCombo()) {
                int slCombo = (combo.getSoLuong() != null) ? combo.getSoLuong() : 1;
                if (slCombo > MAX_SO_LUONG_COMBO_MOI_LOAI) {
                    throw new IllegalArgumentException("Gói Combo [" + combo.getTenCombo() + "] có số lượng đặt (" + slCombo
                            + ") vượt quá giới hạn tối đa " + MAX_SO_LUONG_COMBO_MOI_LOAI + " gói/đơn!");
                }
                int soMonTrongGoi = (combo.getDanhSachMonCon() != null) ? combo.getDanhSachMonCon().size() : 1;
                tongSoLuongDonHang += (slCombo * soMonTrongGoi);
            }
        }
        if (tongSoLuongDonHang > MAX_TONG_SO_LUONG_DON_HANG) {
            throw new IllegalArgumentException("Tổng số lượng sản phẩm trong đơn hàng (" + tongSoLuongDonHang
                    + ") vượt quá giới hạn tối đa " + MAX_TONG_SO_LUONG_DON_HANG + " sản phẩm cho một đơn bán lẻ trực tuyến. Quý khách có nhu cầu mua sỉ xin vui lòng liên hệ Hotline CSKH của Simplain để được tư vấn giá sỉ!");
        }

        // 2. Validate thông tin địa chỉ người nhận (Tiêu chí 2)
        if (req.getTenNguoiNhan() == null || req.getTenNguoiNhan().trim().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập họ và tên người nhận hàng!");
        }
        if (req.getSoDienThoaiNhan() == null || req.getSoDienThoaiNhan().trim().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập số điện thoại người nhận hàng!");
        }

        // Tự động ghép địa chỉ chuẩn nếu người dùng chọn Tỉnh / Huyện / Xã
        if ((req.getDiaChiGiaoHang() == null || req.getDiaChiGiaoHang().trim().isEmpty())
                && req.getDiaChiChiTiet() != null && !req.getDiaChiChiTiet().isBlank()) {
            StringBuilder sb = new StringBuilder(req.getDiaChiChiTiet().trim());
            if (req.getPhuongXa() != null && !req.getPhuongXa().isBlank()) sb.append(", ").append(req.getPhuongXa().trim());
            if (req.getQuanHuyen() != null && !req.getQuanHuyen().isBlank()) sb.append(", ").append(req.getQuanHuyen().trim());
            if (req.getTinhThanh() != null && !req.getTinhThanh().isBlank()) sb.append(", ").append(req.getTinhThanh().trim());
            req.setDiaChiGiaoHang(sb.toString());
        }

        if (req.getDiaChiGiaoHang() == null || req.getDiaChiGiaoHang().trim().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn Tỉnh/Thành, Quận/Huyện, Phường/Xã và nhập địa chỉ nhận hàng cụ thể!");
        }

        // 3. Validate Phương thức thanh toán (Tiêu chí 2)
        if (req.getPhuongThucThanhToanId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn phương thức thanh toán cho đơn hàng!");
        }
        PhuongThucThanhToan pttt = phuongThucThanhToanRepository.findById(req.getPhuongThucThanhToanId())
                .orElseThrow(() -> new IllegalArgumentException("Phương thức thanh toán không tồn tại trên hệ thống!"));

        if (!Boolean.TRUE.equals(pttt.getKichHoat())) {
            throw new IllegalArgumentException("Phương thức thanh toán [" + pttt.getTenPhuongThuc() + "] hiện đang tạm tắt. Vui lòng chọn cổng thanh toán khác!");
        }

        // 4. Chuyển đổi giỏ hàng sang danh sách chi tiết đơn hàng (Mod 4 -> Mod 5)
        List<ChiTietDonHangItemRequest> dsChiTiet = new ArrayList<>();
        if (gioHang.getDanhSachItemLe() != null) {
            for (ItemGioHangDto item : gioHang.getDanhSachItemLe()) {
                dsChiTiet.add(ChiTietDonHangItemRequest.builder()
                        .maBienTheId(item.getMaBienTheId())
                        .soLuong(item.getSoLuong())
                        .donGia(item.getDonGia())
                        .thanhTien(item.getThanhTien())
                        .tenSanPham(item.getTenSanPham() + " (" + item.getTenMau() + " / " + item.getTenKichThuoc() + ")")
                        .maSku(item.getMaSku())
                        .build());
            }
        }
        if (gioHang.getDanhSachBocCombo() != null) {
            for (BocComboDto combo : gioHang.getDanhSachBocCombo()) {
                if (combo.getDanhSachMonCon() != null && !combo.getDanhSachMonCon().isEmpty()) {
                    boolean isFirst = true;
                    int comboSoLuong = (combo.getSoLuong() != null && combo.getSoLuong() > 0) ? combo.getSoLuong() : 1;
                    BigDecimal giaCombo = combo.getGiaCombo() != null ? combo.getGiaCombo() : BigDecimal.ZERO;
                    BigDecimal thanhTienCombo = combo.getThanhTien() != null ? combo.getThanhTien() : giaCombo.multiply(BigDecimal.valueOf(comboSoLuong));

                    for (ItemGioHangDto monCon : combo.getDanhSachMonCon()) {
                        int slMonCon = (monCon.getSoLuong() != null && monCon.getSoLuong() > 0) ? monCon.getSoLuong() : 1;
                        if (isFirst) {
                            // Món đầu tiên đại diện cho gói Combo nhận toàn bộ đơn giá và thành tiền của gói
                            dsChiTiet.add(ChiTietDonHangItemRequest.builder()
                                    .maBienTheId(monCon.getMaBienTheId())
                                    .soLuong(slMonCon)
                                    .donGia(giaCombo)
                                    .thanhTien(thanhTienCombo)
                                    .tenSanPham("[Gói Combo: " + combo.getTenCombo() + "] " + monCon.getTenSanPham() + " (" + monCon.getTenMau() + " / " + monCon.getTenKichThuoc() + ")")
                                    .maSku(monCon.getMaSku())
                                    .maComboId(combo.getMaComboId())
                                    .nhomComboToken(combo.getNhomComboToken())
                                    .build());
                            isFirst = false;
                        } else {
                            // Các món thành phần tiếp theo trong combo có đơn giá và thành tiền = 0 (đã bao gồm trong giá gói)
                            dsChiTiet.add(ChiTietDonHangItemRequest.builder()
                                    .maBienTheId(monCon.getMaBienTheId())
                                    .soLuong(slMonCon)
                                    .donGia(BigDecimal.ZERO)
                                    .thanhTien(BigDecimal.ZERO)
                                    .tenSanPham("[Thành phần Combo: " + combo.getTenCombo() + "] " + monCon.getTenSanPham() + " (" + monCon.getTenMau() + " / " + monCon.getTenKichThuoc() + ")")
                                    .maSku(monCon.getMaSku())
                                    .maComboId(combo.getMaComboId())
                                    .nhomComboToken(combo.getNhomComboToken())
                                    .build());
                        }
                    }
                }
            }
        }

        // 5. Tính toán chi phí chính xác theo AC 1 (phí ship tính lại ở máy chủ theo tỉnh/thành, không tin số từ trình duyệt)
        boolean laThanhToanCod = "COD".equalsIgnoreCase(pttt.getMaPhuongThuc()) || !Boolean.TRUE.equals(pttt.getLaTrucTuyen());
        String tinhNhan = (req.getTinhThanh() != null && !req.getTinhThanh().isBlank())
                ? req.getTinhThanh().trim()
                : phiVanChuyenService.timTinhThanhTrongDiaChi(req.getDiaChiGiaoHang());
        if (tinhNhan == null || tinhNhan.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn Tỉnh / Thành phố nhận hàng để tính phí vận chuyển!");
        }
        CheckoutTinhTienResponse chiPhi = tinhToanChiPhi(
                gioHang.getTongTienHang(),
                req.getMaVoucher(),
                req.getSoDiemCoolcash(),
                khachHangId,
                tinhNhan,
                laThanhToanCod
        );

        // Phát hiện nếu giá sản phẩm / Flash Sale vừa thay đổi từ lúc khách mở trang thanh toán
        if (req.getTongTienHangHienThi() != null && chiPhi.getTongTienHang() != null
                && chiPhi.getTongTienHang().compareTo(req.getTongTienHangHienThi()) != 0) {
            throw new IllegalArgumentException("Giá sản phẩm vừa được cập nhật, vui lòng kiểm tra lại tổng tiền trước khi đặt hàng!");
        }

        // Validate Voucher khi khách ấn Đặt hàng: Nếu voucher hết hạn hoặc bị khóa/không hợp lệ -> báo lỗi ngay
        if (req.getMaVoucher() != null && !req.getMaVoucher().trim().isEmpty()) {
            if (!chiPhi.isHopLe()) {
                String errorMsg = chiPhi.getThongBao();
                if (errorMsg == null || errorMsg.isBlank()) {
                    errorMsg = "Mã giảm giá [" + req.getMaVoucher() + "] đã hết hạn sử dụng hoặc tạm khóa. Vui lòng kiểm tra lại!";
                }
                throw new IllegalArgumentException(errorMsg);
            }
            // Mức giảm của voucher vừa đổi (admin sửa voucher, hoặc giá SP đổi làm voucher %/freeship đổi) so với số khách đang thấy
            if (req.getTienGiamGiaHienThi() != null && chiPhi.getTienGiamGia() != null
                    && chiPhi.getTienGiamGia().compareTo(req.getTienGiamGiaHienThi()) != 0) {
                throw new IllegalArgumentException("Mức giảm của voucher vừa được cập nhật từ "
                        + dinhDangTienVnd(req.getTienGiamGiaHienThi()) + " đ sang " + dinhDangTienVnd(chiPhi.getTienGiamGia())
                        + " đ, vui lòng kiểm tra lại tổng tiền trước khi đặt hàng!");
            }
        }

        // 5.5. KIỂM TRA ĐIỀU KIỆN ÁP DỤNG COD (CHỐNG GOM HÀNG KHÔNG TRẢ TIỀN & CHỐNG BOM HÀNG)
        if (laThanhToanCod) {
            KiemTraCodResult codCheck = kiemTraDieuKienApDungCod(khachHangId, req.getSoDienThoaiNhan(), chiPhi.getTongThanhToan());
            if (!codCheck.isChoPhepCod()) {
                throw new IllegalArgumentException(codCheck.getLyDoChanCod());
            }
        }

        // 6. Đóng gói dữ liệu từ Dev 4 gửi sang Dev 5 (US21 - Tiêu chí 1)
        TaoDonHangMod4Request mod4Req = TaoDonHangMod4Request.builder()
                .maKhachHangId(khachHangId)
                .maGiamGiaId(chiPhi.getMaGiamGiaId())
                .tenNguoiNhan(req.getTenNguoiNhan().trim())
                .soDienThoaiNhan(req.getSoDienThoaiNhan().trim())
                .diaChiGiaoHang(req.getDiaChiGiaoHang().trim())
                .ghiChu(req.getGhiChu() != null ? req.getGhiChu().trim() : null)
                .maPhuongThucId(req.getPhuongThucThanhToanId())
                .maTrangThai("CHO_XAC_NHAN")
                .tongTienHang(chiPhi.getTongTienHang())
                .tienGiamGia(chiPhi.getTienGiamGia())
                .tienCoolcashDung(chiPhi.getTienCoolcashDung())
                .phiVanChuyen(chiPhi.getPhiVanChuyen())
                .phiThuHoCod(chiPhi.getPhiThuHoCod())
                .tongThanhToan(chiPhi.getTongThanhToan())
                .danhSachChiTiet(dsChiTiet)
                .build();

        // 7. Gọi Mod 5 để Insert don_hang, chi_tiet_don_hang và Giảm tồn kho thật (US21 - Tiêu chí 1 & 2)
        TaoDonHangResponse mod5Res = taoDonHangService.taoDonHangVaTruTonKho(mod4Req);

        DonHang donHangSaved = donHangRepository.findById(mod5Res.getDonHangId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy đơn hàng vừa tạo!"));

        donHangSaved.setVoucherVanChuyen(chiPhi.isVoucherVanChuyen());

        // 8. Trừ điểm Coolcash của hội viên (nếu có sử dụng điểm)
        if (chiPhi.getTienCoolcashDung() != null && chiPhi.getTienCoolcashDung().compareTo(BigDecimal.ZERO) > 0 && khachHangId != null) {
            loyaltyHoiVienService.truDiemThanhToan(khachHangId, donHangSaved.getId(), donHangSaved.getMaDonHang(), chiPhi.getTienCoolcashDung());
        }

        // 9. Cập nhật lượt sử dụng Voucher và ngân sách chương trình (US27)
        if (chiPhi.getMaGiamGiaId() != null && chiPhi.getTienGiamGia() != null && chiPhi.getTienGiamGia().compareTo(BigDecimal.ZERO) > 0) {
            voucherKhachHangService.ghiNhanSuDungVoucher(chiPhi.getMaGiamGiaId(), khachHangId, chiPhi.getTienGiamGia());
        }

        // 9.5. Cập nhật số lượng đã bán cho sản phẩm Flash Sale nguyên tử (US29)
        if (gioHang.getDanhSachItemLe() != null && chiTietFlashSaleRepository != null) {
            for (ItemGioHangDto item : gioHang.getDanhSachItemLe()) {
                if (Boolean.TRUE.equals(item.getLaFlashSale())) {
                    int slMua = item.getSoLuong() != null ? item.getSoLuong() : 1;
                    List<ChiTietFlashSale> dsFs = chiTietFlashSaleRepository.timChiTietFlashSaleDangApDung(item.getMaBienTheId(), LocalDateTime.now());
                    if (dsFs.isEmpty()) {
                        throw new IllegalStateException("Chương trình Flash Sale cho sản phẩm [" + item.getTenSanPham() + "] đã kết thúc!");
                    }
                    ChiTietFlashSale ct = dsFs.get(0);
                    int updated = chiTietFlashSaleRepository.tangSoLuongDaBanAtomic(ct.getId(), slMua);
                    if (updated != 1) {
                        throw new IllegalStateException("Sản phẩm Flash Sale [" + item.getTenSanPham() + "] đã hết suất ưu đãi. Vui lòng tải lại giỏ hàng!");
                    }
                    log.info("Đã cập nhật nguyên tử số lượng đã bán Flash Sale cho biến thể ID [{}] (+{} suất)", item.getMaBienTheId(), slMua);
                }
            }
        }

        // 10. Xóa sạch giỏ hàng sau khi đặt thành công (Chỉ xóa nếu đặt từ toàn bộ giỏ hàng, KHÔNG xóa khi mua ngay 1 sản phẩm)
        if (req.getBienTheId() == null) {
            gioHangService.xoaHetGioHang(khachHangId, cartIdVangLai);
        }

        log.info("Đặt hàng thành công qua Mod 5! Mã đơn: {}, Khách hàng: {}, Tổng thanh toán: {}đ",
                donHangSaved.getMaDonHang(), req.getTenNguoiNhan(), donHangSaved.getTongThanhToan());

        return donHangSaved;
    }

    /**
     * Lấy thông tin đơn hàng theo mã đơn để hiển thị biên nhận thanh toán thành công.
     */
    @Transactional(readOnly = true)
    public DonHang layTheoMaDonHang(String maDonHang) {
        if (maDonHang == null || maDonHang.isBlank()) {
            throw new IllegalArgumentException("Mã đơn hàng không hợp lệ!");
        }
        return donHangRepository.findByMaDonHang(maDonHang.trim())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng với mã: " + maDonHang));
    }

    /**
     * Lấy danh sách chi tiết mặt hàng của đơn hàng.
     */
    @Transactional(readOnly = true)
    public List<ChiTietDonHang> layChiTietTheoDonHangId(Long donHangId) {
        if (donHangId == null) {
            return Collections.emptyList();
        }
        return chiTietDonHangRepository.findByMaDonHangId(donHangId);
    }

    // =========================================================================
    // US23: THEO DÕI LỊCH SỬ ĐƠN HÀNG CÁ NHÂN (KHÁCH HÀNG)
    // =========================================================================

    /**
     * Chuyển đổi đối tượng Entity DonHang sang DonHangKhachHangDto kèm đầy đủ chi tiết ảnh sản phẩm và lịch sử vận đơn (US23).
     */
    public DonHangKhachHangDto chuyenDoiDonHangSangDto(DonHang dh) {
        if (dh == null) return null;

        return chuyenDoiDonHangSangDto(dh, doiSoatDoiTra(List.of(dh)).get(dh.getId()));
    }

    /** Đọc một lần cho cả trang đơn hàng. Mỗi phiếu chỉ được tính một lần dù có nhiều sản phẩm. */
    public Map<Long, RmaSettlement> doiSoatDoiTra(List<DonHang> orders) {
        if (orders.isEmpty()) return Map.of();
        List<Long> ids = orders.stream().map(DonHang::getId).toList();
        var byOrder = yeuCauDoiTraRepository.findByMaDonHangIdInAndTrangThaiInOrderByIdDesc(
                ids, List.of("HOAN_THANH", "DANG_GIAO_MOI")).stream()
                .collect(java.util.stream.Collectors.groupingBy(YeuCauDoiTra::getMaDonHangId));
        Map<Long, RmaSettlement> result = new HashMap<>();
        for (DonHang order : orders) {
            result.put(order.getId(), RmaSettlement.of(order, byOrder.getOrDefault(order.getId(), List.of())));
        }
        return result;
    }

    private DonHangKhachHangDto chuyenDoiDonHangSangDto(DonHang dh, RmaSettlement settlement) {
        List<ChiTietDonHang> items = chiTietDonHangRepository.findByMaDonHangId(dh.getId());
        List<DonHangItemDto> itemDtos = new ArrayList<>();
        int tongSoLuong = 0;
        int soLuongMat = 0;
        int soLuongConLai = 0;
        BigDecimal tongTienTatCa = BigDecimal.ZERO;
        BigDecimal tienHangMat = BigDecimal.ZERO;
        String hinhAnhDauTien = null;

        for (ChiTietDonHang it : items) {
            String imgUrl = null;
            String tenMau = "";
            String tenKichThuoc = "";
            Long sanPhamId = null;
            String maSanPham = null;
            String slug = null;

            if (it.getMaBienTheId() != null) {
                // Lấy ảnh biến thể
                List<HinhAnh> dsAnhBt = hinhAnhRepository.findByMaBienTheIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(it.getMaBienTheId());
                if (!dsAnhBt.isEmpty()) {
                    imgUrl = dsAnhBt.get(0).getDuongDanAnh();
                }

                BienTheSanPham bt = bienTheSanPhamRepository.findById(it.getMaBienTheId()).orElse(null);
                if (bt != null) {
                    if (bt.getMaMauSacId() != null) {
                        MauSac ms = mauSacRepository.findById(bt.getMaMauSacId()).orElse(null);
                        if (ms != null) tenMau = ms.getTenMau();
                    }
                    if (bt.getMaKichThuocId() != null) {
                        KichThuoc kt = kichThuocRepository.findById(bt.getMaKichThuocId()).orElse(null);
                        if (kt != null) tenKichThuoc = kt.getTenKichThuoc();
                    }
                    if (bt.getMaSanPhamId() != null) {
                        sanPhamId = bt.getMaSanPhamId();
                        SanPham sp = sanPhamRepository.findById(sanPhamId).orElse(null);
                        if (sp != null) {
                            maSanPham = sp.getMaSanPham();
                            slug = sp.getDuongDanSlug();
                        }
                        if (imgUrl == null) {
                            List<HinhAnh> dsAnhSp = hinhAnhRepository.findByMaSanPhamIdOrderByLaAnhDaiDienDescThuTuAscIdAsc(sanPhamId);
                            if (!dsAnhSp.isEmpty()) {
                                imgUrl = dsAnhSp.get(0).getDuongDanAnh();
                            }
                        }
                    }
                }
            }

            if (hinhAnhDauTien == null && imgUrl != null) {
                hinhAnhDauTien = imgUrl;
            }

            int sl = (it.getSoLuong() != null) ? it.getSoLuong() : 1;
            tongSoLuong += sl;

            BigDecimal tt = (it.getThanhTien() != null) ? it.getThanhTien() : BigDecimal.ZERO;
            tongTienTatCa = tongTienTatCa.add(tt);

            boolean isLost = "MAT_HANG".equalsIgnoreCase(it.getTrangThaiItem());
            if (isLost) {
                soLuongMat += sl;
                tienHangMat = tienHangMat.add(tt);
            } else {
                soLuongConLai += sl;
            }

            boolean daDanhGia = false;
            Integer soSao = null;
            String noiDungDg = null;
            if (danhGiaSanPhamRepository != null && it.getId() != null) {
                Optional<DanhGiaSanPham> optDg = danhGiaSanPhamRepository.findByMaChiTietDonHangId(it.getId());
                if (optDg.isPresent()) {
                    daDanhGia = true;
                    soSao = optDg.get().getSoSao();
                    noiDungDg = optDg.get().getNoiDung();
                }
            }

            // Làm sạch tên sản phẩm hiển thị cho khách: loại bỏ các tiền tố mã [SP-...] hoặc mã SKU nội bộ
            String tenSpSach = lamSachTenSanPhamChoKhach(it.getTenSanPham());
            // Ưu tiên màu/size đã chụp vào hóa đơn lúc đặt ("Tên (Màu / Size)"), chỉ dùng dữ liệu biến thể hiện tại khi đơn cũ không có
            String[] phanLoaiSnapshot = tachPhanLoaiSnapshot(tenSpSach);
            if (phanLoaiSnapshot != null) {
                tenSpSach = phanLoaiSnapshot[0];
                tenMau = phanLoaiSnapshot[1];
                tenKichThuoc = phanLoaiSnapshot[2];
            }

            itemDtos.add(DonHangItemDto.builder()
                    .id(it.getId())
                    .maBienTheId(it.getMaBienTheId())
                    .maSanPhamId(sanPhamId)
                    .maComboId(it.getMaComboId())
                    .nhomComboToken(it.getNhomComboToken())
                    .tenSanPham(tenSpSach)
                    .maSanPham(maSanPham)
                    .maSku(it.getMaSku())
                    .donGia(it.getDonGia())
                    .soLuong(sl)
                    .thanhTien(it.getThanhTien())
                    .hinhAnhUrl(imgUrl)
                    .tenMau(tenMau)
                    .tenKichThuoc(tenKichThuoc)
                    .slug(slug)
                    .trangThaiItem(it.getTrangThaiItem() != null ? it.getTrangThaiItem() : "BINH_THUONG")
                    .ghiChuItem(it.getGhiChuItem())
                    .daDanhGia(daDanhGia)
                    .soSaoDanhGia(soSao)
                    .noiDungDanhGia(noiDungDg)
                    .build());
        }

        BigDecimal tongTienHangGoc = tongTienTatCa;
        BigDecimal tienHangThatLac = tienHangMat;

        // Không ghi DB trong hàm đọc DTO (chuyenDoiDonHangSangDto được gọi từ các hàm @Transactional(readOnly = true))

        String maTt = (dh.getTrangThaiDonHang() != null) ? dh.getTrangThaiDonHang().getMaTrangThai() : "CHO_XAC_NHAN";
        boolean coTheHuy = ("CHO_XAC_NHAN".equalsIgnoreCase(maTt) || "DANG_XU_LY".equalsIgnoreCase(maTt))
                && (dh.getMaVanDon() == null || dh.getMaVanDon().isBlank());
        boolean laDonHoanThanh = "HOAN_THANH".equalsIgnoreCase(maTt) || (dh.getTrangThaiDonHang() != null && dh.getTrangThaiDonHang().getId() == 4);

        List<DonHangItemDto> monKhongThatLac = itemDtos.stream()
                .filter(it -> !"MAT_HANG".equalsIgnoreCase(it.getTrangThaiItem()))
                .toList();

        List<LichSuTrangThaiDonHangResponse> lichSu = Collections.emptyList();
        try {
            lichSu = quanLyVanDonService.layLichSuDonHang(dh.getId());
            // Loại bỏ hoàn toàn mã SKU hoặc mã sản phẩm nội bộ để khách hàng chỉ nhìn thấy tên sản phẩm dễ hiểu
            if (lichSu != null) {
                for (LichSuTrangThaiDonHangResponse ls : lichSu) {
                    if (ls.getGhiChu() != null) {
                        ls.setGhiChu(lamSachGhiChuChoKhach(ls.getGhiChu()));
                    }
                }
            }
        } catch (Exception ignored) {
        }

        LocalDateTime mocHoanThanh = dh.getNgayTao();
        if (lichSu != null) {
            for (LichSuTrangThaiDonHangResponse ls : lichSu) {
                if (ls.getMaTrangThai() != null && "HOAN_THANH".equalsIgnoreCase(ls.getMaTrangThai()) && ls.getNgayChuyen() != null) {
                    // Lấy lần đầu đơn chuyển "Đã nhận hàng" (đồng bộ với DoiTraService.layNgayHoanThanhDonHang)
                    mocHoanThanh = ls.getNgayChuyen();
                    break;
                }
            }
        }
        long soNgayDaQua = mocHoanThanh != null
                ? Math.max(0L, java.time.temporal.ChronoUnit.DAYS.between(mocHoanThanh.toLocalDate(), java.time.LocalDate.now()))
                : 0L;
        long soNgayConLaiDoiHang = Math.max(0L, DoiTraService.SO_NGAY_DOI_HANG - soNgayDaQua);
        long soNgayConLaiHoanTien = Math.max(0L, DoiTraService.SO_NGAY_HOAN_TIEN - soNgayDaQua);

        Map<Long, Integer> daDoiTraMap = new HashMap<>();
        if (chiTietSanPhamDoiTraRepository != null && dh.getId() != null) {
            try {
                List<ChiTietSanPhamDoiTra> dsDoiTra = chiTietSanPhamDoiTraRepository.findDangXuLyHoacHoanThanhByMaDonHangId(dh.getId());
                if (dsDoiTra != null) {
                    for (ChiTietSanPhamDoiTra rmaItem : dsDoiTra) {
                        if (rmaItem.getMaChiTietDonHangId() != null && rmaItem.getSoLuongTra() != null) {
                            daDoiTraMap.merge(rmaItem.getMaChiTietDonHangId(), rmaItem.getSoLuongTra(), Integer::sum);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        boolean laDonTaiQuay = "TAI_QUAY".equalsIgnoreCase(dh.getLoaiDonHang());
        boolean laTrangThaiCoTheDoiTra = laDonHoanThanh
                || "DANG_DOI_TRA".equalsIgnoreCase(maTt)
                || "DA_DOI_HANG".equalsIgnoreCase(maTt)
                || "DA_TRA_HANG".equalsIgnoreCase(maTt);
        boolean daDanhGiaHet = !monKhongThatLac.isEmpty() && monKhongThatLac.stream().allMatch(DonHangItemDto::isDaDanhGia);
        boolean coMonHopLeDoiTra = monKhongThatLac.stream()
                .anyMatch(it -> ((it.getSoLuong() != null ? it.getSoLuong() : 1) - daDoiTraMap.getOrDefault(it.getId(), 0)) > 0);
        boolean conHanDoiTra = soNgayDaQua <= DoiTraService.SO_NGAY_DOI_HANG;
        boolean thanhToanHopLe = dh.isDaThanhToan() || (dh.getTongThanhToan() != null && dh.getTongThanhToan().signum() == 0);
        boolean coTheDoiTra = laTrangThaiCoTheDoiTra && !laDonTaiQuay && coMonHopLeDoiTra && conHanDoiTra && thanhToanHopLe;

        String lyDoKhongTheDoiTra = null;
        if (laTrangThaiCoTheDoiTra && !coTheDoiTra) {
            if (laDonTaiQuay) {
                lyDoKhongTheDoiTra = "Đơn hàng mua tại quầy không hỗ trợ đổi/trả online. Quý khách vui lòng mang sản phẩm và hóa đơn trực tiếp ra quầy SIMPLAIN STORE trong vòng "
                        + DoiTraService.SO_NGAY_DOI_HANG + " ngày để được hỗ trợ đổi/trả.";
            } else if (!thanhToanHopLe) {
                lyDoKhongTheDoiTra = "Đơn chưa xác nhận thanh toán, chưa thể tạo phiếu đổi trả.";
            } else if (!conHanDoiTra) {
                lyDoKhongTheDoiTra = "Đơn hàng đã quá thời hạn Đổi/Trả (" + DoiTraService.SO_NGAY_DOI_HANG + " ngày kể từ ngày nhận hàng).";
            } else if (monKhongThatLac.isEmpty()) {
                lyDoKhongTheDoiTra = "Đơn hàng đã bị thất lạc toàn bộ hàng trên đường giao và đã được hoàn tất tiền/khấu trừ hóa đơn. Không còn sản phẩm để áp dụng chính sách Đổi/Trả!";
            } else if (!coMonHopLeDoiTra) {
                lyDoKhongTheDoiTra = "Tất cả sản phẩm trong đơn hàng này đã được gửi yêu cầu hoặc hoàn tất Đổi/Trả.";
            } else {
                lyDoKhongTheDoiTra = "Đơn hàng không có sản phẩm nào đủ điều kiện để áp dụng chính sách Đổi/Trả!";
            }
        }

        int stepperIndex = 1;
        String moTa = "Đơn hàng đang chờ nhân viên xác nhận";
        if ("CHO_XAC_NHAN".equalsIgnoreCase(maTt)) {
            stepperIndex = 1;
            moTa = "Đơn hàng đã được ghi nhận vào hệ thống và đang chờ duyệt";
        } else if ("DANG_XU_LY".equalsIgnoreCase(maTt)) {
            stepperIndex = 2;
            moTa = "Cửa hàng đã xác nhận đơn và đang đóng gói kiện hàng chuẩn bị giao";
        } else if ("DANG_GIAO".equalsIgnoreCase(maTt)) {
            stepperIndex = 3;
            moTa = "Kiện hàng đang trên đường vận chuyển giao tận nơi đến bạn";
        } else if ("THAT_LAC_MOT_PHAN".equalsIgnoreCase(maTt)) {
            stepperIndex = 3;
            moTa = "Đơn hàng bị thất lạc một phần hàng khi vận chuyển. Các sản phẩm còn lại vẫn giữ nguyên và đang tiếp tục giao!";
        } else if ("HANG_THAT_LAC".equalsIgnoreCase(maTt)) {
            stepperIndex = -2;
            moTa = "Đơn hàng bị đơn vị vận chuyển làm thất lạc toàn bộ kiện hàng. Shop đang xử lý đền bù / hoàn tiền cho bạn!";
        } else if ("HOAN_THANH".equalsIgnoreCase(maTt)) {
            stepperIndex = 4;
            moTa = "TAI_QUAY".equalsIgnoreCase(dh.getLoaiDonHang()) ? "Đã hoàn thành" : "Đơn hàng đã được giao thành công";
        } else if ("DA_HUY".equalsIgnoreCase(maTt)) {
            stepperIndex = -1;
            moTa = "Đơn hàng đã hủy";
        } else if ("GIAO_THAT_BAI".equalsIgnoreCase(maTt)) {
            stepperIndex = -1;
            moTa = "Giao hàng không thành công, kiện hàng đã được hoàn về cửa hàng"
                    + (dh.isDaThanhToan() ? ". Shop sẽ hoàn tiền cho bạn" : "");
        } else if ("DANG_DOI_TRA".equalsIgnoreCase(maTt)) {
            stepperIndex = 5;
            moTa = "Đơn hàng đang trong quy trình Đổi / Trả hàng hóa (RMA)";
        } else if ("DA_TRA_HANG".equalsIgnoreCase(maTt)) {
            stepperIndex = 6;
            moTa = "Đơn hàng đã hoàn tất Trả hàng & Hoàn tiền";
        } else if ("DA_DOI_HANG".equalsIgnoreCase(maTt)) {
            stepperIndex = 6;
            moTa = "Đơn hàng đã hoàn tất Đổi sang sản phẩm mới";
        }

        String tenDvvc = (dh.getMaVanDon() != null && !dh.getMaVanDon().isBlank())
                ? "Simplain Express & Giao Hàng Tiết Kiệm (GHTK)"
                : "Simplain Express";

        if (settlement.refunded().signum() > 0 && !"DANG_DOI_TRA".equals(maTt)) {
            if (settlement.exchanged()) {
                moTa = "Đã đổi hàng và hoàn tiền cho phần hàng trả";
            } else if ("HOAN_THANH".equals(maTt)) {
                moTa = "Đã nhận hàng và hoàn tiền một phần";
            }
        }
        return DonHangKhachHangDto.builder()
                .doiSoat(settlement)
                .tienChoHoanVanDon(QuanLyVanDonService.tienChoHoanVanDon(dh, items))
                .donHang(dh)
                .danhSachItem(itemDtos)
                .tongSoLuong(soLuongConLai > 0 ? soLuongConLai : (tongSoLuong > 0 ? tongSoLuong : 1))
                .tongTienHangGoc(tongTienHangGoc)
                .tienHangThatLac(tienHangThatLac)
                .soLuongMonThatLac(soLuongMat)
                .soLuongMonConLai(soLuongConLai)
                .coTheHuy(coTheHuy)
                .stepperIndex(stepperIndex)
                .lichSuVanDon(lichSu)
                .hinhAnhDauTien(hinhAnhDauTien)
                .tenDonViVanChuyen(tenDvvc)
                .moTaTrangThaiHienTai(moTa)
                .daDanhGiaHet(daDanhGiaHet)
                .coTheDoiTra(coTheDoiTra)
                .lyDoKhongTheDoiTra(lyDoKhongTheDoiTra)
                .soNgayConLaiDoiHang(soNgayConLaiDoiHang)
                .soNgayConLaiHoanTien(soNgayConLaiHoanTien)
                .build();
    }

    /**
     * Tiện ích làm sạch tên sản phẩm cho giao diện khách hàng (loại bỏ mã [SP-...], [SKU-...]).
     */
    private static final java.util.regex.Pattern MAU_PHAN_LOAI_SNAPSHOT =
            java.util.regex.Pattern.compile("^(.+?)\\s*\\(([^()/]+?)\\s*/\\s*([^()]+?)\\)$");

    /**
     * Tách "Tên (Màu / Size)" đã lưu trong chi_tiet_don_hang thành [tên, màu, size]; null nếu tên không có phần phân loại.
     */
    static String[] tachPhanLoaiSnapshot(String ten) {
        if (ten == null) return null;
        java.util.regex.Matcher m = MAU_PHAN_LOAI_SNAPSHOT.matcher(ten.trim());
        if (!m.matches()) return null;
        String mau = m.group(2).trim();
        String size = m.group(3).trim();
        if (mau.isEmpty() || size.isEmpty() || "null".equalsIgnoreCase(mau) || "null".equalsIgnoreCase(size)) return null;
        return new String[]{m.group(1).trim(), mau, size};
    }

    public static String lamSachTenSanPhamChoKhach(String ten) {
        if (ten == null) return "Sản phẩm";
        String clean = ten;
        clean = clean.replaceAll("(?i)\\[(?:Gói Combo|Thành phần Combo|Combo):[^\\]]+\\]\\s*", "");
        clean = clean.replaceAll("(?i)\\[SP-[^\\]]+\\]\\s*[-]\\s*", "");
        clean = clean.replaceAll("(?i)\\[SP-[^\\]]+\\]\\s*", "");
        clean = clean.replaceAll("(?i)\\bSP-[A-Za-z0-9_-]+\\s*[-]\\s*", "");
        clean = clean.replaceAll("(?i)\\[(?:SKU|SPCT)-[^\\]]+\\]\\s*", "");
        clean = clean.replaceAll("(?i)\\b(?:SKU|SPCT)-[A-Za-z0-9_-]+\\b", "");
        clean = clean.replaceAll("(?i)Sản phẩm (?:SKU|Mã SPCT):\\s*", "");
        clean = clean.replaceAll("\\s{2,}", " ").trim();
        return clean.isEmpty() ? "Sản phẩm" : clean;
    }

    /**
     * Tiện ích làm sạch ghi chú lịch sử trạng thái cho khách hàng (loại bỏ mã sản phẩm, SKU, thuật ngữ kho).
     */
    public static String lamSachGhiChuChoKhach(String gc) {
        if (gc == null) return "";
        String s = gc;
        // 1. Xóa các mã sản phẩm dạng [SP-...] hoặc SP-...
        s = s.replaceAll("(?i)\\[SP-[^\\]]+\\]\\s*[-]\\s*", "");
        s = s.replaceAll("(?i)\\[SP-[^\\]]+\\]\\s*", "");
        s = s.replaceAll("(?i)\\bSP-[A-Za-z0-9_-]+\\s*[-]\\s*", "");
        s = s.replaceAll("(?i)\\bSP-[A-Za-z0-9_-]+\\b", "");
        // 2. Xóa các mã SKU dạng (SKU-...) hoặc [SKU-...] hoặc SKU-...
        s = s.replaceAll("(?i)\\s*\\([A-Z0-9_-]*(?:SKU|SPCT)-[^)]*\\)", "");
        s = s.replaceAll("(?i)\\[(?:SKU|SPCT)-[^\\]]+\\]\\s*", "");
        s = s.replaceAll("(?i)\\b(?:SKU|SPCT)-[A-Za-z0-9_-]+\\b", "");
        // 3. Xóa các tiền tố nhãn nội bộ: "Mã sản phẩm: ...", "Mã SKU: ...", "Mã SP: ..."
        s = s.replaceAll("(?i)Mã\\s+(?:sản phẩm|SP|SKU|SPCT|biến thể)\\s*:\\s*[^,\\]\\)\\.]+", "");
        s = s.replaceAll("(?i)Sản phẩm (?:SKU|Mã SPCT):\\s*", "");
        // 4. Xóa các thuật ngữ nội bộ kho và thông tin vận đơn/đối tác không cần thiết cho khách
        s = s.replaceAll("(?i)\\s*\\(Mã(?:\\s+vận\\s+đơn)?:[^)]*\\)", "");
        s = s.replaceAll("(?i)\\s*-\\s*(?:Giao Hàng Tiết Kiệm|GHTK|Giao Hàng Nhanh|GHN|Viettel Post|VTP|VNPost|J&T|Bưu Điện Việt Nam)[^)]*", "");
        s = s.replaceAll("(?i)Tồn kho sản phẩm bị mất TUYỆT ĐỐI KHÔNG CỘNG LẠI\\.?\\s*", "");
        s = s.replaceAll("(?i)TỒN KHO KHÔNG ĐƯỢC CỘNG LẠI\\.?\\s*", "");
        s = s.replaceAll("(?i)Ghi nhận biên bản thất thoát kho,?\\s*", "");
        // 5. Dọn dẹp dấu ngoặc rỗng, dấu hai chấm thừa, khoảng trắng thừa
        s = s.replaceAll("\\[\\s*\\]", "").replaceAll("\\(\\s*\\)", "");
        s = s.replaceAll("\\s{2,}", " ").trim();
        return s;
    }

    /**
     * Lấy danh sách phân trang các đơn hàng của khách hàng (US23 - Tiêu chí 1).
     */
    @Transactional(readOnly = true)
    public Page<DonHangKhachHangDto> layDanhSachDonHangCuaKhachHang(
            Long khachHangId,
            String soDienThoai,
            String maTrangThai,
            String tuKhoa,
            Pageable pageable) {
        return layDanhSachDonHangCuaKhachHang(khachHangId, soDienThoai, maTrangThai, tuKhoa, null, null, null, pageable);
    }

    public Page<DonHangKhachHangDto> layDanhSachDonHangCuaKhachHang(
            Long khachHangId,
            String soDienThoai,
            String maTrangThai,
            String tuKhoa,
            BigDecimal minGia,
            BigDecimal maxGia,
            String maPhuongThuc,
            Pageable pageable) {
        String tt = (maTrangThai != null && !maTrangThai.isBlank() && !"TAT_CA".equalsIgnoreCase(maTrangThai))
                ? maTrangThai.trim()
                : null;
        String kw = (tuKhoa != null && !tuKhoa.isBlank()) ? tuKhoa.trim() : null;
        String pttt = (maPhuongThuc != null && !maPhuongThuc.isBlank() && !"TAT_CA".equalsIgnoreCase(maPhuongThuc)) ? maPhuongThuc.trim() : null;

        Page<DonHang> page = donHangRepository.timKiemDonHangCuaKhachHangNangCao(
                khachHangId, soDienThoai, tt, kw, minGia, maxGia, pttt, pageable);
        var settlements = doiSoatDoiTra(page.getContent());
        return page.map(dh -> chuyenDoiDonHangSangDto(dh, settlements.get(dh.getId())));
    }

    /**
     * Thống kê số lượng đơn hàng theo từng trạng thái phục vụ hiển thị Badge số lượng trên Tab (US23).
     */
    @Transactional(readOnly = true)
    public Map<String, Long> demSoLuongDonHangTheoCacTrangThai(Long khachHangId, String soDienThoai) {
        Map<String, Long> counts = new HashMap<>();
        counts.put("TAT_CA", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "TAT_CA"));
        counts.put("CHO_XAC_NHAN", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "CHO_XAC_NHAN"));
        counts.put("DANG_XU_LY", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DANG_XU_LY"));
        counts.put("DANG_GIAO", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DANG_GIAO"));
        counts.put("HOAN_THANH", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "HOAN_THANH"));
        counts.put("DA_HUY", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DA_HUY"));
        counts.put("DANG_DOI_TRA", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DANG_DOI_TRA"));
        counts.put("DA_TRA_HANG", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DA_TRA_HANG"));
        counts.put("DA_DOI_HANG", donHangRepository.demDonHangCuaKhachHangTheoTrangThai(khachHangId, soDienThoai, "DA_DOI_HANG"));
        return counts;
    }

    /**
     * Lấy thông tin chi tiết đơn hàng của khách hàng (US23 - Tiêu chí 2 - Chống IDOR).
     */
    @Transactional(readOnly = true)
    public DonHangKhachHangDto layChiTietDonHangCuaKhachHang(String maDonHang, Long khachHangId, String soDienThoai) {
        if (maDonHang == null || maDonHang.isBlank()) {
            throw new IllegalArgumentException("Mã đơn hàng không được để trống!");
        }

        DonHang dh = donHangRepository.timTheoMaDonVaKhachHang(maDonHang.trim(), khachHangId, soDienThoai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng [" + maDonHang + "] hoặc bạn không có quyền xem đơn hàng này!"));

        return chuyenDoiDonHangSangDto(dh);
    }

    /** Chỉ nhận tài khoản cho khoản đang chờ hoàn của vận đơn. RMA có tài khoản riêng. */
    @Transactional
    public void luuTaiKhoanHoanTien(String maDon, Long khachId, String dienThoai, String nganHang,
                                     String soTaiKhoan, String chuTaiKhoan, String ghiChu) {
        DonHang dh = donHangRepository.timTheoMaDonVaKhachHang(maDon, khachId, dienThoai)
                .orElseThrow(() -> new IllegalArgumentException("Bạn không có quyền thực hiện trên đơn hàng này!"));
        khoaDonHang(dh);
        kiemTraTienChoHoan(dh);
        if (nganHang == null || nganHang.isBlank() || nganHang.length() > 100
                || soTaiKhoan == null || !soTaiKhoan.trim().matches("[0-9]{6,20}")
                || chuTaiKhoan == null || chuTaiKhoan.trim().length() < 3 || chuTaiKhoan.length() > 150
                || (ghiChu != null && ghiChu.length() > 500)) {
            throw new IllegalArgumentException("Vui lòng kiểm tra ngân hàng, số tài khoản và tên chủ tài khoản.");
        }
        dh.setNganHangHoanTien(nganHang.trim());
        dh.setSoTaiKhoanHoanTien(soTaiKhoan.trim());
        dh.setChuTaiKhoanHoanTien(chuTaiKhoan.trim().toUpperCase(Locale.ROOT));
        if (ghiChu != null && !ghiChu.isBlank()) dh.setGhiChuHoanTien(ghiChu.trim());
        donHangRepository.save(dh);
    }

    private BigDecimal kiemTraTienChoHoan(DonHang dh) {
        BigDecimal amount = QuanLyVanDonService.tienChoHoanVanDon(dh,
                chiTietDonHangRepository.findByMaDonHangId(dh.getId()));
        if (amount.signum() <= 0) {
            throw new IllegalStateException("Đơn hàng không còn khoản chờ hoàn do hủy, giao thất bại hoặc thất lạc.");
        }
        return amount;
    }

    /** Khóa cùng dòng với khách cập nhật tài khoản và nhân viên xử lý vận đơn. */
    @Transactional
    public DonHang xacNhanHoanVanDon(Long id, String maGiaoDich, String bill, NhanVien actor) {
        DonHang dh = donHangRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Đơn hàng không tồn tại!"));
        khoaDonHang(dh);
        if (bill == null || bill.isBlank()) {
            throw new IllegalArgumentException("Vui lòng tải lên ảnh biên lai chuyển tiền hoàn cho khách hàng!");
        }
        BigDecimal amount = kiemTraTienChoHoan(dh);
        if (maGiaoDich == null || maGiaoDich.isBlank() || maGiaoDich.length() > 100) {
            throw new IllegalArgumentException("Vui lòng cung cấp mã giao dịch hoàn tiền hợp lệ.");
        }
        if (dh.getSoTaiKhoanHoanTien() == null || dh.getSoTaiKhoanHoanTien().isBlank()
                || dh.getNganHangHoanTien() == null || dh.getNganHangHoanTien().isBlank()
                || dh.getChuTaiKhoanHoanTien() == null || dh.getChuTaiKhoanHoanTien().isBlank()) {
            throw new IllegalStateException("Chưa đủ thông tin tài khoản nhận hoàn tiền.");
        }
        dh.setTienDaHoanVanDon(Objects.requireNonNullElse(dh.getTienDaHoanVanDon(), BigDecimal.ZERO).add(amount));
        dh.setAnhBillHoanTien(bill.trim());
        dh.setMaGiaoDichHoanTien(maGiaoDich.trim());
        dh.setNgayHoanTien(LocalDateTime.now());
        dh.setTrangThaiHoanTien("DA_HOAN_TIEN");
        dh.setNgayCapNhat(dh.getNgayHoanTien());
        dh.setGhiChuHoanTien("Tổng đã hoàn theo vận đơn " + dh.getTienDaHoanVanDon().toPlainString() + " đ.");
        lichSuTrangThaiDonHangRepository.save(LichSuTrangThaiDonHang.builder()
                .donHang(dh).trangThaiMoi(dh.getTrangThaiDonHang()).nguoiThucHien(actor)
                .ghiChu("Shop đã hoàn tiền theo vận đơn " + amount.toPlainString() + " đ (Mã GD: "
                        + maGiaoDich.trim() + "). Biên lai: " + bill.trim())
                .ngayChuyen(dh.getNgayHoanTien()).build());
        return donHangRepository.save(dh);
    }

    /**
     * Khách hàng tự hủy đơn hàng (US23 - Validate form chuyên nghiệp).
     */
    @Transactional(rollbackFor = Exception.class)
    public DonHang khachHangHuyDonHang(String maDonHang, Long khachHangId, String soDienThoai, HuyDonHangRequest req) {
        if (req == null || req.getLyDoHuy() == null || req.getLyDoHuy().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn lý do hủy đơn hàng!");
        }

        DonHang dh = donHangRepository.timTheoMaDonVaKhachHang(maDonHang.trim(), khachHangId, soDienThoai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng [" + maDonHang + "] hoặc bạn không có quyền thao tác trên đơn hàng này!"));
        khoaDonHang(dh);

        String maTtHienTai = (dh.getTrangThaiDonHang() != null) ? dh.getTrangThaiDonHang().getMaTrangThai() : "";
        boolean choPhepHuy = ("CHO_XAC_NHAN".equalsIgnoreCase(maTtHienTai) || "DANG_XU_LY".equalsIgnoreCase(maTtHienTai))
                && (dh.getMaVanDon() == null || dh.getMaVanDon().isBlank());

        if (!choPhepHuy) {
            if (dh.getMaVanDon() != null && !dh.getMaVanDon().isBlank()) {
                throw new IllegalStateException("Đơn hàng đã bàn giao cho đơn vị vận chuyển, không thể tự hủy trên web. Vui lòng liên hệ CSKH để được hỗ trợ!");
            } else if ("DANG_GIAO".equalsIgnoreCase(maTtHienTai)) {
                throw new IllegalStateException("Đơn hàng đã được xuất kho và đang trên đường giao hàng, không thể tự hủy!");
            } else if ("HOAN_THANH".equalsIgnoreCase(maTtHienTai)) {
                throw new IllegalStateException("Đơn hàng đã hoàn thành, không thể hủy!");
            } else if ("DA_HUY".equalsIgnoreCase(maTtHienTai)) {
                throw new IllegalStateException("Đơn hàng này đã bị hủy trước đó!");
            } else {
                throw new IllegalStateException("Trạng thái đơn hàng không hợp lệ để hủy!");
            }
        }

        TrangThaiDonHang ttHuy = trangThaiDonHangRepository.findByMaTrangThai("DA_HUY")
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy trạng thái [DA_HUY]!"));

        dh.setTrangThaiDonHang(ttHuy);

        // Lưu thông tin hoàn tiền chỉ khi khách THỰC SỰ đã trả tiền (cổng thanh toán báo thành công
        // hoặc nhân viên đã xác nhận đã nhận tiền). Đơn chọn VNPay/MoMo nhưng chưa trả thì không có gì để hoàn.
        boolean laDonThanhToanTruoc = dh.isDaThanhToan()
                && (dh.getTongThanhToan() == null || dh.getTongThanhToan().signum() > 0);

        if (laDonThanhToanTruoc) {
            if (req.getNganHangHoanTien() != null && !req.getNganHangHoanTien().isBlank()
                    && req.getSoTaiKhoanHoanTien() != null && !req.getSoTaiKhoanHoanTien().isBlank()) {
                dh.setNganHangHoanTien(req.getNganHangHoanTien().trim());
                dh.setSoTaiKhoanHoanTien(req.getSoTaiKhoanHoanTien().trim());
                if (req.getChuTaiKhoanHoanTien() != null && !req.getChuTaiKhoanHoanTien().isBlank()) {
                    dh.setChuTaiKhoanHoanTien(req.getChuTaiKhoanHoanTien().trim().toUpperCase());
                }
            }
            if (dh.getTrangThaiHoanTien() == null || dh.getTrangThaiHoanTien().isBlank()) {
                dh.setTrangThaiHoanTien("CHO_HOAN_TIEN");
            }
        }

        DonHang dhSaved = donHangRepository.saveAndFlush(dh);

        // 1. Hoàn trả tồn kho thật nguyên tử (chỉ khi đơn đã từng trừ kho: đơn trả trước hoặc COD đã xác nhận)
        List<ChiTietDonHang> items = chiTietDonHangRepository.findByMaDonHangId(dhSaved.getId());
        boolean daTruKho = !("CHO_XAC_NHAN".equalsIgnoreCase(maTtHienTai) && !quanLyVanDonService.laDonThanhToanTruoc(dhSaved));
        if (daTruKho) {
            for (ChiTietDonHang item : items) {
                if (item.getMaBienTheId() != null && item.getSoLuong() != null && item.getSoLuong() > 0) {
                    bienTheSanPhamRepository.hoanTonKhoAtomic(item.getMaBienTheId(), item.getSoLuong());
                    log.info("US23: Đã hoàn trả {} cái vào tồn kho cho biến thể #{}", item.getSoLuong(), item.getMaBienTheId());
                }
            }
        }

        // 2. Hoàn trả điểm Coolcash nếu đơn hàng đã dùng điểm
        Long targetKhId = (dhSaved.getKhachHang() != null) ? dhSaved.getKhachHang().getId() : khachHangId;
        if (dhSaved.getTienCoolcashDung() != null && dhSaved.getTienCoolcashDung().compareTo(BigDecimal.ZERO) > 0) {
            if (targetKhId != null) {
                loyaltyHoiVienService.hoanDiemKhiHuyDon(targetKhId, dhSaved.getId(), dhSaved.getMaDonHang(), dhSaved.getTienCoolcashDung());
            }
        }

        // 2.1. Hoàn lượt Voucher và suất Flash Sale đã dùng cho đơn (US5.03)
        if (hoanKhuyenMaiService != null) {
            hoanKhuyenMaiService.hoanVoucherVaSuatFlashSale(dhSaved, items);
        }

        // 2.6. Đồng bộ hủy các giao dịch thanh toán đang chờ nếu khách chưa thanh toán
        if (!dhSaved.isDaThanhToan() && giaoDichThanhToanRepository != null) {
            List<GiaoDichThanhToan> dsGiaoDich = giaoDichThanhToanRepository.findByDonHangIdOrderByIdDesc(dhSaved.getId());
            for (GiaoDichThanhToan gd : dsGiaoDich) {
                if (GiaoDichThanhToanService.TRANG_THAI_CHO.equalsIgnoreCase(gd.getTrangThai())) {
                    gd.setTrangThai(GiaoDichThanhToanService.TRANG_THAI_DA_HUY);
                    giaoDichThanhToanRepository.save(gd);
                }
            }
        }

        // 3. Ghi log lịch sử trạng thái
        String note = "Khách hàng hủy đơn: " + req.getLyDoHuy().trim();
        if (req.getGhiChuChiTiet() != null && !req.getGhiChuChiTiet().isBlank()) {
            note += " (" + req.getGhiChuChiTiet().trim() + ")";
        }

        LichSuTrangThaiDonHang logRecord = LichSuTrangThaiDonHang.builder()
                .donHang(dhSaved)
                .trangThaiMoi(ttHuy)
                .nguoiThucHien(null)
                .ghiChu(note)
                .ngayChuyen(LocalDateTime.now())
                .build();
        lichSuTrangThaiDonHangRepository.saveAndFlush(logRecord);


        DonHang ketQua = donHangRepository.findById(dhSaved.getId()).orElse(dhSaved);
        log.info("US23: Khách hàng đã hủy đơn hàng #{} thành công. Lý do: {}", ketQua.getMaDonHang(), note);
        return ketQua;
    }
}
