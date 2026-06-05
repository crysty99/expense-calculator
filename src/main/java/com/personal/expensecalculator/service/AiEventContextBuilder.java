package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiClarification;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.ExpensePayment;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SettlementAdjustment;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.expensecalculator.repository.AiActionRepository;
import com.personal.expensecalculator.repository.AiClarificationRepository;
import com.personal.expensecalculator.repository.AiConversationRepository;
import com.personal.expensecalculator.repository.AiMessageRepository;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SettlementAdjustmentRepository;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.generated.model.AiClarificationStatus;
import com.personal.generated.model.EventReadinessDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiEventContextBuilder {

    private final EventService eventService;
    private final EventReadinessService eventReadinessService;

    private final ParticipantRepository participantRepository;
    private final ExpenseRepository expenseRepository;
    private final SplitRuleRepository splitRuleRepository;
    private final SettlementAdjustmentRepository settlementAdjustmentRepository;

    private final AiConversationRepository aiConversationRepository;
    private final AiMessageRepository aiMessageRepository;
    private final AiActionRepository aiActionRepository;
    private final AiClarificationRepository aiClarificationRepository;

    public AiEventContext buildContext(Long eventId) {
        Event event = eventService.getEventEntityById(eventId);

        List<Participant> participants = participantRepository.findAllByEventIdOrderByDisplayNameAsc(eventId);

        List<Expense> expenses = expenseRepository.findAllByEventIdWithItems(eventId);
        expenseRepository.findAllByEventIdWithPayments(eventId);

        List<SplitRule> splitRules = splitRuleRepository.findAllActiveByEventIdWithParticipants(eventId);

        List<SettlementAdjustment> settlementAdjustments =
                settlementAdjustmentRepository.findAllActiveByEventIdWithParticipants(eventId);

        EventReadinessDTO readiness = eventReadinessService.validateEventReadiness(eventId);

        AiEventContext.ConversationContext conversationContext = buildConversationContext(eventId);

        return new AiEventContext(
                toEventContext(event),
                participants.stream().map(this::toParticipantContext).toList(),
                expenses.stream().map(this::toExpenseContext).toList(),
                splitRules.stream().map(this::toSplitRuleContext).toList(),
                settlementAdjustments.stream().map(this::toSettlementAdjustmentContext).toList(),
                readiness,
                conversationContext
        );
    }

    private AiEventContext.EventContext toEventContext(Event event) {
        return new AiEventContext.EventContext(
                event.getId(),
                event.getName(),
                event.getCurrency(),
                event.getStatus()
        );
    }

    private AiEventContext.ParticipantContext toParticipantContext(Participant participant) {
        return new AiEventContext.ParticipantContext(
                participant.getId(),
                participant.getDisplayName(),
                participant.isActive()
        );
    }

    private AiEventContext.ExpenseContext toExpenseContext(Expense expense) {
        List<AiEventContext.ExpenseItemContext> items = expense.getItems() == null
                ? List.of()
                : expense.getItems().stream()
                .map(item -> toExpenseItemContext(expense, item))
                .toList();

        List<AiEventContext.ExpensePaymentContext> payments = expense.getPayments() == null
                ? List.of()
                : expense.getPayments().stream()
                .map(payment -> toExpensePaymentContext(expense, payment))
                .toList();

        return new AiEventContext.ExpenseContext(
                expense.getId(),
                expense.getTitle(),
                expense.getAmount(),
                expense.getCategory(),
                items,
                payments
        );
    }

    private AiEventContext.ExpenseItemContext toExpenseItemContext(
            Expense expense,
            ExpenseItem item
    ) {
        return new AiEventContext.ExpenseItemContext(
                item.getId(),
                expense.getId(),
                expense.getTitle(),
                item.getName(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getAmount(),
                item.getCategory()
        );
    }

    private AiEventContext.ExpensePaymentContext toExpensePaymentContext(
            Expense expense,
            ExpensePayment payment
    ) {
        Participant paidByParticipant = payment.getPaidByParticipant();

        return new AiEventContext.ExpensePaymentContext(
                payment.getId(),
                expense.getId(),
                paidByParticipant == null ? null : paidByParticipant.getId(),
                paidByParticipant == null ? null : paidByParticipant.getDisplayName(),
                payment.getAmount(),
                payment.getNote()
        );
    }

    private AiEventContext.SplitRuleContext toSplitRuleContext(SplitRule splitRule) {
        return new AiEventContext.SplitRuleContext(
                splitRule.getId(),
                splitRule.getRuleType(),
                splitRule.getTargetType(),
                splitRule.getTargetExpense() == null ? null : splitRule.getTargetExpense().getId(),
                splitRule.getTargetExpense() == null ? null : splitRule.getTargetExpense().getTitle(),
                splitRule.getTargetExpenseItem() == null ? null : splitRule.getTargetExpenseItem().getId(),
                splitRule.getTargetExpenseItem() == null ? null : splitRule.getTargetExpenseItem().getName(),
                splitRule.getTargetCategory(),
                splitRule.getSplitMethod(),
                splitRule.getParticipants() == null
                        ? List.of()
                        : splitRule.getParticipants().stream()
                        .map(this::toSplitRuleParticipantContext)
                        .toList(),
                splitRule.getNote()
        );
    }

    private AiEventContext.SplitRuleParticipantContext toSplitRuleParticipantContext(
            SplitRuleParticipant participant
    ) {
        Participant ruleParticipant = participant.getParticipant();

        return new AiEventContext.SplitRuleParticipantContext(
                ruleParticipant == null ? null : ruleParticipant.getId(),
                ruleParticipant == null ? null : ruleParticipant.getDisplayName(),
                participant.getShareValue()
        );
    }

    private AiEventContext.SettlementAdjustmentContext toSettlementAdjustmentContext(
            SettlementAdjustment adjustment
    ) {
        return new AiEventContext.SettlementAdjustmentContext(
                adjustment.getId(),
                adjustment.getFromParticipant().getId(),
                adjustment.getFromParticipant().getDisplayName(),
                adjustment.getToParticipant().getId(),
                adjustment.getToParticipant().getDisplayName(),
                adjustment.getAmount(),
                adjustment.getNote()
        );
    }

    private AiEventContext.ConversationContext buildConversationContext(Long eventId) {
        AiConversation conversation = aiConversationRepository.findByEventId(eventId).orElse(null);

        if (conversation == null) {
            return new AiEventContext.ConversationContext(
                    null,
                    List.of(),
                    List.of(),
                    null
            );
        }

        List<AiEventContext.MessageContext> recentMessages =
                aiMessageRepository.findTop20ByConversationIdOrderByCreatedAtDesc(conversation.getId())
                        .stream()
                        .sorted(Comparator.comparing(AiMessage::getCreatedAt))
                        .map(this::toMessageContext)
                        .toList();

        List<AiEventContext.ActionContext> recentActions =
                aiActionRepository.findTop20ByConversationIdOrderByCreatedAtDesc(conversation.getId())
                        .stream()
                        .sorted(Comparator.comparing(AiAction::getCreatedAt))
                        .map(this::toActionContext)
                        .toList();

        AiEventContext.ClarificationContext pendingClarification =
                aiClarificationRepository.findFirstByConversationIdAndStatusOrderByCreatedAtDesc(
                                conversation.getId(),
                                AiClarificationStatus.PENDING
                        )
                        .map(this::toClarificationContext)
                        .orElse(null);

        return new AiEventContext.ConversationContext(
                conversation.getId(),
                recentMessages,
                recentActions,
                pendingClarification
        );
    }

    private AiEventContext.MessageContext toMessageContext(AiMessage message) {
        return new AiEventContext.MessageContext(
                message.getId(),
                message.getRole().name(),
                message.getContent()
        );
    }

    private AiEventContext.ActionContext toActionContext(AiAction action) {
        return new AiEventContext.ActionContext(
                action.getId(),
                action.getActionType().name(),
                action.getStatus().name(),
                action.getResultEntityType(),
                action.getResultEntityId(),
                action.getErrorMessage()
        );
    }

    private AiEventContext.ClarificationContext toClarificationContext(AiClarification clarification) {
        return new AiEventContext.ClarificationContext(
                clarification.getId(),
                clarification.getQuestion(),
                clarification.getOptionsJson()
        );
    }
}