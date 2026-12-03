package vn.fpoly.simplain.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.fpoly.simplain.dto.DangKyRequest;
import vn.fpoly.simplain.dto.DangNhapRequest;
import vn.fpoly.simplain.dto.ThongTinKhachHangResponse;
import vn.fpoly.simplain.dto.XacThucResponse;
import vn.fpoly.simplain.entity.KhachHang;
import vn.fpoly.simplain.repository.KhachHangRepository;
import vn.fpoly.simplain.util.JwtUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Service xử lý các nghiệp vụ xác thực khách hàng (Đăng ký, Đăng nhập, Mã hóa mật khẩu, Cấp phát JWT).
 */
@Service
public class KhachHangService {

    private final KhachHangRepository khachHangRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Autowired
    public KhachHangService(KhachHangRepository khachHangRepository,
                            PasswordEncoder passwordEncoder,
                            JwtUtil jwtUtil) {
        this.khachHangRepository = khachHangRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    /**
     * Nghiệp vụ đăng ký tài khoản khách hàng mới.
     *
     * @param request dữ liệu đăng ký
     * @param anhFile file ảnh đại diện tải lên từ máy tính (nếu có)
     * @return kết quả xác thực kèm JWT Token
     */
    @Transactional
    public XacThucResponse dangKy(DangKyRequest request, MultipartFile anhFile) {
        // 1. Kiểm tra xác nhận mật khẩu
        if (request.getXacNhanMatKhau() == null || request.getXacNhanMatKhau().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập lại mật khẩu");
        }
        if (request.getMatKhau() == null || !request.getMatKhau().equals(request.getXacNhanMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không trùng khớp");
        }

        // 2. Kiểm tra trùng lặp email
        String email = request.getEmail().trim().toLowerCase();
        if (khachHangRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email '" + email + "' đã tồn tại trong hệ thống");
        }

        // 3. Kiểm tra định dạng và trùng lặp số điện thoại
        String sdtRaw = request.getSoDienThoai().trim();
        String sdt = sdtRaw.replaceAll("[^0-9]", "");
        if (sdt.startsWith("84") && sdt.length() >= 10) {
            sdt = "0" + sdt.substring(2);
        }
        if (sdt.isBlank()) {
            sdt = sdtRaw;
        }
        if (!sdt.matches("^0[35789][0-9]{8}$")) {
            throw new IllegalArgumentException("Số điện thoại không đúng định dạng di động Việt Nam (phải gồm 10 chữ số, ví dụ: 0912345678, 0388888888)!");
        }
        Optional<KhachHang> khTrung = khachHangRepository.findBySoDienThoai(sdt);
        if (khTrung.isPresent()) {
            throw new IllegalArgumentException("Số điện thoại '" + sdt + "' đã tồn tại trong hệ thống (thuộc về khách hàng '" + khTrung.get().getHoTen() + "')!");
        }

        // 4. Sinh mã khách hàng tự động
        String maKhachHang = sinhMaKhachHang();

        // 5. Mã hóa mật khẩu bằng BCrypt
        String matKhauHash = passwordEncoder.encode(request.getMatKhau());

        // 6. Xử lý lưu ảnh đại diện nếu có
        String anhDaiDienUrl = luuAnhDaiDien(anhFile);

        // 7. Tạo đối tượng Entity và lưu vào database
        KhachHang khachHang = KhachHang.builder()
                .maKhachHang(maKhachHang)
                .hoTen(request.getHoTen().trim())
                .email(email)
                .soDienThoai(sdt)
                .matKhauHash(matKhauHash)
                .anhDaiDien(anhDaiDienUrl)
                .gioiTinh(request.getGioiTinh())
                .ngaySinh(request.getNgaySinh())
                .trangThai(1)
                .ngayTao(LocalDateTime.now())
                .build();

        KhachHang daLuu = khachHangRepository.save(khachHang);

        // 8. Cấp phát JWT Token
        String token = jwtUtil.generateToken(daLuu);

        return XacThucResponse.builder()
                .token(token)
                .loaiToken("Bearer")
                .id(daLuu.getId())
                .maKhachHang(daLuu.getMaKhachHang())
                .hoTen(daLuu.getHoTen())
                .email(daLuu.getEmail())
                .soDienThoai(daLuu.getSoDienThoai())
                .anhDaiDien(daLuu.getAnhDaiDien())
                .thongBao("Đăng ký tài khoản thành công!")
                .build();
    }

    /**
     * Nghiệp vụ đăng nhập tài khoản bằng email hoặc số điện thoại.
     *
     * @param request dữ liệu đăng nhập
     * @return kết quả xác thực kèm JWT Token
     */
    public XacThucResponse dangNhap(DangNhapRequest request) {
        String taiKhoan = request.getTaiKhoan().trim();

        // 1. Tìm kiếm theo email hoặc số điện thoại
        Optional<KhachHang> khachHangOpt = khachHangRepository.findByEmailOrSoDienThoai(taiKhoan, taiKhoan);
        if (khachHangOpt.isEmpty()) {
            throw new IllegalArgumentException("Tài khoản hoặc mật khẩu không chính xác");
        }

        KhachHang khachHang = khachHangOpt.get();

        // 2. Kiểm tra trạng thái hoạt động
        if (khachHang.getTrangThai() != null && khachHang.getTrangThai() == 0) {
            throw new IllegalStateException("Tài khoản đã bị tạm khóa, vui lòng liên hệ quản trị viên");
        }

        // 3. So khớp mật khẩu với mã băm BCrypt
        if (!passwordEncoder.matches(request.getMatKhau(), khachHang.getMatKhauHash())) {
            throw new IllegalArgumentException("Tài khoản hoặc mật khẩu không chính xác");
        }

        // 4. Cấp phát JWT Token mới
        String token = jwtUtil.generateToken(khachHang);

        return XacThucResponse.builder()
                .token(token)
                .loaiToken("Bearer")
                .id(khachHang.getId())
                .maKhachHang(khachHang.getMaKhachHang())
                .hoTen(khachHang.getHoTen())
                .email(khachHang.getEmail())
                .soDienThoai(khachHang.getSoDienThoai())
                .anhDaiDien(khachHang.getAnhDaiDien())
                .thongBao("Đăng nhập thành công!")
                .build();
    }

    /**
     * Xác minh JWT Token và lấy thông tin chi tiết hồ sơ khách hàng.
     *
     * @param rawToken chuỗi token hoặc Bearer token
     * @return hồ sơ khách hàng
     */
    public ThongTinKhachHangResponse layThongTinTuToken(String rawToken) {
        String token = chuanHoaToken(rawToken);
        if (!jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("JWT Token không hợp lệ hoặc đã hết hạn");
        }
        if ("NHAN_VIEN".equals(jwtUtil.extractUserType(token))) {
            throw new IllegalArgumentException("Token không phải của khách hàng");
        }

        Long khachHangId = jwtUtil.extractCustomerId(token);
        String subject = jwtUtil.extractSubject(token);

        KhachHang khachHang = null;
        if (khachHangId != null) {
            khachHang = khachHangRepository.findById(khachHangId).orElse(null);
        }
        if (khachHang == null && subject != null) {
            khachHang = khachHangRepository.findByEmailOrSoDienThoai(subject, subject).orElse(null);
        }

        if (khachHang == null) {
            throw new IllegalArgumentException("Không tìm thấy khách hàng tương ứng với token");
        }

        return ThongTinKhachHangResponse.builder()
                .id(khachHang.getId())
                .maKhachHang(khachHang.getMaKhachHang())
                .hoTen(khachHang.getHoTen())
                .soDienThoai(khachHang.getSoDienThoai())
                .email(khachHang.getEmail())
                .anhDaiDien(khachHang.getAnhDaiDien())
                .gioiTinh(khachHang.getGioiTinh())
                .ngaySinh(khachHang.getNgaySinh())
                .trangThai(khachHang.getTrangThai())
                .ngayTao(khachHang.getNgayTao())
                .build();
    }

    /**
     * Lấy thực thể Khách hàng theo ID.
     */
    public KhachHang layTheoId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID khách hàng không được để trống!");
        }
        return khachHangRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin khách hàng với ID: " + id));
    }

    /**
     * Chuẩn hóa token, loại bỏ tiền tố Bearer nếu có.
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

    private String sinhMaKhachHang() {
        String ma;
        do {
            long duoi = Math.abs(System.currentTimeMillis() % 1000000);
            ma = "KH" + duoi;
        } while (khachHangRepository.existsByMaKhachHang(ma));
        return ma;
    }

    private String luuAnhDaiDien(MultipartFile anhFile) {
        if (anhFile == null || anhFile.isEmpty()) {
            return null;
        }
        try {
            // Chỉ nhận ảnh raster, tên file do server sinh (chặn .html/.svg và "../")
            String duoi = vn.fpoly.simplain.util.TepTaiLenAnToan.layDuoiAnhHopLe(anhFile.getOriginalFilename(), anhFile.getContentType());
            String tenTep = vn.fpoly.simplain.util.TepTaiLenAnToan.taoTenTep("avatar", duoi);
            Path thuMuc = Paths.get("uploads/");
            if (!Files.exists(thuMuc)) {
                Files.createDirectories(thuMuc);
            }
            Files.copy(anhFile.getInputStream(), thuMuc.resolve(tenTep), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + tenTep;
        } catch (IOException e) {
            return null;
        }
    }
}
