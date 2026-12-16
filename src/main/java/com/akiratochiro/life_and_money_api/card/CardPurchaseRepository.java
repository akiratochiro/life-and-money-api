package com.akiratochiro.life_and_money_api.card;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface CardPurchaseRepository extends JpaRepository<CardPurchase, Long> {

    List<CardPurchase> findAllByUserIdOrderByCardIdAscPurchaseDateAscIdAsc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CardPurchase p where p.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
