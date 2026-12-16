package com.akiratochiro.life_and_money_api.card;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceCalendarTest {

    /** Fecha dia 3 e vence dia 10: o vencimento é no mesmo mês do fechamento. */
    @Test
    void aPurchaseBeforeTheClosingDayFallsInThatMonthsInvoice() {
        InvoiceCalendar calendar = new InvoiceCalendar(3, 10);
        assertThat(calendar.invoiceOf(LocalDate.of(2026, 12, 2))).isEqualTo(YearMonth.of(2026, 12));
        assertThat(calendar.invoiceOf(LocalDate.of(2026, 12, 3))).isEqualTo(YearMonth.of(2027, 1));
        assertThat(calendar.closingDate(YearMonth.of(2026, 12))).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(calendar.dueDate(YearMonth.of(2026, 12))).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    /** Fecha dia 25 e vence dia 5: o vencimento cai no mês seguinte ao fechamento. */
    @Test
    void theDueDateMovesToTheNextMonthWhenItsDayIsNotAfterTheClosing() {
        InvoiceCalendar calendar = new InvoiceCalendar(25, 5);
        assertThat(calendar.invoiceOf(LocalDate.of(2026, 12, 24))).isEqualTo(YearMonth.of(2026, 12));
        assertThat(calendar.invoiceOf(LocalDate.of(2026, 12, 26))).isEqualTo(YearMonth.of(2027, 1));
        assertThat(calendar.dueDate(YearMonth.of(2026, 12))).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    void day31MeansTheLastDayOfShortMonths() {
        InvoiceCalendar calendar = new InvoiceCalendar(31, 10);
        assertThat(calendar.closingDate(YearMonth.of(2027, 2))).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(calendar.invoiceOf(LocalDate.of(2027, 2, 28))).isEqualTo(YearMonth.of(2027, 3));
        assertThat(calendar.dueDate(YearMonth.of(2027, 2))).isEqualTo(LocalDate.of(2027, 3, 10));
    }
}
