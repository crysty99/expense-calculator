package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findAllByEventId(Long eventId);

//    BigDecimal sumAmountByEventId(Long eventId);

    @Query("select coalesce(sum(e.amount), 0) from Expense e where e.event.id = :eventId")
    BigDecimal getTotalAmountByEventId(Long eventId);
}