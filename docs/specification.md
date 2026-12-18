# LensHub Rental · Đặc tả nghiệp vụ

**Hackathon 01 · Đề 02 · Mục 4.1–4.3**

Nhân viên cửa hàng cần tìm đúng đơn, giao thiết bị, gia hạn, quyết toán khi khách trả máy và xem báo cáo theo ngày trả. Tài liệu này quy định kết quả cần đạt trên React, API và MySQL. Các ví dụ là kết quả mong đợi để đối chiếu khi kiểm thử.

## 1. Phạm vi

| Nghiệp vụ | Kết quả nhân viên cần thấy |
|---|---|
| Lọc và nhận máy | Kết hợp ba bộ lọc, nhận đúng đơn trong kỳ thuê và thấy trạng thái mới. |
| Gia hạn | Chọn hạn mới, biết phí lần này, tổng phí và xem lại từng lần đã lưu. |
| Trả máy | Nhập phí hư hỏng nếu có, biết phí trễ, tiền hoàn cọc và khoản cần thu thêm. |
| Báo cáo | Chọn khoảng ngày trả và xem số đơn, số đơn trễ, tỷ lệ trễ và doanh thu. |

**Giữ nguyên** danh sách thiết bị, tạo đơn, lọc trạng thái và kiểm tra trùng lịch khi đặt. Đơn mới có trạng thái `RESERVED`, thời hạn ban đầu từ 1 đến 14 ngày, ngày bắt đầu không trước hôm nay. Giới hạn 14 ngày áp dụng khi tạo đơn. Gia hạn tuân theo mục 4.

**Ngoài phạm vi** gồm đăng nhập, phân quyền, quản trị thiết bị hoặc khách hàng, bổ sung chức năng hủy đơn, thanh toán trực tuyến, xuất báo cáo ra tệp và thay đổi dữ liệu mẫu. Trạng thái `CANCELLED` có sẵn vẫn tham gia lọc và kiểm tra nghiệp vụ.

## 2. Quy ước chung

- Backend lấy `TODAY` từ `LENSHUB_TODAY`. Giá trị trong môi trường đề thi là `2026-12-21`. Ngày nghiệp vụ không phụ thuộc đồng hồ trình duyệt, ngày thực trên máy hay ngày do khách gửi.
- Ngày đầu vào phải đúng `YYYY-MM-DD` và tồn tại trên lịch. Kỳ thuê gồm cả hai đầu. Số ngày thuê gốc bằng `endDate - startDate + 1`. Hai khoảng trùng nhau khi `startA <= endB` và `startB <= endA`.
- Chỉ `RESERVED` và `PICKED_UP` giữ lịch của cùng một thiết bị. Đơn `CANCELLED` và `RETURNED` không giữ lịch.
- Dùng giá ngày `p = device.dailyRate` và tiền cọc đã lưu trên đơn `D = rental.deposit`. Khi tạo đơn, lấy cọc từ thiết bị và tính `rentalFee = số ngày thuê gốc × p`. Mọi số tiền là VND nguyên. Làm tròn từng khoản phí sau khi cộng các bậc giá, từ nửa đồng làm tròn lên.
- API lấy dữ liệu từ MySQL. Không viết cố định ID, giá, ngày hoặc kết quả báo cáo theo bộ mẫu. Backend kiểm tra quy tắc ngay cả khi người dùng gọi API trực tiếp.
- Thành công trả HTTP 200, riêng tạo đơn trả 201. Lỗi trả JSON `{"error":"thông báo cụ thể"}`. Dữ liệu sai trả 400, ID đơn không tồn tại trả 404, vi phạm trạng thái hoặc quy tắc nghiệp vụ trả 409. Yêu cầu thất bại phải giữ nguyên đơn và lịch sử.

| Trạng thái hiện tại | Nhận máy | Gia hạn | Trả máy |
|---|---|---|---|
| `RESERVED` | Chuyển sang `PICKED_UP` nếu trong kỳ | Giữ trạng thái nếu đủ điều kiện | 409 |
| `PICKED_UP` | 409 | Giữ trạng thái nếu đủ điều kiện | Chuyển sang `RETURNED` |
| `RETURNED` hoặc `CANCELLED` | 409 | 409 | 409 |

