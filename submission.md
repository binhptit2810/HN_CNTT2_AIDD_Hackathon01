# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 02
- **Họ và tên:** Đặng Thanh Bình
- **Lớp:** CNTT2
- **Link repository GitHub:** [binhptit2810/HN_CNTT2_AIDD_Hackathon01](https://github.com/binhptit2810/HN_CNTT2_AIDD_Hackathon01)
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.12, Node.js 22.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

- Quy ước dự án cho agent — [`.agents/rules/project-rules.md`](.agents/rules/project-rules.md)
- Đặc tả nghiệp vụ — [`docs/specification.md`](docs/specification.md)
- Kế hoạch triển khai và kiểm chứng — [`docs/implementation-plan.md`](docs/implementation-plan.md)

**Trả máy sớm (đề 4.3).** Mục 5.2 của [đặc tả](docs/specification.md#52-quyết-định-nghiệp-vụ-khi-trả-sớm) nêu quyết định, lý do và ca kiểm tra với đơn #3. Cửa hàng giữ nguyên tiền thuê và phí gia hạn, không tính phí trễ và quyết toán cọc theo phí hư hỏng thực tế.

---

## 2. Bằng chứng chạy thật – mục 4.1 (Lọc theo ngày, theo loại, nhận máy)

Chạy backend bằng Java 17.0.12 và Gradle Wrapper 8.10.2 từ bản gốc, với mã nguồn bước 6. MySQL 8.0.40 thử nghiệm chạy riêng trên cổng 33861. Nạp `database/init.sql` được 6 thiết bị và 20 đơn. `GET /api/health` trả HTTP 200, `ok=true`, `today=2026-12-21`.

### Lọc đơn trước khi nhận máy

Gọi API tại `http://127.0.0.1:8080`. Với phản hồi thành công, cột cuối ghi các ID trong `rentals` theo thứ tự nhận được. Với phản hồi lỗi, cột cuối ghi giá trị trường `error`.

| Yêu cầu | HTTP | Kết quả thực tế |
|---|---|---|
| `GET /api/rentals?date=2026-12-22` | 200 | `[1, 3, 6, 7]`, gồm cả #3 và #6 kết thúc ngày 22/12 |
| `GET /api/rentals?status=PICKED_UP&category=LENS&date=2026-12-22` | 200 | `[6, 7]` |
| `GET /api/rentals?category=CAMERA&date=2026-12-22` | 200 | `[1, 3]` |
| `GET /api/rentals?date=2026-12-24&status=CANCELLED&category=LENS` | 200 | `[12]` |
| `GET /api/rentals?date=2027-02-01` | 200 | `[]` |
| `GET /api/rentals?date=2026-13-01` và `GET /api/rentals?date=2026-02-29` | 400 | Cả hai trả `date is not a valid calendar date` |
| `GET /api/rentals?category=TRIPOD` | 400 | `Invalid category filter` |
| `GET /api/rentals?status=INVALID` | 400 | `Invalid status filter` |

### Nhận máy

| Yêu cầu | Trạng thái ban đầu | HTTP | Kết quả thực tế |
|---|---|---|---|
| `POST /api/rentals/1/pickup` | `RESERVED`, đúng ngày bắt đầu | 200 | `rental.status = PICKED_UP` |
| Gọi lại `POST /api/rentals/1/pickup` | `PICKED_UP` | 409 | `Only RESERVED rentals can be picked up` |
| `POST /api/rentals/2/pickup` | `RESERVED`, bắt đầu 24/12 | 409 | `Pick-up is only allowed during the rental period` |
| `POST /api/rentals/{id}/pickup` với ID 3, 12, 13 | Lần lượt `PICKED_UP`, `CANCELLED`, `RETURNED` | 409 | Cả ba trả `Only RESERVED rentals can be picked up` |
| `POST /api/rentals/999/pickup` | Không tồn tại | 404 | `Rental not found` |

Đọc lại MySQL bằng `SELECT id, status FROM rentals WHERE id IN (1,2,3,12,13) ORDER BY id`. Kết quả lần lượt là `1 PICKED_UP`, `2 RESERVED`, `3 PICKED_UP`, `12 CANCELLED`, `13 RETURNED`.

### Kiểm tra giao diện và hồi quy

- Chạy `npm run build` thành công. Kiểm thử bản React đã build bằng jsdom, gọi API thật qua Vite trên cổng 5173. Chọn ngày 22/12, trạng thái Đang thuê và loại Ống kính, bảng hiển thị #6 và #7. Đổi sang Đã đặt và Máy ảnh, bảng còn #1. Nút nhận của #2 bị vô hiệu hóa khi xem toàn bộ danh sách.
- Nhấn **Nhận máy** cho #1, thấy “Đã nhận máy cho đơn #1.” và “Không có đơn phù hợp.” vì cả ba bộ lọc vẫn được giữ. Nhấn **Xóa bộ lọc** rồi khởi tạo lại React, #1 hiện “Đang thuê”.
- Chạy `POST /api/rentals` với `{"deviceId":2,"customerName":"LensHub Test","startDate":"2026-12-21","endDate":"2026-12-21"}`. HTTP 201 tạo #21, tiền thuê 350.000đ. Gửi lại cùng dữ liệu nhận 409. Hai yêu cầu nhận #21 đồng thời cho một HTTP 200 và một HTTP 409. MySQL lưu #21 là `PICKED_UP`.
- Chạy `.\gradlew.bat test` trong backend. Báo cáo `RentalServiceTest` ghi 11 ca, 0 bỏ qua, 0 thất bại, 0 lỗi. Các ca bao gồm nhận vào ngày cuối kỳ và từ chối sau hạn.

**Kiểm tra lại trên bản tích hợp `caccf6f`.** Khởi động từ dữ liệu gốc trên MySQL thử nghiệm riêng. `GET /api/devices` trả 6 thiết bị, `GET /api/rentals` trả ID 1–20 theo thứ tự tăng dần. Trên Chrome Headless, lọc ngày 22/12 được #1, #3, #6, #7. Kết hợp Đang thuê và Ống kính còn #6, #7. Lọc riêng Đã đặt được #1, #2, #4, #5, #8, #9, #19, #20. Nhận #1 xong, bộ lọc Đã đặt vẫn được giữ và #1 rời danh sách. Bỏ lọc thấy #1 là Đang thuê. Nút nhận #2 bị vô hiệu hóa.

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Nạp lại dữ liệu gốc trên MySQL 8.0.40 thử nghiệm riêng, cổng 33861. Backend chạy với Java 17 và Gradle Wrapper 8.10.2. Sau khi khởi động, `SHOW CREATE TABLE extension_logs` cho thấy bảng InnoDB có khóa ngoại `rental_id` tham chiếu `rentals.id`.

Các ca gia hạn gọi `POST /api/rentals/{id}/extend` với `Content-Type: application/json`. Mỗi ngày mới trong bảng là giá trị của `newEndDate`, ví dụ `{"newEndDate":"2026-12-26"}`. Ngày hệ thống là 21/12/2026.

### Kiểm tra giới hạn và lịch thiết bị

| Đơn | Đầu vào | HTTP | Kết quả thực tế |
|---|---|---|---|
| #1 | `{}` hoặc `2026-2-01` | 400 | `newEndDate must be a valid YYYY-MM-DD date` |
| #1 | `2026-13-01` | 400 | `newEndDate is not a valid calendar date` |
| #1 | Từ hạn 23/12, thử `2026-12-22`, `2026-12-23` và `2026-12-31` | 400 | Cả ba trả `Extend by 1 to 7 days`. Đọc lại vẫn là 23/12, 0 lần, 0đ và lịch sử rỗng. |
| #1 | `2026-12-30` | 200 | Thêm đúng 7 ngày, phí 1.860.000đ. Sau ca này, khôi phục riêng #1 cùng lịch sử về dữ liệu gốc để thử chuỗi hai lần bên dưới. |
| #6 | `2026-12-24` | 200 | Đơn #12 đã hủy nên không giữ lịch. Thêm 2 ngày, phí 240.000đ, giữ trạng thái `PICKED_UP`. |
| #7 | `2026-12-24` | 409 | Trùng ngày bắt đầu #8. Phản hồi `Device is booked during the extension`. Hạn vẫn là 23/12. |
| #4 | `2026-12-27` rồi `2026-12-28` | 200 rồi 409 | Lần đầu thêm 2 ngày, phí 300.000đ. Ngày 28/12 trùng #5 nên chỉ có 1 dòng lịch sử. |
| #9 | `2026-12-30` | 409 | `Maximum of 2 extensions reached`. Trước khi thử, `GET /api/rentals/9` trả `extensionCount=2` dù `history=[]`. |
| #10 | `2026-12-22` | 409 | `Rental is overdue` vì hạn cũ là 19/12. |
| #12 và #13 | Lần lượt `2026-12-25` và `2026-12-11` | 409 | Đơn đã hủy và đã trả đều nhận `Only active rentals can be extended`. |
| #999 | Xem chi tiết bằng GET, sau đó thử gia hạn đến `2026-12-25` | 404 | Cả hai trả `Rental not found`. |

### Hai lần gia hạn liên tiếp trên đơn #1

Chọn **Đã đặt**, mở **Gia hạn** và xác nhận hai ngày mới lần lượt trên React. Cả hai yêu cầu trả 200. Đóng hộp thoại, khởi tạo lại React rồi mở **Lịch sử**. Kết quả từ `GET /api/rentals/1` và bảng trên giao diện khớp với truy vấn MySQL sau.

```sql
SELECT old_end_date, new_end_date, added_days, fee, created_at
FROM extension_logs WHERE rental_id = 1 ORDER BY id;
```

| Hạn cũ | Hạn mới | Số ngày thêm | Phí lần này (VND) | Ngày thực hiện |
|---|---|---:|---:|---|
| 2026-12-23 | 2026-12-26 | 3 | 900.000 | 2026-12-21 |
| 2026-12-26 | 2026-12-30 | 4 | 1.140.000 | 2026-12-21 |

Đơn giữ trạng thái `RESERVED`, tiền thuê gốc 900.000đ, tổng phí gia hạn 2.040.000đ. Bảng đơn hiển thị tổng tiền thuê 2.940.000đ. Gửi lần thứ ba tới `2026-12-31` nhận 409. Hai phản hồi GET trước và sau lần bị từ chối giống nhau.

### Tính toàn vẹn và kiểm thử

- Trên CSDL thử, dùng trigger tạm để buộc thao tác chèn vào `extension_logs` thất bại. Gia hạn #3 tới `2026-12-23` trả 500 do lỗi ghi được mô phỏng. Đọc lại #3 vẫn có hạn 22/12, số lần và phí bằng 0, không có dòng lịch sử. Đã gỡ trigger.
- Gửi đồng thời hai yêu cầu gia hạn #5 tới `2026-12-31`. Một yêu cầu trả 200, yêu cầu còn lại trả 400 vì hạn mới đã bằng hạn hiện tại. MySQL chỉ lưu một lần, phí 150.000đ.
- `.\gradlew.bat test` chạy thành công 16 ca `RentalExtensionTest` và 11 ca `RentalServiceTest`, không có ca bỏ qua hay thất bại. `npm run build` thành công. Kiểm thử React bằng jsdom với API thật qua Vite, mô phỏng mở và đóng hộp thoại.
- Trên bản tích hợp `caccf6f`, gia hạn #1 sau khi nhận máy ở mục 2. Mở lại **Lịch sử** trong Chrome Headless sau khi tải lại trang vẫn thấy đúng hai dòng 900.000đ và 1.140.000đ. MySQL lưu trạng thái `PICKED_UP`, tổng phí 2.040.000đ. Yêu cầu lần ba trả 409. Thử gia hạn đến 24/12 cho #7 và #6 trên cùng bản chạy, #7 báo trùng lịch còn #6 thành công với phí 240.000đ.

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả máy và báo cáo)

Chạy với Java 17, Gradle Wrapper 8.10.2 và MySQL 8.0.40 thử nghiệm riêng. Bắt đầu từ 20 đơn của `database/init.sql`. `GET /api/health` trả `today=2026-12-21`. Các lần gọi dưới đây thực hiện theo thứ tự, không nạp lại dữ liệu giữa các ca.

### Báo cáo trước khi trả thêm máy

Gọi `GET /api/reports/returns?from=2026-12-01&to=2026-12-21` rồi đổi hai tham số để kiểm tra biên. Cả ba khoảng hợp lệ trả HTTP 200 và hiển thị cùng kết quả trên React.

| `from` | `to` | Đã trả | Trễ | Tỷ lệ trễ | Doanh thu (VND) |
|---|---|---:|---:|---:|---:|
| 2026-12-01 | 2026-12-21 | 5 | 3 | 60% | 4.280.000 |
| 2026-12-18 | 2026-12-18 | 1 | 1 | 100% | 680.000 |
| 2026-12-21 | 2026-12-21 | 0 | 0 | 0% | 0 |

### Các yêu cầu bị từ chối

| Đầu vào | HTTP | Kết quả thực tế trong trường `error` |
|---|---|---|
| Báo cáo chỉ có `to=2026-12-21` hoặc thêm `from=` rỗng | 400 | `from must be a valid YYYY-MM-DD date` |
| Báo cáo với `from=2026-12-01`, thiếu `to` hoặc `to=bad` | 400 | `to must be a valid YYYY-MM-DD date` |
| `from=2026-02-29&to=2026-12-21` | 400 | `from is not a valid calendar date` |
| `from=2026-12-21&to=2026-12-18` | 400 | `from must not be after to` |
| `POST /api/rentals/3/return` với `damageFee` lần lượt là `-1`, `1.5`, `"abc"`, `"1000"`, `true`, `2147483648` | 400 | `damageFee must be a non-negative integer`. Đọc lại #3 trước và sau cho kết quả giống nhau. |
| `POST /api/rentals/{id}/return` với `{}` cho #1 chưa nhận, #12 đã hủy, #13 đã trả | 409 | `Only PICKED_UP rentals can be returned` |
| `POST /api/rentals/999/return` với `{}` | 404 | `Rental not found` |

### Quyết toán và kiểm tra sau khi trả

Nhấn **Trả máy** rồi **Xác nhận trả máy** trên React. Cả ba yêu cầu `POST /api/rentals/{id}/return` trả 200, trạng thái `RETURNED` và `returnedDate=2026-12-21`. Các khoản dưới đây tính bằng VND.

| Đơn | JSON gửi đi | So với hạn trả | Phí trễ | Phí hư hỏng | Hoàn cọc | Thu thêm |
|---|---|---|---:|---:|---:|---:|
| #10 | `{"damageFee":200000}` | Trễ 2 ngày | 300.000 | 200.000 | 500.000 | 0 |
| #11 | `{"damageFee":200000}` | Trễ 5 ngày | 1.200.000 | 200.000 | 0 | 200.000 |
| #3 | `{}` | Sớm 1 ngày | 0 | 0 | 800.000 | 0 |

Đơn #11 có phí trễ tính theo bậc là 1.400.000đ, hệ thống giới hạn ở mức cọc 1.200.000đ. Đơn #3 giữ hạn 22/12 và tiền thuê 1.000.000đ theo đặc tả mục 5.2. Sau khi khởi tạo lại React, nút **Quyết toán** hiển thị đúng các khoản đã lưu.

Với từng đơn #10, #11 và #3, gọi lại `POST` tới `/return`, `/pickup` và `/extend` (ngày mới `2026-12-23`) dưới `/api/rentals/{id}`. Cả 9 yêu cầu đều trả 409. Kết quả `GET /api/rentals/{id}` trước và sau các yêu cầu này giống nhau.

### Đối chiếu báo cáo với MySQL

```sql
SELECT COUNT(*), SUM(returned_date > end_date),
       ROUND(AVG(returned_date > end_date) * 100),
       SUM(rental_fee + extension_fee + late_fee + damage_fee)
FROM rentals
WHERE status = 'RETURNED' AND returned_date = '2026-12-21';
```

Sau ba lần trả trên, MySQL cho `3, 2, 67, 5850000`. API và React đều hiển thị 3 đơn, 2 trễ, 67%, doanh thu 5.850.000đ cho ngày 21/12. API báo cáo từ 01/12 đến 21/12 trả 8 đơn, 5 trễ, 63%, doanh thu 10.130.000đ.

Sau đó gia hạn #6 tới 23/12 rồi 24/12 và gửi hai yêu cầu trả đồng thời với `{}`. Một yêu cầu trả 200, một trả 409. Đơn có 2 dòng lịch sử, giữ 360.000đ tiền thuê và 240.000đ phí gia hạn, hoàn cọc 500.000đ. Báo cáo 21/12 tăng đúng 1 đơn và 600.000đ, thành 4 đơn, 2 trễ, 50%, doanh thu 6.450.000đ.

Chạy `.\gradlew.bat test` thành công 52 ca, gồm 25 ca `RentalReturnTest` với các mốc trễ 0, 1, 2, 3 và 5 ngày, kể cả trường hợp tổng phí bằng cọc. `npm run build` thành công. Đã kiểm thử React bằng jsdom với API thật qua Vite, mô phỏng mở và đóng hộp thoại.

### Kiểm thử tích hợp trên bản GitHub `caccf6f` (bước 9)

Chạy lại từ bản mã sạch với Gradle Wrapper 8.10.2, Java 17.0.12, MySQL 8.0.40, Node.js 22.18.0 và npm 10.9.3. Đây là lượt kiểm tra riêng, nối tiếp thao tác trên bản tích hợp ở mục 2–3. Trong lượt này #6 đã gia hạn và vẫn đang thuê.

| Phép kiểm | Kết quả ghi nhận |
|---|---|
| Backend · `.\gradlew.bat clean test` rồi `.\gradlew.bat bootRun` | 11 ca cho bộ lọc và nhận máy, 16 ca gia hạn, 25 ca trả máy và báo cáo. Tổng 52 ca, 0 lỗi, 0 thất bại, 0 bỏ qua. `/api/health` trả `ok=true`, `today=2026-12-21`. |
| Frontend · `npm ci`, `npm run build`, `npm run dev -- --strictPort` | Vite 5.4.21 build thành công 35 module. Gọi qua cổng 5173 với `date=2026-12-22` thấy #1, #3, #6, #7 trước khi thay đổi dữ liệu. |
| Chrome Headless 159 · bản React đã build, API thật và MySQL | 6 ca Karma chạy thành công qua 4 lượt. Không ghi nhận `console.error`, lỗi JavaScript hoặc Promise bị từ chối mà không được xử lý. Bộ kiểm thử trình duyệt chạy trong thư mục tạm, không thêm thư viện vào dự án. |
| Trả lần lượt #10, #11, #3 với phí hư hỏng 200.000đ, 200.000đ và bỏ trống | Màn hình quyết toán khớp bảng trên. Báo cáo 21/12 tự cập nhật từ 0 lên 3 đơn, 2 trễ, 67%, 5.850.000đ. Sau khi tải lại, báo cáo vẫn khớp và 9 yêu cầu thao tác lại trên ba đơn đều trả 409. |

#### Đối chiếu với thiết bị có giá lẻ

Sau ba lần trả trên, thêm dữ liệu **chỉ trong MySQL thử nghiệm** bằng lệnh dưới đây. Không thay đổi `database/init.sql`.

```sql
INSERT INTO devices (id, name, category, daily_rate, deposit)
VALUES (87, 'Lens QA 87', 'LENS', 123457, 457000);
```

| Thao tác theo thứ tự | Kết quả thực tế |
|---|---|
| Tạo đơn cho thiết bị #87, khách `QA Lens 87`, từ 21/12/2026 đến 21/12/2026. Đặt lại cùng ngày. | HTTP 201 tạo #21, tiền thuê 123.457đ, cọc 457.000đ. Lần đặt trùng trả 409. |
| Nhận máy #21, gia hạn tới 27/12, sau đó trả sớm ngày 21/12 với phí hư hỏng 470.000đ. | Thêm 6 ngày, phí 666.668đ. Giữ nguyên tiền thuê và phí gia hạn. Phí trễ 0đ, hoàn 0đ, thu thêm 13.000đ. React và MySQL cùng ghi nhận 4 đơn trả ngày 21/12, 2 trễ, 50%, doanh thu 7.110.125đ. |
| Đặt lại thiết bị #87 ngày 21/12 sau khi trả. Gia hạn đơn mới tới 29/12 rồi thử 28/12. | Tạo #22 thành công. Thêm 8 ngày trả 400. Thêm 7 ngày trả 200, phí 765.433đ. Đặt trùng ngày cuối 28/12 trả 409. Đặt ngày 29/12 trả 201 tạo #23. |
| Thêm đơn thử #87 ở trạng thái `PICKED_UP` cho thiết bị #87, thuê riêng 20/12 với tiền thuê 123.457đ và cọc 457.000đ. Gọi `POST /api/rentals/87/return` với `{}`. | HTTP 200. Trễ một ngày, phí 61.728,5đ làm tròn thành 61.729đ, hoàn 395.271đ. Báo cáo 21/12 lúc này có 5 đơn, 3 trễ, 60%, doanh thu 7.295.311đ. |

**Sau khi khởi động lại backend**, mở lại báo cáo, lịch sử và quyết toán #21 ở độ rộng 360, 390, 768, 781, 1024 và 1440 px. Cả sáu lần đều thấy doanh thu 7.295.311đ, phí gia hạn #21 là 666.668đ và khoản thu thêm 13.000đ. Đo chiều rộng trang không thấy tràn ngang. Bảng đơn cuộn riêng khi không đủ chỗ.

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

Ba lỗi đều nằm trong `RentalService.extendRental()`. Số dòng dưới đây tính theo [bản vá mẫu](sample-agent.diff). Các ví dụ dùng [dữ liệu gốc](lenshub-rental/database/init.sql) với ngày hệ thống `2026-12-21`.

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | **Dòng 294** · `rental.getExtensionCount() > MAX_EXTENSION_COUNT` | Đơn #9 đã gia hạn 2 lần. Khi đổi hạn từ 29/12 sang 30/12, điều kiện `2 > 2` sai nên mã vẫn cho gia hạn lần thứ ba và tăng bộ đếm lên 3. | Dùng `rental.getExtensionCount() >= MAX_EXTENSION_COUNT`. Khi đã đủ 2 lần, trả HTTP 409 trước khi cập nhật đơn hoặc ghi lịch sử. |
| 2 | **Dòng 299** · `other.getStartDate().isBefore(newEndDate)` | Gia hạn đơn #7 từ 23/12 đến 24/12 trùng ngày bắt đầu đơn #8. Hai ngày bằng nhau nên `isBefore` trả về `false`. Mã cho cả hai đơn giữ cùng ống kính Sigma 35mm Art ngày 24/12. | Dùng `!other.getStartDate().isAfter(newEndDate) && other.getEndDate().isAfter(oldEndDate)` để xét cả ngày cuối của khoảng gia hạn. Trường hợp này phải trả HTTP 409. |
| 3 | **Dòng 307** · `Math.round(dailyRate * 0.8 * addedDays)` | Gia hạn đơn #1 từ 23/12 đến 28/12 thêm 5 ngày với giá 300.000đ/ngày. Mã giảm 20% cho cả 5 ngày, chỉ thu 1.200.000đ, thiếu 180.000đ. | Giữ nguyên nhánh 1–3 ngày. Với 4–7 ngày, tính `Math.round(3.0 * dailyRate + (addedDays - 3) * dailyRate * 0.8)`. Phí đúng là 3 × 300.000đ + 2 × 240.000đ = **1.380.000đ**. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Các lệnh Git dưới đây chạy tại thư mục gốc trên nhánh `main`, ở commit `8108fa3` trước khi điền thông tin cá nhân và chèn kết quả vào phiếu này. Commit bàn giao chỉ cập nhật `submission.md`.

### Lịch sử commit

```text
git log --oneline
8108fa3 test: document integrated rental workflows and browser checks
caccf6f feat: settle rental returns and report late rates and revenue by return date
c405c17 feat: extend rentals with tiered fees and persistent extension history
30e22a8 feat: filter rentals by inclusive date and device category and validate pickup
6d097e0 docs: link preparation files and review three rental extension defects
fde7909 docs: plan LensHub implementation and acceptance checks
f17ba13 docs: specify rental workflows, early returns and acceptance cases
c1e8267 docs: define LensHub project rules for Antigravity
52303ca chore: import original LensHub starter kit
```

### Phạm vi thay đổi

```text
git diff --stat 52303ca HEAD
 .agents/rules/project-rules.md                     |  35 ++++
 docs/implementation-plan.md                        |  80 ++++++++
 docs/specification.md                              | 151 +++++++++++++++
 .../com/lenshub/controller/RentalController.java   |  28 ++-
 .../com/lenshub/controller/ReportController.java   |  25 +++
 .../java/com/lenshub/dto/ExtendRentalRequest.java  |   3 +
 .../main/java/com/lenshub/dto/RentalDetail.java    |  11 ++
 .../java/com/lenshub/dto/ReturnRentalRequest.java  |  24 +++
 .../main/java/com/lenshub/dto/ReturnReport.java    |   7 +
 .../main/java/com/lenshub/model/ExtensionLog.java  |  52 ++++++
 .../lenshub/repository/ExtensionLogRepository.java |   9 +
 .../com/lenshub/repository/RentalRepository.java   |  20 ++
 .../java/com/lenshub/service/RentalService.java    | 155 +++++++++++++--
 .../com/lenshub/service/RentalExtensionTest.java   | 121 ++++++++++++
 .../java/com/lenshub/service/RentalReturnTest.java | 127 +++++++++++++
 .../com/lenshub/service/RentalServiceTest.java     | 100 ++++++++++
 lenshub-rental/frontend/src/App.jsx                | 207 ++++++++++++++++-----
 lenshub-rental/frontend/src/ExtensionDialog.jsx    | 109 +++++++++++
 lenshub-rental/frontend/src/ReturnDialog.jsx       |  75 ++++++++
 lenshub-rental/frontend/src/ReturnReport.jsx       |  55 ++++++
 lenshub-rental/frontend/src/api/rentalsApi.js      |  36 +++-
 lenshub-rental/frontend/src/styles.css             |  73 +++++++-
 submission.md                                      | 186 +++++++++++++++---
 23 files changed, 1591 insertions(+), 98 deletions(-)
```

So với starter-kit, 23 tệp thay đổi thuộc tài liệu, phiếu nộp, mã backend, kiểm thử và giao diện cho các mục 4.1–4.3. Không có thay đổi ngoài phạm vi, các tệp `database/init.sql`, `sample-agent.diff` và Gradle Wrapper giữ nguyên nội dung của commit đầu.

### Trạng thái kho mã

```text
git status
On branch main
Your branch is up to date with 'origin/main'.

nothing to commit, working tree clean
```

Kiểm tra `git ls-files` và danh sách đường dẫn trong lịch sử commit không thấy `.env`, `build/`, `.gradle/`, `bin/`, `node_modules/` hay `dist/`. Tệp cấu hình mẫu được lưu trong Git là `lenshub-rental/.env.example`.

### Kiểm thử backend và build frontend

Chạy `.\gradlew.bat --console=plain test --rerun-tasks` tại `lenshub-rental/backend` với Java 17.0.12 và Gradle Wrapper 8.10.2. Đọc kết quả từ các tệp XML trong `build/test-results/test/`.

```text
BUILD SUCCESSFUL in 5s
4 actionable tasks: 4 executed
com.lenshub.service.RentalExtensionTest 16 tests 0 failed 0 errors 0 skipped
com.lenshub.service.RentalReturnTest 25 tests 0 failed 0 errors 0 skipped
com.lenshub.service.RentalServiceTest 11 tests 0 failed 0 errors 0 skipped
```

Chạy `npm run build` tại `lenshub-rental/frontend` với Node.js 22.18.0 và npm 10.9.3.

```text
> lenshub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 35 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-BPTY4LXJ.css    3.29 kB │ gzip:  1.18 kB
dist/assets/index-CZV9rw59.js   156.17 kB │ gzip: 50.11 kB
✓ built in 634ms
```
