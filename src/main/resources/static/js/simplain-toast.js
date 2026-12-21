/**
 * SIMPLAIN - THÔNG BÁO GIỮA MÀN HÌNH (dùng chung cho admin và khách hàng)
 *
 * - Mọi thông báo (thêm, sửa, xóa, xác nhận, đổi trạng thái...) hiện ở giữa màn hình khoảng 1 giây.
 * - Bấm ra ngoài hộp thông báo (hoặc bấm vào hộp, hoặc phím Esc) để tắt ngay.
 * - Thay thế alert() mặc định của trình duyệt.
 * - Thông báo flash từ server: phần tử có thuộc tính data-thong-bao-giua (+ data-loai-thong-bao)
 *   được đọc khi tải trang. Thông báo thành công thì ẩn băng thông báo cũ trên trang,
 *   thông báo lỗi vẫn giữ lại trên trang để người dùng đọc lại lý do.
 */
(function () {
    'use strict';
    if (window.__simplainThongBaoGiua) return; // tránh nạp 2 lần (header + trang)
    window.__simplainThongBaoGiua = true;

    var THOI_GIAN_MAC_DINH = 1000;

    var CAU_HINH = {
        success: { icon: 'fa-solid fa-check', nen: '#059669', nhan: 'Thành công' },
        error: { icon: 'fa-solid fa-xmark', nen: '#DC2626', nhan: 'Lỗi' },
        warning: { icon: 'fa-solid fa-exclamation', nen: '#D97706', nhan: 'Lưu ý' },
        info: { icon: 'fa-solid fa-info', nen: '#475569', nhan: 'Thông báo' }
    };

    function napStyle() {
        if (document.getElementById('simplain-thong-bao-giua-style')) return;
        var style = document.createElement('style');
        style.id = 'simplain-thong-bao-giua-style';
        style.textContent =
            '#simplainThongBaoGiua{position:fixed;inset:0;z-index:999998;display:none;align-items:center;justify-content:center;padding:16px;background:rgba(15,15,15,0.18);cursor:pointer;}' +
            '#simplainThongBaoGiua .tbg-hop{width:360px;max-width:100%;background:rgba(23,23,23,0.94);color:#fff;border-radius:10px;padding:28px 24px;' +
            'display:flex;flex-direction:column;align-items:center;gap:14px;text-align:center;box-shadow:0 12px 40px rgba(0,0,0,0.25);' +
            'opacity:0;transform:scale(0.96);transition:opacity 160ms ease-out,transform 160ms ease-out;}' +
            '#simplainThongBaoGiua.hien .tbg-hop{opacity:1;transform:none;}' +
            '#simplainThongBaoGiua .tbg-icon{width:52px;height:52px;border-radius:9999px;display:flex;align-items:center;justify-content:center;font-size:22px;color:#fff;}' +
            '#simplainThongBaoGiua .tbg-noi-dung{font-size:15px;line-height:22px;font-weight:500;overflow-wrap:anywhere;white-space:pre-line;}' +
            '#simplainThongBaoGiua .tbg-goi-y{font-size:11px;opacity:0.55;}' +
            '@media (prefers-reduced-motion: reduce){#simplainThongBaoGiua .tbg-hop{transition:none;transform:none;}}' +
            '@media print{#simplainThongBaoGiua{display:none!important;}}';
        (document.head || document.documentElement).appendChild(style);
    }

    var lop = null, hop = null, timerDong = null, timerAn = null;

    function taoLop() {
        if (lop && document.body.contains(lop)) return;
        napStyle();
        lop = document.createElement('div');
        lop.id = 'simplainThongBaoGiua';
        lop.setAttribute('aria-live', 'polite');
        lop.innerHTML =
            '<div class="tbg-hop" role="status">' +
            '<span class="tbg-icon"><i aria-hidden="true"></i></span>' +
            '<span class="tbg-noi-dung"></span>' +
            '<span class="tbg-goi-y">Bấm ra ngoài để đóng</span>' +
            '</div>';
        hop = lop.querySelector('.tbg-hop');
        // Bấm bất kỳ đâu (ngoài hoặc trong hộp) đều tắt ngay
        lop.addEventListener('click', function (e) { e.stopPropagation(); dong(); });
        document.body.appendChild(lop);
    }

    function dong() {
        if (!lop) return;
        clearTimeout(timerDong);
        clearTimeout(timerAn);
        lop.classList.remove('hien');
        timerAn = setTimeout(function () { lop.style.display = 'none'; }, 160);
    }

    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && lop && lop.style.display === 'flex') dong();
    });

    /**
     * Hiện thông báo giữa màn hình.
     * @param {string} message nội dung
     * @param {'success'|'error'|'warning'|'info'} type loại
     * @param {number} duration số mili-giây hiển thị (mặc định 1000)
     * @param {string|null} customTitle tiêu đề tùy chọn, in trước nội dung
     */
    function showToast(message, type, duration, customTitle) {
        if (message === undefined || message === null) return;
        var text = String(message).trim();
        if (!text) return;
        if (!document.body) {
            document.addEventListener('DOMContentLoaded', function () { showToast(message, type, duration, customTitle); });
            return;
        }
        taoLop();
        var cfg = CAU_HINH[type] || CAU_HINH.info;
        var icon = lop.querySelector('.tbg-icon');
        icon.style.background = cfg.nen;
        icon.querySelector('i').className = cfg.icon;
        lop.querySelector('.tbg-noi-dung').textContent = customTitle ? (customTitle + ': ' + text) : text;
        hop.setAttribute('role', type === 'error' ? 'alert' : 'status');

        clearTimeout(timerDong);
        clearTimeout(timerAn);
        lop.style.display = 'flex';
        void hop.offsetWidth; // áp trạng thái đầu trước khi chuyển động
        lop.classList.add('hien');

        var ms = (typeof duration === 'number' && duration > 0) ? duration : THOI_GIAN_MAC_DINH;
        timerDong = setTimeout(dong, ms);
    }

    function toastSuccess(msg, customTitle, duration) { showToast(msg, 'success', THOI_GIAN_MAC_DINH, customTitle); }
    function toastError(msg, customTitle, duration) { showToast(msg, 'error', THOI_GIAN_MAC_DINH, customTitle); }
    function toastWarning(msg, customTitle, duration) { showToast(msg, 'warning', THOI_GIAN_MAC_DINH, customTitle); }
    function toastInfo(msg, customTitle, duration) { showToast(msg, 'info', THOI_GIAN_MAC_DINH, customTitle); }

    window.showToast = function (message, type, duration, customTitle) {
        // Các trang cũ truyền 4000/5000ms: chuẩn hóa về 1 giây theo yêu cầu chung
        showToast(message, type, THOI_GIAN_MAC_DINH, customTitle);
    };
    window.toastSuccess = toastSuccess;
    window.toastError = toastError;
    window.toastWarning = toastWarning;
    window.toastInfo = toastInfo;
    window.hienThiToast = window.showToast;
    window.hienThiToastStorefront = window.showToast;
    window.hienThiToastChiTiet = window.showToast;
    window.dongThongBaoGiua = dong;

    // Giữ tên cũ: thông báo thêm giỏ hàng thành công
    window.thongBaoGiuaManHinh = function (message) {
        showToast(message || 'Đã thêm vào giỏ hàng', 'success');
    };

    // Thay alert() mặc định bằng thông báo giữa màn hình
    window.simplainOriginalAlert = window.alert;
    window.alert = function (message) {
        if (message === undefined || message === null) return;
        var text = String(message).trim();
        if (!text) return;
        var lower = text.toLowerCase();
        var type = 'warning';
        // Câu nhắc phải làm gì ("Vui lòng ... trước khi hoàn tất") là cảnh báo, dù có chữ "hoàn tất"
        if (/^(vui lòng|hãy|bạn cần|cần |chưa )/.test(lower)) {
            type = 'warning';
        } else if (/thành công|đã thêm|đã lưu|đã cập nhật|đã xóa|đã xác nhận|đã sao chép|hoàn tất/.test(lower)) {
            type = 'success';
        } else if (/lỗi|thất bại|không thể|rất tiếc|vượt quá|hết hàng|từ chối|không đủ/.test(lower)) {
            type = 'error';
        }
        showToast(text, type);
    };

    // Đọc thông báo flash từ server khi tải trang
    document.addEventListener('DOMContentLoaded', function () {
        var daGap = {};
        var dsThongBao = [];
        var coLoi = false;
        document.querySelectorAll('[data-thong-bao-giua]').forEach(function (el) {
            var msg = (el.getAttribute('data-thong-bao-giua') || '').trim();
            var loai = el.getAttribute('data-loai-thong-bao') || 'info';
            // Băng thông báo thành công cũ trên trang được thay bằng thông báo giữa màn hình
            if (loai === 'success' && !el.hasAttribute('hidden')) el.style.display = 'none';
            if (!msg || daGap[msg]) return;
            daGap[msg] = true;
            dsThongBao.push(msg);
            if (loai === 'error') coLoi = true;
        });
        // Tương thích cũ: data-toast-message
        document.querySelectorAll('[data-toast-message]').forEach(function (el) {
            var msg = (el.getAttribute('data-toast-message') || '').trim();
            if (!msg || daGap[msg]) return;
            daGap[msg] = true;
            dsThongBao.push(msg);
            if ((el.getAttribute('data-toast-type') || '') === 'error') coLoi = true;
        });
        if (dsThongBao.length) {
            showToast(dsThongBao.join('\n'), coLoi ? 'error' : 'success');
        }
    });
})();
