package vn.fpoly.simplain.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.BienTheHangLoatItemRequest;
import vn.fpoly.simplain.dto.ThemNhanhBienTheRequest;
import vn.fpoly.simplain.entity.BoSuuTap;
import vn.fpoly.simplain.entity.ChatLieu;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.FormDang;
import vn.fpoly.simplain.entity.KichThuoc;
import vn.fpoly.simplain.entity.MauSac;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.repository.BienTheSanPhamRepository;
import vn.fpoly.simplain.repository.BoSuuTapRepository;
import vn.fpoly.simplain.repository.ChatLieuRepository;
import vn.fpoly.simplain.repository.DanhMucRepository;
import vn.fpoly.simplain.repository.FormDangRepository;
import vn.fpoly.simplain.repository.KichThuocRepository;
import vn.fpoly.simplain.repository.MauSacRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Trang thêm sản phẩm (trang con /admin/san-pham/them): lưu sản phẩm, ảnh và toàn bộ biến thể trong một giao dịch.
 *
 * <p>Quy tắc nghiệp vụ:
 * <ul>
 *   <li>Giá vốn (gia_goc) của biến thể mới = 0, tồn kho = 0. Hàng và giá vốn vào qua phiếu nhập hàng
 *       (phiếu nhập đầu tiên đặt giá vốn = giá nhập, xem NhapHangService.congTonKhoBienThe).</li>
 *   <li>Giá bán cơ bản của sản phẩm (gia_co_ban) = giá bán thấp nhất trong các biến thể.</li>
 *   <li>Slug tự tạo từ tên sản phẩm, trùng thì thêm hậu tố số.</li>
 * </ul>
 */
@Service
public class ThemSanPhamService {

    private static final BigDecimal GIA_TOI_DA = new BigDecimal("999999999");

    private final SanPhamService sanPhamService;
    private final BienTheSanPhamService bienTheSanPhamService;
    private final SanPhamRepository sanPhamRepository;
    private final BienTheSanPhamRepository bienTheSanPhamRepository;
    private final MauSacRepository mauSacRepository;
    private final KichThuocRepository kichThuocRepository;
    private final ChatLieuRepository chatLieuRepository;
    private final FormDangRepository formDangRepository;

    @Autowired(required = false)
    private DanhMucRepository danhMucRepository;

    @Autowired(required = false)
    private BoSuuTapRepository boSuuTapRepository;

    @Autowired
    public ThemSanPhamService(SanPhamService sanPhamService,
                              BienTheSanPhamService bienTheSanPhamService,
                              SanPhamRepository sanPhamRepository,
                              BienTheSanPhamRepository bienTheSanPhamRepository,
                              MauSacRepository mauSacRepository,
                              KichThuocRepository kichThuocRepository,
                              ChatLieuRepository chatLieuRepository,
                              FormDangRepository formDangRepository) {
        this.sanPhamService = sanPhamService;
        this.bienTheSanPhamService = bienTheSanPhamService;
        this.sanPhamRepository = sanPhamRepository;
        this.bienTheSanPhamRepository = bienTheSanPhamRepository;
        this.mauSacRepository = mauSacRepository;
        this.kichThuocRepository = kichThuocRepository;
        this.chatLieuRepository = chatLieuRepository;
        this.formDangRepository = formDangRepository;
    }

    /** Một dòng trong bảng biến thể của trang thêm sản phẩm. */
    public record DongBienThe(Long maMauSacId, Long maKichThuocId, String maSku, BigDecimal giaBan) {
    }

    /** Gợi ý mã sản phẩm chưa dùng dạng SP00123. */
    @Transactional(readOnly = true)
    public String goiYMaSanPham() {
        long so = sanPhamRepository.count() + 1;
        String ma = String.format("SP%05d", so);
        while (sanPhamRepository.existsByMaSanPhamIgnoreCase(ma)) {
            so++;
            ma = String.format("SP%05d", so);
        }
        return ma;
    }

