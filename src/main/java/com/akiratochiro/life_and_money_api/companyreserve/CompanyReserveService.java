package com.akiratochiro.life_and_money_api.companyreserve;

import com.akiratochiro.life_and_money_api.company.CompanyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * As reservas da empresa (decisão 36). O dinheiro reservado continua no caixa: o saldo da empresa não
 * muda, e o disponível desconta o reservado ({@link #reservedTotal}). O resgate devolve o valor ao
 * disponível; a compra em si é uma despesa avulsa, que é quem tira do saldo.
 */
@Service
public class CompanyReserveService {

    private final CompanyReserveRepository reserves;
    private final ReserveMovementRepository movements;
    private final CompanyService companyService;
    private final Clock clock;

    public CompanyReserveService(CompanyReserveRepository reserves, ReserveMovementRepository movements,
                                 CompanyService companyService, Clock clock) {
        this.reserves = reserves;
        this.movements = movements;
        this.companyService = companyService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompanyReserveResponse> list(Long userId, Long companyId) {
        companyService.getOwned(userId, companyId);
        List<CompanyReserve> all = reserves.findAllByCompanyIdOrderByIdAsc(companyId);
        Map<Long, BigDecimal> saved = savedByReserve(all.stream().map(CompanyReserve::getId).toList());
        return all.stream().map(reserve -> response(reserve, saved.getOrDefault(reserve.getId(), BigDecimal.ZERO))).toList();
    }

    @Transactional
    public CompanyReserveResponse create(Long userId, Long companyId, CompanyReserveRequest request) {
        companyService.getActiveOwned(userId, companyId);
        CompanyReserve reserve = reserves.save(new CompanyReserve(userId, companyId, request.name(), request.targetAmount(),
                request.deadline()));
        return response(reserve, BigDecimal.ZERO);
    }

    @Transactional
    public CompanyReserveResponse update(Long userId, Long companyId, Long reserveId, CompanyReserveRequest request) {
        companyService.getActiveOwned(userId, companyId);
        CompanyReserve reserve = find(companyId, reserveId);
        reserve.change(request.name(), request.targetAmount(), request.deadline());
        return response(reserve, saved(reserveId));
    }

    /** Excluir a reserva leva os movimentos: o valor guardado volta ao disponível. */
    @Transactional
    public void delete(Long userId, Long companyId, Long reserveId) {
        companyService.getActiveOwned(userId, companyId);
        CompanyReserve reserve = find(companyId, reserveId);
        movements.deleteAllByReserveId(reserve.getId());
        reserves.delete(reserve);
    }

    @Transactional(readOnly = true)
    public List<ReserveMovementResponse> movements(Long userId, Long companyId, Long reserveId) {
        companyService.getOwned(userId, companyId);
        find(companyId, reserveId);
        return movements.findAllByReserveIdOrderByDateDescIdDesc(reserveId).stream().map(ReserveMovementResponse::from).toList();
    }

    @Transactional
    public CompanyReserveResponse move(Long userId, Long companyId, Long reserveId, ReserveMovementRequest request) {
        companyService.getActiveOwned(userId, companyId);
        CompanyReserve reserve = find(companyId, reserveId);
        if (request.date().isAfter(LocalDate.now(clock))) {
            throw new InvalidReserveMovementException("A data não pode estar no futuro: registre o movimento quando ele acontecer.");
        }
        BigDecimal saved = saved(reserveId);
        if (request.kind() == ReserveMovement.Kind.WITHDRAWAL && request.amount().compareTo(saved) > 0) {
            throw new InvalidReserveMovementException("A reserva tem " + brl(saved) + ": não dá para resgatar mais que isso.");
        }
        ReserveMovement movement = movements.save(new ReserveMovement(userId, reserveId, request.kind(), request.amount(), request.date()));
        return response(reserve, saved.add(movement.signedAmount()));
    }

    /** Desfaz um movimento; um aporte só sai se o saldo da reserva não ficar negativo. */
    @Transactional
    public CompanyReserveResponse deleteMovement(Long userId, Long companyId, Long reserveId, Long movementId) {
        companyService.getActiveOwned(userId, companyId);
        CompanyReserve reserve = find(companyId, reserveId);
        ReserveMovement movement = movements.findByIdAndReserveId(movementId, reserveId)
                .orElseThrow(CompanyReserveNotFoundException::new);
        BigDecimal after = saved(reserveId).subtract(movement.signedAmount());
        if (after.signum() < 0) {
            throw new InvalidReserveMovementException("Sem este aporte, a reserva ficaria negativa: exclua antes o resgate.");
        }
        movements.delete(movement);
        return response(reserve, after);
    }

    /** O total reservado da empresa hoje, para o disponível do caixa. */
    @Transactional(readOnly = true)
    public BigDecimal reservedTotal(Long companyId) {
        List<Long> ids = reserves.findAllByCompanyIdOrderByIdAsc(companyId).stream().map(CompanyReserve::getId).toList();
        return savedByReserve(ids).values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Para a conta

    public record ReserveExportRow(Long id, Long companyId, String name, BigDecimal targetAmount, LocalDate deadline,
                            List<ReserveMovementResponse> movements) {
    }

    @Transactional(readOnly = true)
    public List<ReserveExportRow> listAll(Long userId) {
        Map<Long, List<ReserveMovementResponse>> byReserve = movements.findAllByUserIdOrderByReserveIdAscDateAscIdAsc(userId).stream()
                .collect(Collectors.groupingBy(ReserveMovement::getReserveId,
                        Collectors.mapping(ReserveMovementResponse::from, Collectors.toList())));
        return reserves.findAllByUserIdOrderByCompanyIdAscIdAsc(userId).stream()
                .map(r -> new ReserveExportRow(r.getId(), r.getCompanyId(), r.getName(), r.getTargetAmount(), r.getDeadline(),
                        byReserve.getOrDefault(r.getId(), List.of())))
                .toList();
    }

    /** Para a exclusão da conta, antes das empresas. */
    @Transactional
    public void deleteAllOf(Long userId) {
        movements.deleteAllByUserId(userId);
        reserves.deleteAllByUserId(userId);
    }

    // Apoio

    private CompanyReserve find(Long companyId, Long reserveId) {
        return reserves.findByIdAndCompanyId(reserveId, companyId).orElseThrow(CompanyReserveNotFoundException::new);
    }

    private BigDecimal saved(Long reserveId) {
        return savedByReserve(List.of(reserveId)).getOrDefault(reserveId, BigDecimal.ZERO);
    }

    private Map<Long, BigDecimal> savedByReserve(List<Long> reserveIds) {
        if (reserveIds.isEmpty()) {
            return Map.of();
        }
        LocalDate today = LocalDate.now(clock);
        return movements.findAllByReserveIdInOrderByDateDescIdDesc(reserveIds).stream()
                .filter(m -> !m.getDate().isAfter(today))
                .collect(Collectors.groupingBy(ReserveMovement::getReserveId,
                        Collectors.reducing(BigDecimal.ZERO, ReserveMovement::signedAmount, BigDecimal::add)));
    }

    private CompanyReserveResponse response(CompanyReserve reserve, BigDecimal saved) {
        LocalDate today = LocalDate.now(clock);
        BigDecimal remaining = reserve.getTargetAmount().subtract(saved).max(BigDecimal.ZERO);
        if (remaining.signum() == 0) {
            return new CompanyReserveResponse(reserve.getId(), reserve.getName(), reserve.getTargetAmount(), reserve.getDeadline(),
                    saved, BigDecimal.ZERO, null, CompanyReserveResponse.Status.REACHED);
        }
        LocalDate deadline = reserve.getDeadline();
        if (deadline != null && today.isAfter(deadline)) {
            return new CompanyReserveResponse(reserve.getId(), reserve.getName(), reserve.getTargetAmount(), deadline,
                    saved, remaining, null, CompanyReserveResponse.Status.OVERDUE);
        }
        BigDecimal monthly = deadline == null ? null : remaining.divide(BigDecimal.valueOf(Math.max(1,
                ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(deadline)))), 2, RoundingMode.UP);
        return new CompanyReserveResponse(reserve.getId(), reserve.getName(), reserve.getTargetAmount(), deadline,
                saved, remaining, monthly, CompanyReserveResponse.Status.IN_PROGRESS);
    }

    private static String brl(BigDecimal value) {
        return com.akiratochiro.life_and_money_api.taxengine.Money.brl(value);
    }
}
