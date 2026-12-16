package com.akiratochiro.life_and_money_api.companyreserve;

/** Um aporte ou resgate que a regra recusa (422). */
public class InvalidReserveMovementException extends RuntimeException {
    InvalidReserveMovementException(String message) {
        super(message);
    }
}
