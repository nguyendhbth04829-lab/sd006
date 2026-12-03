# PRODUCT.md: Simplain

## Sản phẩm
Simplain là cửa hàng thời trang nam và phụ kiện, bán online (web khách hàng) và tại cửa hàng (POS). Đồ án tốt nghiệp: Spring Boot + Thymeleaf + MySQL.

## Người dùng
| Nhóm | Họ cần gì | Thiết bị |
|---|---|---|
| Khách hàng (nam 20-40 tuổi, văn phòng, sinh viên) | Xem ảnh rõ, chọn size/màu nhanh, biết tổng tiền gồm phí ship trước khi đặt, theo dõi đơn | Điện thoại là chính (360-430px), laptop |
| Nhân viên bán hàng (POS) | Quét mã, thêm hàng, áp voucher, thu tiền thật nhanh, ít bấm | Laptop/màn hình quầy 1280-1440px, máy quét |
| Quản lý / admin | Xem doanh thu, xử lý đơn, nhập kho, quản lý sản phẩm, khuyến mãi | Laptop 1366-1920px |

## Mục tiêu
- Trang khách hàng: trông như một thương hiệu thời trang thật, không như template AI. Ảnh sản phẩm là nhân vật chính.
- Admin/POS: rõ, nhanh, đọc được cả ngày; chỉ hiện những gì cần.
- Tốc độ: trang tải nhanh (bỏ Tailwind CDN chạy lúc runtime, ảnh có kích thước cố định, lazy-load).

## Accessibility
- Tương phản tối thiểu WCAG AA (4.5:1 chữ thường, 3:1 chữ lớn và viền control).
- Cỡ chữ nhỏ nhất 12px; chữ nội dung 14px (admin) và 16px (khách hàng).
- Mọi input có label hiển thị; focus ring luôn thấy được; vùng bấm tối thiểu 40px (44px trên mobile).
- Không truyền đạt trạng thái chỉ bằng màu: badge luôn có chữ.

## Ngôn ngữ
Tiếng Việt có dấu đầy đủ. Tiền: `1.250.000 ₫`. Ngày: `dd/MM/yyyy`, giờ `HH:mm`.
