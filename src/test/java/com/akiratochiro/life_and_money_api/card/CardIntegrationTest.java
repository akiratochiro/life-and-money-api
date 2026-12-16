package com.akiratochiro.life_and_money_api.card;

import com.akiratochiro.life_and_money_api.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cartões e faturas (decisão 38). Hoje: 16/12/2026. O cartão fecha dia 3 e vence dia 10, com limite de 5.000:
 * a fatura atual é a de 01/2027 (a de 12/2026 fechou em 03/12 e venceu em 10/12).
 */
class CardIntegrationTest extends IntegrationTest {

    static final String CARD = """
            {"nickname": "Roxinho", "lastDigits": "1234", "kind": "PHYSICAL", "closingDay": 3, "dueDay": 10, "limit": 5000}
            """;

    @BeforeEach
    void fixToday() {
        clock.setTo(Instant.parse("2026-12-16T15:00:00Z"));
    }

    /**
     * Uma TV de 1.000,00 em 10x em 20/11/2026: parcelas de 100, a 1ª em 20/11 (fatura 12/2026) até a 10ª em
     * 20/08/2027 (fatura 09/2027). Um mercado de 250,35 à vista em 15/12 (fatura 01/2027).
     */
    @Test
    void installmentsSpreadAcrossInvoicesAndUseTheLimitUntilPaid() throws Exception {
        Long ana = register("cartao.parcelas@test.dev");
        Long expense = createCategory(ana, "Eletrônicos", "EXPENSE");
        Long card = card(ana);

        purchase(ana, expense, card, "1000.00", "2026-11-20", 10, "TV")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod").value("CREDIT"))
                .andExpect(jsonPath("$.installmentNumber").value(1))
                .andExpect(jsonPath("$.installmentCount").value(10))
                .andExpect(jsonPath("$.amount").value(100.00));
        purchase(ana, expense, card, "250.35", "2026-12-15", null, "Mercado").andExpect(status().isCreated());

        mockMvc.perform(get("/transactions").param("month", "2027-03").with(asUser(ana)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].installmentNumber").value(5))
                .andExpect(jsonPath("$[0].transactionDate").value("2027-03-20"));

        mockMvc.perform(get("/cards").with(asUser(ana)))
                .andExpect(jsonPath("$[0].used").value(1250.35))
                .andExpect(jsonPath("$[0].available").value(3749.65))
                .andExpect(jsonPath("$[0].currentInvoice.month").value("2027-01"))
                .andExpect(jsonPath("$[0].currentInvoice.total").value(350.35))
                .andExpect(jsonPath("$[0].currentInvoice.status").value("OPEN"));

        mockMvc.perform(get("/cards/{id}/invoices/{m}", card, "2026-12").with(asUser(ana)))
                .andExpect(jsonPath("$.summary.total").value(100.00))
                .andExpect(jsonPath("$.summary.dueDate").value("2026-12-10"))
                .andExpect(jsonPath("$.summary.status").value("OVERDUE"))
                .andExpect(jsonPath("$.items[0].description").value("TV"))
                .andExpect(jsonPath("$.items[0].installmentNumber").value(1));
        mockMvc.perform(get("/cards/{id}/invoices", card).with(asUser(ana)))
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].month").value("2026-12"))
                .andExpect(jsonPath("$[9].month").value("2027-09"));

        pay(ana, card, "2026-12", "{\"amount\": 40, \"paidOn\": \"2026-12-12\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary.remaining").value(60.00))
                .andExpect(jsonPath("$.summary.status").value("OVERDUE"));
        pay(ana, card, "2026-12", "{\"amount\": 60.01}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Falta pagar R$ 60,00 desta fatura: o pagamento não pode passar disso."));
        pay(ana, card, "2026-12", "{}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary.status").value("PAID"))
                .andExpect(jsonPath("$.payments", hasSize(2)));
        pay(ana, card, "2026-12", "{}")
                .andExpect(status().isConflict());

        mockMvc.perform(get("/cards").with(asUser(ana))).andExpect(jsonPath("$[0].used").value(1150.35));
    }

    /** Uma parcela não existe sozinha: editar vale para a compra toda, e excluir leva todas. */
    @Test
    void editingAnInstallmentChangesThePurchaseAndDeletingRemovesIt() throws Exception {
        Long ana = register("cartao.editar@test.dev");
        Long expense = createCategory(ana, "Casa", "EXPENSE");
        Long other = createCategory(ana, "Presentes", "EXPENSE");
        Long card = card(ana);
        Long first = idOf(purchase(ana, expense, card, "300.00", "2026-12-01", 3, "Sofá").andReturn());

        String body = """
                {"categoryId": %d, "amount": 100.00, "transactionDate": "2026-12-01", "description": "Sofá novo",
                 "paymentMethod": "CREDIT", "cardId": %d, "installments": 3}
                """;
        mockMvc.perform(put("/transactions/{id}", first).with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(other, card)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/transactions").param("month", "2027-02").with(asUser(ana)))
                .andExpect(jsonPath("$[0].categoryId").value(other))
                .andExpect(jsonPath("$[0].description").value("Sofá novo"));

        mockMvc.perform(put("/transactions/{id}", first).with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("100.00", "120.00").formatted(other, card)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Esta é a parcela 1 de 3 de uma compra no cartão: para mudar valor, data, "
                        + "cartão ou parcelas, exclua a compra e lance de novo."));

        mockMvc.perform(delete("/transactions/{id}", first).with(asUser(ana))).andExpect(status().isNoContent());
        mockMvc.perform(get("/transactions").param("month", "2027-02").with(asUser(ana))).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(delete("/cards/{id}", card).with(asUser(ana))).andExpect(status().isNoContent());
    }

    @Test
    void paymentMethodRules() throws Exception {
        Long ana = register("cartao.regras@test.dev");
        Long expense = createCategory(ana, "Mercado da esquina", "EXPENSE");
        Long income = createCategory(ana, "Bicos", "INCOME");
        Long card = card(ana);

        purchase(ana, income, card, "100", "2026-12-01", null, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("No crédito, só despesas: receitas e aportes em metas saem da conta."));
        purchase(ana, expense, null, "100", "2026-12-01", null, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Escolha o cartão."));
        purchase(ana, expense, card, "100", "2026-12-01", 25, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.installments").value("Parcele em 1 a 24 vezes."));
        mockMvc.perform(post("/transactions").with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\": %d, \"amount\": 10, \"transactionDate\": \"2026-12-01\", \"paymentMethod\": \"DEBIT\"}"
                                .formatted(income)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("O débito é só para despesas."));
        mockMvc.perform(post("/transactions").with(asUser(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\": %d, \"amount\": 10, \"transactionDate\": \"2026-12-01\", \"paymentMethod\": \"DEBIT\"}"
                                .formatted(expense)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod").value("DEBIT"));

        Long withPurchase = card;
        purchase(ana, expense, withPurchase, "50", "2026-12-01", null, null);
        mockMvc.perform(delete("/cards/{id}", withPurchase).with(asUser(ana))).andExpect(status().isConflict());
        mockMvc.perform(post("/cards/{id}/archive", withPurchase).with(asUser(ana)))
                .andExpect(jsonPath("$.archived").value(true));
        purchase(ana, expense, withPurchase, "50", "2026-12-01", null, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Este cartão está arquivado: reative-o para lançar compras."));
    }

    @Test
    void anotherUsersCardIsNotFound() throws Exception {
        Long ana = register("cartao.ana@test.dev");
        Long bruno = register("cartao.bruno@test.dev");
        Long anas = card(ana);
        Long expense = createCategory(bruno, "Coisas", "EXPENSE");

        mockMvc.perform(get("/cards/{id}/invoices", anas).with(asUser(bruno))).andExpect(status().isNotFound());
        purchase(bruno, expense, anas, "10", "2026-12-01", null, null).andExpect(status().isNotFound());
    }

    // Apoio

    Long card(Long userId) throws Exception {
        return idOf(mockMvc.perform(post("/cards").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON).content(CARD))
                .andExpect(status().isCreated()).andReturn());
    }

    ResultActions purchase(Long userId, Long categoryId, Long cardId, String amount, String date, Integer installments,
                           String description) throws Exception {
        String body = """
                {"categoryId": %d, "amount": %s, "transactionDate": "%s", "paymentMethod": "CREDIT", "cardId": %s,
                 "installments": %s, "description": %s}
                """.formatted(categoryId, amount, date, cardId, installments, description == null ? "null" : "\"" + description + "\"");
        return mockMvc.perform(post("/transactions").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions pay(Long userId, Long cardId, String month, String body) throws Exception {
        return mockMvc.perform(post("/cards/{id}/invoices/{m}/payments", cardId, month).with(asUser(userId))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @SuppressWarnings("unused")
    static Long id(String json) {
        return JsonPath.parse(json).read("$.id", Long.class);
    }
}
