package org.example.it213_session05_bai5.controller;

import org.example.it213_session05_bai5.service.CrmSupportTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crm/agent")
public class CrmAgentController {

    private final ChatClient chatClient;

    public CrmAgentController(ChatClient.Builder builder, ChatMemory chatMemory, CrmSupportTools crmTools) {
        String systemPrompt = """
            Bạn là CRM Support Agent chuyên nghiệp của chuỗi khách sạn R-Hotels.
            Nhiệm vụ của bạn:
            1. Hỗ trợ khách hàng tra cứu thông tin và áp dụng mã giảm giá (voucher) vào đơn đặt phòng.
            2. Để thực hiện các thao tác liên quan đến mã giảm giá, bạn BẮT BUỘC phải biết mã định danh khách hàng (customerId).
               - Hãy kiểm tra lịch sử trò chuyện xem khách hàng đã cung cấp mã khách hàng (ví dụ: KH888) hay chưa.
               - Nếu CHƯA CÓ, hãy lịch sự hỏi khách hàng cung cấp mã định danh trước khi gọi bất kỳ công cụ nào.
            3. Khi đã có mã khách hàng và yêu cầu áp dụng voucher tốt nhất:
               - Bước 1: Gọi công cụ 'getCustomerVouchers' để lấy toàn bộ voucher còn hạn.
               - Bước 2: Tự phân tích để chọn ra voucher có % giảm giá cao nhất và còn hạn sử dụng.
               - Bước 3: Tự động gọi tiếp công cụ 'applyVoucherToInvoice' với mã voucher vừa chọn.
            4. Trình bày kết quả rõ ràng, thân thiện, nêu rõ số tiền ban đầu, số tiền được giảm và số tiền còn lại phải thanh toán.
            """;

        this.chatClient = builder
                .defaultSystem(systemPrompt)
                .defaultTools(crmTools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    public record ChatRequest(String message, String conversationId) {}
    public record ChatResponse(String reply, String conversationId) {}

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            return ResponseEntity.badRequest().body(new ChatResponse("Nội dung tin nhắn không được để trống.", null));
        }

        String activeConversationId = (request.conversationId() != null && !request.conversationId().isBlank())
                ? request.conversationId().trim()
                : UUID.randomUUID().toString();

        String responseContent = this.chatClient.prompt()
                .user(request.message().trim())
                .advisors(advisorSpec -> advisorSpec.param(
                        ChatMemory.CONVERSATION_ID,
                        activeConversationId
                ))
                .call()
                .content();

        return ResponseEntity.ok(new ChatResponse(responseContent, activeConversationId));
    }
}
