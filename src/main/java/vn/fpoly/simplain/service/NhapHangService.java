package vn.fpoly.simplain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.entity.NhaCungCap;
import vn.fpoly.simplain.repository.NhaCungCapRepository;

import java.util.List;
import java.util.Optional;

/**
 * Dịch vụ Quản lý Nhà cung cấp hàng hóa (US8.01).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NhapHangService {

    private final NhaCungCapRepository nhaCungCapRepository;

    @Transactional(readOnly = true)
    public List<NhaCungCap> layTatCaNhaCungCap() {
        return nhaCungCapRepository.findAll(Sort.by("id").descending());
    }

    @Transactional(readOnly = true)
    public List<NhaCungCap> layDanhSachNhaCungCapDangHoatDong() {
        return nhaCungCapRepository.findByKichHoatTrue(Sort.by("tenNhaCungCap").ascending());
    }

    @Transactional(readOnly = true)
    public Optional<NhaCungCap> layNhaCungCapTheoId(Long id) {
        return nhaCungCapRepository.findById(id);
    }

    /**
     * Chuyển đổi trạng thái Hợp tác <-> Ngưng hợp tác với Nhà cung cấp.
     */
    @Transactional
    public NhaCungCap doiTrangThaiNhaCungCap(Long id) {
        NhaCungCap ncc = nhaCungCapRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Nhà cung cấp có ID: " + id));
        boolean trangThaiMoi = !Boolean.TRUE.equals(ncc.getKichHoat());
        ncc.setKichHoat(trangThaiMoi);
        log.info("Đã chuyển đổi trạng thái nhà cung cấp ID {} [{}] sang: {}", id, ncc.getTenNhaCungCap(), trangThaiMoi ? "ĐANG HỢP TÁC" : "NGƯNG HỢP TÁC");
        return nhaCungCapRepository.save(ncc);
    }

    /**
     * Tìm kiếm và lọc nhà cung cấp theo từ khóa và trạng thái hợp tác.
     */
    @Transactional(readOnly = true)
    public List<NhaCungCap> timKiemNhaCungCap(String tuKhoa, String trangThai) {
        List<NhaCungCap> list;
        if ("DANG_HOP_TAC".equalsIgnoreCase(trangThai)) {
            list = nhaCungCapRepository.findByKichHoat(true, Sort.by("id").descending());
        } else if ("NGUNG_HOP_TAC".equalsIgnoreCase(trangThai)) {
            list = nhaCungCapRepository.findByKichHoat(false, Sort.by("id").descending());
        } else {
            list = nhaCungCapRepository.findAll(Sort.by("id").descending());
        }

        if (tuKhoa == null || tuKhoa.trim().isBlank()) {
            return list;
        }

        String kw = tuKhoa.trim().toLowerCase();
        return list.stream().filter(ncc ->
                (ncc.getMaNhaCungCap() != null && ncc.getMaNhaCungCap().toLowerCase().contains(kw)) ||
                (ncc.getTenNhaCungCap() != null && ncc.getTenNhaCungCap().toLowerCase().contains(kw)) ||
                (ncc.getSoDienThoai() != null && ncc.getSoDienThoai().toLowerCase().contains(kw)) ||
                (ncc.getEmail() != null && ncc.getEmail().toLowerCase().contains(kw)) ||
                (ncc.getMaSoThue() != null && ncc.getMaSoThue().toLowerCase().contains(kw)) ||
                (ncc.getDiaChi() != null && ncc.getDiaChi().toLowerCase().contains(kw))
        ).toList();
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapTatCa() {
        return nhaCungCapRepository.count();
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapDangHopTac() {
        return nhaCungCapRepository.countByKichHoat(true);
    }

    @Transactional(readOnly = true)
    public long demNhaCungCapNgungHopTac() {
        return nhaCungCapRepository.countByKichHoat(false);
    }

    @Transactional
    public NhaCungCap luuNhaCungCap(NhaCungCap ncc) {
        if (ncc.getTenNhaCungCap() == null || ncc.getTenNhaCungCap().trim().isBlank()) {
            throw new IllegalArgumentException("Tên nhà cung cấp không được để trống!");
        }
        ncc.setTenNhaCungCap(ncc.getTenNhaCungCap().trim());

        if (ncc.getMaNhaCungCap() != null) {
            ncc.setMaNhaCungCap(ncc.getMaNhaCungCap().trim().toUpperCase());
        }
        if (ncc.getMaSoThue() != null) {
            ncc.setMaSoThue(ncc.getMaSoThue().trim());
        }

        if (ncc.getId() == null) {
            if (ncc.getMaNhaCungCap() == null || ncc.getMaNhaCungCap().isBlank()) {
                ncc.setMaNhaCungCap("NCC-" + (System.currentTimeMillis() % 1000000));
            }
            if (nhaCungCapRepository.existsByMaNhaCungCapIgnoreCase(ncc.getMaNhaCungCap())) {
                throw new IllegalArgumentException("Mã nhà cung cấp [" + ncc.getMaNhaCungCap() + "] đã tồn tại trên hệ thống!");
            }
            if (ncc.getKichHoat() == null) {
                ncc.setKichHoat(true);
            }
            ncc.setChinhHang(Boolean.TRUE.equals(ncc.getChinhHang()));
        } else {
            NhaCungCap hienTai = nhaCungCapRepository.findById(ncc.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhà cung cấp có ID: " + ncc.getId()));
            if (ncc.getMaNhaCungCap() == null || ncc.getMaNhaCungCap().isBlank()) {
                ncc.setMaNhaCungCap(hienTai.getMaNhaCungCap());
            } else if (nhaCungCapRepository.existsByMaNhaCungCapIgnoreCaseAndIdNot(ncc.getMaNhaCungCap(), ncc.getId())) {
                throw new IllegalArgumentException("Mã nhà cung cấp [" + ncc.getMaNhaCungCap() + "] đã được sử dụng bởi nhà cung cấp khác!");
            }
            if (ncc.getKichHoat() == null) {
                ncc.setKichHoat(Boolean.TRUE.equals(hienTai.getKichHoat()));
            }
            ncc.setChinhHang(Boolean.TRUE.equals(ncc.getChinhHang()));
        }
        return nhaCungCapRepository.save(ncc);
    }

    /**
     * Khởi tạo sẵn các Nhà cung cấp lớn chính hãng uy tín nếu chưa có dữ liệu.
     */
    @Transactional
    public void khoiTaoNhaCungCapChinhHangMacDinh() {
        if (nhaCungCapRepository.count() == 0) {
            List<NhaCungCap> dsMacDinh = List.of(
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-VINATEX")
                            .tenNhaCungCap("Tập đoàn Dệt May Việt Nam (Vinatex Official)")
                            .soDienThoai("02438257700")
                            .email("contact@vinatex.com.vn")
                            .diaChi("25 Bà Triệu, Hàng Bài, Hoàn Kiếm, Hà Nội")
                            .maSoThue("0100100008")
                            .ghiChu("Nhà cung cấp lớn chính hãng vải Cotton, sợi Pima và dệt may xuất khẩu cao cấp.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-VIETTIEN")
                            .tenNhaCungCap("Tổng Công ty Cổ phần May Việt Tiến")
                            .soDienThoai("02838640800")
                            .email("viettien@viettien.com.vn")
                            .diaChi("07 Lê Minh Xuân, Phường 7, Tân Bình, TP. Hồ Chí Minh")
                            .maSoThue("0300401524")
                            .ghiChu("Chuyên cung cấp sơ mi Oxford, quần âu công sở và áo khoác chính hãng.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-MAY10")
                            .tenNhaCungCap("Tổng Công ty May 10 - CTCP (Garment 10)")
                            .soDienThoai("02438276923")
                            .email("cty@may10.com.vn")
                            .diaChi("Sài Đồng, Long Biên, Hà Nội")
                            .maSoThue("0100101308")
                            .ghiChu("Cung ứng hàng thời trang nam nữ cao cấp, tem nhãn chuẩn GS1 quốc tế.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-YKK")
                            .tenNhaCungCap("YKK Fastening Vietnam (Khóa kéo chính hãng YKK)")
                            .soDienThoai("02513836952")
                            .email("sales@ykk.com.vn")
                            .diaChi("KCN Amata, Long Bình, Biên Hòa, Đồng Nai")
                            .maSoThue("3600262100")
                            .ghiChu("Tập đoàn khóa kéo số 1 thế giới YKK Nhật Bản, mã vạch Barcode dập nổi từng sản phẩm.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build(),
                    NhaCungCap.builder()
                            .maNhaCungCap("NCC-COTTONUSA")
                            .tenNhaCungCap("Cotton USA & Supima Hi-Tech Material Co.")
                            .soDienThoai("0908123456")
                            .email("supplier@cottonusa.vn")
                            .diaChi("KCN VSIP II, Bến Cát, Bình Dương")
                            .maSoThue("3702118899")
                            .ghiChu("Nhà phân phối sợi bông Cotton Mỹ 100%, vải cá sấu Pique cao cấp.")
                            .chinhHang(true)
                            .kichHoat(true)
                            .build()
            );
            nhaCungCapRepository.saveAll(dsMacDinh);
            log.info("Đã khởi tạo thành công 5 Nhà cung cấp lớn chính hãng có mã quét Barcode.");
        }
    }
}
