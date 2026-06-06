package com.personal.expensecalculator.service.ai;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DisabledAiPlannerService implements AiPlannerService {

    @Override
    public List<AiPlannedAction> planActions(
            String userMessage,
            AiEventContext context
    ) {
        return List.of();
    }
}