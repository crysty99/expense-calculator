package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.util.MoneyUtils;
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

        validateParticipantBelongsToEvent(paidBy, event.getId());

        Expense expense = new Expense();
        expense.setEvent(event);
        expense.setPaidByParticipant(paidBy);
        expense.setTitle(request.getTitle());
        expense.setCategory(request.getCategory() == null ? ExpenseCategory.OTHER : request.getCategory());

        if (hasItems(request.getItems())) {
            request.getItems().forEach(itemDTO -> expense.getItems().add(toExpenseItem(itemDTO, expense)));

            BigDecimal calculatedAmount = calculateItemsTotal(expense.getItems());
            expense.setAmount(calculatedAmount);
        } else {
            if (request.getAmount() == null) {
                throw new BusinessException("Amount is required when expense has no items.");
            }

            expense.setAmount(MoneyUtils.requirePositive(request.getAmount(), "Expense amount"));
        }

        return ApiMapper.toExpenseViewDTO(expenseRepository.save(expense));
    }

    public ExpenseViewDTO updateExpense(Long id, ExpenseUpdateDTO request) {
        Expense expense = getExpenseEntityById(id);

        if (request.getPaidByParticipantId() != null) {
            Participant paidBy = participantService.getParticipantEntityById(request.getPaidByParticipantId());
            validateParticipantBelongsToEvent(paidBy, expense.getEvent().getId());
            expense.setPaidByParticipant(paidBy);
        }

        if (request.getTitle() != null) {
            expense.setTitle(request.getTitle());
        }

        if (request.getCategory() != null) {
            expense.setCategory(request.getCategory());
        }

        if (request.getItems() != null) {
            expense.getItems().clear();
            request.getItems().forEach(itemDTO -> expense.getItems().add(toExpenseItem(itemDTO, expense)));

            if (!expense.getItems().isEmpty()) {
                expense.setAmount(calculateItemsTotal(expense.getItems()));
            } else {
                if (request.getAmount() == null) {
                    throw new BusinessException("Amount is required when expense has no items.");
                }

                expense.setAmount(MoneyUtils.requirePositive(request.getAmount(), "Expense amount"));
            }
        } else if (request.getAmount() != null) {
            expense.setAmount(MoneyUtils.requirePositive(request.getAmount(), "Expense amount"));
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
        validateExpenseItem(itemDTO);

        ExpenseItem item = new ExpenseItem();
        item.setExpense(expense);
        item.setName(itemDTO.getName());
        item.setQuantity(itemDTO.getQuantity() == null ? BigDecimal.ONE : itemDTO.getQuantity());
        item.setUnitPrice(MoneyUtils.normalize(itemDTO.getUnitPrice()));

        BigDecimal calculatedItemAmount = MoneyUtils.multiplyMoney(item.getQuantity(), item.getUnitPrice());
        item.setAmount(calculatedItemAmount);

        item.setCategory(itemDTO.getCategory() == null ? expense.getCategory() : itemDTO.getCategory());
        return item;
    }

    private void validateExpenseItem(ExpenseItemDTO itemDTO) {
        if (itemDTO.getName() == null || itemDTO.getName().isBlank()) {
            throw new BusinessException("Expense item name is required.");
        }

        if (itemDTO.getQuantity() != null && itemDTO.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Expense item quantity must be greater than zero.");
        }

        if (itemDTO.getUnitPrice() == null) {
            throw new BusinessException("Expense item unit price is required when items are provided.");
        }

        if (itemDTO.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Expense item unit price must be greater than or equal to zero.");
        }
    }

    private BigDecimal calculateItemsTotal(List<ExpenseItem> items) {
        return items.stream()
                .map(ExpenseItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private boolean hasItems(List<ExpenseItemDTO> items) {
        return items != null && !items.isEmpty();
    }

    private void validateParticipantBelongsToEvent(Participant participant, Long eventId) {
        if (!participant.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Paid by participant does not belong to event.");
        }
    }
}