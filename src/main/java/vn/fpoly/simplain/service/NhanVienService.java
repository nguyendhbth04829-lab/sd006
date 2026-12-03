package vn.fpoly.simplain.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.fpoly.simplain.dto.CapNhatHoSoNhanVienRequest;
import vn.fpoly.simplain.dto.DangNhapNhanVienRequest;
import vn.fpoly.simplain.dto.XacThucNhanVienResponse;
import vn.fpoly.simplain.entity.NhanVien;
import vn.fpoly.simplain.entity.VaiTro;
import vn.fpoly.simplain.entity.VaiTroQuyenHan;
import vn.fpoly.simplain.enums.ChucNangHeThong;
import vn.fpoly.simplain.repository.NhanVienRepository;
import vn.fpoly.simplain.repository.VaiTroQuyenHanRepository;
import vn.fpoly.simplain.util.JwtUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service xử lý xác thực Nhân viên CMS, kiểm tra phân quyền (RBAC) và cập nhật hồ sơ cá nhân.
 */
@Service
public class NhanVienService {

    private final NhanVienRepository nhanVienRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final VaiTroQuyenHanRepository vaiTroQuyenHanRepository;

    @Autowired
    public NhanVienService(NhanVienRepository nhanVienRepository,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           @Autowired(required = false) VaiTroQuyenHanRepository vaiTroQuyenHanRepository) {
        this.nhanVienRepository = nhanVienRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.vaiTroQuyenHanRepository = vaiTroQuyenHanRepository;
    }

    /**
     * Nghiệp vụ đăng nhập vào hệ thống quản trị CMS dành cho Nhân viên.
     */
    public XacThucNhanVienResponse dangNhap(DangNhapNhanVienRequest request) {
        String input = request.getTenDangNhap().trim();

        Optional<NhanVien> nhanVienOpt = nhanVienRepository.findByTenDangNhap(input);
        if (nhanVienOpt.isEmpty()) {
            nhanVienOpt = nhanVienRepository.findByTenDangNhapIgnoreCase(input);
        }
        if (nhanVienOpt.isEmpty()) {
            nhanVienOpt = nhanVienRepository.findByMaNhanVienIgnoreCase(input);
        }
        if (nhanVienOpt.isEmpty()) {
            nhanVienOpt = nhanVienRepository.findByEmailIgnoreCase(input);
        }

        if (nhanVienOpt.isEmpty()) {
            throw new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác");
        }

        NhanVien nhanVien = nhanVienOpt.get();

        if (nhanVien.getTrangThai() != null && nhanVien.getTrangThai() == 0) {
            throw new IllegalStateException("Tài khoản nhân viên đang bị khóa hoặc ngừng hoạt động. Vui lòng liên hệ Quản trị viên!");
        }

        VaiTro vaiTro = nhanVien.getVaiTro();
        if (vaiTro == null) {
            throw new IllegalStateException("Tài khoản nhân viên chưa được gán vai trò hợp lệ trong hệ thống");
        }
        if (vaiTro.getTrangThai() != null && vaiTro.getTrangThai() == 0) {
            throw new IllegalStateException("Vai trò [" + vaiTro.getTenVaiTro() + "] của nhân viên đã bị vô hiệu hóa");
        }

        String matKhauHash = nhanVien.getMatKhauHash();
        if (!khopMatKhau(request.getMatKhau(), matKhauHash)) {
            throw new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác");
        }
        if (!laBCrypt(matKhauHash)) {
            nhanVien.setMatKhauHash(passwordEncoder.encode(request.getMatKhau()));
            nhanVienRepository.save(nhanVien);
        }

        String token = jwtUtil.generateToken(nhanVien);
        return taoResponseXacThuc(nhanVien, token, "Đăng nhập CMS thành công với quyền [" + vaiTro.getTenVaiTro() + "]!");
    }

