package com.akiratochiro.life_and_money_api.companyreserve;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ReserveMovementRepository extends JpaRepository<ReserveMovement, Long> {

    List<ReserveMovement> findAllByReserveIdInOrderByDateDescIdDesc(Collection<Long> reserveIds);

    List<ReserveMovement> findAllByReserveIdOrderByDateDescIdDesc(Long reserveId);

    Optional<ReserveMovement> findByIdAndReserveId(Long id, Long reserveId);

    List<ReserveMovement> findAllByUserIdOrderByReserveIdAscDateAscIdAsc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ReserveMovement m where m.reserveId = :reserveId")
    int deleteAllByReserveId(@Param("reserveId") Long reserveId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ReserveMovement m where m.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
