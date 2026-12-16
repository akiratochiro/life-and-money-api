package com.akiratochiro.life_and_money_api.companyreserve;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface CompanyReserveRepository extends JpaRepository<CompanyReserve, Long> {

    List<CompanyReserve> findAllByCompanyIdOrderByIdAsc(Long companyId);

    Optional<CompanyReserve> findByIdAndCompanyId(Long id, Long companyId);

    List<CompanyReserve> findAllByUserIdOrderByCompanyIdAscIdAsc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CompanyReserve r where r.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
