/**
 * Simplain storefront: tim yêu thích trên thẻ sản phẩm, băng chuyền ngang (carousel),
 * hero bộ sưu tập ở trang chủ, nút lên đầu trang dùng chung.
 * Dùng cho: khach-hang/trang-chu.html, khach-hang/cua-hang.html, khach-hang/bo-suu-tap-chi-tiet.html.
 */

// ---------------------------------------------------------------------------
// Tim yêu thích trên thẻ sản phẩm (không hiện thông báo khi thành công)
// ---------------------------------------------------------------------------
function toggleYeuThichStorefront(event, btn, spId) {
    if (event) {
        event.preventDefault();
        event.stopPropagation();
    }
    btn.disabled = true;
    fetch(`/khach-hang/yeu-thich/toggle/${spId}`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        }
    })
    .then(res => {
        if (res.status === 401) {
            hienThiToastStorefront('Vui lòng đăng nhập để lưu sản phẩm yêu thích!', 'warning');
            setTimeout(() => {
                window.location.href = '/khach-hang/dang-nhap';
            }, 1200);
            return null;
        }
        return res.json();
    })
    .then(data => {
        if (!data) return;
        if (data.thanhCong) {
            const icon = btn.querySelector('i');
            if (data.daYeuThich) {
                btn.classList.add('text-[#B42318]', 'bg-white', 'border-neutral-300');
                btn.classList.remove('text-neutral-500');
                btn.setAttribute('aria-pressed', 'true');
                if (icon) {
                    icon.className = 'fa-solid fa-heart text-sm text-[#B42318]';
                }
                btn.title = 'Bỏ yêu thích';
                btn.setAttribute('aria-label', 'Bỏ yêu thích');
            } else {
                btn.classList.remove('text-[#B42318]');
                btn.classList.add('text-neutral-500');
                btn.setAttribute('aria-pressed', 'false');
                if (icon) {
                    icon.className = 'fa-regular fa-heart text-sm';
                }
                btn.title = 'Thêm vào yêu thích';
                btn.setAttribute('aria-label', 'Thêm vào yêu thích');
            }
            if (data.tongSoYeuThich !== undefined && data.tongSoYeuThich !== null) {
                datBadgeHeader('badgeWishlistHeader', data.tongSoYeuThich);
            } else {
                congBadgeHeader('badgeWishlistHeader', data.daYeuThich ? 1 : -1);
            }
        } else {
            hienThiToastStorefront(data.thongBao || 'Có lỗi xảy ra', 'error');
        }
    })
    .catch(err => {
        console.error(err);
        hienThiToastStorefront('Lỗi kết nối, vui lòng thử lại sau!', 'error');
    })
    .finally(() => {
        btn.disabled = false;
    });
}


