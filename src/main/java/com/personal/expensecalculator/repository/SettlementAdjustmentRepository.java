package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.SettlementAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SettlementAdjustmentRepository extends JpaRepository<SettlementAdjustment, Long> {

    List<SettlementAdjustment> findAllByEventIdAndActiveTrue(Long eventId);

    @Query("""
            select sa
            from SettlementAdjustment sa
            join fetch sa.fromParticipant
            join fetch sa.toParticipant
            where sa.event.id = :eventId
              and sa.active = true
            """)
    List<SettlementAdjustment> findAllActiveByEventIdWithParticipants(Long eventId);
}