package com.personal.expensecalculator.util;

import com.personal.expensecalculator.model.*;
import com.personal.generated.model.*;

import java.math.BigDecimal;
import java.util.List;

public final class ApiMapper {

    private ApiMapper() {
    }

    public static EventViewDTO toEventViewDTO(Event event) {
        EventViewDTO dto = new EventViewDTO();

        dto.setId(event.getId());
        dto.setName(event.getName());
        dto.setDescription(event.getDescription());
        dto.setCurrency(event.getCurrency());
        dto.setStatus(event.getStatus());
        dto.setTotalExpensesAmount(event.getTotalExpensesAmount());
        dto.setParticipantsCount(event.getParticipants() == null ? 0 : event.getParticipants().size());
        dto.setExpensesCount(event.getExpenses() == null ? 0 : event.getExpenses().size());

        return dto;
    }

    public static ParticipantViewDTO toParticipantViewDTO(Participant participant) {
        ParticipantViewDTO dto = new ParticipantViewDTO();

        dto.setId(participant.getId());
        dto.setEventId(participant.getEvent().getId());
        dto.setDisplayName(participant.getDisplayName());
        dto.setActive(participant.isActive());

        return dto;
    }

    public static ExpenseViewDTO toExpenseViewDTO(Expense expense) {
        List<ExpenseItemDTO> items = expense.getItems() == null
                ? List.of()
                : expense.getItems().stream()
                .map(ApiMapper::toExpenseItemDTO)
                .toList();

        List<ExpensePaymentViewDTO> payments = expense.getPayments() == null
                ? List.of()
                : expense.getPayments().stream()
                .map(ApiMapper::toExpensePaymentViewDTO)
                .toList();

        ExpenseViewDTO dto = new ExpenseViewDTO();

        dto.setId(expense.getId());
        dto.setEventId(expense.getEvent().getId());
        dto.setTitle(expense.getTitle());
        dto.setAmount(expense.getAmount());
        dto.setCategory(expense.getCategory());
        dto.setItems(items);
        dto.setPayments(payments);

        return dto;
    }

    public static ExpenseItemDTO toExpenseItemDTO(ExpenseItem item) {
        ExpenseItemDTO dto = new ExpenseItemDTO();

        dto.setId(item.getId());
        dto.setName(item.getName());
        dto.setQuantity(item.getQuantity());
        dto.setUnitPrice(item.getUnitPrice());
        dto.setAmount(item.getAmount());
        dto.setCategory(item.getCategory());

        return dto;
    }

    public static ExpensePaymentViewDTO toExpensePaymentViewDTO(ExpensePayment payment) {
        ExpensePaymentViewDTO dto = new ExpensePaymentViewDTO();

        dto.setId(payment.getId());
        dto.setExpenseId(payment.getExpense().getId());
        dto.setPaidByParticipantId(payment.getPaidByParticipant().getId());
        dto.setPaidByParticipantName(payment.getPaidByParticipant().getDisplayName());
        dto.setAmount(payment.getAmount());
        dto.setNote(payment.getNote());

        return dto;
    }

    public static SettlementAdjustmentViewDTO toSettlementAdjustmentViewDTO(SettlementAdjustment adjustment) {
        SettlementAdjustmentViewDTO dto = new SettlementAdjustmentViewDTO();

        dto.setId(adjustment.getId());
        dto.setEventId(adjustment.getEvent().getId());
        dto.setFromParticipantId(adjustment.getFromParticipant().getId());
        dto.setFromParticipantName(adjustment.getFromParticipant().getDisplayName());
        dto.setToParticipantId(adjustment.getToParticipant().getId());
        dto.setToParticipantName(adjustment.getToParticipant().getDisplayName());
        dto.setAmount(adjustment.getAmount());
        dto.setNote(adjustment.getNote());
        dto.setActive(adjustment.isActive());

        return dto;
    }

    public static BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? MoneyUtils.zero() : amount;
    }
}