package com.akiratochiro.life_and_money_api.card;

import com.akiratochiro.life_and_money_api.calendar.CalendarEvent;
import com.akiratochiro.life_and_money_api.calendar.CalendarEventSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** O vencimento das faturas no calendário (decisão 38), como as contas pessoais. */
@Component
class CardCalendarSource implements CalendarEventSource {

    /** Como as contas: os atrasados dos últimos 12 meses. */
    static final int OVERDUE_LOOKBACK_MONTHS = 12;

    private final CardService service;

    CardCalendarSource(CardService service) {
        this.service = service;
    }

    @Override
    public CalendarEvent.Scope scope() {
        return CalendarEvent.Scope.PF;
    }

    @Override
    public List<CalendarEvent> eventsBetween(Long userId, LocalDate from, LocalDate to, Long companyId) {
        return service.dueBetween(userId, from, to).stream().map(CardCalendarSource::event).toList();
    }

    @Override
    public LocalDate overdueSince(LocalDate today) {
        return YearMonth.from(today).minusMonths(OVERDUE_LOOKBACK_MONTHS - 1).atDay(1);
    }

    private static CalendarEvent event(CardService.DueInvoice due) {
        CardInvoiceSummary s = due.summary();
        CalendarEvent.Status status = switch (s.status()) {
            case PAID -> CalendarEvent.Status.PAID;
            case OVERDUE -> CalendarEvent.Status.OVERDUE;
            case OPEN, CLOSED -> CalendarEvent.Status.PENDING;
        };
        boolean paid = s.status() == CardInvoiceSummary.Status.PAID;
        return new CalendarEvent("CARD_INVOICE:" + due.card().getId() + ":" + s.month(), CalendarEvent.Source.CARD_INVOICE,
                CalendarEvent.Scope.PF, null, "Fatura " + due.card().label(), s.status() == CardInvoiceSummary.Status.OPEN ? "Aberta" : null,
                s.dueDate(), s.dueDate(), status, CalendarEvent.Direction.OUT, s.total(), paid ? s.paid() : null, null, false,
                new CalendarEvent.CalendarLink(CalendarEvent.LinkKind.CARD_INVOICE, null, s.month(), due.card().getId()));
    }
}
