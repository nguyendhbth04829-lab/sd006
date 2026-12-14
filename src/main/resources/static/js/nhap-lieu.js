/**
 * SIMPLAIN - XỬ LÝ Ô NHẬP LIỆU DÙNG CHUNG (admin + khách hàng)
 *
 * 1. Ấn Enter trong ô nhập KHÔNG tự gửi form (thêm/sửa/xác nhận...).
 *    Ngoại lệ: form tìm kiếm/lọc (method GET) và form đăng nhập/đăng ký (có ô mật khẩu) vẫn gửi bằng Enter;
 *    textarea vẫn xuống dòng;
 *    ô có thuộc tính data-cho-phep-enter vẫn gửi form như cũ.
 * 2. Ô nhập số (type="number" số nguyên, hoặc có data-so) khi ấn Enter tự định dạng
 *    phân cách hàng nghìn bằng dấu chấm: 1500000 -> 1.500.000.
 *    Dấu chấm chỉ để hiển thị: JS đọc input.value, FormData và khi gửi form đều nhận số gốc (1500000).
 */

// Chuyển trang mượt (View Transitions) bị trình duyệt bỏ qua khi trang đổi quá nhanh (redirect, gửi form,
// trang đích không bật hiệu ứng): đó là chuyện bình thường, không phải lỗi. Bắt các promise đó để console
// không báo "AbortError: Transition was skipped" / "InvalidStateError ... already revealed".
(function () {
    function nuotLoi(e) {
        var vt = e && e.viewTransition;
        if (!vt) return;
        ['ready', 'finished', 'updateCallbackDone'].forEach(function (k) {
            if (vt[k] && typeof vt[k].catch === 'function') vt[k].catch(function () { });
        });
    }
    window.addEventListener('pageswap', nuotLoi);
    window.addEventListener('pagereveal', nuotLoi);
})();

