# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 02
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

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
- Nhấn **Nhận máy** cho #1, thấy “Đã nhận máy cho đơn #1.” và “Không có đơn phù hợp.” vì cả ba bộ lọc vẫn được giữ. Nhấn **Xóa bộ lọc** rồi khởi tạo lại React, #1 hiện “Đang thuê”. Chưa kiểm tra bố cục và Console trên trình duyệt thật.
- Chạy `POST /api/rentals` với `{"deviceId":2,"customerName":"LensHub Test","startDate":"2026-12-21","endDate":"2026-12-21"}`. HTTP 201 tạo #21, tiền thuê 350.000đ. Gửi lại cùng dữ liệu nhận 409. Hai yêu cầu nhận #21 đồng thời cho một HTTP 200 và một HTTP 409. MySQL lưu #21 là `PICKED_UP`.
- Chạy `.\gradlew.bat test` trong backend. Báo cáo `RentalServiceTest` ghi 11 ca, 0 bỏ qua, 0 thất bại, 0 lỗi. Các ca bao gồm nhận vào ngày cuối kỳ và từ chối sau hạn.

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
- `.\gradlew.bat test` chạy thành công 16 ca `RentalExtensionTest` và 11 ca `RentalServiceTest`, không có ca bỏ qua hay thất bại. `npm run build` thành công. Kiểm thử React bằng jsdom với API thật qua Vite, mô phỏng mở và đóng hộp thoại. Chưa kiểm tra bố cục hoặc Console trên trình duyệt thật.

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả máy và báo cáo)

Ghi các ca: trả trễ 1–2 ngày, trả trễ từ 3 ngày, phí trễ chạm trần cọc, có phí hư hỏng, phí hư hỏng sai, trả đơn chưa nhận máy, trả sớm (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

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

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
