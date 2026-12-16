package com.akiratochiro.life_and_money_api.card;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface InvoicePaymentRepository extends JpaRepository<InvoicePayment, Long> {

    List<InvoicePayment> findAllByCardIdInOrderByPaidOnAscIdAsc(Collection<Long> cardIds);

    Optional<InvoicePayment> findByIdAndCardId(Long id, Long cardId);

    boolean existsByCardId(Long cardId);

    List<InvoicePayment> findAllByUserIdAndPaidOnBetween(Long userId, LocalDate from, LocalDate to);

    List<InvoicePayment> findAllByUserIdOrderByCardIdAscPaidOnAscIdAsc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from InvoicePayment p where p.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
