# Quy ước dự án
- Không mở hoặc commit `.env`; dùng biến môi trường và `.env.example`.
- Backend Java 17, Spring Boot, Gradle, MySQL; trả JSON lỗi có trường `error`.
- Trạng thái chỉ gồm BOOKED, CANCELLED, COMPLETED; không xóa đơn khi hủy.
- Kiểm dữ liệu và sức chứa ở server; ghi đổi lịch cùng lịch sử trong một giao dịch.
- Dùng PAWCARE_TODAY, mặc định 2026-12-20; tiền VND là số nguyên.
- Không commit thư mục build, .gradle hoặc node_modules.
