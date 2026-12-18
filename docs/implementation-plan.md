# LensHub Rental · Kế hoạch triển khai và kiểm chứng

Mỗi bước dưới đây là một lần giao việc cho agent. Thực hiện theo [quy ước dự án](../.agents/rules/project-rules.md) và [đặc tả nghiệp vụ](specification.md). Các mã F1–B2 dẫn tới bảng nghiệm thu ở mục 6 của đặc tả. Mọi con số trong kế hoạch là **kết quả mong đợi**.

## Cách làm việc

1. Trước mỗi bước, đọc mục đặc tả liên quan, xem `git status --short` và xác định các tệp cần sửa. Giữ nguyên thay đổi có sẵn ngoài phạm vi.
2. Làm lần lượt từng phần việc trong bước. Kiểm tra ngay sau mỗi phần. Nếu sai, sửa và chạy lại ca vừa lỗi cùng các ca liên quan.
3. Với mỗi nhóm chức năng, ghi vào [phiếu nộp bài](../submission.md) đầu vào, trạng thái ban đầu, thao tác hoặc lệnh, mã HTTP và kết quả thực tế của cả ca thành công lẫn ca lỗi. Sau lỗi, đọc lại đơn và lịch sử để phát hiện thay đổi ngoài ý muốn.
4. Kiểm tra `git diff --cached --stat` và `git diff --cached --check`, commit riêng phần đã làm, đẩy lên `main` và đối chiếu mã commit. Báo kết quả, phần chưa kiểm chứng và dừng cho người làm bài kiểm tra trước khi chuyển bước.

## Bước 1–4 · Chuẩn bị trước khi sửa ứng dụng

| Bước | Việc cần làm | Cách kiểm tra |
|---|---|---|
| 1. Lưu bản gốc | Tạo commit đầu từ starter-kit, loại thông tin đăng nhập và tệp sinh ra khi chạy. | Đối chiếu danh sách và nội dung với ZIP gốc. `git log --reverse --oneline` phải bắt đầu bằng `52303ca`. |
| 2. Viết quy ước | Đặt quy ước tại `.agents/rules/project-rules.md`. | Kiểm tra `trigger: always_on`, cách đặt tên, phân tầng, xử lý lỗi, lệnh kiểm thử và giới hạn phạm vi sửa. |
| 3. Viết đặc tả | Mô tả hành vi, ngoại lệ và phạm vi trong `docs/specification.md`. | Đối chiếu đề 4.1–4.3. Mục 5.2 phải có câu hỏi, quyết định, lý do và ca trả sớm. |
| 4. Lập kế hoạch | Chia việc theo thứ tự phụ thuộc trong tệp này. | Mỗi bước có đầu ra và phép kiểm. Đối chiếu đủ 11 ca ở mục 6 của đặc tả và cả 6 mục của phiếu nộp. |

## Bước 5 · Phản biện mã mẫu trước khi triển khai

- Đọc `sample-agent.diff` và so sánh từng điều kiện với đặc tả, đặc biệt ở giới hạn số lần gia hạn, ngày giao nhau và bậc tính phí. Không áp dụng bản vá vào ứng dụng.
- Điền đường dẫn ba tài liệu và vị trí quyết định trả sớm vào mục 1 của `submission.md`. Ghi đúng ba lỗi vào mục 5, mỗi dòng gồm đoạn mã lỗi, hậu quả với một đơn mẫu và cách sửa.
- **Kiểm tra** từng ví dụ bằng ngày, trạng thái và giá trên dữ liệu gốc. Đối chiếu kết quả của biểu thức sai với quy tắc đúng. Lệnh `git diff 52303ca -- sample-agent.diff` phải không có đầu ra.

## Bước 6 · Lọc đơn và nhận máy (đề 4.1)

**Chuẩn bị môi trường**

1. Kiểm tra Java 17, MySQL 8, Node.js 18+ và kết nối CSDL thử nghiệm. Đối chiếu Gradle Wrapper với commit gốc trước khi chạy. Nếu bản trên máy khác, kiểm tra bản gốc trong thư mục làm việc riêng để giữ thay đổi của người dùng.
2. Chạy `.\gradlew.bat bootRun` tại `lenshub-rental/backend`. Kiểm tra `GET http://localhost:8080/api/health` trả `ok=true` và `today=2026-12-21`.
3. Tại `lenshub-rental/frontend`, chạy `npm ci` nếu cần cài thư viện, sau đó chạy `npm run dev`. Mở `http://localhost:5173` và kiểm tra danh sách thiết bị cùng đơn thuê. Áp dụng các phép kiểm ở bước 9 sau mỗi nhóm chức năng.

