# PawCare Clinic

Ứng dụng quản lý lưu trú thú cưng: Spring Boot 3, Java 17, MySQL 8, React và Vite. Không cần tệp `.env`; đặt biến môi trường theo `.env.example`.

## Chạy ứng dụng

1. Tạo MySQL thử nghiệm và nạp `pawcare-clinic/database/init.sql` theo hướng dẫn của đề. **Script này xóa bảng `stays` và `reschedule_logs` trong `pawcare_db`**; chỉ chạy trên dữ liệu có thể làm mới.
2. Thiết lập `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` và `PAWCARE_TODAY=2026-12-20` trong môi trường; không ghi mật khẩu vào kho mã.
3. Tại `pawcare-clinic/backend`, chạy `gradle bootRun` với Java 17 và Gradle 8.
4. Tại `pawcare-clinic/frontend`, chạy `npm ci`, `npm run dev`; mở `http://localhost:5173`.

## API

- `GET /api/stays?petName=...&status=...`, `POST /api/stays`.
- `PATCH /api/stays/{id}/cancel`, `PATCH /api/stays/{id}/reschedule` với `{ "newDate": "YYYY-MM-DD" }`.
- `GET /api/stays/{id}/history`, `PATCH /api/stays/{id}/complete` với `{ "loyaltyCode": "PAW10" }` hoặc `{}`.
- `GET /api/reports/daily?date=YYYY-MM-DD`.

Lỗi nghiệp vụ trả `{ "error": "..." }`. `gradle test` chạy bộ kiểm API với H2 tạm, không thay thế kiểm tra MySQL thật.
