package com.akiratochiro.life_and_money_api.companyreserve;

import com.akiratochiro.life_and_money_api.IntegrationTest;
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

/** Reservas da empresa (decisão 36). Hoje: 11/11/2026; saldo inicial de 20.000 em 01/10. */
class CompanyReserveIntegrationTest extends IntegrationTest {

    static final String COMPANY = """
            {"name": "Ana Design", "emoji": "🎨", "openingDate": "2026-10-01", "legalNature": "SLU",
             "taxRegime": "SIMPLES_NACIONAL", "annexConfig": "ANEXO_III_FIXO",
             "openingBalance": 20000, "openingBalanceDate": "2026-10-01"}
            """;

    @BeforeEach
    void fixToday() {
        clock.setTo(Instant.parse("2026-11-11T15:00:00Z"));
    }

    /** 6.000 até 31/05/2027, com 1.500 guardados: faltam 4.500 em 6 meses, 750 por mês. */
    @Test
    void aReserveTracksDepositsAndWithdrawalsAndTheMonthlyNeed() throws Exception {
        Long ana = register("reserva.basico@test.dev");
        Long company = company(ana);
        Long notebook = create(ana, company, "Aquisição de equipamento", "6000", "2027-05-31");

        move(ana, company, notebook, "DEPOSIT", "2000", "2026-10-15").andExpect(status().isCreated());
        move(ana, company, notebook, "WITHDRAWAL", "500", "2026-11-05")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saved").value(1500.00))
                .andExpect(jsonPath("$.remaining").value(4500.00))
                .andExpect(jsonPath("$.monthlyNeeded").value(750.00))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(get("/companies/{id}/reserves", company).with(asUser(ana)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Aquisição de equipamento"))
                .andExpect(jsonPath("$[0].saved").value(1500.00));
        mockMvc.perform(get("/companies/{id}/reserves/{rid}/movements", company, notebook).with(asUser(ana)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].kind").value("WITHDRAWAL"))
                .andExpect(jsonPath("$[1].kind").value("DEPOSIT"));

        mockMvc.perform(put("/companies/{id}/reserves/{rid}", company, notebook).with(asUser(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Notebook\", \"targetAmount\": 1500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REACHED"))
                .andExpect(jsonPath("$.monthlyNeeded").doesNotExist());
    }

    @Test
    void theRulesRefuseFutureDatesOverdrawingAndANegativeReserve() throws Exception {
        Long ana = register("reserva.regras@test.dev");
        Long company = company(ana);
        Long reserve = create(ana, company, "Férias", "3000", null);

        move(ana, company, reserve, "DEPOSIT", "100", "2026-11-12")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("A data não pode estar no futuro: registre o movimento quando ele acontecer."));
        Long deposit = idOfMovement(ana, company, reserve, "DEPOSIT", "1000", "2026-11-01");
        move(ana, company, reserve, "WITHDRAWAL", "1000.01", "2026-11-10")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("A reserva tem R$ 1.000,00: não dá para resgatar mais que isso."));
        move(ana, company, reserve, "WITHDRAWAL", "400", "2026-11-10").andExpect(status().isCreated());

        mockMvc.perform(delete("/companies/{id}/reserves/{rid}/movements/{mid}", company, reserve, deposit).with(asUser(ana)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Sem este aporte, a reserva ficaria negativa: exclua antes o resgate."));
    }

    /** O reservado continua no caixa: o saldo é o mesmo, e o disponível desconta. Excluir a reserva devolve. */
    @Test
    void theReservedAmountLeavesTheAvailableButNotTheBalance() throws Exception {
        Long ana = register("reserva.caixa@test.dev");
        Long company = company(ana);
        Long reserve = create(ana, company, "Equipamento", "5000", null);
        move(ana, company, reserve, "DEPOSIT", "3000", "2026-11-01");

        mockMvc.perform(get("/companies/{id}/cash", company).with(asUser(ana)))
                .andExpect(jsonPath("$.balance.total").value(20000.00))
                .andExpect(jsonPath("$.reserved").value(3000.00))
                .andExpect(jsonPath("$.available").value(17000.00));

        mockMvc.perform(delete("/companies/{id}/reserves/{rid}", company, reserve).with(asUser(ana)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/companies/{id}/cash", company).with(asUser(ana)))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.available").value(20000.00));
    }

    @Test
    void anotherUsersReserveIsNotFound() throws Exception {
        Long ana = register("reserva.ana@test.dev");
        Long bruno = register("reserva.bruno@test.dev");
        Long anas = company(ana);
        Long reserve = create(ana, anas, "Equipamento", "5000", null);

        mockMvc.perform(get("/companies/{id}/reserves", anas).with(asUser(bruno))).andExpect(status().isNotFound());
        Long brunos = company(bruno);
        move(bruno, brunos, reserve, "DEPOSIT", "10", "2026-11-01").andExpect(status().isNotFound());
    }

    // Apoio

    Long company(Long userId) throws Exception {
        return idOf(mockMvc.perform(post("/companies").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON).content(COMPANY))
                .andExpect(status().isCreated()).andReturn());
    }

    Long create(Long userId, Long companyId, String name, String target, String deadline) throws Exception {
        String body = deadline == null
                ? "{\"name\": \"%s\", \"targetAmount\": %s}".formatted(name, target)
                : "{\"name\": \"%s\", \"targetAmount\": %s, \"deadline\": \"%s\"}".formatted(name, target, deadline);
        return idOf(mockMvc.perform(post("/companies/{id}/reserves", companyId).with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn());
    }

    ResultActions move(Long userId, Long companyId, Long reserveId, String kind, String amount, String date) throws Exception {
        return mockMvc.perform(post("/companies/{id}/reserves/{rid}/movements", companyId, reserveId).with(asUser(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\": \"%s\", \"amount\": %s, \"date\": \"%s\"}".formatted(kind, amount, date)));
    }

    Long idOfMovement(Long userId, Long companyId, Long reserveId, String kind, String amount, String date) throws Exception {
        move(userId, companyId, reserveId, kind, amount, date).andExpect(status().isCreated());
        String body = mockMvc.perform(get("/companies/{id}/reserves/{rid}/movements", companyId, reserveId).with(asUser(userId)))
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.parse(body).read("$[0].id", Long.class);
    }
}
