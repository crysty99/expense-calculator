package com.personal.expensecalculator.service.ai;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.generated.model.AiActionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class AiActionExecutorResolver {

    private final Map<AiActionType, AiActionExecutor> executorsByType;

    public AiActionExecutorResolver(List<AiActionExecutor> executors) {
        this.executorsByType = new EnumMap<>(AiActionType.class);

        for (AiActionExecutor executor : executors) {
            AiActionType type = executor.getSupportedType();

            if (executorsByType.containsKey(type)) {
                throw new BusinessException("Duplicate AI action executor for type: " + type);
            }

            executorsByType.put(type, executor);
        }
    }

    public AiActionExecutor resolve(AiActionType type) {
        AiActionExecutor executor = executorsByType.get(type);

        if (executor == null) {
            throw new BusinessException("Unsupported AI action type: " + type);
        }

        return executor;
    }
}