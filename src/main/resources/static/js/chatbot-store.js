(function () {
    'use strict';

    var STORAGE_KEY = 'simplain_storefront_chatbot_v1';
    var MAX_HISTORY = 12;

    var root = document.getElementById('simplainChatbotRoot');
    if (!root) return;

    var toggleBtn = document.getElementById('simplainChatbotToggle');
    var panel = document.getElementById('simplainChatbotPanel');
    var closeBtn = document.getElementById('simplainChatbotClose');
    var resetBtn = document.getElementById('simplainChatbotReset');
    var messagesEl = document.getElementById('simplainChatbotMessages');
    var quickEl = document.getElementById('simplainChatbotQuickReplies');
    var form = document.getElementById('simplainChatbotForm');
    var input = document.getElementById('simplainChatbotInput');
    var sendBtn = document.getElementById('simplainChatbotSend');

    var isSending = false;
    var initialized = false;
    var state = loadState();

    function loadState() {
        try {
            var raw = sessionStorage.getItem(STORAGE_KEY);
            if (raw) {
                var parsed = JSON.parse(raw);
                if (parsed && Array.isArray(parsed.entries)) {
                    return {
                        open: Boolean(parsed.open),
                        entries: parsed.entries.slice(-MAX_HISTORY)
                    };
                }
            }
        } catch (e) {}
        return { open: false, entries: [] };
    }

    function saveState() {
        try {
            sessionStorage.setItem(STORAGE_KEY, JSON.stringify({
                open: state.open,
                entries: state.entries.slice(-MAX_HISTORY)
            }));
        } catch (e) {}
    }

    function safeInternalUrl(url) {
        if (typeof url !== 'string') return null;
        var trimmed = url.trim();
        if (trimmed.startsWith('/') && !trimmed.startsWith('//')) {
            return trimmed;
        }
        return null;
    }

    function stripMarkdownForDisplay(text) {
        if (!text) return '';
        return String(text)
            .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '$1')
            .replace(/\*\*([^*]+)\*\*/g, '$1')
            .replace(/__([^_]+)__/g, '$1')
            .replace(/`([^`]+)`/g, '$1')
            .replace(/^[ \t]*#{1,6}[ \t]+/gm, '')
            .replace(/^[ \t]*[*-][ \t]+/gm, '• ')
            .trim();
    }

    function setOpen(open) {
        state.open = Boolean(open);
        panel.classList.toggle('hidden', !state.open);
        toggleBtn.classList.toggle('hidden', state.open);
        toggleBtn.setAttribute('aria-expanded', state.open ? 'true' : 'false');
        saveState();
        if (state.open) {
            ensureInitialized();
            scrollToBottom();
            setTimeout(function () { input.focus(); }, 40);
        }
    }

    function scrollToBottom() {
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    function ensureInitialized() {
        if (initialized) return;
        initialized = true;
        if (state.entries.length > 0) {
            renderAll();
            return;
        }
        fetchInitialGreeting();
    }

    function fetchInitialGreeting() {
        if (document.getElementById('bannerTaiKhoanBiKhoaHanChe')) {
            appendAssistantEntry({
                reply: 'Tài khoản của bạn đang ở chế độ hạn chế hậu mãi. Bạn có thể theo dõi đơn hàng hiện có hoặc liên hệ Hotline 1900 272 737.',
                quickReplies: ['Kiểm tra đơn hàng', 'Chính sách đổi trả 7 ngày'],
                actionLinks: [{ label: 'Đơn hàng của tôi', url: '/khach-hang/don-hang' }],
                hotline: '1900 272 737'
            });
            return;
        }
        fetch('/api/chatbot/goi-y', { headers: { 'Accept': 'application/json' } })
            .then(function (res) { return res.ok ? res.json() : null; })
            .then(function (data) {
                if (data && data.reply) {
                    appendAssistantEntry(data);
                } else {
                    appendDefaultGreeting();
                }
            })
            .catch(appendDefaultGreeting);
    }

    function appendDefaultGreeting() {
        appendAssistantEntry({
            reply: 'Xin chào! Bạn cần tìm sản phẩm, tư vấn size, phí vận chuyển hay kiểm tra đơn hàng?',
            quickReplies: [
                'Tìm áo polo dưới 350k',
                'Tư vấn chọn size',
                'Phí vận chuyển',
                'Mã giảm giá hôm nay',
                'Kiểm tra đơn hàng'
            ]
        });
    }

    function appendUserEntry(text) {
        state.entries.push({ role: 'user', reply: text });
        state.entries = state.entries.slice(-MAX_HISTORY);
        saveState();
        renderAll();
    }

    function appendAssistantEntry(data) {
        state.entries.push({
            role: 'assistant',
            reply: data.reply || '',
            products: Array.isArray(data.products) ? data.products : [],
            vouchers: Array.isArray(data.vouchers) ? data.vouchers : [],
            orderSummary: data.orderSummary || null,
            actionLinks: Array.isArray(data.actionLinks) ? data.actionLinks : [],
            quickReplies: Array.isArray(data.quickReplies) ? data.quickReplies : [],
            handoffRecommended: Boolean(data.handoffRecommended),
            hotline: data.hotline || '1900 272 737'
        });
        state.entries = state.entries.slice(-MAX_HISTORY);
        saveState();
        renderAll();
    }

    function renderAll() {
        messagesEl.textContent = '';
        var latestQuickReplies = [];
        state.entries.forEach(function (entry) {
            if (entry.role === 'user') {
                messagesEl.appendChild(createUserBubble(entry.reply));
            } else {
                messagesEl.appendChild(createAssistantBubble(entry));
                if (Array.isArray(entry.quickReplies) && entry.quickReplies.length > 0) {
                    latestQuickReplies = entry.quickReplies;
                }
            }
        });
        renderQuickReplies(latestQuickReplies);
        scrollToBottom();
    }

    function createUserBubble(text) {
        var wrap = document.createElement('div');
        wrap.className = 'flex justify-end';
        var bubble = document.createElement('div');
        bubble.className = 'max-w-[85%] bg-[#2F4A3A] text-white px-3 py-2 text-sm whitespace-pre-line break-words';
        bubble.textContent = text;
        wrap.appendChild(bubble);
        return wrap;
    }

    function createAssistantBubble(entry) {
        var wrap = document.createElement('div');
        wrap.className = 'flex flex-col items-start gap-2';

        var card = document.createElement('div');
        card.className = 'max-w-[92%] bg-white border border-neutral-200 px-3 py-2.5 text-neutral-900 space-y-2.5';

        var textEl = document.createElement('div');
        textEl.className = 'text-sm whitespace-pre-line break-words';
        textEl.textContent = stripMarkdownForDisplay(entry.reply);
        card.appendChild(textEl);

        if (entry.products && entry.products.length > 0) {
            card.appendChild(createProductList(entry.products));
        }

        if (entry.vouchers && entry.vouchers.length > 0) {
            card.appendChild(createVoucherList(entry.vouchers));
        }

        if (entry.orderSummary) {
            card.appendChild(createOrderSummaryBox(entry.orderSummary));
        }

        if (entry.handoffRecommended || (entry.actionLinks && entry.actionLinks.length > 0)) {
            card.appendChild(createActionsRow(entry));
        }

        wrap.appendChild(card);
        return wrap;
    }

    function createProductList(products) {
        var list = document.createElement('div');
        list.className = 'space-y-2 pt-1';
        products.forEach(function (p) {
            var href = safeInternalUrl(p.url);
            if (!href) return;
            var link = document.createElement('a');
            link.href = href;
            link.className = 'flex items-center gap-2.5 p-2 border border-neutral-200 bg-neutral-50 hover:border-[#2F4A3A] transition no-underline text-neutral-900';
            link.addEventListener('click', function () {
                state.open = false;
                saveState();
            });

            var img = document.createElement('img');
            img.src = safeInternalUrl(p.imageUrl) || '/images/tam/san-pham.jpg';
            img.alt = p.name || 'Sản phẩm Simplain';
            img.className = 'w-12 h-14 object-cover bg-white border border-neutral-200 shrink-0';
            img.onerror = function () {
                img.onerror = null;
                img.src = '/images/tam/san-pham.jpg';
            };
            link.appendChild(img);

            var info = document.createElement('div');
            info.className = 'min-w-0 flex-1';
            var title = document.createElement('div');
            title.className = 'text-xs font-semibold text-neutral-900 truncate';
            title.textContent = p.name || '';
            info.appendChild(title);

            var priceRow = document.createElement('div');
            priceRow.className = 'text-xs font-semibold text-[#2F4A3A] price mt-0.5';
            priceRow.textContent = p.flashSalePriceText
                ? ('Flash Sale ' + p.flashSalePriceText + ' (Gốc ' + p.priceText + ')')
                : (p.priceText || '');
            info.appendChild(priceRow);

            var meta = document.createElement('div');
            meta.className = 'text-xs text-neutral-500 truncate';
            var sizeHint = Array.isArray(p.availableSizes) && p.availableSizes.length > 0
                ? ' • Size: ' + p.availableSizes.slice(0, 4).join(', ')
                : '';
            meta.textContent = (p.categoryName ? p.categoryName + ' • ' : '') + (p.inStock ? 'Còn hàng' : 'Hết hàng') + sizeHint;
            info.appendChild(meta);

            link.appendChild(info);
            list.appendChild(link);
        });
        return list;
    }

    function createVoucherList(vouchers) {
        var list = document.createElement('div');
        list.className = 'space-y-1.5 pt-1';
        vouchers.forEach(function (v) {
            var box = document.createElement('div');
            box.className = 'p-2 border border-neutral-200 bg-neutral-50 text-xs space-y-0.5';

            var head = document.createElement('div');
            head.className = 'flex items-center justify-between gap-2';
            var code = document.createElement('span');
            code.className = 'font-mono font-semibold text-[#2F4A3A]';
            code.textContent = v.code || '';
            head.appendChild(code);

            var exp = document.createElement('span');
            exp.className = 'text-neutral-500';
            exp.textContent = v.expiryText ? ('HSD: ' + v.expiryText) : '';
            head.appendChild(exp);
            box.appendChild(head);

            var cond = document.createElement('div');
            cond.className = 'text-neutral-700';
            cond.textContent = v.conditionText || v.title || '';
            box.appendChild(cond);

            list.appendChild(box);
        });
        return list;
    }

    function createOrderSummaryBox(order) {
        var box = document.createElement('div');
        box.className = 'p-2.5 border border-neutral-200 bg-neutral-50 text-xs space-y-1';

        var line1 = document.createElement('div');
        line1.className = 'font-semibold text-neutral-900 flex items-center justify-between gap-2';
        var code = document.createElement('span');
        code.className = 'font-mono';
        code.textContent = '#' + (order.orderCode || '');
        line1.appendChild(code);
        var st = document.createElement('span');
        st.className = 'text-[#2F4A3A]';
        st.textContent = order.statusLabel || '';
        line1.appendChild(st);
        box.appendChild(line1);

        var line2 = document.createElement('div');
        line2.className = 'text-neutral-700';
        line2.textContent = (order.paymentStatus || '') + (order.totalAmountText ? ' • ' + order.totalAmountText : '');
        box.appendChild(line2);

        return box;
    }

    function createActionsRow(entry) {
        var row = document.createElement('div');
        row.className = 'flex flex-wrap gap-1.5 pt-1';
        if (entry.actionLinks) {
            entry.actionLinks.forEach(function (act) {
                var href = safeInternalUrl(act.url);
                if (!href) return;
                var a = document.createElement('a');
                a.href = href;
                a.className = 'inline-flex items-center px-2.5 py-1 border border-neutral-300 bg-white hover:border-[#2F4A3A] text-xs font-medium text-neutral-900 transition no-underline';
                a.textContent = act.label || 'Xem chi tiết';
                a.addEventListener('click', function () {
                    state.open = false;
                    saveState();
                });
                row.appendChild(a);
            });
        }
        if (entry.handoffRecommended && entry.hotline) {
            var tel = document.createElement('a');
            tel.href = 'tel:' + String(entry.hotline).replace(/\s+/g, '');
            tel.className = 'inline-flex items-center px-2.5 py-1 bg-[#2F4A3A] text-white text-xs font-medium no-underline';
            tel.textContent = 'Gọi ' + entry.hotline;
            row.appendChild(tel);
        }
        return row;
    }

    function renderQuickReplies(items) {
        quickEl.textContent = '';
        if (!items || items.length === 0) {
            quickEl.classList.add('hidden');
            return;
        }
        quickEl.classList.remove('hidden');
        items.forEach(function (label) {
            var btn = document.createElement('button');
            btn.type = 'button';
            btn.className = 'px-2.5 py-1 bg-neutral-100 hover:bg-[#E6ECE8] border border-neutral-200 text-xs text-neutral-800 transition cursor-pointer';
            btn.textContent = label;
            btn.addEventListener('click', function () {
                sendMessage(label);
            });
            quickEl.appendChild(btn);
        });
    }

    function buildHistoryPayload() {
        return state.entries
            .filter(function (e) { return e && e.reply && (e.role === 'user' || e.role === 'assistant'); })
            .slice(-6)
            .map(function (e) { return { role: e.role, content: String(e.reply).slice(0, 600) }; });
    }

    function showTypingIndicator() {
        var wrap = document.createElement('div');
        wrap.id = 'simplainChatbotTyping';
        wrap.className = 'flex justify-start';
        var box = document.createElement('div');
        box.className = 'bg-white border border-neutral-200 px-3 py-2 text-xs text-neutral-500';
        box.textContent = 'Trợ lý đang kiểm tra dữ liệu...';
        wrap.appendChild(box);
        messagesEl.appendChild(wrap);
        scrollToBottom();
    }

    function removeTypingIndicator() {
        var el = document.getElementById('simplainChatbotTyping');
        if (el && el.parentNode) {
            el.parentNode.removeChild(el);
        }
    }

    function detectCurrentProductId() {
        var m = window.location.pathname.match(/\/(?:cua-hang\/)?san-pham\/(\d+)/);
        return m ? parseInt(m[1], 10) : null;
    }

    function sendMessage(rawText) {
        var text = (rawText || '').trim();
        if (!text || isSending) return;

        var historyPayload = buildHistoryPayload();
        appendUserEntry(text);
        input.value = '';
        isSending = true;
        sendBtn.disabled = true;
        showTypingIndicator();

        fetch('/api/chatbot/hoi', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({
                message: text,
                pageUrl: window.location.pathname + window.location.search,
                productId: detectCurrentProductId(),
                history: historyPayload
            })
        })
            .then(function (res) {
                return res.json().catch(function () { return null; }).then(function (data) {
                    return { ok: res.ok, status: res.status, data: data };
                });
            })
            .then(function (result) {
                removeTypingIndicator();
                if (result.ok && result.data && result.data.reply) {
                    appendAssistantEntry(result.data);
                } else {
                    var errText = (result.data && (result.data.thongBao || result.data.message))
                        ? (result.data.thongBao || result.data.message)
                        : 'Trợ lý tạm bận, bạn vui lòng thử lại hoặc liên hệ Hotline 1900 272 737.';
                    appendAssistantEntry({
                        reply: errText,
                        handoffRecommended: true,
                        hotline: '1900 272 737'
                    });
                }
            })
            .catch(function () {
                removeTypingIndicator();
                appendAssistantEntry({
                    reply: 'Không kết nối được tới máy chủ. Bạn vui lòng kiểm tra mạng hoặc gọi Hotline 1900 272 737 nhé.',
                    handoffRecommended: true,
                    hotline: '1900 272 737'
                });
            })
            .finally(function () {
                isSending = false;
                sendBtn.disabled = false;
                input.focus();
            });
    }

    toggleBtn.addEventListener('click', function () {
        setOpen(!state.open);
    });
    closeBtn.addEventListener('click', function () {
        setOpen(false);
    });
    resetBtn.addEventListener('click', function () {
        state.entries = [];
        initialized = false;
        saveState();
        ensureInitialized();
    });
    form.addEventListener('submit', function (e) {
        e.preventDefault();
        sendMessage(input.value);
    });
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && state.open) {
            setOpen(false);
        }
    });

    function capNhatViTriNutChat() {
        var nutLen = document.getElementById('nutLenDauTrang');
        var footer = document.querySelector('footer');
        var ganFooter = footer ? footer.getBoundingClientRect().top < window.innerHeight + 8 : false;
        var hienNutLen = nutLen ? !nutLen.classList.contains('opacity-0') : false;
        var nangLen = hienNutLen || ganFooter;
        root.classList.toggle('bottom-20', nangLen);
        root.classList.toggle('bottom-4', !nangLen);
    }
    window.addEventListener('scroll', capNhatViTriNutChat, { passive: true });
    window.addEventListener('resize', capNhatViTriNutChat, { passive: true });
    capNhatViTriNutChat();

    if (state.open) {
        setOpen(true);
    }
})();
