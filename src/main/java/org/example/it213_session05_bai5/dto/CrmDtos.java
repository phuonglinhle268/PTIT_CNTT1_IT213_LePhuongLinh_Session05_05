package org.example.it213_session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class CrmDtos {

    // Tool 1: Lấy danh sách Voucher
    public record CustomerVouchersRequest(
            @JsonProperty(required = true)
            @JsonPropertyDescription("Mã định danh duy nhất của khách hàng trong hệ thống CRM (ví dụ: KH888 hoặc CUST_001)")
            String customerId
    ) {}

    public record VoucherInfo(
            String code,
            String description,
            double discountPercentage,
            LocalDate expiryDate,
            boolean isActive
    ) {}

    public record CustomerVouchersResponse(
            boolean isSuccess,
            List<VoucherInfo> vouchers,
            String message
    ) {
        public static CustomerVouchersResponse failure(String message) {
            return new CustomerVouchersResponse(false, List.of(), message);
        }

        public static CustomerVouchersResponse success(List<VoucherInfo> vouchers, String message) {
            return new CustomerVouchersResponse(true, vouchers, message);
        }
    }

    //Tool 2: Áp dụng Voucher vào hóa đơn
    public record ApplyVoucherRequest(
            @JsonProperty(required = true)
            @JsonPropertyDescription("Mã hóa đơn đặt phòng cần áp dụng voucher (ví dụ: HD999)")
            String invoiceId,

            @JsonProperty(required = true)
            @JsonPropertyDescription("Mã giảm giá được chọn để áp dụng (ví dụ: VIP20)")
            String voucherCode
    ) {}

    public record ApplyVoucherResponse(
            boolean isSuccess,
            String invoiceId,
            BigDecimal originalAmount,
            BigDecimal finalAmount,
            BigDecimal discountAmount,
            String message
    ) {
        public static ApplyVoucherResponse failure(String message) {
            return new ApplyVoucherResponse(false, null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, message);
        }

        public static ApplyVoucherResponse success(String invoiceId, BigDecimal originalAmount, BigDecimal finalAmount, BigDecimal discountAmount, String message) {
            return new ApplyVoucherResponse(true, invoiceId, originalAmount, finalAmount, discountAmount, message);
        }
    }
}