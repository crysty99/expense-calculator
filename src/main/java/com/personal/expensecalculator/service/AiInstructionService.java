package com.personal.expensecalculator.service;

import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.generated.model.AiInstructionRequestDTO;
import com.personal.generated.model.AiInstructionResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AiInstructionService {

    private final AiConversationService aiConversationService;
    private final EventReadinessService eventReadinessService;

    public AiInstructionResponseDTO processAiInstruction(AiInstructionRequestDTO request) {
        AiConversation conversation = aiConversationService.getOrCreateActiveConversation(request.getEventId());

        AiMessage userMessage = aiConversationService.addUserMessage(conversation, request.getMessage());

        String assistantMessage = buildTemporaryAssistantMessage(userMessage.getContent());

        aiConversationService.addAssistantMessage(conversation, assistantMessage);

        AiInstructionResponseDTO response = new AiInstructionResponseDTO();
        response.setConversationId(conversation.getId());
        response.setAssistantMessage(assistantMessage);
        response.setClarificationNeeded(false);
        response.setRequiresConfirmation(false);
        response.setExecutedActions(java.util.List.of());
        response.setReadiness(eventReadinessService.validateEventReadiness(request.getEventId()));

        return response;
    }

    private String buildTemporaryAssistantMessage(String userMessage) {
        return "Am primit mesajul: \"" + userMessage + "\". Interpretarea AI și executarea acțiunilor vor fi adăugate în pasul următor.";
    }
}