package com.personal.expensecalculator.dto;

import java.math.BigDecimal;

public record BalanceCalculationDTO(
        Long participantId,
        String participantName,
        BigDecimal paidAmount,
        BigDecimal owedAmount,
        BigDecimal netBalance
) {
}