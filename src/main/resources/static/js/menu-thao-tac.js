/*
 * Menu "..." (thẻ <details>) trong cột Thao tác của bảng admin.
 * Cột Thao tác dính mép phải (sticky) và bảng có cuộn ngang nên menu xổ ra bị cắt / bị hàng dưới đè.
 * Khi mở: tạm chuyển menu ra cuối <body> (thoát khỏi lớp xếp chồng của ô sticky) và đặt position: fixed
 * theo vị trí nút, tự lật lên khi gần đáy màn hình. Khi đóng: trả menu về chỗ cũ trong <details>.
 * Đóng khi bấm ra ngoài, bấm một mục, nhấn Esc, cuộn hoặc đổi kích thước cửa sổ. Mỗi lúc chỉ mở 1 menu.
 */
(function () {
    if (window.__menuThaoTac) return;
    window.__menuThaoTac = true;

    var dangMo = null; // { d, menu, cho }

    function menuCua(d) {
        if (dangMo && dangMo.d === d) return dangMo.menu;
        return d.querySelector(':scope > :not(summary)');
    }

    function datViTri(d) {
        var menu = menuCua(d), nut = d.querySelector(':scope > summary');
        if (!menu || !nut) return;
        if (!dangMo || dangMo.d !== d) {
            var cho = document.createComment('menu-thao-tac');
            menu.parentNode.insertBefore(cho, menu);
            document.body.appendChild(menu);
            dangMo = { d: d, menu: menu, cho: cho };
        }
        menu.style.position = 'fixed';
        menu.style.zIndex = '70';
        menu.style.marginTop = '0';
        menu.style.right = 'auto';
        menu.style.maxHeight = (window.innerHeight - 16) + 'px';
        menu.style.overflowY = 'auto';
        var r = nut.getBoundingClientRect();
        var w = menu.offsetWidth, h = menu.offsetHeight;
        var left = Math.min(Math.max(8, r.right - w), window.innerWidth - w - 8);
        var top = r.bottom + 4;
        if (top + h > window.innerHeight - 8 && r.top - h - 4 >= 8) top = r.top - h - 4; // gần đáy: lật lên
        menu.style.left = left + 'px';
        menu.style.top = Math.max(8, top) + 'px';
    }

    function boViTri(d) {
        if (!dangMo || dangMo.d !== d) return;
        var menu = dangMo.menu;
        ['position', 'zIndex', 'marginTop', 'right', 'left', 'top', 'maxHeight', 'overflowY'].forEach(function (k) { menu.style[k] = ''; });
        if (dangMo.cho.parentNode) dangMo.cho.parentNode.replaceChild(menu, dangMo.cho);
        dangMo = null;
    }

    function dongTatCa(tru) {
        document.querySelectorAll('td details[open]').forEach(function (d) { if (d !== tru) d.open = false; });
    }

    document.addEventListener('toggle', function (e) {
        var d = e.target;
        if (!d || d.tagName !== 'DETAILS' || !d.closest('td')) return;
        if (d.open) { dongTatCa(d); datViTri(d); }
        else boViTri(d);
    }, true);

    document.addEventListener('click', function (e) {
        var mo = document.querySelectorAll('td details[open]');
        if (!mo.length) return;
        mo.forEach(function (d) {
            var menu = menuCua(d);
            var trongMenu = menu && menu.contains(e.target);
            if (trongMenu) { if (e.target.closest('a, button')) d.open = false; } // bấm một mục
            else if (!d.contains(e.target)) d.open = false;
        });
    });
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') dongTatCa(null);
    });
    // Cuộn trang / cuộn ngang bảng: đóng cho khỏi lệch vị trí (trừ khi cuộn bên trong chính menu)
    window.addEventListener('scroll', function (e) {
        if (dangMo && e.target && e.target.nodeType === 1 && dangMo.menu.contains(e.target)) return;
        dongTatCa(null);
    }, true);
    window.addEventListener('resize', function () { dongTatCa(null); });
})();
