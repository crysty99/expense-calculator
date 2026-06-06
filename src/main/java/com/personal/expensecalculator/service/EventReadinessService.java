package com.personal.expensecalculator.service;

import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.ExpensePayment;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.EventReadinessDTO;
import com.personal.generated.model.EventReadinessIssueDTO;
import com.personal.generated.model.ReadinessEntityType;
import com.personal.generated.model.ReadinessIssueSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventReadinessService {

    private final EventService eventService;
    private final ParticipantRepository participantRepository;
    private final ExpenseRepository expenseRepository;
    private final SplitRuleRepository splitRuleRepository;

    public EventReadinessDTO validateEventReadiness(Long eventId) {
        Event event = eventService.getEventEntityById(eventId);

        EventReadinessDTO response = new EventReadinessDTO();
        response.setEventId(event.getId());

        List<EventReadinessIssueDTO> issues = new java.util.ArrayList<>();

        List<Participant> activeParticipants = participantRepository.findAllByEventIdAndActiveTrue(eventId);
        Set<Long> activeParticipantIds = activeParticipants.stream()
                .map(Participant::getId)
                .collect(Collectors.toSet());

        validateParticipants(activeParticipants, issues);

        List<Expense> expenses = expenseRepository.findAllByEventIdWithItems(eventId);
        expenseRepository.findAllByEventIdWithPayments(eventId);

        validateExpenses(expenses, activeParticipantIds, issues);

        List<SplitRule> splitRules = splitRuleRepository.findAllActiveByEventIdWithParticipants(eventId);
        validateSplitRules(splitRules, activeParticipantIds, issues);

        response.setIssues(issues);
        response.setReady(isReady(issues));

        return response;
    }

    private void validateParticipants(List<Participant> activeParticipants, List<EventReadinessIssueDTO> issues) {
        if (activeParticipants.isEmpty()) {
            issues.add(issue(
                    ReadinessIssueSeverity.ERROR,
                    "EVENT_HAS_NO_ACTIVE_PARTICIPANTS",
                    "Event has no active participants.",
                    ReadinessEntityType.EVENT,
                    null
            ));
        }
    }

    private void validateExpenses(List<Expense> expenses, Set<Long> activeParticipantIds, List<EventReadinessIssueDTO> issues) {
        if (expenses.isEmpty()) {
            issues.add(issue(
                    ReadinessIssueSeverity.WARNING,
                    "EVENT_HAS_NO_EXPENSES",
                    "Event has no expenses.",
                    ReadinessEntityType.EVENT,
                    null
            ));
            return;
        }

        for (Expense expense : expenses) {
            validateExpenseAmount(expense, issues);
            validateExpenseItems(expense, issues);
            validateExpensePayments(expense, activeParticipantIds, issues);
        }
    }

    private void validateExpenseAmount(Expense expense, List<EventReadinessIssueDTO> issues) {
        if (expense.getAmount() == null || expense.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            issues.add(issue(
                    ReadinessIssueSeverity.ERROR,
                    "EXPENSE_AMOUNT_INVALID",
                    "Expense amount must be greater than zero: " + expense.getTitle(),
                    ReadinessEntityType.EXPENSE,
                    expense.getId()
            ));
        }
    }

    private void validateExpenseItems(Expense expense, List<EventReadinessIssueDTO> issues) {
        if (expense.getItems() == null || expense.getItems().isEmpty()) {
            return;
        }

        BigDecimal itemsTotal = MoneyUtils.zero();

        for (ExpenseItem item : expense.getItems()) {
            if (item.getAmount() == null || item.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add(issue(
                        ReadinessIssueSeverity.ERROR,
                        "EXPENSE_ITEM_AMOUNT_INVALID",
                        "Expense item amount must be greater than zero: " + item.getName(),
                        ReadinessEntityType.EXPENSE_ITEM,
                        item.getId()
                ));
            } else {
                itemsTotal = itemsTotal.add(item.getAmount());
            }
        }

        if (expense.getAmount() != null
                && MoneyUtils.normalize(itemsTotal).compareTo(MoneyUtils.normalize(expense.getAmount())) != 0) {
            issues.add(issue(
                    ReadinessIssueSeverity.ERROR,
                    "EXPENSE_ITEMS_TOTAL_MISMATCH",
                    "Expense items total does not match expense amount for "
                            + expense.getTitle()
                            + ". Expected: "
                            + MoneyUtils.normalize(expense.getAmount())
                            + ", actual: "
                            + MoneyUtils.normalize(itemsTotal),
                    ReadinessEntityType.EXPENSE,
                    expense.getId()
            ));
        }
    }

    private void validateExpensePayments(Expense expense, Set<Long> activeParticipantIds, List<EventReadinessIssueDTO> issues) {
        if (expense.getPayments() == null || expense.getPayments().isEmpty()) {
            issues.add(issue(
                    ReadinessIssueSeverity.ERROR,
                    "EXPENSE_HAS_NO_PAYMENTS",
                    "Expense has no payments: " + expense.getTitle(),
                    ReadinessEntityType.EXPENSE,
                    expense.getId()
            ));
            return;
        }

        BigDecimal paymentsTotal = MoneyUtils.zero();

        for (ExpensePayment payment : expense.getPayments()) {
            if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add(issue(
                        ReadinessIssueSeverity.ERROR,
                        "EXPENSE_PAYMENT_AMOUNT_INVALID",
                        "Expense payment amount must be greater than zero for expense: " + expense.getTitle(),
                        ReadinessEntityType.EXPENSE_PAYMENT,
                        payment.getId()
                ));
            } else {
                paymentsTotal = paymentsTotal.add(payment.getAmount());
            }

            if (payment.getPaidByParticipant() == null) {
                issues.add(issue(
                        ReadinessIssueSeverity.ERROR,
                        "EXPENSE_PAYMENT_HAS_NO_PARTICIPANT",
                        "Expense payment has no participant for expense: " + expense.getTitle(),
                        ReadinessEntityType.EXPENSE_PAYMENT,
                        payment.getId()
                ));
            } else if (!activeParticipantIds.contains(payment.getPaidByParticipant().getId())) {
                issues.add(issue(
                        ReadinessIssueSeverity.ERROR,
                        "EXPENSE_PAYMENT_PARTICIPANT_INACTIVE",
                        "Expense payment participant is inactive: "
                                + payment.getPaidByParticipant().getDisplayName(),
                        ReadinessEntityType.EXPENSE_PAYMENT,
                        payment.getId()
                ));
            }
        }

        if (expense.getAmount() != null
                && MoneyUtils.normalize(paymentsTotal).compareTo(MoneyUtils.normalize(expense.getAmount())) != 0) {
            issues.add(issue(
                    ReadinessIssueSeverity.ERROR,
                    "EXPENSE_PAYMENTS_TOTAL_MISMATCH",
                    "Expense payments total does not match expense amount for "
                            + expense.getTitle()
                            + ". Expected: "
                            + MoneyUtils.normalize(expense.getAmount())
                            + ", actual: "
                            + MoneyUtils.normalize(paymentsTotal),
                    ReadinessEntityType.EXPENSE,
                    expense.getId()
            ));
        }
    }

    private void validateSplitRules(List<SplitRule> splitRules, Set<Long> activeParticipantIds, List<EventReadinessIssueDTO> issues) {
        for (SplitRule splitRule : splitRules) {
            if (splitRule.getParticipants() == null || splitRule.getParticipants().isEmpty()) {
                issues.add(issue(
                        ReadinessIssueSeverity.ERROR,
                        "SPLIT_RULE_HAS_NO_PARTICIPANTS",
                        "Split rule has no participants.",
                        ReadinessEntityType.SPLIT_RULE,
                        splitRule.getId()
                ));
                continue;
            }

            for (SplitRuleParticipant splitRuleParticipant : splitRule.getParticipants()) {
                Participant participant = splitRuleParticipant.getParticipant();

                if (participant == null) {
                    issues.add(issue(
                            ReadinessIssueSeverity.ERROR,
                            "SPLIT_RULE_PARTICIPANT_MISSING",
                            "Split rule contains a missing participant.",
                            ReadinessEntityType.SPLIT_RULE,
                            splitRule.getId()
                    ));
                } else if (!activeParticipantIds.contains(participant.getId())) {
                    issues.add(issue(
                            ReadinessIssueSeverity.ERROR,
                            "SPLIT_RULE_PARTICIPANT_INACTIVE",
                            "Split rule contains inactive participant: " + participant.getDisplayName(),
                            ReadinessEntityType.SPLIT_RULE,
                            splitRule.getId()
                    ));
                }
            }
        }
    }

    private boolean isReady(List<EventReadinessIssueDTO> issues) {
        return issues.stream()
                .noneMatch(issue -> issue.getSeverity() == ReadinessIssueSeverity.ERROR);
    }

    private EventReadinessIssueDTO issue(ReadinessIssueSeverity severity, String code, String message, ReadinessEntityType entityType, Long entityId) {
        EventReadinessIssueDTO issue = new EventReadinessIssueDTO();
        issue.setSeverity(severity);
        issue.setCode(code);
        issue.setMessage(message);
        issue.setEntityType(entityType);
        issue.setEntityId(entityId);

        return issue;
    }
}