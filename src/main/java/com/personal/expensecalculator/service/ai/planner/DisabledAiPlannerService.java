package com.personal.expensecalculator.service.ai.planner;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
        prefix = "app.ai.openai",
        name = "enabled",
        havingValue = "false",
        matchIfMissing = true
)
public class DisabledAiPlannerService implements AiPlannerService {

    @Override
    public AiPlannerResult plan(
            String userMessage,
            AiEventContext context
    ) {
        return AiPlannerResult.empty(
                "Momentan interpretarea AI pentru modificări nu este activă. "
                        + "Pot folosi calculele deterministe pentru preview sau settlement dacă eventul este pregătit."
        );
    }
}