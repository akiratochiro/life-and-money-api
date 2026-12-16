package com.akiratochiro.life_and_money_api.transaction;


import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "transactions")
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long categoryId;
    private BigDecimal amount;
    private LocalDate transactionDate;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
    private Long goalId;
    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod = PaymentMethod.ACCOUNT;
    /** Só na parcela de compra no crédito (decisão 38): o cartão, a compra, e qual parcela de quantas. */
    private Long cardId;
    private Long cardPurchaseId;
    private Integer installmentNumber;
    private Integer installmentCount;

    protected Transaction(){}

    public Transaction(Long userId, Long categoryId, Long goalId, BigDecimal amount, LocalDate transactionDate, String description){
        this.userId = userId;
        this.categoryId = categoryId;
        this.goalId = goalId;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.description = normalizeDescription(description);
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getGoalId(){ return goalId;}

    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public Long getCardId() { return cardId; }
    public Long getCardPurchaseId() { return cardPurchaseId; }
    public Integer getInstallmentNumber() { return installmentNumber; }
    public Integer getInstallmentCount() { return installmentCount; }

    /** Uma parcela de compra no crédito. */
    static Transaction installment(Long userId, Long categoryId, BigDecimal amount, LocalDate date, String description,
                                   Long cardId, Long cardPurchaseId, int number, int count) {
        Transaction transaction = new Transaction(userId, categoryId, null, amount, date, description);
        transaction.paymentMethod = PaymentMethod.CREDIT;
        transaction.cardId = cardId;
        transaction.cardPurchaseId = cardPurchaseId;
        transaction.installmentNumber = number;
        transaction.installmentCount = count;
        return transaction;
    }

    /** Conta ou débito; o crédito nasce só por {@link #installment}. */
    void payWith(PaymentMethod method) {
        if (method == PaymentMethod.CREDIT || paymentMethod == PaymentMethod.CREDIT) {
            throw new IllegalStateException("A parcela no crédito não muda de forma de pagamento");
        }
        this.paymentMethod = method;
    }

    public void update(Long categoryId, Long goalId, BigDecimal amount, LocalDate transactionDate, String description){
        this.categoryId = categoryId;
        this.goalId = goalId;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.description = normalizeDescription(description);
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    private static String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.strip();
    }
}
