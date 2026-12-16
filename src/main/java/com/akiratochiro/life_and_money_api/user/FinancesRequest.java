package com.akiratochiro.life_and_money_api.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Os três são opcionais; o saldo inicial vem sempre com a data. O saldo pode ser negativo (cheque especial). */
public record FinancesRequest(
        @Min(value = 1, message = "O dia do salário vai de 1 a 31.")
        @Max(value = 31, message = "O dia do salário vai de 1 a 31.")
        Integer salaryDay,
        @Digits(integer = 17, fraction = 2, message = "Valor inválido.")
        @Schema(description = "O saldo da conta no começo do dia openingBalanceDate")
        BigDecimal openingBalance,
        LocalDate openingBalanceDate
) {
}
