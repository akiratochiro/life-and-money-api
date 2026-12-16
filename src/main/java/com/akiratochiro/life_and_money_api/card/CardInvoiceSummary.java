package com.akiratochiro.life_and_money_api.card;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record CardInvoiceSummary(
        @Schema(requiredMode = REQUIRED, example = "2026-12", description = "O mês em que a fatura fecha") YearMonth month,
        @Schema(requiredMode = REQUIRED) LocalDate closingDate,
        @Schema(requiredMode = REQUIRED) LocalDate dueDate,
        @Schema(requiredMode = REQUIRED, description = "Soma das parcelas da fatura") BigDecimal total,
        @Schema(requiredMode = REQUIRED) BigDecimal paid,
        @Schema(requiredMode = REQUIRED, description = "total − pago, nunca negativo") BigDecimal remaining,
        @Schema(requiredMode = REQUIRED) Status status
) {
    /**
     * OPEN: ainda recebe compras. CLOSED: fechou e falta pagar, no prazo. PAID: nada a pagar. OVERDUE: venceu
     * sem o pagamento completo.
     */
    public enum Status { OPEN, CLOSED, PAID, OVERDUE }
}
