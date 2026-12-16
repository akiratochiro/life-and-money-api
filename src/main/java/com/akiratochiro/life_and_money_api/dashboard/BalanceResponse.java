package com.akiratochiro.life_and_money_api.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * O saldo disponível das finanças pessoais (decisão 39): saldo atual − compras no crédito em aberto − despesas
 * fixas do ciclo do salário. Sem saldo inicial, {@code current} e {@code available} não existem.
 */
public record BalanceResponse(
        @Schema(requiredMode = REQUIRED, description = "Hoje") LocalDate asOf,
        @Schema(requiredMode = REQUIRED, description = "Há saldo inicial: dá para calcular o saldo atual") boolean configured,
        @Schema(description = "Ausente sem saldo inicial") BalanceCurrent current,
        @Schema(requiredMode = REQUIRED) BalanceCredit credit,
        @Schema(requiredMode = REQUIRED) BalanceFixed fixed,
        @Schema(description = "saldo atual − crédito − fixas; ausente sem saldo inicial") BigDecimal available
) {
    public record BalanceCurrent(
            @Schema(requiredMode = REQUIRED) BigDecimal total,
            @Schema(requiredMode = REQUIRED) BigDecimal openingBalance,
            @Schema(requiredMode = REQUIRED) LocalDate openingBalanceDate,
            @Schema(requiredMode = REQUIRED, description = "Receitas desde o saldo inicial") BigDecimal income,
            @Schema(requiredMode = REQUIRED, description = "Despesas na conta e no débito desde o saldo inicial") BigDecimal expenses,
            @Schema(requiredMode = REQUIRED, description = "Aportes (poupança) desde o saldo inicial") BigDecimal savings,
            @Schema(requiredMode = REQUIRED, description = "Faturas de cartão pagas desde o saldo inicial") BigDecimal invoicePayments
    ) {
    }

    public record BalanceCredit(
            @Schema(requiredMode = REQUIRED, description = "O que falta pagar das faturas até a atual de cada cartão") BigDecimal total,
            @Schema(requiredMode = REQUIRED) int openInvoices
    ) {
    }

    public record BalanceFixed(
            @Schema(requiredMode = REQUIRED, description = "Contas a pagar não pagas, de cycleStart até a véspera de nextPayday")
            BigDecimal total,
            @Schema(requiredMode = REQUIRED) LocalDate cycleStart,
            @Schema(requiredMode = REQUIRED, description = "O próximo dia do salário; sem ele, o dia 1º do mês que vem") LocalDate nextPayday,
            @Schema(description = "Ausente quando o dia do salário não foi informado") Integer salaryDay,
            @Schema(requiredMode = REQUIRED) List<BalanceFixedItem> items
    ) {
    }

    public record BalanceFixedItem(
            @Schema(requiredMode = REQUIRED) Long billId,
            @Schema(requiredMode = REQUIRED) String name,
            @Schema(requiredMode = REQUIRED) LocalDate dueDate,
            @Schema(requiredMode = REQUIRED) BigDecimal amount,
            @Schema(requiredMode = REQUIRED) boolean overdue
    ) {
    }
}
