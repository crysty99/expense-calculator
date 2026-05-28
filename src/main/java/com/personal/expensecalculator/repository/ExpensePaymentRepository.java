package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.ExpensePayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExpensePaymentRepository extends JpaRepository<ExpensePayment, Long> {

    List<ExpensePayment> findAllByExpenseId(Long expenseId);

    void deleteAllByExpenseId(Long expenseId);
}