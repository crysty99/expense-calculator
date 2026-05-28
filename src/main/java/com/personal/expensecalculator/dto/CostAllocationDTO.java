package com.personal.expensecalculator.dto;

import java.math.BigDecimal;

public record CostAllocationDTO(
        Long participantId,
        String participantName,
        Long sourceId,
        String sourceName,
        CostAllocationSourceType sourceType,
        BigDecimal amount
) {
}