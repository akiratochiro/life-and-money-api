package com.akiratochiro.life_and_money_api.user;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record UserResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        @Schema(requiredMode = REQUIRED) String name,
        @Schema(requiredMode = REQUIRED) String email,
        @Schema(requiredMode = REQUIRED) Instant createdAt,
        @Schema(description = "Dia do mês em que o salário cai (1 a 31); ausente se não informado") Integer salaryDay,
        @Schema(description = "Saldo da conta no começo de openingBalanceDate; ausente se não informado") BigDecimal openingBalance,
        LocalDate openingBalanceDate
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getCreatedAt(),
                user.getSalaryDay(),
                user.getOpeningBalance(),
                user.getOpeningBalanceDate()
        );
    }
}
