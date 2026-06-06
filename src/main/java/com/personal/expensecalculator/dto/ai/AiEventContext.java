package com.personal.expensecalculator.dto.ai;

import com.personal.generated.model.EventReadinessDTO;
import com.personal.generated.model.EventStatus;
import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;

import java.math.BigDecimal;
import java.util.List;

public record AiEventContext(
        EventContext event,
        List<ParticipantContext> participants,
        List<ExpenseContext> expenses,
        List<SplitRuleContext> splitRules,
        List<SettlementAdjustmentContext> settlementAdjustments,
        EventReadinessDTO readiness,
        ConversationContext conversation
) {

    public record EventContext(
            Long id,
            String name,
            String currency,
            EventStatus status
    ) {
    }

    public record ParticipantContext(
            Long id,
            String displayName,
            boolean active
    ) {
    }

    public record ExpenseContext(
            Long id,
            String title,
            BigDecimal amount,
            ExpenseCategory category,
            List<ExpenseItemContext> items,
            List<ExpensePaymentContext> payments
    ) {
    }

    public record ExpenseItemContext(
            Long id,
            Long expenseId,
            String expenseTitle,
            String name,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount,
            ExpenseCategory category
    ) {
    }

    public record ExpensePaymentContext(
            Long id,
            Long expenseId,
            Long paidByParticipantId,
            String paidByParticipantName,
            BigDecimal amount,
            String note
    ) {
    }

    public record SplitRuleContext(
            Long id,
            SplitRuleType ruleType,
            SplitTargetType targetType,
            Long targetExpenseId,
            String targetExpenseTitle,
            Long targetExpenseItemId,
            String targetExpenseItemName,
            ExpenseCategory targetCategory,
            SplitMethod splitMethod,
            List<SplitRuleParticipantContext> participants,
            String note
    ) {
    }

    public record SplitRuleParticipantContext(
            Long participantId,
            String participantName,
            BigDecimal value
    ) {
    }

    public record SettlementAdjustmentContext(
            Long id,
            Long fromParticipantId,
            String fromParticipantName,
            Long toParticipantId,
            String toParticipantName,
            BigDecimal amount,
            String note
    ) {
    }

    public record ConversationContext(
            Long conversationId,
            List<MessageContext> recentMessages,
            List<ActionContext> recentActions,
            ClarificationContext pendingClarification
    ) {
    }

    public record MessageContext(
            Long id,
            String role,
            String content
    ) {
    }

    public record ActionContext(
            Long id,
            String actionType,
            String status,
            String resultEntityType,
            Long resultEntityId,
            String errorMessage
    ) {
    }

    public record ClarificationContext(
            Long id,
            String question,
            String optionsJson
    ) {
    }
}