package com.personal.expensecalculator.dto.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.personal.generated.model.AiActionType;

import java.util.List;

public record AiPlannerOutputDTO(
        String assistantMessage,
        List<ActionDTO> actions
) {

    public record ActionDTO(
            AiActionType actionType,
            JsonNode payloadJson
    ) {
    }
}