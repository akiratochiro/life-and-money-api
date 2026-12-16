package com.akiratochiro.life_and_money_api.companyreserve;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record ReserveMovementResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        @Schema(requiredMode = REQUIRED) Long reserveId,
        @Schema(requiredMode = REQUIRED) ReserveMovement.Kind kind,
        @Schema(requiredMode = REQUIRED) BigDecimal amount,
        @Schema(requiredMode = REQUIRED) LocalDate date
) {
    static ReserveMovementResponse from(ReserveMovement movement) {
        return new ReserveMovementResponse(movement.getId(), movement.getReserveId(), movement.getKind(),
                movement.getAmount(), movement.getDate());
    }
}
