package com.personal.expensecalculator.service.ai.action.executor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiCreateExpensePayload;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.service.ExpenseService;
import com.personal.expensecalculator.service.ai.action.AiActionExecutor;
import com.personal.generated.model.AiActionType;
import com.personal.generated.model.ExpenseCreateDTO;
import com.personal.generated.model.ExpenseItemDTO;
import com.personal.generated.model.ExpenseViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AiCreateExpenseActionExecutor implements AiActionExecutor {

    private final ObjectMapper objectMapper;
    private final ExpenseService expenseService;

    @Override
    public AiActionType getSupportedType() {
        return AiActionType.CREATE_EXPENSE;
    }

    @Override
    public AiActionExecutionResult execute(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    ) {
        AiCreateExpensePayload payload = readPayload(plannedAction.payloadJson());

        ExpenseCreateDTO request = new ExpenseCreateDTO();
        request.setEventId(context.event().id());
        request.setTitle(payload.title());
        request.setAmount(payload.amount());
        request.setCategory(payload.category());
        request.setItems(toExpenseItems(payload.items()));

        ExpenseViewDTO savedExpense = expenseService.createExpense(request);

        return AiActionExecutionResult.executed(
                "Am adăugat expense-ul " + savedExpense.getTitle() + ".",
                toJson(savedExpense),
                "EXPENSE",
                savedExpense.getId()
        );
    }

    private AiCreateExpensePayload readPayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new BusinessException("CREATE_EXPENSE payload is required.");
        }

        try {
            return objectMapper.readValue(payloadJson, AiCreateExpensePayload.class);
        } catch (Exception exception) {
            throw new BusinessException("Invalid CREATE_EXPENSE payload.");
        }
    }

    private List<ExpenseItemDTO> toExpenseItems(List<AiCreateExpensePayload.ItemPayload> items) {
        if (items == null) {
            return null;
        }

        return items.stream()
                .map(this::toExpenseItem)
                .toList();
    }

    private ExpenseItemDTO toExpenseItem(AiCreateExpensePayload.ItemPayload itemPayload) {
        ExpenseItemDTO item = new ExpenseItemDTO();
        item.setName(itemPayload.name());
        item.setQuantity(itemPayload.quantity());
        item.setUnitPrice(itemPayload.unitPrice());
        item.setCategory(itemPayload.category());

        return item;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }
}