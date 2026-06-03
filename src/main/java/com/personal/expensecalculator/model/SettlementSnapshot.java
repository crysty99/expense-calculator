package com.personal.expensecalculator.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "settlement_snapshots")
public class SettlementSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false)
    private OffsetDateTime createdAt;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPaidAmount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalOwedAmount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalSettlementAmount;

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SettlementSnapshotBalance> balances = new ArrayList<>();

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SettlementSnapshotTransaction> transactions = new ArrayList<>();

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public void addBalance(SettlementSnapshotBalance balance) {
        balance.setSnapshot(this);
        balances.add(balance);
    }

    public void addTransaction(SettlementSnapshotTransaction transaction) {
        transaction.setSnapshot(this);
        transactions.add(transaction);
    }
}