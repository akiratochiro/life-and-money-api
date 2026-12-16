package com.akiratochiro.life_and_money_api.card;

public class CardNotFoundException extends RuntimeException {
    public CardNotFoundException() {
        super("Cartão não encontrado.");
    }
}
