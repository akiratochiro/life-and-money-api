package com.akiratochiro.life_and_money_api.companyreserve;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Um aporte (entra na reserva) ou um resgate (sai dela, de volta ao disponível do caixa). */
@Entity
@Table(name = "company_reserve_movements")
public class ReserveMovement {

    public enum Kind { DEPOSIT, WITHDRAWAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long reserveId;
    @Enumerated(EnumType.STRING)
    private Kind kind;
    private BigDecimal amount;
    private LocalDate date;
    private Instant createdAt;

    protected ReserveMovement() {
    }

    ReserveMovement(Long userId, Long reserveId, Kind kind, BigDecimal amount, LocalDate date) {
        this.userId = userId;
        this.reserveId = reserveId;
        this.kind = kind;
        this.amount = amount;
        this.date = date;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getReserveId() { return reserveId; }
    public Kind getKind() { return kind; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getDate() { return date; }

    /** O efeito no saldo da reserva: o aporte soma, o resgate subtrai. */
    BigDecimal signedAmount() {
        return kind == Kind.DEPOSIT ? amount : amount.negate();
    }
}
