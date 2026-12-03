/**
 * SIMPLAIN MENSWEAR - GLOBAL DIRECT ON-SCREEN TOAST NOTIFICATION SYSTEM
 * Thay thế hoàn toàn alert() mặc định của trình duyệt bằng thông báo trực tiếp trên màn hình.
 * Hỗ trợ các kiểu: success, error, warning, info kèm animation mượt mà, tự động biến mất và thanh tiến trình.
 */

(function () {
    'use strict';

    // 1. Nhúng Style Animation vào document nếu chưa có
    function injectToastStyles() {
        if (document.getElementById('simplain-toast-styles')) return;
        const style = document.createElement('style');
        style.id = 'simplain-toast-styles';
        style.textContent = `
            #simplainToastContainer {
                position: fixed;
                top: 1rem;
                right: 1rem;
                z-index: 999999;
                display: flex;
                flex-direction: column;
                align-items: flex-end;
                gap: 0.5rem;
                max-width: 21rem;
                width: calc(100% - 2rem);
                pointer-events: none;
            }
            @media (max-width: 640px) {
                #simplainToastContainer { top: 0.75rem; right: 0.75rem; left: 0.75rem; width: auto; max-width: none; }
            }
            /* Thông báo gọn theo Editorial Utility: sắc nét, không blur trang trí */
            .simplain-toast-item {
                pointer-events: auto;
                position: relative;
                display: flex;
                align-items: flex-start;
                gap: 0.5rem;
                padding: 0.625rem 0.625rem 0.6875rem 0.875rem;
                border-radius: 0;
                border: 1px solid transparent;
                font-size: 13px;
                line-height: 1.45;
                font-weight: 500;
                box-shadow: 0 2px 10px rgba(22, 22, 21, 0.08);
                overflow: hidden;
                max-width: 100%;
                opacity: 0;
                transform: translateY(-0.5rem);
                transition: opacity 0.2s ease-out, transform 0.2s ease-out;
            }
            .simplain-toast-item.show { opacity: 1; transform: translateY(0); }
            .simplain-toast-item.hide { opacity: 0; transform: translateX(1rem); }
            .simplain-toast-msg { flex: 1 1 auto; min-width: 0; overflow-wrap: anywhere; }
            .simplain-toast-close {
                flex-shrink: 0; width: 20px; height: 20px; margin-top: 1px;
                display: inline-flex; align-items: center; justify-content: center;
                border: 0; background: transparent; border-radius: 0; cursor: pointer;
                color: inherit; opacity: 0.65; font-size: 12px;
            }
            .simplain-toast-close:hover { opacity: 1; background: rgba(22, 22, 21, 0.06); }
            .simplain-toast-progress {
                position: absolute; bottom: 0; left: 0; height: 2px; width: 100%;
                opacity: 0.55; transform-origin: left; transition: width linear;
            }
            .simplain-toast-success { background: #F4FAF6; border-color: #B6DEC4; color: #166534; }
            .simplain-toast-success .simplain-toast-progress { background: #2F4A3A; }
            .simplain-toast-error   { background: #FEF2F2; border-color: #FECACA; color: #991B1B; }
            .simplain-toast-error .simplain-toast-progress { background: #B91C1C; }
            .simplain-toast-warning { background: #FFFBEB; border-color: #FDE68A; color: #92400E; }
            .simplain-toast-warning .simplain-toast-progress { background: #B45309; }
            .simplain-toast-info    { background: #FFFFFF; border-color: #E2E2DE; color: #3D3D39; }
            .simplain-toast-info .simplain-toast-progress { background: #8A8A84; }
        `;
        document.head.appendChild(style);
    }

    // 2. Lấy hoặc tạo Toast Container
    function getToastContainer() {
        let container = document.getElementById('simplainToastContainer');
        if (!container) {
            container = document.createElement('div');
            container.id = 'simplainToastContainer';
            document.body.appendChild(container);
        }
        return container;
    }

    // Cấu hình nhãn & biểu tượng theo từng loại thông báo
    const TOAST_CONFIG = {
        success: {
            title: 'Thành công',
            icon: 'fa-solid fa-circle-check',
            className: 'simplain-toast-success'
        },
        error: {
            title: 'Thông báo lỗi',
            icon: 'fa-solid fa-circle-exclamation',
            className: 'simplain-toast-error'
        },
        warning: {
            title: 'Lưu ý',
            icon: 'fa-solid fa-triangle-exclamation',
            className: 'simplain-toast-warning'
        },
        info: {
            title: 'Thông báo',
            icon: 'fa-solid fa-circle-info',
            className: 'simplain-toast-info'
        }
    };

    /**
     * Hiển thị Toast thông báo trực tiếp lên màn hình
     * @param {string} message - Nội dung thông báo
     * @param {'success'|'error'|'warning'|'info'} type - Loại thông báo
     * @param {number} duration - Thời gian hiển thị tính bằng mili-giây (mặc định 4000ms)
     * @param {string|null} customTitle - Tiêu đề tùy chỉnh
     */
    function showToast(message, type = 'info', duration = 4000, customTitle = null) {
        if (!message) return;

        injectToastStyles();
        const container = getToastContainer();

        const safeType = TOAST_CONFIG[type] ? type : 'info';
        const cfg = TOAST_CONFIG[safeType];
        const title = customTitle || cfg.title;

        const toast = document.createElement('div');
        toast.className = `simplain-toast-item ${cfg.className}`;
        toast.setAttribute('role', safeType === 'error' ? 'alert' : 'status');

        // Thoát ký tự HTML: thông báo có thể chứa dữ liệu người dùng nhập (tên SP, ghi chú...)
        const escapeHtml = (v) => String(v == null ? '' : v)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
        // Gọn: không icon, không dòng tiêu đề (tiêu đề tùy chỉnh nếu có thì in đậm trước nội dung)
        toast.innerHTML = `
            <div class="simplain-toast-msg">${customTitle ? '<strong>' + escapeHtml(customTitle) + ':</strong> ' : ''}${escapeHtml(message)}</div>
            <button type="button" aria-label="Đóng thông báo" class="simplain-toast-close">
                <i class="fa-solid fa-xmark"></i>
            </button>
            <div class="simplain-toast-progress"></div>
        `;
        toast.setAttribute('aria-label', title);

        const closeBtn = toast.querySelector('button');
        const progressBar = toast.querySelector('.simplain-toast-progress');

        let isDismissed = false;
        let timer = null;
        let startTime = Date.now();
        let remaining = duration;

        function dismiss() {
            if (isDismissed) return;
            isDismissed = true;
            if (timer) clearTimeout(timer);
            toast.classList.remove('show');
            toast.classList.add('hide');
            setTimeout(() => {
                toast.remove();
            }, 360);
        }

        closeBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            dismiss();
        });

        // Tự động đóng sau duration
        function startTimer() {
            if (duration <= 0) return;
            startTime = Date.now();
            if (progressBar) {
                progressBar.style.transition = `width ${remaining}ms linear`;
                progressBar.style.width = '0%';
            }
            timer = setTimeout(dismiss, remaining);
        }

        function pauseTimer() {
            if (duration <= 0 || isDismissed) return;
            clearTimeout(timer);
            remaining -= (Date.now() - startTime);
            if (remaining < 500) remaining = 500;
            if (progressBar) {
                const currentWidth = (remaining / duration) * 100;
                progressBar.style.transition = 'none';
                progressBar.style.width = `${currentWidth}%`;
            }
        }

        // Tạm dừng khi di chuột vào thông báo để người dùng kịp đọc
        toast.addEventListener('mouseenter', pauseTimer);
        toast.addEventListener('mouseleave', startTimer);

        container.appendChild(toast);

        // Kích hoạt animation xuất hiện
        requestAnimationFrame(() => {
            requestAnimationFrame(() => {
                toast.classList.add('show');
                startTimer();
            });
        });
    }

    // Các hàm helper tiện dụng
    function toastSuccess(msg, customTitle, duration) {
        showToast(msg, 'success', duration || 3500, customTitle);
    }
    function toastError(msg, customTitle, duration) {
        showToast(msg, 'error', duration || 5000, customTitle);
    }
    function toastWarning(msg, customTitle, duration) {
        showToast(msg, 'warning', duration || 4500, customTitle);
    }
    function toastInfo(msg, customTitle, duration) {
        showToast(msg, 'info', duration || 4000, customTitle);
    }

    // Gắn vào window toàn cục
    window.showToast = showToast;
    window.toastSuccess = toastSuccess;
    window.toastError = toastError;
    window.toastWarning = toastWarning;
    window.toastInfo = toastInfo;

    // Tương thích ngược với các tên hàm cũ trong template
    window.hienThiToast = showToast;
    window.hienThiToastStorefront = showToast;
    window.hienThiToastChiTiet = showToast;

    // =========================================================================
    // 3. THAY THẾ TOÀN DIỆN alert() MẶC ĐỊNH BẰNG THÔNG BÁO TRỰC TIẾP LÊN MÀN HÌNH
    // =========================================================================
    const originalAlert = window.alert;
    window.simplainOriginalAlert = originalAlert;

    window.alert = function (message) {
        if (message === undefined || message === null) return;
        const text = String(message).trim();
        if (!text) return;

        const lower = text.toLowerCase();
        let type = 'warning';
        let customTitle = 'Lưu ý';

        if (
            lower.includes('thành công') ||
            lower.includes('đã thêm') ||
            lower.includes('đã lưu') ||
            lower.includes('đã sao chép') ||
            lower.includes('hoàn tất')
        ) {
            type = 'success';
            customTitle = 'Thành công';
        } else if (
            lower.includes('lỗi') ||
            lower.includes('thất bại') ||
            lower.includes('không thể') ||
            lower.includes('rất tiếc') ||
            lower.includes('vượt quá') ||
            lower.includes('hết hàng') ||
            lower.includes('từ chối')
        ) {
            type = 'error';
            customTitle = 'Lỗi thao tác';
        } else if (
            lower.includes('vui lòng') ||
            lower.includes('chú ý') ||
            lower.includes('chỉ cho phép') ||
            lower.includes('hãy chọn')
        ) {
            type = 'warning';
            customTitle = 'Nhắc nhở';
        }

        showToast(text, type, 4500, customTitle);
    };

    // Thông báo giữa màn hình (dùng khi thêm vào giỏ hàng thành công).
    // Không chặn thao tác (pointer-events: none), tự ẩn sau 1.6s, tôn trọng prefers-reduced-motion.
    let thongBaoGiuaTimer = null;
    function thongBaoGiuaManHinh(message) {
        const giamChuyenDong = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        let lop = document.getElementById('simplainThongBaoGiua');
        if (!lop) {
            lop = document.createElement('div');
            lop.id = 'simplainThongBaoGiua';
            lop.setAttribute('role', 'status');
            lop.setAttribute('aria-live', 'polite');
            lop.style.cssText = 'position:fixed;inset:0;z-index:999998;display:flex;align-items:center;justify-content:center;pointer-events:none;padding:16px;';
            lop.innerHTML =
                '<div data-hop style="width:360px;max-width:100%;background:rgba(23,23,23,0.9);color:#fff;border-radius:8px;padding:32px;' +
                'display:flex;flex-direction:column;align-items:center;gap:16px;text-align:center;opacity:0;transform:scale(0.96);">' +
                '<span style="width:56px;height:56px;border-radius:9999px;background:#059669;display:flex;align-items:center;justify-content:center;">' +
                '<i class="fa-solid fa-check" style="font-size:24px;line-height:32px;color:#fff;" aria-hidden="true"></i></span>' +
                '<span data-noi-dung style="font-size:16px;line-height:24px;font-weight:500;"></span></div>';
            document.body.appendChild(lop);
        }
        const hop = lop.querySelector('[data-hop]');
        lop.querySelector('[data-noi-dung]').textContent = message || 'Đã thêm vào giỏ hàng';
        hop.style.transition = giamChuyenDong ? 'none' : 'opacity 180ms ease-out, transform 180ms ease-out';
        lop.style.display = 'flex';
        hop.style.opacity = '0';
        hop.style.transform = giamChuyenDong ? 'none' : 'scale(0.96)';
        void hop.offsetWidth; // ép trình duyệt áp trạng thái đầu trước khi chuyển
        hop.style.opacity = '1';
        hop.style.transform = 'none';

        if (thongBaoGiuaTimer) clearTimeout(thongBaoGiuaTimer);
        thongBaoGiuaTimer = setTimeout(function () {
            hop.style.opacity = '0';
            hop.style.transform = giamChuyenDong ? 'none' : 'scale(0.96)';
            thongBaoGiuaTimer = setTimeout(function () { lop.style.display = 'none'; }, giamChuyenDong ? 0 : 200);
        }, 1600);
    }
    window.thongBaoGiuaManHinh = thongBaoGiuaManHinh;

    // Tự động kiểm tra thông báo flash từ server (nếu có thẻ alert trên màn hình)
    document.addEventListener('DOMContentLoaded', function () {
        injectToastStyles();
        // Quét thông báo flash server nếu có dữ liệu data-toast
        document.querySelectorAll('[data-toast-message]').forEach(el => {
            const msg = el.getAttribute('data-toast-message');
            const type = el.getAttribute('data-toast-type') || 'info';
            if (msg) showToast(msg, type);
        });
    });

})();
