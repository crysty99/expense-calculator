package com.personal.expensecalculator.dto.ai;

import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;

import java.util.List;

public record AiCreateOrUpdateSplitRulePayload(
        Long splitRuleId,

        SplitRuleType ruleType,
        SplitTargetType targetType,
        SplitMethod splitMethod,

        Long targetExpenseId,
        String targetExpenseName,

        Long targetExpenseItemId,
        String targetExpenseItemName,

        ExpenseCategory targetCategory,

        List<AiSplitRuleParticipantPayload> participants,
        String note
) {
}