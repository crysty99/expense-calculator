package com.personal.expensecalculator.dto.ai;

import java.math.BigDecimal;

public record AiSplitRuleParticipantPayload(
        Long participantId,
        String participantName,
        BigDecimal value
) {
}