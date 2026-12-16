package com.akiratochiro.life_and_money_api.card;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A compra no cartão; as parcelas são transações que apontam para ela. */
@Entity
@Table(name = "card_purchases")
public class CardPurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long cardId;
    private BigDecimal totalAmount;
    private int installmentCount;
    private LocalDate purchaseDate;
    private Instant createdAt;

    protected CardPurchase() {
    }

    CardPurchase(Long userId, Long cardId, BigDecimal totalAmount, int installmentCount, LocalDate purchaseDate) {
        this.userId = userId;
        this.cardId = cardId;
        this.totalAmount = totalAmount;
        this.installmentCount = installmentCount;
        this.purchaseDate = purchaseDate;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCardId() { return cardId; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public int getInstallmentCount() { return installmentCount; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
}
