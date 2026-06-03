package com.personal.expensecalculator.model;

import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "split_rules")
public class SplitRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_expense_id")
    private Expense targetExpense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_expense_item_id")
    private ExpenseItem targetExpenseItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_category", length = 50)
    private ExpenseCategory targetCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 50)
    private SplitRuleType ruleType;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 50)
    private SplitTargetType targetType;

    @Enumerated(EnumType.STRING)
    @Column(name = "split_method", nullable = false, length = 50)
    private SplitMethod splitMethod;

    @Column(nullable = false)
    private boolean active = true;

    @Column(length = 1000)
    private String note;

    @OneToMany(mappedBy = "splitRule", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SplitRuleParticipant> participants = new ArrayList<>();

    public void addParticipant(Participant participant) {
        addParticipant(participant, null);
    }

    public void addParticipant(Participant participant, BigDecimal shareValue) {
        SplitRuleParticipant splitRuleParticipant = new SplitRuleParticipant();
        splitRuleParticipant.setSplitRule(this);
        splitRuleParticipant.setParticipant(participant);
        splitRuleParticipant.setShareValue(shareValue);

        participants.add(splitRuleParticipant);
    }

    public void clearParticipants() {
        participants.clear();
    }
}