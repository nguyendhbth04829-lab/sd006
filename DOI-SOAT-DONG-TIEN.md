# Đối soát tiền đơn và đổi trả

## Ca demo mua hai món, trả một món

Đơn COD có áo hoodie `SP-TL-055-TRG-S` giá 399.000 đ và áo khoác `SP-TL-022-REU-S` giá 449.000 đ. Giả sử không dùng voucher hoặc điểm, phí giao là 0 đ và phí thu hộ COD là 10.000 đ.

| Mốc | Tổng hóa đơn | Đã hoàn | Thực trả |
|---|---:|---:|---:|
| Khách thanh toán khi nhận hai món | 858.000 đ | 0 đ | 858.000 đ |
| Đang kiểm định áo khoác | 858.000 đ | 0 đ | 858.000 đ |
| Hoàn tiền áo khoác | 858.000 đ | 449.000 đ | 409.000 đ |
| Nếu đổi áo hoodie ngang giá thành công | 858.000 đ | 449.000 đ | 409.000 đ |
| Nếu thay vào đó hoàn thêm cả áo hoodie | 858.000 đ | 848.000 đ | 10.000 đ |

Trong ca chỉ trả áo khoác, kiểm tra tại **Đơn hàng của tôi**, chi tiết đơn, **Quản lý đơn hàng** và bản in. Hai dòng hàng vẫn còn. Khoản hoàn có mã phiếu để tra cứu ở trang khách. Lọc lịch sử theo 858.000 đ vẫn tìm được đơn. Khách không thấy biểu mẫu nhập ngân hàng lần nữa và quản trị không tạo thêm QR hoàn theo vận đơn.

## Quy tắc kiểm tra

- Tổng hóa đơn trước đổi trả bằng tiền hàng giao được cộng phí vận chuyển, trừ voucher và CoolCash đã dùng, tối thiểu 0 đ. Phí vận chuyển đã gồm phí thu hộ COD.
- Phiếu trả hàng chỉ được tính khi hoàn tất. Phiếu hỗn hợp đã chi phần trả khi xuất hàng đổi. Khi giao đổi thất bại, chỉ chi thêm phần chênh lệch. Tổng trên phiếu sau cùng đã gồm đợt trước.
- Khoản hoàn theo phiếu chỉ áp dụng cho hàng trả sau giảm giá. Phí giao và phí thu hộ được giữ theo quy tắc hiện có. Mã giảm phí giao không làm giảm tiền hoàn của hàng. Khi chia nhiều lần trả, tổng tiền hoàn không được lệch do làm tròn.
- Phiếu đang chờ, bị từ chối hoặc đã hủy không tạo dòng tiền ra. Đổi ngang giá không tạo khoản thu mới. Việc đóng phiếu sau không được trừ lại tiền, điểm hoặc chi tiêu của lần trước.
- Hủy đơn, giao thất bại và thất lạc có luồng hoàn theo vận đơn riêng. Chỉ nhận tài khoản khi đơn đã thu tiền và thực sự còn khoản cần hoàn. Nếu đã hoàn một phần rồi hủy phần còn lại, phải trừ số đã chi. Với COD đã trừ hàng mất trước lúc thu, khách không nhận thêm lần nữa.
- `don_hang.tong_thanh_toan` lưu số sau điều chỉnh đổi trả để tính doanh thu và điểm. Phiếu đổi trả không ghi đè giá từng món. Báo cáo tính đơn theo ngày tạo. Đơn đang đổi trả đã thu tiền vẫn được tính, hàng trả đã xử lý được loại khỏi sản phẩm bán chạy. Đơn trả toàn bộ bị loại khỏi doanh thu theo quy tắc hiện có, kể cả khi còn phí giao.

## Kiểm tra trên máy lưu đơn

1. Chọn đúng cơ sở dữ liệu của ứng dụng trong SQL Server. **Không chạy file reset trên máy cần tra cứu**, vì file đó xóa và dựng lại cơ sở dữ liệu demo.
2. Mở [doi_soat_dong_tien.sql](doi_soat_dong_tien.sql). Đặt `@MaDonHang` bằng mã cần kiểm tra hoặc để `NULL` để quét tất cả. Truy vấn chỉ đọc.
3. Xem `lech_sau_doi_tra` và `can_kiem_tra` ở bảng đầu. Bảng thứ hai cho biết giá trị và khoản đã chi của từng phiếu. Bảng cuối liệt kê các giao dịch thu thành công của đơn, hoặc các mã tham chiếu có khả năng trùng nếu quét tất cả.
4. Kiểm tra biên lai và sao kê khi có chênh lệch. COD có thể được xác nhận khi giao mà không có giao dịch cổng thanh toán. Khoản hoàn vận đơn cần được kiểm tra riêng, nhất là khi dữ liệu cũ chưa lưu tổng đã chi. Số trên hệ thống thể hiện giao dịch đã ghi nhận, không xác minh tiền thực vào tài khoản ngân hàng.

Ứng dụng mặc định cập nhật lược đồ khi khởi động. Nếu tắt tính năng này, dùng [migration_hoan_tien_van_don.sql](migration_hoan_tien_van_don.sql) để bổ sung hai cột cho tổng đã hoàn theo vận đơn và loại voucher tại thời điểm đặt. Script không sửa số tiền lịch sử.
