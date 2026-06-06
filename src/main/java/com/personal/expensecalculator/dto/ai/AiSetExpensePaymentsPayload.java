package com.personal.expensecalculator.dto.ai;

import java.math.BigDecimal;
import java.util.List;

public record AiSetExpensePaymentsPayload(
        Long expenseId,
        String expenseName,
        List<PaymentPayload> payments
) {

    public record PaymentPayload(
            Long participantId,
            String participantName,
            BigDecimal amount
    ) {
    }
}