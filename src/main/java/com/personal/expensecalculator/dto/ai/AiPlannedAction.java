package com.personal.expensecalculator.dto.ai;

import com.personal.generated.model.AiActionType;

public record AiPlannedAction(
        AiActionType type,
        String payloadJson
) {
}