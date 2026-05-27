package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.util.SplitRuleMapper;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitRuleViewDTO;
import com.personal.generated.model.SplitTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class SplitRuleService {

    private final SplitRuleRepository splitRuleRepository;
    private final EventService eventService;
    private final ExpenseService expenseService;
    private final ExpenseItemService expenseItemService;
    private final ParticipantService participantService;

    public SplitRuleViewDTO createSplitRule(SplitRuleCreateDTO request) {
        validateCreateRequest(request);

        Event event = eventService.getEventEntityById(request.getEventId());

        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setRuleType(request.getRuleType());
        splitRule.setTargetType(request.getTargetType());
        splitRule.setSplitMethod(request.getSplitMethod());
        splitRule.setActive(true);
        splitRule.setNote(request.getNote());

        applyTarget(request, event, splitRule);
        applyParticipants(request.getParticipantIds(), event.getId(), splitRule);

        SplitRule savedRule = splitRuleRepository.save(splitRule);

        return SplitRuleMapper.toViewDTO(savedRule);
    }

    public SplitRuleViewDTO updateSplitRule(Long id, SplitRuleUpdateDTO request) {
        SplitRule splitRule = splitRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Split rule not found with id: " + id));

        if (!splitRule.isActive()) {
            throw new BusinessException("Cannot update an inactive split rule.");
        }

        if (request.getParticipantIds() != null) {
            if (request.getParticipantIds().isEmpty()) {
                throw new BusinessException("At least one participant is required.");
            }

            splitRule.clearParticipants();
            applyParticipants(request.getParticipantIds(), splitRule.getEvent().getId(), splitRule);
        }

        if (request.getNote() != null) {
            splitRule.setNote(request.getNote());
        }

        SplitRule savedRule = splitRuleRepository.save(splitRule);

        return SplitRuleMapper.toViewDTO(savedRule);
    }

    @Transactional(readOnly = true)
    public List<SplitRuleViewDTO> listSplitRulesByEvent(Long eventId) {
        eventService.getEventEntityById(eventId);

        return splitRuleRepository.findAllActiveByEventIdWithParticipants(eventId).stream()
                .map(SplitRuleMapper::toViewDTO)
                .toList();
    }

    public Boolean deleteSplitRule(Long id) {
        SplitRule splitRule = splitRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Split rule not found with id: " + id));

        splitRule.setActive(false);
        splitRuleRepository.save(splitRule);

        return true;
    }

    private void validateCreateRequest(SplitRuleCreateDTO request) {
        if (request.getEventId() == null) {
            throw new BusinessException("Event id is required.");
        }

        if (request.getRuleType() == null) {
            throw new BusinessException("Split rule type is required.");
        }

        if (request.getTargetType() == null) {
            throw new BusinessException("Split target type is required.");
        }

        if (request.getSplitMethod() == null) {
            throw new BusinessException("Split method is required.");
        }

        if (request.getParticipantIds() == null || request.getParticipantIds().isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }

        if (request.getSplitMethod() != SplitMethod.EQUAL) {
            throw new BusinessException("Only EQUAL split method is supported for now.");
        }

        if (request.getRuleType() == SplitRuleType.EXPENSE_SPLIT) {
            if (request.getTargetType() != SplitTargetType.EXPENSE) {
                throw new BusinessException("EXPENSE_SPLIT must target EXPENSE.");
            }
            if (request.getTargetExpenseId() == null) {
                throw new BusinessException("Target expense id is required for EXPENSE_SPLIT.");
            }
            return;
        }

        if (request.getRuleType() == SplitRuleType.ITEM_SPLIT) {
            if (request.getTargetType() != SplitTargetType.ITEM) {
                throw new BusinessException("ITEM_SPLIT must target ITEM.");
            }
            if (request.getTargetExpenseItemId() == null) {
                throw new BusinessException("Target expense item id is required for ITEM_SPLIT.");
            }
            return;
        }

        throw new BusinessException("Only EXPENSE_SPLIT and ITEM_SPLIT rules are supported for now.");
    }

    private void applyTarget(SplitRuleCreateDTO request, Event event, SplitRule splitRule) {
        if (request.getRuleType() == SplitRuleType.EXPENSE_SPLIT) {
            Expense expense = expenseService.getExpenseEntityById(request.getTargetExpenseId());
            validateExpenseBelongsToEvent(expense, event.getId());

            if (splitRuleRepository.existsByEventIdAndTargetExpenseIdAndRuleTypeAndTargetTypeAndActiveTrue(
                    event.getId(),
                    expense.getId(),
                    request.getRuleType(),
                    request.getTargetType()
            )) {
                throw new BusinessException("An active split rule already exists for this expense.");
            }

            splitRule.setTargetExpense(expense);
            return;
        }

        if (request.getRuleType() == SplitRuleType.ITEM_SPLIT) {
            ExpenseItem item = expenseItemService.getExpenseItemEntityById(request.getTargetExpenseItemId());
            validateExpenseItemBelongsToEvent(item, event.getId());

            if (splitRuleRepository.existsByEventIdAndTargetExpenseItemIdAndRuleTypeAndTargetTypeAndActiveTrue(
                    event.getId(),
                    item.getId(),
                    request.getRuleType(),
                    request.getTargetType()
            )) {
                throw new BusinessException("An active split rule already exists for this expense item.");
            }

            splitRule.setTargetExpenseItem(item);
        }
    }

    private void applyParticipants(List<Long> participantIds, Long eventId, SplitRule splitRule) {
        Set<Long> uniqueParticipantIds = new LinkedHashSet<>(participantIds);

        for (Long participantId : uniqueParticipantIds) {
            Participant participant = participantService.getParticipantEntityById(participantId);
            validateParticipantBelongsToEvent(participant, eventId);
            validateParticipantIsActive(participant);

            splitRule.addParticipant(participant);
        }
    }

    private void validateExpenseBelongsToEvent(Expense expense, Long eventId) {
        if (!expense.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Target expense does not belong to the provided event.");
        }
    }

    private void validateExpenseItemBelongsToEvent(ExpenseItem item, Long eventId) {
        if (!item.getExpense().getEvent().getId().equals(eventId)) {
            throw new BusinessException("Target expense item does not belong to the provided event.");
        }
    }

    private void validateParticipantBelongsToEvent(Participant participant, Long eventId) {
        if (!participant.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Participant does not belong to the provided event: " + participant.getDisplayName());
        }
    }

    private void validateParticipantIsActive(Participant participant) {
        if (!participant.isActive()) {
            throw new BusinessException("Participant is inactive: " + participant.getDisplayName());
        }
    }
}