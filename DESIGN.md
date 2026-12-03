---
name: Simplain Design System
version: 1.0
themes:
  store: "A. Editorial tối giản (khu khách hàng)"
  ops: "B. Tiện dụng kiểu Thụy Sĩ (admin + POS)"
fonts:
  sans: "'Be Vietnam Pro', system-ui, sans-serif"
  serif: "'Newsreader', Georgia, serif"        # chỉ dùng ở store, chỉ cho tiêu đề
  mono: "'JetBrains Mono', ui-monospace, monospace"   # chỉ cho mã SKU, mã đơn, số tiền trong bảng
colors:
  # Neutral dùng chung (xám trung tính hơi ấm, không be)
  neutral-0: "#FFFFFF"
  neutral-50: "#F7F7F5"
  neutral-100: "#EFEFEC"
  neutral-200: "#E2E2DE"
  neutral-300: "#CACAC4"
  neutral-400: "#8A8A84"        # viền input/control (3.4:1, đạt WCAG 1.4.11)
  neutral-500: "#6E6E68"
  neutral-700: "#3D3D39"
  neutral-900: "#161615"
  # Store (A)
  store-accent: "#2F4A3A"        # xanh rêu đậm: nút chính, link, trạng thái đang chọn
  store-accent-hover: "#233A2D"
  store-accent-soft: "#E6ECE8"
  store-sale: "#B42318"          # chỉ cho giá giảm và nhãn -%
  # Ops (B)
  ops-accent: "#C2410C"          # cam gạch: hành động chính, mục menu đang chọn
  ops-accent-hover: "#9A3412"
  ops-accent-soft: "#FDEEE6"
  # Trạng thái (dùng chung)
  success: "#166534"
  success-soft: "#E8F5EC"
  warning: "#B45309"
  warning-soft: "#FDF3E4"
  danger: "#B91C1C"
  danger-soft: "#FCEBEB"
  info: "#1D4ED8"
  info-soft: "#E8EEFC"
typography:
  store-scale: [12, 14, 16, 18, 20, 24, 32, 40, 56]
  ops-scale: [12, 13, 14, 16, 20, 24, 32]
  min-size: 12
spacing: [0, 4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 96]
radius:
  store: { none: 0, sm: 2px, full: 9999px }
  ops: { sm: 4px, md: 8px, full: 9999px }
shadow:
  store-overlay: "0 8px 24px rgba(22,22,21,.12)"
  ops-raised: "0 1px 2px rgba(22,22,21,.06)"
  ops-overlay: "0 8px 24px rgba(22,22,21,.14)"
motion:
  fast: "120ms ease-out"
  base: "200ms ease-out"
breakpoints: [360, 768, 1024, 1280, 1440]
---

# Simplain Design System

## Overview

Một hệ thống, hai giao diện:

- **Store (A, Editorial tối giản):** cho mọi trang `khach-hang/*`. Giống một tạp chí thời trang: ảnh sản phẩm làm chủ, nhiều khoảng trắng, chữ đen trên nền trắng, tiêu đề serif đứng, góc vuông, gần như không có bóng đổ. Một màu nhấn xanh rêu trầm.
- **Ops (B, Tiện dụng kiểu Thụy Sĩ):** cho mọi trang `admin/*` và POS. Lưới chặt, chỉ dùng sans, thông tin dày nhưng yên tĩnh, đen trắng + một màu tín hiệu cam gạch. Góc 4px.

Cả hai dùng chung: font sans `Be Vietnam Pro` (thiết kế riêng cho tiếng Việt), bảng neutral, màu trạng thái, thang spacing, quy tắc viết. Nhờ vậy sản phẩm vẫn là một thương hiệu.

### Nguyên tắc (dùng để quyết khi phân vân)
1. **Ảnh sản phẩm dẫn dắt** (store). Giao diện lùi lại để quần áo nổi lên.
2. **Một hành động chính mỗi màn hình.** Chỉ một nút đặc (filled); còn lại là nút viền hoặc link.
3. **Ít mà đủ.** Bỏ trang trí không mang thông tin: không gradient, không blur, không glow, không icon cho có.
4. **Nói rõ bằng tiếng Việt.** Người dùng luôn biết điều gì vừa xảy ra và bước tiếp theo.
5. **Không đoán.** Chỉ dùng giá trị trong file này. Cần giá trị mới thì thêm vào đây trước.

