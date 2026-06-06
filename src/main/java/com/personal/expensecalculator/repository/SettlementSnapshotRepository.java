package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.SettlementSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SettlementSnapshotRepository extends JpaRepository<SettlementSnapshot, Long> {

    @Query("""
            select distinct ss
            from SettlementSnapshot ss
            left join fetch ss.balances b
            left join fetch b.participant
            where ss.event.id = :eventId
            order by ss.createdAt desc
            """)
    List<SettlementSnapshot> findAllByEventIdWithBalances(Long eventId);

    @Query("""
            select distinct ss
            from SettlementSnapshot ss
            left join fetch ss.transactions t
            left join fetch t.fromParticipant
            left join fetch t.toParticipant
            where ss.event.id = :eventId
            order by ss.createdAt desc
            """)
    List<SettlementSnapshot> findAllByEventIdWithTransactions(Long eventId);
}