## 3. Lọc và nhận máy · Đề 4.1

### 3.1. Tìm đơn

`GET /api/rentals` nhận các tham số tùy chọn bên dưới. Áp dụng đồng thời tất cả điều kiện được chọn, sắp xếp theo `id` tăng dần. Trả `{"rentals":[]}` nếu không có kết quả.

| Tham số | Điều kiện |
|---|---|
| `status` | Một trong bốn trạng thái ở mục 2. |
| `category` | Loại thiết bị là `CAMERA` hoặc `LENS`. |
| `date` | Giữ đơn có `startDate <= date <= endDate`, kể cả đơn kết thúc đúng ngày lọc. |

Khi bỏ chọn một bộ lọc, React bỏ tham số tương ứng. Giá trị sai như `TRIPOD`, `2026-13-01` hoặc `2026-02-29` trả 400. Riêng bộ lọc ngày xét kỳ thuê của mọi trạng thái, kể cả đơn đã trả hoặc đã hủy.

### 3.2. Nhận máy

Nút **Nhận máy** gọi `POST /api/rentals/{id}/pickup` với ID đơn, không cần thân yêu cầu. Chỉ nhận đơn `RESERVED` khi `startDate <= TODAY <= endDate`. Nhận đúng ngày đầu hoặc cuối đều hợp lệ. Nhận sớm, quá kỳ hoặc nhận lại trả 409. Lưu trạng thái mới và trả trường `rental` chứa đơn đã cập nhật.

## 4. Gia hạn và lịch sử · Đề 4.2

Nút **Gia hạn** cho phép chọn ngày trả mới. Gửi `POST /api/rentals/{id}/extend` với JSON như `{"newEndDate":"2026-12-28"}`.

### 4.1. Điều kiện chấp nhận

Gọi `oldEndDate` là hạn ngay trước lần gia hạn, `n = newEndDate - oldEndDate` tính theo ngày. Ngày kết thúc cũ đã được tính tiền nên không cộng thêm 1 vào `n`.

| Điều kiện bị vi phạm | HTTP |
|---|---|
| Thiếu ngày, sai định dạng, ngày không tồn tại, `n <= 0` hoặc `n > 7` | 400 |
| Đơn không phải `RESERVED` hoặc `PICKED_UP` | 409 |
| `oldEndDate < TODAY` hoặc `extensionCount >= 2` | 409 |
| Một đơn khác giữ cùng thiết bị trong bất kỳ ngày nào từ `oldEndDate + 1` đến hết `newEndDate` | 409 |

Được gia hạn vào đúng hạn hiện tại hoặc trước ngày nhận máy nếu đủ điều kiện. Đơn khác bắt đầu đúng `newEndDate` gây trùng lịch. Nếu bắt đầu vào ngày kế tiếp thì không trùng. Bỏ qua chính đơn đang gia hạn.

### 4.2. Phí và dữ liệu phải lưu

Ba ngày thêm đầu tiên tính 100% giá ngày, từ ngày thứ tư tính 80%. Mỗi lần gia hạn bắt đầu lại từ bậc đầu.

```text
fee = round(min(n, 3) × p + max(n - 3, 0) × p × 0.8)
```

Trong cùng một giao dịch MySQL, cập nhật `endDate = newEndDate`, tăng `extensionCount` thêm 1, cộng `fee` vào `extensionFee` và ghi đúng một dòng lịch sử. Giữ nguyên `rentalFee`, cọc và trạng thái. Nếu ghi lịch sử thất bại, hoàn tác cả giao dịch.

Bảng `extension_logs` có khóa chính `id`, khóa ngoại `rental_id` tới `rentals.id`, hai ngày `old_end_date`, `new_end_date`, số ngày `added_days`, phí `fee` và ngày thực hiện `created_at = TODAY`. Backend phải tạo được bảng khi khởi động với CSDL từ `init.sql` gốc.

