package com.personal.expensecalculator.service.ai.action;

import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.generated.model.AiActionType;

public interface AiActionExecutor {

    AiActionType getSupportedType();

    AiActionExecutionResult execute(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    );
}