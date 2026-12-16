package com.akiratochiro.life_and_money_api.transaction;

import com.akiratochiro.life_and_money_api.category.CategoryType;

import java.math.BigDecimal;

/** A soma das transações de um tipo de categoria com uma forma de pagamento. */
public record MethodTotal(CategoryType type, PaymentMethod method, BigDecimal total) {
}
