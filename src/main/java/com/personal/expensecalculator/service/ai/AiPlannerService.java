package com.personal.expensecalculator.service.ai;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;

import java.util.List;

public interface AiPlannerService {

    List<AiPlannedAction> planActions(
            String userMessage,
            AiEventContext context
    );
}