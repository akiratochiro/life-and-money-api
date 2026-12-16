package com.akiratochiro.life_and_money_api.companyreserve;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompanyReserveRequest(
        @NotBlank(message = "Dê um nome à reserva.")
        @Size(max = 80, message = "O nome pode ter até 80 caracteres.")
        String name,
        @NotNull(message = "Informe quanto quer juntar.")
        @Positive(message = "O valor precisa ser maior que zero.")
        @Digits(integer = 17, fraction = 2, message = "Valor inválido.")
        BigDecimal targetAmount,
        @Schema(description = "Até quando juntar; sem prazo, a reserva não calcula quanto guardar por mês")
        LocalDate deadline
) {
}
