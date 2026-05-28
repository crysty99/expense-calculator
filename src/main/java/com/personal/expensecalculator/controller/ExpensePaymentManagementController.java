package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.ExpensePaymentService;
import com.personal.generated.api.ExpensePaymentManagementApi;
import com.personal.generated.model.ExpensePaymentViewDTO;
import com.personal.generated.model.SetExpensePaymentsDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ExpensePaymentManagementController implements ExpensePaymentManagementApi {

    private final ExpensePaymentService expensePaymentService;

    @Override
    public ResponseEntity<List<ExpensePaymentViewDTO>> setExpensePayments(SetExpensePaymentsDTO setExpensePaymentsDTO) {
        return ResponseEntity.ok(expensePaymentService.setExpensePayments(setExpensePaymentsDTO));
    }

    @Override
    public ResponseEntity<List<ExpensePaymentViewDTO>> listExpensePaymentsByExpense(Long expenseId) {
        return ResponseEntity.ok(expensePaymentService.listExpensePaymentsByExpense(expenseId));
    }
}