| Phần việc | Cách kiểm tra và điều kiện đạt |
|---|---|
| 6.1. Trong `RentalController` và `RentalService`, thêm `category`, dùng `parseStrictDate()` và xét đủ hai đầu kỳ. | F1 — lọc 22/12/2026 được #1, #3, #6, #7. Thêm `PICKED_UP` và `LENS` còn #6, #7. Ngày `2026-13-01` hoặc loại `TRIPOD` trả 400 với trường `error`. |
| 6.2. Thêm `POST /api/rentals/{id}/pickup`, kiểm tra trạng thái, kỳ thuê và lưu đơn. | F2 — nhận #1 thành công, nhận lại hoặc nhận #2 trước kỳ trả 409. ID không tồn tại trả 404. Thêm kiểm thử cho ngày cuối kỳ và ngày sau hạn. |
| 6.3. Mở rộng `frontend/src/api/rentalsApi.js` và `App.jsx` với bộ lọc loại và nút **Nhận máy**. | Thực hiện F1 và lần nhận thành công của F2 trên giao diện, xem HTTP trong Network. Giữ bộ lọc khi làm mới danh sách. Bỏ lọc và tải lại trang phải thấy #1 là `PICKED_UP`. |

**Đầu ra** gồm mã, kiểm thử và bằng chứng mục 2. Nếu đã nhận #1 khi thử API, dùng bản dữ liệu thử độc lập cho lần nhận thành công trên giao diện.

## Bước 7 · Gia hạn và lịch sử (đề 4.2)

| Phần việc | Cách kiểm tra và điều kiện đạt |
|---|---|
| 7.1. Tạo entity và repository cho `extension_logs`. Thêm `GET /api/rentals/{id}` trả đơn và lịch sử. | Khởi động trên CSDL thử từ `init.sql` gốc. Kiểm tra khóa ngoại và các cột theo đặc tả 4.2. Với #9, giữ số lần bằng 2 dù lịch sử chi tiết ban đầu rỗng. |
| 7.2. Thêm DTO, kiểm tra ngày, trạng thái, số lần và trùng lịch cho `POST /api/rentals/{id}/extend`. | E3 — #7 đến 24/12 bị chặn bởi #8, #6 đến 24/12 được phép vì #12 đã hủy. E4 — #9 và #10 trả 409, hạn không tăng trả 400. Thử thêm ngày không có thật, đơn đã hủy và ID thiếu, lần lượt nhận 400, 409 và 404. |
| 7.3. Tính phí riêng từng lần, cập nhật đơn và ghi lịch sử trong một giao dịch. | E1 — thêm 3 rồi 4 ngày cho #1, tổng phí 2.040.000đ và có 2 dòng lịch sử. E2 — từ hạn gốc, thêm 7 ngày có phí 1.860.000đ, thêm 8 ngày trả 400. Kiểm tra `rentalFee` không đổi. Khi ghi lịch sử lỗi, giao dịch phải hoàn tác. |
| 7.4. Thêm chọn ngày mới, nút **Gia hạn**, phí lần này, tổng phí và nút **Lịch sử** trên React. | Đối chiếu `fee`, `rental.extensionFee` và `history` với MySQL. Tải lại trang, kiểm tra đủ hai lần theo thứ tự và đúng ngày thực hiện. Thử lần ba, kiểm tra lịch sử không tăng. |

**Đầu ra** gồm mã, kiểm thử và bằng chứng mục 3. Chạy các ca bị từ chối của #1 khi hạn vẫn là 23/12. Tách ca thêm 7 ngày thành công khỏi chuỗi hai lần gia hạn của E1.

## Bước 8 · Trả máy và báo cáo (đề 4.3)

