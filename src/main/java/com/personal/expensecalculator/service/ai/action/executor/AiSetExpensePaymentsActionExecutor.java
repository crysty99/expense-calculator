package com.personal.expensecalculator.service.ai.action.executor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.dto.ai.AiSetExpensePaymentsPayload;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.service.ExpensePaymentService;
import com.personal.expensecalculator.service.ExpenseService;
import com.personal.expensecalculator.service.ai.action.AiActionExecutor;
import com.personal.generated.model.AiActionType;
import com.personal.generated.model.ExpensePaymentEntryDTO;
import com.personal.generated.model.ExpensePaymentViewDTO;
import com.personal.generated.model.SetExpensePaymentsDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AiSetExpensePaymentsActionExecutor implements AiActionExecutor {

    private static final String AI_PAYMENT_NOTE = "Set by AI assistant";

    private final ObjectMapper objectMapper;
    private final ExpenseService expenseService;
    private final ExpensePaymentService expensePaymentService;
    private final ExpenseRepository expenseRepository;
    private final ParticipantRepository participantRepository;

    @Override
    public AiActionType getSupportedType() {
        return AiActionType.SET_EXPENSE_PAYMENTS;
    }

    @Override
    public AiActionExecutionResult execute(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    ) {
        AiSetExpensePaymentsPayload payload = readPayload(plannedAction.payloadJson());

        Expense expense = resolveExpense(context.event().id(), payload);

        SetExpensePaymentsDTO request = new SetExpensePaymentsDTO();
        request.setExpenseId(expense.getId());
        request.setPayments(toPaymentEntries(context.event().id(), expense, payload));

        List<ExpensePaymentViewDTO> savedPayments = expensePaymentService.setExpensePayments(request);

        return AiActionExecutionResult.executed(
                buildAssistantMessage(expense, savedPayments),
                toJson(savedPayments),
                "EXPENSE",
                expense.getId()
        );
    }

    private AiSetExpensePaymentsPayload readPayload(String payloadJson) {
        try {
            return objectMapper.readValue(payloadJson, AiSetExpensePaymentsPayload.class);
        } catch (Exception exception) {
            throw new BusinessException("Invalid SET_EXPENSE_PAYMENTS payload.");
        }
    }

    private Expense resolveExpense(Long eventId, AiSetExpensePaymentsPayload payload) {
        if (payload.expenseId() != null) {
            return expenseService.getExpenseEntityById(payload.expenseId());
        }

        List<Expense> matches = expenseRepository.findAllByEventIdAndTitleIgnoreCase(
                eventId,
                payload.expenseName()
        );

        if (matches.size() != 1) {
            throw new BusinessException("Could not resolve expense by name: " + payload.expenseName());
        }

        return matches.getFirst();
    }

    private List<ExpensePaymentEntryDTO> toPaymentEntries(
            Long eventId,
            Expense expense,
            AiSetExpensePaymentsPayload payload
    ) {
        return payload.payments().stream()
                .map(payment -> toPaymentEntry(eventId, expense, payment, payload.payments().size()))
                .toList();
    }

    private ExpensePaymentEntryDTO toPaymentEntry(
            Long eventId,
            Expense expense,
            AiSetExpensePaymentsPayload.PaymentPayload payment,
            int paymentsCount
    ) {
        ExpensePaymentEntryDTO dto = new ExpensePaymentEntryDTO();

        dto.setPaidByParticipantId(resolveParticipantId(eventId, payment));

        BigDecimal amount = payment.amount();

        if (amount == null && paymentsCount == 1) {
            amount = expense.getAmount();
        }

        dto.setAmount(amount);
        dto.setNote(AI_PAYMENT_NOTE);

        return dto;
    }

    private Long resolveParticipantId(
            Long eventId,
            AiSetExpensePaymentsPayload.PaymentPayload payment
    ) {
        if (payment.participantId() != null) {
            return payment.participantId();
        }

        Participant participant = participantRepository.findByEventIdAndDisplayNameIgnoreCaseAndActiveTrue(
                        eventId,
                        payment.participantName()
                )
                .orElseThrow(() -> new BusinessException(
                        "Could not resolve active participant by name: " + payment.participantName()
                ));

        return participant.getId();
    }

    private String buildAssistantMessage(
            Expense expense,
            List<ExpensePaymentViewDTO> payments
    ) {
        if (payments.size() == 1) {
            ExpensePaymentViewDTO payment = payments.getFirst();

            return "Am setat expense-ul "
                    + expense.getTitle()
                    + " ca fiind plătit de "
                    + payment.getPaidByParticipantName()
                    + " cu "
                    + payment.getAmount()
                    + ".";
        }

        String details = payments.stream()
                .map(payment -> payment.getPaidByParticipantName() + " " + payment.getAmount())
                .reduce((first, second) -> first + ", " + second)
                .orElse("");

        return "Am setat payments pentru "
                + expense.getTitle()
                + ": "
                + details
                + ".";
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }
}