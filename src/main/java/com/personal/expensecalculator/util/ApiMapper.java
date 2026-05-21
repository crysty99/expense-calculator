package com.personal.expensecalculator.util;

import com.personal.generated.model.*;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.Participant;

import java.math.BigDecimal;
import java.util.List;

public final class ApiMapper {

    private ApiMapper() {
    }

    public static EventViewDTO toEventViewDTO(Event event) {
        return new EventViewDTO()
                .id(event.getId())
                .name(event.getName())
                .description(event.getDescription())
                .currency(event.getCurrency())
                .status(event.getStatus())
                .totalExpensesAmount(event.getTotalExpensesAmount())
                .participantsCount(event.getParticipants() == null ? 0 : event.getParticipants().size())
                .expensesCount(event.getExpenses() == null ? 0 : event.getExpenses().size());
    }

    public static ParticipantViewDTO toParticipantViewDTO(Participant participant) {
        return new ParticipantViewDTO()
                .id(participant.getId())
                .eventId(participant.getEvent().getId())
                .displayName(participant.getDisplayName())
                .active(participant.isActive());
    }

    public static ExpenseViewDTO toExpenseViewDTO(Expense expense) {
        List<ExpenseItemDTO> items = expense.getItems() == null
                ? List.of()
                : expense.getItems().stream()
                .map(ApiMapper::toExpenseItemDTO)
                .toList();

        return new ExpenseViewDTO()
                .id(expense.getId())
                .eventId(expense.getEvent().getId())
                .paidByParticipantId(expense.getPaidByParticipant().getId())
                .paidByParticipantName(expense.getPaidByParticipant().getDisplayName())
                .title(expense.getTitle())
                .amount(expense.getAmount())
                .category(expense.getCategory())
                .items(items);
    }

    public static ExpenseItemDTO toExpenseItemDTO(ExpenseItem item) {
        return new ExpenseItemDTO()
                .id(item.getId())
                .name(item.getName())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .amount(item.getAmount())
                .category(item.getCategory());
    }

    public static BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}