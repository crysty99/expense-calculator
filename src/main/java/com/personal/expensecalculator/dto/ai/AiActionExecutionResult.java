package com.personal.expensecalculator.dto.ai;

import com.personal.generated.model.AiActionStatus;

public record AiActionExecutionResult(
        AiActionStatus status,
        String assistantMessage,
        String resolvedPayloadJson,
        String resultEntityType,
        Long resultEntityId,
        String errorMessage
) {

    public static AiActionExecutionResult executed(
            String assistantMessage,
            String resolvedPayloadJson,
            String resultEntityType,
            Long resultEntityId
    ) {
        return new AiActionExecutionResult(
                AiActionStatus.EXECUTED,
                assistantMessage,
                resolvedPayloadJson,
                resultEntityType,
                resultEntityId,
                null
        );
    }

    public static AiActionExecutionResult failed(String errorMessage) {
        return new AiActionExecutionResult(
                AiActionStatus.FAILED,
                null,
                null,
                null,
                null,
                errorMessage
        );
    }

    public static AiActionExecutionResult needsClarification(
            String assistantMessage,
            String resolvedPayloadJson
    ) {
        return new AiActionExecutionResult(
                AiActionStatus.NEEDS_CLARIFICATION,
                assistantMessage,
                resolvedPayloadJson,
                null,
                null,
                null
        );
    }

    public static AiActionExecutionResult requiresConfirmation(
            String assistantMessage,
            String resolvedPayloadJson,
            String resultEntityType,
            Long resultEntityId
    ) {
        return new AiActionExecutionResult(
                AiActionStatus.REQUIRES_CONFIRMATION,
                assistantMessage,
                resolvedPayloadJson,
                resultEntityType,
                resultEntityId,
                null
        );
    }
}