- Phản hồi gia hạn gồm `rental` đã cập nhật, `fee` của lần này và `history` theo `id` tăng dần.
- Nút **Lịch sử** gọi `GET /api/rentals/{id}` để lấy `rental` và `history` sau khi tải lại trang. Hiển thị hạn cũ, hạn mới, số ngày, phí và ngày thực hiện của từng lần.
- Đơn mẫu có thể đã có số lần và tổng phí nhưng thiếu lịch sử chi tiết. Dùng `extensionCount` trên đơn để kiểm tra giới hạn. Chỉ hiển thị các dòng đã lưu, trả `history: []` nếu chưa có dòng nào và không tự dựng giao dịch cũ.

## 5. Trả máy và báo cáo · Đề 4.3

### 5.1. Quyết toán

Nút **Trả máy** gửi `POST /api/rentals/{id}/return`. Chỉ nhận đơn `PICKED_UP`. Nếu nhân viên bỏ trống phí hư hỏng, gửi `{}` và tính `damageFee = 0`. Nếu nhập, gửi số nguyên không âm, ví dụ `{"damageFee":200000}`. Giá trị âm, số có phần lẻ hoặc dữ liệu không phải số trả 400.

Gọi `d` là số ngày trễ so với hạn hiện tại, kể cả các lần gia hạn. Hai ngày trễ đầu tính 50% giá ngày, từ ngày trễ thứ ba tính 100%.

```text
d            = max(0, TODAY - endDate)
lateFee      = min(D, round(min(d, 2) × p × 0.5 + max(d - 2, 0) × p))
totalCharge  = lateFee + damageFee
refundAmount = max(0, D - totalCharge)
extraCharge  = max(0, totalCharge - D)
```

Chỉ phí trễ chịu trần bằng tiền cọc. Nếu tổng phải thu bằng cọc, cả tiền hoàn và tiền thu thêm đều bằng 0. Tiền thuê và phí gia hạn không bị trừ lần nữa khi quyết toán cọc.

Lưu đồng thời `lateFee`, `damageFee`, `refundAmount`, `extraCharge`, `status = RETURNED` và `returned_date = TODAY`. Trả trường `rental` chứa đơn đã cập nhật. React hiển thị các khoản phí, tiền hoàn và tiền cần thu thêm. Mọi lần trả lại, nhận máy hoặc gia hạn tiếp theo đều trả 409.

### 5.2. Quyết định nghiệp vụ khi trả sớm

**Câu hỏi.** Nếu khách trả trước hạn, cửa hàng có hoàn tiền thuê hoặc phí gia hạn cho những ngày chưa dùng không?

**Quyết định.** Chấp nhận trả sớm. Giữ nguyên `rentalFee`, `extensionFee` và `endDate` đã thỏa thuận. Ghi ngày trả thực tế vào `returnedDate`. Phí trễ bằng 0. Áp dụng công thức quyết toán ở mục 5.1 với phí hư hỏng nếu có. Thiết bị được giải phóng khi đơn chuyển sang `RETURNED`.

**Lý do.** Cửa hàng đã dành thiết bị cho khách trong kỳ đã đặt và có thể đã từ chối yêu cầu khác. Tiền thuê trả cho thời gian đặt trước, còn tiền cọc dùng để quyết toán các khoản phát sinh.

**Ca kiểm tra.** Đơn #3 đang thuê đến 22/12/2026. Trả ngày 21/12/2026 với `{}` phải cho `RETURNED`, ngày trả 21/12, giữ hạn 22/12, tiền thuê 1.000.000đ, phí trễ và phí hư hỏng đều 0đ, hoàn 800.000đ, thu thêm 0đ. Báo cáo ngày 21/12 tính đơn này là trả đúng hoặc trước hạn.

### 5.3. Báo cáo theo ngày trả

React cung cấp ô **Từ ngày**, **Đến ngày** và nút **Xem báo cáo**. Gọi `GET /api/reports/returns?from=2026-12-01&to=2026-12-21`. Thiếu hoặc để trống một mốc, ngày sai hay `from > to` trả 400. Hai mốc bằng nhau tạo báo cáo một ngày.

Chỉ tính đơn `RETURNED` có `from <= returnedDate <= to`. Mỗi đơn được tính một lần, kể cả khi có nhiều dòng lịch sử gia hạn.

