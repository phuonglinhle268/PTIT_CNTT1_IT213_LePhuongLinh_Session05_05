PHẦN 1: MÔ TẢ BỐI CẢNH & PHÂN TÍCH GIẢI PHÁP CHỊU LỖI

Bối cảnh nghiệp vụ
Trong hệ thống khách sạn R-Hotels, tác vụ áp dụng voucher tự động là một quy trình nghiệp vụ phức tạp
gồm nhiều bước (Multi-step Workflow):

Xác thực danh tính ngữ cảnh: AI phải khai thác ChatMemory để nhận diện định danh khách hàng. 
Nếu thiếu thông tin, AI phải chủ động hỏi thay vì tự ý suy diễn hoặc gọi tool sai.

Chuỗi gọi công cụ liên tiếp (Tool Chaining): AI thực hiện tra cứu danh sách voucher qua getCustomerVouchers, 
tự động suy luận để chọn mã giảm giá tối ưu nhất, sau đó kích hoạt tiếp applyVoucherToInvoice 
nhằm cập nhật dữ liệu hóa đơn.

Phân tích giải pháp phòng thủ & chịu lỗi nghiệp vụ

Nguyên tắc "No Uncaught Exceptions": Toàn bộ các phương thức @Tool không ném RuntimeException hay lỗi csdl ra ngoài.
Mọi tình huống bất thường đều được đóng gói thành các đối tượng Record Response chứa cờ isSuccess = false và message chi tiết.

Xử lý xung đột trạng thái hóa đơn (Invoice State Conflict): 
Nếu hóa đơn invoiceId đã ở trạng thái PAID (Đã thanh toán) hoặc CANCELLED (Đã hủy), 
hệ thống từ chối áp dụng voucher và trả về thông báo lỗi thân thiện để AI giải thích cho khách hàng.

Kiểm tra tính hợp lệ & Thời hạn voucher (Voucher Expiration & Constraints): 
Xác thực mã voucher còn hạn sử dụng, đúng loại phòng hoặc 
đạt giá trị đơn hàng tối thiểu trước khi ghi nhận giảm trừ vào cơ sở dữ liệu.

Đóng gói DTOs tường minh: Sử dụng Java Record kết hợp @JsonPropertyDescription chi tiết 
giúp LLM trích xuất đúng trường dữ liệu, giảm thiểu triệt để tình trạng ảo tưởng tham số (Parameter Hallucination).

PHẦN 2: SƠ ĐỒ LUỒNG XỬ LÝ DỮ LIỆU (ASCII FLOW DIAGRAM)
+--------------+               +------------------+               +----------------------+
|  User/Client |               | AI CRM Agent     |               | Database / CRM Core  |
|              |               | (Spring AI + LLM)|               | (R-Hotels System)    |
+-------+------+               +--------+---------+               +----------+-----------+
|                               |                                    |
| 1. "Áp voucher tốt nhất       |                                    |
|     cho đơn HD999"            |                                    |
+------------------------------>+                                    |
|                               | 2. Kiểm tra ChatMemory             |
|                               |    (Tìm Customer ID)               |
|                               +--+                                 |
|                                  | Chưa có ID -> Hỏi lại User      |
| 3. Cung cấp: "Mã KH: KH888"   |<-+                                 |
+------------------------------>+                                    |
|                               | 4. Đã có ID: "KH888"               |
|                               |                                    |
|                               | 5. Gọi Tool 1:                     |
|                               |    getCustomerVouchers("KH888")    |
|                               +----------------------------------->+
|                               | 6. Trả danh sách voucher:          |
|                               |    [VIP20 (-20%), WELCOME10 (-10%)]|
|                               |<-----------------------------------+
|                               |                                    |
|                               | 7. Phân tích & Chọn mã VIP20       |
|                               +--+                                 |
|                                  |                                 |
|                               |<-+                                 |
|                               | 8. Gọi Tool 2:                     |
|                               |    applyVoucherToInvoice(          |
|                               |      "HD999", "VIP20")             |
|                               +----------------------------------->+
|                               | 9. Validate & Cập nhật DB:         |
|                               |    - Check trạng thái HD: UNPAID   |
|                               |    - Trừ tiền, trả kết quả thành công
|                               |<-----------------------------------+
|                               |                                    |
|                               | 10. Tổng hợp phản hồi tự nhiên     |
| 11. "Đã áp dụng mã VIP20      |                                    |
|      giảm 20% cho đơn HD999"  |                                    |
|<------------------------------+|

PHẦN 4: PHÂN TÍCH KỸ THUẬT CHUYÊN SÂU VỀ LUỒNG GỌI TOOL LIÊN TIẾP (TOOL CHAINING)

Quá trình AI tự động lấy đầu ra của Tool 1 làm đầu vào cho Tool 2 
được thực thi qua cơ chế ReAct Loop (Reasoning + Acting) lặp tuần hoàn trong Spring AI:

Vòng lặp ReAct trong Spring AI Engine:

Lượt gọi 1 (Tra cứu Voucher): Khi người dùng yêu cầu áp voucher cho đơn HD999 và đã có customerId = "KH888", 
LLM phân tích System Prompt và quyết định sinh ra một ToolCall yêu cầu thực thi getCustomerVouchers(customerId="KH888").

Thực thi Tool 1: Spring AI chặn lệnh gọi của LLM, 
thực thi phương thức Java tương ứng và gửi ngược lại kết quả dưới dạng ToolResponseMessage 
chứa mảng JSON danh sách các vouchers (VIP20 giảm 20%, WELCOME10 giảm 10%).

Suy luận trung gian (Reasoning Step): LLM nhận danh sách JSON, so sánh giá trị giảm giá (20% > 10%), 
lọc bỏ voucher hết hạn (EXPIRED50), và chọn ra VIP20 là tối ưu nhất.

Lượt gọi 2 (Kích hoạt Tool Chaining): Thay vì dừng lại để trả lời người dùng, 
LLM nhận thấy mục tiêu ban đầu ("áp dụng voucher") chưa hoàn thành. 
Nó tự động phát sinh tiếp lệnh ToolCall thứ 2: applyVoucherToInvoice(invoiceId="HD999", voucherCode="VIP20").

Tổng hợp kết quả cuối cùng: Spring AI thực thi Tool 2 và trả về kết quả thành công kèm số tiền đã trừ. 
LLM nhận đầy đủ ngữ cảnh của cả 2 tools và tạo câu trả lời ngôn ngữ tự nhiên hoàn chỉnh cho khách hàng.

Vai trò của ChatMemory trong Tool Chaining:

Toàn bộ các lượt trao đổi trung gian (User Message, Assistant Tool Call 1, Tool Response 1, Assistant Tool Call 2, Tool Response 2) 
đều được ghi nhận vào ChatMemory.

Nhờ vậy, nếu khách hàng hỏi tiếp ở các lượt sau (ví dụ: "Tại sao không áp mã 50%?"), 
LLM vẫn nắm trọn lịch sử rằng mã 50% đã hết hạn và giải thích chính xác mà không cần truy vấn lại từ đầu.