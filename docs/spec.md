# Phạm vi và trường hợp biên

- Danh sách theo id; tìm tên không phân biệt hoa thường, bỏ khoảng trắng hai đầu; trạng thái lạ trả 400.
- Tạo đơn với tên không rỗng, loại chuồng SMALL/LARGE, ngày hợp lệ không trước TODAY, 1–30 đêm; một ngày nhận tối đa bốn đơn BOOKED cho từng loại.
- Chỉ hủy, đổi lịch, hoàn tất đơn BOOKED; thiếu đơn 404, trạng thái sai 409; hủy chỉ cập nhật trạng thái.
- Đổi lịch tối đa hai lần, ngày mới hợp lệ khác ngày cũ, không trước TODAY, và còn sức chứa. Ngày nhận cũ đã qua trả 409. Phí theo TODAY đến ngày cũ: >=3 ngày 0%, 1–2 ngày 15%, 0 ngày 30%; lịch sử và tổng phí lưu bền vững.
- Mã PAW10 chỉ hợp lệ với từ hai đêm, giảm 10% giá gốc tối đa 100.000; mã khác trả 400. Thực thu bằng giá gốc cộng phí trừ giảm.
- Báo cáo theo ngày nhận chuồng; BOOKED dùng để tính sức chứa, COMPLETED dùng để tính doanh thu. Không tính đơn CANCELLED.
- Ngoài phạm vi: thanh toán thật, đăng nhập, gửi thông báo.
