# Phiếu kiểm chứng Hackathon 01

- Mã đề: 01; môi trường Windows; Node 22.18.0, JDK 21, Gradle 8.14.3 (kiểm thử cục bộ).
- Quy ước: `AGENTS.md`; phân tích: `docs/spec.md`; kế hoạch: `docs/plan.md`.
- Các thay đổi được xây dựng với Codex và tự kiểm bằng lệnh; không ghi kết quả chưa chạy.

## Bằng chứng kiểm thử

Các tình huống dưới đây được chạy qua `StayControllerTest` dùng Spring MockMvc và H2 ở chế độ MySQL; dữ liệu chỉ nằm trong bộ nhớ, không phải bằng chứng đã chạy trên MySQL thật. Lần chạy cuối `gradle test` báo BUILD SUCCESSFUL, 3 test và 0 lỗi.

| Đầu vào kiểm thử | Kết quả mong đợi được assertion kiểm |
|---|---|
| Tìm ` milo ` | HTTP 200, tên Milo |
| Trạng thái UNKNOWN | HTTP 400 |
| Tạo SMALL ngày 26/12 đã có bốn đơn | HTTP 409 |
| Tạo ngày 2026-02-31 | HTTP 400 |
| Tạo LARGE ngày 26/12, 2 đêm | HTTP 201, giá 500.000 |
| Hủy #1 đang BOOKED | HTTP 200, trạng thái CANCELLED |
| Hủy đơn đã CANCELLED | HTTP 409 |
| Đổi #1 từ 25/12 sang 29/12 | HTTP 200, phí 0 |
| Đổi #2 từ 22/12 sang 29/12 | HTTP 200, phí 90.000 |
| Đổi #3 từ 20/12 sang 26/12 | HTTP 200, phí 150.000; chuồng LARGE tách SMALL |
| Xem lịch sử #2 sau đổi | HTTP 200, phí 90.000 |
| Đổi #1 lần thứ ba; đổi #2 sang ngày SMALL đầy | HTTP 409 |
| Hoàn tất #2, PAW10 | HTTP 200, giảm 60.000, thực thu 540.000 |
| Hủy đơn sau hoàn tất | HTTP 409 |
| PAW10 với đơn một đêm | HTTP 400 |
| Mã ưu đãi sai | HTTP 400 |
| Báo cáo ngày 22/12 sau hoàn tất #2 | 1 đơn, gốc 600.000, giảm 60.000, thực thu 540.000 |
| Báo cáo 26/12 | HTTP 200, SMALL dùng 4, còn 0 |
| Báo cáo thiếu ngày | HTTP 400 |

Lịch sử sau khởi động lại, báo cáo với phí đổi lịch và thao tác trên UI với MySQL chưa có bằng chứng chạy thật. Máy chưa có dịch vụ MySQL lắng nghe tại cổng 3306, nên không ghi giả kết quả MySQL. `database/init.sql` có lệnh xóa bảng: chỉ nạp vào cơ sở dữ liệu thử nghiệm.

## Phản biện `sample-agent.diff`

| Vị trí | Hậu quả | Hướng sửa |
|---|---|---|
| `cancelStay` xóa điều kiện BOOKED | Đơn đã hoàn tất hoặc đã hủy vẫn chuyển thành CANCELLED, sai nghiệp vụ và có thể làm mất trạng thái doanh thu. | Giữ kiểm tra BOOKED, sai trạng thái trả 409; không xóa dòng. |
| `countByCheckInDateAndStatus` không xét `kennelType` | Đếm chung SMALL và LARGE: loại này đầy có thể chặn nhầm loại kia dù còn chỗ. | Đếm theo ngày, trạng thái BOOKED **và** loại chuồng; loại trừ đơn đang đổi khi cần. |
| `ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate)` | Tính phí theo khoảng cách hai ngày đặt thay vì thời gian báo trước so với TODAY; áp sai mức 0%, 15%, 30%, không chặn đơn đã quá ngày. | Tính `between(today, oldDate)`, chặn âm, áp đúng ngưỡng; đồng thời kiểm ngày mới, giới hạn, lưu lịch sử trong cùng giao dịch. |

Diff còn trả `List.of()` thay cho lịch sử và không kiểm ngày mới trùng/quá khứ: cần ghi bản ghi lịch sử bền vững và kiểm các điều kiện đó.

## Build và phạm vi

- Frontend: `npm ci`, `npm run build` → Vite build thành công, 31 modules transformed.
- Backend: `gradle compileJava` → BUILD SUCCESSFUL, dùng JDK 21 với cấu hình toolchain tạm cho máy kiểm.
- Không mở hay commit `.env`; thư mục build, `.gradle` và `node_modules` bị `.gitignore` loại trừ.
- Lịch sử commit và phạm vi thay đổi có thể xem bằng `git log --oneline` và `git log --stat`.
- Rà soát `git log --stat -n 3`: commit `5a984be` sửa schema và backend (4 tệp); `0210d93` sửa giao diện (2 tệp); `6a19a99` sửa hướng dẫn và phiếu (2 tệp). `git status --short` không in gì tại thời điểm kiểm tra.
- `git ls-files` lọc `.env`, `node_modules`, `build` và `.gradle`: không có tệp nào được theo dõi trong các đường dẫn đó.
