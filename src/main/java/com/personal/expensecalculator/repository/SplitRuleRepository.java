package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.SplitRule;
import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SplitRuleRepository extends JpaRepository<SplitRule, Long> {

    List<SplitRule> findAllByEventIdAndActiveTrue(Long eventId);

    List<SplitRule> findAllByEventIdAndRuleTypeAndActiveTrue(
            Long eventId,
            SplitRuleType ruleType
    );

    Optional<SplitRule> findByEventIdAndTargetExpenseIdAndRuleTypeAndTargetTypeAndActiveTrue(
            Long eventId,
            Long targetExpenseId,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );

    boolean existsByEventIdAndTargetExpenseIdAndRuleTypeAndTargetTypeAndActiveTrue(
            Long eventId,
            Long targetExpenseId,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );

    Optional<SplitRule> findByEventIdAndTargetExpenseItemIdAndRuleTypeAndTargetTypeAndActiveTrue(
            Long eventId,
            Long targetExpenseItemId,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );

    boolean existsByEventIdAndTargetExpenseItemIdAndRuleTypeAndTargetTypeAndActiveTrue(
            Long eventId,
            Long targetExpenseItemId,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );

    boolean existsByEventIdAndTargetCategoryAndRuleTypeAndTargetTypeAndActiveTrue(
            Long eventId,
            ExpenseCategory targetCategory,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );

    @Query("""
            select distinct sr
            from SplitRule sr
            left join fetch sr.participants srp
            left join fetch srp.participant
            left join fetch sr.targetExpense
            left join fetch sr.targetExpenseItem
            where sr.event.id = :eventId
              and sr.active = true
            """)
    List<SplitRule> findAllActiveByEventIdWithParticipants(Long eventId);

    @Query("""
            select distinct sr
            from SplitRule sr
            left join fetch sr.participants srp
            left join fetch srp.participant
            where sr.event.id = :eventId
              and sr.targetExpense.id = :expenseId
              and sr.ruleType = :ruleType
              and sr.targetType = :targetType
              and sr.active = true
            """)
    Optional<SplitRule> findActiveExpenseRuleWithParticipants(
            Long eventId,
            Long expenseId,
            SplitRuleType ruleType,
            SplitTargetType targetType
    );
}