package com.akiratochiro.life_and_money_api.card;

import com.akiratochiro.life_and_money_api.taxengine.Money;
import com.akiratochiro.life_and_money_api.transaction.CardPurchases;
import com.akiratochiro.life_and_money_api.transaction.Transaction;
import com.akiratochiro.life_and_money_api.transaction.TransactionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Cartões, faturas e pagamentos (decisão 38). As parcelas são transações (do {@code transaction}); a fatura de
 * cada uma sai da data e do dia de fechamento, na leitura. Implementa {@link CardPurchases} para a transação
 * registrar a compra sem depender deste pacote.
 */
@Service
public class CardService implements CardPurchases {

    private final CardRepository cards;
    private final CardPurchaseRepository purchases;
    private final InvoicePaymentRepository payments;
    private final TransactionService transactionService;
    private final Clock clock;

    public CardService(CardRepository cards, CardPurchaseRepository purchases, InvoicePaymentRepository payments,
                       TransactionService transactionService, Clock clock) {
        this.cards = cards;
        this.purchases = purchases;
        this.payments = payments;
        this.transactionService = transactionService;
        this.clock = clock;
    }

    // Cadastro

    @Transactional(readOnly = true)
    public List<CardResponse> list(Long userId) {
        List<Card> all = cards.findAllByUserIdOrderByArchivedAscIdAsc(userId);
        Ledger ledger = ledger(userId, all);
        return all.stream().map(card -> response(card, ledger)).toList();
    }

    @Transactional
    public CardResponse create(Long userId, CardRequest request) {
        Card card = cards.save(new Card(userId, request.nickname(), request.lastDigits(), request.kind(), request.closingDay(),
                request.dueDay(), request.limit()));
        return response(card, ledger(userId, List.of(card)));
    }

    /** Mudar o dia de fechamento muda a fatura de cada parcela: elas são calculadas na leitura. */
    @Transactional
    public CardResponse update(Long userId, Long cardId, CardRequest request) {
        Card card = find(userId, cardId);
        card.change(request.nickname(), request.lastDigits(), request.kind(), request.closingDay(), request.dueDay(), request.limit());
        return response(card, ledger(userId, List.of(card)));
    }

    /** Arquivado, o cartão não recebe compras novas, mas as faturas dele continuam. */
    @Transactional
    public CardResponse archive(Long userId, Long cardId, boolean archived) {
        Card card = find(userId, cardId);
        card.archive(archived);
        return response(card, ledger(userId, List.of(card)));
    }

    /** Só o cartão sem nenhuma compra nem pagamento; com histórico, ele é arquivado. */
    @Transactional
    public void delete(Long userId, Long cardId) {
        Card card = find(userId, cardId);
        if (transactionService.anyOnCard(cardId) || payments.existsByCardId(cardId)) {
            throw new InvalidCardOperationException("Este cartão tem compras ou faturas pagas: arquive em vez de excluir, "
                    + "para o histórico continuar.", true);
        }
        cards.delete(card);
    }

    // A compra, para a transação

    @Override
    @Transactional
    public Long record(Long userId, Long cardId, BigDecimal total, int installments, LocalDate purchaseDate) {
        Card card = find(userId, cardId);
        if (card.isArchived()) {
            throw new InvalidCardOperationException("Este cartão está arquivado: reative-o para lançar compras.", false);
        }
        return purchases.save(new CardPurchase(userId, cardId, total, installments, purchaseDate)).getId();
    }

    @Override
    @Transactional
    public void delete(Long purchaseId) {
        purchases.deleteById(purchaseId);
    }

    // Faturas

