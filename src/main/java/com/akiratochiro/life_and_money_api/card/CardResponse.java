package com.akiratochiro.life_and_money_api.card;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record CardResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        String nickname,
        @Schema(requiredMode = REQUIRED) String lastDigits,
        @Schema(requiredMode = REQUIRED) Card.Kind kind,
        @Schema(requiredMode = REQUIRED) int closingDay,
        @Schema(requiredMode = REQUIRED) int dueDay,
        @Schema(requiredMode = REQUIRED) BigDecimal limit,
        @Schema(requiredMode = REQUIRED, description = "Parcelas ainda não pagas, das faturas passadas às futuras") BigDecimal used,
        @Schema(requiredMode = REQUIRED, description = "limite − usado; negativo quando passou do limite") BigDecimal available,
        @Schema(requiredMode = REQUIRED) boolean archived,
        @Schema(requiredMode = REQUIRED, description = "A fatura em que uma compra de hoje cairia") CardInvoiceSummary currentInvoice
) {
}
