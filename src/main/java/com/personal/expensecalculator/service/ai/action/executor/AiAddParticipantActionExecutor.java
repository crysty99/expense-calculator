package com.personal.expensecalculator.service.ai.action.executor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiAddParticipantPayload;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.service.ParticipantService;
import com.personal.expensecalculator.service.ai.action.AiActionExecutor;
import com.personal.generated.model.AiActionType;
import com.personal.generated.model.ParticipantCreateDTO;
import com.personal.generated.model.ParticipantViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AiAddParticipantActionExecutor implements AiActionExecutor {

    private final ObjectMapper objectMapper;
    private final ParticipantService participantService;

    @Override
    public AiActionType getSupportedType() {
        return AiActionType.ADD_PARTICIPANT;
    }

    @Override
    public AiActionExecutionResult execute(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    ) {
        AiAddParticipantPayload payload = readPayload(plannedAction.payloadJson());
        System.out.println("payload: " + payload);
        ParticipantCreateDTO request = new ParticipantCreateDTO();
        request.setDisplayName(normalizeDisplayName(payload.displayName()));

        ParticipantViewDTO savedParticipant = participantService.addParticipant(
                context.event().id(),
                request
        );

        return AiActionExecutionResult.executed(
                "Am adăugat participantul " + savedParticipant.getDisplayName() + ".",
                toJson(savedParticipant),
                "PARTICIPANT",
                savedParticipant.getId()
        );
    }

    private AiAddParticipantPayload readPayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new BusinessException("ADD_PARTICIPANT payload is required.");
        }

        try {
            return objectMapper.readValue(payloadJson, AiAddParticipantPayload.class);
        } catch (Exception exception) {
            throw new BusinessException("Invalid ADD_PARTICIPANT payload.");
        }
    }

    private String normalizeDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new BusinessException("Participant display name is required.");
        }

        return displayName.trim();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }
}