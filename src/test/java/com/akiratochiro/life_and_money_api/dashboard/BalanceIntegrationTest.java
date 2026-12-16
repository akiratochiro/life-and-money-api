package com.akiratochiro.life_and_money_api.dashboard;

import com.akiratochiro.life_and_money_api.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O saldo disponível (decisão 39). Hoje: 16/12/2026; salário todo dia 5, então o ciclo vai de 05/12 a 04/01. */
class BalanceIntegrationTest extends IntegrationTest {

    @BeforeEach
    void fixToday() {
        clock.setTo(Instant.parse("2026-12-16T15:00:00Z"));
    }

    /**
     * Saldo inicial de 1.000 em 01/12. + 3.000 de salário − 200 na conta − 50 no débito − 300 guardados − 200 da
     * fatura de 12/2026 paga = 3.250. No crédito: 600 em 3x em 20/11 (200 por fatura: 12/2026, 01/2027 e 02/2027) e
     * 100 à vista em 10/12 (01/2027); a de 12/2026 está paga, a de 02/2027 é futura, então faltam 300. Fixas do
     * ciclo: Internet (120, dia 20) e Condomínio (500, dia 3 de janeiro) = 620. Disponível = 3.250 − 300 − 620 = 2.330.
     */
    @Test
    void theAvailableIsTheBalanceMinusOpenCreditMinusTheCyclesBills() throws Exception {
        Long ana = register("saldo.disponivel@test.dev");
        mockMvc.perform(put("/users/me/finances").with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"salaryDay\": 5, \"openingBalance\": 1000, \"openingBalanceDate\": \"2026-12-01\"}"))
                .andExpect(status().isOk());
        Long salary = createCategory(ana, "Salário da firma", "INCOME");
        Long expense = createCategory(ana, "Dia a dia", "EXPENSE");
        Long saving = createCategory(ana, "Caixinha", "SAVING");

        transaction(ana, salary, "3000", "2026-12-05", "ACCOUNT", null, null);
        transaction(ana, expense, "200", "2026-12-06", "ACCOUNT", null, null);
        transaction(ana, expense, "50", "2026-12-07", "DEBIT", null, null);
        transaction(ana, saving, "300", "2026-12-08", "ACCOUNT", null, null);
        transaction(ana, expense, "80", "2026-11-30", "ACCOUNT", null, null); // antes do saldo inicial: fora

        Long card = idOf(mockMvc.perform(post("/cards").with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastDigits\": \"9876\", \"kind\": \"PHYSICAL\", \"closingDay\": 3, \"dueDay\": 10, \"limit\": 3000}"))
                .andExpect(status().isCreated()).andReturn());
        transaction(ana, expense, "600", "2026-11-20", "CREDIT", card, 3);
        transaction(ana, expense, "100", "2026-12-10", "CREDIT", card, null);
        mockMvc.perform(post("/cards/{id}/invoices/{m}/payments", card, "2026-12").with(asUser(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paidOn\": \"2026-12-09\"}"))
                .andExpect(status().isCreated());

        bill(ana, expense, "Internet", "120", 20, "2026-12");
        bill(ana, expense, "Condomínio", "500", 3, "2027-01");
        bill(ana, expense, "Escola", "900", 15, "2027-01"); // vence em 15/01, depois do próximo salário: fora

        mockMvc.perform(get("/dashboard/balance").with(asUser(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.current.income").value(3000.00))
                .andExpect(jsonPath("$.current.expenses").value(250.00))
                .andExpect(jsonPath("$.current.savings").value(300.00))
                .andExpect(jsonPath("$.current.invoicePayments").value(200.00))
                .andExpect(jsonPath("$.current.total").value(3250.00))
                .andExpect(jsonPath("$.credit.total").value(300.00))
                .andExpect(jsonPath("$.credit.openInvoices").value(1))
                .andExpect(jsonPath("$.fixed.cycleStart").value("2026-12-05"))
                .andExpect(jsonPath("$.fixed.nextPayday").value("2027-01-05"))
                .andExpect(jsonPath("$.fixed.items", hasSize(2)))
                .andExpect(jsonPath("$.fixed.total").value(620.00))
                .andExpect(jsonPath("$.available").value(2330.00));
    }

    @Test
    void withoutTheOpeningBalanceOnlyTheCreditAndTheMonthsBillsShow() throws Exception {
        Long ana = register("saldo.sem@test.dev");
        Long expense = createCategory(ana, "Coisas", "EXPENSE");
        bill(ana, expense, "Luz", "180", 28, "2026-12");

        mockMvc.perform(get("/dashboard/balance").with(asUser(ana)))
                .andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.current").doesNotExist())
                .andExpect(jsonPath("$.available").doesNotExist())
                .andExpect(jsonPath("$.fixed.cycleStart").value("2026-12-01"))
                .andExpect(jsonPath("$.fixed.nextPayday").value("2027-01-01"))
                .andExpect(jsonPath("$.fixed.total").value(180.00));
    }

    void transaction(Long userId, Long categoryId, String amount, String date, String method, Long cardId, Integer installments)
            throws Exception {
        mockMvc.perform(post("/transactions").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": %d, "amount": %s, "transactionDate": "%s", "paymentMethod": "%s", "cardId": %s,
                                 "installments": %s}
                                """.formatted(categoryId, amount, date, method, cardId, installments)))
                .andExpect(status().isCreated());
    }

    void bill(Long userId, Long categoryId, String name, String amount, int dueDay, String startMonth) throws Exception {
        mockMvc.perform(post("/bills").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "categoryId": %d, "amount": %s, "dueDay": %d, "recurrence": "MONTHLY", "startMonth": "%s"}
                                """.formatted(name, categoryId, amount, dueDay, startMonth)))
                .andExpect(status().isCreated());
    }
}