## Colors

### Neutral (dùng chung)
| Token | Hex | Dùng cho |
|---|---|---|
| neutral-0 | #FFFFFF | Nền trang, nền card, nền input |
| neutral-50 | #F7F7F5 | Nền section xen kẽ (store), nền trang (ops), hàng hover bảng |
| neutral-100 | #EFEFEC | Nền ảnh khi chưa tải, nền tag, header bảng |
| neutral-200 | #E2E2DE | Đường kẻ, viền card, viền bảng |
| neutral-300 | #CACAC4 | Viền nút phụ trang trí, chữ ô size hết hàng |
| neutral-400 | #8A8A84 | Viền input, select, checkbox (đạt 3:1) |
| neutral-500 | #6E6E68 | Chữ phụ, placeholder, nhãn (tương phản 5.0:1 trên trắng) |
| neutral-700 | #3D3D39 | Chữ thân bài phụ |
| neutral-900 | #161615 | Chữ chính, tiêu đề, nút đặc ở store, sidebar ops |

### Màu nhấn
- **Store:** `store-accent #2F4A3A` cho nút chính "Thêm vào giỏ", "Đặt hàng", link, swatch/size đang chọn. `store-sale #B42318` chỉ dùng cho giá đang giảm và nhãn "-20%". Không dùng accent làm nền diện lớn.
- **Ops:** `ops-accent #C2410C` cho nút chính, mục menu đang chọn (thanh 2px bên trái + chữ đậm), link. Một màn hình không quá 1 nút cam.

### Trạng thái
`success / warning / danger / info`, mỗi màu có bản `-soft` làm nền badge, alert. Chữ trên nền soft dùng màu đậm tương ứng (đều đạt AA).

### Bản đồ trạng thái đơn hàng (dùng chung store, admin, POS)
| Trạng thái | Badge |
|---|---|
| Chờ xác nhận | warning |
| Đã xác nhận thanh toán | info |
| Đang giao | info |
| Giao thất bại | danger |
| Đã nhận hàng / Hoàn tất | success |
| Đã hủy | neutral (nền neutral-100, chữ neutral-700) |
| Đổi/Trả: Chờ duyệt / Đã duyệt / Từ chối | warning / success / danger |

POS chỉ có 2 trạng thái: **Giao hàng** (info) và **Đã nhận** (success).

### Cấm
Gradient, gradient text, glow, màu tím/indigo/cyan, blue-600 mặc định của Tailwind, nền be/kem, `backdrop-blur`, chữ xám trên nền màu.

## Typography

### Family
- `Be Vietnam Pro` 400/500/600/700: mọi chữ UI, nội dung, nút, bảng.
- `Newsreader` 500/600 (không nghiêng): **chỉ** tiêu đề H1-H2 và tên sản phẩm lớn trên store. Không bao giờ dùng ở ops.
- `JetBrains Mono` 500: mã SKU, mã đơn, mã voucher, số tiền căn phải trong bảng ops. Không dùng cho nhãn trang trí.
- Bỏ: Inter, Plus Jakarta Sans, các weight 800/900.

### Thang chữ store
| Vai trò | Size/Line | Font | Weight |
|---|---|---|---|
| display (hero) | 56/64 (mobile 40/48) | serif | 500 |
| h1 | 40/48 (mobile 32/40) | serif | 500 |
| h2 | 32/40 (mobile 24/32) | serif | 500 |
| h3 | 20/28 | sans | 600 |
| body-lg | 18/28 | sans | 400 |
| body | 16/26 | sans | 400 |
| small | 14/20 | sans | 400 |
| caption / label | 12/16 | sans | 500, chữ hoa, letter-spacing 0.06em (chỉ cho nhãn ngắn ≤ 3 từ) |
| price | 16/24 hoặc 20/28 | sans | 600, `font-variant-numeric: tabular-nums` |

### Thang chữ ops
| Vai trò | Size/Line | Weight |
|---|---|---|
| page-title | 24/32 | 600 |
| section-title | 16/24 | 600 |
| body / bảng | 14/20 | 400 |
| dense (bảng dày, POS giỏ hàng) | 13/18 | 400 |
| label, header bảng | 12/16 | 600 (không viết hoa toàn bộ) |
| KPI số | 32/40 | 600, tabular-nums |

