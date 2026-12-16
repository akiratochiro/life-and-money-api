package com.akiratochiro.life_and_money_api.card;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record CardInvoicePaymentResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        @Schema(requiredMode = REQUIRED) Long cardId,
        @Schema(requiredMode = REQUIRED, example = "2026-12") YearMonth invoiceMonth,
        @Schema(requiredMode = REQUIRED) BigDecimal amount,
        @Schema(requiredMode = REQUIRED) LocalDate paidOn
) {
    static CardInvoicePaymentResponse from(InvoicePayment payment) {
        return new CardInvoicePaymentResponse(payment.getId(), payment.getCardId(), payment.getInvoiceMonth(), payment.getAmount(),
                payment.getPaidOn());
    }
}
