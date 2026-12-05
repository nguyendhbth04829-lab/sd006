package vn.fpoly.simplain.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.BienTheSanPham;
import vn.fpoly.simplain.entity.DanhMuc;
import vn.fpoly.simplain.entity.SanPham;
import vn.fpoly.simplain.repository.DanhMucRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;

import java.text.Normalizer;
import java.util.*;

/**
 * Gợi ý "Mặc cùng" ở trang chi tiết sản phẩm (kiểu Coolmate).
 *
 * <p>Quy tắc (CSDL không có bảng phối đồ riêng nên suy ra từ dữ liệu có sẵn):
 * <ol>
 *   <li>Chỉ áp dụng cho đồ mặc phần trên (áo, hoodie, sweater...) và phần dưới (quần, váy, chân váy);
 *       sản phẩm khác (giày, phụ kiện, đầm, đồ bộ...) không có gợi ý nên phần "Mặc cùng" bị ẩn.</li>
 *   <li>Áo gợi ý quần/váy, quần/váy gợi ý áo; cùng giới tính (theo nhóm danh mục Nam/Nữ) hoặc nhóm dùng chung.</li>
 *   <li>Chỉ lấy sản phẩm đang bán và còn hàng.</li>
 *   <li>Ưu tiên: nằm chung gói combo &gt; cùng bộ sưu tập &gt; sản phẩm nổi bật &gt; mới nhất. Tối đa 3 sản phẩm.</li>
 * </ol>
 */
@Service
public class GoiYMacCungService {

    private enum Loai { TREN, DUOI, KHAC }
    private enum GioiTinh { NAM, NU, CHUNG }

    private final SanPhamRepository sanPhamRepository;
    private final DanhMucRepository danhMucRepository;
    private final SanPhamService sanPhamService;
    private final JdbcTemplate jdbcTemplate;

