package com.akiratochiro.life_and_money_api.user;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "users")
public class User{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String email;
    private String passwordHash;
    private Instant createdAt;

    /** Sobe a cada troca de senha; ver {@link CredentialsVersions}. */
    private int credentialsVersion;

    /** O dia do mês em que o salário cai (decisão 37); 31 vale o último dia nos meses curtos. */
    private Integer salaryDay;
    /** O saldo da conta no começo de {@link #openingBalanceDate}; os dois existem juntos ou nenhum. */
    private BigDecimal openingBalance;
    private LocalDate openingBalanceDate;

    protected User(){}

    public User(String name, String email, String passwordHash){
        this.name = name;
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getName(){
        return name;
    }

    public String getEmail(){
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getCredentialsVersion() {
        return credentialsVersion;
    }

    public Integer getSalaryDay() {
        return salaryDay;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public LocalDate getOpeningBalanceDate() {
        return openingBalanceDate;
    }

    void changeFinances(Integer salaryDay, BigDecimal openingBalance, LocalDate openingBalanceDate) {
        this.salaryDay = salaryDay;
        this.openingBalance = openingBalance;
        this.openingBalanceDate = openingBalanceDate;
    }

    /**
     * Recebe o hash, nunca a senha: quem calcula o BCrypt é o UserService. Sobe a versão das
     * credenciais, o que invalida os access tokens emitidos antes.
     */
    void changePasswordHash(String newPasswordHash) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "passwordHash is required");
        this.credentialsVersion++;
    }

    public static String normalizeEmail(String email){
        Objects.requireNonNull(email, "email is required");
        return email.toLowerCase(Locale.ROOT).strip();
    }
}