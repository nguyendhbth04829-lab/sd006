/*
 * Kênh đồng bộ giữa màn hình nhân viên bán tại quầy và màn hình khách (màn thứ 2, cùng máy, cùng trình duyệt).
 * Dùng BroadcastChannel; trình duyệt không có thì dùng sự kiện "storage" của localStorage.
 * Trạng thái cuối cùng luôn được lưu vào localStorage để màn khách mở sau vẫn hiện đúng ngay.
 *
 * Tin nhắn:
 *   nhân viên -> khách: { loai: 'trang-thai', ... } | { loai: 'da-thanh-toan', ... }
 *   khách -> nhân viên: { loai: 'xin-chao' } | { loai: 'con-song' } | { loai: 'tam-biet' }
 */
window.ManHinhKhach = (function () {
    'use strict';

    const TEN_KENH = 'simplain-pos-man-khach';
    const KHOA_TRANG_THAI = 'simplain-pos-man-khach';
    const KHOA_TIN = 'simplain-pos-man-khach-tin';
    const kenh = ('BroadcastChannel' in window) ? new BroadcastChannel(TEN_KENH) : null;

    function gui(tin) {
        tin.t = Date.now();
        if (kenh) kenh.postMessage(tin);
        try {
            const laTrangThai = tin.loai === 'trang-thai' || tin.loai === 'da-thanh-toan';
            localStorage.setItem(laTrangThai ? KHOA_TRANG_THAI : KHOA_TIN, JSON.stringify(tin));
        } catch (e) { /* bộ nhớ đầy hoặc bị chặn: bỏ qua */ }
    }

    function nghe(xuLy) {
        if (kenh) {
            kenh.addEventListener('message', e => xuLy(e.data || {}));
            return;
        }
        window.addEventListener('storage', e => {
            if ((e.key === KHOA_TRANG_THAI || e.key === KHOA_TIN) && e.newValue) {
                try { xuLy(JSON.parse(e.newValue)); } catch (err) { /* bỏ qua */ }
            }
        });
    }

    function trangThaiCuoi() {
        try { return JSON.parse(localStorage.getItem(KHOA_TRANG_THAI)); } catch (e) { return null; }
    }

    return { gui, nghe, trangThaiCuoi };
})();