    public GoiYMacCungService(SanPhamRepository sanPhamRepository, DanhMucRepository danhMucRepository,
                              SanPhamService sanPhamService, JdbcTemplate jdbcTemplate) {
        this.sanPhamRepository = sanPhamRepository;
        this.danhMucRepository = danhMucRepository;
        this.sanPhamService = sanPhamService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<SanPham> layGoiYMacCung(SanPham spHienTai, int gioiHan) {
        if (spHienTai == null || spHienTai.getId() == null || spHienTai.getMaDanhMucId() == null) return List.of();

        Map<Long, DanhMuc> mapDanhMuc = new HashMap<>();
        danhMucRepository.findAll().forEach(dm -> mapDanhMuc.put(dm.getId(), dm));

        Loai loaiHienTai = phanLoai(spHienTai, mapDanhMuc);
        if (loaiHienTai == Loai.KHAC) return List.of();
        Loai loaiCanTim = loaiHienTai == Loai.TREN ? Loai.DUOI : Loai.TREN;
        GioiTinh gtHienTai = gioiTinh(spHienTai.getMaDanhMucId(), mapDanhMuc);

        Set<Long> cungCombo = new HashSet<>();
        try {
            jdbcTemplate.query(
                    "SELECT DISTINCT b.ma_san_pham_id FROM san_pham_trong_combo a " +
                    "JOIN san_pham_trong_combo b ON a.ma_combo_id = b.ma_combo_id " +
                    "JOIN goi_combo g ON g.id = a.ma_combo_id " +
                    "WHERE a.ma_san_pham_id = ? AND b.ma_san_pham_id <> ? AND (g.kich_hoat = 1 OR g.kich_hoat IS NULL)",
                    rs -> { cungCombo.add(rs.getLong(1)); }, spHienTai.getId(), spHienTai.getId());
        } catch (Exception ignored) {
        }

        Set<Long> conHang = new HashSet<>();
        jdbcTemplate.query(
                "SELECT ma_san_pham_id FROM bien_the_san_pham WHERE kich_hoat = 1 GROUP BY ma_san_pham_id HAVING SUM(so_luong) > 0",
                rs -> { conHang.add(rs.getLong(1)); });

        List<SanPham> ungVien = new ArrayList<>();
        for (SanPham sp : sanPhamRepository.findAll()) {
            if (!Boolean.TRUE.equals(sp.getKichHoat()) || Objects.equals(sp.getId(), spHienTai.getId())) continue;
            if (sp.getMaDanhMucId() == null || !conHang.contains(sp.getId())) continue;
            if (phanLoai(sp, mapDanhMuc) != loaiCanTim) continue;
            GioiTinh gt = gioiTinh(sp.getMaDanhMucId(), mapDanhMuc);
            if (gtHienTai != GioiTinh.CHUNG && gt != GioiTinh.CHUNG && gt != gtHienTai) continue;
            ungVien.add(sp);
        }

        Long bst = spHienTai.getMaBoSuuTapId();
        ungVien.sort(Comparator
                .comparing((SanPham sp) -> !cungCombo.contains(sp.getId()))
                .thenComparing(sp -> !(bst != null && bst.equals(sp.getMaBoSuuTapId())))
                .thenComparing(sp -> !Boolean.TRUE.equals(sp.getNoiBat()))
                .thenComparing(SanPham::getId, Comparator.reverseOrder()));

        List<SanPham> ketQua = new ArrayList<>(ungVien.subList(0, Math.min(gioiHan, ungVien.size())));
        sanPhamService.lamGiauThongTinHienThi(ketQua);
        ketQua.removeIf(sp -> sp.getDanhSachBienThe() == null || sp.getDanhSachBienThe().isEmpty());
        return ketQua;
    }

    /** Dữ liệu biến thể gọn cho JS chọn nhanh màu/size ở thẻ "Mặc cùng". */
    public Map<Long, List<Map<String, Object>>> duLieuBienThe(List<SanPham> dsSanPham) {
        Map<Long, List<Map<String, Object>>> kq = new LinkedHashMap<>();
        for (SanPham sp : dsSanPham) {
            List<Map<String, Object>> ds = new ArrayList<>();
            for (BienTheSanPham bt : sp.getDanhSachBienThe()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", bt.getId());
                m.put("mauId", bt.getMaMauSacId());
                m.put("tenMau", bt.getTenMauSac());
                m.put("maMau", bt.getMaMauHex());
                m.put("sizeId", bt.getMaKichThuocId());
                m.put("size", bt.getTenKichThuoc() != null && !bt.getTenKichThuoc().isBlank() ? bt.getTenKichThuoc() : bt.getMaKichThuoc());
                m.put("ton", bt.getSoLuong() != null ? bt.getSoLuong() : 0);
                m.put("gia", bt.getGiaBan());
                m.put("anh", bt.getAnhDaiDienUrl());
                ds.add(m);
            }
            kq.put(sp.getId(), ds);
        }
        return kq;
    }

    private static String chuanHoa(String ten) {
        if (ten == null) return " ";
        String s = Normalizer.normalize(ten, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D');
        return " " + s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim() + " ";
    }

    /** Loại đồ theo tên danh mục của sản phẩm (nếu tên chung chung thì xét lên danh mục cha). */
    private Loai phanLoai(SanPham sp, Map<Long, DanhMuc> map) {
        Long id = sp.getMaDanhMucId();
        for (int i = 0; id != null && i < 10; i++) {
            DanhMuc dm = map.get(id);
            if (dm == null) break;
            Loai l = phanLoaiTheoTen(dm.getTenDanhMuc());
            if (l != null) return l;
            id = dm.getMaDanhMucCha();
        }
        // Danh mục chung chung (vd. "Thời trang nữ"): xét theo tên sản phẩm
        Loai l = phanLoaiTheoTen(sp.getTenSanPham());
        return l != null ? l : Loai.KHAC;
    }

    private static Loai phanLoaiTheoTen(String ten) {
        String s = chuanHoa(ten);
        if (s.contains(" dam ") || s.contains(" do bo ") || s.contains(" the thao ")) return Loai.KHAC;
        if (s.startsWith(" quan ") || s.startsWith(" chan vay ") || s.startsWith(" vay ")) return Loai.DUOI;
        if (s.startsWith(" ao ") || s.contains(" hoodie ") || s.contains(" sweater ")) return Loai.TREN;
        if (s.contains(" quan ") || s.contains(" vay ")) return Loai.DUOI;
        return null;
    }

    private GioiTinh gioiTinh(Long maDanhMucId, Map<Long, DanhMuc> map) {
        Long id = maDanhMucId;
        for (int i = 0; id != null && i < 10; i++) {
            DanhMuc dm = map.get(id);
            if (dm == null) break;
            String s = chuanHoa(dm.getTenDanhMuc());
            if (s.contains(" nam ")) return GioiTinh.NAM;
            if (s.contains(" nu ")) return GioiTinh.NU;
            id = dm.getMaDanhMucCha();
        }
        return GioiTinh.CHUNG;
    }
}
