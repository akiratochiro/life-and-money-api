package com.akiratochiro.life_and_money_api.transaction;

import com.akiratochiro.life_and_money_api.category.Category;
import com.akiratochiro.life_and_money_api.category.CategoryService;
import com.akiratochiro.life_and_money_api.category.CategoryType;
import com.akiratochiro.life_and_money_api.shared.GoalNotFoundException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;
    private final GoalOwnershipChecker goalOwnershipChecker;
    private final ApplicationEventPublisher eventPublisher;
    /** Pelo provider: quem implementa (a retirada) depende deste service, e o construtor faria um ciclo de beans. */
    private final ObjectProvider<TransactionOrigins> origins;
    /** Pelo provider, como as origens: o cartão depende deste service. */
    private final ObjectProvider<CardPurchases> cardPurchases;

    public TransactionService(TransactionRepository transactionRepository, CategoryService categoryService,
                              GoalOwnershipChecker goalOwnershipChecker, ApplicationEventPublisher eventPublisher,
                              ObjectProvider<TransactionOrigins> origins, ObjectProvider<CardPurchases> cardPurchases) {
        this.cardPurchases = cardPurchases;
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
        this.goalOwnershipChecker = goalOwnershipChecker;
        this.eventPublisher = eventPublisher;
        this.origins = origins;
    }

    /** De onde vieram estas transações (as que vieram de outra feature). */
    @Transactional(readOnly = true)
    public Map<Long, TransactionOrigin> originsOf(Long userId, Collection<Long> transactionIds) {
        Map<Long, TransactionOrigin> result = new java.util.HashMap<>();
        if (!transactionIds.isEmpty()) {
            origins.orderedStream().forEach(source -> result.putAll(source.originsOf(userId, transactionIds)));
        }
        return result;
    }

    /**
     * Para a feature de origem acompanhar uma mudança dela (a retirada editada muda o valor e a data do
     * lançamento). Não passa pela trava de {@link #update}, que existe justamente para mandar o usuário
     * mudar na origem.
     */
    @Transactional
    public void syncFromOrigin(Long userId, Long transactionId, BigDecimal amount, LocalDate transactionDate) {
        Transaction transaction = findOwned(userId, transactionId);
        transaction.update(transaction.getCategoryId(), transaction.getGoalId(), amount, transactionDate, transaction.getDescription());
    }

    @Transactional
    public Transaction create(Long userId, Long categoryId, Long goalId, BigDecimal amount,
                              LocalDate transactionDate, String description) {
        Category category = categoryService.getActiveOwned(userId, categoryId);
        validateGoal(userId, goalId, category);
        return transactionRepository.save(
                new Transaction(userId, categoryId, goalId, amount, transactionDate, description));
    }

    /**
     * A transação do extrato, com a forma de pagamento (decisão 38). No crédito, o valor é o total da compra:
     * vira uma transação por parcela, a k-ésima na data da compra + (k − 1) meses, e o resto da divisão em
     * centavos fica na primeira. Volta a primeira parcela.
     */
    @Transactional
    public Transaction create(Long userId, TransactionRequest request) {
        PaymentMethod method = request.method();
        if (method != PaymentMethod.CREDIT) {
            Category category = categoryService.getActiveOwned(userId, request.categoryId());
            requireExpenseFor(method, category);
            Transaction transaction = create(userId, request.categoryId(), request.goalId(), request.amount(), request.transactionDate(),
                    request.description());
            transaction.payWith(method);
            return transaction;
        }
        if (request.cardId() == null) {
            throw new InvalidPaymentException("Escolha o cartão.");
        }
        Category category = categoryService.getActiveOwned(userId, request.categoryId());
        if (category.getType() != CategoryType.EXPENSE || request.goalId() != null) {
            throw new InvalidPaymentException("No crédito, só despesas: receitas e aportes em metas saem da conta.");
        }
        int count = request.installments() == null ? 1 : request.installments();
        Long purchaseId = cardPurchases.getObject().record(userId, request.cardId(), request.amount(), count, request.transactionDate());
        List<BigDecimal> parts = split(request.amount(), count);
        List<Transaction> installments = new java.util.ArrayList<>();
        for (int k = 1; k <= count; k++) {
            installments.add(Transaction.installment(userId, request.categoryId(), parts.get(k - 1),
                    request.transactionDate().plusMonths(k - 1), request.description(), request.cardId(), purchaseId, k, count));
        }
        return transactionRepository.saveAll(installments).getFirst();
    }

    /** Divide em centavos; o que sobra da divisão vai para a primeira parcela. */
    static List<BigDecimal> split(BigDecimal total, int count) {
        long cents = total.movePointRight(2).longValueExact();
        long each = cents / count;
        long first = each + cents % count;
        List<BigDecimal> parts = new java.util.ArrayList<>();
        for (int k = 0; k < count; k++) {
            parts.add(BigDecimal.valueOf(k == 0 ? first : each, 2));
        }
        return parts;
    }

    private static void requireExpenseFor(PaymentMethod method, Category category) {
        if (method == PaymentMethod.DEBIT && category.getType() != CategoryType.EXPENSE) {
            throw new InvalidPaymentException("O débito é só para despesas.");
        }
    }

    /**
     * A edição pelo extrato. Na parcela do crédito, só a categoria e a descrição mudam, e valem para a compra
     * inteira; valor, data e parcelas pedem excluir e lançar de novo. Fora do crédito, a forma de pagamento
     * troca entre conta e débito.
     */
    @Transactional
    public Transaction update(Long userId, Long transactionId, TransactionRequest request) {
        Transaction transaction = findOwned(userId, transactionId);
        if (transaction.getPaymentMethod() == PaymentMethod.CREDIT) {
            return updateInstallments(userId, transaction, request);
        }
        if (request.method() == PaymentMethod.CREDIT) {
            throw new InvalidPaymentException("Para passar uma transação para o cartão de crédito, exclua e lance de novo no crédito.");
        }
        Transaction updated = update(userId, transactionId, request.categoryId(), request.goalId(), request.amount(),
                request.transactionDate(), request.description());
        requireExpenseFor(request.method(), categoryService.getOwned(userId, updated.getCategoryId()));
        updated.payWith(request.method());
        return updated;
    }

    private Transaction updateInstallments(Long userId, Transaction transaction, TransactionRequest request) {
        boolean sameCard = request.cardId() == null || request.cardId().equals(transaction.getCardId());
        boolean sameInstallments = request.installments() == null || request.installments().equals(transaction.getInstallmentCount());
        if (request.method() != PaymentMethod.CREDIT || !sameCard || !sameInstallments
                || transaction.getAmount().compareTo(request.amount()) != 0
                || !transaction.getTransactionDate().equals(request.transactionDate())) {
            throw new InvalidPaymentException("Esta é a parcela " + transaction.getInstallmentNumber() + " de "
                    + transaction.getInstallmentCount() + " de uma compra no cartão: para mudar valor, data, cartão ou parcelas, "
                    + "exclua a compra e lance de novo.");
        }
        Category category = transaction.getCategoryId().equals(request.categoryId())
                ? categoryService.getOwned(userId, request.categoryId())
                : categoryService.getActiveOwned(userId, request.categoryId());
        if (category.getType() != CategoryType.EXPENSE || request.goalId() != null) {
            throw new InvalidPaymentException("No crédito, só despesas: receitas e aportes em metas saem da conta.");
        }
        for (Transaction sibling : transactionRepository.findAllByCardPurchaseIdOrderByInstallmentNumberAsc(transaction.getCardPurchaseId())) {
            sibling.update(request.categoryId(), null, sibling.getAmount(), sibling.getTransactionDate(), request.description());
        }
        return transaction;
    }

    @Transactional
    public Transaction update(Long userId, Long transactionId, Long categoryId, Long goalId,
                              BigDecimal amount, LocalDate transactionDate, String description) {
        Transaction transaction = findOwned(userId, transactionId);
        TransactionOrigin origin = originsOf(userId, List.of(transactionId)).get(transactionId);
        if (origin != null && (transaction.getAmount().compareTo(amount) != 0 || !transaction.getTransactionDate().equals(transactionDate))) {
            throw new LinkedTransactionException("Este lançamento vem de " + origin.label() + ": mude o valor e a data na "
                    + "retirada, na página da empresa.");
        }

        Category category = transaction.getCategoryId().equals(categoryId)
                ? categoryService.getOwned(userId, categoryId)
                : categoryService.getActiveOwned(userId, categoryId);

        validateGoal(userId, goalId, category);
        transaction.update(categoryId, goalId, amount, transactionDate, description);
        return transaction;
    }

    private void validateGoal(Long userId, Long goalId, Category category) {
        if (goalId == null) {
            return;
        }
        if (category.getType() != CategoryType.SAVING) {
            throw new GoalRequiresSavingCategoryException();
        }
        if (!goalOwnershipChecker.isOwnedBy(goalId, userId)) {
            throw new GoalNotFoundException();
        }
    }

    private Transaction findOwned(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(TransactionNotFoundException::new);
    }


    @Transactional(readOnly = true)
    public List<Transaction> list(Long userId, YearMonth month){
        return transactionRepository.findAllByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(userId, month.atDay(1), month.atEndOfMonth());
    }

    /**
     * O evento sai antes do DELETE e roda na mesma transação: quem aponta para esta transação
     * (o pagamento de uma conta) solta a referência primeiro, e se isso falhar nada é apagado.
     */
    @Transactional
    public void delete(Long userId, Long transactionId){
        Transaction transaction = findOwned(userId, transactionId);
        if (transaction.getCardPurchaseId() != null) {
            deletePurchase(userId, transaction.getCardPurchaseId());
            return;
        }
        eventPublisher.publishEvent(new TransactionDeletingEvent(userId, transactionId));
        transactionRepository.delete(transaction);
    }

    /** A parcela não existe sozinha: excluir uma leva a compra inteira (decisão 38). */
    private void deletePurchase(Long userId, Long purchaseId) {
        List<Transaction> installments = transactionRepository.findAllByCardPurchaseIdOrderByInstallmentNumberAsc(purchaseId);
        for (Transaction installment : installments) {
            eventPublisher.publishEvent(new TransactionDeletingEvent(userId, installment.getId()));
        }
        transactionRepository.deleteAll(installments);
        transactionRepository.flush();
        cardPurchases.getObject().delete(purchaseId);
    }

    /** As parcelas dos cartões, para as faturas. */
    @Transactional(readOnly = true)
    public List<Transaction> listByCards(Long userId, Collection<Long> cardIds) {
        if (cardIds.isEmpty()) {
            return List.of();
        }
        return transactionRepository.findAllByUserIdAndCardIdInOrderByTransactionDateAscIdAsc(userId, cardIds);
    }

    /** As somas por tipo de categoria e forma de pagamento no período, para o saldo atual (decisão 39). */
    @Transactional(readOnly = true)
    public List<MethodTotal> sumByTypeAndMethod(Long userId, LocalDate from, LocalDate to) {
        return transactionRepository.sumByTypeAndMethod(userId, from, to);
    }

    /** Quantas transações usam o cartão: com alguma, ele não pode ser excluído, só arquivado. */
    @Transactional(readOnly = true)
    public boolean anyOnCard(Long cardId) {
        return transactionRepository.existsByCardId(cardId);
    }

    /** As transações do usuário com esses ids; ids de outro usuário são ignorados. */
    @Transactional(readOnly = true)
    public List<Transaction> findAllOwned(Long userId, Collection<Long> transactionIds) {
        if (transactionIds.isEmpty()) {
            return List.of();
        }
        return transactionRepository.findAllByUserIdAndIdIn(userId, transactionIds);
    }

    @Transactional(readOnly = true)
    public List<CategoryTotal> sumByCategory(Long userId, CategoryType type, YearMonth month) {
        return transactionRepository.sumByCategory(userId, type, month.atDay(1), month.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public List<CategoryTotal> sumExpensesByCategory(Long userId, YearMonth month) {
        return sumByCategory(userId, CategoryType.EXPENSE, month);
    }

    @Transactional(readOnly = true)
    public List<MonthlyTypeTotal> sumByMonthAndType(Long userId, YearMonth from, YearMonth to) {
        return transactionRepository.sumByMonthAndType(userId, from.atDay(1), to.atEndOfMonth());
    }



    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> savedByGoal(Long userId) {
        return transactionRepository.sumByGoal(userId).stream()
                .collect(Collectors.toMap(GoalTotal::goalId, GoalTotal::total));
    }

    /** Todas as transações do usuário, da mais antiga para a mais recente: para o export da conta. */
    @Transactional(readOnly = true)
    public List<Transaction> listAll(Long userId) {
        return transactionRepository.findAllByUserIdOrderByTransactionDateAscIdAsc(userId);
    }

    /** Para a exclusão da conta: apaga tudo o que esta feature guarda do usuário. */
    @Transactional
    public void deleteAllOf(Long userId) {
        transactionRepository.deleteAllByUserId(userId);
    }
}
