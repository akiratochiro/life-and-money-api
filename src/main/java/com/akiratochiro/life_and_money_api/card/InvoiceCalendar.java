package com.akiratochiro.life_and_money_api.card;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * As datas das faturas de um cartão (decisão 38), puras. A fatura é identificada pelo mês em que fecha. A
 * compra feita no dia do fechamento ou depois cai na fatura seguinte, como nos bancos ("melhor dia de compra").
 * O vencimento é no mesmo mês do fechamento quando o dia dele é maior; senão, no mês seguinte. Dia 31 (ou 30, 29)
 * vale o último dia nos meses curtos.
 */
record InvoiceCalendar(int closingDay, int dueDay) {

    LocalDate closingDate(YearMonth invoice) {
        return day(invoice, closingDay);
    }

    LocalDate dueDate(YearMonth invoice) {
        return dueDay > closingDay ? day(invoice, dueDay) : day(invoice.plusMonths(1), dueDay);
    }

    /** A fatura em que cai uma compra (ou uma parcela) com esta data. */
    YearMonth invoiceOf(LocalDate date) {
        YearMonth month = YearMonth.from(date);
        return date.isBefore(closingDate(month)) ? month : month.plusMonths(1);
    }

    private static LocalDate day(YearMonth month, int day) {
        return month.atDay(Math.min(day, month.lengthOfMonth()));
    }
}
