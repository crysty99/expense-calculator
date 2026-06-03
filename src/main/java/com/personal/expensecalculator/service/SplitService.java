package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.BalanceCalculationDTO;
import com.personal.expensecalculator.dto.CostAllocationDTO;
import com.personal.expensecalculator.dto.CostAllocationSourceType;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.*;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SettlementAdjustmentRepository;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.service.split.SplitAllocationStrategyResolver;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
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
    private final SettlementService settlementService;
    private final SettlementAdjustmentRepository settlementAdjustmentRepository;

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

    public SettlementViewDTO getSettlementTransactions(Long eventId) {
        List<BalanceCalculationDTO> balances = calculateBalances(eventId);
        List<SettlementTransactionDTO> transactions = settlementService.calculateSettlementTransactions(balances);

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

        List<Expense> expenses = expenseRepository.findAllByEventIdWithItems(eventId);
        // Loads payments into the same persistence context
        expenseRepository.findAllByEventIdWithPayments(eventId);
        
        List<SplitRule> activeRules = splitRuleRepository.findAllActiveByEventIdWithParticipants(eventId);

        Map<Long, MutableBalance> balances = initializeBalances(activeParticipants);
        Map<Long, Participant> activeParticipantsById = activeParticipants.stream()
                .collect(Collectors.toMap(Participant::getId, Function.identity()));

        Map<Long, SplitRule> expenseRulesByExpenseId = loadExpenseSplitRulesByExpenseId(activeRules);
        Map<Long, SplitRule> itemRulesByItemId = loadItemSplitRulesByItemId(activeRules);
        Map<ExpenseCategory, SplitRule> categoryRulesByCategory = loadCategorySplitRulesByCategory(activeRules);

        List<CostAllocationDTO> costAllocations = new ArrayList<>();

        for (Expense expense : expenses) {
            validateExpenseForSplit(expense);
            validateExpensePayments(expense, balances);
            addPaidAmounts(expense, balances);

            if (hasItems(expense)) {
                costAllocations.addAll(resolveExpenseItemAllocations(
                        expense,
                        activeParticipants,
                        activeParticipantsById,
                        expenseRulesByExpenseId,
                        itemRulesByItemId,
                        categoryRulesByCategory
                ));
            } else {
                costAllocations.addAll(resolveExpenseAllocation(
                        expense,
                        activeParticipants,
                        activeParticipantsById,
                        expenseRulesByExpenseId,
                        categoryRulesByCategory
                ));
            }
        }

        applyCostAllocations(costAllocations, balances);

        applySettlementAdjustments(eventId, balances);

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
                .filter(this::isSupportedSplitMethod)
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

    private Map<ExpenseCategory, SplitRule> loadCategorySplitRulesByCategory(List<SplitRule> activeRules) {
        return activeRules.stream()
                .filter(rule -> rule.getRuleType() == SplitRuleType.CATEGORY_SPLIT)
                .filter(rule -> rule.getTargetType() == SplitTargetType.CATEGORY)
                .filter(this::isSupportedSplitMethod)
                .filter(rule -> rule.getTargetCategory() != null)
                .collect(Collectors.toMap(
                        SplitRule::getTargetCategory,
                        Function.identity(),
                        (first, second) -> {
                            throw new BusinessException(
                                    "Multiple active split rules found for category: "
                                            + first.getTargetCategory()
                            );
                        },
                        LinkedHashMap::new
                ));
    }

    private Map<Long, SplitRule> loadItemSplitRulesByItemId(List<SplitRule> activeRules) {
        return activeRules.stream()
                .filter(rule -> rule.getRuleType() == SplitRuleType.ITEM_SPLIT)
                .filter(rule -> rule.getTargetType() == SplitTargetType.ITEM)
                .filter(this::isSupportedSplitMethod)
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

    private boolean isSupportedSplitMethod(SplitRule rule) {
        return rule.getSplitMethod() == SplitMethod.EQUAL
                || rule.getSplitMethod() == SplitMethod.PERCENTAGE
                || rule.getSplitMethod() == SplitMethod.SHARES;
    }

    private List<CostAllocationDTO> resolveExpenseItemAllocations(
            Expense expense,
            List<Participant> defaultActiveParticipants,
            Map<Long, Participant> activeParticipantsById,
            Map<Long, SplitRule> expenseRulesByExpenseId,
            Map<Long, SplitRule> itemRulesByItemId,
            Map<ExpenseCategory, SplitRule> categoryRulesByCategory
    ) {
        List<CostAllocationDTO> allocations = new ArrayList<>();

        for (ExpenseItem item : expense.getItems()) {
            validateExpenseItemForSplit(item, expense);

            SplitResolution resolution = resolveItemSplit(
                    expense,
                    item,
                    defaultActiveParticipants,
                    activeParticipantsById,
                    expenseRulesByExpenseId,
                    itemRulesByItemId,
                    categoryRulesByCategory
            );

            allocations.addAll(allocateAmount(
                    item.getId(),
                    item.getName(),
                    CostAllocationSourceType.ITEM,
                    item.getAmount(),
                    resolution.participants(),
                    resolution.rule()
            ));
        }

        return allocations;
    }

    private List<CostAllocationDTO> resolveExpenseAllocation(
            Expense expense,
            List<Participant> defaultActiveParticipants,
            Map<Long, Participant> activeParticipantsById,
            Map<Long, SplitRule> expenseRulesByExpenseId,
            Map<ExpenseCategory, SplitRule> categoryRulesByCategory
    ) {
        SplitResolution resolution = resolveExpenseSplit(
                expense,
                defaultActiveParticipants,
                activeParticipantsById,
                expenseRulesByExpenseId,
                categoryRulesByCategory
        );

        return allocateAmount(
                expense.getId(),
                expense.getTitle(),
                CostAllocationSourceType.EXPENSE,
                expense.getAmount(),
                resolution.participants(),
                resolution.rule()
        );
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
            Map<Long, SplitRule> itemRulesByItemId,
            Map<ExpenseCategory, SplitRule> categoryRulesByCategory
    ) {
        SplitRule itemRule = itemRulesByItemId.get(item.getId());

        if (itemRule != null) {
            return new SplitResolution(
                    resolveParticipantsFromRule(itemRule, activeParticipantsById, "expense item: " + item.getName()),
                    itemRule
            );
        }

        SplitRule categoryRule = categoryRulesByCategory.get(item.getCategory());

        if (categoryRule != null) {
            return new SplitResolution(
                    resolveParticipantsFromRule(categoryRule, activeParticipantsById, "category: " + item.getCategory()),
                    categoryRule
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
            Map<Long, SplitRule> expenseRulesByExpenseId,
            Map<ExpenseCategory, SplitRule> categoryRulesByCategory
    ) {
        SplitRule categoryRule = categoryRulesByCategory.get(expense.getCategory());

        if (categoryRule != null) {
            return new SplitResolution(
                    resolveParticipantsFromRule(categoryRule, activeParticipantsById, "category: " + expense.getCategory()),
                    categoryRule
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

    private List<CostAllocationDTO> allocateAmount(
            Long sourceId,
            String sourceName,
            CostAllocationSourceType sourceType,
            BigDecimal amount,
            List<Participant> splitParticipants,
            SplitRule rule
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

        List<CostAllocationDTO> allocations = new ArrayList<>();

        for (int i = 0; i < splitParticipants.size(); i++) {
            Participant participant = splitParticipants.get(i);
            BigDecimal share = shares.get(i);

            allocations.add(new CostAllocationDTO(
                    participant.getId(),
                    participant.getDisplayName(),
                    sourceId,
                    sourceName,
                    sourceType,
                    share
            ));
        }

        return allocations;
    }

    private void applySettlementAdjustments(Long eventId, Map<Long, MutableBalance> balances) {
        List<SettlementAdjustment> adjustments =
                settlementAdjustmentRepository.findAllActiveByEventIdWithParticipants(eventId);

        for (SettlementAdjustment adjustment : adjustments) {
            MutableBalance fromBalance = balances.get(adjustment.getFromParticipant().getId());
            MutableBalance toBalance = balances.get(adjustment.getToParticipant().getId());

            if (fromBalance == null) {
                throw new BusinessException(
                        "Settlement adjustment from participant is not active: "
                                + adjustment.getFromParticipant().getDisplayName()
                );
            }

            if (toBalance == null) {
                throw new BusinessException(
                        "Settlement adjustment to participant is not active: "
                                + adjustment.getToParticipant().getDisplayName()
                );
            }

            fromBalance.applyOutgoingSettlementAdjustment(adjustment.getAmount());
            toBalance.applyIncomingSettlementAdjustment(adjustment.getAmount());
        }
    }

    private void applyCostAllocations(
            List<CostAllocationDTO> costAllocations,
            Map<Long, MutableBalance> balances
    ) {
        for (CostAllocationDTO allocation : costAllocations) {
            MutableBalance participantBalance = balances.get(allocation.participantId());

            if (participantBalance == null) {
                throw new BusinessException("Cost allocation participant is not active: " + allocation.participantName());
            }

            participantBalance.addOwed(allocation.amount());
        }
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
        private BigDecimal recordedSettlementAdjustment = MoneyUtils.zero();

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

        private void applyOutgoingSettlementAdjustment(BigDecimal amount) {
            recordedSettlementAdjustment = MoneyUtils.normalize(
                    recordedSettlementAdjustment.add(MoneyUtils.normalize(amount))
            );
        }

        private void applyIncomingSettlementAdjustment(BigDecimal amount) {
            recordedSettlementAdjustment = MoneyUtils.normalize(
                    recordedSettlementAdjustment.subtract(MoneyUtils.normalize(amount))
            );
        }

        private BalanceCalculationDTO toCalculationDTO() {
            BigDecimal normalizedPaid = MoneyUtils.normalize(paidAmount);
            BigDecimal normalizedOwed = MoneyUtils.normalize(owedAmount);
            BigDecimal normalizedAdjustment = MoneyUtils.normalize(recordedSettlementAdjustment);

            BigDecimal netBalance = MoneyUtils.normalize(
                    normalizedPaid.subtract(normalizedOwed).add(normalizedAdjustment)
            );

            return new BalanceCalculationDTO(
                    participantId,
                    participantName,
                    normalizedPaid,
                    normalizedOwed,
                    netBalance
            );
        }
    }
}