Quy tắc: không dưới 12px (bỏ hết `text-[9px] text-[10px] text-[11px]`). Độ dài dòng văn bản 60-75 ký tự. Heading không nhảy cấp.

## Layout

- Thang spacing (px): 4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 96. Không dùng giá trị khác.
- **Store:** container tối đa 1280px, padding ngang 16 (mobile) / 24 (tablet) / 40 (desktop). Lưới 12 cột, gutter 24. Section cách nhau 64-96 (mobile 48). Lưới sản phẩm: 2 cột (mobile), 3 (≥768), 4 (≥1280), gap 16/24.
- **Ops:** sidebar cố định 240px (thu gọn 64px), nội dung fluid, padding 24. Trong trang: page header → thanh lọc → bảng/nội dung → phân trang. Khoảng cách giữa các khối 24, trong khối 16.
- **POS:** 2 cột: trái (tìm/quét + lưới sản phẩm) linh hoạt, phải (giỏ hàng + thanh toán) cố định 400px, nút "Thanh toán" dính đáy.
- Ảnh sản phẩm: tỉ lệ 3:4, `object-fit: cover`, nền neutral-100 khi đang tải, `loading="lazy"`, có ảnh fallback thật (logo trên nền neutral-100), luôn có `width/height` để không giật layout.
- Breakpoint kiểm tra: 360, 768, 1024, 1280, 1440.

## Elevation & Depth

- **Store:** phẳng. Phân lớp bằng nền (trắng / neutral-50) và đường kẻ 1px neutral-200. Chỉ overlay (dropdown, drawer giỏ hàng, modal) có `store-overlay` shadow.
- **Ops:** card/bảng: viền 1px neutral-200, không shadow, hoặc `ops-raised` (rất nhẹ), không dùng cả hai. Dropdown/modal: `ops-overlay`.
- Không viền mảnh + bóng rộng cùng lúc, không card lồng card.
- z-index: header 40, dropdown 50, drawer 60, modal 70, toast 80.

## Shapes

- **Store:** góc 0 cho ảnh, card, nút, banner. Input và tag 2px. `full` chỉ cho swatch màu, avatar, chấm số lượng giỏ hàng.
- **Ops:** 4px cho nút, input, badge, card. 8px cho modal, drawer. `full` chỉ cho avatar và toggle.
- Không dùng rounded-xl/2xl/3xl ở bất kỳ đâu.
- Icon: một bộ duy nhất, Font Awesome 6.5.1 (bản free), kiểu regular/solid 16px, màu theo chữ. Không đặt icon trong ô vuông màu. Không emoji.

## Components

Mỗi component phải có đủ trạng thái: mặc định, hover, focus-visible (outline 2px accent, offset 2px), active, disabled (opacity .45, cursor not-allowed), loading (spinner thay icon, giữ nguyên chiều rộng).

### Button
| Biến thể | Store | Ops |
|---|---|---|
| primary | nền neutral-900 (hoặc store-accent cho "Thêm vào giỏ"/"Đặt hàng"), chữ trắng, góc 0, cao 48, chữ 14 600 | nền ops-accent, chữ trắng, góc 4, cao 36 |
| secondary | viền 1px neutral-900, nền trắng | viền neutral-300, nền trắng, chữ neutral-900 |
| ghost / link | chữ gạch chân khi hover | chữ neutral-700, nền neutral-100 khi hover |
| danger | không có | chữ/viền danger; nút đặc danger chỉ trong modal xác nhận xóa |
Kích thước ops: sm 32, md 36, lg 44 (POS dùng lg). Icon-only phải có `aria-label`.

### Input, Select, Textarea
Label luôn ở trên (12-14px, 500), không dùng placeholder thay label. Cao 44 (store) / 36 (ops). Viền neutral-400, focus viền accent + ring 2px. Lỗi: viền danger + dòng chữ danger 12px bên dưới. Hint: neutral-500 12px.

### Badge
Cao 22, chữ 12 600, padding 0 8, nền `-soft`, chữ màu đậm. Store: góc 0; ops: 4px. Dùng theo bản đồ trạng thái ở mục Colors.

