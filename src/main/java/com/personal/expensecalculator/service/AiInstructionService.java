package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.ai.AiEventContext;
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
    private final AiEventContextBuilder aiEventContextBuilder;

    public AiInstructionResponseDTO processAiInstruction(AiInstructionRequestDTO request) {
        AiConversation conversation = aiConversationService.getOrCreateActiveConversation(request.getEventId());

        AiMessage userMessage = aiConversationService.addUserMessage(conversation, request.getMessage());

        AiEventContext context = aiEventContextBuilder.buildContext(request.getEventId());

        String assistantMessage = buildTemporaryAssistantMessage(userMessage.getContent(), context);

        aiConversationService.addAssistantMessage(conversation, assistantMessage);

        AiInstructionResponseDTO response = new AiInstructionResponseDTO();
        response.setConversationId(conversation.getId());
        response.setAssistantMessage(assistantMessage);
        response.setClarificationNeeded(false);
        response.setRequiresConfirmation(false);
        response.setExecutedActions(java.util.List.of());
        response.setReadiness(context.readiness());

        return response;
    }

    private String buildTemporaryAssistantMessage(
            String userMessage,
            AiEventContext context
    ) {
        return "Am primit mesajul: \""
                + userMessage
                + "\". Context încărcat pentru eventul \""
                + context.event().name()
                + "\": "
                + context.participants().size()
                + " participanți, "
                + context.expenses().size()
                + " expenses, "
                + context.splitRules().size()
                + " reguli active.";
    }
}