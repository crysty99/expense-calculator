package com.personal.expensecalculator.dto.ai;

import java.util.List;

public record AiPlannerResult(
        String assistantMessage,
        List<AiPlannedAction> actions
) {

    public static AiPlannerResult empty(String assistantMessage) {
        return new AiPlannerResult(
                assistantMessage,
                List.of()
        );
    }
}