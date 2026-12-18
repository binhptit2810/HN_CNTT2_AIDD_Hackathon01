---
trigger: always_on
description: "Quy ước phát triển, kiểm thử và bàn giao ứng dụng cho thuê thiết bị LensHub."
---

# Quy ước dự án LensHub

## Phạm vi mỗi bước

- Trước khi sửa mã, đọc phần liên quan trong đặc tả và kế hoạch. Nêu chức năng, tệp dự kiến sửa và cách kiểm tra. Dùng `git status --short` để nhận diện thay đổi có sẵn của người dùng.
- Chỉ thực hiện bước được giao. Giữ nguyên các thay đổi ngoài phạm vi. Khi kết thúc, báo tệp đã sửa, kết quả kiểm tra và phần chưa kiểm chứng, rồi dừng để người dùng xem xét.
- Giữ Java 17, Spring Boot 3, MySQL 8, React và Vite với Node.js 18+. Dùng Gradle Wrapper của dự án. Đặt tên mới bằng tiếng Anh có nghĩa, dùng `PascalCase` cho lớp và component, `camelCase` cho hàm và biến, `snake_case` cho bảng và cột.

## Backend và MySQL

- Trong `lenshub-rental/backend`, controller nhận tham số và trả HTTP, service kiểm tra nghiệp vụ và tính tiền, repository truy cập dữ liệu. Tái sử dụng các hàm có sẵn trong `RentalService`.
- Dùng `getToday()` để lấy ngày nghiệp vụ từ `LENSHUB_TODAY`. Giữ nguyên cấu hình ngày. Dùng `parseStrictDate()` cho ngày đầu vào, kiểm tra cả định dạng và ngày có thật. Không lấy ngày từ đồng hồ máy hoặc trình duyệt.
- Tính cả hai đầu kỳ thuê. Kiểm tra trùng lịch bằng `periodsOverlap()` với cùng thiết bị và trạng thái `RESERVED` hoặc `PICKED_UP`. Khi gia hạn, loại chính đơn đang xét và kiểm tra từ ngày sau hạn cũ đến hết hạn mới.
- Lấy giá, cọc, ngày và trạng thái từ dữ liệu thực tế. Chỉ dùng ID, ngày và số tiền mẫu trong ca kiểm thử. Tính tiền tại backend, lưu và trả về số nguyên VND, làm tròn đến đồng. Giữ riêng tiền thuê gốc, phí gia hạn, phí trễ và phí hư hỏng.
- Ghi thay đổi đơn và lịch sử gia hạn trong cùng giao dịch `@Transactional`. Nếu thao tác thất bại, cả đơn và lịch sử phải giữ nguyên. Bảng lịch sử phải có sau khi khởi động backend với CSDL từ `init.sql` gốc.
- Dùng `ApiException` và `GlobalExceptionHandler` để trả JSON `{"error":"..."}`. Trả 400 cho dữ liệu sai, 404 khi thiếu bản ghi, 409 khi sai trạng thái hoặc vi phạm quy tắc. Kiểm tra cả mã HTTP và nội dung lỗi.

## Giao diện React

- Tập trung lệnh gọi API trong `lenshub-rental/frontend/src/api/rentalsApi.js`. Dùng đường dẫn tương đối `/api` qua Vite và xử lý phản hồi bằng `parseResponse()`.
- Hiển thị lỗi cho người dùng. Sau thao tác thành công, cập nhật dữ liệu từ backend, giữ bộ lọc đang chọn. Tải lại trang để xác nhận trạng thái, số tiền và lịch sử lấy được từ MySQL.

## Kiểm chứng và bàn giao

1. Khi sửa backend, chạy `.\gradlew.bat test` và `.\gradlew.bat bootRun` trong `lenshub-rental/backend`. Phân biệt kết quả `NO-SOURCE` với các ca kiểm thử đã chạy. Kiểm tra `GET http://localhost:8080/api/health` trả `ok=true` và `today=2026-12-21`.
2. Với mỗi nhóm 4.1–4.3, chạy ít nhất một ca thành công và một ca lỗi. Kiểm tra các biên liên quan như ngày kết thúc, lần gia hạn thứ ba, ngày đầu trùng lịch và phí trễ chạm trần cọc. Đối chiếu dữ liệu trước và sau yêu cầu bị từ chối.
3. Khi sửa giao diện, chạy `npm run dev` và `npm run build` trong `lenshub-rental/frontend`. Thử luồng vừa sửa trên trình duyệt, kiểm tra Console. Trước bàn giao, kiểm tra lại tạo đơn, chặn trùng lịch và lọc trạng thái.
4. Ghi lệnh hoặc thao tác, đầu vào và kết quả thực đo vào `submission.md`. Ghi rõ ca chưa chạy hoặc gặp lỗi. Giữ nguyên `sample-agent.diff`. Tránh chạy lại `database/init.sql` trên dữ liệu cần giữ vì tệp này xóa toàn bộ `lenshub_db`.
5. Chỉ đưa tệp thuộc bước hiện tại vào commit. Kiểm tra `git diff --cached --stat` và `git diff --cached --check`. Loại `.env`, thông tin đăng nhập, `build/`, `.gradle/`, `bin/`, `node_modules/` và `dist/` khỏi Git và bằng chứng.
6. Trước khi nộp, kiểm tra `git log --oneline`, `git diff --stat <commit-đầu> HEAD` và `git status`. Xác nhận phạm vi thay đổi, ít nhất ba commit tiến độ sau commit gốc và cây làm việc sạch.
