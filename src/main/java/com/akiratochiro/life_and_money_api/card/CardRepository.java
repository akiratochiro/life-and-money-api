package com.akiratochiro.life_and_money_api.card;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface CardRepository extends JpaRepository<Card, Long> {

    List<Card> findAllByUserIdOrderByArchivedAscIdAsc(Long userId);

    Optional<Card> findByIdAndUserId(Long id, Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Card c where c.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
