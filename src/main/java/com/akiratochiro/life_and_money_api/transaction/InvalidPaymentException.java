package com.akiratochiro.life_and_money_api.transaction;

/** Forma de pagamento ou parcela que a regra recusa (422). */
public class InvalidPaymentException extends RuntimeException {
    InvalidPaymentException(String message) {
        super(message);
    }
}
