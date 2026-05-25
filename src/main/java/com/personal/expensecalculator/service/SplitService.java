package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.BalanceCalculationDTO;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.PersonBalanceDTO;
import com.personal.generated.model.SettlementTransactionDTO;
import com.personal.generated.model.SettlementViewDTO;
import com.personal.generated.model.SplitPreviewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SplitService {

    private final ParticipantRepository participantRepository;
    private final ExpenseRepository expenseRepository;
    private final EventService eventService;

    public SplitPreviewDTO previewSplit(Long eventId, Long draftPlanId) {
        List<BalanceCalculationDTO> balances = calculateEqualSplitBalances(eventId);

        SplitPreviewDTO response = new SplitPreviewDTO();
        response.setEventId(eventId);
        response.setBalances(
                balances.stream()
                        .map(this::toPersonBalanceDTO)
                        .toList()
        );

        return response;
    }

    public List<PersonBalanceDTO> getEventBalances(Long eventId) {
        return calculateEqualSplitBalances(eventId).stream()
                .map(this::toPersonBalanceDTO)
                .toList();
    }

    public SettlementViewDTO getSettlementTransactions(Long eventId) {
        List<BalanceCalculationDTO> balances = calculateEqualSplitBalances(eventId);
        List<SettlementTransactionDTO> transactions = calculateSettlementTransactions(balances);

        SettlementViewDTO response = new SettlementViewDTO();
        response.setEventId(eventId);
        response.setTransactions(transactions);

        return response;
    }

    private List<BalanceCalculationDTO> calculateEqualSplitBalances(Long eventId) {
        eventService.getEventEntityById(eventId);

        List<Participant> participants = participantRepository.findAllByEventIdAndActiveTrue(eventId);
        if (participants.isEmpty()) {
            throw new BusinessException("Cannot calculate split without active participants.");
        }

        List<Expense> expenses = expenseRepository.findAllByEventId(eventId);

        Map<Long, MutableBalance> balances = new LinkedHashMap<>();

        for (Participant participant : participants) {
            balances.put(
                    participant.getId(),
                    new MutableBalance(participant.getId(), participant.getDisplayName())
            );
        }

        for (Expense expense : expenses) {
            validateExpenseForSplit(expense, balances);

            Long payerId = expense.getPaidByParticipant().getId();
            balances.get(payerId).addPaid(expense.getAmount());

            List<BigDecimal> shares = MoneyUtils.splitEqually(expense.getAmount(), participants.size());

            for (int i = 0; i < participants.size(); i++) {
                Participant participant = participants.get(i);
                BigDecimal share = shares.get(i);

                balances.get(participant.getId()).addOwed(share);
            }
        }

        return balances.values().stream()
                .map(MutableBalance::toCalculationDTO)
                .toList();
    }

    private void validateExpenseForSplit(Expense expense, Map<Long, MutableBalance> balances) {
        if (expense.getPaidByParticipant() == null) {
            throw new BusinessException("Expense has no payer: " + expense.getTitle());
        }

        Long payerId = expense.getPaidByParticipant().getId();

        if (!balances.containsKey(payerId)) {
            throw new BusinessException(
                    "Expense payer is not an active participant: "
                            + expense.getPaidByParticipant().getDisplayName()
            );
        }

        if (expense.getAmount() == null || expense.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Expense amount must be greater than zero: " + expense.getTitle());
        }
    }

    private List<SettlementTransactionDTO> calculateSettlementTransactions(List<BalanceCalculationDTO> balances) {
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

    private PersonBalanceDTO toPersonBalanceDTO(BalanceCalculationDTO balance) {
        PersonBalanceDTO dto = new PersonBalanceDTO();
        dto.setParticipantId(balance.participantId());
        dto.setParticipantName(balance.participantName());
        dto.setPaidAmount(balance.paidAmount());
        dto.setOwedAmount(balance.owedAmount());
        dto.setNetBalance(balance.netBalance());

        return dto;
    }

    private static final class MutableBalance {

        private final Long participantId;
        private final String participantName;
        private BigDecimal paidAmount = MoneyUtils.zero();
        private BigDecimal owedAmount = MoneyUtils.zero();

        private MutableBalance(Long participantId, String participantName) {
            this.participantId = participantId;
            this.participantName = participantName;
        }

        private void addPaid(BigDecimal amount) {
            paidAmount = MoneyUtils.normalize(paidAmount.add(MoneyUtils.normalize(amount)));
        }

        private void addOwed(BigDecimal amount) {
            owedAmount = MoneyUtils.normalize(owedAmount.add(MoneyUtils.normalize(amount)));
        }

        private BalanceCalculationDTO toCalculationDTO() {
            BigDecimal normalizedPaid = MoneyUtils.normalize(paidAmount);
            BigDecimal normalizedOwed = MoneyUtils.normalize(owedAmount);
            BigDecimal netBalance = MoneyUtils.normalize(normalizedPaid.subtract(normalizedOwed));

            return new BalanceCalculationDTO(
                    participantId,
                    participantName,
                    normalizedPaid,
                    normalizedOwed,
                    netBalance
            );
        }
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