(function () {
    'use strict';
    var giamChuyenDong = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    // -----------------------------------------------------------------------
    // Băng chuyền ngang: <div data-bang-chuyen> chứa [data-ray] (overflow-x) và nút [data-truoc]/[data-sau]
    // -----------------------------------------------------------------------
    function khoiTaoBangChuyen(goc) {
        var ray = goc.querySelector('[data-ray]');
        var truoc = goc.querySelector('[data-truoc]');
        var sau = goc.querySelector('[data-sau]');
        if (!ray) return;
        function buoc() {
            var mot = ray.firstElementChild;
            if (!mot) return ray.clientWidth;
            var gap = parseFloat(getComputedStyle(ray).columnGap) || 0;
            var soHien = Math.max(1, Math.round(ray.clientWidth / (mot.getBoundingClientRect().width + gap)));
            return soHien * (mot.getBoundingClientRect().width + gap);
        }
        function capNhatNut() {
            var max = ray.scrollWidth - ray.clientWidth - 2;
            if (truoc) truoc.disabled = ray.scrollLeft <= 2;
            if (sau) sau.disabled = ray.scrollLeft >= max;
            var an = max <= 0;
            [truoc, sau].forEach(function (n) { if (n) n.style.visibility = an ? 'hidden' : ''; });
        }
        var hanhVi = giamChuyenDong ? 'auto' : 'smooth';
        if (truoc) truoc.addEventListener('click', function () { ray.scrollBy({ left: -buoc(), behavior: hanhVi }); });
        if (sau) sau.addEventListener('click', function () { ray.scrollBy({ left: buoc(), behavior: hanhVi }); });
        ray.addEventListener('scroll', function () { window.requestAnimationFrame(capNhatNut); }, { passive: true });
        window.addEventListener('resize', capNhatNut);
        capNhatNut();
    }

    // -----------------------------------------------------------------------
    // Hero bộ sưu tập: tự chuyển 5s, dừng khi hover/focus, thanh tiến trình mảnh.
    // Ảnh của slide đang hiện mang view-transition-name bst-hero-{id} để chuyển mượt sang trang BST.
    // -----------------------------------------------------------------------
    function khoiTaoHero(goc) {
        var slides = Array.prototype.slice.call(goc.querySelectorAll('[data-slide]'));
        var thanh = Array.prototype.slice.call(goc.querySelectorAll('[data-thanh]'));
        if (!slides.length) return;
        var hienTai = 0, hen = null, dung = false, THOI_GIAN = 5000;

        function hien(i) {
            hienTai = (i + slides.length) % slides.length;
            slides.forEach(function (s, k) {
                var dangHien = k === hienTai;
                s.classList.toggle('opacity-100', dangHien);
                s.classList.toggle('opacity-0', !dangHien);
                s.classList.toggle('pointer-events-none', !dangHien);
                s.setAttribute('aria-hidden', dangHien ? 'false' : 'true');
                s.querySelectorAll('a,button').forEach(function (el) { el.tabIndex = dangHien ? 0 : -1; });
                var anh = s.querySelector('[data-anh-hero]');
                if (anh) anh.style.viewTransitionName = dangHien ? ('bst-hero-' + s.getAttribute('data-id')) : 'none';
            });
            thanh.forEach(function (t, k) {
                var lap = t.querySelector('span');
                if (!lap) return;
                lap.style.transition = 'none';
                lap.style.width = k < hienTai ? '100%' : '0%';
                if (k === hienTai) {
                    void lap.offsetWidth;
                    if (!dung && !giamChuyenDong && slides.length > 1) {
                        lap.style.transition = 'width ' + THOI_GIAN + 'ms linear';
                        lap.style.width = '100%';
                    } else {
                        lap.style.width = '100%';
                    }
                }
            });
            henGio();
        }
        function henGio() {
            clearTimeout(hen);
            if (dung || giamChuyenDong || slides.length < 2) return;
            hen = setTimeout(function () { hien(hienTai + 1); }, THOI_GIAN);
        }
        function tamDung(v) { dung = v; hien(hienTai); }

        var nutTruoc = goc.querySelector('[data-hero-truoc]');
        var nutSau = goc.querySelector('[data-hero-sau]');
        if (nutTruoc) nutTruoc.addEventListener('click', function () { hien(hienTai - 1); });
        if (nutSau) nutSau.addEventListener('click', function () { hien(hienTai + 1); });
        thanh.forEach(function (t, k) { t.addEventListener('click', function () { hien(k); }); });
        goc.addEventListener('mouseenter', function () { tamDung(true); });
        goc.addEventListener('mouseleave', function () { tamDung(false); });
        goc.addEventListener('focusin', function () { tamDung(true); });
        goc.addEventListener('focusout', function (e) { if (!goc.contains(e.relatedTarget)) tamDung(false); });
        document.addEventListener('visibilitychange', function () { if (document.hidden) clearTimeout(hen); else henGio(); });
        // Khi quay lại trang từ bfcache: chạy tiếp
        window.addEventListener('pageshow', function (e) { if (e.persisted) hien(hienTai); });
        hien(0);
    }

    // Thẻ bộ sưu tập: khi bấm, gắn view-transition-name cho ảnh của thẻ (gỡ khỏi phần tử khác cùng tên)
    // để ảnh "bay" sang hero của trang bộ sưu tập.
    function ganChuyenCanhThe(e) {
        var the = e.target.closest && e.target.closest('[data-vt-bst]');
        if (!the) return;
        var ten = 'bst-hero-' + the.getAttribute('data-vt-bst');
        document.querySelectorAll('[data-anh-hero],[data-anh-the-bst]').forEach(function (el) {
            if (el.style.viewTransitionName === ten) el.style.viewTransitionName = 'none';
        });
        var anh = the.querySelector('[data-anh-the-bst]');
        if (anh) anh.style.viewTransitionName = ten;
    }
    // Khi quay lại trang (bfcache), bỏ tên đã gắn cho thẻ để không trùng với hero
    window.addEventListener('pageshow', function () {
        document.querySelectorAll('[data-anh-the-bst]').forEach(function (el) { el.style.viewTransitionName = 'none'; });
    });

    function khoiTao() {
        document.addEventListener('click', ganChuyenCanhThe, true);
        document.querySelectorAll('[data-bang-chuyen]').forEach(khoiTaoBangChuyen);
        document.querySelectorAll('[data-hero-bst]').forEach(khoiTaoHero);
    }
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', khoiTao);
    else khoiTao();
})();
