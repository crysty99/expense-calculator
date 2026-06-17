package com.personal.expensecalculator.dto.ai;

import com.personal.generated.model.ExpenseCategory;

import java.math.BigDecimal;
import java.util.List;

public record AiCreateExpensePayload(
        String title,
        BigDecimal amount,
        ExpenseCategory category,
        List<ItemPayload> items
) {

    public record ItemPayload(
            String name,
            BigDecimal quantity,
            BigDecimal unitPrice,
            ExpenseCategory category
    ) {
    }
}