| Phần việc | Cách kiểm tra và điều kiện đạt |
|---|---|
| 8.1. Thêm `GET /api/reports/returns` và giao diện chọn khoảng ngày. Lọc theo ngày trả thực tế. | Chạy B1 và B2 trước khi trả thêm máy. Từ 01–21/12/2026 có 5 đơn, 3 trễ, 60%, 4.280.000đ. Riêng 18/12 có 680.000đ. Riêng 21/12 có bốn số 0. Thiếu mốc, sai ngày hoặc đảo khoảng trả 400. |
| 8.2. Thêm DTO và `POST /api/rentals/{id}/return`. Kiểm tra kiểu dữ liệu trước khi chuyển sang số nguyên. | R3 — gửi phí âm, `1.5` và `"abc"` cho #3 đều trả 400. Trả đơn chưa nhận trả 409, ID thiếu trả 404. Dùng #1 ở trạng thái gốc hoặc #2 nếu đã nhận #1 tại bước 6. |
| 8.3. Tính phí trễ, áp trần cọc, cộng hư hỏng và lưu quyết toán. | R1 và R2 — cùng phí hư hỏng 200.000đ, #10 hoàn 500.000đ, #11 thu thêm 200.000đ. Kiểm thử riêng các mốc trễ 0, 1, 2, 3 ngày và tổng phí bằng cọc. |
| 8.4. Thêm nút **Trả máy**, ô phí tùy chọn và kết quả quyết toán. Áp dụng quyết định tại đặc tả 5.2. | Trả sớm #3 với phí bỏ trống, hoàn 800.000đ, giữ tiền thuê 1.000.000đ và hạn 22/12. Tải lại thấy `RETURNED`. Gọi lại trả, nhận hoặc gia hạn đều trả 409. |
| 8.5. Đối chiếu báo cáo sau giao dịch. | Nếu ngày 21/12 chỉ có ba lần trả #10, #11 và #3 như trên, báo cáo riêng ngày này phải có 3 đơn, 2 trễ, 67%, doanh thu 5.850.000đ. Đối chiếu cả API và màn hình. |

**Đầu ra** gồm mã, kiểm thử và bằng chứng mục 4. Ghi rõ khoảng ngày, thời điểm lấy báo cáo và những giao dịch đã làm trước đó.

## Bước 9 · Kiểm thử tích hợp và hoàn thiện bằng chứng

1. Trong `lenshub-rental/backend`, chạy `.\gradlew.bat test` sau mỗi thay đổi nghiệp vụ. Kiểm tra số ca thực sự chạy và số lỗi. Nếu báo `NO-SOURCE`, ghi rõ chưa có ca kiểm thử tự động được chạy.
2. Trong `lenshub-rental/frontend`, dùng `npm run dev` để thử từng luồng trên trình duyệt và `npm run build` để kiểm tra bản dựng. Xác nhận không có lỗi ứng dụng trên Console.
3. Chạy lại từ bản dữ liệu thử riêng. Tạo đơn một ngày cho thiết bị còn trống, kiểm tra HTTP 201 và tiền thuê đúng một ngày. Đặt trùng ngày phải trả 409. Kiểm tra danh sách thiết bị, lọc trạng thái và thứ tự ID. Thử thêm một thiết bị có giá khác dữ liệu mẫu để phát hiện công thức viết cứng.
4. Rà lại mục 2–4 của phiếu nộp với phản hồi API, giao diện sau khi tải lại và dữ liệu MySQL. Mỗi nhóm phải có ca thành công và ca lỗi. Ghi rõ ca chưa chạy. Không dùng số dự kiến trong kế hoạch làm bằng chứng.

**Lưu ý về dữ liệu.** `database/init.sql` xóa toàn bộ `lenshub_db`. Chỉ nạp vào môi trường thử nghiệm có thể tạo lại, dừng backend trước khi nạp và khởi động lại sau đó. Dùng giao dịch kiểm thử có hoàn tác hoặc bộ dữ liệu riêng cho các ca cần cùng trạng thái ban đầu.

## Bước 10 · Kiểm tra Git và bàn giao

- Rà soát `git log --oneline`, `git diff --stat 52303ca HEAD`, `git ls-files` và `git status`. Kiểm tra có ít nhất ba commit tiến độ sau bản gốc. Không đưa `.env`, mật khẩu, `build/`, `.gradle/`, `bin/`, `node_modules/` hoặc `dist/` lên GitHub.
- Xác minh nguồn gốc của mọi thay đổi còn lại, đặc biệt bốn tệp Gradle Wrapper trên máy. Giữ lại thay đổi của người dùng khi xử lý khác biệt. Chỉ ghi nhận cây làm việc sạch khi `git status` xác nhận.
- Ghi kết quả Git, lệnh build và nhận xét phạm vi vào mục 6 của phiếu. Kiểm tra thông tin người làm bài, phiên bản công cụ, đường dẫn tài liệu và liên kết repository. Commit phiếu, đẩy lên GitHub rồi kiểm tra lại `git status` và so sánh `git rev-parse HEAD` với `git ls-remote origin refs/heads/main`.
- **Điều kiện bàn giao** gồm mã nguồn chạy được từ bản đã đẩy, sáu mục của phiếu có nội dung kiểm chứng được, mã commit trên máy khớp GitHub và không còn thay đổi chưa xử lý.