    /** Da primeira fatura com algo até a última parcela, sempre com a atual. */
    @Transactional(readOnly = true)
    public List<CardInvoiceSummary> invoices(Long userId, Long cardId) {
        Card card = find(userId, cardId);
        Ledger ledger = ledger(userId, List.of(card));
        TreeSet<YearMonth> months = new TreeSet<>(ledger.months(card));
        months.add(current(card));
        List<CardInvoiceSummary> result = new ArrayList<>();
        for (YearMonth month = months.first(); !month.isAfter(months.last()); month = month.plusMonths(1)) {
            result.add(ledger.summary(card, month, today()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public CardInvoiceResponse invoice(Long userId, Long cardId, YearMonth month) {
        Card card = find(userId, cardId);
        Ledger ledger = ledger(userId, List.of(card));
        List<CardInvoiceResponse.InvoiceItem> items = ledger.items(card, month).stream()
                .map(t -> new CardInvoiceResponse.InvoiceItem(t.getId(), t.getCardPurchaseId(), t.getCategoryId(), t.getDescription(),
                        t.getTransactionDate(), t.getAmount(), t.getInstallmentNumber(), t.getInstallmentCount()))
                .toList();
        List<CardInvoicePaymentResponse> paid = ledger.payments(card, month).stream().map(CardInvoicePaymentResponse::from).toList();
        return new CardInvoiceResponse(card.getId(), ledger.summary(card, month, today()), items, paid);
    }

    /** Paga a fatura (toda, sem valor) ou parte dela; adiantar a fatura aberta também vale. */
    @Transactional
    public CardInvoiceResponse pay(Long userId, Long cardId, YearMonth month, CardInvoicePaymentRequest request) {
        Card card = find(userId, cardId);
        CardInvoiceSummary summary = ledger(userId, List.of(card)).summary(card, month, today());
        if (summary.remaining().signum() <= 0) {
            throw new InvalidCardOperationException("Esta fatura não tem nada a pagar.", true);
        }
        BigDecimal amount = request.amount() == null ? summary.remaining() : request.amount();
        if (amount.compareTo(summary.remaining()) > 0) {
            throw new InvalidCardOperationException("Falta pagar " + Money.brl(summary.remaining()) + " desta fatura: o pagamento "
                    + "não pode passar disso.", false);
        }
        LocalDate paidOn = request.paidOn() == null ? today() : request.paidOn();
        if (paidOn.isAfter(today())) {
            throw new InvalidCardOperationException("A data do pagamento não pode estar no futuro.", false);
        }
        payments.save(new InvoicePayment(userId, cardId, month, amount, paidOn));
        payments.flush();
        return invoice(userId, cardId, month);
    }

    @Transactional
    public CardInvoiceResponse deletePayment(Long userId, Long cardId, YearMonth month, Long paymentId) {
        find(userId, cardId);
        InvoicePayment payment = payments.findByIdAndCardId(paymentId, cardId).orElseThrow(CardNotFoundException::new);
        payments.delete(payment);
        payments.flush();
        return invoice(userId, cardId, month);
    }

    // Para o saldo disponível (decisão 39)

    /**
     * @param outstanding o que falta pagar das faturas até a atual de cada cartão (as futuras ficam fora)
     * @param paidSince   o que foi pago de faturas de {@code from} até hoje, que sai do saldo atual
     */
    public record CreditPosition(BigDecimal outstanding, BigDecimal paidSince, int openInvoices) {
    }

    @Transactional(readOnly = true)
    public CreditPosition position(Long userId, LocalDate from) {
        LocalDate today = today();
        List<Card> all = cards.findAllByUserIdOrderByArchivedAscIdAsc(userId);
        Ledger ledger = ledger(userId, all);
        BigDecimal outstanding = BigDecimal.ZERO;
        int open = 0;
        for (Card card : all) {
            YearMonth current = current(card);
            for (YearMonth month : ledger.months(card)) {
                if (!month.isAfter(current)) {
                    BigDecimal remaining = ledger.summary(card, month, today).remaining();
                    if (remaining.signum() > 0) {
                        outstanding = outstanding.add(remaining);
                        open++;
                    }
                }
            }
        }
        BigDecimal paid = from == null ? BigDecimal.ZERO : payments.findAllByUserIdAndPaidOnBetween(userId, from, today).stream()
                .map(InvoicePayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CreditPosition(outstanding, paid, open);
    }

    // Para o calendário

    record DueInvoice(Card card, CardInvoiceSummary summary) {
    }

    /** As faturas com algo a pagar (ou já pagas) que vencem no intervalo. */
    @Transactional(readOnly = true)
    List<DueInvoice> dueBetween(Long userId, LocalDate from, LocalDate to) {
        List<Card> all = cards.findAllByUserIdOrderByArchivedAscIdAsc(userId);
        Ledger ledger = ledger(userId, all);
        List<DueInvoice> result = new ArrayList<>();
        for (Card card : all) {
            for (YearMonth month : ledger.months(card)) {
                CardInvoiceSummary summary = ledger.summary(card, month, today());
                if (summary.total().signum() > 0 && !summary.dueDate().isBefore(from) && !summary.dueDate().isAfter(to)) {
                    result.add(new DueInvoice(card, summary));
                }
            }
        }
        return result;
    }

    // Para a conta

    public record CardExport(List<CardResponse> cards, List<CardPurchaseRow> purchases, List<CardInvoicePaymentResponse> invoicePayments) {
    }

    public record CardPurchaseRow(Long id, Long cardId, BigDecimal totalAmount, int installmentCount, LocalDate purchaseDate) {
    }

    @Transactional(readOnly = true)
    public CardExport export(Long userId) {
        return new CardExport(list(userId),
                purchases.findAllByUserIdOrderByCardIdAscPurchaseDateAscIdAsc(userId).stream()
                        .map(p -> new CardPurchaseRow(p.getId(), p.getCardId(), p.getTotalAmount(), p.getInstallmentCount(), p.getPurchaseDate()))
                        .toList(),
                payments.findAllByUserIdOrderByCardIdAscPaidOnAscIdAsc(userId).stream().map(CardInvoicePaymentResponse::from).toList());
    }

    /** Para a exclusão da conta, depois das transações (as parcelas apontam para as compras). */
    @Transactional
    public void deleteAllOf(Long userId) {
        payments.deleteAllByUserId(userId);
        purchases.deleteAllByUserId(userId);
        cards.deleteAllByUserId(userId);
    }

    // Apoio

    private Card find(Long userId, Long cardId) {
        return cards.findByIdAndUserId(cardId, userId).orElseThrow(CardNotFoundException::new);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private YearMonth current(Card card) {
        return card.calendar().invoiceOf(today());
    }

    private CardResponse response(Card card, Ledger ledger) {
        BigDecimal used = BigDecimal.ZERO;
        for (YearMonth month : ledger.months(card)) {
            used = used.add(ledger.summary(card, month, today()).remaining());
        }
        return new CardResponse(card.getId(), card.getNickname(), card.getLastDigits(), card.getKind(), card.getClosingDay(),
                card.getDueDay(), card.getLimit(), used, card.getLimit().subtract(used), card.isArchived(),
                ledger.summary(card, current(card), today()));
    }

    private Ledger ledger(Long userId, Collection<Card> of) {
        List<Long> ids = of.stream().map(Card::getId).toList();
        Map<Long, List<Transaction>> items = transactionService.listByCards(userId, ids).stream()
                .collect(Collectors.groupingBy(Transaction::getCardId));
        Map<Long, List<InvoicePayment>> paid = ids.isEmpty() ? Map.of()
                : payments.findAllByCardIdInOrderByPaidOnAscIdAsc(ids).stream().collect(Collectors.groupingBy(InvoicePayment::getCardId));
        return new Ledger(items, paid);
    }

    /** As parcelas e os pagamentos de alguns cartões, agrupados por fatura. */
    private record Ledger(Map<Long, List<Transaction>> items, Map<Long, List<InvoicePayment>> paid) {

        List<Transaction> items(Card card, YearMonth month) {
            InvoiceCalendar calendar = card.calendar();
            return items.getOrDefault(card.getId(), List.of()).stream()
                    .filter(t -> calendar.invoiceOf(t.getTransactionDate()).equals(month)).toList();
        }

        List<InvoicePayment> payments(Card card, YearMonth month) {
            return paid.getOrDefault(card.getId(), List.of()).stream().filter(p -> p.getInvoiceMonth().equals(month)).toList();
        }

        /** As faturas com parcela ou pagamento, em ordem. */
        TreeSet<YearMonth> months(Card card) {
            InvoiceCalendar calendar = card.calendar();
            TreeSet<YearMonth> months = new TreeSet<>();
            items.getOrDefault(card.getId(), List.of()).forEach(t -> months.add(calendar.invoiceOf(t.getTransactionDate())));
            paid.getOrDefault(card.getId(), List.of()).forEach(p -> months.add(p.getInvoiceMonth()));
            return months;
        }

        CardInvoiceSummary summary(Card card, YearMonth month, LocalDate today) {
            InvoiceCalendar calendar = card.calendar();
            BigDecimal total = items(card, month).stream().map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal paidAmount = payments(card, month).stream().map(InvoicePayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal remaining = total.subtract(paidAmount).max(BigDecimal.ZERO);
            LocalDate closing = calendar.closingDate(month);
            LocalDate due = calendar.dueDate(month);
            CardInvoiceSummary.Status status;
            if (today.isBefore(closing)) {
                status = CardInvoiceSummary.Status.OPEN;
            } else if (remaining.signum() == 0) {
                status = CardInvoiceSummary.Status.PAID;
            } else if (today.isAfter(due)) {
                status = CardInvoiceSummary.Status.OVERDUE;
            } else {
                status = CardInvoiceSummary.Status.CLOSED;
            }
            return new CardInvoiceSummary(month, closing, due, total, paidAmount, remaining, status);
        }
    }
}
