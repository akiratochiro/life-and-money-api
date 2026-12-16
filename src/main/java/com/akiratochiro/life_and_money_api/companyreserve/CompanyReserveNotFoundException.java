package com.akiratochiro.life_and_money_api.companyreserve;

public class CompanyReserveNotFoundException extends RuntimeException {
    public CompanyReserveNotFoundException() {
        super("Reserva não encontrada.");
    }
}
