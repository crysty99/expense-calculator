package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.BalanceCalculationDTO;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.ExpensePayment;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.service.split.SplitAllocationStrategyResolver;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.PersonBalanceDTO;
import com.personal.generated.model.SettlementTransactionDTO;
import com.personal.generated.model.SettlementViewDTO;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitPreviewDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SplitService {

    private final ParticipantRepository participantRepository;
    private final ExpenseRepository expenseRepository;
    private final SplitRuleRepository splitRuleRepository;
    private final EventService eventService;
    private final SplitAllocationStrategyResolver splitAllocationStrategyResolver;

    public SplitPreviewDTO previewSplit(Long eventId, Long draftPlanId) {
        List<BalanceCalculationDTO> balances = calculateBalances(eventId);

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
        return calculateBalances(eventId).stream()
                .map(this::toPersonBalanceDTO)
                .toList();
    }

    public SettlementViewDTO getSettlementTransactions(Long eventId) {
        List<BalanceCalculationDTO> balances = calculateBalances(eventId);
        List<SettlementTransactionDTO> transactions = calculateSettlementTransactions(balances);

        SettlementViewDTO response = new SettlementViewDTO();
        response.setEventId(eventId);
        response.setTransactions(transactions);

        return response;
    }

    private List<BalanceCalculationDTO> calculateBalances(Long eventId) {
        eventService.getEventEntityById(eventId);

        List<Participant> activeParticipants = participantRepository.findAllByEventIdAndActiveTrue(eventId);
        if (activeParticipants.isEmpty()) {
            throw new BusinessException("Cannot calculate split without active participants.");
        }

        List<Expense> expenses = expenseRepository.findAllByEventIdWithItemsAndPayments(eventId);
        List<SplitRule> activeRules = splitRuleRepository.findAllActiveByEventIdWithParticipants(eventId);

        Map<Long, MutableBalance> balances = initializeBalances(activeParticipants);
        Map<Long, Participant> activeParticipantsById = activeParticipants.stream()
                .collect(Collectors.toMap(Participant::getId, Function.identity()));

        Map<Long, SplitRule> expenseRulesByExpenseId = loadExpenseSplitRulesByExpenseId(activeRules);
        Map<Long, SplitRule> itemRulesByItemId = loadItemSplitRulesByItemId(activeRules);

        for (Expense expense : expenses) {
            validateExpenseForSplit(expense);
            validateExpensePayments(expense, balances);
            addPaidAmounts(expense, balances);

            if (hasItems(expense)) {
                allocateExpenseItems(
                        expense,
                        activeParticipants,
                        activeParticipantsById,
                        balances,
                        expenseRulesByExpenseId,
                        itemRulesByItemId
                );
            } else {
                SplitResolution resolution = resolveExpenseSplit(
                        expense,
                        activeParticipants,
                        activeParticipantsById,
                        expenseRulesByExpenseId
                );

                allocateAmount(
                        expense.getTitle(),
                        expense.getAmount(),
                        resolution.participants(),
                        resolution.rule(),
                        balances
                );
            }
        }

        return balances.values().stream()
                .map(MutableBalance::toCalculationDTO)
                .toList();
    }

    private Map<Long, MutableBalance> initializeBalances(List<Participant> participants) {
        Map<Long, MutableBalance> balances = new LinkedHashMap<>();

        for (Participant participant : participants) {
            balances.put(
                    participant.getId(),
                    new MutableBalance(participant.getId(), participant.getDisplayName())
            );
        }

        return balances;
    }

    private boolean hasItems(Expense expense) {
        return expense.getItems() != null && !expense.getItems().isEmpty();
    }

    private void validateExpenseForSplit(Expense expense) {
        if (expense.getAmount() == null || expense.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Expense amount must be greater than zero: " + expense.getTitle());
        }
    }

    private void validateExpensePayments(Expense expense, Map<Long, MutableBalance> balances) {
        if (expense.getPayments() == null || expense.getPayments().isEmpty()) {
            throw new BusinessException("Expense has no payments: " + expense.getTitle());
        }

        BigDecimal paymentsTotal = expense.getPayments().stream()
                .map(ExpensePayment::getAmount)
                .reduce(MoneyUtils.zero(), BigDecimal::add);

        if (MoneyUtils.normalize(paymentsTotal).compareTo(MoneyUtils.normalize(expense.getAmount())) != 0) {
            throw new BusinessException(
                    "Expense payments total does not match expense amount for "
                            + expense.getTitle()
                            + ". Expected: "
                            + MoneyUtils.normalize(expense.getAmount())
                            + ", actual: "
                            + MoneyUtils.normalize(paymentsTotal)
            );
        }

        for (ExpensePayment payment : expense.getPayments()) {
            if (payment.getPaidByParticipant() == null) {
                throw new BusinessException("Expense payment has no participant for: " + expense.getTitle());
            }

            if (!balances.containsKey(payment.getPaidByParticipant().getId())) {
                throw new BusinessException(
                        "Expense payment participant is not active: "
                                + payment.getPaidByParticipant().getDisplayName()
                );
            }

            if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Expense payment amount must be greater than zero for: " + expense.getTitle());
            }
        }
    }

    private void addPaidAmounts(Expense expense, Map<Long, MutableBalance> balances) {
        for (ExpensePayment payment : expense.getPayments()) {
            Long payerId = payment.getPaidByParticipant().getId();

            MutableBalance payerBalance = balances.get(payerId);
            if (payerBalance == null) {
                throw new BusinessException(
                        "Expense payment participant is not active: "
                                + payment.getPaidByParticipant().getDisplayName()
                );
            }

            payerBalance.addPaid(payment.getAmount());
        }
    }

    private Map<Long, SplitRule> loadExpenseSplitRulesByExpenseId(List<SplitRule> activeRules) {
        return activeRules.stream()
                .filter(rule -> rule.getRuleType() == SplitRuleType.EXPENSE_SPLIT)
                .filter(rule -> rule.getTargetType() == SplitTargetType.EXPENSE)
                .filter(rule -> rule.getSplitMethod() == SplitMethod.EQUAL)
                .filter(rule -> rule.getTargetExpense() != null)
                .collect(Collectors.toMap(
                        rule -> rule.getTargetExpense().getId(),
                        Function.identity(),
                        (first, second) -> {
                            throw new BusinessException(
                                    "Multiple active split rules found for expense id: "
                                            + first.getTargetExpense().getId()
                            );
                        },
                        LinkedHashMap::new
                ));
    }

    private Map<Long, SplitRule> loadItemSplitRulesByItemId(List<SplitRule> activeRules) {
        return activeRules.stream()
                .filter(rule -> rule.getRuleType() == SplitRuleType.ITEM_SPLIT)
                .filter(rule -> rule.getTargetType() == SplitTargetType.ITEM)
                .filter(rule -> rule.getSplitMethod() == SplitMethod.EQUAL)
                .filter(rule -> rule.getTargetExpenseItem() != null)
                .collect(Collectors.toMap(
                        rule -> rule.getTargetExpenseItem().getId(),
                        Function.identity(),
                        (first, second) -> {
                            throw new BusinessException(
                                    "Multiple active split rules found for expense item id: "
                                            + first.getTargetExpenseItem().getId()
                            );
                        },
                        LinkedHashMap::new
                ));
    }

    private void allocateExpenseItems(
            Expense expense,
            List<Participant> defaultActiveParticipants,
            Map<Long, Participant> activeParticipantsById,
            Map<Long, MutableBalance> balances,
            Map<Long, SplitRule> expenseRulesByExpenseId,
            Map<Long, SplitRule> itemRulesByItemId
    ) {
        for (ExpenseItem item : expense.getItems()) {
            validateExpenseItemForSplit(item, expense);

            SplitResolution resolution = resolveItemSplit(
                    expense,
                    item,
                    defaultActiveParticipants,
                    activeParticipantsById,
                    expenseRulesByExpenseId,
                    itemRulesByItemId
            );

            allocateAmount(
                    item.getName(),
                    item.getAmount(),
                    resolution.participants(),
                    resolution.rule(),
                    balances
            );
        }
    }

    private void validateExpenseItemForSplit(ExpenseItem item, Expense expense) {
        if (item.getAmount() == null || item.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    "Expense item amount must be greater than zero: "
                            + item.getName()
                            + " from expense: "
                            + expense.getTitle()
            );
        }
    }

    private SplitResolution resolveItemSplit(
            Expense expense,
            ExpenseItem item,
            List<Participant> defaultActiveParticipants,
            Map<Long, Participant> activeParticipantsById,
            Map<Long, SplitRule> expenseRulesByExpenseId,
            Map<Long, SplitRule> itemRulesByItemId
    ) {
        SplitRule itemRule = itemRulesByItemId.get(item.getId());

        if (itemRule != null) {
            return new SplitResolution(
                    resolveParticipantsFromRule(itemRule, activeParticipantsById, "expense item: " + item.getName()),
                    itemRule
            );
        }

        SplitRule expenseRule = expenseRulesByExpenseId.get(expense.getId());

        if (expenseRule != null) {
            return new SplitResolution(
                    resolveParticipantsFromRule(expenseRule, activeParticipantsById, "expense: " + expense.getTitle()),
                    expenseRule
            );
        }

        return new SplitResolution(defaultActiveParticipants, null);
    }

    private SplitResolution resolveExpenseSplit(
            Expense expense,
            List<Participant> defaultActiveParticipants,
            Map<Long, Participant> activeParticipantsById,
            Map<Long, SplitRule> expenseRulesByExpenseId
    ) {
        SplitRule rule = expenseRulesByExpenseId.get(expense.getId());

        if (rule == null) {
            return new SplitResolution(defaultActiveParticipants, null);
        }

        return new SplitResolution(
                resolveParticipantsFromRule(rule, activeParticipantsById, "expense: " + expense.getTitle()),
                rule
        );
    }

    private List<Participant> resolveParticipantsFromRule(
            SplitRule rule,
            Map<Long, Participant> activeParticipantsById,
            String sourceName
    ) {
        if (rule.getParticipants() == null || rule.getParticipants().isEmpty()) {
            throw new BusinessException("Split rule has no participants for " + sourceName);
        }

        List<Participant> participantsFromRule = rule.getParticipants().stream()
                .map(SplitRuleParticipant::getParticipant)
                .map(participant -> {
                    Participant activeParticipant = activeParticipantsById.get(participant.getId());

                    if (activeParticipant == null) {
                        throw new BusinessException(
                                "Split rule contains inactive or invalid participant: "
                                        + participant.getDisplayName()
                        );
                    }

                    return activeParticipant;
                })
                .toList();

        if (participantsFromRule.isEmpty()) {
            throw new BusinessException("Split rule resolved to no active participants for " + sourceName);
        }

        return participantsFromRule;
    }

    private void allocateAmount(
            String sourceName,
            BigDecimal amount,
            List<Participant> splitParticipants,
            SplitRule rule,
            Map<Long, MutableBalance> balances
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Amount must be greater than zero for: " + sourceName);
        }

        if (splitParticipants == null || splitParticipants.isEmpty()) {
            throw new BusinessException("No split participants found for: " + sourceName);
        }

        List<BigDecimal> shares = splitAllocationStrategyResolver.allocate(
                amount,
                splitParticipants,
                rule
        );

        for (int i = 0; i < splitParticipants.size(); i++) {
            Participant participant = splitParticipants.get(i);
            BigDecimal share = shares.get(i);

            MutableBalance participantBalance = balances.get(participant.getId());

            if (participantBalance == null) {
                throw new BusinessException("Split participant is not active: " + participant.getDisplayName());
            }

            participantBalance.addOwed(share);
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

    private record SplitResolution(
            List<Participant> participants,
            SplitRule rule
    ) {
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