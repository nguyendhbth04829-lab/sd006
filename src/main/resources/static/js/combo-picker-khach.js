/**
 * Bộ chọn món Gói Combo gọn gàng cho khách hàng (dùng chung Trang chủ & Giỏ hàng):
 * Bước 1: Chọn sản phẩm chung -> Bước 2: Chọn màu sắc -> Bước 3: Chọn kích thước.
 * Ràng buộc nghiệp vụ: Mỗi sản phẩm trong combo chỉ được chọn tối đa 1 biến thể (SL = 1).
 */
(function (global) {
    'use strict';

    const REGISTRY = {};
    let NEXT_UID = 1;

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function thuTuSize(s) {
        const order = { XXS: 1, XS: 2, S: 3, M: 4, L: 5, XL: 6, XXL: 7, '2XL': 7, '3XL': 8, XXXL: 8, FREESIZE: 99, FS: 99 };
        const key = String(s || '').trim().toUpperCase();
        if (order[key] !== undefined) return order[key];
        const num = parseFloat(key);
        return Number.isNaN(num) ? 500 : 100 + num;
    }

    function layKeyMau(bt) {
        if (!bt) return 'KHONG_MAU';
        return bt.maMauSacId != null
            ? String(bt.maMauSacId)
            : ('TEN_' + (bt.tenMauSac || 'Mặc định'));
    }

    function dinhDangTien(val) {
        return new Intl.NumberFormat('vi-VN').format(Number(val) || 0) + ' đ';
    }

    function layDsBienTheCuaSp(sp) {
        const raw = (sp && Array.isArray(sp.danhSachBienThe) && sp.danhSachBienThe.length > 0)
            ? sp.danhSachBienThe
            : (sp && Array.isArray(sp.bienTheSanPhams) ? sp.bienTheSanPhams : []);
        return raw.filter(bt => bt && bt.kichHoat !== false);
    }

    function toast(msg, type) {
        if (typeof global.showToast === 'function') {
            global.showToast(msg, type);
        }
    }

    function create(cfg) {
        const uid = 'scp_' + (NEXT_UID++);
        const state = {
            cfg: cfg || {},
            comboData: null,
            selectedSkuMap: {},
            skuInfoMap: {},
            selectedSpId: null,
            selectedColorKey: '',
            defaultSubmitHtml: ''
        };

        const inst = {
            open(comboId) {
                state.comboData = null;
                state.selectedSkuMap = {};
                state.skuInfoMap = {};
                state.selectedSpId = null;
                state.selectedColorKey = '';

                const modal = document.getElementById(cfg.modalId);
                if (modal) modal.classList.remove('hidden');

                const submitBtn = document.getElementById(cfg.submitBtnId);
                if (submitBtn) {
                    if (!state.defaultSubmitHtml) {
                        state.defaultSubmitHtml = submitBtn.innerHTML;
                    } else {
                        submitBtn.innerHTML = state.defaultSubmitHtml;
                    }
                    submitBtn.disabled = true;
                    submitBtn.classList.add('opacity-50', 'cursor-not-allowed');
                }

                const container = document.getElementById(cfg.containerId);
                if (container) {
                    container.innerHTML = `
                        <div class="flex-1 flex flex-col items-center justify-center py-12 text-neutral-500 text-xs">
                            <i class="fa-solid fa-spinner fa-spin text-2xl text-neutral-600 mb-2"></i>
                            <p>Đang tải danh sách sản phẩm trong gói combo...</p>
                        </div>`;
                }

                fetch(`/gio-hang/api/combo/${comboId}`)
                    .then(res => res.json())
                    .then(combo => {
                        if (combo && combo.success === false) throw new Error(combo.message || 'Không thể tải gói combo!');
                        state.comboData = combo;
                        renderInitial(combo);
                    })
                    .catch(err => {
                        if (container) {
                            container.innerHTML = `<div class="p-6 text-rose-600 font-semibold text-xs text-center">Lỗi: ${escapeHtml(err.message || 'Không thể tải gói combo!')}</div>`;
                        }
                    });
            },

            close() {
                const modal = document.getElementById(cfg.modalId);
                if (modal) modal.classList.add('hidden');
                state.selectedSkuMap = {};
                state.skuInfoMap = {};
                state.comboData = null;
                state.selectedSpId = null;
                state.selectedColorKey = '';
            },

            selectProduct(spId) {
                state.selectedSpId = Number(spId);
                state.selectedColorKey = '';
                renderBody();
            },

            selectColor(colorKey) {
                state.selectedColorKey = String(colorKey || '');
                renderBody();
            },

            toggleSku(skuId) {
                const idNum = Number(skuId);
                const info = state.skuInfoMap[idNum];
                if (!info || !info.bt || !info.sp) return;
                const tonKho = Number(info.bt.soLuong) || 0;
                if (tonKho <= 0) return;

                const quyDinh = state.comboData ? (Number(state.comboData.soMonQuyDinh) || 3) : 3;
                const currentCount = state.selectedSkuMap[idNum] || 0;

                if (currentCount > 0) {
                    delete state.selectedSkuMap[idNum];
                    updateProgress();
                    renderBody();
                    return;
                }

                // Kiểm tra xem cùng sản phẩm đã có biến thể nào được chọn trước đó chưa
                const targetSpId = Number(info.sp.id);
                const existingSameSpIds = Object.keys(state.selectedSkuMap).filter(idStr => {
                    const existInfo = state.skuInfoMap[Number(idStr)];
                    return existInfo && existInfo.sp && Number(existInfo.sp.id) === targetSpId;
                });

                if (existingSameSpIds.length > 0) {
                    // Thay thế biến thể cũ bằng biến thể mới của cùng sản phẩm (chỉ giữ tối đa 1 biến thể / sản phẩm)
                    existingSameSpIds.forEach(idStr => {
                        delete state.selectedSkuMap[Number(idStr)];
                    });
                    state.selectedSkuMap[idNum] = 1;
                    toast(`Đã đổi phân loại cho [${info.sp.tenSanPham}] (mỗi sản phẩm chỉ chọn 1 biến thể).`, 'info');
                } else {
                    if (totalSelected() >= quyDinh) {
                        toast(`Gói combo chỉ cho phép chọn đúng ${quyDinh} sản phẩm khác nhau. Vui lòng bỏ bớt món đã chọn trước!`, 'warning');
                        return;
                    }
                    state.selectedSkuMap[idNum] = 1;
                }

                updateProgress();
                renderBody();
            },

            removeSku(skuId, event) {
                if (event) event.stopPropagation();
                delete state.selectedSkuMap[Number(skuId)];
                updateProgress();
                renderBody();
            },

            clearAll() {
                state.selectedSkuMap = {};
                updateProgress();
                renderBody();
            },

            submit() {
                const quyDinh = state.comboData ? (Number(state.comboData.soMonQuyDinh) || 3) : 3;
                const flatIds = flattenSelectedIds();
                if (!state.comboData || flatIds.length !== quyDinh) {
                    toast(`Vui lòng chọn đủ ${quyDinh} sản phẩm khác nhau!`, 'warning');
                    return;
                }

                const submitBtn = document.getElementById(cfg.submitBtnId);
                if (submitBtn) {
                    submitBtn.disabled = true;
                    submitBtn.innerHTML = `<i class="fa-solid fa-spinner fa-spin"></i> <span>Đang thêm vào giỏ...</span>`;
                }

                fetch('/gio-hang/them-combo', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'Accept': 'application/json'
                    },
                    body: JSON.stringify({
                        maComboId: state.comboData.id,
                        danhSachBienTheIds: flatIds,
                        soLuongCombo: 1
                    })
                })
                    .then(res => res.json())
                    .then(data => {
                        if (data.success) {
                            if (typeof cfg.onSuccess === 'function') {
                                cfg.onSuccess(data, inst);
                            }
                        } else {
                            toast('Lỗi: ' + (data.message || 'Không thể thêm gói combo!'), 'error');
                            restoreSubmitButton();
                        }
                    })
                    .catch(err => {
                        toast('Không thể kết nối đến máy chủ: ' + err, 'error');
                        restoreSubmitButton();
                    });
            }
        };

        REGISTRY[uid] = inst;

        function totalSelected() {
            return Object.values(state.selectedSkuMap).reduce((sum, c) => sum + (c || 0), 0);
        }

        function flattenSelectedIds() {
            return Object.keys(state.selectedSkuMap)
                .filter(k => state.selectedSkuMap[k] > 0)
                .map(Number);
        }

        function restoreSubmitButton() {
            const btn = document.getElementById(cfg.submitBtnId);
            if (!btn) return;
            if (state.defaultSubmitHtml) {
                btn.innerHTML = state.defaultSubmitHtml;
            }
            updateProgress();
        }

        function updateProgress() {
            const quyDinh = state.comboData ? (Number(state.comboData.soMonQuyDinh) || 3) : 3;
            const tong = totalSelected();

            const daChonEl = document.getElementById(cfg.daChonId);
            if (daChonEl) daChonEl.innerText = tong;

            const btn = document.getElementById(cfg.submitBtnId);
            const tienDoEl = document.getElementById(cfg.tienDoId);

            if (tong === quyDinh) {
                if (btn) {
                    btn.disabled = false;
                    btn.classList.remove('opacity-50', 'cursor-not-allowed');
                }
                if (tienDoEl) {
                    tienDoEl.innerHTML = `<span class="text-emerald-600 font-semibold"><i class="fa-solid fa-circle-check mr-1"></i>Đã chọn đủ ${quyDinh} sản phẩm</span>`;
                }
            } else {
                if (btn) {
                    btn.disabled = true;
                    btn.classList.add('opacity-50', 'cursor-not-allowed');
                }
                if (tienDoEl) {
                    tienDoEl.innerText = `Còn thiếu ${quyDinh - tong} sản phẩm nữa`;
                }
            }
        }

        function findSelectedInfoForProduct(sp) {
            const bts = layDsBienTheCuaSp(sp);
            for (const bt of bts) {
                if (state.selectedSkuMap[bt.id] > 0) {
                    return bt;
                }
            }
            return null;
        }

        function renderInitial(combo) {
            const tenEl = document.getElementById(cfg.tenId);
            const qdEl = document.getElementById(cfg.quyDinhId);
            const canEl = document.getElementById(cfg.canChonId);
            const giaEl = document.getElementById(cfg.giaId);

            if (tenEl) tenEl.innerText = combo.tenCombo || 'Gói Combo Tiết Kiệm';
            if (qdEl) qdEl.innerText = `Chọn đủ ${combo.soMonQuyDinh} sản phẩm khác nhau (mỗi sản phẩm chọn 1 màu & size)`;
            if (canEl) canEl.innerText = combo.soMonQuyDinh;
            if (giaEl) giaEl.innerText = dinhDangTien(combo.giaCombo);

            state.skuInfoMap = {};
            const dsSp = Array.isArray(combo.danhSachSanPham) ? combo.danhSachSanPham : [];
            dsSp.forEach(sp => {
                layDsBienTheCuaSp(sp).forEach(bt => {
                    state.skuInfoMap[Number(bt.id)] = { sp, bt };
                });
            });

            updateProgress();
            renderBody();
        }

        function buildSummaryStripHtml() {
            const entries = Object.entries(state.selectedSkuMap).filter(([, c]) => c > 0);
            if (entries.length === 0) return '';

            let chips = '';
            entries.forEach(([skuIdStr]) => {
                const info = state.skuInfoMap[Number(skuIdStr)];
                if (!info) return;
                const { sp, bt } = info;
                const sizeLabel = bt.tenKichThuoc || bt.maKichThuoc || 'Size';
                const mauLabel = bt.tenMauSac || 'Mặc định';
                chips += `
                    <span class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white border border-neutral-300 text-xs text-neutral-800">
                        <span class="w-2.5 h-2.5 rounded-full border border-black/15 shrink-0" style="background-color:${escapeHtml(bt.maMauHex || '#333')}"></span>
                        <span class="font-medium truncate max-w-[140px]">${escapeHtml(sp.tenSanPham || '')}</span>
                        <span class="text-neutral-500">${escapeHtml(mauLabel)} · ${escapeHtml(sizeLabel)}</span>
                        <button type="button"
                                onclick="window.SimplainComboPicker._get('${uid}').removeSku(${Number(skuIdStr)}, event)"
                                class="text-neutral-400 hover:text-rose-600 cursor-pointer ml-0.5" title="Bỏ món này">
                            <i class="fa-solid fa-xmark text-[11px]"></i>
                        </button>
                    </span>`;
            });

            return `
                <div class="px-5 py-2.5 bg-neutral-50 border-b border-neutral-200 flex items-center justify-between gap-3 shrink-0">
                    <div class="flex items-center gap-1.5 flex-wrap flex-1 min-w-0">
                        ${chips}
                    </div>
                    <button type="button"
                            onclick="window.SimplainComboPicker._get('${uid}').clearAll()"
                            class="text-xs font-medium text-neutral-500 hover:text-rose-600 shrink-0 cursor-pointer">
                        Bỏ hết
                    </button>
                </div>`;
        }

        function buildProductListHtml(dsSp) {
            let html = '';
            dsSp.forEach(sp => {
                const spId = Number(sp.id);
                const active = Number(state.selectedSpId) === spId;
                const gia = sp.giaThapNhat || sp.giaBanThapNhat || sp.giaCoBan || 0;
                const dsBt = layDsBienTheCuaSp(sp);
                const colorKeys = new Set(dsBt.map(layKeyMau));
                const pickedBt = findSelectedInfoForProduct(sp);

                html += `
                    <button type="button"
                            onclick="window.SimplainComboPicker._get('${uid}').selectProduct(${spId})"
                            class="w-full text-left px-4 py-3 flex items-center gap-3 transition cursor-pointer border-l-2 ${active ? 'bg-neutral-100/90 border-neutral-900' : 'bg-white hover:bg-neutral-50 border-transparent'}">
                        <img loading="lazy" decoding="async"
                             src="${escapeHtml(sp.anhDaiDienUrl || '/images/tam/san-pham.jpg')}"
                             alt=""
                             class="w-11 h-12 rounded object-cover border border-neutral-200 bg-neutral-100 shrink-0"
                             onerror="this.onerror=null;this.src='/images/tam/san-pham.jpg'">
                        <div class="min-w-0 flex-1">
                            <div class="text-xs sm:text-sm font-medium text-neutral-900 line-clamp-1">${escapeHtml(sp.tenSanPham || '')}</div>
                            <div class="text-xs text-neutral-500 mt-0.5 flex items-center gap-1.5 flex-wrap">
                                <span class="font-mono text-neutral-700">${dinhDangTien(gia)}</span>
                                <span>•</span>
                                <span>${colorKeys.size} màu</span>
                            </div>
                            ${pickedBt ? `
                            <div class="mt-1 inline-flex items-center gap-1 px-2 py-0.5 rounded bg-neutral-900 text-white text-[11px] font-medium">
                                <i class="fa-solid fa-check text-[10px]"></i>
                                <span>${escapeHtml(pickedBt.tenMauSac || 'Màu')} · ${escapeHtml(pickedBt.tenKichThuoc || pickedBt.maKichThuoc || 'Size')}</span>
                            </div>` : ''}
                        </div>
                        <div class="shrink-0 flex items-center gap-1.5">
                            <i class="fa-solid fa-chevron-right text-[11px] ${active ? 'text-neutral-900' : 'text-neutral-300'}"></i>
                        </div>
                    </button>`;
            });
            return html;
        }

        function buildRightPaneHtml(dsSp) {
            const sp = state.selectedSpId != null ? dsSp.find(x => Number(x.id) === Number(state.selectedSpId)) : null;
            if (!sp) {
                return `
                    <div class="h-full flex flex-col items-center justify-center text-center px-6 py-10 text-neutral-400">
                        <i class="fa-regular fa-hand-pointer text-2xl mb-2.5 text-neutral-300"></i>
                        <p class="text-sm font-medium text-neutral-600">Chọn một sản phẩm bên trái</p>
                        <p class="text-xs text-neutral-400 mt-1">Mỗi sản phẩm được chọn 1 màu sắc và 1 kích thước cho combo.</p>
                    </div>`;
            }

            const gia = sp.giaThapNhat || sp.giaBanThapNhat || sp.giaCoBan || 0;
            const dsBt = layDsBienTheCuaSp(sp);
            dsBt.sort((a, b) => {
                const mCmp = String(a.tenMauSac || '').localeCompare(String(b.tenMauSac || ''), 'vi');
                if (mCmp !== 0) return mCmp;
                return thuTuSize(a.tenKichThuoc || a.maKichThuoc) - thuTuSize(b.tenKichThuoc || b.maKichThuoc);
            });

            // Gom nhóm theo màu
            const mauMap = new Map();
            dsBt.forEach(bt => {
                const key = layKeyMau(bt);
                if (!mauMap.has(key)) {
                    mauMap.set(key, {
                        key,
                        ten: bt.tenMauSac || 'Mặc định',
                        hex: bt.maMauHex || '#333333',
                        bienThes: [],
                        tongTon: 0,
                        hasPicked: false
                    });
                }
                const g = mauMap.get(key);
                g.bienThes.push(bt);
                g.tongTon += (Number(bt.soLuong) || 0);
                if (state.selectedSkuMap[bt.id] > 0) g.hasPicked = true;
            });

            if (mauMap.size === 0) {
                return `
                    <div class="p-5 text-center text-xs text-neutral-500">
                        Sản phẩm này hiện chưa có phân loại màu sắc / kích thước khả dụng.
                    </div>`;
            }

            let colorChipsHtml = '';
            mauMap.forEach(m => {
                const isSelected = state.selectedColorKey === m.key;
                const hetMau = m.tongTon <= 0;
                colorChipsHtml += `
                    <button type="button"
                            data-color-key="${escapeHtml(m.key)}"
                            onclick="window.SimplainComboPicker._get('${uid}').selectColor(this.getAttribute('data-color-key'))"
                            class="px-3 py-1.5 rounded-lg border text-xs font-medium inline-flex items-center gap-2 transition cursor-pointer ${isSelected ? 'bg-neutral-900 text-white border-neutral-900' : 'bg-white text-neutral-800 border-neutral-300 hover:border-neutral-900'} ${hetMau ? 'opacity-50' : ''}">
                        <span class="w-3.5 h-3.5 rounded-full border border-black/20 shrink-0" style="background-color:${escapeHtml(m.hex)}"></span>
                        <span>${escapeHtml(m.ten)}</span>
                        ${m.hasPicked ? `<i class="fa-solid fa-check text-[10px]"></i>` : ''}
                    </button>`;
            });

            const mauGroup = state.selectedColorKey ? mauMap.get(state.selectedColorKey) : null;
            let sizeSectionHtml;
            if (!mauGroup) {
                sizeSectionHtml = `
                    <div class="py-8 text-center text-xs text-neutral-400 border border-dashed border-neutral-200 rounded-lg bg-neutral-50/60">
                        Chọn một màu sắc ở bước trên để chọn kích thước (Size).
                    </div>`;
            } else {
                let tiles = '';
                mauGroup.bienThes.forEach(bt => {
                    const ton = Number(bt.soLuong) || 0;
                    const hetHang = ton <= 0;
                    const selected = (state.selectedSkuMap[bt.id] || 0) > 0;
                    const sizeLabel = bt.tenKichThuoc || bt.maKichThuoc || 'FS';

                    tiles += `
                        <div onclick="window.SimplainComboPicker._get('${uid}').toggleSku(${bt.id})"
                             class="p-3 rounded-lg border flex items-center justify-between gap-2 transition select-none ${hetHang ? 'bg-neutral-50 border-neutral-200 opacity-45 cursor-not-allowed' : (selected ? 'bg-neutral-900 text-white border-neutral-900 cursor-pointer' : 'bg-white border-neutral-200 hover:border-neutral-600 cursor-pointer')}">
                            <div class="min-w-0">
                                <div class="text-sm font-semibold ${selected ? 'text-white' : 'text-neutral-900'}">${escapeHtml(sizeLabel)}</div>
                                <div class="text-[11px] font-mono ${selected ? 'text-neutral-300' : (hetHang ? 'text-rose-600' : 'text-emerald-700')}">
                                    ${hetHang ? 'Hết hàng' : 'Còn ' + ton}
                                </div>
                            </div>
                            ${selected
                                ? `<span class="text-xs font-semibold text-white inline-flex items-center gap-1 shrink-0"><i class="fa-solid fa-check"></i><span>Đã chọn</span></span>`
                                : (!hetHang ? `<span class="text-xs font-medium text-neutral-500 shrink-0">+ Chọn</span>` : '')}
                        </div>`;
                });

                sizeSectionHtml = `<div class="grid grid-cols-2 sm:grid-cols-3 gap-2.5">${tiles}</div>`;
            }

            return `
                <div class="p-4 sm:p-5 space-y-4">
                    <!-- Thông tin sản phẩm đang xem -->
                    <div class="flex items-center gap-3 pb-3 border-b border-neutral-200">
                        <img src="${escapeHtml(sp.anhDaiDienUrl || '/images/tam/san-pham.jpg')}" alt=""
                             class="w-12 h-14 rounded object-cover border border-neutral-200 bg-neutral-100 shrink-0"
                             onerror="this.onerror=null;this.src='/images/tam/san-pham.jpg'">
                        <div class="min-w-0 flex-1">
                            <h4 class="text-sm font-semibold text-neutral-900">${escapeHtml(sp.tenSanPham || '')}</h4>
                            <div class="text-xs text-neutral-500 font-mono mt-0.5">Giá lẻ: ${dinhDangTien(gia)} • Tối đa 1 biến thể/sản phẩm</div>
                        </div>
                    </div>

                    <!-- Bước 2: Chọn màu sắc -->
                    <div class="space-y-2">
                        <div class="text-xs font-semibold uppercase tracking-wide text-neutral-500">2. Chọn màu sắc (${mauMap.size} màu)</div>
                        <div class="flex flex-wrap gap-2">${colorChipsHtml}</div>
                    </div>

                    <!-- Bước 3: Chọn kích thước của màu -->
                    <div class="space-y-2">
                        <div class="text-xs font-semibold uppercase tracking-wide text-neutral-500">
                            ${mauGroup ? `3. Chọn kích thước — Màu ${escapeHtml(mauGroup.ten)}` : '3. Chọn kích thước'}
                        </div>
                        ${sizeSectionHtml}
                    </div>
                </div>`;
        }

        function renderBody() {
            const container = document.getElementById(cfg.containerId);
            if (!container || !state.comboData) return;

            const dsSp = Array.isArray(state.comboData.danhSachSanPham) ? state.comboData.danhSachSanPham : [];
            if (dsSp.length === 0) {
                container.innerHTML = `<p class="text-neutral-500 text-xs text-center py-8">Chưa có sản phẩm nào được áp dụng cho gói combo này.</p>`;
                return;
            }

            container.innerHTML = `
                ${buildSummaryStripHtml()}
                <div class="flex-1 min-h-0 flex flex-col md:flex-row divide-y md:divide-y-0 md:divide-x divide-neutral-200 overflow-hidden">
                    <!-- Cột trái: Bước 1 - Sản phẩm chung -->
                    <div class="w-full md:w-[310px] shrink-0 min-h-0 max-h-[38%] md:max-h-none flex flex-col bg-white">
                        <div class="px-4 py-2 bg-neutral-50 border-b border-neutral-200 text-[11px] font-semibold uppercase tracking-wide text-neutral-500 shrink-0">
                            1. Sản phẩm áp dụng (${dsSp.length})
                        </div>
                        <div class="flex-1 min-h-0 overflow-y-auto divide-y divide-neutral-100">
                            ${buildProductListHtml(dsSp)}
                        </div>
                    </div>

                    <!-- Cột phải: Bước 2 (Màu sắc) & Bước 3 (Size) -->
                    <div class="flex-1 min-w-0 min-h-0 overflow-y-auto bg-white">
                        ${buildRightPaneHtml(dsSp)}
                    </div>
                </div>`;
        }

        return inst;
    }

    global.SimplainComboPicker = {
        create,
        _get(uid) {
            return REGISTRY[uid];
        }
    };
})(window);
