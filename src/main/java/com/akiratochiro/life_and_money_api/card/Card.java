package com.akiratochiro.life_and_money_api.card;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Um cartão de crédito (decisão 38): os 4 últimos dígitos, físico ou virtual, fechamento, vencimento e limite. */
@Entity
@Table(name = "cards")
public class Card {

    public enum Kind { PHYSICAL, VIRTUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String nickname;
    private String lastDigits;
    @Enumerated(EnumType.STRING)
    private Kind kind;
    private int closingDay;
    private int dueDay;
    @Column(name = "credit_limit")
    private BigDecimal limit;
    private boolean archived;
    private Instant createdAt;

    protected Card() {
    }

    Card(Long userId, String nickname, String lastDigits, Kind kind, int closingDay, int dueDay, BigDecimal limit) {
        this.userId = userId;
        this.createdAt = Instant.now();
        change(nickname, lastDigits, kind, closingDay, dueDay, limit);
    }

    void change(String nickname, String lastDigits, Kind kind, int closingDay, int dueDay, BigDecimal limit) {
        this.nickname = nickname == null || nickname.isBlank() ? null : nickname.strip();
        this.lastDigits = lastDigits;
        this.kind = kind;
        this.closingDay = closingDay;
        this.dueDay = dueDay;
        this.limit = limit;
    }

    void archive(boolean archived) {
        this.archived = archived;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getNickname() { return nickname; }
    public String getLastDigits() { return lastDigits; }
    public Kind getKind() { return kind; }
    public int getClosingDay() { return closingDay; }
    public int getDueDay() { return dueDay; }
    public BigDecimal getLimit() { return limit; }
    public boolean isArchived() { return archived; }

    InvoiceCalendar calendar() {
        return new InvoiceCalendar(closingDay, dueDay);
    }

    /** "Nubank •••• 1234" ou "•••• 1234". */
    String label() {
        return (nickname == null ? "" : nickname + " ") + "•••• " + lastDigits;
    }
}
