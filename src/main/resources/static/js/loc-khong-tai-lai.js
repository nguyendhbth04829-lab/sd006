/*
 * Chuyển kỳ / bộ lọc không tải lại trang.
 * Vùng nội dung: phần tử có [data-vung-loc]. Link hoặc form GET có [data-loc-nhanh] bên trong vùng
 * sẽ được tải ngầm, thay nội dung vùng tại chỗ và cập nhật URL (Back/Forward vẫn dùng được).
 * Sau khi thay, phát sự kiện "simplain:loc-da-tai" để trang vẽ lại biểu đồ.
 * Không có JS hoặc lỗi mạng thì link/form vẫn hoạt động như bình thường.
 */
(function () {
    'use strict';

    const vung = () => document.querySelector('[data-vung-loc]');
    if (!vung() || !window.fetch || !window.DOMParser || !history.pushState) return;

    let yeuCauHienTai = null;

    async function taiNoiDung(url, ghiLichSu) {
        const khung = vung();
        if (!khung) { location.href = url; return; }

        if (yeuCauHienTai) yeuCauHienTai.abort();
        const dieuKhien = new AbortController();
        yeuCauHienTai = dieuKhien;

        khung.setAttribute('aria-busy', 'true');
        khung.classList.add('dang-loc');

        try {
            const res = await fetch(url, { credentials: 'same-origin', signal: dieuKhien.signal, headers: { 'Accept': 'text/html' } });
            const urlCuoi = res.url || url;
            if (!res.ok || urlCuoi.indexOf('/admin/dang-nhap') !== -1) {
                location.href = urlCuoi;
                return;
            }
            const html = await res.text();
            const tai = new DOMParser().parseFromString(html, 'text/html');
            const khungMoi = tai.querySelector('[data-vung-loc]');
            if (!khungMoi) { location.href = urlCuoi; return; }

            const cuonX = window.scrollX, cuonY = window.scrollY;
            khung.innerHTML = khungMoi.innerHTML;
            khung.classList.remove('vua-tai');
            void khung.offsetWidth; // chạy lại hiệu ứng hiện dần
            khung.classList.add('vua-tai');
            if (tai.title) document.title = tai.title;
            if (ghiLichSu) history.pushState({ locNhanh: true }, '', urlCuoi);
            window.scrollTo(cuonX, cuonY);

            window.dispatchEvent(new CustomEvent('simplain:loc-da-tai'));
        } catch (e) {
            if (e && e.name === 'AbortError') return;
            location.href = url;
        } finally {
            if (yeuCauHienTai === dieuKhien) {
                yeuCauHienTai = null;
                khung.removeAttribute('aria-busy');
                khung.classList.remove('dang-loc');
            }
        }
    }

    document.addEventListener('click', function (e) {
        if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
        const link = e.target.closest('a[data-loc-nhanh]');
        if (!link || !vung() || !vung().contains(link)) return;
        const url = new URL(link.href, location.href);
        if (url.origin !== location.origin) return;
        e.preventDefault();
        if (url.href === location.href) return;
        taiNoiDung(url.href, true);
    });

    document.addEventListener('submit', function (e) {
        const form = e.target;
        if (!form.matches('form[data-loc-nhanh]') || (form.method || 'get').toLowerCase() !== 'get') return;
        e.preventDefault();
        const url = new URL(form.action || location.href, location.href);
        url.search = new URLSearchParams(new FormData(form)).toString();
        taiNoiDung(url.href, true);
    });

    history.replaceState({ locNhanh: true }, '', location.href);
    window.addEventListener('popstate', function (e) {
        if (e.state && e.state.locNhanh) taiNoiDung(location.href, false);
    });
})();
