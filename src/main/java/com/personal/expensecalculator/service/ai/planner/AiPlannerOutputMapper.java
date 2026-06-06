package com.personal.expensecalculator.service.ai.planner;

import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.dto.ai.AiPlannerOutputDTO;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiPlannerOutputMapper {

    public AiPlannerResult toPlannerResult(AiPlannerOutputDTO output) {
        if (output == null) {
            return AiPlannerResult.empty("Nu am putut interpreta mesajul.");
        }

        List<AiPlannedAction> actions = output.actions() == null
                ? List.of()
                : output.actions().stream()
                .map(action -> new AiPlannedAction(
                        action.type(),
                        action.payloadJson()
                ))
                .toList();

        return new AiPlannerResult(
                output.assistantMessage(),
                actions
        );
    }
}