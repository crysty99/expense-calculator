package com.personal.expensecalculator.service.split;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.generated.model.SplitMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class SplitAllocationStrategyResolver {

    private final Map<SplitMethod, SplitAllocationStrategy> strategiesByMethod;

    public SplitAllocationStrategyResolver(List<SplitAllocationStrategy> strategies) {
        this.strategiesByMethod = new EnumMap<>(SplitMethod.class);

        for (SplitAllocationStrategy strategy : strategies) {
            SplitMethod method = strategy.getSupportedMethod();

            if (strategiesByMethod.containsKey(method)) {
                throw new BusinessException("Duplicate split allocation strategy for method: " + method);
            }

            strategiesByMethod.put(method, strategy);
        }
    }

    public List<BigDecimal> allocate(
            BigDecimal amount,
            List<Participant> participants,
            SplitRule rule
    ) {
        SplitMethod splitMethod = rule == null ? SplitMethod.EQUAL : rule.getSplitMethod();
        SplitAllocationStrategy strategy = strategiesByMethod.get(splitMethod);

        if (strategy == null) {
            throw new BusinessException("Unsupported split method: " + splitMethod);
        }

        return strategy.allocate(amount, participants, rule);
    }
}