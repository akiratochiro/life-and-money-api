package com.akiratochiro.life_and_money_api.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * As compras no cartão, do lado do cartão (decisão 38). Mora aqui e é implementada em {@code card}, como o
 * {@link GoalOwnershipChecker}: a transação precisa da compra, e o cartão precisa das transações.
 */
public interface CardPurchases {

    /** Registra a compra num cartão ativo do usuário e devolve o id; 404 se o cartão não for dele. */
    Long record(Long userId, Long cardId, BigDecimal total, int installments, LocalDate purchaseDate);

    /** Apaga a compra depois que as parcelas dela saíram. */
    void delete(Long purchaseId);
}
