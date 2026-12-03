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
        img.dataset.duPhong = '1';
        if (img.classList.contains('object-cover') && img.getAttribute('src') !== ANH_TAM) {
            img.src = ANH_TAM;
        } else {
            img.style.visibility = 'hidden';
        }
    }
    document.addEventListener('error', function (e) { xuLy(e.target); }, true);
    function quetAnhDaLoi() {
        document.querySelectorAll('img').forEach(function (img) {
            if (img.complete && img.naturalWidth === 0 && img.getAttribute('src')) xuLy(img);
        });
    }
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', quetAnhDaLoi);
    else quetAnhDaLoi();
    window.addEventListener('load', quetAnhDaLoi);
})();
