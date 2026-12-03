/*
 * Đóng cửa sổ (modal / popup) khi bấm chuột ra vùng tối bên ngoài.
 * Dùng chung cho trang admin (nạp trong fragments/menu-quan-tri) và trang khách (fragments/header-khach).
 *
 * - Chỉ đóng khi cả lúc nhấn và lúc thả chuột đều ở vùng tối (kéo chọn chữ trong hộp rồi thả ra ngoài sẽ không đóng).
 * - Đóng bằng chính nút Đóng / X / Hủy của cửa sổ để trang chạy đúng logic đóng sẵn có; không có nút thì ẩn đi.
 * - Cửa sổ đang có dữ liệu nhập dở sẽ KHÔNG đóng (tránh mất dữ liệu), chỉ rung nhẹ và nhắc bấm Hủy/Đóng.
 * - Bỏ qua cửa sổ đã tự xử lý bấm ngoài (có onclick trên lớp nền) hoặc có thuộc tính data-khong-dong-ngoai.
 */
(function () {
    if (window.__dongModalNgoai) return;
    window.__dongModalNgoai = true;

    var LOP_NEN = /^bg-(black|slate-900|neutral-900|gray-900|zinc-900|stone-900)\/\d+$/;
    var daSua = new Set();
    var diemNhan = null;

    function laLopNenModal(el) {
        if (!el || el.nodeType !== 1 || !el.classList) return false;
        if (!el.classList.contains('fixed') || !el.classList.contains('inset-0')) return false;
        if (el.children.length === 0 || el.hasAttribute('onclick') || el.hasAttribute('data-khong-dong-ngoai')) return false;
        var coNen = false;
        el.classList.forEach(function (c) { if (LOP_NEN.test(c)) coNen = true; });
        if (!coNen) return false;
        var cs = getComputedStyle(el);
        return cs.display !== 'none' && cs.visibility !== 'hidden' && el.offsetWidth > 0;
    }

    function trongSuot(el) {
        var bg = getComputedStyle(el).backgroundColor;
        return bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)';
    }

    // Trả về lớp nền nếu điểm bấm nằm ngoài hộp nội dung (trên nền, hoặc trên lớp bọc trong suốt bao quanh hộp)
    function timNenBiBamNgoai(target) {
        var el = target;
        while (el && el.nodeType === 1) {
            if (laLopNenModal(el)) return el;
            if (!trongSuot(el) || el.matches('button, a, input, select, textarea, label, img, video, iframe, [role="dialog"]')) return null;
            el = el.parentElement;
        }
        return null;
    }

    function hien(el) {
        return !!el && el.offsetParent !== null && getComputedStyle(el).visibility !== 'hidden';
    }

    function timNutDong(nen) {
        var nut = nen.querySelector('[data-dong-modal]');
        if (hien(nut)) return nut;
        var ds = Array.prototype.slice.call(nen.querySelectorAll('button, a[role="button"], [onclick]'));
        var theoIcon = ds.filter(function (b) { return b.querySelector('.fa-xmark, .fa-times, .fa-close'); });
        var theoNhan = ds.filter(function (b) {
            var t = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '')).toLowerCase();
            return /(^|\s)(đóng|close)/.test(t);
        });
        var theoChu = ds.filter(function (b) {
            var t = (b.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
            return ['đóng', 'đóng lại', 'hủy', 'huỷ', 'hủy bỏ', 'huỷ bỏ', 'bỏ qua', 'quay lại', 'close', 'cancel'].indexOf(t) !== -1;
        });
        var tatCa = theoIcon.concat(theoNhan, theoChu);
        for (var i = 0; i < tatCa.length; i++) {
            if (hien(tatCa[i]) && tatCa[i].type !== 'submit') return tatCa[i];
        }
        return null;
    }

    function rungNhe(nen) {
        var hop = nen.firstElementChild;
        if (!hop || !hop.animate) return;
        if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
        hop.animate([{ transform: 'translateX(0)' }, { transform: 'translateX(-6px)' }, { transform: 'translateX(6px)' },
                     { transform: 'translateX(-3px)' }, { transform: 'translateX(0)' }], { duration: 260, easing: 'ease-out' });
    }

    function dong(nen) {
        if (daSua.has(nen)) {
            rungNhe(nen);
            if (typeof window.showToast === 'function') {
                window.showToast('Bạn đang nhập dở. Bấm Lưu, hoặc Hủy/Đóng nếu muốn bỏ thay đổi.', 'warning', 2500);
            }
            return;
        }
        var nut = timNutDong(nen);
        if (nut) { nut.click(); }
        else {
            nen.classList.add('hidden');
            nen.classList.remove('flex');
            document.body.style.overflow = '';
        }
    }

    // Ô tìm kiếm / lọc trong cửa sổ không tính là "nhập dở"
    function laOTimKiem(el) {
        if (el.type === 'search') return true;
        var s = ((el.id || '') + ' ' + (el.name || '') + ' ' + (el.getAttribute('placeholder') || '')).toLowerCase();
        return /tim|tìm|search|loc|lọc|quét|barcode/.test(s);
    }

    function danhDauSua(e) {
        var el = e.target;
        if (!el || !el.closest || !e.isTrusted) return;
        if (!el.matches('input, textarea, select, [contenteditable="true"]')) return;
        if (laOTimKiem(el)) return;
        var nen = el.closest('.fixed.inset-0');
        if (nen) daSua.add(nen);
    }
    document.addEventListener('input', danhDauSua, true);
    document.addEventListener('change', danhDauSua, true);

    // Cửa sổ đã đóng (bằng bất kỳ cách nào) thì quên trạng thái nhập dở
    new MutationObserver(function () {
        daSua.forEach(function (nen) {
            if (!nen.isConnected || getComputedStyle(nen).display === 'none') daSua.delete(nen);
        });
    }).observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'style'], subtree: true });

    document.addEventListener('pointerdown', function (e) {
        diemNhan = (e.button === 0) ? timNenBiBamNgoai(e.target) : null;
    }, true);

    document.addEventListener('click', function (e) {
        var nenNhan = diemNhan;
        diemNhan = null;
        if (!nenNhan || e.button !== 0) return;
        var nenTha = timNenBiBamNgoai(e.target);
        if (nenTha !== nenNhan) return;
        dong(nenNhan);
    });
})();
