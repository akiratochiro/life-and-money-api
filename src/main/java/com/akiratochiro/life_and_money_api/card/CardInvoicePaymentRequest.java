package com.akiratochiro.life_and_money_api.card;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CardInvoicePaymentRequest(
        @Schema(description = "Sem ele, o que falta pagar da fatura")
        @Positive(message = "O valor precisa ser maior que zero.")
        @Digits(integer = 17, fraction = 2, message = "Valor inválido.")
        BigDecimal amount,
        @Schema(description = "Sem ela, hoje")
        LocalDate paidOn
) {
}
