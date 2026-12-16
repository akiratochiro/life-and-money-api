package com.akiratochiro.life_and_money_api.user;

import com.akiratochiro.life_and_money_api.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dia do salário e saldo inicial (decisão 37). Hoje: 16/12/2026. */
class FinancesIntegrationTest extends IntegrationTest {

    @BeforeEach
    void fixToday() {
        clock.setTo(Instant.parse("2026-12-16T15:00:00Z"));
    }

    @Test
    void theProfileStartsWithoutFinancesAndKeepsWhatIsSaved() throws Exception {
        Long ana = register("financas.salvar@test.dev");
        mockMvc.perform(get("/users/me").with(asUser(ana)))
                .andExpect(jsonPath("$.salaryDay").doesNotExist())
                .andExpect(jsonPath("$.openingBalance").doesNotExist());

        finances(ana, "{\"salaryDay\": 5, \"openingBalance\": -350.40, \"openingBalanceDate\": \"2026-12-01\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salaryDay").value(5))
                .andExpect(jsonPath("$.openingBalance").value(-350.40))
                .andExpect(jsonPath("$.openingBalanceDate").value("2026-12-01"));
        mockMvc.perform(get("/users/me").with(asUser(ana)))
                .andExpect(jsonPath("$.salaryDay").value(5))
                .andExpect(jsonPath("$.openingBalanceDate").value("2026-12-01"));

        finances(ana, "{\"salaryDay\": 31}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salaryDay").value(31))
                .andExpect(jsonPath("$.openingBalance").doesNotExist());
    }

    @Test
    void theRulesRefuseAnInvalidDayABalanceWithoutDateAndAFutureDate() throws Exception {
        Long ana = register("financas.regras@test.dev");

        finances(ana, "{\"salaryDay\": 32}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.salaryDay").value("O dia do salário vai de 1 a 31."));
        finances(ana, "{\"openingBalance\": 100}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Informe o saldo junto com a data dele."));
        finances(ana, "{\"openingBalance\": 100, \"openingBalanceDate\": \"2026-12-17\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("A data do saldo não pode estar no futuro."));
    }

    ResultActions finances(Long userId, String body) throws Exception {
        return mockMvc.perform(put("/users/me/finances").with(asUser(userId)).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
