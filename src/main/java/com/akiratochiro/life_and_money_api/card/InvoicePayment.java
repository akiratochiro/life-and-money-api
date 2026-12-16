package com.akiratochiro.life_and_money_api.card;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

/** Um pagamento de fatura: é ele que tira as compras no crédito do saldo atual. */
@Entity
@Table(name = "card_invoice_payments")
public class InvoicePayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long cardId;
    private LocalDate invoiceMonth;
    private BigDecimal amount;
    private LocalDate paidOn;
    private Instant createdAt;

    protected InvoicePayment() {
    }

    InvoicePayment(Long userId, Long cardId, YearMonth invoiceMonth, BigDecimal amount, LocalDate paidOn) {
        this.userId = userId;
        this.cardId = cardId;
        this.invoiceMonth = invoiceMonth.atDay(1);
        this.amount = amount;
        this.paidOn = paidOn;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCardId() { return cardId; }
    public YearMonth getInvoiceMonth() { return YearMonth.from(invoiceMonth); }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getPaidOn() { return paidOn; }
}
