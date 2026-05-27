package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.repository.ExpenseItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpenseItemService {

    private final ExpenseItemRepository expenseItemRepository;

    public ExpenseItem getExpenseItemEntityById(Long id) {
        return expenseItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense item not found with id: " + id));
    }
}