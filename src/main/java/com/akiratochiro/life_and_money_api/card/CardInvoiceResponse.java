package com.akiratochiro.life_and_money_api.card;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record CardInvoiceResponse(
        @Schema(requiredMode = REQUIRED) Long cardId,
        @Schema(requiredMode = REQUIRED) CardInvoiceSummary summary,
        @Schema(requiredMode = REQUIRED) List<InvoiceItem> items,
        @Schema(requiredMode = REQUIRED) List<CardInvoicePaymentResponse> payments
) {
    public record InvoiceItem(
            @Schema(requiredMode = REQUIRED) Long transactionId,
            @Schema(requiredMode = REQUIRED) Long purchaseId,
            @Schema(requiredMode = REQUIRED) Long categoryId,
            String description,
            @Schema(requiredMode = REQUIRED, description = "A data da parcela (a da compra, mais um mês por parcela)") LocalDate date,
            @Schema(requiredMode = REQUIRED) BigDecimal amount,
            @Schema(requiredMode = REQUIRED) int installmentNumber,
            @Schema(requiredMode = REQUIRED) int installmentCount
    ) {
    }
}
