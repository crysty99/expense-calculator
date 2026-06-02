package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SplitRuleTargetResolver {

    private final ExpenseService expenseService;
    private final ExpenseItemService expenseItemService;
    private final SplitRuleRepository splitRuleRepository;

    public void applyTarget(SplitRuleCreateDTO request, Event event, SplitRule splitRule) {
        if (request.getRuleType() == SplitRuleType.EXPENSE_SPLIT) {
            applyExpenseTarget(request, event, splitRule);
            return;
        }

        if (request.getRuleType() == SplitRuleType.ITEM_SPLIT) {
            applyItemTarget(request, event, splitRule);
            return;
        }

        throw new BusinessException("Unsupported split rule type: " + request.getRuleType());
    }

    private void applyExpenseTarget(SplitRuleCreateDTO request, Event event, SplitRule splitRule) {
        Expense expense = expenseService.getExpenseEntityById(request.getTargetExpenseId());

        validateExpenseBelongsToEvent(expense, event.getId());
        validateNoDuplicateExpenseRule(request, event, expense);

        splitRule.setTargetExpense(expense);
    }

    private void applyItemTarget(SplitRuleCreateDTO request, Event event, SplitRule splitRule) {
        ExpenseItem item = expenseItemService.getExpenseItemEntityById(request.getTargetExpenseItemId());

        validateExpenseItemBelongsToEvent(item, event.getId());
        validateNoDuplicateItemRule(request, event, item);

        splitRule.setTargetExpenseItem(item);
    }

    private void validateNoDuplicateExpenseRule(SplitRuleCreateDTO request, Event event, Expense expense) {
        boolean exists = splitRuleRepository.existsByEventIdAndTargetExpenseIdAndRuleTypeAndTargetTypeAndActiveTrue(
                event.getId(),
                expense.getId(),
                request.getRuleType(),
                request.getTargetType()
        );

        if (exists) {
            throw new BusinessException("An active split rule already exists for this expense.");
        }
    }

    private void validateNoDuplicateItemRule(SplitRuleCreateDTO request, Event event, ExpenseItem item) {
        boolean exists = splitRuleRepository.existsByEventIdAndTargetExpenseItemIdAndRuleTypeAndTargetTypeAndActiveTrue(
                event.getId(),
                item.getId(),
                request.getRuleType(),
                request.getTargetType()
        );

        if (exists) {
            throw new BusinessException("An active split rule already exists for this expense item.");
        }
    }

    private void validateExpenseBelongsToEvent(Expense expense, Long eventId) {
        if (!expense.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Target expense does not belong to the provided event.");
        }
    }

    private void validateExpenseItemBelongsToEvent(ExpenseItem item, Long eventId) {
        if (!item.getExpense().getEvent().getId().equals(eventId)) {
            throw new BusinessException("Target expense item does not belong to the provided event.");
        }
    }
}