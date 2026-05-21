package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.ExpenseCreateDTO;
import com.personal.generated.model.ExpenseItemDTO;
import com.personal.generated.model.ExpenseUpdateDTO;
import com.personal.generated.model.ExpenseViewDTO;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.util.ApiMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final EventService eventService;
    private final ParticipantService participantService;

    public ExpenseViewDTO createExpense(ExpenseCreateDTO request) {
        Event event = eventService.getEventEntityById(request.getEventId());
        Participant paidBy = participantService.getParticipantEntityById(request.getPaidByParticipantId());

        Expense expense = new Expense();
        expense.setEvent(event);
        expense.setPaidByParticipant(paidBy);
        expense.setTitle(request.getTitle());
        expense.setAmount(request.getAmount());
        expense.setCategory(request.getCategory() == null ? ExpenseCategory.OTHER : request.getCategory());

        if (request.getItems() != null) {
            request.getItems().forEach(itemDTO -> expense.getItems().add(toExpenseItem(itemDTO, expense)));
        }

        return ApiMapper.toExpenseViewDTO(expenseRepository.save(expense));
    }

    public ExpenseViewDTO updateExpense(Long id, ExpenseUpdateDTO request) {
        Expense expense = getExpenseEntityById(id);

        if (request.getPaidByParticipantId() != null) {
            Participant paidBy = participantService.getParticipantEntityById(request.getPaidByParticipantId());
            expense.setPaidByParticipant(paidBy);
        }

        if (request.getTitle() != null) {
            expense.setTitle(request.getTitle());
        }

        if (request.getAmount() != null) {
            expense.setAmount(request.getAmount());
        }

        if (request.getCategory() != null) {
            expense.setCategory(request.getCategory());
        }

        if (request.getItems() != null) {
            expense.getItems().clear();
            request.getItems().forEach(itemDTO -> expense.getItems().add(toExpenseItem(itemDTO, expense)));
        }

        return ApiMapper.toExpenseViewDTO(expenseRepository.save(expense));
    }

    public Boolean deleteExpense(Long id) {
        Expense expense = getExpenseEntityById(id);
        expenseRepository.delete(expense);
        return true;
    }

    @Transactional(readOnly = true)
    public List<ExpenseViewDTO> listExpensesByEvent(Long eventId) {
        eventService.getEventEntityById(eventId);

        return expenseRepository.findAllByEventId(eventId).stream()
                .map(ApiMapper::toExpenseViewDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public Expense getExpenseEntityById(Long id) {
        return expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found with id: " + id));
    }

    private ExpenseItem toExpenseItem(ExpenseItemDTO itemDTO, Expense expense) {
        ExpenseItem item = new ExpenseItem();
        item.setExpense(expense);
        item.setName(itemDTO.getName());
        item.setQuantity(itemDTO.getQuantity() == null ? BigDecimal.ONE : itemDTO.getQuantity());
        item.setUnitPrice(itemDTO.getUnitPrice());
        item.setAmount(itemDTO.getAmount());
        item.setCategory(itemDTO.getCategory() == null ? expense.getCategory() : itemDTO.getCategory());
        return item;
    }
}