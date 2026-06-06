package com.personal.expensecalculator.service.ai.action;

import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.repository.AiActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiActionAuditService {

    private final AiActionRepository aiActionRepository;

    public AiAction saveActionResult(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiPlannedAction plannedAction,
            AiActionExecutionResult result
    ) {
        AiAction action = new AiAction();
        action.setConversation(conversation);
        action.setSourceMessage(sourceMessage);
        action.setActionType(plannedAction.type());
        action.setStatus(result.status());
        action.setPayloadJson(plannedAction.payloadJson());
        action.setResolvedPayloadJson(result.resolvedPayloadJson());
        action.setAssistantMessage(result.assistantMessage());
        action.setResultEntityType(result.resultEntityType());
        action.setResultEntityId(result.resultEntityId());
        action.setErrorMessage(result.errorMessage());

        return aiActionRepository.save(action);
    }
}