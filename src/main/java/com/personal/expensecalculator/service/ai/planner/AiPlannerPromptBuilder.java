package com.personal.expensecalculator.service.ai.planner;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AiPlannerPromptBuilder {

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

                For split rules:
                - Always provide ruleType, targetType and splitMethod explicitly.
                - Supported splitMethod values are EQUAL, PERCENTAGE, SHARES.
                - For EQUAL, participant value must be null or omitted inside payloadJson.
                - For PERCENTAGE, participant values are percentages.
                - For SHARES, participant values are shares.
                - Do not invent participants, expenses, or items that are not in context.
                - If a name is ambiguous, return no action and explain the ambiguity in assistantMessage.

                Return only valid JSON matching the planner output schema.
                """;
    }

    public String buildUserPrompt(
            String userMessage,
            AiEventContext context
    ) {
        return """
                User message:
                %s

                Event context:
                %s
                """.formatted(
                userMessage,
                toJson(context)
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize AI event context.", exception);
        }
    }
}