### Product card (store)
Ảnh 3:4 → (hover desktop: ảnh thứ 2) → tên SP 14-16/400 tối đa 2 dòng → giá 600 (giá gốc gạch ngang neutral-500 bên cạnh, giá sale store-sale) → swatch màu 12px. Nhãn "-20%" hoặc "Mới" đặt góc trên trái ảnh, nền trắng, chữ 12. Không shadow, không viền, không nút to trên card.

### Size / color picker
Ô size 44×44 viền neutral-400, đang chọn: nền neutral-900 chữ trắng, hết hàng: chữ neutral-300 gạch chéo. Swatch tròn 28px có vòng 1px khi chọn.

### Table (ops)
Header nền neutral-50, chữ 12/600 neutral-500, sticky. Hàng cao 48 (dense 40), kẻ ngang 1px neutral-200, hover neutral-50. Số và tiền căn phải, mono tabular. Cột hành động cuối cùng: tối đa 2 icon button + menu "…". Có empty state và skeleton.

### Filter bar (ops)
Một hàng: ô tìm kiếm (trái) → các select lọc → nút "Đặt lại" (link) → nút chính (phải, vd. "Thêm sản phẩm").

### Pagination
Dùng chung fragment `phan-trang`: "‹ 1 2 3 … 10 ›" + "Hiển thị 1-20 / 235". Ô 32px.

### Modal / Drawer
Modal ops rộng 480/640, tiêu đề 16/600, nút ở chân phải (phụ trái, chính phải). Drawer giỏ hàng store trượt từ phải, rộng 420.

### Toast (`simplain-toast.js`)
Góc dưới phải, nền neutral-900 chữ trắng, viền trái không dùng; icon trạng thái 16px. Tự tắt 4s, có nút đóng.

### Alert inline
Nền `-soft`, chữ đậm, icon trái. Dùng cho lỗi form tổng, cảnh báo tồn kho.

### Empty state
Icon 24 neutral-500 + 1 câu nói rõ tình trạng + 1 hành động. Ví dụ: "Chưa có đơn hàng nào. [Tiếp tục mua sắm]".

### Header store
Cao 64, nền trắng, kẻ dưới 1px. Trái: logo chữ "SIMPLAIN" (Be Vietnam Pro 700, letter-spacing 0.12em, không dấu chấm màu). Giữa: Nam · Phụ kiện · Bộ sưu tập · Sale. Phải: tìm kiếm, tài khoản, yêu thích, giỏ (có số). Mobile: menu drawer.

### Sidebar ops
Nền neutral-900, chữ neutral-300 14px, mục đang chọn: chữ trắng 600 + thanh 2px ops-accent bên trái. Nhóm có tiêu đề 12/600 neutral-500. Không badge "SKU/KHO/VẢI/FIT".

## Patterns

- **Trang danh sách ops:** page header (tiêu đề + nút chính) → filter bar → bảng → phân trang. Tạo/sửa mở modal nếu ≤ 6 trường, mở trang riêng nếu nhiều hơn.
- **Trang chi tiết ops (đơn hàng, đổi trả):** trái 2/3 thông tin + dòng hàng; phải 1/3 tóm tắt (trạng thái, khách, địa chỉ, tổng tiền gồm phí vận chuyển) + các nút chuyển trạng thái hợp lệ.
- **Danh sách sản phẩm store:** breadcrumb → tiêu đề serif + số lượng → thanh lọc ngang (mobile: nút "Lọc" mở drawer) → lưới → "Xem thêm".
- **Chi tiết sản phẩm store:** ảnh trái (7 cột, thumbnail dọc) + thông tin phải (5 cột, sticky): tên, giá, màu, size, "Hướng dẫn chọn size", nút "Thêm vào giỏ", ưu đãi, mô tả dạng accordion.
- **Giỏ hàng / thanh toán:** 2 cột; tóm tắt bên phải luôn hiện: Tạm tính → Giảm giá voucher → Phí vận chuyển (ghi rõ "Giao đến {tỉnh}") → Tổng cộng. Chưa có địa chỉ thì ghi "Phí vận chuyển: chọn địa chỉ để tính".
- **Xác nhận trước hành động lớn:** đặt hàng, hủy đơn, xác nhận thanh toán, giao thất bại → modal tóm tắt + nút chính ghi đúng hành động ("Xác nhận đã thanh toán", không ghi "OK").
- **Form:** 1 cột trên mobile, 2 cột trên desktop với trường ngắn; nút lưu cuối form; lỗi hiện ngay dưới trường.
- **Tải trang:** skeleton đúng hình dạng nội dung, không spinner toàn trang.

