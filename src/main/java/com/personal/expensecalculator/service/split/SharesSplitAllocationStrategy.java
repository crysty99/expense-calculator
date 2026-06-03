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
public class SharesSplitAllocationStrategy implements SplitAllocationStrategy {

    @Override
    public SplitMethod getSupportedMethod() {
        return SplitMethod.SHARES;
    }

    @Override
    public List<BigDecimal> allocate(
            BigDecimal amount,
            List<Participant> participants,
            SplitRule rule
    ) {
        if (rule == null) {
            throw new BusinessException("SHARES split requires a split rule.");
        }

        BigDecimal totalShares = getTotalShares(rule);

        List<BigDecimal> shares = new ArrayList<>();
        BigDecimal allocatedTotal = MoneyUtils.zero();

        for (int i = 0; i < participants.size(); i++) {
            Participant participant = participants.get(i);

            BigDecimal shareAmount;
            if (i == participants.size() - 1) {
                shareAmount = MoneyUtils.normalize(amount.subtract(allocatedTotal));
            } else {
                BigDecimal participantShares = getShares(rule, participant);
                shareAmount = calculateShareAmount(amount, participantShares, totalShares);
                allocatedTotal = allocatedTotal.add(shareAmount);
            }

            shares.add(shareAmount);
        }

        return shares;
    }

    private BigDecimal getTotalShares(SplitRule rule) {
        BigDecimal totalShares = MoneyUtils.zero();

        for (SplitRuleParticipant participant : rule.getParticipants()) {
            if (participant.getShareValue() == null || participant.getShareValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("SHARES split participant value must be greater than zero.");
            }

            totalShares = totalShares.add(participant.getShareValue());
        }

        if (totalShares.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("SHARES split total shares must be greater than zero.");
        }

        return totalShares;
    }

    private BigDecimal getShares(SplitRule rule, Participant participant) {
        return rule.getParticipants().stream()
                .filter(ruleParticipant -> ruleParticipant.getParticipant().getId().equals(participant.getId()))
                .map(SplitRuleParticipant::getShareValue)
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "SHARES value not found for participant: " + participant.getDisplayName()
                ));
    }

    private BigDecimal calculateShareAmount(
            BigDecimal amount,
            BigDecimal participantShares,
            BigDecimal totalShares
    ) {
        return MoneyUtils.normalize(
                amount.multiply(participantShares)
                        .divide(totalShares, 10, RoundingMode.HALF_UP)
        );
    }
}