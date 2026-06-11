package com.personal.expensecalculator.service.ai.planner;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.dto.ai.AiPlannerOutputDTO;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AiPlannerOutputMapper {

    private final ObjectMapper objectMapper;

    public AiPlannerResult toPlannerResult(AiPlannerOutputDTO output) {
        if (output == null) {
            return AiPlannerResult.empty("Nu am putut interpreta mesajul.");
        }

        List<AiPlannedAction> actions = output.actions() == null
                ? List.of()
                : output.actions().stream()
                .filter(action -> action != null && action.actionType() != null)
                .map(action -> new AiPlannedAction(
                        action.actionType(),
                        toPayloadJson(action)
                ))
                .toList();

        return new AiPlannerResult(
                output.assistantMessage(),
                actions
        );
    }

    private String toPayloadJson(AiPlannerOutputDTO.ActionDTO action) {
        if (action.payloadJson() == null || action.payloadJson().isNull() || action.payloadJson().isMissingNode()) {
            return "{}";
        }

        try {
            return objectMapper.writeValueAsString(action.payloadJson());
        } catch (Exception exception) {
            return "{}";
        }
    }
}