### Menu admin rút gọn (từ 24 mục còn 12)
| Nhóm | Mục | Gộp từ |
|---|---|---|
| (đầu) | Tổng quan | Dashboard & Doanh thu |
| Bán hàng | Bán tại quầy | POS |
| | Đơn hàng | Quản lý đơn hàng |
| | Đổi/Trả | Xét duyệt đổi/trả |
| Hàng hóa | Sản phẩm | Sản phẩm & Biến thể, Video SP (tab trong chi tiết SP) |
| | Danh mục & thuộc tính | Danh mục, Màu sắc, Kích thước, Chất liệu, Form dáng (5 tab trong 1 trang) |
| | Nhập hàng | Nhập hàng từ NCC (+ nhà cung cấp) |
| Khách hàng | Khách hàng | Quản lý khách hàng, Đánh giá (tab) |
| | Khuyến mãi | Voucher, Combo, Flash Sale (3 tab) |
| Hệ thống | Nội dung | Bộ sưu tập, Banner, Blog (3 tab) |
| | Thanh toán | Cổng thanh toán, Lịch sử giao dịch (2 tab) |
| | Nhân sự | Nhân viên, Vai trò (2 tab) |
Chân sidebar: "Xem cửa hàng", "Đăng xuất". Ẩn mục theo vai trò (nhân viên bán hàng chỉ thấy Tổng quan, Bán tại quầy, Đơn hàng, Đổi/Trả, Khách hàng). Bước đầu có thể chỉ gộp menu (mục cha + tab ngang trỏ tới URL cũ), không cần gộp controller.

## Do's and Don'ts

**Do**
- Dùng token qua class Tailwind đã cấu hình (`bg-surface`, `text-ink`, `bg-accent`…) hoặc CSS variable, không viết hex trực tiếp.
- Viết copy cụ thể: "Thêm vào giỏ", "Miễn phí đổi size trong 7 ngày", "Còn 3 sản phẩm".
- Định dạng `1.250.000 ₫`, `01/12/2026 14:30`.
- Kiểm tra ở 360 / 768 / 1280 / 1440 và chụp màn hình trước khi báo xong.
- Đặt head, header, footer, sidebar vào fragment dùng chung.

**Don't**
- Chữ dưới 12px; chữ hoa toàn bộ cho câu dài.
- rounded-xl/2xl/3xl, shadow-xl/2xl, gradient, blur, glassmorphism, glow.
- Nhãn nhỏ/badge phía trên tiêu đề ("SIMPLAIN STORE • Danh mục…"), mã trang trí kiểu "SKU", "FIT" cạnh menu.
- Lưới 3 thẻ icon giống hệt nhau ("Cam kết mua sắm"); nếu cần, viết thành 1 dòng chữ đơn giản.
- Nhiều hơn 1 nút đặc trên một khu vực.
- Ảnh Unsplash/placeholder trong bản nộp.
- Inter, Plus Jakarta Sans, emoji làm icon, 2 phiên bản Font Awesome.
- Em-dash trong copy; lời quảng cáo chung chung.

## Triển khai kỹ thuật (đề xuất)

1. `static/css/tokens.css`: toàn bộ CSS variables ở trên (bản nháp: `tokens.css` cạnh file này).
2. Fragment `fragments/head.html` (store) và `admin/fragments/head.html` (ops): font (1 link Google Fonts có `subset=vietnamese`), Font Awesome 6.5.1, tokens.css, CSS đã build.
3. **Tốc độ:** thay `cdn.tailwindcss.com` (biên dịch Tailwind trong trình duyệt mỗi lần tải trang, nguyên nhân lớn khiến web chậm) bằng Tailwind CLI standalone build ra `static/css/app.css`. Cần cài 1 file binary trên máy, phải hỏi người dùng trước. Nếu chưa cài: dùng `tailwind.config` inline trong fragment head để map token tạm.
4. Lộ trình: fragment + token → trang cửa hàng (mẫu) → chi tiết SP → giỏ hàng/thanh toán → menu admin → danh sách đơn hàng → POS → các trang còn lại.
