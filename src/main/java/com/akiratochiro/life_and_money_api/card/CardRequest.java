package com.akiratochiro.life_and_money_api.card;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CardRequest(
        @Size(max = 40, message = "O apelido pode ter até 40 caracteres.")
        String nickname,
        @NotNull(message = "Informe os 4 últimos dígitos.")
        @Pattern(regexp = "^[0-9]{4}$", message = "Informe os 4 últimos dígitos, só números.")
        String lastDigits,
        @NotNull(message = "Escolha se o cartão é físico ou virtual.")
        Card.Kind kind,
        @NotNull(message = "Informe o dia do fechamento.")
        @Min(value = 1, message = "O dia vai de 1 a 31.")
        @Max(value = 31, message = "O dia vai de 1 a 31.")
        Integer closingDay,
        @NotNull(message = "Informe o dia do vencimento.")
        @Min(value = 1, message = "O dia vai de 1 a 31.")
        @Max(value = 31, message = "O dia vai de 1 a 31.")
        Integer dueDay,
        @NotNull(message = "Informe o limite.")
        @Positive(message = "O limite precisa ser maior que zero.")
        @Digits(integer = 17, fraction = 2, message = "Valor inválido.")
        BigDecimal limit
) {
}
