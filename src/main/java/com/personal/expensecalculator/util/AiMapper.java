package com.personal.expensecalculator.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiClarification;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.generated.model.AiActionStatus;
import com.personal.generated.model.AiActionType;
import com.personal.generated.model.AiActionViewDTO;
import com.personal.generated.model.AiClarificationOptionDTO;
import com.personal.generated.model.AiClarificationStatus;
import com.personal.generated.model.AiClarificationViewDTO;
import com.personal.generated.model.AiConversationViewDTO;
import com.personal.generated.model.AiMessageRole;
import com.personal.generated.model.AiMessageViewDTO;

import java.util.List;

public final class AiMapper {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private AiMapper() {
    }

    public static AiConversationViewDTO toConversationViewDTO(
            AiConversation conversation,
            List<AiMessage> messages,
            List<AiAction> recentActions,
            AiClarification pendingClarification
    ) {
        AiConversationViewDTO dto = new AiConversationViewDTO();

        dto.setId(conversation.getId());
        dto.setEventId(conversation.getEvent().getId());
        dto.setStatus(conversation.getStatus().name());
        dto.setMessages(messages.stream().map(AiMapper::toMessageViewDTO).toList());
        dto.setRecentActions(recentActions.stream().map(AiMapper::toActionViewDTO).toList());

        if (pendingClarification != null) {
            dto.setPendingClarification(toClarificationViewDTO(pendingClarification));
        }

        return dto;
    }

    public static AiMessageViewDTO toMessageViewDTO(AiMessage message) {
        AiMessageViewDTO dto = new AiMessageViewDTO();

        dto.setId(message.getId());
        dto.setRole(AiMessageRole.fromValue(message.getRole().name()));
        dto.setContent(message.getContent());
        dto.setCreatedAt(message.getCreatedAt());

        return dto;
    }

    public static AiActionViewDTO toActionViewDTO(AiAction action) {
        AiActionViewDTO dto = new AiActionViewDTO();

        dto.setId(action.getId());
        dto.setType(AiActionType.fromValue(action.getActionType().name()));
        dto.setStatus(AiActionStatus.fromValue(action.getStatus().name()));
        dto.setSummary(buildActionSummary(action));
        dto.setResultEntityType(action.getResultEntityType());
        dto.setResultEntityId(action.getResultEntityId());
        dto.setErrorMessage(action.getErrorMessage());

        return dto;
    }

    public static AiClarificationViewDTO toClarificationViewDTO(AiClarification clarification) {
        AiClarificationViewDTO dto = new AiClarificationViewDTO();

        dto.setId(clarification.getId());
        dto.setStatus(AiClarificationStatus.fromValue(clarification.getStatus().name()));
        dto.setQuestion(clarification.getQuestion());
        dto.setOptions(parseOptions(clarification.getOptionsJson()));

        return dto;
    }

    private static String buildActionSummary(AiAction action) {
        if (action.getResultEntityType() != null && action.getResultEntityId() != null) {
            return action.getActionType().name()
                    + " -> "
                    + action.getResultEntityType()
                    + " "
                    + action.getResultEntityId();
        }

        if (action.getErrorMessage() != null) {
            return action.getActionType().name() + " failed";
        }

        return action.getActionType().name();
    }

    private static List<AiClarificationOptionDTO> parseOptions(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return List.of();
        }

        try {
            return OBJECT_MAPPER.readValue(
                    optionsJson,
                    new TypeReference<List<AiClarificationOptionDTO>>() {
                    }
            );
        } catch (Exception ignored) {
            return List.of();
        }
    }
}