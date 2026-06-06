package com.personal.expensecalculator.util;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleParticipantDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitTargetType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class SplitRuleValidator {

    public void validateCreateRequest(SplitRuleCreateDTO request) {
        validateBaseCreateFields(request);
        validateParticipantsForMethod(request.getSplitMethod(), request.getParticipants());
        validateRuleTargetCombination(request);
    }

    public void validateUpdateRequest(SplitRuleUpdateDTO request) {
        if (request.getParticipants() != null) {
            validateParticipantsForUpdate(request.getParticipants());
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

        if (request.getParticipants() == null || request.getParticipants().isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }

        validateSupportedSplitMethod(request.getSplitMethod());
    }

    private void validateSupportedSplitMethod(SplitMethod splitMethod) {
        if (splitMethod != SplitMethod.EQUAL
                && splitMethod != SplitMethod.PERCENTAGE
                && splitMethod != SplitMethod.SHARES) {
            throw new BusinessException("Only EQUAL, PERCENTAGE and SHARES split methods are supported for now.");
        }
    }

    private void validateParticipantsForUpdate(List<SplitRuleParticipantDTO> participants) {
        if (participants.isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }

        validateParticipantIds(participants);
    }

    private void validateParticipantsForMethod(SplitMethod splitMethod, List<SplitRuleParticipantDTO> participants) {
        validateParticipantIds(participants);

        if (splitMethod == SplitMethod.EQUAL) {
            validateEqualSplitParticipants(participants);
            return;
        }

        if (splitMethod == SplitMethod.PERCENTAGE) {
            validatePercentageSplitParticipants(participants);
            return;
        }

        if (splitMethod == SplitMethod.SHARES) {
            validateSharesSplitParticipants(participants);
        }
    }

    private void validateParticipantIds(List<SplitRuleParticipantDTO> participants) {
        Set<Long> uniqueParticipantIds = new HashSet<>();

        for (SplitRuleParticipantDTO participant : participants) {
            if (participant.getParticipantId() == null) {
                throw new BusinessException("Participant id is required.");
            }

            if (!uniqueParticipantIds.add(participant.getParticipantId())) {
                throw new BusinessException("Duplicate split rule participant id: " + participant.getParticipantId());
            }
        }
    }

    private void validateEqualSplitParticipants(List<SplitRuleParticipantDTO> participants) {
        for (SplitRuleParticipantDTO participant : participants) {
            if (participant.getValue() != null) {
                throw new BusinessException("Participant value must not be provided for EQUAL split.");
            }
        }
    }

    private void validatePercentageSplitParticipants(List<SplitRuleParticipantDTO> participants) {
        BigDecimal totalPercentage = BigDecimal.ZERO;

        for (SplitRuleParticipantDTO participant : participants) {
            if (participant.getValue() == null) {
                throw new BusinessException("Participant value is required for PERCENTAGE split.");
            }

            if (participant.getValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Participant percentage must be greater than zero.");
            }

            totalPercentage = totalPercentage.add(participant.getValue());
        }

        if (totalPercentage.compareTo(new BigDecimal("100")) != 0) {
            throw new BusinessException("Percentage split values must total 100.");
        }
    }

    private void validateSharesSplitParticipants(List<SplitRuleParticipantDTO> participants) {
        for (SplitRuleParticipantDTO participant : participants) {
            if (participant.getValue() == null) {
                throw new BusinessException("Participant value is required for SHARES split.");
            }

            if (participant.getValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Participant shares value must be greater than zero.");
            }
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