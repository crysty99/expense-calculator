package com.personal.expensecalculator.service.split;

import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.generated.model.SplitMethod;

import java.math.BigDecimal;
import java.util.List;

public interface SplitAllocationStrategy {

    SplitMethod getSupportedMethod();

    List<BigDecimal> allocate(
            BigDecimal amount,
            List<Participant> participants,
            SplitRule rule
    );
}