package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.util.SplitRuleMapper;
import com.personal.expensecalculator.util.SplitRuleValidator;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitRuleViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SplitRuleService {

    private final SplitRuleRepository splitRuleRepository;
    private final EventService eventService;
    private final SplitRuleValidator splitRuleValidator;
    private final SplitRuleTargetResolver splitRuleTargetResolver;
    private final SplitRuleParticipantResolver splitRuleParticipantResolver;

    public SplitRuleViewDTO createSplitRule(SplitRuleCreateDTO request) {
        splitRuleValidator.validateCreateRequest(request);

        Event event = eventService.getEventEntityById(request.getEventId());
        SplitRule splitRule = createBaseRule(request, event);

        splitRuleTargetResolver.applyTarget(request, event, splitRule);
        splitRuleParticipantResolver.applyParticipants(request.getParticipantIds(), event.getId(), splitRule);

        SplitRule savedRule = splitRuleRepository.save(splitRule);

        return SplitRuleMapper.toViewDTO(savedRule);
    }

    public SplitRuleViewDTO updateSplitRule(Long id, SplitRuleUpdateDTO request) {
        splitRuleValidator.validateUpdateRequest(request);

        SplitRule splitRule = splitRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Split rule not found with id: " + id));

        if (!splitRule.isActive()) {
            throw new BusinessException("Cannot update an inactive split rule.");
        }

        if (request.getParticipantIds() != null) {
            splitRule.clearParticipants();
            splitRuleParticipantResolver.applyParticipants(
                    request.getParticipantIds(),
                    splitRule.getEvent().getId(),
                    splitRule
            );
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

    private SplitRule createBaseRule(SplitRuleCreateDTO request, Event event) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setRuleType(request.getRuleType());
        splitRule.setTargetType(request.getTargetType());
        splitRule.setSplitMethod(request.getSplitMethod());
        splitRule.setActive(true);
        splitRule.setNote(request.getNote());

        return splitRule;
    }
}