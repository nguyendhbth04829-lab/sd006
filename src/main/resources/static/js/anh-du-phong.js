/*
 * Ảnh dự phòng cho trang khách: ảnh sản phẩm (object-cover) lỗi thì thay bằng ảnh tạm,
 * ảnh khác (logo cổng thanh toán, avatar...) lỗi thì ẩn để không lộ chữ alt / biểu tượng ảnh vỡ.
 */
(function () {
    if (window.__anhDuPhong) return;
    window.__anhDuPhong = true;
    var ANH_TAM = '/images/tam/san-pham.jpg';

    function xuLy(img) {
        if (!img || img.tagName !== 'IMG' || img.dataset.duPhong === '1') return;
        var rawSrc = img.getAttribute('src');
        if (!rawSrc || !rawSrc.trim()) return;
        img.dataset.duPhong = '1';
        if (img.classList.contains('object-cover') && rawSrc !== ANH_TAM) {
            img.src = ANH_TAM;
        } else {
            img.style.visibility = 'hidden';
        }
    }
    document.addEventListener('error', function (e) { xuLy(e.target); }, true);
    document.addEventListener('load', function (e) {
        var img = e.target;
        if (img && img.tagName === 'IMG' && img.naturalWidth > 0) {
            if (img.style.visibility === 'hidden') img.style.visibility = '';
            delete img.dataset.duPhong;
        }
    }, true);
    function quetAnhDaLoi() {
        document.querySelectorAll('img').forEach(function (img) {
            if (img.complete && img.naturalWidth === 0 && img.getAttribute('src')) xuLy(img);
        });
    }
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', quetAnhDaLoi);
    else quetAnhDaLoi();
    window.addEventListener('load', quetAnhDaLoi);
})();
