package com.akiratochiro.life_and_money_api.transaction;

/**
 * Como a transação foi paga (decisão 38). {@code ACCOUNT} é Pix, dinheiro ou transferência, e é o que as
 * transações antigas e as receitas são. {@code DEBIT} sai do saldo como a conta, só muda o rótulo.
 * {@code CREDIT} é uma parcela de compra no cartão, que só sai do saldo quando a fatura é paga.
 */
public enum PaymentMethod {
    ACCOUNT, DEBIT, CREDIT
}
