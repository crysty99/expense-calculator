package com.personal.expensecalculator.controller;

import com.personal.generated.api.ExpenseManagementApi;
import com.personal.generated.model.ExpenseCreateDTO;
import com.personal.generated.model.ExpenseUpdateDTO;
import com.personal.generated.model.ExpenseViewDTO;
import com.personal.expensecalculator.service.ExpenseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ExpenseManagementController implements ExpenseManagementApi {

    private final ExpenseService expenseService;

    @Override
    public ResponseEntity<ExpenseViewDTO> createExpense(ExpenseCreateDTO expenseCreateDTO) {
        return ResponseEntity.status(201).body(expenseService.createExpense(expenseCreateDTO));
    }

    @Override
    public ResponseEntity<ExpenseViewDTO> updateExpense(Long id, ExpenseUpdateDTO expenseUpdateDTO) {
        return ResponseEntity.ok(expenseService.updateExpense(id, expenseUpdateDTO));
    }

    @Override
    public ResponseEntity<Boolean> deleteExpense(Long id) {
        return ResponseEntity.ok(expenseService.deleteExpense(id));
    }

    @Override
    public ResponseEntity<List<ExpenseViewDTO>> listExpensesByEvent(Long eventId) {
        return ResponseEntity.ok(expenseService.listExpensesByEvent(eventId));
    }
}