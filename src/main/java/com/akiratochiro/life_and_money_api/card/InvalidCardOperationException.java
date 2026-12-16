package com.akiratochiro.life_and_money_api.card;

/** Uma operação de cartão ou fatura que a regra recusa. {@code conflict} separa o 409 do 422. */
public class InvalidCardOperationException extends RuntimeException {

    private final boolean conflict;

    InvalidCardOperationException(String message, boolean conflict) {
        super(message);
        this.conflict = conflict;
    }

    public boolean isConflict() {
        return conflict;
    }
}
