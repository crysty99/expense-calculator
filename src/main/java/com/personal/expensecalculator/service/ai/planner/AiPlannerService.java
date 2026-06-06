package com.personal.expensecalculator.service.ai.planner;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;

public interface AiPlannerService {

    AiPlannerResult plan(
            String userMessage,
            AiEventContext context
    );
}