| Trường phản hồi | Cách tính |
|---|---|
| `returnedCount` | Số đơn thỏa điều kiện. |
| `lateCount` | Số đơn có `returnedDate > endDate`. |
| `lateRate` | Làm tròn `100 × lateCount / returnedCount` đến phần trăm nguyên. |
| `revenue` | Tổng `rentalFee + extensionFee + lateFee + damageFee` của các đơn thỏa điều kiện. |

Nếu không có đơn, trả 200 và hiển thị cả bốn chỉ số bằng 0. Loại cọc, tiền hoàn và tiền thu thêm khỏi công thức doanh thu để tránh tính trùng.

## 6. Ca nghiệm thu trên dữ liệu mẫu

Mỗi hàng bắt đầu từ trạng thái mẫu ban đầu, trừ các thao tác nối tiếp trong cùng hàng. Các ngày viết tắt dưới đây thuộc tháng 12/2026. Đây là các giá trị dự kiến, chưa phải bằng chứng chạy thực tế.

| Mã | Thao tác | Kết quả mong đợi |
|---|---|---|
| F1 | Lọc ngày 22/12, sau đó thêm `PICKED_UP` và `LENS` | Lần đầu có #1, #3, #6, #7. Sau khi kết hợp còn #6 và #7. |
| F2 | Nhận #1 rồi nhận lại. Thử nhận #2 và một ID không tồn tại | #1 thành công rồi 409. #2 trả 409 vì chưa đến ngày nhận. ID không tồn tại trả 404. |
| E1 | Gia hạn #1 đến 26/12 rồi đến 30/12 | Phí 900.000đ rồi 1.140.000đ. Tổng 2.040.000đ, đếm 2 lần và có 2 dòng sau khi tải lại. |
| E2 | Gia hạn #1 đến 30/12 hoặc 31/12 từ hạn gốc 23/12 | Thêm 7 ngày có phí 1.860.000đ. Thêm 8 ngày trả 400. |
| E3 | Gia hạn #7 đến 24/12. Gia hạn #6 đến 24/12 | #7 trùng ngày bắt đầu #8 nên trả 409. #6 được thêm 2 ngày, phí 240.000đ vì #12 đã hủy. |
| E4 | Gia hạn #9 đến 30/12, #10 đến 22/12, #1 đến 23/12 | Lần ba trả 409, đơn quá hạn trả 409, hạn không tăng trả 400. |
| R1 | Trả #10 với phí hư hỏng 200.000đ | Trễ 2 ngày, phí trễ 300.000đ, hoàn 500.000đ, thu thêm 0đ. |
| R2 | Trả #11 với phí hư hỏng 200.000đ | Trễ 5 ngày. Phí trễ tính ra 1.400.000đ, áp trần còn 1.200.000đ. Hoàn 0đ, thu thêm 200.000đ. |
| R3 | Trả #3 với `damageFee` bằng `-1`, `1.5` hoặc `"abc"`. Trả #1 khi còn `RESERVED` | Phí sai trả 400, trạng thái sai trả 409. Các đơn giữ nguyên. |
| B1 | Báo cáo từ 01/12 đến 21/12 trước khi thực hiện giao dịch mới | 5 đơn đã trả, 3 đơn trễ, 60%, doanh thu 4.280.000đ. |
| B2 | Báo cáo riêng ngày 18/12, riêng ngày 21/12, rồi từ 21/12 đến 18/12 | Ngày 18 có #15, tỷ lệ trễ 100%, doanh thu 680.000đ. Ngày 21 có bốn chỉ số bằng 0. Khoảng đảo ngược trả 400. |

Sau thao tác thành công, React giữ các bộ lọc và cập nhật danh sách theo điều kiện hiện tại. Đơn vừa đổi trạng thái có thể rời khỏi danh sách đã lọc. Sau lỗi, hiển thị thông báo và giữ dữ liệu đã lưu. Kiểm tra lại trạng thái, lịch sử và số tiền sau khi tải lại trang.

Trước bàn giao, kiểm tra tạo đơn một ngày tính đúng một ngày tiền thuê, tạo đơn trùng lịch trả 409, lọc trạng thái vẫn đúng, backend khởi động với Gradle Wrapper và dữ liệu gốc, `npm run build` thành công và trình duyệt không báo lỗi ứng dụng trên Console.
