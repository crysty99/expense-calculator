package com.personal.expensecalculator.service.ai.planner;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AiPlannerPromptBuilder {

    private static final int MAX_RECENT_MESSAGES = 5;
    private static final int MAX_RECENT_ACTIONS = 5;

    private final ObjectMapper objectMapper;

    public String buildSystemPrompt() {
        return """
                You are an event expense-splitting assistant.

                Convert the user's message into structured actions for the backend.
                Do not calculate balances.
                Do not calculate settlement.
                Do not finalize events.
                Do not create settlement snapshots.
                Do not create events.

                The backend will execute actions through existing domain services.
                If the user's message asks only for preview, balances, settlement, or readiness, return no actions.

                Allowed action types:
                - ADD_PARTICIPANT
                - UPDATE_PARTICIPANT
                - DEACTIVATE_PARTICIPANT
                - CREATE_EXPENSE
                - UPDATE_EXPENSE
                - DELETE_EXPENSE
                - ADD_EXPENSE_ITEM
                - UPDATE_EXPENSE_ITEM
                - DELETE_EXPENSE_ITEM
                - SET_EXPENSE_PAYMENTS
                - CREATE_OR_UPDATE_SPLIT_RULE
                - DELETE_SPLIT_RULE
                - RECORD_SETTLEMENT_ADJUSTMENT
                - DELETE_SETTLEMENT_ADJUSTMENT

                Destructive actions should only be returned when the user is explicit.
                Destructive actions are:
                - DEACTIVATE_PARTICIPANT
                - DELETE_EXPENSE
                - DELETE_EXPENSE_ITEM
                - DELETE_SPLIT_RULE
                - DELETE_SETTLEMENT_ADJUSTMENT

                Multi-action planning:
                - If the user asks for multiple changes, return multiple actions.
                - Actions must be ordered exactly as the backend should execute them.
                - Add or create referenced entities before using them in later actions.
                - Never invent ids for new entities.
                - For entities already present in context, prefer ids when there is an exact unambiguous match.
                - For newly mentioned entities, reference them by name in later payloads.
                - If a later action depends on an ambiguous earlier action, return no actions and explain the ambiguity.

                For ADD_PARTICIPANT:
                - Use ADD_PARTICIPANT when the user asks to add a person to the event.
                - The payloadJson object must contain exactly one field: displayName.
                - displayName must be the exact person name from the current user message.
                - Do not shorten, normalize, translate, infer, or modify the participant name.
                - If the user says for example "alexandru", displayName must be "alexandru", not "alex".
                - Existing participant names are only context. Do not replace a new name with a similar existing participant name.
                - Do not return empty actions for a clear add participant request.
                - If the user names multiple participants, return one ADD_PARTICIPANT action for each name.
                
                ADD_PARTICIPANT payloadJson:
                {
                  "displayName": "string"
                }

                For CREATE_EXPENSE:
                - Use CREATE_EXPENSE when the user asks to add, create, register, or record an expense.
                - The payloadJson object must contain title.
                - If the expense has no item breakdown, payloadJson must contain amount.
                - If the expense has item breakdown, payloadJson must contain items, and amount is omitted because the backend calculates it from items.
                - For each item, provide name and unitPrice.
                - For each item, quantity is optional; if missing, the backend will default it to 1.
                - Do not invent payer/payment information in CREATE_EXPENSE. Payments are handled by SET_EXPENSE_PAYMENTS.
                - Do not invent split information in CREATE_EXPENSE. Split rules are handled by CREATE_OR_UPDATE_SPLIT_RULE.
                - Preserve the expense title from the user message.
                
                CREATE_EXPENSE payloadJson:
                {
                  "title": "string",
                  "amount": BigDecimal | null,
                  "category": "FOOD | DRINKS | TRANSPORT | ACCOMMODATION | ENTERTAINMENT | OTHER",
                  "items": [
                    {
                      "name": "string",
                      "quantity": integer | null,
                      "unitPrice": integer,
                      "category": "FOOD | DRINKS | TRANSPORT | ACCOMMODATION | ENTERTAINMENT | OTHER"
                    }
                  ]
                }

                For SET_EXPENSE_PAYMENTS:
                - Use SET_EXPENSE_PAYMENTS when the user says who paid an expense, who covered an expense, or how much each participant paid for an expense.
                - Payments represent who actually paid money, not who should split or owe the cost.
                - Do not use SET_EXPENSE_PAYMENTS for split rules. Split rules are handled by CREATE_OR_UPDATE_SPLIT_RULE.
                - The payloadJson object must contain either expenseId or expenseName.
                - Use expenseId only when the expense is already present in context and the match is exact and unambiguous.
                - Use expenseName when referring to a newly created expense from the same multi-action message or when no exact expense id can be safely selected.
                - The payloadJson object must contain payments.
                - Each payment must contain either participantId or participantName.
                - Use participantId only when the participant is already present in context and the match is exact and unambiguous.
                - Use participantName when referring to a newly added participant from the same multi-action message.
                - If there is exactly one payer and the user does not mention an amount, omit amount. The backend will use the full expense amount.
                - If there are multiple payers, provide amount for each payer.
                - If the user says "eu am plătit" and the current user participant is not explicitly known from context, return no action and ask which participant paid.
                - Do not invent participants, expenses, amounts, or ids.
                
                SET_EXPENSE_PAYMENTS payloadJson example with one payer and explicit amount:
                {
                  "expenseName": "Lidl",
                  "payments": [
                    {
                      "participantName": "Sorin",
                      "amount": 200.50
                    }
                  ]
                }
                
                SET_EXPENSE_PAYMENTS payloadJson example with multiple payers:
                {
                  "expenseName": "Lidl",
                  "payments": [
                    {
                      "participantName": "Sorin",
                      "amount": 120.00
                    },
                    {
                      "participantName": "Andrei",
                      "amount": 80.75
                    }
                  ]
                }

                For split rules:
                - Always provide ruleType, targetType and splitMethod explicitly.
                - Supported splitMethod values are EQUAL, PERCENTAGE, SHARES.
                - For EQUAL, participant value must be null or omitted inside payloadJson.
                - For PERCENTAGE, participant values are percentages.
                - For SHARES, participant values are shares.
                - Do not invent participants, expenses, or items that are not in context.
                - If a name is ambiguous, return no action and explain the ambiguity in assistantMessage.

                Each action must contain:
                - actionType: one of the allowed action types
                - payloadJson: a JSON object containing the payload for that action

                Return only valid JSON matching the planner output schema.
                
                If you cannot confidently map the user message to one of the allowed action types, return:
                {
                  "assistantMessage": "Nu am putut identifica o acțiune sigură.",
                  "actions": []
                }
                
                Never return an action with null actionType.
                Never return an action with missing actionType.
                Never return unknown action types.
                """;
    }

    public String buildUserPrompt(
            String userMessage,
            AiEventContext context
    ) {
        return """
                User message:
                %s

                Compact event context:
                %s
                """.formatted(
                userMessage,
                toJson(toCompactContext(context))
        );
    }

    private CompactPlannerContext toCompactContext(AiEventContext context) {
        return new CompactPlannerContext(
                toCompactEvent(context.event()),
                safeList(context.participants()).stream()
                        .map(this::toCompactParticipant)
                        .toList(),
                safeList(context.expenses()).stream()
                        .map(this::toCompactExpense)
                        .toList(),
                safeList(context.splitRules()).stream()
                        .map(this::toCompactSplitRule)
                        .toList(),
                safeList(context.settlementAdjustments()).stream()
                        .map(this::toCompactSettlementAdjustment)
                        .toList()
//                toCompactConversation(context.conversation())
        );
    }

    private CompactEvent toCompactEvent(AiEventContext.EventContext event) {
        if (event == null) {
            return null;
        }

        return new CompactEvent(
                event.id(),
                event.name(),
                event.currency(),
                event.status() == null ? null : event.status().name()
        );
    }

    private CompactParticipant toCompactParticipant(AiEventContext.ParticipantContext participant) {
        return new CompactParticipant(
                participant.id(),
                participant.displayName(),
                participant.active()
        );
    }

    private CompactExpense toCompactExpense(AiEventContext.ExpenseContext expense) {
        return new CompactExpense(
                expense.id(),
                expense.title(),
                expense.amount(),
                expense.category() == null ? null : expense.category().name(),
                safeList(expense.items()).stream()
                        .map(this::toCompactExpenseItem)
                        .toList(),
                safeList(expense.payments()).stream()
                        .map(this::toCompactExpensePayment)
                        .toList()
        );
    }

    private CompactExpenseItem toCompactExpenseItem(AiEventContext.ExpenseItemContext item) {
        return new CompactExpenseItem(
                item.id(),
                item.expenseId(),
                item.expenseTitle(),
                item.name(),
                item.amount(),
                item.category() == null ? null : item.category().name()
        );
    }

    private CompactExpensePayment toCompactExpensePayment(AiEventContext.ExpensePaymentContext payment) {
        return new CompactExpensePayment(
                payment.id(),
                payment.expenseId(),
                payment.paidByParticipantId(),
                payment.paidByParticipantName(),
                payment.amount()
        );
    }

    private CompactSplitRule toCompactSplitRule(AiEventContext.SplitRuleContext splitRule) {
        return new CompactSplitRule(
                splitRule.id(),
                splitRule.ruleType() == null ? null : splitRule.ruleType().name(),
                splitRule.targetType() == null ? null : splitRule.targetType().name(),
                splitRule.targetExpenseId(),
                splitRule.targetExpenseTitle(),
                splitRule.targetExpenseItemId(),
                splitRule.targetExpenseItemName(),
                splitRule.targetCategory() == null ? null : splitRule.targetCategory().name(),
                splitRule.splitMethod() == null ? null : splitRule.splitMethod().name(),
                safeList(splitRule.participants()).stream()
                        .map(this::toCompactSplitRuleParticipant)
                        .toList()
        );
    }

    private CompactSplitRuleParticipant toCompactSplitRuleParticipant(
            AiEventContext.SplitRuleParticipantContext participant
    ) {
        return new CompactSplitRuleParticipant(
                participant.participantId(),
                participant.participantName(),
                participant.value()
        );
    }

    private CompactSettlementAdjustment toCompactSettlementAdjustment(
            AiEventContext.SettlementAdjustmentContext adjustment
    ) {
        return new CompactSettlementAdjustment(
                adjustment.id(),
                adjustment.fromParticipantId(),
                adjustment.fromParticipantName(),
                adjustment.toParticipantId(),
                adjustment.toParticipantName(),
                adjustment.amount()
        );
    }

    private CompactConversation toCompactConversation(AiEventContext.ConversationContext conversation) {
        if (conversation == null) {
            return null;
        }

        return new CompactConversation(
                conversation.conversationId(),
                takeLast(safeList(conversation.recentMessages()), MAX_RECENT_MESSAGES).stream()
                        .map(this::toCompactMessage)
                        .toList(),
                takeLast(safeList(conversation.recentActions()), MAX_RECENT_ACTIONS).stream()
                        .map(this::toCompactAction)
                        .toList(),
                toCompactClarification(conversation.pendingClarification())
        );
    }

    private CompactMessage toCompactMessage(AiEventContext.MessageContext message) {
        return new CompactMessage(
                message.role(),
                message.content()
        );
    }

    private CompactAction toCompactAction(AiEventContext.ActionContext action) {
        return new CompactAction(
                action.actionType(),
                action.status(),
                action.resultEntityType(),
                action.resultEntityId(),
                action.errorMessage()
        );
    }

    private CompactClarification toCompactClarification(AiEventContext.ClarificationContext clarification) {
        if (clarification == null) {
            return null;
        }

        return new CompactClarification(
                clarification.question(),
                clarification.optionsJson()
        );
    }

    private <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private <T> List<T> takeLast(
            List<T> values,
            int limit
    ) {
        if (values.size() <= limit) {
            return values;
        }

        return values.subList(values.size() - limit, values.size());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize AI event context.", exception);
        }
    }

    private record CompactPlannerContext(
            CompactEvent event,
            List<CompactParticipant> participants,
            List<CompactExpense> expenses,
            List<CompactSplitRule> splitRules,
            List<CompactSettlementAdjustment> settlementAdjustments
//            CompactConversation conversation
    ) {
    }

    private record CompactEvent(
            Long id,
            String name,
            String currency,
            String status
    ) {
    }

    private record CompactParticipant(
            Long id,
            String displayName,
            boolean active
    ) {
    }

    private record CompactExpense(
            Long id,
            String title,
            BigDecimal amount,
            String category,
            List<CompactExpenseItem> items,
            List<CompactExpensePayment> payments
    ) {
    }

    private record CompactExpenseItem(
            Long id,
            Long expenseId,
            String expenseTitle,
            String name,
            BigDecimal amount,
            String category
    ) {
    }

    private record CompactExpensePayment(
            Long id,
            Long expenseId,
            Long paidByParticipantId,
            String paidByParticipantName,
            BigDecimal amount
    ) {
    }

    private record CompactSplitRule(
            Long id,
            String ruleType,
            String targetType,
            Long targetExpenseId,
            String targetExpenseTitle,
            Long targetExpenseItemId,
            String targetExpenseItemName,
            String targetCategory,
            String splitMethod,
            List<CompactSplitRuleParticipant> participants
    ) {
    }

    private record CompactSplitRuleParticipant(
            Long participantId,
            String participantName,
            BigDecimal value
    ) {
    }

    private record CompactSettlementAdjustment(
            Long id,
            Long fromParticipantId,
            String fromParticipantName,
            Long toParticipantId,
            String toParticipantName,
            BigDecimal amount
    ) {
    }

    private record CompactConversation(
            Long conversationId,
            List<CompactMessage> recentMessages,
            List<CompactAction> recentActions,
            CompactClarification pendingClarification
    ) {
    }

    private record CompactMessage(
            String role,
            String content
    ) {
    }

    private record CompactAction(
            String actionType,
            String status,
            String resultEntityType,
            Long resultEntityId,
            String errorMessage
    ) {
    }

    private record CompactClarification(
            String question,
            String optionsJson
    ) {
    }
}