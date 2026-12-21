-- Tổng tiền đã chi theo vận đơn, độc lập với các phiếu đổi trả sau giao hàng.
-- Đơn cũ đã hoàn được đối soát trước khi báo mất thêm hoặc hủy phần hàng còn lại.
IF COL_LENGTH('dbo.don_hang', 'tien_da_hoan_van_don') IS NULL
    ALTER TABLE dbo.don_hang ADD tien_da_hoan_van_don DECIMAL(18,2) NULL;
GO
IF COL_LENGTH('dbo.don_hang', 'voucher_van_chuyen') IS NULL
    ALTER TABLE dbo.don_hang ADD voucher_van_chuyen BIT NULL;
GO
