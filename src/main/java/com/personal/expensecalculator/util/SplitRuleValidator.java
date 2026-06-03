package com.personal.expensecalculator.util;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitTargetType;
import org.springframework.stereotype.Component;

@Component
public class SplitRuleValidator {

    public void validateCreateRequest(SplitRuleCreateDTO request) {
        validateBaseCreateFields(request);
        validateSupportedSplitMethod(request.getSplitMethod());
        validateRuleTargetCombination(request);
    }

    public void validateUpdateRequest(SplitRuleUpdateDTO request) {
        if (request.getParticipantIds() != null && request.getParticipantIds().isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }
    }

    private void validateBaseCreateFields(SplitRuleCreateDTO request) {
        if (request.getEventId() == null) {
            throw new BusinessException("Event id is required.");
        }

        if (request.getRuleType() == null) {
            throw new BusinessException("Split rule type is required.");
        }

        if (request.getTargetType() == null) {
            throw new BusinessException("Split target type is required.");
        }

        if (request.getSplitMethod() == null) {
            throw new BusinessException("Split method is required.");
        }

        if (request.getParticipantIds() == null || request.getParticipantIds().isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }
    }

    private void validateSupportedSplitMethod(SplitMethod splitMethod) {
        if (splitMethod != SplitMethod.EQUAL) {
            throw new BusinessException("Only EQUAL split method is supported for now.");
        }
    }

    private void validateRuleTargetCombination(SplitRuleCreateDTO request) {
        if (request.getRuleType() == SplitRuleType.EXPENSE_SPLIT) {
            validateExpenseSplitRequest(request);
            return;
        }

        if (request.getRuleType() == SplitRuleType.ITEM_SPLIT) {
            validateItemSplitRequest(request);
            return;
        }

        if (request.getRuleType() == SplitRuleType.CATEGORY_SPLIT) {
            validateCategorySplitRequest(request);
            return;
        }

        throw new BusinessException("Only EXPENSE_SPLIT, ITEM_SPLIT and CATEGORY_SPLIT rules are supported for now.");
    }

    private void validateExpenseSplitRequest(SplitRuleCreateDTO request) {
        if (request.getTargetType() != SplitTargetType.EXPENSE) {
            throw new BusinessException("EXPENSE_SPLIT must target EXPENSE.");
        }

        if (request.getTargetExpenseId() == null) {
            throw new BusinessException("Target expense id is required for EXPENSE_SPLIT.");
        }

        if (request.getTargetExpenseItemId() != null) {
            throw new BusinessException("Target expense item id must not be provided for EXPENSE_SPLIT.");
        }

        if (request.getTargetCategory() != null) {
            throw new BusinessException("Target category must not be provided for EXPENSE_SPLIT.");
        }
    }

    private void validateItemSplitRequest(SplitRuleCreateDTO request) {
        if (request.getTargetType() != SplitTargetType.ITEM) {
            throw new BusinessException("ITEM_SPLIT must target ITEM.");
        }

        if (request.getTargetExpenseItemId() == null) {
            throw new BusinessException("Target expense item id is required for ITEM_SPLIT.");
        }

        if (request.getTargetExpenseId() != null) {
            throw new BusinessException("Target expense id must not be provided for ITEM_SPLIT.");
        }

        if (request.getTargetCategory() != null) {
            throw new BusinessException("Target category must not be provided for ITEM_SPLIT.");
        }
    }

    private void validateCategorySplitRequest(SplitRuleCreateDTO request) {
        if (request.getTargetType() != SplitTargetType.CATEGORY) {
            throw new BusinessException("CATEGORY_SPLIT must target CATEGORY.");
        }

        if (request.getTargetCategory() == null) {
            throw new BusinessException("Target category is required for CATEGORY_SPLIT.");
        }

        if (request.getTargetExpenseId() != null) {
            throw new BusinessException("Target expense id must not be provided for CATEGORY_SPLIT.");
        }

        if (request.getTargetExpenseItemId() != null) {
            throw new BusinessException("Target expense item id must not be provided for CATEGORY_SPLIT.");
        }
    }
}