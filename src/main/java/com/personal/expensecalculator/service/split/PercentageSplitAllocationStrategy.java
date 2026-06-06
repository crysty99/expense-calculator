package com.personal.expensecalculator.service.split;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.SplitMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
public class PercentageSplitAllocationStrategy implements SplitAllocationStrategy {

    @Override
    public SplitMethod getSupportedMethod() {
        return SplitMethod.PERCENTAGE;
    }

    @Override
    public List<BigDecimal> allocate(
            BigDecimal amount,
            List<Participant> participants,
            SplitRule rule
    ) {
        if (rule == null) {
            throw new BusinessException("PERCENTAGE split requires a split rule.");
        }

        validateRuleParticipants(rule, participants);

        List<BigDecimal> shares = new ArrayList<>();
        BigDecimal allocatedTotal = MoneyUtils.zero();

        for (int i = 0; i < participants.size(); i++) {
            Participant participant = participants.get(i);

            BigDecimal share;
            if (i == participants.size() - 1) {
                share = MoneyUtils.normalize(amount.subtract(allocatedTotal));
            } else {
                BigDecimal percentage = getPercentage(rule, participant);
                share = calculatePercentageAmount(amount, percentage);
                allocatedTotal = allocatedTotal.add(share);
            }

            shares.add(share);
        }

        return shares;
    }

    private void validateRuleParticipants(SplitRule rule, List<Participant> participants) {
        if (rule.getParticipants() == null || rule.getParticipants().isEmpty()) {
            throw new BusinessException("PERCENTAGE split rule has no participants.");
        }

        for (Participant participant : participants) {
            getPercentage(rule, participant);
        }
    }

    private BigDecimal getPercentage(SplitRule rule, Participant participant) {
        return rule.getParticipants().stream()
                .filter(ruleParticipant -> ruleParticipant.getParticipant().getId().equals(participant.getId()))
                .map(SplitRuleParticipant::getShareValue)
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "PERCENTAGE value not found for participant: " + participant.getDisplayName()
                ));
    }

    private BigDecimal calculatePercentageAmount(BigDecimal amount, BigDecimal percentage) {
        return MoneyUtils.normalize(
                amount.multiply(percentage)
                        .divide(new BigDecimal("100"), 10, RoundingMode.HALF_UP)
        );
    }
}