package com.akiratochiro.life_and_money_api.companyreserve;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReserveMovementRequest(
        @NotNull(message = "Escolha entre guardar e resgatar.")
        ReserveMovement.Kind kind,
        @NotNull(message = "Informe o valor.")
        @Positive(message = "O valor precisa ser maior que zero.")
        @Digits(integer = 17, fraction = 2, message = "Valor inválido.")
        BigDecimal amount,
        @NotNull(message = "Informe a data.")
        LocalDate date
) {
}
