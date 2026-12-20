/*
 * Bảng biến thể của một sản phẩm (dùng ở danh sách sản phẩm và trang sửa sản phẩm).
 * - Sửa được: giá bán, mã vạch (lưu khi rời ô, Enter = rời ô, Esc = hoàn tác), bật/tắt bán.
 * - Chỉ xem: tồn kho (do phiếu nhập / đơn hàng / đổi trả cập nhật) và giá vốn (phiếu nhập tính bình quân).
 * - Chế độ "day-du" (trang sửa): mỗi nhóm màu có nút đổi ảnh cho cả màu.
 *
 * BangBienThe.mo(khung, spId, { cheDo: 'gon' | 'day-du', khiThayDoi: function (spId, dsBienThe) {} })
 * BangBienThe.taiLai(spId)
 */
(function () {
    'use strict';
    if (window.BangBienThe) return;

    var NGUONG = 10;
    var trangThai = {}; // spId -> { ds, khung, tuyChon }

    function fmt(n) { return Number(n || 0).toLocaleString('vi-VN'); }
    function esc(s) {
        return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }
    function thongBao(msg, loai) { if (window.showToast) window.showToast(msg, loai); }

    function guiPost(url, duLieu) {
        var body = duLieu instanceof FormData ? duLieu : new URLSearchParams(duLieu);
        return fetch(url, { method: 'POST', body: body, credentials: 'same-origin' }).then(function (res) {
            return res.json().catch(function () { return {}; }).then(function (data) {
                if (!res.ok || !data.success) throw new Error(data.message || 'Không lưu được, thử lại sau');
                return data;
            });
        });
    }

    function taiLai(spId) {
        var tt = trangThai[spId];
        if (!tt) return Promise.resolve();
        if (!tt.ds) tt.khung.innerHTML = '<div class="py-6 text-center text-sm text-neutral-400">Đang tải…</div>';
        return fetch('/admin/san-pham/api/bien-the-theo-san-pham?sanPhamId=' + encodeURIComponent(spId), { credentials: 'same-origin' })
            .then(function (r) { return r.json(); })
            .then(function (data) {
                if (!data.success) throw new Error(data.message);
                tt.ds = data.danhSachBienThe || [];
                // Giá vốn chỉ hiện cho người có quyền (Admin, Nhập hàng, Thống kê doanh thu)
                tt.xemGiaVon = data.coQuyenXemGiaVon !== false;
                ve(spId);
                baoThayDoi(spId);
            })
            .catch(function () {
                tt.khung.innerHTML = '<div class="py-6 text-center text-sm text-red-600">Không tải được biến thể</div>';
            });
    }

    function baoThayDoi(spId) {
        var tt = trangThai[spId];
        if (tt && tt.tuyChon.khiThayDoi) tt.tuyChon.khiThayDoi(spId, tt.ds);
    }

    function ve(spId) {
        var tt = trangThai[spId];
        var ds = tt.ds, dayDu = tt.tuyChon.cheDo === 'day-du';
        var lienKet = dayDu ? '' :
            '<div class="flex items-center justify-end gap-2 pt-3">' +
            '<a class="sp-nut" href="/admin/nhap-hang/tao-phieu?sanPhamId=' + spId + '"><i class="fa-solid fa-truck-ramp-box text-neutral-500"></i>Nhập kho</a>' +
            '<a class="sp-nut" href="/admin/san-pham/view?id=' + spId + '#bien-the"><i class="fa-solid fa-pen text-neutral-500"></i>Thêm biến thể, đổi ảnh</a></div>';
        if (!ds.length) {
            tt.khung.innerHTML = '<div class="py-8 text-center text-sm text-neutral-500">Sản phẩm chưa có biến thể</div>' + lienKet;
            return;
        }
        var nhom = [], theoMau = {};
        ds.forEach(function (bt) {
            var k = String(bt.maMauSacId || bt.tenMauSac);
            if (!theoMau[k]) { theoMau[k] = []; nhom.push(theoMau[k]); }
            theoMau[k].push(bt);
        });
        var html = '<div class="overflow-x-auto"><table class="bt-bang"><thead><tr>' +
            '<th class="w-14"></th><th class="min-w-[180px]">Mã SPCT</th><th class="w-24">Size</th>' +
            '<th class="w-36 text-right" style="padding-right:20px">Giá bán</th><th class="w-48" style="padding-left:20px">Mã vạch</th>' +
            '<th class="w-24 text-right">Tồn kho</th>' + (tt.xemGiaVon ? '<th class="w-36 text-right">Giá vốn</th>' : '') +
            '<th class="text-center w-24">Đang bán</th></tr></thead><tbody>';
        nhom.forEach(function (dsMau) {
            var dau = dsMau[0];
            var ton = dsMau.reduce(function (t, b) { return t + (b.kichHoat ? (b.soLuongTon || 0) : 0); }, 0);
            html += '<tr class="nhom"><td colspan="' + (tt.xemGiaVon ? 8 : 7) + '"><div class="flex items-center justify-between gap-3">' +
                '<span class="inline-flex items-center gap-2">' +
                '<span class="w-3.5 h-3.5 rounded-full ring-1 ring-black/10" style="background:' + esc(dau.maMauHex) + '"></span>' +
                '<span class="font-medium text-neutral-800">' + esc(dau.tenMauSac) + '</span>' +
                '<span>· ' + dsMau.length + ' size · tồn ' + fmt(ton) + '</span></span>' +
                (dayDu ? '<label class="bt-doi-anh text-xs font-medium text-neutral-600 hover:text-[#C2410C] cursor-pointer inline-flex items-center gap-1.5">' +
                    '<i class="fa-regular fa-image"></i>Đổi ảnh màu này' +
                    '<input type="file" accept=".jpg,.jpeg,.png,.webp,.gif" class="hidden" data-bt-anh="' + dau.id + '"></label>' : '') +
                '</div></td></tr>';
            dsMau.forEach(function (bt) {
                var t = bt.soLuongTon || 0;
                var mauTon = t === 0 ? 'text-red-600' : (t <= NGUONG ? 'text-amber-700' : 'text-neutral-900');
                html += '<tr data-bt="' + bt.id + '" class="' + (bt.kichHoat ? '' : 'tat') + '">' +
                    '<td><img src="' + esc(bt.anhDaiDienUrl) + '" alt="" loading="lazy" class="w-9 h-9 rounded object-cover bg-neutral-100"></td>' +
                    '<td class="sp-mono text-xs text-neutral-700"><span class="block truncate max-w-[200px]" title="' + esc(bt.maSku) + '">' + esc(bt.maSku) + '</span></td>' +
                    '<td class="font-medium">' + esc(bt.tenKichThuoc) + '</td>' +
                    '<td><input class="bt-o text-right tabular-nums" data-truong="giaBan" data-khong-dinh-dang inputmode="numeric" value="' + fmt(bt.giaBan) + '" aria-label="Giá bán ' + esc(bt.maSku) + '"></td>' +
                    '<td><input class="bt-o sp-mono text-xs" data-truong="maVachBarcode" value="' + esc(bt.maVachBarcode) + '" placeholder="—" aria-label="Mã vạch ' + esc(bt.maSku) + '"></td>' +
                    '<td class="text-right tabular-nums font-medium ' + mauTon + '">' + fmt(t) + '</td>' +
                    (tt.xemGiaVon ? '<td data-o-gia-von class="text-right tabular-nums ' + (Number(bt.giaGoc) > 0 && Number(bt.giaBan) < Number(bt.giaGoc) ? 'text-red-600' : 'text-neutral-500') + '"' +
                        (Number(bt.giaGoc) > 0 && Number(bt.giaBan) < Number(bt.giaGoc) ? ' title="Giá bán đang thấp hơn giá vốn"' : '') + '>' +
                        '<div class="whitespace-nowrap">' + (Number(bt.giaGoc) > 0 ? fmt(bt.giaGoc) : '—') + '</div>' +
                        (bt.giaNhapGanNhat !== null && bt.giaNhapGanNhat !== undefined && Number(bt.giaNhapGanNhat) >= 0 && Number(bt.giaNhapGanNhat) !== Number(bt.giaGoc || 0)
                            ? '<div class="text-[11px] font-normal text-neutral-400 whitespace-nowrap" title="Giá nhập ở phiếu nhập kho gần nhất">Gần nhất: ' + fmt(bt.giaNhapGanNhat) + '</div>'
                            : '') +
                        '</td>' : '') +
                    '<td class="text-center"><button type="button" role="switch" class="sp-switch bt-ban align-middle" aria-checked="' + !!bt.kichHoat + '" aria-label="Đang bán ' + esc(bt.maSku) + '"></button></td></tr>';
            });
        });
        tt.khung.innerHTML = html + '</tbody></table></div>' + lienKet;
    }

    function ngCanh(el) {
        var khung = el.closest('[data-bang-bien-the]');
        if (!khung) return null;
        var spId = khung.getAttribute('data-bang-bien-the');
        var tt = trangThai[spId];
        var tr = el.closest('tr[data-bt]');
        var bt = tr && tt && tt.ds ? tt.ds.find(function (b) { return String(b.id) === tr.getAttribute('data-bt'); }) : null;
        return { spId: spId, tt: tt, tr: tr, bt: bt };
    }

    // Định dạng giá khi gõ
    document.addEventListener('input', function (e) {
        var o = e.target;
        if (!o.matches || !o.matches('[data-bang-bien-the] .bt-o[data-truong="giaBan"]')) return;
        var so = o.value.replace(/\D/g, '').replace(/^0+(?=\d)/, '');
        o.value = so.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    });

    document.addEventListener('keydown', function (e) {
        var o = e.target;
        if (!o.matches || !o.matches('[data-bang-bien-the] .bt-o')) return;
        if (e.key === 'Enter') { e.preventDefault(); o.blur(); }
        if (e.key === 'Escape') {
            var c = ngCanh(o);
            if (c && c.bt) o.value = o.getAttribute('data-truong') === 'giaBan' ? fmt(c.bt.giaBan) : (c.bt.maVachBarcode || '');
            o.blur();
        }
    });

    document.addEventListener('change', function (e) {
        var o = e.target;
        if (o.matches && o.matches('[data-bang-bien-the] input[data-bt-anh]')) { doiAnhMau(o); return; }
        if (!o.matches || !o.matches('[data-bang-bien-the] .bt-o')) return;
        var c = ngCanh(o);
        if (!c || !c.bt) return;
        var giaO = c.tr.querySelector('[data-truong="giaBan"]');
        var giaSo = giaO.value.replace(/\D/g, '');
        if (giaSo === '') { o.classList.add('loi'); thongBao('Giá bán không được để trống', 'error'); return; }
        var maVach = c.tr.querySelector('[data-truong="maVachBarcode"]').value.trim();
        // Giá bán mới thấp hơn giá vốn: hỏi lại trước khi lưu (chỉ người xem được giá vốn mới có giaGoc)
        var giaVon = Number(c.bt.giaGoc) || 0;
        if (o.getAttribute('data-truong') === 'giaBan' && giaVon > 0 && Number(giaSo) < giaVon
                && Number(giaSo) !== Number(c.bt.giaBan)) {
            var dongY = confirm('Giá bán ' + fmt(giaSo) + ' đ đang THẤP HƠN giá vốn ' + fmt(giaVon) + ' đ của ' + c.bt.maSku
                + '.\nBán giá này sẽ bị lỗ. Vẫn lưu?');
            if (!dongY) { giaO.value = fmt(c.bt.giaBan); return; }
        }
        o.classList.remove('loi', 'da-luu');
        o.classList.add('dang-luu');
        guiPost('/admin/san-pham/api/sua-bien-the-truc-tiep', { id: c.bt.id, giaBan: giaSo, maVachBarcode: maVach })
            .then(function (data) {
                c.bt.giaBan = Number(giaSo);
                if (data && data.canhBaoDuoiGiaVon) {
                    thongBao('Đã lưu. Lưu ý: giá bán ' + fmt(giaSo) + ' đ thấp hơn giá vốn ' + fmt(data.giaVonHienTai) + ' đ.', 'warning');
                }
                if (maVach) c.bt.maVachBarcode = maVach.toUpperCase();
                giaO.value = fmt(c.bt.giaBan);
                if (o.getAttribute('data-truong') === 'maVachBarcode') o.value = c.bt.maVachBarcode || '';
                o.classList.add('da-luu');
                setTimeout(function () { o.classList.remove('da-luu'); }, 1200);
                if (data && data.canhBaoDuoiGiaVon !== undefined) {
                    var oGiaVon = c.tr.querySelector('[data-o-gia-von]');
                    if (oGiaVon) { oGiaVon.classList.toggle('text-red-600', !!data.canhBaoDuoiGiaVon); oGiaVon.classList.toggle('text-neutral-500', !data.canhBaoDuoiGiaVon); }
                }
                baoThayDoi(c.spId);
            })
            .catch(function (err) { o.classList.add('loi'); thongBao(err.message, 'error'); })
            .then(function () { o.classList.remove('dang-luu'); });
    });

    document.addEventListener('click', function (e) {
        var nut = e.target.closest && e.target.closest('[data-bang-bien-the] .bt-ban');
        if (!nut) return;
        var c = ngCanh(nut);
        if (!c || !c.bt) return;
        nut.setAttribute('aria-busy', 'true');
        guiPost('/admin/san-pham/api/doi-trang-thai-bien-the-truc-tiep', { id: c.bt.id })
            .then(function (data) {
                c.bt.kichHoat = !!data.kichHoat;
                ve(c.spId);
                baoThayDoi(c.spId);
            })
            .catch(function (err) { thongBao(err.message, 'error'); })
            .then(function () { nut.removeAttribute('aria-busy'); });
    });

    function doiAnhMau(input) {
        var c = ngCanh(input);
        if (!c || !input.files || !input.files[0]) return;
        var fd = new FormData();
        fd.append('bienTheId', input.getAttribute('data-bt-anh'));
        fd.append('fileAnh', input.files[0]);
        fd.append('apDungCungMau', 'true');
        guiPost('/admin/san-pham/api/gan-anh-bien-the', fd)
            .then(function (data) { thongBao(data.message || 'Đã đổi ảnh', 'success'); taiLai(c.spId); })
            .catch(function (err) { thongBao(err.message, 'error'); });
    }

    window.BangBienThe = {
        mo: function (khung, spId, tuyChon) {
            spId = String(spId);
            khung.setAttribute('data-bang-bien-the', spId);
            trangThai[spId] = { ds: null, khung: khung, tuyChon: tuyChon || {} };
            return taiLai(spId);
        },
        taiLai: function (spId) { return taiLai(String(spId)); },
        danhSach: function (spId) { var tt = trangThai[String(spId)]; return tt ? tt.ds : null; },
        dinhDang: fmt
    };
})();
