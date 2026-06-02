package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpensePayment;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.util.ApiMapper;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.ExpensePaymentEntryDTO;
import com.personal.generated.model.ExpensePaymentViewDTO;
import com.personal.generated.model.SetExpensePaymentsDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ExpensePaymentService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseService expenseService;
    private final ParticipantService participantService;

    public List<ExpensePaymentViewDTO> setExpensePayments(SetExpensePaymentsDTO request) {
        Expense expense = expenseService.getExpenseEntityById(request.getExpenseId());

        validateRequest(request);

        expense.clearPayments();

        BigDecimal paymentsTotal = MoneyUtils.zero();
        Set<Long> participantIds = new LinkedHashSet<>();

        for (ExpensePaymentEntryDTO paymentDTO : request.getPayments()) {
            validatePaymentEntry(paymentDTO);

            if (!participantIds.add(paymentDTO.getPaidByParticipantId())) {
                throw new BusinessException("Duplicate payment participant id: " + paymentDTO.getPaidByParticipantId());
            }

            Participant participant = participantService.getParticipantEntityById(paymentDTO.getPaidByParticipantId());

            validateParticipantBelongsToEvent(participant, expense);
            validateParticipantIsActive(participant);

            BigDecimal amount = MoneyUtils.requirePositive(paymentDTO.getAmount(), "Payment amount");

            expense.addPayment(participant, amount, paymentDTO.getNote());
            paymentsTotal = paymentsTotal.add(amount);
        }

        validatePaymentsTotal(expense, paymentsTotal);

        Expense savedExpense = expenseRepository.save(expense);

        return savedExpense.getPayments().stream()
                .map(ApiMapper::toExpensePaymentViewDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ExpensePaymentViewDTO> listExpensePaymentsByExpense(Long expenseId) {
        Expense expense = expenseService.getExpenseEntityById(expenseId);

        return expense.getPayments().stream()
                .map(ApiMapper::toExpensePaymentViewDTO)
                .toList();
    }

    private void validateRequest(SetExpensePaymentsDTO request) {
        if (request.getExpenseId() == null) {
            throw new BusinessException("Expense id is required.");
        }

        if (request.getPayments() == null || request.getPayments().isEmpty()) {
            throw new BusinessException("At least one payment is required.");
        }
    }

    private void validatePaymentEntry(ExpensePaymentEntryDTO paymentDTO) {
        if (paymentDTO.getPaidByParticipantId() == null) {
            throw new BusinessException("Paid by participant id is required.");
        }

        if (paymentDTO.getAmount() == null || paymentDTO.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Payment amount must be greater than zero.");
        }
    }

    private void validateParticipantBelongsToEvent(Participant participant, Expense expense) {
        if (!participant.getEvent().getId().equals(expense.getEvent().getId())) {
            throw new BusinessException("Payment participant does not belong to the expense event: " + participant.getDisplayName());
        }
    }

    private void validateParticipantIsActive(Participant participant) {
        if (!participant.isActive()) {
            throw new BusinessException("Payment participant is inactive: " + participant.getDisplayName());
        }
    }

    private void validatePaymentsTotal(Expense expense, BigDecimal paymentsTotal) {
        BigDecimal expectedAmount = MoneyUtils.normalize(expense.getAmount());
        BigDecimal actualAmount = MoneyUtils.normalize(paymentsTotal);

        if (actualAmount.compareTo(expectedAmount) != 0) {
            throw new BusinessException(
                    "Expense payments total must match expense amount. Expected: "
                            + expectedAmount
                            + ", actual: "
                            + actualAmount
            );
        }
    }
}