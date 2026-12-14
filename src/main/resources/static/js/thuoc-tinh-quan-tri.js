/*
 * Trang thuộc tính quản trị (danh mục, màu sắc, kích thước, chất liệu, form dáng).
 * - Lọc không tải lại trang (dùng cùng /js/loc-khong-tai-lai.js): ô tìm kiếm gõ là lọc, select đổi là lọc.
 * - Chọn nhiều + thanh nổi (#thanhChon), bật/tắt dùng bằng công tắc (POST JSON tới main[data-api-bat-tat]).
 * - Cửa sổ thêm/sửa dùng chung một khung [data-hop] (nút mở: [data-them] / [data-sua]).
 * Mọi sự kiện gắn bằng ủy quyền vì vùng kết quả [data-vung-loc] bị thay khi lọc.
 */
(function () {
    'use strict';

    const boLoc = document.getElementById('boLoc');
    const thongBao = (msg, loai) => { if (window.showToast && msg) window.showToast(msg, loai); };

    // ---------- Lọc không tải lại trang ----------
    function taiUrl(url) {
        const vung = document.querySelector('[data-vung-loc]');
        if (!vung) { location.href = url; return; }
        const a = document.createElement('a');
        a.href = url; a.setAttribute('data-loc-nhanh', ''); a.hidden = true;
        vung.appendChild(a); a.click(); a.remove();
    }

    function urlTuBoLoc(trang) {
        const url = new URL(boLoc.getAttribute('action'), location.href);
        const p = new URLSearchParams();
        new FormData(boLoc).forEach((v, k) => {
            v = String(v).trim();
            if (v !== '') p.set(k, v);
        });
        if (trang) p.set('page', trang);
        url.search = p.toString();
        return url.href;
    }

    if (boLoc) {
        boLoc.addEventListener('submit', e => { e.preventDefault(); e.stopPropagation(); taiUrl(urlTuBoLoc()); });
        boLoc.addEventListener('change', e => { if (e.target.matches('select')) boLoc.requestSubmit(); });
        const oTim = boLoc.querySelector('input[type="search"]');
        let henGio;
        if (oTim) oTim.addEventListener('input', () => { clearTimeout(henGio); henGio = setTimeout(() => boLoc.requestSubmit(), 350); });

        window.chuyenTrang = function (trang) {
            if (window.event) window.event.preventDefault();
            if (trang == null || trang < 0) return;
            taiUrl(urlTuBoLoc(trang));
        };

        // Đồng bộ ô lọc với URL khi bấm Back/Forward
        window.addEventListener('simplain:loc-da-tai', () => {
            const q = new URLSearchParams(location.search);
            boLoc.querySelectorAll('[name]').forEach(el => {
                if (document.activeElement === el) return;
                el.value = q.has(el.name) ? q.get(el.name) : (el.dataset.macDinh || '');
            });
            capNhatChon();
        });
    }

    // ---------- Chọn nhiều ----------
    function capNhatChon() {
        const tatCa = document.querySelectorAll('.o-chon');
        const chon = document.querySelectorAll('.o-chon:checked');
        tatCa.forEach(o => { const tr = o.closest('tr'); if (tr) tr.classList.toggle('da-chon', o.checked); });
        const thanh = document.getElementById('thanhChon');
        if (!thanh) return;
        thanh.classList.toggle('hidden', chon.length === 0);
        const so = document.getElementById('soDaChon');
        if (so) so.textContent = chon.length;
        const ca = document.getElementById('chonTatCa');
        if (ca) { ca.checked = chon.length > 0 && chon.length === tatCa.length; ca.indeterminate = chon.length > 0 && chon.length < tatCa.length; }
    }

    // ---------- Bật / tắt dùng ----------
    async function doiTrangThai(nut) {
        const goc = document.querySelector('[data-api-bat-tat]');
        const dong = nut.closest('tr');
        const id = nut.dataset.id || (dong && dong.dataset.id);
        if (!goc || !id) return;
        nut.setAttribute('aria-busy', 'true');
        try {
            const res = await fetch(goc.dataset.apiBatTat, {
                method: 'POST', body: new URLSearchParams({ id }), credentials: 'same-origin', headers: { 'Accept': 'application/json' }
            });
            let data = {};
            try { data = await res.json(); } catch (_) { /* phản hồi không phải JSON */ }
            if (!res.ok || !data.success) throw new Error(data.message || 'Không lưu được, thử lại sau');
            nut.setAttribute('aria-checked', !!data.kichHoat);
            if (dong) dong.classList.toggle('ngung', !data.kichHoat);
            thongBao(data.message, 'success');
        } catch (err) { thongBao(err.message, 'error'); }
        finally { nut.removeAttribute('aria-busy'); }
    }

    // ---------- Cửa sổ thêm / sửa ----------
    const truong = (form, ten) => form.elements.namedItem(ten);

    function moHop(hop) {
        hop.classList.remove('hidden'); hop.classList.add('flex');
        document.body.style.overflow = 'hidden';
        const o = hop.querySelector('form input:not([type="hidden"]):not([type="color"]):not([disabled]), form select:not([disabled])');
        if (o) setTimeout(() => o.focus(), 40);
    }
    function dongHop(hop) {
        hop.classList.add('hidden'); hop.classList.remove('flex');
        document.body.style.overflow = '';
    }

    function datCheDo(hop, sua) {
        const form = hop.querySelector('form');
        const url = sua ? form.dataset.urlSua : form.dataset.urlThem;
        if (url) form.setAttribute('action', url);
        const td = hop.querySelector('[data-tieu-de]');
        if (td) td.textContent = (sua ? hop.dataset.tieuDeSua : hop.dataset.tieuDeThem) || td.textContent;
        ['id', 'kichHoat'].forEach(n => { const el = truong(form, n); if (el && el.type === 'hidden') el.disabled = !sua; });
    }

    function xoaLoi(hop) {
        hop.querySelectorAll('.sp-loi').forEach(x => x.remove());
        const l = hop.querySelector('[data-loi-hop]');
        if (l) { l.textContent = ''; l.classList.add('hidden'); }
    }

    // Đặt giá trị theo tên trường (không phân biệt hoa thường); trường không có thì về mặc định
    function datGiaTri(form, du) {
        form.querySelectorAll('input[name]:not([type="checkbox"]):not([type="radio"]), select[name], textarea[name]').forEach(el => {
            const k = el.name.toLowerCase();
            el.value = (k in du) ? du[k] : (el.dataset.macDinh || '');
            el.dispatchEvent(new Event('input', { bubbles: true }));
        });
    }

    function duLieuTuNut(nut) {
        const kq = {};
        Array.from(nut.attributes).forEach(a => { if (a.name.indexOf('data-f-') === 0) kq[a.name.slice(7)] = a.value; });
        return kq;
    }

    function moThem(nut) {
        const hop = document.getElementById(nut.dataset.them);
        if (!hop) return;
        xoaLoi(hop);
        datGiaTri(hop.querySelector('form'), duLieuTuNut(nut));
        datCheDo(hop, false);
        const td = hop.querySelector('[data-tieu-de]');
        if (td && nut.dataset.tieuDe) td.textContent = nut.dataset.tieuDe;
        moHop(hop);
    }

    function moSua(nut) {
        const hop = document.getElementById(nut.dataset.sua);
        if (!hop) return;
        const form = hop.querySelector('form');
        xoaLoi(hop);
        datGiaTri(form, duLieuTuNut(nut));
        // Giữ nguyên trạng thái dùng hiện tại của dòng (công tắc có thể vừa được đổi)
        const kh = truong(form, 'kichHoat');
        const congTac = nut.closest('tr') && nut.closest('tr').querySelector('.nut-bat');
        if (kh && congTac) kh.value = congTac.getAttribute('aria-checked') === 'true' ? 'true' : 'false';
        datCheDo(hop, true);
        moHop(hop);
    }

    // ---------- Sự kiện ----------
    document.addEventListener('click', e => {
        const bo = e.target.closest('[data-bo-loc]');
        if (bo && boLoc) {
            const k = bo.dataset.boLoc;
            if (k === 'tat-ca') boLoc.querySelectorAll('input[type="search"], select').forEach(el => { el.value = ''; });
            else if (boLoc.elements[k]) boLoc.elements[k].value = '';
            boLoc.requestSubmit();
            return;
        }

        const nutBat = e.target.closest('.nut-bat');
        if (nutBat) { doiTrangThai(nutBat); return; }

        const them = e.target.closest('[data-them]');
        if (them) { moThem(them); return; }
        const sua = e.target.closest('[data-sua]');
        if (sua) { moSua(sua); return; }

        const dong = e.target.closest('[data-dong-modal]');
        if (dong) { const hop = dong.closest('[data-hop]'); if (hop) dongHop(hop); return; }

        const dien = e.target.closest('[data-dien]');
        if (dien) {
            const form = dien.closest('form');
            try {
                const du = JSON.parse(dien.dataset.dien);
                Object.keys(du).forEach(k => {
                    const el = form && truong(form, k);
                    if (el) { el.value = du[k]; el.dispatchEvent(new Event('input', { bubbles: true })); }
                });
            } catch (_) { /* dữ liệu gợi ý sai định dạng */ }
            return;
        }

        if (e.target.closest('#boChon')) {
            document.querySelectorAll('.o-chon').forEach(o => { o.checked = false; });
            capNhatChon();
            return;
        }
        const nutHoi = e.target.closest('#thanhChon [data-hoi]');
        if (nutHoi && !confirm(nutHoi.dataset.hoi)) e.preventDefault();
    });

    document.addEventListener('change', e => {
        if (e.target.id === 'chonTatCa') {
            document.querySelectorAll('.o-chon').forEach(o => { o.checked = e.target.checked; });
            capNhatChon();
        } else if (e.target.classList && e.target.classList.contains('o-chon')) capNhatChon();
    });

    document.addEventListener('keydown', e => {
        if (e.key !== 'Escape') return;
        const hop = document.querySelector('[data-hop].flex');
        if (hop) dongHop(hop);
    });

    // ---------- Khởi tạo ----------
    document.querySelectorAll('[data-hop]').forEach(hop => datCheDo(hop, false));
    const formLoi = document.querySelector('[data-hop] form[data-loi]');
    if (formLoi) {
        // Máy chủ trả lại trang kèm lỗi: mở lại cửa sổ với dữ liệu vừa nhập
        const hop = formLoi.closest('[data-hop]');
        const id = truong(formLoi, 'id');
        datCheDo(hop, !!(id && id.value));
        const dong = hop.querySelector('[data-loi-hop]');
        if (dong && !hop.querySelector('.sp-loi')) { dong.textContent = formLoi.dataset.loi; dong.classList.remove('hidden'); }
        moHop(hop);
    }
    capNhatChon();
})();