    /**
     * Xác minh Token của nhân viên và lấy thông tin hồ sơ quyền hạn hiện tại từ CSDL.
     */
    public XacThucNhanVienResponse layThongTinNhanVienTuToken(String rawToken) {
        String token = chuanHoaToken(rawToken);
        if (!jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("JWT Token quản trị không hợp lệ hoặc đã hết hạn");
        }
        if (!"NHAN_VIEN".equals(jwtUtil.extractUserType(token))) {
            throw new IllegalArgumentException("Token không phải của nhân sự CMS");
        }

        String username = jwtUtil.extractSubject(token);
        NhanVien nhanVien = nhanVienRepository.findByTenDangNhap(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin nhân viên từ token"));

        return layThongTinNhanVienHoatDong(nhanVien, token, "Token nhân viên hợp lệ");
    }

    /**
     * Tải lại thông tin nhân viên và quyền hạn mới nhất từ CSDL theo ID.
     */
    @Transactional(readOnly = true)
    public XacThucNhanVienResponse layThongTinNhanVienHoatDongTheoId(Long id, String existingToken) {
        if (id == null) {
            throw new IllegalArgumentException("ID nhân viên không hợp lệ");
        }
        NhanVien nhanVien = nhanVienRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản nhân viên"));
        return layThongTinNhanVienHoatDong(nhanVien, existingToken, "Tài khoản nhân viên hợp lệ");
    }

    private XacThucNhanVienResponse layThongTinNhanVienHoatDong(NhanVien nhanVien, String token, String thongBao) {
        if (nhanVien.getTrangThai() != null && nhanVien.getTrangThai() == 0) {
            throw new IllegalStateException("Tài khoản nhân viên hiện đang bị khóa");
        }

        VaiTro vaiTro = nhanVien.getVaiTro();
        if (vaiTro == null) {
            throw new IllegalStateException("Tài khoản nhân viên chưa được gán vai trò hợp lệ");
        }
        if (vaiTro.getTrangThai() != null && vaiTro.getTrangThai() == 0) {
            throw new IllegalStateException("Vai trò [" + vaiTro.getTenVaiTro() + "] của nhân viên đã bị vô hiệu hóa");
        }

        return taoResponseXacThuc(nhanVien, token, thongBao);
    }

    private XacThucNhanVienResponse taoResponseXacThuc(NhanVien nhanVien, String token, String thongBao) {
        VaiTro vaiTro = nhanVien.getVaiTro();
        List<String> danhSachQuyen = layDanhSachQuyenTheoVaiTro(vaiTro);

        return XacThucNhanVienResponse.builder()
                .token(token)
                .loaiToken("Bearer")
                .id(nhanVien.getId())
                .maNhanVien(nhanVien.getMaNhanVien())
                .hoTen(nhanVien.getHoTen())
                .tenDangNhap(nhanVien.getTenDangNhap())
                .maVaiTro(vaiTro != null ? vaiTro.getMaVaiTro() : "NHAN_VIEN")
                .tenVaiTro(vaiTro != null ? vaiTro.getTenVaiTro() : "Nhân viên")
                .email(nhanVien.getEmail())
                .soDienThoai(nhanVien.getSoDienThoai())
                .trangThai(nhanVien.getTrangThai())
                .danhSachQuyen(danhSachQuyen)
                .thongBao(thongBao)
                .build();
    }

    /**
     * Đọc lại nhân viên của phiên đăng nhập từ DB để phát hiện khóa tài khoản / vô hiệu hóa vai trò / đổi quyền realtime.
     */
    @Transactional(readOnly = true)
    public XacThucNhanVienResponse taiLaiPhienNhanVien(XacThucNhanVienResponse phienCu) {
        if (phienCu == null || phienCu.getId() == null) return null;
        NhanVien nv = nhanVienRepository.findById(phienCu.getId()).orElse(null);
        if (nv == null || (nv.getTrangThai() != null && nv.getTrangThai() == 0)) return null;
        VaiTro vt = nv.getVaiTro();
        if (vt == null || (vt.getTrangThai() != null && vt.getTrangThai() == 0)) return null;
        return taoResponseXacThuc(nv, phienCu.getToken(), null);
    }

    /**
     * Lấy danh sách mã quyền hạn theo vai trò (Dynamic RBAC).
     */
    public List<String> layDanhSachQuyenTheoVaiTro(VaiTro vaiTro) {
        if (vaiTro == null) return new ArrayList<>();
        if ("ADMIN".equalsIgnoreCase(vaiTro.getMaVaiTro())) {
            return Arrays.stream(ChucNangHeThong.values()).map(ChucNangHeThong::getMaQuyen).collect(Collectors.toList());
        }
        List<String> list = new ArrayList<>();
        if (vaiTroQuyenHanRepository != null && vaiTro.getId() != null) {
            List<VaiTroQuyenHan> dbList = vaiTroQuyenHanRepository.findByMaVaiTroId(vaiTro.getId());
            if (dbList != null && !dbList.isEmpty()) {
                list = dbList.stream().map(VaiTroQuyenHan::getMaQuyen).collect(Collectors.toList());
            }
        }
        if (list.isEmpty()) {
            if ("BAN_HANG".equalsIgnoreCase(vaiTro.getMaVaiTro())) {
                return List.of("DASHBOARD", "BAN_HANG_POS", "DON_HANG", "SAN_PHAM", "KHUYEN_MAI");
            }
            if ("CSKH".equalsIgnoreCase(vaiTro.getMaVaiTro())) {
                return List.of("DASHBOARD", "DOI_TRA", "DON_HANG", "KHACH_HANG", "SAN_PHAM");
            }
            if ("NHAN_VIEN".equalsIgnoreCase(vaiTro.getMaVaiTro())) {
                return List.of("DASHBOARD", "BAN_HANG_POS", "DON_HANG", "DOI_TRA", "KHACH_HANG");
            }
        }
        return list;
    }

    /**
     * Chuẩn hóa chuỗi Token, loại bỏ tiền tố Bearer nếu có.
     */
    public String chuanHoaToken(String rawToken) {
        if (rawToken == null) {
            throw new IllegalArgumentException("Token không được để trống");
        }
        String token = rawToken.trim();
        if (token.startsWith("Bearer ") || token.startsWith("bearer ")) {
            token = token.substring(7).trim();
        }
        return token;
    }

    /**
     * Cập nhật thông tin hồ sơ cá nhân của nhân sự (Họ tên, SĐT, Email, Đổi mật khẩu).
     */
    @Transactional
    public XacThucNhanVienResponse capNhatHoSoCaNhan(Long nhanVienId, CapNhatHoSoNhanVienRequest request) {
        if (nhanVienId == null) {
            throw new IllegalArgumentException("Không xác định được danh tính nhân sự hiện tại");
        }
        NhanVien nhanVien = nhanVienRepository.findById(nhanVienId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin nhân sự với ID: " + nhanVienId));

        if (nhanVien.getTrangThai() != null && nhanVien.getTrangThai() == 0) {
            throw new IllegalStateException("Tài khoản nhân viên hiện đang bị khóa");
        }
        VaiTro vaiTroCheck = nhanVien.getVaiTro();
        if (vaiTroCheck == null || (vaiTroCheck.getTrangThai() != null && vaiTroCheck.getTrangThai() == 0)) {
            throw new IllegalStateException("Vai trò của nhân viên đã bị vô hiệu hóa");
        }

        if (request.getHoTen() == null || request.getHoTen().trim().isBlank()) {
            throw new IllegalArgumentException("Họ và tên không được để trống");
        }

        String email = (request.getEmail() != null && !request.getEmail().trim().isEmpty()) ? request.getEmail().trim() : null;
        if (email != null && nhanVienRepository.existsByEmailAndIdNot(email, nhanVienId)) {
            throw new IllegalArgumentException("Email '" + email + "' đã được sử dụng bởi nhân viên khác");
        }

        String sdt = (request.getSoDienThoai() != null && !request.getSoDienThoai().trim().isEmpty())
                ? request.getSoDienThoai().replaceAll("[\\s.-]", "").trim()
                : null;
        if (sdt != null && nhanVienRepository.existsBySoDienThoaiAndIdNot(sdt, nhanVienId)) {
            throw new IllegalArgumentException("Số điện thoại '" + sdt + "' đã được sử dụng bởi nhân viên khác");
        }

        if (request.getMatKhauMoi() != null && !request.getMatKhauMoi().trim().isEmpty()) {
            String passMoi = request.getMatKhauMoi().trim();
            if (passMoi.length() < 6) {
                throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự");
            }
            if (request.getXacNhanMatKhau() == null || !passMoi.equals(request.getXacNhanMatKhau().trim())) {
                throw new IllegalArgumentException("Mật khẩu mới và xác nhận mật khẩu không trùng khớp");
            }
            if (request.getMatKhauHienTai() == null || request.getMatKhauHienTai().isEmpty()
                    || !khopMatKhau(request.getMatKhauHienTai(), nhanVien.getMatKhauHash())) {
                throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác");
            }
            nhanVien.setMatKhauHash(passwordEncoder.encode(passMoi));
        }

        nhanVien.setHoTen(request.getHoTen().trim());
        nhanVien.setEmail(email);
        nhanVien.setSoDienThoai(sdt);
        nhanVien = nhanVienRepository.save(nhanVien);

        String newToken = jwtUtil.generateToken(nhanVien);
        return taoResponseXacThuc(nhanVien, newToken, "Cập nhật thông tin cá nhân thành công!");
    }

    private static boolean laBCrypt(String hash) {
        return hash != null && (hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$"));
    }

    private boolean khopMatKhau(String matKhauNhap, String matKhauHash) {
        if (matKhauNhap == null || matKhauHash == null) return false;
        if (laBCrypt(matKhauHash)) return passwordEncoder.matches(matKhauNhap, matKhauHash);
        return java.security.MessageDigest.isEqual(
                matKhauNhap.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                matKhauHash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
