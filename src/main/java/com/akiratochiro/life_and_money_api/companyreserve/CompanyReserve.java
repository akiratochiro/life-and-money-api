package com.akiratochiro.life_and_money_api.companyreserve;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Uma reserva da empresa (decisão 36): nome, quanto juntar e, se houver, até quando. */
@Entity
@Table(name = "company_reserves")
public class CompanyReserve {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long companyId;
    private String name;
    private BigDecimal targetAmount;
    private LocalDate deadline;
    private Instant createdAt;

    protected CompanyReserve() {
    }

    CompanyReserve(Long userId, Long companyId, String name, BigDecimal targetAmount, LocalDate deadline) {
        this.userId = userId;
        this.companyId = companyId;
        this.createdAt = Instant.now();
        change(name, targetAmount, deadline);
    }

    void change(String name, BigDecimal targetAmount, LocalDate deadline) {
        this.name = name.strip();
        this.targetAmount = targetAmount;
        this.deadline = deadline;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getCompanyId() { return companyId; }
    public String getName() { return name; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public LocalDate getDeadline() { return deadline; }
}
