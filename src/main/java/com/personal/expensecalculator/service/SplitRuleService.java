package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.util.SplitRuleMapper;
import com.personal.generated.model.*;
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
    private final ParticipantService participantService;

    public SplitRuleViewDTO createSplitRule(SplitRuleCreateDTO request) {
        validateCreateRequest(request);

        Event event = eventService.getEventEntityById(request.getEventId());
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

        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpense(expense);
        splitRule.setRuleType(request.getRuleType());
        splitRule.setTargetType(request.getTargetType());
        splitRule.setSplitMethod(request.getSplitMethod());
        splitRule.setActive(true);
        splitRule.setNote(request.getNote());

        Set<Long> uniqueParticipantIds = new LinkedHashSet<>(request.getParticipantIds());

        for (Long participantId : uniqueParticipantIds) {
            Participant participant = participantService.getParticipantEntityById(participantId);
            validateParticipantBelongsToEvent(participant, event.getId());
            validateParticipantIsActive(participant);

            splitRule.addParticipant(participant);
        }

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

            Set<Long> uniqueParticipantIds = new LinkedHashSet<>(request.getParticipantIds());

            for (Long participantId : uniqueParticipantIds) {
                Participant participant = participantService.getParticipantEntityById(participantId);
                validateParticipantBelongsToEvent(participant, splitRule.getEvent().getId());
                validateParticipantIsActive(participant);

                splitRule.addParticipant(participant);
            }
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

        if (request.getTargetExpenseId() == null) {
            throw new BusinessException("Target expense id is required.");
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

        if (request.getRuleType() != SplitRuleType.EXPENSE_SPLIT) {
            throw new BusinessException("Only EXPENSE_SPLIT rules are supported for now.");
        }

        if (request.getTargetType() != SplitTargetType.EXPENSE) {
            throw new BusinessException("Only EXPENSE target type is supported for now.");
        }

        if (request.getSplitMethod() != SplitMethod.EQUAL) {
            throw new BusinessException("Only EQUAL split method is supported for now.");
        }
    }

    private void validateExpenseBelongsToEvent(Expense expense, Long eventId) {
        if (!expense.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Target expense does not belong to the provided event.");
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