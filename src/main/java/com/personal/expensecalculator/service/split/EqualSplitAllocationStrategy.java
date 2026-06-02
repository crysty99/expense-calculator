package com.personal.expensecalculator.service.split;

import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.SplitMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class EqualSplitAllocationStrategy implements SplitAllocationStrategy {

    @Override
    public SplitMethod getSupportedMethod() {
        return SplitMethod.EQUAL;
    }

    @Override
    public List<BigDecimal> allocate(
            BigDecimal amount,
            List<Participant> participants,
            SplitRule rule
    ) {
        return MoneyUtils.splitEqually(amount, participants.size());
    }
}