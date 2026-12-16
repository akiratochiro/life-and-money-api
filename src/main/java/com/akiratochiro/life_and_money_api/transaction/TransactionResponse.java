package com.akiratochiro.life_and_money_api.transaction;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record TransactionResponse(
        @Schema(requiredMode = REQUIRED) Long id,
        @Schema(requiredMode = REQUIRED) Long categoryId,
        Long goalId,
        @Schema(requiredMode = REQUIRED) BigDecimal amount,
        @Schema(requiredMode = REQUIRED) LocalDate transactionDate,
        String description,
        @Schema(requiredMode = REQUIRED) Instant createdAt,
        @Schema(requiredMode = REQUIRED) Instant updatedAt,
        @Schema(description = "Quando a transação veio de outra feature (uma retirada da empresa)") TransactionOrigin origin,
        @Schema(requiredMode = REQUIRED) PaymentMethod paymentMethod,
        @Schema(description = "Só no crédito") Long cardId,
        @Schema(description = "Só no crédito: a compra de que esta é uma parcela") Long cardPurchaseId,
        @Schema(description = "Só no crédito: qual parcela, a partir de 1") Integer installmentNumber,
        @Schema(description = "Só no crédito: de quantas parcelas") Integer installmentCount
) {

    public static TransactionResponse from(Transaction transaction) {
        return from(transaction, null);
    }

    public static TransactionResponse from(Transaction transaction, TransactionOrigin origin) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getCategoryId(),
                transaction.getGoalId(),
                transaction.getAmount(),
                transaction.getTransactionDate(),
                transaction.getDescription(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt(),
                origin,
                transaction.getPaymentMethod(),
                transaction.getCardId(),
                transaction.getCardPurchaseId(),
                transaction.getInstallmentNumber(),
                transaction.getInstallmentCount()
        );
    }
}