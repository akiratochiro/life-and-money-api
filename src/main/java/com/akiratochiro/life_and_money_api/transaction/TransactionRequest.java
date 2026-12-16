package com.akiratochiro.life_and_money_api.transaction;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequest(
        @NotNull(message = "Escolha uma categoria.")
        Long categoryId,

        @Schema(description = "Meta de poupança a creditar; apenas para categorias do tipo SAVING")
        Long goalId,

        @NotNull(message = "Informe o valor.")
        @Positive(message = "O valor deve ser maior que zero.")
        @Digits(integer = 17, fraction = 2, message = "O valor deve ter no máximo duas casas decimais.")
        BigDecimal amount,

        @NotNull(message = "Informe a data.")
        LocalDate transactionDate,

        @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres.")
        String description,

        @Schema(description = "Sem ela, ACCOUNT (Pix, dinheiro ou conta). CREDIT pede o cartão e cria uma transação por parcela")
        PaymentMethod paymentMethod,

        @Schema(description = "O cartão da compra no crédito")
        Long cardId,

        @Schema(description = "Em quantas vezes, de 1 a 24; sem ele, à vista. O valor é o total da compra")
        @Min(value = 1, message = "Parcele em 1 a 24 vezes.")
        @Max(value = 24, message = "Parcele em 1 a 24 vezes.")
        Integer installments
) {
    /** O que as features que lançam por conta própria (contas, retiradas) usam: à vista, na conta. */
    public TransactionRequest(Long categoryId, Long goalId, BigDecimal amount, LocalDate transactionDate, String description) {
        this(categoryId, goalId, amount, transactionDate, description, null, null, null);
    }

    PaymentMethod method() {
        return paymentMethod == null ? PaymentMethod.ACCOUNT : paymentMethod;
    }
}
