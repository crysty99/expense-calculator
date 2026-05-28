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
        validateRequiredCreateFields(request);
        validateSupportedSplitMethod(request.getSplitMethod());

        if (request.getRuleType() == SplitRuleType.EXPENSE_SPLIT) {
            validateExpenseSplitRequest(request);
            return;
        }

        if (request.getRuleType() == SplitRuleType.ITEM_SPLIT) {
            validateItemSplitRequest(request);
            return;
        }

        throw new BusinessException("Only EXPENSE_SPLIT and ITEM_SPLIT rules are supported for now.");
    }

    public void validateUpdateRequest(SplitRuleUpdateDTO request) {
        if (request == null) {
            throw new BusinessException("Split rule update request is required.");
        }

        if (request.getParticipantIds() != null && request.getParticipantIds().isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }
    }

    private void validateRequiredCreateFields(SplitRuleCreateDTO request) {
        if (request == null) {
            throw new BusinessException("Split rule create request is required.");
        }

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
    }
}