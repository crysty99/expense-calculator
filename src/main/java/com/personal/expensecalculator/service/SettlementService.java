package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.BalanceCalculationDTO;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.SettlementTransactionDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class SettlementService {

    public List<SettlementTransactionDTO> calculateSettlementTransactions(List<BalanceCalculationDTO> balances) {
        List<MutableSettlementParty> creditors = balances.stream()
                .filter(balance -> balance.netBalance().compareTo(BigDecimal.ZERO) > 0)
                .map(balance -> new MutableSettlementParty(
                        balance.participantId(),
                        balance.participantName(),
                        MoneyUtils.normalize(balance.netBalance())
                ))
                .sorted(Comparator.comparing(MutableSettlementParty::getRemaining).reversed())
                .toList();

        List<MutableSettlementParty> debtors = balances.stream()
                .filter(balance -> balance.netBalance().compareTo(BigDecimal.ZERO) < 0)
                .map(balance -> new MutableSettlementParty(
                        balance.participantId(),
                        balance.participantName(),
                        MoneyUtils.normalize(balance.netBalance().abs())
                ))
                .sorted(Comparator.comparing(MutableSettlementParty::getRemaining).reversed())
                .toList();

        List<SettlementTransactionDTO> transactions = new ArrayList<>();

        int debtorIndex = 0;
        int creditorIndex = 0;

        while (debtorIndex < debtors.size() && creditorIndex < creditors.size()) {
            MutableSettlementParty debtor = debtors.get(debtorIndex);
            MutableSettlementParty creditor = creditors.get(creditorIndex);

            BigDecimal transferAmount = debtor.getRemaining().min(creditor.getRemaining());
            transferAmount = MoneyUtils.normalize(transferAmount);

            if (transferAmount.compareTo(BigDecimal.ZERO) > 0) {
                SettlementTransactionDTO transaction = new SettlementTransactionDTO();
                transaction.setFromParticipantId(debtor.getParticipantId());
                transaction.setFromParticipantName(debtor.getParticipantName());
                transaction.setToParticipantId(creditor.getParticipantId());
                transaction.setToParticipantName(creditor.getParticipantName());
                transaction.setAmount(transferAmount);

                transactions.add(transaction);
            }

            debtor.subtract(transferAmount);
            creditor.subtract(transferAmount);

            if (debtor.isSettled()) {
                debtorIndex++;
            }

            if (creditor.isSettled()) {
                creditorIndex++;
            }
        }

        return transactions;
    }

    private static final class MutableSettlementParty {

        private final Long participantId;
        private final String participantName;
        private BigDecimal remaining;

        private MutableSettlementParty(Long participantId, String participantName, BigDecimal remaining) {
            this.participantId = participantId;
            this.participantName = participantName;
            this.remaining = MoneyUtils.normalize(remaining);
        }

        private Long getParticipantId() {
            return participantId;
        }

        private String getParticipantName() {
            return participantName;
        }

        private BigDecimal getRemaining() {
            return remaining;
        }

        private void subtract(BigDecimal amount) {
            remaining = MoneyUtils.normalize(remaining.subtract(MoneyUtils.normalize(amount)));
        }

        private boolean isSettled() {
            return remaining.compareTo(BigDecimal.ZERO) == 0;
        }
    }
}