(function () {
    'use strict';
    if (window.__simplainNhapLieu) return;
    window.__simplainNhapLieu = true;

    var moTaValue = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');

    function giaTriGoc(el) { return moTaValue.get.call(el); }
    function datGiaTriGoc(el, v) { moTaValue.set.call(el, v); }

    // "1.500.000" -> "1500000"; chuỗi khác giữ nguyên
    function boDauCham(v) {
        var s = String(v == null ? '' : v).trim();
        if (/^-?\d{1,3}(\.\d{3})+$/.test(s)) return s.replace(/\./g, '');
        return s;
    }

    function dinhDang(soNguyen) {
        var s = String(soNguyen);
        var am = s.charAt(0) === '-';
        if (am) s = s.slice(1);
        s = s.replace(/^0+(?=\d)/, '');
        return (am ? '-' : '') + s.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    }

    function laStepSoNguyen(el) {
        var step = el.getAttribute('step');
        if (!step) return true;
        if (step === 'any') return false;
        var n = Number(step);
        return Number.isFinite(n) && n >= 1 && Math.floor(n) === n;
    }

    // Ô được định dạng: ô số nguyên, hoặc ô văn bản đánh dấu data-so
    function laOSo(el) {
        if (!(el instanceof HTMLInputElement)) return false;
        if (el.hasAttribute('data-khong-dinh-dang')) return false;
        if (el.dataset.daDinhDangSo === '1') return true;
        if (el.type === 'number') return laStepSoNguyen(el);
        return el.hasAttribute('data-so');
    }

    function kiemTraGioiHan(el) {
        var raw = boDauCham(giaTriGoc(el));
        var thongBao = '';
        if (raw !== '' && !/^-?\d+$/.test(raw)) {
            thongBao = 'Vui lòng nhập số hợp lệ.';
        } else if (raw !== '') {
            var n = Number(raw);
            var min = el.getAttribute('min'), max = el.getAttribute('max');
            if (min !== null && min !== '' && n < Number(min)) thongBao = 'Giá trị tối thiểu là ' + dinhDang(min) + '.';
            else if (max !== null && max !== '' && n > Number(max)) thongBao = 'Giá trị tối đa là ' + dinhDang(max) + '.';
        }
        el.setCustomValidity(thongBao);
    }

    /**
     * Chuyển ô type="number" sang ô văn bản (type number không hiển thị được dấu chấm),
     * và cho input.value luôn trả về số gốc không dấu chấm để các đoạn JS tính toán cũ không bị sai.
     */
    function chuanBiOSo(el) {
        if (el.dataset.daDinhDangSo === '1') return;
        el.dataset.daDinhDangSo = '1';
        if (el.type === 'number') {
            var v = giaTriGoc(el);
            el.type = 'text';
            el.setAttribute('inputmode', 'numeric');
            datGiaTriGoc(el, v);
        }
        Object.defineProperty(el, 'value', {
            configurable: true,
            get: function () { return boDauCham(giaTriGoc(this)); },
            set: function (v) { datGiaTriGoc(this, v); }
        });
        // Chỉ cho gõ chữ số, dấu chấm, dấu trừ ở đầu
        el.addEventListener('input', function () {
            var cu = giaTriGoc(el);
            var moi = cu.replace(/[^\d.\-]/g, '').replace(/(?!^)-/g, '');
            if (moi !== cu) datGiaTriGoc(el, moi);
            kiemTraGioiHan(el);
        });
    }

    function dinhDangO(el) {
        chuanBiOSo(el);
        var raw = boDauCham(giaTriGoc(el)).replace(/\./g, '');
        if (/^-?\d+$/.test(raw)) datGiaTriGoc(el, dinhDang(raw));
        kiemTraGioiHan(el);
    }

    // Form tìm kiếm/lọc (GET) và form đăng nhập/đăng ký (có ô mật khẩu) vẫn gửi bằng Enter như thường
    function laFormTimKiem(form) {
        if (!form) return false;
        var method = (form.getAttribute('method') || 'get').toLowerCase();
        if (method === 'get') return true;
        return !!form.querySelector('input[type="password"]');
    }

    // Bắt ở pha bubble trên document: các xử lý Enter riêng của từng trang (quét mã, áp voucher...) vẫn chạy trước
    document.addEventListener('keydown', function (e) {
        if (e.key !== 'Enter' || e.isComposing) return;
        var el = e.target;
        if (!(el instanceof HTMLInputElement)) return;
        var loai = (el.type || '').toLowerCase();
        if (['button', 'submit', 'reset', 'checkbox', 'radio', 'file', 'image'].indexOf(loai) >= 0) return;

        if (laOSo(el)) dinhDangO(el);

        if (el.hasAttribute('data-cho-phep-enter')) return;
        if (laFormTimKiem(el.form)) return;
        e.preventDefault();
    });

    // Gửi form bình thường: trả số gốc trước khi trình duyệt đóng gói dữ liệu
    document.addEventListener('submit', function (e) {
        var form = e.target;
        if (!(form instanceof HTMLFormElement)) return;
        form.querySelectorAll('input[data-da-dinh-dang-so="1"]').forEach(function (el) {
            datGiaTriGoc(el, boDauCham(giaTriGoc(el)));
        });
    }, true);

    // form.submit() gọi từ JS không phát sự kiện submit: bỏ dấu chấm trước khi gửi
    var submitGoc = HTMLFormElement.prototype.submit;
    HTMLFormElement.prototype.submit = function () {
        this.querySelectorAll('input[data-da-dinh-dang-so="1"]').forEach(function (el) {
            datGiaTriGoc(el, boDauCham(giaTriGoc(el)));
        });
        return submitGoc.apply(this, arguments);
    };

    // new FormData(form) trong các đoạn fetch: thay giá trị có dấu chấm bằng số gốc
    document.addEventListener('formdata', function (e) {
        var form = e.target;
        if (!(form instanceof HTMLFormElement) || !e.formData) return;
        form.querySelectorAll('input[data-da-dinh-dang-so="1"]').forEach(function (el) {
            if (el.name && e.formData.has(el.name)) e.formData.set(el.name, boDauCham(giaTriGoc(el)));
        });
    }, true);

    window.simplainBoDauChamSo = boDauCham;
    window.simplainDinhDangSo = dinhDang;
})();
