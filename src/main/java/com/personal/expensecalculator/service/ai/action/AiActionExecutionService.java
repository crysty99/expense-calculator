package com.personal.expensecalculator.service.ai.action;

import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AiActionExecutionService {

    private final AiActionExecutorResolver aiActionExecutorResolver;
    private final AiActionAuditService aiActionAuditService;

    public List<AiAction> executeActions(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            List<AiPlannedAction> plannedActions
    ) {
        List<AiAction> executedActions = new ArrayList<>();

        if (plannedActions == null || plannedActions.isEmpty()) {
            return executedActions;
        }

        for (AiPlannedAction plannedAction : plannedActions) {
            if (plannedAction == null || plannedAction.type() == null) {
                continue;
            }

            AiActionExecutionResult result = executeSingleAction(
                    conversation,
                    sourceMessage,
                    context,
                    plannedAction
            );

            AiAction savedAction = aiActionAuditService.saveActionResult(
                    conversation,
                    sourceMessage,
                    plannedAction,
                    result
            );

            executedActions.add(savedAction);

            if (isBlockingResult(result)) {
                break;
            }
        }

        return executedActions;
    }

    private AiActionExecutionResult executeSingleAction(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    ) {
        try {
            return aiActionExecutorResolver.resolve(plannedAction.type())
                    .execute(conversation, sourceMessage, context, plannedAction);
        } catch (BusinessException exception) {
            return AiActionExecutionResult.failed(exception.getMessage());
        } catch (Exception exception) {
            return AiActionExecutionResult.failed("Failed to execute AI action: " + exception.getMessage());
        }
    }

    private boolean isBlockingResult(AiActionExecutionResult result) {
        return result.status() == com.personal.generated.model.AiActionStatus.NEEDS_CLARIFICATION
                || result.status() == com.personal.generated.model.AiActionStatus.REQUIRES_CONFIRMATION
                || result.status() == com.personal.generated.model.AiActionStatus.FAILED;
    }
}