    /** Tạo slug không dấu từ tên, thêm -2, -3... nếu đã có sản phẩm dùng. */
    @Transactional(readOnly = true)
    public String taoSlugDuyNhat(String ten) {
        String goc = Normalizer.normalize(ten == null ? "" : ten, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (goc.length() > 240) {
            goc = goc.substring(0, 240).replaceAll("-+$", "");
        }
        if (goc.length() < 3) {
            goc = "san-pham" + (goc.isEmpty() ? "" : "-" + goc);
        }
        String slug = goc;
        int i = 2;
        while (sanPhamRepository.existsByDuongDanSlugIgnoreCase(slug)) {
            slug = goc + "-" + i++;
        }
        return slug;
    }

    @Transactional
    public SanPham taoSanPham(SanPham sanPham,
                              List<DongBienThe> danhSachBienThe,
                              MultipartFile anhChinh,
                              MultipartFile[] anhPhu,
                              Map<Long, MultipartFile> anhTheoMau) {
        if (sanPham == null) {
            throw new IllegalArgumentException("Dữ liệu sản phẩm không được để trống!");
        }
        if (anhChinh == null || anhChinh.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ảnh chính cho sản phẩm!");
        }
        if (sanPham.getMaChatLieuId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn chất liệu!");
        }
        if (sanPham.getMaFormDangId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn form dáng!");
        }

        // Lần 2: kiểm tra toàn bộ thuộc tính đã chọn còn đang bật hay không trước khi lưu
        Set<String> dsBiTat = new LinkedHashSet<>();
        if (danhMucRepository != null && sanPham.getMaDanhMucId() != null) {
            DanhMuc dm = danhMucRepository.findById(sanPham.getMaDanhMucId())
                    .orElseThrow(() -> new IllegalArgumentException("Danh mục được chọn không tồn tại!"));
            if (Boolean.FALSE.equals(dm.getKichHoat())) {
                dsBiTat.add("Danh mục: " + dm.getTenDanhMuc());
            }
        }
        if (boSuuTapRepository != null && sanPham.getMaBoSuuTapId() != null) {
            BoSuuTap bst = boSuuTapRepository.findById(sanPham.getMaBoSuuTapId())
                    .orElseThrow(() -> new IllegalArgumentException("Bộ sưu tập được chọn không tồn tại!"));
            if (Boolean.FALSE.equals(bst.getKichHoat())) {
                dsBiTat.add("Bộ sưu tập: " + bst.getTenBoSuuTap());
            }
        }
        ChatLieu cl = chatLieuRepository.findById(sanPham.getMaChatLieuId())
                .orElseThrow(() -> new IllegalArgumentException("Chất liệu được chọn không tồn tại!"));
        if (Boolean.FALSE.equals(cl.getKichHoat())) {
            dsBiTat.add("Chất liệu: " + cl.getTenChatLieu());
        }
        sanPham.setChatLieu(cl.getTenChatLieu());

        FormDang fd = formDangRepository.findById(sanPham.getMaFormDangId())
                .orElseThrow(() -> new IllegalArgumentException("Form dáng được chọn không tồn tại!"));
        if (Boolean.FALSE.equals(fd.getKichHoat())) {
            dsBiTat.add("Form dáng: " + fd.getTenFormDang());
        }
        sanPham.setFormDang(fd.getTenFormDang());

        if (danhSachBienThe != null) {
            Set<Long> mauDaKiemTra = new HashSet<>();
            Set<Long> sizeDaKiemTra = new HashSet<>();
            for (DongBienThe d : danhSachBienThe) {
                if (d.maMauSacId() != null && mauDaKiemTra.add(d.maMauSacId())) {
                    MauSac mau = mauSacRepository.findById(d.maMauSacId())
                            .orElseThrow(() -> new IllegalArgumentException("Màu sắc không tồn tại!"));
                    if (Boolean.FALSE.equals(mau.getKichHoat())) {
                        dsBiTat.add("Màu sắc: " + mau.getTenMau());
                    }
                }
                if (d.maKichThuocId() != null && sizeDaKiemTra.add(d.maKichThuocId())) {
                    KichThuoc size = kichThuocRepository.findById(d.maKichThuocId())
                            .orElseThrow(() -> new IllegalArgumentException("Size không tồn tại!"));
                    if (Boolean.FALSE.equals(size.getKichHoat())) {
                        dsBiTat.add("Kích thước: " + size.getTenKichThuoc());
                    }
                }
            }
        }
        if (!dsBiTat.isEmpty()) {
            throw new IllegalArgumentException("Không thể thêm sản phẩm vì các thuộc tính sau đã bị tắt: "
                    + String.join(", ", dsBiTat) + ". Vui lòng chọn lại!");
        }

        List<DongBienThe> dsHopLe = kiemTraBienThe(danhSachBienThe);
        BigDecimal giaThapNhat = dsHopLe.stream().map(DongBienThe::giaBan).min(BigDecimal::compareTo).orElseThrow();

        sanPham.setId(null);
        // Mã sản phẩm luôn tự sinh phía server; không dùng cờ nổi bật ở luồng thêm mới.
        sanPham.setMaSanPham(goiYMaSanPham());
        sanPham.setNoiBat(false);
        sanPham.setGiaCoBan(giaThapNhat);
        sanPham.setDuongDanSlug(taoSlugDuyNhat(sanPham.getTenSanPham()));
        SanPham saved = sanPhamService.them(sanPham);

        sanPhamService.luuAnhChoSanPhamTachBiet(saved.getId(), anhChinh, null, anhPhu, null);

        List<BienTheHangLoatItemRequest> items = new ArrayList<>();
        for (DongBienThe d : dsHopLe) {
            items.add(BienTheHangLoatItemRequest.builder()
                    .maSanPhamId(saved.getId())
                    .maMauSacId(d.maMauSacId())
                    .maKichThuocId(d.maKichThuocId())
                    .maSku(d.maSku())
                    .giaBan(d.giaBan())
                    .giaGoc(BigDecimal.ZERO)
                    .soLuong(0)
                    .kichHoat(true)
                    .build());
        }
        bienTheSanPhamService.themHangLoat(ThemNhanhBienTheRequest.builder()
                .maSanPhamId(saved.getId())
                .danhSachBienThe(items)
                .build());

        if (anhTheoMau != null) {
            for (Map.Entry<Long, MultipartFile> e : anhTheoMau.entrySet()) {
                if (e.getValue() != null && !e.getValue().isEmpty()) {
                    bienTheSanPhamService.ganAnhTheoMauSac(saved.getId(), e.getKey(), null, e.getValue(), null);
                }
            }
        }
        return saved;
    }

    private List<DongBienThe> kiemTraBienThe(List<DongBienThe> danhSach) {
        if (danhSach == null || danhSach.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất một màu và một size để tạo biến thể!");
        }
        Set<String> toHop = new HashSet<>();
        Set<String> skuDaDung = new HashSet<>();
        List<DongBienThe> ketQua = new ArrayList<>();
        for (DongBienThe d : danhSach) {
            if (d.maMauSacId() == null || d.maKichThuocId() == null) {
                throw new IllegalArgumentException("Biến thể thiếu màu hoặc size!");
            }
            MauSac mau = mauSacRepository.findById(d.maMauSacId())
                    .orElseThrow(() -> new IllegalArgumentException("Màu sắc không tồn tại!"));
            KichThuoc size = kichThuocRepository.findById(d.maKichThuocId())
                    .orElseThrow(() -> new IllegalArgumentException("Size không tồn tại!"));
            String tenDong = mau.getTenMau() + " / " + size.getTenKichThuoc();
            if (!toHop.add(d.maMauSacId() + ":" + d.maKichThuocId())) {
                throw new IllegalArgumentException("Biến thể " + tenDong + " bị trùng!");
            }
            if (d.giaBan() == null || d.giaBan().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Giá bán của " + tenDong + " phải lớn hơn 0!");
            }
            if (d.giaBan().compareTo(GIA_TOI_DA) > 0) {
                throw new IllegalArgumentException("Giá bán của " + tenDong + " không được vượt quá 999.999.999đ!");
            }
            String sku = d.maSku() == null ? "" : d.maSku().trim().toUpperCase(Locale.ROOT);
            if (!sku.isEmpty()) {
                if (!sku.matches("^[A-Z0-9_-]{3,100}$")) {
                    throw new IllegalArgumentException("Mã SPCT " + sku + " chỉ gồm chữ không dấu, số, - hoặc _ (3 đến 100 ký tự)!");
                }
                if (!skuDaDung.add(sku) || bienTheSanPhamRepository.existsByMaSkuIgnoreCase(sku)) {
                    throw new IllegalArgumentException("Mã SPCT " + sku + " đã được sử dụng!");
                }
            }
            ketQua.add(new DongBienThe(d.maMauSacId(), d.maKichThuocId(), sku.isEmpty() ? null : sku, d.giaBan()));
        }
        return ketQua;
    }
}
