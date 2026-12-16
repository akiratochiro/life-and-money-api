package com.akiratochiro.life_and_money_api.companyreserve;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record CompanyReserveResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        @Schema(requiredMode = REQUIRED) String name,
        @Schema(requiredMode = REQUIRED) BigDecimal targetAmount,
        LocalDate deadline,
        @Schema(requiredMode = REQUIRED, description = "Aportes − resgates até hoje") BigDecimal saved,
        @Schema(requiredMode = REQUIRED, description = "Quanto falta para o alvo; zero quando já atingido") BigDecimal remaining,
        @Schema(description = "Quanto guardar por mês até o prazo; ausente sem prazo, com prazo vencido ou já atingido")
        BigDecimal monthlyNeeded,
        @Schema(requiredMode = REQUIRED) Status status
) {
    public enum Status { IN_PROGRESS, REACHED, OVERDUE }
}
