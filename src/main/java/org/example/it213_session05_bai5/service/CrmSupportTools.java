package org.example.it213_session05_bai5.service;


import org.example.it213_session05_bai5.dto.CrmDtos.*;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class CrmSupportTools {

    // Giả lập cơ sở dữ liệu hóa đơn nội bộ
    private static final Map<String, InvoiceData> INVOICE_DB = new HashMap<>();

    static {
        INVOICE_DB.put("HD999", new InvoiceData("HD999", "KH888", new BigDecimal("5000000"), "UNPAID", null));
        INVOICE_DB.put("HD888", new InvoiceData("HD888", "KH888", new BigDecimal("3000000"), "PAID", null));
    }

    private static class InvoiceData {
        String invoiceId;
        String customerId;
        BigDecimal amount;
        String status; // UNPAID, PAID, CANCELLED
        String appliedVoucher;

        InvoiceData(String invoiceId, String customerId, BigDecimal amount, String status, String appliedVoucher) {
            this.invoiceId = invoiceId;
            this.customerId = customerId;
            this.amount = amount;
            this.status = status;
            this.appliedVoucher = appliedVoucher;
        }
    }

    @Tool(description = "Tra cứu danh sách các mã giảm giá (voucher) còn hạn và khả dụng của khách hàng từ hệ thống CRM theo mã khách hàng.")
    public CustomerVouchersResponse getCustomerVouchers(CustomerVouchersRequest request) {
        // 1. Kiểm tra phòng thủ dữ liệu đầu vào
        if (request == null || request.customerId() == null || request.customerId().isBlank()) {
            return CustomerVouchersResponse.failure("Lỗi: Mã khách hàng (customerId) không được để trống.");
        }

        String customerId = request.customerId().trim();

        // 2. Giả lập truy vấn CRM theo Customer ID
        if ("KH888".equalsIgnoreCase(customerId)) {
            List<VoucherInfo> vouchers = List.of(
                    new VoucherInfo("VIP20", "Giảm 20% tổng hóa đơn cho khách hàng VIP", 20.0, LocalDate.now().plusMonths(1), true),
                    new VoucherInfo("WELCOME10", "Giảm 10% cho khách hàng thân thiết", 10.0, LocalDate.now().plusMonths(2), true),
                    new VoucherInfo("EXPIRED50", "Giảm 50% tri ân", 50.0, LocalDate.now().minusDays(5), false) // Đã hết hạn
            );
            return CustomerVouchersResponse.success(vouchers, "Tìm thấy " + vouchers.size() + " mã giảm giá trong hệ thống CRM của khách hàng " + customerId);
        } else {
            return CustomerVouchersResponse.failure("Không tìm thấy dữ liệu khách hàng với mã: " + customerId + " trong hệ thống CRM.");
        }
    }

    @Tool(description = "Áp dụng trực tiếp một mã giảm giá (voucher) vào hóa đơn đặt phòng cụ thể trong hệ thống để giảm trừ thanh toán.")
    public ApplyVoucherResponse applyVoucherToInvoice(ApplyVoucherRequest request) {
        // 1. Kiểm tra phòng thủ tham số đầu vào
        if (request == null) {
            return ApplyVoucherResponse.failure("Yêu cầu áp dụng voucher không hợp lệ (null request).");
        }
        if (request.invoiceId() == null || request.invoiceId().isBlank()) {
            return ApplyVoucherResponse.failure("Mã hóa đơn (invoiceId) không được để trống.");
        }
        if (request.voucherCode() == null || request.voucherCode().isBlank()) {
            return ApplyVoucherResponse.failure("Mã giảm giá (voucherCode) không được để trống.");
        }

        String invoiceId = request.invoiceId().trim();
        String voucherCode = request.voucherCode().trim().toUpperCase();

        // 2. Kiểm tra tồn tại hóa đơn
        InvoiceData invoice = INVOICE_DB.get(invoiceId);
        if (invoice == null) {
            return ApplyVoucherResponse.failure("Không tìm thấy hóa đơn mã [" + invoiceId + "] trong cơ sở dữ liệu.");
        }

        // 3. Kiểm tra logic nghiệp vụ trạng thái hóa đơn
        if ("PAID".equalsIgnoreCase(invoice.status)) {
            return ApplyVoucherResponse.failure("Hóa đơn [" + invoiceId + "] đã được thanh toán hoàn tất trước đó. Không thể áp dụng thêm voucher.");
        }
        if ("CANCELLED".equalsIgnoreCase(invoice.status)) {
            return ApplyVoucherResponse.failure("Hóa đơn [" + invoiceId + "] đã bị hủy. Không thể áp dụng voucher.");
        }
        if (invoice.appliedVoucher != null) {
            return ApplyVoucherResponse.failure("Hóa đơn [" + invoiceId + "] đã áp dụng mã [" + invoice.appliedVoucher + "] trước đó. Mỗi hóa đơn chỉ được dùng 1 voucher.");
        }

        // 4. Kiểm tra mã voucher và tính toán giá tiền sau giảm
        double discountRate;
        if ("VIP20".equals(voucherCode)) {
            discountRate = 0.20;
        } else if ("WELCOME10".equals(voucherCode)) {
            discountRate = 0.10;
        } else {
            return ApplyVoucherResponse.failure("Mã voucher [" + voucherCode + "] không hợp lệ hoặc không áp dụng được cho đơn này.");
        }

        BigDecimal originalAmount = invoice.amount;
        BigDecimal discountAmount = originalAmount.multiply(BigDecimal.valueOf(discountRate)).setScale(0, RoundingMode.HALF_UP);
        BigDecimal finalAmount = originalAmount.subtract(discountAmount);

        // 5. Cập nhật trạng thái cơ sở dữ liệu
        invoice.amount = finalAmount;
        invoice.appliedVoucher = voucherCode;

        return ApplyVoucherResponse.success(
                invoiceId,
                originalAmount,
                finalAmount,
                discountAmount,
                String.format("Áp dụng thành công mã %s cho hóa đơn %s. Đã giảm %s VND, số tiền cần thanh toán còn lại là %s VND.",
                        voucherCode, invoiceId, discountAmount, finalAmount)
        );
    }
}