package com.akiratochiro.life_and_money_api.user;

/** Dia do salário ou saldo inicial que a regra recusa (422). */
public class InvalidFinancesException extends RuntimeException {
    InvalidFinancesException(String message) {
        super(message);
    }
}
