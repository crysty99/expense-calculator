package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.ExpenseItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExpenseItemRepository extends JpaRepository<ExpenseItem, Long> {

    List<ExpenseItem> findAllByExpenseId(Long expenseId);

    List<ExpenseItem> findAllByExpenseEventIdAndNameIgnoreCase(Long eventId, String name);

}