package com.akiratochiro.life_and_money_api.dashboard;

import com.akiratochiro.life_and_money_api.bill.BillOccurrenceResponse;
import com.akiratochiro.life_and_money_api.bill.BillService;
import com.akiratochiro.life_and_money_api.bill.BillStatus;
import com.akiratochiro.life_and_money_api.card.CardService;
import com.akiratochiro.life_and_money_api.transaction.MethodTotal;
import com.akiratochiro.life_and_money_api.transaction.PaymentMethod;
import com.akiratochiro.life_and_money_api.transaction.TransactionService;
import com.akiratochiro.life_and_money_api.user.User;
import com.akiratochiro.life_and_money_api.user.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * O saldo disponível do Início (decisão 39), sempre "hoje", no molde do caixa da empresa:
 * <ul>
 *   <li><b>saldo atual</b> = saldo inicial + receitas − despesas na conta e no débito − aportes − faturas pagas,
 *       do começo do dia do saldo inicial até hoje. A parcela no crédito nunca sai daqui: sai a fatura paga;</li>
 *   <li><b>compras no crédito</b> = o que falta pagar das faturas até a atual de cada cartão;</li>
 *   <li><b>despesas fixas</b> = contas a pagar não pagas com vencimento no ciclo do salário (do último dia do
 *       salário até a véspera do próximo; sem o dia, o mês corrente). A conta paga já virou transação;</li>
 *   <li><b>disponível</b> = saldo atual − compras no crédito − despesas fixas.</li>
 * </ul>
 */
@Service
public class BalanceService {

    private final UserService userService;
    private final TransactionService transactionService;
    private final CardService cardService;
    private final BillService billService;
    private final Clock clock;

    public BalanceService(UserService userService, TransactionService transactionService, CardService cardService,
                          BillService billService, Clock clock) {
        this.userService = userService;
        this.transactionService = transactionService;
        this.cardService = cardService;
        this.billService = billService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(Long userId) {
        User user = userService.findById(userId);
        LocalDate today = LocalDate.now(clock);
        LocalDate from = user.getOpeningBalanceDate();

        CardService.CreditPosition credit = cardService.position(userId, from);
        BalanceResponse.BalanceFixed fixed = fixed(userId, user.getSalaryDay(), today);
        BalanceResponse.BalanceCredit creditPart = new BalanceResponse.BalanceCredit(credit.outstanding(), credit.openInvoices());
        if (from == null) {
            return new BalanceResponse(today, false, null, creditPart, fixed, null);
        }

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        BigDecimal savings = BigDecimal.ZERO;
        for (MethodTotal total : transactionService.sumByTypeAndMethod(userId, from, today)) {
            if (total.method() == PaymentMethod.CREDIT) {
                continue;
            }
            switch (total.type()) {
                case INCOME -> income = income.add(total.total());
                case EXPENSE -> expenses = expenses.add(total.total());
                case SAVING -> savings = savings.add(total.total());
            }
        }
        BigDecimal current = user.getOpeningBalance().add(income).subtract(expenses).subtract(savings).subtract(credit.paidSince());
        BalanceResponse.BalanceCurrent currentPart = new BalanceResponse.BalanceCurrent(current, user.getOpeningBalance(), from, income, expenses,
                savings, credit.paidSince());
        return new BalanceResponse(today, true, currentPart, creditPart, fixed,
                current.subtract(credit.outstanding()).subtract(fixed.total()));
    }

    private BalanceResponse.BalanceFixed fixed(Long userId, Integer salaryDay, LocalDate today) {
        LocalDate start;
        LocalDate next;
        if (salaryDay == null) {
            start = YearMonth.from(today).atDay(1);
            next = start.plusMonths(1);
        } else {
            YearMonth month = YearMonth.from(today);
            start = payday(month, salaryDay);
            if (start.isAfter(today)) {
                start = payday(month.minusMonths(1), salaryDay);
            }
            next = payday(YearMonth.from(start).plusMonths(1), salaryDay);
        }
        List<BillOccurrenceResponse> bills = billService.unpaidExpensesBetween(userId, start, next.minusDays(1));
        List<BalanceResponse.BalanceFixedItem> items = bills.stream()
                .map(o -> new BalanceResponse.BalanceFixedItem(o.billId(), o.name(), o.dueDate(), o.expectedAmount(), o.status() == BillStatus.OVERDUE))
                .toList();
        BigDecimal total = items.stream().map(BalanceResponse.BalanceFixedItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BalanceResponse.BalanceFixed(total, start, next, salaryDay, items);
    }

    /** O dia do salário no mês; 31 vale o último dia nos meses curtos. */
    static LocalDate payday(YearMonth month, int salaryDay) {
        return month.atDay(Math.min(salaryDay, month.lengthOfMonth()));
    }
}
